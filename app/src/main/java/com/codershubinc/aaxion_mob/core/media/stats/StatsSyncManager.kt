package com.codershubinc.aaxion_mob.core.media.stats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.mediasession.centerCropToSquareBitmap
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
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
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.time.LocalDate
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
    val serverSummary: MusicStatsSummaryResponse? = null
)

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
    }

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

    fun onWsHelloSnapshot(serverTimeMs: Long) {
        onServerEndpointSupported()
        scope.launch {
            syncDirtyMusicSessions(forceProbe = true)
            pullRemoteMusicStats(forceProbe = true)
            syncDirtyPlaybackItems(force = true)
            refreshSummaryOnly(forceProbe = true)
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
            val batch = statsDb.getDirtySessions(limit = 200)
            if (batch.isEmpty()) {
                // Even if nothing is dirty yet and sync support is UNKNOWN during forced probe, let summary probe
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
                    if (batch.size < 200) return true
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
        val sinceMs = statsDb.getMeta(MusicStatsDb.META_LAST_MUSIC_PULL_MS)?.toLongOrNull() ?: 0L
        val api = Fetcher.getInstance().getService(base)
        val resp = runCatching {
            tokenManager.withAuthRetry(base, token) { auth ->
                api.pullMusicStats(sinceMs = sinceMs, limit = 500, scope = "user", token = "Bearer $auth")
            }
        }.getOrNull() ?: return

        when (classifySyncHttpResponse(resp.code())) {
            ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> onServerEndpointMissing()
            ServerSyncSupportState.SUPPORTED -> {
                onServerEndpointSupported()
                val body = resp.body() ?: return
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
                        completed = e.completed,
                        dirty = false,
                        syncedListenedMs = e.listenedMs,
                        syncedCounted = e.countedPlay,
                        updatedAtMs = body.serverTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                }
                if (sessions.isNotEmpty()) {
                    statsDb.mergePlaySessions(sessions, markImportedDirty = false)
                }
                val nextWatermark = body.serverTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                statsDb.setMeta(MusicStatsDb.META_LAST_MUSIC_PULL_MS, nextWatermark.toString())
            }
            else -> Unit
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
        if (dirtyMetas.isEmpty() && !force) return

        val identity = DataStoreManager.getOrCreateStatsIdentity(appContext)
        val itemsDto = dirtyMetas.take(100).map { m ->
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
        val prefsDto = PlaybackPrefsDto(
            preferredAudioLang = TrackPreferenceManager.getPreferredAudioLanguage(appContext).orEmpty(),
            preferredSubtitleLang = TrackPreferenceManager.getPreferredSubtitleLanguage(appContext).orEmpty(),
            subtitlesEnabled = TrackPreferenceManager.areSubtitlesEnabled(appContext),
            updatedAtMs = System.currentTimeMillis()
        )
        if (itemsDto.isEmpty()) return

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
                videoDb.markClean(itemsDto.map { it.rawPath })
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

    private fun hasLocalOrLibraryArtwork(session: LocalPlaySession): Boolean {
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
        if (imagePath.isBlank()) return false

        val artUrl = AaxionUrlBuilder.buildMusicArtworkUrl(base, imagePath, token)
        val localBitmap = cacheMgr.loadCachedArtworkBitmap(artUrl, 512, 512) ?: run {
            val req = MusicArtworkCache.buildImageRequest(
                context = appContext,
                artworkUrl = artUrl,
                sizePx = 512,
                allowHardware = false
            )
            val res = runCatching { Coil.imageLoader(appContext).execute(req) }.getOrNull()
            ((res as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        } ?: return false

        val cropped = centerCropToSquareBitmap(localBitmap, maxSize = 512)
        val bos = ByteArrayOutputStream()
        cropped.compress(Bitmap.CompressFormat.JPEG, 85, bos)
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
