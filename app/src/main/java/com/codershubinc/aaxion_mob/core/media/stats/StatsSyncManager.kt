package com.codershubinc.aaxion_mob.core.media.stats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import android.graphics.drawable.BitmapDrawable
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueSession
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueTrack
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.mediasession.centerCropToSquareBitmap
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TrackPreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

enum class ServerSyncSupportState {
    UNKNOWN,
    SUPPORTED,
    UNAVAILABLE_PRE_UPGRADE,
    OFFLINE
}

data class StatsSyncUiStatus(
    val serverSyncState: ServerSyncSupportState = ServerSyncSupportState.UNKNOWN,
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val wsConnected: Boolean = false,
    val serverSummary: MusicStatsSummaryResponse? = null,
    val activeNowPlaying: NowPlayingStateDto? = null,
    val deviceStates: List<NowPlayingStateDto> = emptyList(),
    val remoteQueuePrompt: SyncedQueueMetaDto? = null
)

internal const val SYNC_EVENT_BATCH_SIZE = 75
internal const val PLAYBACK_SYNC_BATCH_SIZE = 50
internal const val PULL_PAGE_SIZE = 200

internal fun <T> chunkForSync(items: List<T>, maxBatch: Int = SYNC_EVENT_BATCH_SIZE): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    return items.chunked(maxBatch.coerceAtLeast(1))
}

internal fun shouldSyncPlaybackPayload(dirtyItemsCount: Int, prefsDirty: Boolean): Boolean =
    dirtyItemsCount > 0 || prefsDirty

internal fun shouldFetchSummaryAfterHello(hasInlineSummary: Boolean): Boolean = !hasInlineSummary

internal fun shouldApplyRemoteResumeItem(rawPath: String, activeLocalVideoPath: String?): Boolean {
    if (rawPath.isBlank()) return false
    return activeLocalVideoPath.isNullOrBlank() || activeLocalVideoPath != rawPath
}

internal fun shouldPromptRemoteQueueResume(
    meta: SyncedQueueMetaDto?,
    localRevision: Long,
    localDeviceId: String
): Boolean {
    if (meta == null || meta.revision <= 0L || meta.itemCount <= 0) return false
    if (meta.revision == localRevision) return false
    return meta.lastDeviceId.isNotBlank() && meta.lastDeviceId != localDeviceId
}

/**
 * Pure helper mapping HTTP status codes from `/api/v1/music/stats` and `/api/v1/playback` endpoints
 * so `404`/`501` pre-upgrade servers pause background probes gracefully without dropping `dirty` rows.
 */
internal fun classifySyncHttpResponse(statusCode: Int): ServerSyncSupportState = when (statusCode) {
    in 200..299 -> ServerSyncSupportState.SUPPORTED
    404, 501 -> ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE
    else -> ServerSyncSupportState.UNKNOWN
}

/**
 * Coordinates local-first SQLite telemetry recording, daily `.json.gz` backups, graceful pre-server `404`
 * detection, batched REST delta sync, post-login video/music state restore, and live WebSocket updates.
 */
class StatsSyncManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val syncMutex = Mutex()
    private val statsDb = MusicStatsDb.getInstance(appContext)
    private val videoDb = VideoMetadataCacheDb.getInstance(appContext)
    private val backupManager = MusicStatsBackupManager.getInstance(appContext)
    private val uploadedArtworkKeys = ConcurrentHashMap.newKeySet<String>()
    private var lastPlaybackPushAtMs = 0L
    private var restoreCompletedThisSession = false
    private var startupJob: Job? = null

    private val _syncStatus = MutableStateFlow(StatsSyncUiStatus())
    val syncStatus: StateFlow<StatsSyncUiStatus> = _syncStatus.asStateFlow()

    val wsClient: LiveStatsWsClient by lazy {
        LiveStatsWsClient(appContext = appContext, syncManager = this)
    }

    init {
        val persistedSupport = statsDb.getMeta(MusicStatsDb.META_SERVER_SYNC_SUPPORTED)
        if (persistedSupport == "true") {
            _syncStatus.update { it.copy(serverSyncState = ServerSyncSupportState.SUPPORTED) }
        }
        // Reset session probe on cold app launch so upgraded servers are picked up automatically
        if (persistedSupport == "false") {
            _syncStatus.update { it.copy(serverSyncState = ServerSyncSupportState.UNKNOWN) }
        }
        statsDb.getMeta(MusicStatsDb.META_UPLOADED_ARTWORK_KEYS)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.let { uploadedArtworkKeys.addAll(it) }
    }

    private fun persistUploadedArtworkKeys() {
        val joined = uploadedArtworkKeys.take(2000).joinToString(",")
        statsDb.setMeta(MusicStatsDb.META_UPLOADED_ARTWORK_KEYS, joined)
    }

    fun markPlaybackPrefsDirty(triggerSync: Boolean = true) {
        statsDb.setMeta(MusicStatsDb.META_PREFS_DIRTY, "true")
        if (triggerSync) {
            pushPlaybackProgressThrottled(force = true)
        }
    }

    fun isPlaybackPrefsDirty(): Boolean =
        statsDb.getMeta(MusicStatsDb.META_PREFS_DIRTY) == "true"

    fun onServerEndpointMissing() {
        statsDb.setMeta(MusicStatsDb.META_SERVER_SYNC_SUPPORTED, "false")
        statsDb.setMeta(MusicStatsDb.META_SERVER_SYNC_CHECKED_MS, System.currentTimeMillis().toString())
        _syncStatus.update {
            it.copy(
                serverSyncState = ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE,
                wsConnected = false
            )
        }
    }

    fun onServerEndpointSupported() {
        statsDb.setMeta(MusicStatsDb.META_SERVER_SYNC_SUPPORTED, "true")
        statsDb.setMeta(MusicStatsDb.META_SERVER_SYNC_CHECKED_MS, System.currentTimeMillis().toString())
        _syncStatus.update { it.copy(serverSyncState = ServerSyncSupportState.SUPPORTED) }
    }

    fun onWsConnectionChanged(connected: Boolean) {
        _syncStatus.update { it.copy(wsConnected = connected) }
        if (connected) {
            val isLocalPlaying = runCatching { MusicPlayerHandler.getInstance(appContext).state.value.isPlaying }.getOrDefault(false)
            scope.launch { pullRemoteQueueInternal(applyToLocal = !isLocalPlaying) }
        }
    }

    fun onWsStatsUpdated(summary: MusicStatsSummaryResponse?) {
        if (summary != null) {
            _syncStatus.update {
                it.copy(
                    serverSyncState = ServerSyncSupportState.SUPPORTED,
                    serverSummary = summary,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        } else {
            scope.launch { refreshSummaryOnly(forceProbe = false) }
        }
    }

    fun onWsNowPlaying(
        active: NowPlayingStateDto?,
        deviceStates: List<NowPlayingStateDto>
    ) {
        _syncStatus.update {
            it.copy(
                activeNowPlaying = active,
                deviceStates = deviceStates
            )
        }
    }

    fun getLocalQueueRevision(): Long =
        statsDb.getMeta(MusicStatsDb.META_QUEUE_REVISION)?.toLongOrNull() ?: 0L

    fun setLocalQueueRevision(revision: Long) {
        statsDb.setMeta(MusicStatsDb.META_QUEUE_REVISION, revision.coerceAtLeast(0L).toString())
    }

    fun dismissRemoteQueuePrompt() {
        _syncStatus.update { it.copy(remoteQueuePrompt = null) }
    }

    fun onWsQueueAck(revision: Long) {
        if (revision > 0L) {
            setLocalQueueRevision(revision)
        }
    }

    fun onWsQueueUpdated(meta: SyncedQueueMetaDto?) {
        if (meta == null || meta.revision <= 0L) return
        val localDevId = DataStoreManager.getOrCreateStatsIdentity(appContext).deviceId
        val localRev = getLocalQueueRevision()
        val isLocalPlaying = runCatching { MusicPlayerHandler.getInstance(appContext).state.value.isPlaying }.getOrDefault(false)
        if (shouldPromptRemoteQueueResume(meta, localRev, localDevId)) {
            if (isLocalPlaying) {
                // Never hijack active local playback mid-song; surface resume prompt instead
                _syncStatus.update { it.copy(remoteQueuePrompt = meta) }
            } else {
                val hasSavedLocal = RecentPlaybackManager.getInstance(appContext).savedAudioQueue.value != null
                if (hasSavedLocal) {
                    _syncStatus.update { it.copy(remoteQueuePrompt = meta) }
                } else {
                    scope.launch { pullRemoteQueueInternal(applyToLocal = true) }
                }
            }
        } else if (meta.revision > localRev && meta.lastDeviceId == localDevId) {
            setLocalQueueRevision(meta.revision)
        }
    }

    fun onWsHelloSnapshot(
        serverTimeMs: Long,
        inlineSummary: MusicStatsSummaryResponse? = null,
        activeNowPlaying: NowPlayingStateDto? = null,
        deviceStates: List<NowPlayingStateDto> = emptyList(),
        queueMeta: SyncedQueueMetaDto? = null
    ) {
        onServerEndpointSupported()
        if (inlineSummary != null || activeNowPlaying != null || deviceStates.isNotEmpty()) {
            _syncStatus.update { cur ->
                cur.copy(
                    serverSummary = inlineSummary ?: cur.serverSummary,
                    activeNowPlaying = activeNowPlaying ?: cur.activeNowPlaying,
                    deviceStates = if (deviceStates.isNotEmpty()) deviceStates else cur.deviceStates,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        }
        queueMeta?.let { onWsQueueUpdated(it) }
        scope.launch {
            if (statsDb.getDirtySessions(limit = 1).isNotEmpty()) {
                syncDirtyMusicSessions(forceProbe = true)
            }
            pullRemoteMusicStats(forceProbe = true)
            if (videoDb.getDirty().isNotEmpty() || isPlaybackPrefsDirty()) {
                syncDirtyPlaybackItems(force = true)
            }
            if (shouldFetchSummaryAfterHello(hasInlineSummary = inlineSummary != null)) {
                refreshSummaryOnly(forceProbe = true)
            }
        }
    }

    /**
     * Triggered once per startup and right after user login:
     * runs daily `.json.gz` backup, pushes dirty sessions/playback, pulls state restore, and connects live WS.
     */
    fun scheduleStartupOrLoginSync(forceProbe: Boolean = false) {
        if (startupJob?.isActive == true && !forceProbe) return
        startupJob = scope.launch {
            backupManager.ensureDailyBackup(forceOverwrite = false)
            val base = ServerHandler.getServerUri(appContext)
            val token = TokenManager.getInstance(appContext).accessTokenState.value.orEmpty()
            if (base.isBlank() || token.isBlank()) {
                _syncStatus.update { it.copy(serverSyncState = ServerSyncSupportState.OFFLINE) }
                return@launch
            }
            if (!forceProbe && _syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
                return@launch
            }
            runFullSync(forceProbe = forceProbe)
            if (_syncStatus.value.serverSyncState != ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
                wsClient.connectIfReady()
            }
        }
    }

    fun triggerManualSync() {
        scope.launch {
            runFullSync(forceProbe = true)
            if (_syncStatus.value.serverSyncState != ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
                wsClient.connectIfReady(forceReconnect = true)
            }
        }
    }

    suspend fun runFullSync(forceProbe: Boolean = false) {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) {
            _syncStatus.update { it.copy(serverSyncState = ServerSyncSupportState.OFFLINE) }
            return
        }
        if (!forceProbe && _syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
            return
        }

        syncMutex.withLock {
            _syncStatus.update { it.copy(isSyncing = true) }
            try {
                backupManager.ensureDailyBackup(forceOverwrite = false)
                val pushOk = syncDirtyMusicSessionsInternal(base, token, tokenManager, forceProbe)
                if (_syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
                    return@withLock
                }
                if (!restoreCompletedThisSession || forceProbe) {
                    pullRemotePlaybackStateInternal(base, token, tokenManager)
                    pullRemoteMusicStatsInternal(base, token, tokenManager)
                    restoreCompletedThisSession = true
                }
                syncDirtyPlaybackInternal(base, token, tokenManager, force = true)
                refreshSummaryInternal(base, token, tokenManager)
                if (pushOk) {
                    _syncStatus.update { it.copy(lastSyncedAtMs = System.currentTimeMillis()) }
                }
            } finally {
                _syncStatus.update { it.copy(isSyncing = false) }
            }
        }
    }

    suspend fun syncDirtyMusicSessions(forceProbe: Boolean = false): Boolean {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return false
        if (!forceProbe && _syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
            return false
        }
        return syncMutex.withLock {
            syncDirtyMusicSessionsInternal(base, token, tokenManager, forceProbe)
        }
    }

    fun pushPlaybackProgressThrottled(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastPlaybackPushAtMs) < 15_000L) return
        if (_syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) return
        lastPlaybackPushAtMs = now
        scope.launch {
            syncDirtyPlaybackItems(force = force)
        }
    }

    suspend fun syncDirtyPlaybackItems(force: Boolean = false) {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return
        if (!force && _syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) return
        syncMutex.withLock {
            syncDirtyPlaybackInternal(base, token, tokenManager, force = force)
        }
    }

    suspend fun pullRemoteMusicStats(forceProbe: Boolean = false) {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return
        if (!forceProbe && _syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) return
        syncMutex.withLock {
            pullRemoteMusicStatsInternal(base, token, tokenManager)
        }
    }

    suspend fun refreshSummaryOnly(forceProbe: Boolean = false) {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return
        if (!forceProbe && _syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) return
        refreshSummaryInternal(base, token, tokenManager)
    }

    fun recordAndNotifySession(session: LocalPlaySession, forceSyncNow: Boolean = false) {
        statsDb.upsertPlaySession(session)
        if (_syncStatus.value.serverSyncState != ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
            if (wsClient.isConnected()) {
                wsClient.sendSessionDelta(session)
            } else if (forceSyncNow) {
                scope.launch { syncDirtyMusicSessions(forceProbe = false) }
            }
        }
    }

    fun pushQueueReplace(session: SavedAudioQueueSession) {
        if (session.items.isEmpty()) return
        if (_syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) return
        val dto = SyncedAudioQueueDto(
            revision = getLocalQueueRevision(),
            queueLabel = session.queueLabel,
            currentIndex = session.currentIndex.coerceIn(0, (session.items.size - 1).coerceAtLeast(0)),
            positionMs = session.positionMs.coerceAtLeast(0L),
            durationMs = session.durationMs.coerceAtLeast(0L),
            isShuffled = session.isShuffled,
            items = session.items.take(250).map { t ->
                SyncedQueueTrackDto(
                    id = t.id,
                    title = t.title,
                    artist = t.artist,
                    album = t.album,
                    durationMs = t.durationMs,
                    imagePath = t.imagePath,
                    rawPath = t.rawPath,
                    size = t.size,
                    isLibraryTrack = t.isLibraryTrack
                )
            },
            updatedAtMs = session.updatedAtTs
        )
        if (wsClient.isConnected()) {
            wsClient.sendQueueReplace(dto)
            return
        }
        scope.launch {
            val base = ServerHandler.getServerUri(appContext)
            val tokenManager = TokenManager.getInstance(appContext)
            val token = tokenManager.accessTokenState.value.orEmpty()
            if (base.isBlank() || token.isBlank()) return@launch
            val identity = DataStoreManager.getOrCreateStatsIdentity(appContext)
            val api = Fetcher.getInstance().getService(base)
            val resp = runCatching {
                tokenManager.withAuthRetry(base, token) { auth ->
                    api.replacePlaybackQueue(
                        PlaybackQueueReplaceRequest(deviceId = identity.deviceId, queue = dto),
                        "Bearer $auth"
                    )
                }
            }.getOrNull() ?: return@launch
            when (classifySyncHttpResponse(resp.code())) {
                ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> onServerEndpointMissing()
                ServerSyncSupportState.SUPPORTED -> {
                    onServerEndpointSupported()
                    resp.body()?.meta?.revision?.takeIf { it > 0L }?.let { setLocalQueueRevision(it) }
                }
                else -> Unit
            }
        }
    }

    fun pushQueueCursor(
        currentIndex: Int,
        positionMs: Long,
        durationMs: Long,
        isShuffled: Boolean,
        forceImmediate: Boolean = false
    ) {
        if (!wsClient.isConnected()) return
        val rev = getLocalQueueRevision()
        wsClient.sendQueueCursor(
            revision = rev,
            currentIndex = currentIndex,
            positionMs = positionMs,
            durationMs = durationMs,
            isShuffled = isShuffled,
            forceImmediate = forceImmediate
        )
    }

    fun resumeRemoteQueuePrompt() {
        val promptMeta = _syncStatus.value.remoteQueuePrompt ?: return
        scope.launch {
            val pulled = pullRemoteQueueInternal(applyToLocal = true, forceFull = true)
            if (pulled != null) {
                val base = ServerHandler.getServerUri(appContext)
                val token = TokenManager.getInstance(appContext).accessTokenState.value.orEmpty()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    MusicPlayerHandler.getInstance(appContext).resumeSavedQueue(pulled, token, base)
                }
            }
            _syncStatus.update {
                if (it.remoteQueuePrompt?.revision == promptMeta.revision) it.copy(remoteQueuePrompt = null) else it
            }
        }
    }

    fun deleteRemoteQueue() {
        setLocalQueueRevision(0L)
        dismissRemoteQueuePrompt()
        if (_syncStatus.value.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) return
        scope.launch {
            val base = ServerHandler.getServerUri(appContext)
            val tokenManager = TokenManager.getInstance(appContext)
            val token = tokenManager.accessTokenState.value.orEmpty()
            if (base.isBlank() || token.isBlank()) return@launch
            val api = Fetcher.getInstance().getService(base)
            runCatching {
                tokenManager.withAuthRetry(base, token) { auth ->
                    api.deletePlaybackQueue("Bearer $auth")
                }
            }
        }
    }

    private suspend fun pullRemoteQueueInternal(
        applyToLocal: Boolean,
        forceFull: Boolean = false
    ): SavedAudioQueueSession? {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return null
        val sinceRev = if (forceFull) 0L else getLocalQueueRevision()
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.getPlaybackQueue(sinceRevision = sinceRev, token = "Bearer $auth")
            }
        }.getOrNull() ?: return null
        if (classifySyncHttpResponse(resp.code()) == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
            onServerEndpointMissing()
            return null
        }
        val body = resp.body() ?: return null
        if (body.unchanged || body.queue == null) return null
        val q = body.queue
        if (q.items.isEmpty()) return null
        val session = SavedAudioQueueSession(
            queueLabel = q.queueLabel.ifBlank { "Music Queue" },
            currentIndex = q.currentIndex.coerceIn(0, q.items.size - 1),
            positionMs = q.positionMs.coerceAtLeast(0L),
            durationMs = q.durationMs.coerceAtLeast(0L),
            isShuffled = q.isShuffled,
            items = q.items.map { t ->
                SavedAudioQueueTrack(
                    id = t.id,
                    title = t.title,
                    artist = t.artist,
                    album = t.album,
                    durationMs = t.durationMs,
                    imagePath = t.imagePath,
                    artworkUrl = null,
                    rawPath = t.rawPath,
                    size = t.size,
                    isLibraryTrack = t.isLibraryTrack
                )
            },
            updatedAtTs = q.updatedAtMs
        )
        if (applyToLocal) {
            RecentPlaybackManager.getInstance(appContext).saveAudioQueueSession(session)
            if (q.revision > 0L) setLocalQueueRevision(q.revision)
        }
        return session
    }

    fun uploadArtworkForSongKey(songKey: String) {
        if (songKey.isBlank() || !uploadedArtworkKeys.add(songKey)) return
        scope.launch {
            val uploaded = uploadArtworkBlocking(songKey)
            if (!uploaded) {
                uploadedArtworkKeys.remove(songKey)
            }
        }
    }

    private suspend fun syncDirtyMusicSessionsInternal(
        base: String,
        token: String,
        tokenManager: TokenManager,
        forceProbe: Boolean
    ): Boolean {
        val identity = DataStoreManager.getOrCreateStatsIdentity(appContext)
        val api = Fetcher.getInstance().getService(base)
        while (true) {
            val batch = statsDb.getDirtySessions(limit = SYNC_EVENT_BATCH_SIZE)
            if (batch.isEmpty()) {
                return true
            }
            val snapshots = batch.associate { it.sessionId to Pair(it.listenedMs, it.countedPlay) }
            val dtoEvents = batch.map { s ->
                StatsSyncEventDto(
                    eventId = s.sessionId,
                    songKey = s.songKey,
                    trackId = s.trackId,
                    rawPath = s.rawPath,
                    title = s.title,
                    artists = s.artists,
                    album = s.album,
                    sourceApp = s.sourceApp,
                    playedAtMs = s.startedAtMs,
                    dateLocal = s.dateLocal,
                    tzOffsetMin = s.tzOffsetMin,
                    listenedMs = s.listenedMs,
                    durationMs = s.durationMs,
                    countedPlay = s.countedPlay,
                    playCountWeight = s.playCountWeight,
                    completed = s.completed,
                    hasArtwork = hasLocalOrLibraryArtwork(s)
                )
            }
            val req = MusicStatsSyncRequest(
                deviceId = identity.deviceId,
                deviceName = identity.deviceName,
                platform = identity.platform,
                clientTimeMs = System.currentTimeMillis(),
                events = dtoEvents
            )
            val resp = runCatching {
                tokenManager.withAuthRetry(base, token) { auth ->
                    api.syncMusicStats(req, "Bearer $auth")
                }
            }.getOrNull() ?: return false

            when (classifySyncHttpResponse(resp.code())) {
                ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> {
                    onServerEndpointMissing()
                    return false
                }
                ServerSyncSupportState.SUPPORTED -> {
                    onServerEndpointSupported()
                    val body = resp.body()
                    if (body != null) {
                        statsDb.markSessionsAcked(body.ackedIds, snapshots)
                        body.missingArtworkSongIds.forEach { songId ->
                            uploadArtworkForSongKey(songId)
                        }
                        if (body.ackedIds.size < batch.size) {
                            return true
                        }
                    }
                    if (batch.size < SYNC_EVENT_BATCH_SIZE) return true
                }
                else -> return false
            }
        }
    }

    private suspend fun pullRemoteMusicStatsInternal(
        base: String,
        token: String,
        tokenManager: TokenManager
    ) {
        val api = Fetcher.getInstance().getService(base)
        // One-time backfill for installs whose watermark skipped beyond row 200 in earlier pagination logic.
        val backfillDone = statsDb.getMeta(MusicStatsDb.META_PULL_CURSOR_V2_DONE) == "true"
        var cursorSinceMs = if (!backfillDone || statsDb.getAllSessions(limit = 1).isEmpty()) {
            0L
        } else {
            statsDb.getMeta(MusicStatsDb.META_LAST_MUSIC_PULL_MS)?.toLongOrNull() ?: 0L
        }
        var afterEventId = ""
        var pages = 0
        var lastServerTimeMs = 0L

        while (pages < 100) {
            pages++
            val resp = runCatching {
                tokenManager.withAuthRetry(base, token) { auth ->
                    api.pullMusicStats(
                        sinceMs = cursorSinceMs,
                        afterEventId = afterEventId.takeIf { it.isNotBlank() },
                        limit = PULL_PAGE_SIZE,
                        scope = "user",
                        token = "Bearer $auth"
                    )
                }
            }.getOrNull() ?: return

            when (classifySyncHttpResponse(resp.code())) {
                ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> {
                    onServerEndpointMissing()
                    return
                }
                ServerSyncSupportState.SUPPORTED -> {
                    onServerEndpointSupported()
                    val body = resp.body() ?: return
                    if (body.serverTimeMs > 0L) {
                        lastServerTimeMs = maxOf(lastServerTimeMs, body.serverTimeMs)
                    }
                    val sessions = body.events.map { e ->
                        LocalPlaySession(
                            sessionId = e.eventId,
                            songKey = e.songKey.ifBlank { SongKeyHelper.buildSongKey(e.title, e.artists) },
                            trackId = e.trackId,
                            rawPath = e.rawPath,
                            title = e.title,
                            artists = e.artists,
                            album = e.album,
                            sourceApp = e.sourceApp.ifBlank { LocalPlaySession.DEFAULT_SOURCE_APP },
                            startedAtMs = e.playedAtMs,
                            dateLocal = e.dateLocal,
                            tzOffsetMin = e.tzOffsetMin,
                            listenedMs = e.listenedMs.coerceAtLeast(0L),
                            durationMs = e.durationMs.coerceAtLeast(0L),
                            countedPlay = e.countedPlay,
                            playCountWeight = e.playCountWeight.coerceAtLeast(1),
                            completed = e.completed,
                            dirty = false,
                            syncedListenedMs = e.listenedMs,
                            syncedCounted = e.countedPlay,
                            updatedAtMs = e.updatedAtMs.takeIf { it > 0L }
                                ?: body.serverTimeMs.takeIf { it > 0L }
                                ?: System.currentTimeMillis()
                        )
                    }
                    if (sessions.isNotEmpty()) {
                        statsDb.mergePlaySessions(sessions, markImportedDirty = false)
                    }

                    val pageExhausted = !body.hasMore && body.events.size < PULL_PAGE_SIZE
                    if (pageExhausted || body.events.isEmpty()) {
                        val finalWatermark = maxOf(cursorSinceMs, lastServerTimeMs, System.currentTimeMillis())
                        statsDb.setMeta(MusicStatsDb.META_LAST_MUSIC_PULL_MS, finalWatermark.toString())
                        statsDb.setMeta(MusicStatsDb.META_PULL_CURSOR_V2_DONE, "true")
                        return
                    }

                    val nextSince = body.nextSinceMs.takeIf { it > 0L }
                        ?: body.events.maxOfOrNull { it.updatedAtMs }
                        ?: cursorSinceMs
                    val nextAfter = body.nextAfterEventId.ifBlank {
                        body.events.lastOrNull()?.eventId.orEmpty()
                    }
                    if (nextSince == cursorSinceMs && nextAfter == afterEventId) {
                        // Guard against older servers returning non-advancing ties
                        cursorSinceMs = nextSince + 1L
                        afterEventId = ""
                    } else {
                        cursorSinceMs = nextSince
                        afterEventId = nextAfter
                    }
                }
                else -> return
            }
        }
    }

    private suspend fun syncDirtyPlaybackInternal(
        base: String,
        token: String,
        tokenManager: TokenManager,
        force: Boolean
    ) {
        val api = Fetcher.getInstance().getService(base)
        // Flush any Continue Playing deletions first
        val tombstones = statsDb.getPlaybackTombstones()
        for (tombstone in tombstones) {
            val delResp = runCatching {
                tokenManager.withAuthRetry(base, token) { auth ->
                    api.deletePlaybackState(tombstone.rawPath, "Bearer $auth")
                }
            }.getOrNull() ?: continue
            when (classifySyncHttpResponse(delResp.code())) {
                ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> {
                    onServerEndpointMissing()
                    return
                }
                ServerSyncSupportState.SUPPORTED -> statsDb.removePlaybackTombstone(tombstone.rawPath)
                else -> Unit
            }
        }

        val dirtyMetas = videoDb.getDirty()
        val prefsDirty = isPlaybackPrefsDirty()
        if (!shouldSyncPlaybackPayload(dirtyMetas.size, prefsDirty)) return

        val identity = DataStoreManager.getOrCreateStatsIdentity(appContext)
        val itemsDto = dirtyMetas.take(PLAYBACK_SYNC_BATCH_SIZE).map { m ->
            PlaybackSyncItemDto(
                rawPath = m.rawPath,
                mediaType = m.mediaType.ifBlank { "video" },
                title = m.title,
                subtitle = m.subtitle,
                artworkHint = VideoPlaybackMeta.sanitizeArtworkHint(m.artworkHint),
                musicTrackId = m.musicTrackId,
                positionMs = m.positionMs,
                durationMs = m.durationMs,
                isWatched = m.isWatched,
                audioDelayUs = m.audioDelayUs,
                subtitleDelayUs = m.subtitleDelayUs,
                fileSize = m.fileSize,
                updatedAtMs = m.lastWatchedTs
            )
        }
        val prefsDto = if (prefsDirty || itemsDto.isNotEmpty()) {
            PlaybackPrefsDto(
                preferredAudioLang = TrackPreferenceManager.getPreferredAudioLanguage(appContext).orEmpty(),
                preferredSubtitleLang = TrackPreferenceManager.getPreferredSubtitleLanguage(appContext).orEmpty(),
                subtitlesEnabled = TrackPreferenceManager.areSubtitlesEnabled(appContext),
                updatedAtMs = System.currentTimeMillis()
            )
        } else null

        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.syncPlaybackState(
                    PlaybackSyncRequest(deviceId = identity.deviceId, items = itemsDto, prefs = prefsDto),
                    "Bearer $auth"
                )
            }
        }.getOrNull() ?: return

        when (classifySyncHttpResponse(resp.code())) {
            ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> onServerEndpointMissing()
            ServerSyncSupportState.SUPPORTED -> {
                onServerEndpointSupported()
                if (itemsDto.isNotEmpty()) {
                    videoDb.markClean(itemsDto.map { it.rawPath })
                }
                if (prefsDirty) {
                    statsDb.setMeta(MusicStatsDb.META_PREFS_DIRTY, "false")
                }
            }
            else -> Unit
        }
    }

    private suspend fun pullRemotePlaybackStateInternal(
        base: String,
        token: String,
        tokenManager: TokenManager
    ) {
        val sinceMs = statsDb.getMeta(MusicStatsDb.META_LAST_PLAYBACK_PULL_MS)?.toLongOrNull() ?: 0L
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.getPlaybackState(sinceMs = sinceMs, limit = 50, token = "Bearer $auth")
            }
        }.getOrNull() ?: return

        when (classifySyncHttpResponse(resp.code())) {
            ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> onServerEndpointMissing()
            ServerSyncSupportState.SUPPORTED -> {
                onServerEndpointSupported()
                val body = resp.body() ?: return
                val recentMgr = RecentPlaybackManager.getInstance(appContext)
                body.items.forEach { dto ->
                    recentMgr.applyRemotePlaybackItem(
                        VideoPlaybackMeta(
                            rawPath = dto.rawPath,
                            title = dto.title,
                            streamUrl = "",
                            durationMs = dto.durationMs,
                            positionMs = dto.positionMs,
                            fileSize = dto.fileSize,
                            lastWatchedTs = dto.updatedAtMs,
                            source = "REMOTE_SYNC",
                            dirty = false,
                            mediaType = dto.mediaType,
                            isWatched = dto.isWatched,
                            artworkHint = VideoPlaybackMeta.sanitizeArtworkHint(dto.artworkHint),
                            audioDelayUs = dto.audioDelayUs,
                            subtitleDelayUs = dto.subtitleDelayUs,
                            subtitle = dto.subtitle,
                            musicTrackId = dto.musicTrackId
                        )
                    )
                }
                body.prefs?.let { remotePrefs ->
                    if (remotePrefs.preferredAudioLang.isNotBlank() &&
                        TrackPreferenceManager.getPreferredAudioLanguage(appContext).isNullOrBlank()
                    ) {
                        TrackPreferenceManager.setPreferredAudio(appContext, remotePrefs.preferredAudioLang)
                    }
                    if (remotePrefs.preferredSubtitleLang.isNotBlank() &&
                        TrackPreferenceManager.getPreferredSubtitleLanguage(appContext).isNullOrBlank()
                    ) {
                        TrackPreferenceManager.setPreferredSubtitle(appContext, remotePrefs.preferredSubtitleLang)
                    }
                }
                val watermark = body.serverTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                statsDb.setMeta(MusicStatsDb.META_LAST_PLAYBACK_PULL_MS, watermark.toString())
            }
            else -> Unit
        }
    }

    private suspend fun refreshSummaryInternal(
        base: String,
        token: String,
        tokenManager: TokenManager
    ) {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.getMusicStatsSummary(date = today, token = "Bearer $auth")
            }
        }.getOrNull() ?: return

        when (classifySyncHttpResponse(resp.code())) {
            ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> onServerEndpointMissing()
            ServerSyncSupportState.SUPPORTED -> {
                onServerEndpointSupported()
                resp.body()?.let { summary ->
                    _syncStatus.update {
                        it.copy(
                            serverSummary = summary,
                            lastSyncedAtMs = System.currentTimeMillis()
                        )
                    }
                }
            }
            else -> Unit
        }
    }

    suspend fun fetchServerTracks(
        limit: Int = 50,
        offset: Int = 0,
        sort: String = "listen_ms",
        deviceId: String? = null,
        query: String? = null
    ): List<ServerSongStatDto> {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return emptyList()
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.getMusicStatsTracks(
                    limit = limit.coerceIn(1, 100),
                    offset = offset.coerceAtLeast(0),
                    sort = sort,
                    deviceId = deviceId?.takeIf { it.isNotBlank() },
                    q = query?.takeIf { it.isNotBlank() },
                    token = "Bearer $auth"
                )
            }
        }.getOrNull() ?: return emptyList()
        return if (resp.isSuccessful) resp.body().orEmpty() else emptyList()
    }

    suspend fun fetchServerPlays(
        limit: Int = 50,
        offset: Int = 0,
        deviceId: String? = null,
        songId: String? = null
    ): List<StatsSyncEventDto> {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return emptyList()
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.getMusicStatsPlays(
                    limit = limit.coerceIn(1, 100),
                    offset = offset.coerceAtLeast(0),
                    deviceId = deviceId?.takeIf { it.isNotBlank() },
                    songId = songId?.takeIf { it.isNotBlank() },
                    token = "Bearer $auth"
                )
            }
        }.getOrNull() ?: return emptyList()
        return if (resp.isSuccessful) resp.body().orEmpty() else emptyList()
    }

    suspend fun fetchServerDaily(
        fromDate: String,
        toDate: String,
        deviceId: String? = null
    ): List<ServerDailyStatDto> {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return emptyList()
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.getMusicStatsDaily(
                    from = fromDate,
                    to = toDate,
                    deviceId = deviceId?.takeIf { it.isNotBlank() },
                    token = "Bearer $auth"
                )
            }
        }.getOrNull() ?: return emptyList()
        return if (resp.isSuccessful) resp.body().orEmpty() else emptyList()
    }

    /**
     * Streams a server-generated `.json.gz` backup straight to SAF [destUri] without loading into heap.
     */
    suspend fun exportServerBackupToUri(destUri: Uri): Boolean {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return false
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.downloadMusicStatsBackup("Bearer $auth")
            }
        }.getOrNull() ?: return false
        if (classifySyncHttpResponse(resp.code()) == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE) {
            onServerEndpointMissing()
            return false
        }
        val body = resp.body() ?: return false
        if (!resp.isSuccessful) return false
        return runCatching {
            appContext.contentResolver.openOutputStream(destUri)?.use { out ->
                body.byteStream().use { input -> input.copyTo(out) }
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Streams a backup file (`.json` / `.json.gz`, including large 10-40 MB Synker base64 exports)
     * directly from `ContentResolver` to `/api/v1/music/stats/import/synker` via OkHttp MultipartBody
     * without buffering the whole file in heap memory.
     */
    suspend fun uploadSynkerImportFile(
        uri: Uri,
        dryRun: Boolean,
        tzOffsetMin: Int = ActivePlaySessionStopwatch.tzOffsetMinutes(
            System.currentTimeMillis(),
            ZoneId.systemDefault()
        )
    ): ImportReportDto? {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return null

        val filename = resolveDisplayName(uri) ?: "backup.json"
        val declaredSize = resolveFileSize(uri)
        val mediaType = if (filename.endsWith(".gz", ignoreCase = true)) {
            "application/gzip".toMediaType()
        } else {
            "application/json".toMediaType()
        }

        val streamingBody = object : RequestBody() {
            override fun contentType() = mediaType
            override fun contentLength(): Long = declaredSize
            override fun writeTo(sink: BufferedSink) {
                val stream: InputStream = appContext.contentResolver.openInputStream(uri)
                    ?: throw java.io.IOException("Unable to open backup stream")
                stream.use { input -> sink.writeAll(input.source()) }
            }
        }
        val part = MultipartBody.Part.createFormData("file", filename, streamingBody)
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.importSynkerMusicStats(
                    file = part,
                    dryRun = dryRun,
                    tzOffsetMin = tzOffsetMin,
                    token = "Bearer $auth"
                )
            }
        }.getOrNull() ?: return null

        return when (classifySyncHttpResponse(resp.code())) {
            ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> {
                onServerEndpointMissing()
                null
            }
            ServerSyncSupportState.SUPPORTED -> {
                onServerEndpointSupported()
                val report = resp.body()
                if (!dryRun && report != null) {
                    syncMutex.withLock {
                        pullRemoteMusicStatsInternal(base, token, tokenManager)
                        refreshSummaryInternal(base, token, tokenManager)
                    }
                }
                report
            }
            else -> null
        }
    }

    suspend fun forwardLegacySynkerJson(rawJsonBytes: ByteArray): Boolean {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank() || rawJsonBytes.isEmpty()) return false
        val part = MultipartBody.Part.createFormData(
            "file",
            "synker_backup.json",
            rawJsonBytes.toRequestBody("application/json".toMediaType())
        )
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.importSynkerMusicStats(
                    file = part,
                    dryRun = false,
                    tzOffsetMin = ActivePlaySessionStopwatch.tzOffsetMinutes(
                        System.currentTimeMillis(),
                        ZoneId.systemDefault()
                    ),
                    token = "Bearer $auth"
                )
            }
        }.getOrNull() ?: return false
        return when (classifySyncHttpResponse(resp.code())) {
            ServerSyncSupportState.SUPPORTED -> {
                onServerEndpointSupported()
                syncMutex.withLock {
                    pullRemoteMusicStatsInternal(base, token, tokenManager)
                    refreshSummaryInternal(base, token, tokenManager)
                }
                true
            }
            ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> {
                onServerEndpointMissing()
                false
            }
            else -> false
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
    }

    private fun resolveFileSize(uri: Uri): Long {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun hasLocalOrLibraryArtwork(session: LocalPlaySession): Boolean {
        if (backupManager.getArtworkFileForSongKey(session.songKey).exists()) return true
        val cacheMgr = MusicOfflineCacheManager.getInstance(appContext)
        val offlineRec = cacheMgr.offlineRecords.value[session.rawPath]
        if (offlineRec != null && offlineRec.imagePath.isNotBlank()) return true
        if (session.trackId > 0L) {
            val track = MusicLibraryRepository.getInstance().findTrackById(session.trackId)
            if (track != null && track.imagePath.isNotBlank()) return true
        }
        return false
    }

    private suspend fun uploadArtworkBlocking(songKey: String): Boolean {
        val base = ServerHandler.getServerUri(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        val token = tokenManager.accessTokenState.value.orEmpty()
        if (base.isBlank() || token.isBlank()) return false

        val session = statsDb.findSampleSessionForSongKey(songKey)
        val cacheMgr = MusicOfflineCacheManager.getInstance(appContext)
        val libTrack = session?.trackId?.takeIf { it > 0L }?.let {
            MusicLibraryRepository.getInstance().findTrackById(it)
        }
        val imagePath = libTrack?.imagePath?.takeIf { it.isNotBlank() }
            ?: session?.rawPath?.let { cacheMgr.offlineRecords.value[it]?.imagePath }.orEmpty()
        val diskStatsArt = backupManager.getArtworkFileForSongKey(songKey)
        val localBitmap = if (imagePath.isBlank() && diskStatsArt.exists()) {
            BitmapFactory.decodeFile(diskStatsArt.absolutePath)
        } else {
            if (imagePath.isBlank()) return false
            val artUrl = AaxionUrlBuilder.buildMusicArtworkUrl(base, imagePath, token)
            cacheMgr.loadCachedArtworkBitmap(artUrl, 512, 512) ?: run {
                val req = MusicArtworkCache.buildImageRequest(
                    context = appContext,
                    artworkUrl = artUrl,
                    sizePx = 512,
                    allowHardware = false
                )
                val res = runCatching { Coil.imageLoader(appContext).execute(req) }.getOrNull()
                ((res as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
            }
        } ?: return false

        val cropped = centerCropToSquareBitmap(localBitmap, maxSize = 512)
        val bos = ByteArrayOutputStream()
        cropped.compress(Bitmap.CompressFormat.JPEG, 80, bos)
        val jpegBytes = bos.toByteArray()
        if (jpegBytes.isEmpty()) return false

        val uploadUrl = "${ApiEndpoints.url(base, ApiEndpoints.MUSIC_STATS.ARTWORK)}/$songKey"
        val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.uploadMusicStatsArtwork(uploadUrl, body, "Bearer $auth")
            }
        }.getOrNull() ?: return false
        if (resp.isSuccessful) {
            uploadedArtworkKeys.add(songKey)
            persistUploadedArtworkKeys()
        }
        return resp.isSuccessful
    }

    companion object {
        @Volatile
        private var instance: StatsSyncManager? = null

        fun getInstance(context: Context): StatsSyncManager {
            return instance ?: synchronized(this) {
                instance ?: StatsSyncManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
