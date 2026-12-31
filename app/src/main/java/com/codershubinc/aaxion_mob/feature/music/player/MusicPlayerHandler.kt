package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import android.util.Log
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.ArtworkResolver
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueSession
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager
import com.codershubinc.aaxion_mob.core.media.stats.ActivePlaySessionStopwatch
import com.codershubinc.aaxion_mob.core.media.stats.LocalPlaySession
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.media.stats.TrackedMusicMetadata
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.formatAudioSpecLabel
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Application-scoped Music playback coordinator managing queues, playback state,
 * MediaSession metadata, and the single reused [GlobalAudioEngine] across all screens.
 */
class MusicPlayerHandler private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val engine = GlobalAudioEngine(appContext)
    private val queueController = MusicQueueController()
    private val sessionManager = AaxionMediaSessionManager.getInstance(appContext)
    private val sessionStopwatch = ActivePlaySessionStopwatch()
    private val statsSyncManager by lazy { StatsSyncManager.getInstance(appContext) }

    private var playJob: Job? = null
    private var progressJob: Job? = null

    private var activeBaseUrl: String = ""
    private var activeToken: String = ""
    @Volatile
    private var activeRangeSource: RangeHttpMediaDataSource? = null
    private var autoRetryJob: Job? = null
    private var activeSiblingFiles: List<FileItem>? = null
    private var activeQueueLabel: String = "Music Queue"
    private var lastQueueProgressSyncAt: Long = 0L
    private var lastTrackedPositionMs: Long = 0L
    @Volatile
    private var seekGuardUntilElapsedMs: Long = 0L
    @Volatile
    private var seekGuardTargetMs: Long = -1L

    private val _state = MutableStateFlow(
        MusicPlayerState(isQueueVisible = readQueueVisiblePref())
    )
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val _queueItems = MutableStateFlow<List<MusicQueueEntry>>(emptyList())
    val queueItems: StateFlow<List<MusicQueueEntry>> = _queueItems.asStateFlow()

    init {
        engine.registerFocusCallbacks(
            onPause = { pause() },
            onResume = { play() }
        )
        engine.registerSeekCompleteCallback {
            seekGuardUntilElapsedMs = 0L
            seekGuardTargetMs = -1L
        }
    }

    companion object {
        private const val TAG = "MusicPlayerHandler"
        private const val PREFS_NAME = "aaxion_music_player_prefs"
        private const val KEY_IMMERSIVE_QUEUE_VISIBLE = "immersive_queue_visible"

        internal fun readQueueVisibleFromPrefs(context: Context): Boolean =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IMMERSIVE_QUEUE_VISIBLE, true)

        internal fun writeQueueVisibleToPrefs(context: Context, visible: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_IMMERSIVE_QUEUE_VISIBLE, visible)
                .apply()
        }

        @Volatile
        private var instance: MusicPlayerHandler? = null

        fun getInstance(context: Context): MusicPlayerHandler {
            return instance ?: synchronized(this) {
                instance ?: MusicPlayerHandler(context.applicationContext).also { instance = it }
            }
        }
    }

    private fun readQueueVisiblePref(): Boolean = readQueueVisibleFromPrefs(appContext)

    /**
     * Returns true when an audio playback session (playing, buffering, or paused with an active queue/track)
     * is currently alive and should survive Activity destruction.
     */
    fun hasActiveBackgroundSession(): Boolean {
        val snap = _state.value
        return snap.isVisible && (snap.isPlaying || snap.isBuffering || snap.currentFile != null)
    }

    /**
     * Publishes the persisted last-played track as a paused MediaSession + notification (with artwork
     * and Bluetooth transport controls) when nothing is currently loaded, without auto-playing or
     * promoting a foreground service.
     */
    fun restoreLastPlayedNotificationIfIdle() {
        if (hasActiveBackgroundSession()) {
            publishMediaSession()
            return
        }
        val saved = RecentPlaybackManager.getInstance(appContext).savedAudioQueue.value ?: return
        val item = saved.activeTrack ?: return
        val resolvedBase = ServerHandler.getServerUri(appContext, fallback = activeBaseUrl)
        val resolvedToken = TokenManager.getInstance(appContext).accessTokenState.value.orEmpty()
        val artUrl = when {
            item.imagePath.isNotBlank() && resolvedBase.isNotBlank() ->
                AaxionUrlBuilder.buildMusicArtworkUrl(resolvedBase, item.imagePath, resolvedToken)
            else -> item.artworkUrl?.takeIf { it.isNotBlank() }
        }
        sessionManager.updateForMedia(
            title = item.title,
            subtitle = item.artist.ifBlank { "Aaxion Audio" },
            album = item.album.ifBlank { "Aaxion Library" },
            positionMs = saved.positionMs,
            durationMs = item.durationMs,
            artworkUrl = artUrl,
            isPlaying = false,
            speed = 1.0f,
            canSkipPrevious = true,
            canSkipNext = true
        )
    }

    /**
     * Wakes the audio runtime from a background trigger (notification, Bluetooth, media button,
     * or STICKY service restart) and resumes the active or persisted [SavedAudioQueueSession]
     * or offline library tracks.
     */
    suspend fun wakeAndResumeFromBackground(autoPlay: Boolean = true): Boolean {
        if (hasActiveBackgroundSession()) {
            if (autoPlay && !_state.value.isPlaying) {
                withContext(Dispatchers.Main.immediate) { play() }
            }
            return true
        }

        HttpClientFactory.initialize(appContext)
        ServerHandler.initialize(appContext)
        val tokenManager = TokenManager.getInstance(appContext)
        if (!tokenManager.isInitialized.value) {
            withContext(Dispatchers.IO) { tokenManager.loadInitialTokens() }
        }

        val resolvedBase = ServerHandler.getServerUri(appContext)
        val resolvedToken = if (resolvedBase.isNotBlank()) {
            withContext(Dispatchers.IO) {
                tokenManager.getValidAccessToken(resolvedBase)
            } ?: tokenManager.accessTokenState.value.orEmpty()
        } else {
            tokenManager.accessTokenState.value.orEmpty()
        }

        val savedQueue = RecentPlaybackManager.getInstance(appContext).savedAudioQueue.value
        if (savedQueue != null && savedQueue.items.isNotEmpty()) {
            withContext(Dispatchers.Main.immediate) {
                resumeSavedQueue(
                    session = savedQueue,
                    token = resolvedToken,
                    baseUrl = resolvedBase
                )
                if (!autoPlay) {
                    engine.pauseBeforePrepared = true
                }
            }
            return true
        }

        val offlineTracks = MusicOfflineCacheManager.getInstance(appContext).getOfflineMusicTracks()
        if (offlineTracks.isNotEmpty()) {
            withContext(Dispatchers.Main.immediate) {
                playMusicQueue(
                    tracks = offlineTracks,
                    startIndex = 0,
                    shuffle = false,
                    token = resolvedToken,
                    baseUrl = resolvedBase,
                    queueLabel = "Offline Music"
                )
                if (!autoPlay) {
                    engine.pauseBeforePrepared = true
                }
            }
            return true
        }

        return false
    }

    fun playMusicTrack(
        track: MusicTrack,
        token: String,
        baseUrl: String
    ) {
        playMusicQueue(
            tracks = listOf(track),
            startIndex = 0,
            shuffle = false,
            token = token,
            baseUrl = baseUrl
        )
    }

    fun playMusicQueue(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        token: String,
        baseUrl: String,
        queueLabel: String = "Music Library Queue",
        initialPositionMs: Long = 0L
    ) {
        if (tracks.isEmpty()) return
        val effectiveBase = ServerHandler.getServerUri(appContext, fallback = baseUrl)
        activeBaseUrl = effectiveBase
        activeToken = token
        activeSiblingFiles = null
        activeQueueLabel = queueLabel

        val idx = queueController.setMusicQueue(tracks, startIndex, shuffle)
        if (idx < 0) return

        publishQueueState()
        _state.update {
            it.copy(
                isShuffle = queueController.isShuffled,
                queueSize = queueController.size,
                queueIndex = idx
            )
        }
        saveFullQueueSession(positionMs = initialPositionMs)
        queueController.currentMusicTrack()?.let { target ->
            loadMusicTrack(target, effectiveBase, token, initialSeekMs = initialPositionMs)
        }
    }

    fun playAudioQueue(
        files: List<FileItem>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        token: String = "",
        baseUrl: String = "",
        siblingFiles: List<FileItem>? = files,
        queueLabel: String = "Drive Audio Queue",
        initialPositionMs: Long = 0L
    ) {
        if (files.isEmpty()) return
        val effectiveBase = ServerHandler.getServerUri(appContext, fallback = baseUrl)
        activeBaseUrl = effectiveBase
        activeToken = token
        activeSiblingFiles = siblingFiles
        activeQueueLabel = queueLabel

        val idx = queueController.setFileQueue(files, startIndex, shuffle)
        if (idx < 0) return

        publishQueueState()
        _state.update {
            it.copy(
                isShuffle = queueController.isShuffled,
                queueSize = queueController.size,
                queueIndex = idx
            )
        }
        saveFullQueueSession(positionMs = initialPositionMs)
        queueController.currentFileItem()?.let { target ->
            loadAudioFileInternal(
                file = target,
                streamUrl = target.buildStreamUrl(effectiveBase, token),
                token = token,
                baseUrl = effectiveBase,
                siblingFiles = siblingFiles,
                initialSeekMs = initialPositionMs
            )
        }
    }

    fun playAudioFile(
        file: FileItem,
        streamUrl: String,
        token: String? = null,
        baseUrl: String? = null,
        siblingFiles: List<FileItem>? = null,
        artworkUrlOverride: String? = null,
        displayTitle: String? = null,
        displayArtist: String? = null,
        displayAlbum: String? = null
    ) {
        val resolvedBase = ServerHandler.getServerUri(appContext, fallback = baseUrl ?: extractBaseUrl(streamUrl))
        val resolvedTkn = token ?: extractToken(streamUrl)
        activeBaseUrl = resolvedBase
        activeToken = resolvedTkn
        activeSiblingFiles = siblingFiles
        activeQueueLabel = file.path.substringBeforeLast('/')
            .substringAfterLast('/')
            .ifBlank { "Drive Audio Queue" }

        val audioSiblings = siblingFiles?.filter { it.isAudio }.orEmpty()
        val matchingIdx = audioSiblings.indexOfFirst { it.rawPath == file.rawPath }
        val queueSource = if (matchingIdx >= 0) audioSiblings else listOf(file)
        val startIdx = if (matchingIdx >= 0) matchingIdx else 0

        queueController.setFileQueue(queueSource, startIdx, shuffle = false)
        publishQueueState()
        _state.update {
            it.copy(
                isShuffle = false,
                queueSize = queueController.size,
                queueIndex = queueController.currentIndex
            )
        }
        saveFullQueueSession(positionMs = 0L)

        loadAudioFileInternal(
            file = file,
            streamUrl = streamUrl,
            token = resolvedTkn,
            baseUrl = resolvedBase,
            siblingFiles = siblingFiles,
            artworkUrlOverride = artworkUrlOverride,
            displayTitle = displayTitle,
            displayArtist = displayArtist,
            displayAlbum = displayAlbum
        )
    }

    /**
     * Restores a previously saved [SavedAudioQueueSession] cleanly at its exact track index
     * and playback timestamp so Continue Playing resumes right where playback left off.
     */
    fun resumeSavedQueue(
        session: SavedAudioQueueSession,
        token: String,
        baseUrl: String
    ) {
        if (session.items.isEmpty()) return
        val safeIdx = session.currentIndex.coerceIn(0, session.items.size - 1)
        val hasLibraryTracks = session.items.all { it.isLibraryTrack && it.id != null }

        if (hasLibraryTracks) {
            val offlineRecordsMap = MusicOfflineCacheManager.getInstance(appContext).offlineRecords.value
            val musicTracks = session.items.mapNotNull { item ->
                val trackId = item.id ?: return@mapNotNull null
                val offlineTrack = offlineRecordsMap[item.rawPath]?.toMusicTrack()
                offlineTrack ?: MusicTrack(
                    id = trackId,
                    title = item.title,
                    artist = item.artist,
                    album = item.album,
                    duration = item.durationMs / 1000.0,
                    releaseYear = 0,
                    filePath = item.rawPath,
                    ytUri = "",
                    imagePath = item.imagePath,
                    size = item.size,
                    createdAt = ""
                )
            }
            if (musicTracks.isNotEmpty()) {
                playMusicQueue(
                    tracks = musicTracks,
                    startIndex = safeIdx,
                    shuffle = false,
                    token = token,
                    baseUrl = baseUrl,
                    queueLabel = session.queueLabel,
                    initialPositionMs = session.positionMs
                )
                return
            }
        }

        val files = session.items.map { item ->
            FileItem(
                name = item.rawPath.substringAfterLast('/').ifBlank { item.title },
                isDir = false,
                size = item.size,
                path = item.rawPath,
                rawPath = item.rawPath
            )
        }
        playAudioQueue(
            files = files,
            startIndex = safeIdx,
            shuffle = false,
            token = token,
            baseUrl = baseUrl,
            siblingFiles = null,
            queueLabel = session.queueLabel,
            initialPositionMs = session.positionMs
        )
    }

    fun playQueueAtIndex(index: Int) {
        if (!queueController.selectIndex(index)) return
        _state.update { it.copy(queueIndex = index) }
        saveFullQueueSession(positionMs = 0L)
        val liveBase = ServerHandler.getServerUri(appContext, fallback = activeBaseUrl)
        activeBaseUrl = liveBase
        when (val item = queueController.itemAt(index)) {
            is ActiveAudioItem.LibraryTrack -> {
                loadMusicTrack(item.track, liveBase, activeToken)
            }
            is ActiveAudioItem.DriveAudioFile -> {
                loadAudioFileInternal(
                    file = item.file,
                    streamUrl = item.file.buildStreamUrl(liveBase, activeToken),
                    token = activeToken,
                    baseUrl = liveBase,
                    siblingFiles = activeSiblingFiles
                )
            }
            null -> Unit
        }
    }

    fun toggleShuffle() {
        if (queueController.isEmpty()) return
        val newShuffle = queueController.toggleShuffle()
        _state.update {
            it.copy(
                isShuffle = newShuffle,
                queueIndex = queueController.currentIndex,
                queueSize = queueController.size
            )
        }
        publishQueueState()
        saveFullQueueSession(positionMs = _state.value.currentPositionMs)
    }

    /**
     * Reorders an item in the live playing queue without interrupting active playback.
     */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (!queueController.moveItem(fromIndex, toIndex)) return
        _state.update {
            it.copy(
                queueIndex = queueController.currentIndex,
                queueSize = queueController.size
            )
        }
        publishQueueState()
        saveFullQueueSession(positionMs = _state.value.currentPositionMs)
    }

    /**
     * Moves a queued item so it plays immediately after the currently active track.
     */
    fun playQueueItemNext(index: Int) {
        if (!queueController.moveToNext(index)) return
        _state.update {
            it.copy(
                queueIndex = queueController.currentIndex,
                queueSize = queueController.size
            )
        }
        publishQueueState()
        saveFullQueueSession(positionMs = _state.value.currentPositionMs)
    }

    /**
     * Removes an entry from the live queue, switching tracks only if removing the playing item.
     */
    fun removeQueueItem(index: Int) {
        when (queueController.removeItemAt(index)) {
            MusicQueueController.QueueRemoveOutcome.NO_OP -> Unit
            MusicQueueController.QueueRemoveOutcome.QUEUE_EMPTIED -> close()
            MusicQueueController.QueueRemoveOutcome.UPDATED_INACTIVE -> {
                _state.update {
                    it.copy(
                        queueIndex = queueController.currentIndex,
                        queueSize = queueController.size
                    )
                }
                publishQueueState()
                saveFullQueueSession(positionMs = _state.value.currentPositionMs)
            }
            MusicQueueController.QueueRemoveOutcome.SWITCHED_ACTIVE -> {
                _state.update {
                    it.copy(
                        queueIndex = queueController.currentIndex,
                        queueSize = queueController.size
                    )
                }
                publishQueueState()
                playQueueAtIndex(queueController.currentIndex)
            }
        }
    }

    /**
     * Enqueues [track] right after the active track (or starts playing if idle).
     */
    fun playNextInQueue(track: MusicTrack, token: String, baseUrl: String) {
        activeBaseUrl = baseUrl
        activeToken = token
        val startNow = queueController.enqueuePlayNext(track)
        if (startNow) {
            playMusicTrack(track, token, baseUrl)
        } else {
            _state.update {
                it.copy(
                    queueIndex = queueController.currentIndex,
                    queueSize = queueController.size
                )
            }
            publishQueueState()
            saveFullQueueSession(positionMs = _state.value.currentPositionMs)
        }
    }

    /**
     * Appends [track] to the end of the active queue (or starts playing if idle).
     */
    fun addToQueue(track: MusicTrack, token: String, baseUrl: String) {
        activeBaseUrl = baseUrl
        activeToken = token
        val startNow = queueController.enqueueAddToEnd(track)
        if (startNow) {
            playMusicTrack(track, token, baseUrl)
        } else {
            _state.update {
                it.copy(
                    queueIndex = queueController.currentIndex,
                    queueSize = queueController.size
                )
            }
            publishQueueState()
            saveFullQueueSession(positionMs = _state.value.currentPositionMs)
        }
    }

    /**
     * Starts playing a custom [MusicPlaylist].
     */
    fun playPlaylist(playlist: MusicPlaylist, token: String, baseUrl: String) {
        val tracks = playlist.toMusicTracks()
        if (tracks.isEmpty()) return
        playMusicQueue(
            tracks = tracks,
            startIndex = 0,
            shuffle = false,
            token = token,
            baseUrl = baseUrl,
            queueLabel = playlist.name
        )
    }

    /**
     * Returns lightweight [SavedAudioQueueTrack] snapshot of the active queue for saving as a playlist.
     */
    fun currentQueueForPlaylist(): List<com.codershubinc.aaxion_mob.core.media.SavedAudioQueueTrack> {
        return queueController.toSavedQueueTracks(activeBaseUrl, activeToken, activeSiblingFiles)
    }

    /**
     * Toggles offline download/removal for the currently active library track.
     */
    fun toggleCurrentTrackOffline() {
        toggleQueueItemOffline(queueController.currentIndex)
    }

    /**
     * Toggles offline download/removal for the library track at [index] in the queue.
     */
    fun toggleQueueItemOffline(index: Int) {
        val item = queueController.itemAt(index) as? ActiveAudioItem.LibraryTrack ?: return
        if (activeBaseUrl.isBlank() || activeToken.isBlank()) return
        MusicOfflineCacheManager.getInstance(appContext).toggleOfflineTrack(
            track = item.track,
            baseUrl = activeBaseUrl,
            token = activeToken
        )
    }

    fun hasNextTrack(): Boolean = queueController.hasNext(_state.value.isLooping)

    fun hasPreviousTrack(): Boolean = queueController.hasPrevious()

    fun playNext() {
        val nextIdx = queueController.advanceNext(_state.value.isLooping) ?: return
        playQueueAtIndex(nextIdx)
    }

    fun playPrevious() {
        if (queueController.isEmpty()) return
        if (_state.value.currentPositionMs > 3000L) {
            seekTo(0L)
            return
        }
        val prevIdx = queueController.stepPrevious() ?: return
        playQueueAtIndex(prevIdx)
    }

    fun togglePlayPause() {
        if (engine.isCurrentlyPlaying() || (_state.value.isBuffering && !engine.pauseBeforePrepared)) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        pauseCompetingVideoPlayers()
        if (engine.start()) {
            val (preMidnight, activeSession) = sessionStopwatch.tick(
                isPlaying = true,
                durationMs = _state.value.durationMs
            )
            persistStatsAsync(preMidnight, forceSyncNow = true)
            activeSession?.let {
                statsSyncManager.wsClient.sendLiveTick(
                    session = it,
                    playbackStatus = "Playing",
                    positionMs = _state.value.currentPositionMs,
                    artworkUrlOrPath = _state.value.artworkUrl,
                    forceImmediate = true
                )
            }
            _state.update { it.copy(isPlaying = true) }
            MusicBackgroundPrefs.setWasPlayingBeforeKill(appContext, true)
            publishMediaSession()
            val cur = _state.value
            MusicPlaybackService.startOrUpdate(
                context = appContext,
                title = cur.displayTitle ?: "Aaxion Audio",
                subtitle = cur.displayArtist ?: "Playing",
                isPlaying = true
            )
            startProgressTracker()
        }
    }

    fun pause() {
        autoRetryJob?.cancel()
        autoRetryJob = null
        engine.pause()
        stopProgressTracker()
        MusicBackgroundPrefs.setWasPlayingBeforeKill(appContext, false)
        val curPos = _state.value.currentPositionMs
        val curDur = _state.value.durationMs
        val isCompletedPos = curDur > 0L && curPos >= (curDur * 0.90).toLong()
        finalizeActiveStatsSession(
            markCompleted = isCompletedPos,
            closeSession = false,
            playbackStatus = "Paused",
            positionMs = curPos
        )
        _state.update { it.copy(isPlaying = false) }
        persistQueueProgressNow(force = true)
        publishMediaSession()
        MusicPlaybackService.detachOnPause(appContext)
    }

    fun seekTo(positionMs: Long) {
        val clamped = engine.seekTo(positionMs, _state.value.durationMs)
        seekGuardTargetMs = clamped
        seekGuardUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + 800L
        lastTrackedPositionMs = clamped
        val (preMidnight, activeSession) = sessionStopwatch.tick(
            isPlaying = _state.value.isPlaying,
            durationMs = _state.value.durationMs
        )
        persistStatsAsync(preMidnight, forceSyncNow = true)
        activeSession?.let {
            statsSyncManager.wsClient.sendLiveTick(
                session = it,
                playbackStatus = if (_state.value.isPlaying) "Playing" else "Paused",
                positionMs = clamped,
                artworkUrlOrPath = _state.value.artworkUrl,
                forceImmediate = true
            )
        }
        _state.update { it.copy(currentPositionMs = clamped) }
        persistQueueProgressNow(force = true)
        publishMediaSession()
    }

    fun seekRelative(offsetMs: Long) {
        seekTo(_state.value.currentPositionMs + offsetMs)
    }

    fun toggleLoop() {
        val newLoop = !_state.value.isLooping
        engine.setLooping(newLoop)
        _state.update { it.copy(isLooping = newLoop) }
    }

    @Volatile
    private var lastNonZeroVolume: Float = 0.75f

    @Volatile
    private var currentVolume: Float = 0.75f

    @Volatile
    private var isMutedState: Boolean = false

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        currentVolume = clamped
        if (clamped > 0f) {
            lastNonZeroVolume = clamped
            isMutedState = false
        }
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        if (audioManager != null) {
            val max = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = kotlin.math.round(clamped * max).toInt().coerceIn(0, max)
            runCatching { audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, target, 0) }
        }
    }

    fun adjustVolume(delta: Float) {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        val base = if (audioManager != null) {
            val max = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
        } else {
            currentVolume
        }
        setVolume((base + delta).coerceIn(0f, 1f))
    }

    fun setMuted(muted: Boolean) {
        if (muted == isMutedState) return
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        if (muted) {
            if (audioManager != null) {
                val max = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val cur = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
                if (cur > 0f) lastNonZeroVolume = cur
                runCatching { audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 0, 0) }
            }
            isMutedState = true
        } else {
            isMutedState = false
            setVolume(lastNonZeroVolume.coerceIn(0.05f, 1f))
        }
    }

    fun toggleMute() {
        setMuted(!isMutedState)
    }

    fun setRepeatMode(mode: String) {
        val normalized = mode.trim().lowercase()
        val loopOne = normalized == "one"
        engine.setLooping(loopOne)
        _state.update { it.copy(isLooping = loopOne) }
    }

    fun setShuffleEnabled(enabled: Boolean) {
        if (queueController.isShuffled != enabled) {
            toggleShuffle()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        engine.setSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
        publishMediaSession()
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
        val current = _state.value.playbackSpeed
        val nextIdx = (speeds.indexOf(current) + 1).let { if (it in speeds.indices) it else 0 }
        setPlaybackSpeed(speeds[nextIdx])
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { it.copy(isExpanded = expanded) }
    }

    fun toggleExpanded() {
        _state.update { it.copy(isExpanded = !it.isExpanded) }
    }

    fun setImmersiveQueueVisible(visible: Boolean) {
        writeQueueVisibleToPrefs(appContext, visible)
        _state.update { it.copy(isQueueVisible = visible) }
    }

    fun toggleImmersiveQueue() {
        setImmersiveQueueVisible(!_state.value.isQueueVisible)
    }

    fun syncArtworkIfAvailable(siblingFiles: List<FileItem>, baseUrl: String, token: String) {
        val current = _state.value.currentFile ?: return
        if (_state.value.artworkUrl == null) {
            val art = ArtworkResolver.findArtworkUrl(current, siblingFiles, baseUrl, token)
            if (art != null) {
                _state.update { it.copy(artworkUrl = art) }
                publishMediaSession()
            }
        }
    }

    fun flushStatsNow() {
        finalizeActiveStatsSession(
            markCompleted = false,
            closeSession = false,
            playbackStatus = if (_state.value.isPlaying) "Playing" else "Paused",
            positionMs = _state.value.currentPositionMs
        )
    }

    fun close() {
        persistQueueProgressNow(force = true)
        finalizeActiveStatsSession(
            markCompleted = false,
            closeSession = true,
            playbackStatus = "Stopped",
            positionMs = _state.value.currentPositionMs
        )
        playJob?.cancel()
        playJob = null
        autoRetryJob?.cancel()
        autoRetryJob = null
        stopProgressTracker()
        activeRangeSource = null
        engine.stopAndReset()
        queueController.clear()
        _queueItems.value = emptyList()
        _state.update { MusicPlayerState(isQueueVisible = readQueueVisiblePref()) }
        MusicBackgroundPrefs.setWasPlayingBeforeKill(appContext, false)
        if (RecentPlaybackManager.getInstance(appContext).savedAudioQueue.value?.activeTrack != null) {
            restoreLastPlayedNotificationIfIdle()
            MusicPlaybackService.detachOnPause(appContext)
        } else {
            sessionManager.clear()
            MusicPlaybackService.stopAndClear(appContext)
        }
    }

    fun release() {
        persistQueueProgressNow(force = true)
        finalizeActiveStatsSession(
            markCompleted = false,
            closeSession = true,
            playbackStatus = "Stopped",
            positionMs = _state.value.currentPositionMs
        )
        playJob?.cancel()
        playJob = null
        autoRetryJob?.cancel()
        autoRetryJob = null
        stopProgressTracker()
        engine.release()
        queueController.clear()
        _queueItems.value = emptyList()
        _state.update { MusicPlayerState(isQueueVisible = readQueueVisiblePref()) }
        MusicBackgroundPrefs.setWasPlayingBeforeKill(appContext, false)
        if (RecentPlaybackManager.getInstance(appContext).savedAudioQueue.value?.activeTrack != null) {
            restoreLastPlayedNotificationIfIdle()
            MusicPlaybackService.detachOnPause(appContext)
        } else {
            sessionManager.clear()
            MusicPlaybackService.stopAndClear(appContext)
        }
    }

    private fun loadMusicTrack(
        track: MusicTrack,
        baseUrl: String,
        token: String,
        initialSeekMs: Long = 0L
    ) {
        val artworkUrl = if (track.imagePath.isNotBlank()) {
            AaxionUrlBuilder.buildMusicArtworkUrl(baseUrl, track.imagePath, token)
        } else null
        loadAudioFileInternal(
            file = track.toFileItem(),
            streamUrl = AaxionUrlBuilder.buildMusicStreamUrl(baseUrl, track.id, token),
            token = token,
            baseUrl = baseUrl,
            siblingFiles = null,
            artworkUrlOverride = artworkUrl,
            displayTitle = track.displayTitle,
            displayArtist = track.displayArtist,
            displayAlbum = track.album,
            musicTrackId = track.id,
            subsPath = track.subsPath,
            ytUri = track.ytUri,
            initialSeekMs = initialSeekMs
        )
    }

    private fun loadAudioFileInternal(
        file: FileItem,
        streamUrl: String,
        token: String?,
        baseUrl: String?,
        siblingFiles: List<FileItem>?,
        artworkUrlOverride: String? = null,
        displayTitle: String? = null,
        displayArtist: String? = null,
        displayAlbum: String? = null,
        musicTrackId: Long? = null,
        subsPath: String = "",
        ytUri: String = "",
        initialSeekMs: Long = 0L
    ) {
        // Cancel any previous load & synchronously reset global MediaPlayer so only 1 stream can prepare/play
        playJob?.cancel()
        autoRetryJob?.cancel()
        autoRetryJob = null
        stopProgressTracker()
        finalizeActiveStatsSession(
            markCompleted = false,
            closeSession = true,
            playbackStatus = "Stopped",
            positionMs = _state.value.currentPositionMs
        )
        val sessionToken = engine.beginNewGenerationAndReset()
        pauseCompetingVideoPlayers()

        playJob = scope.launch {
            val offlineCache = MusicOfflineCacheManager.getInstance(appContext)
            val localCachedUri = offlineCache.resolvePlayableUriOrRemote(file.rawPath, "")
            val hasLocalCache = localCachedUri.isNotBlank()
            val effectiveBase = ServerHandler.getServerUri(appContext, fallback = baseUrl ?: extractBaseUrl(streamUrl))
            val tokenManager = TokenManager.getInstance(appContext)
            val fallbackToken = token?.takeIf { it.isNotBlank() } ?: extractToken(streamUrl)
            val effectiveToken = if (hasLocalCache || effectiveBase.isBlank()) {
                tokenManager.accessTokenState.value?.takeIf { it.isNotBlank() } ?: fallbackToken
            } else {
                withContext(Dispatchers.IO) {
                    tokenManager.getValidAccessToken(effectiveBase)?.takeIf { it.isNotBlank() }
                } ?: tokenManager.accessTokenState.value?.takeIf { it.isNotBlank() }
                    ?: fallbackToken
            }
            if (effectiveToken.isNotBlank()) {
                activeToken = effectiveToken
            }
            val effectiveStreamUrl = if (hasLocalCache) {
                localCachedUri
            } else {
                rewriteStreamUrlToken(
                    url = ServerHandler.rewriteUrlToActive(streamUrl, effectiveBase),
                    token = effectiveToken
                )
            }

            val omdb = OmdbMetadataCacheDb.getInstance(appContext).get(file.rawPath)
            val cachedOfflineRecord = offlineCache.offlineRecords.value[file.rawPath]
            val parsed = MediaTitleParser.parse(file.name)
            val cleanTitle = displayTitle
                ?: cachedOfflineRecord?.title?.takeIf { it.isNotBlank() }
                ?: parsed.getFormattedTitle(omdb?.title)
                ?: omdb?.title
                ?: file.displayName(40)
            val resolvedArt = artworkUrlOverride
                ?: cachedOfflineRecord?.imagePath?.takeIf { it.isNotBlank() }?.let { img ->
                    AaxionUrlBuilder.buildMusicArtworkUrl(effectiveBase, img, effectiveToken)
                }
                ?: omdb?.posterUrl
                ?: if (effectiveBase.isNotEmpty()) {
                    ArtworkResolver.findArtworkUrl(file, siblingFiles, effectiveBase, effectiveToken)
                } else null
            val cleanArtist = displayArtist
                ?: cachedOfflineRecord?.artist?.takeIf { it.isNotBlank() }
                ?: omdb?.year?.takeIf { it.isNotBlank() }?.let { "$it • Aaxion Audio" }
                ?: "Audio • Aaxion Player"
            val cleanAlbum = displayAlbum
                ?: cachedOfflineRecord?.album?.takeIf { it.isNotBlank() }
                ?: omdb?.genre?.takeIf { it.isNotBlank() && it != "N/A" }
                ?: "Aaxion Library"

            val codec = file.extension.uppercase().ifBlank { "AUDIO" }
            val initialSpec = formatAudioSpecLabel(codec)

            if (!isActive || engine.generation.get() != sessionToken) return@launch

            _state.update {
                it.copy(
                    currentFile = file,
                    streamUrl = effectiveStreamUrl,
                    artworkUrl = resolvedArt,
                    isPlaying = false,
                    isBuffering = true,
                    playbackSpeed = it.playbackSpeed,
                    currentPositionMs = initialSeekMs,
                    durationMs = 0L,
                    bufferedFraction = if (effectiveStreamUrl.startsWith("http://") || effectiveStreamUrl.startsWith("https://")) 0f else 1f,
                    isExpanded = it.isExpanded,
                    isVisible = true,
                    errorMessage = null,
                    displayTitle = cleanTitle,
                    displayArtist = cleanArtist,
                    displayAlbum = cleanAlbum,
                    musicTrackId = musicTrackId,
                    subsPath = subsPath,
                    ytUri = ytUri,
                    audioSpecLabel = initialSpec
                )
            }
            lastTrackedPositionMs = initialSeekMs
            val statsArtist = displayArtist?.takeIf { it.isNotBlank() }
                ?: cachedOfflineRecord?.artist?.takeIf { it.isNotBlank() }
                ?: ""
            val newStatsSession = sessionStopwatch.startNewSession(
                meta = TrackedMusicMetadata(
                    trackId = musicTrackId ?: cachedOfflineRecord?.id ?: 0L,
                    rawPath = file.rawPath,
                    title = cleanTitle,
                    rawArtist = statsArtist,
                    album = cleanAlbum,
                    durationMs = cachedOfflineRecord?.durationSec?.let { (it * 1000.0).toLong().coerceAtLeast(0L) } ?: 0L
                ),
                startPlaying = false
            )
            statsSyncManager.wsClient.sendLiveTick(
                session = newStatsSession,
                playbackStatus = "Buffering",
                positionMs = initialSeekMs,
                artworkUrlOrPath = resolvedArt,
                forceImmediate = true
            )
            publishMediaSession()

            if (!isActive || engine.generation.get() != sessionToken) return@launch

            val effectivePlayableUrl = if (hasLocalCache) localCachedUri else effectiveStreamUrl

            prepareEngineWithAuthRetry(
                sessionToken = sessionToken,
                file = file,
                playableUrl = effectivePlayableUrl,
                effectiveBase = effectiveBase,
                authToken = effectiveToken,
                cleanTitle = cleanTitle,
                cleanArtist = cleanArtist,
                initialSeekMs = initialSeekMs,
                allowAuthRetry = true,
                autoRetryAttempt = 0
            )
        }
    }

    private suspend fun prepareEngineWithAuthRetry(
        sessionToken: Long,
        file: FileItem,
        playableUrl: String,
        effectiveBase: String,
        authToken: String,
        cleanTitle: String,
        cleanArtist: String,
        initialSeekMs: Long,
        allowAuthRetry: Boolean,
        autoRetryAttempt: Int = 0
    ) {
        var currentUrl = playableUrl
        var currentToken = authToken
        var canRetryAuth = allowAuthRetry
        var rangeSource: RangeHttpMediaDataSource? = null

        val isHttpStream = currentUrl.startsWith("http://") || currentUrl.startsWith("https://")
        activeRangeSource = null
        if (isHttpStream) {
            while (true) {
                if (engine.generation.get() != sessionToken) return

                lateinit var candidate: RangeHttpMediaDataSource
                candidate = RangeHttpMediaDataSource(
                    streamUrl = currentUrl,
                    authToken = currentToken,
                    knownFileSize = file.size,
                    onBufferingChanged = { buffering ->
                        if (engine.generation.get() == sessionToken) {
                            _state.update { cur ->
                                if (cur.isBuffering == buffering) cur
                                else cur.copy(isBuffering = buffering)
                            }
                        }
                    },
                    onBufferProgressChanged = {
                        if (engine.generation.get() == sessionToken && activeRangeSource === candidate) {
                            _state.update { cur ->
                                val nextBuf = candidate.bufferedFraction(cur.currentPositionMs, cur.durationMs)
                                if (kotlin.math.abs(cur.bufferedFraction - nextBuf) < 0.004f) cur
                                else cur.copy(bufferedFraction = nextBuf)
                            }
                        }
                    },
                    endpointResolver = {
                        val latestBase = ServerHandler.getServerUri(appContext, fallback = effectiveBase)
                        val latestTok = TokenManager.getInstance(appContext).accessTokenState.value
                            ?.takeIf { it.isNotBlank() }
                            ?: currentToken
                        val nextUrl = if (latestBase.isNotBlank()) {
                            rewriteStreamUrlToken(
                                url = ServerHandler.rewriteUrlToActive(currentUrl, latestBase),
                                token = latestTok
                            )
                        } else {
                            currentUrl
                        }
                        nextUrl to latestTok
                    }
                )
                val warmResult = withContext(Dispatchers.IO) {
                    candidate.warmInitialChunk()
                }
                if (engine.generation.get() != sessionToken) {
                    runCatching { candidate.close() }
                    return
                }

                when (warmResult) {
                    is RangeWarmResult.Ready -> {
                        rangeSource = candidate
                        activeRangeSource = candidate
                        break
                    }
                    is RangeWarmResult.HttpError -> {
                        runCatching { candidate.close() }
                        if (warmResult.code == 401 && canRetryAuth && effectiveBase.isNotBlank()) {
                            canRetryAuth = false
                            val refreshedToken = withContext(Dispatchers.IO) {
                                TokenManager.getInstance(appContext).handleUnauthorizedAndRegenerate(effectiveBase)
                            }
                            if (!refreshedToken.isNullOrBlank() && engine.generation.get() == sessionToken) {
                                currentToken = refreshedToken
                                activeToken = refreshedToken
                                currentUrl = rewriteStreamUrlToken(currentUrl, refreshedToken)
                                _state.update { it.copy(streamUrl = currentUrl, isBuffering = true, errorMessage = null) }
                                continue
                            }
                        }
                        if (isRetryableAudioHttpStatus(warmResult.code) &&
                            scheduleAudioAutoRetry(
                                sessionToken = sessionToken,
                                file = file,
                                playableUrl = currentUrl,
                                effectiveBase = effectiveBase,
                                authToken = currentToken,
                                cleanTitle = cleanTitle,
                                cleanArtist = cleanArtist,
                                initialSeekMs = initialSeekMs,
                                autoRetryAttempt = autoRetryAttempt,
                                reason = warmResult.detail
                            )
                        ) {
                            return
                        }
                        val errMsg = if (warmResult.code == 401) {
                            "Session expired (HTTP 401). Please sign in again."
                        } else {
                            "Stream failed (${warmResult.detail})"
                        }
                        _state.update {
                            it.copy(isBuffering = false, isPlaying = false, errorMessage = errMsg)
                        }
                        publishMediaSession()
                        return
                    }
                    is RangeWarmResult.Failure -> {
                        runCatching { candidate.close() }
                        if (scheduleAudioAutoRetry(
                                sessionToken = sessionToken,
                                file = file,
                                playableUrl = currentUrl,
                                effectiveBase = effectiveBase,
                                authToken = currentToken,
                                cleanTitle = cleanTitle,
                                cleanArtist = cleanArtist,
                                initialSeekMs = initialSeekMs,
                                autoRetryAttempt = autoRetryAttempt,
                                reason = warmResult.detail
                            )
                        ) {
                            return
                        }
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Stream error: ${warmResult.detail}"
                            )
                        }
                        publishMediaSession()
                        return
                    }
                }
            }
        }

        try {
            engine.prepareAndPlay(
                sessionToken = sessionToken,
                file = file,
                streamUrl = currentUrl,
                authToken = currentToken,
                isLooping = _state.value.isLooping,
                playbackSpeed = _state.value.playbackSpeed,
                initialSeekMs = initialSeekMs,
                rangeDataSource = rangeSource,
                onPrepared = { durMs, specLabel, autoStarted ->
                    val effectivePos = if (initialSeekMs > 0L && (durMs <= 0L || initialSeekMs < durMs)) {
                        initialSeekMs
                    } else 0L
                    lastTrackedPositionMs = effectivePos
                    val (preMidnight, preparedSession) = sessionStopwatch.tick(
                        isPlaying = autoStarted,
                        durationMs = durMs
                    )
                    persistStatsAsync(preMidnight, forceSyncNow = true)
                    preparedSession?.let {
                        statsSyncManager.wsClient.sendLiveTick(
                            session = it,
                            playbackStatus = if (autoStarted) "Playing" else "Paused",
                            positionMs = effectivePos,
                            artworkUrlOrPath = _state.value.artworkUrl,
                            forceImmediate = true
                        )
                    }
                    _state.update {
                        rangeSource?.setDurationMs(durMs)
                        val bufFrac = rangeSource?.bufferedFraction(effectivePos, durMs)
                            ?: if (isHttpStream) it.bufferedFraction else 1f
                        it.copy(
                            isBuffering = false,
                            isPlaying = autoStarted,
                            currentPositionMs = effectivePos,
                            durationMs = durMs,
                            bufferedFraction = bufFrac,
                            audioSpecLabel = specLabel.ifEmpty { it.audioSpecLabel }
                        )
                    }
                    persistQueueProgressNow(force = true, explicitDurationMs = durMs)
                    publishMediaSession()
                    MusicBackgroundPrefs.setWasPlayingBeforeKill(appContext, autoStarted)
                    if (autoStarted) {
                        MusicPlaybackService.startOrUpdate(
                            context = appContext,
                            title = cleanTitle,
                            subtitle = cleanArtist,
                            isPlaying = true
                        )
                        startProgressTracker()
                    }
                },
                onBufferingChanged = { buffering ->
                    if (engine.generation.get() == sessionToken) {
                        _state.update { cur ->
                            if (cur.isBuffering == buffering) cur
                            else cur.copy(isBuffering = buffering)
                        }
                    }
                },
                onCompletion = {
                    val curSnap = _state.value
                    val livePos = curSnap.currentPositionMs.coerceAtLeast(lastTrackedPositionMs)
                    if (isPrematureAudioCompletion(livePos, curSnap.durationMs, isHttpStream) &&
                        autoRetryAttempt < 2 &&
                        scheduleAudioAutoRetry(
                            sessionToken = sessionToken,
                            file = file,
                            playableUrl = currentUrl,
                            effectiveBase = effectiveBase,
                            authToken = currentToken,
                            cleanTitle = cleanTitle,
                            cleanArtist = cleanArtist,
                            initialSeekMs = livePos,
                            autoRetryAttempt = autoRetryAttempt,
                            reason = "premature completion at ${livePos}ms/${curSnap.durationMs}ms"
                        )
                    ) {
                        return@prepareAndPlay
                    }

                    if (!_state.value.isLooping && hasNextTrack()) {
                        finalizeActiveStatsSession(
                            markCompleted = true,
                            closeSession = true,
                            playbackStatus = "Stopped",
                            positionMs = _state.value.durationMs
                        )
                        playNext()
                    } else if (!_state.value.isLooping) {
                        stopProgressTracker()
                        finalizeActiveStatsSession(
                            markCompleted = true,
                            closeSession = false,
                            playbackStatus = "Stopped",
                            positionMs = _state.value.durationMs
                        )
                        _state.update { it.copy(isPlaying = false, currentPositionMs = it.durationMs) }
                        persistQueueProgressNow(force = true)
                        publishMediaSession()
                        MusicPlaybackService.detachOnPause(appContext)
                    }
                },
                onError = { what, extra ->
                    stopProgressTracker()
                    val resumeFromMs = _state.value.currentPositionMs
                        .coerceAtLeast(lastTrackedPositionMs)
                        .coerceAtLeast(initialSeekMs)
                    scope.launch {
                        handleAudioPlaybackError(
                            sessionToken = sessionToken,
                            file = file,
                            playableUrl = currentUrl,
                            effectiveBase = effectiveBase,
                            authToken = currentToken,
                            cleanTitle = cleanTitle,
                            cleanArtist = cleanArtist,
                            initialSeekMs = resumeFromMs,
                            what = what,
                            extra = extra,
                            allowAuthRetry = canRetryAuth,
                            autoRetryAttempt = autoRetryAttempt
                        )
                    }
                }
            )
        } catch (e: Exception) {
            runCatching { rangeSource?.close() }
            Log.e(
                TAG,
                "Exception starting MediaPlayer gen=$sessionToken url=${GlobalAudioEngine.redactUrlForLog(currentUrl)}: ${e.message}",
                e
            )
            if (engine.generation.get() == sessionToken) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = e.message ?: "Failed to initialize audio playback"
                    )
                }
                publishMediaSession()
            }
        }
    }

    private fun scheduleAudioAutoRetry(
        sessionToken: Long,
        file: FileItem,
        playableUrl: String,
        effectiveBase: String,
        authToken: String,
        cleanTitle: String,
        cleanArtist: String,
        initialSeekMs: Long,
        autoRetryAttempt: Int,
        reason: String
    ): Boolean {
        val delayMs = nextAudioRetryDelayMs(autoRetryAttempt) ?: return false
        if (engine.generation.get() != sessionToken || engine.pauseBeforePrepared) return false

        val resumePos = _state.value.currentPositionMs
            .coerceAtLeast(lastTrackedPositionMs)
            .coerceAtLeast(initialSeekMs)
            .coerceAtLeast(0L)

        Log.w(
            TAG,
            "Scheduling background audio auto-retry #${autoRetryAttempt + 1}/${AUDIO_AUTO_RETRY_DELAYS_MS.size} " +
                "in ${delayMs}ms at pos=${resumePos}ms gen=$sessionToken reason=$reason"
        )

        _state.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                errorMessage = null,
                currentPositionMs = resumePos
            )
        }
        publishMediaSession()
        MusicPlaybackService.startOrUpdate(
            context = appContext,
            title = cleanTitle,
            subtitle = "Reconnecting stream...",
            isPlaying = false
        )

        autoRetryJob?.cancel()
        autoRetryJob = scope.launch {
            delay(delayMs)
            if (engine.generation.get() != sessionToken || engine.pauseBeforePrepared) return@launch

            val nextBase = ServerHandler.getServerUri(appContext, fallback = effectiveBase)
            val nextToken = if (nextBase.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    TokenManager.getInstance(appContext).getValidAccessToken(nextBase)?.takeIf { it.isNotBlank() }
                } ?: TokenManager.getInstance(appContext).accessTokenState.value?.takeIf { it.isNotBlank() }
                    ?: authToken
            } else {
                authToken
            }
            if (nextToken.isNotBlank()) {
                activeToken = nextToken
            }
            val nextUrl = if (nextBase.isNotBlank()) {
                rewriteStreamUrlToken(
                    url = ServerHandler.rewriteUrlToActive(playableUrl, nextBase),
                    token = nextToken
                )
            } else {
                playableUrl
            }
            if (engine.generation.get() != sessionToken || engine.pauseBeforePrepared) return@launch

            _state.update { it.copy(streamUrl = nextUrl, isBuffering = true, errorMessage = null) }
            prepareEngineWithAuthRetry(
                sessionToken = sessionToken,
                file = file,
                playableUrl = nextUrl,
                effectiveBase = nextBase.ifBlank { effectiveBase },
                authToken = nextToken,
                cleanTitle = cleanTitle,
                cleanArtist = cleanArtist,
                initialSeekMs = resumePos,
                allowAuthRetry = true,
                autoRetryAttempt = autoRetryAttempt + 1
            )
        }
        return true
    }

    private suspend fun handleAudioPlaybackError(
        sessionToken: Long,
        file: FileItem,
        playableUrl: String,
        effectiveBase: String,
        authToken: String,
        cleanTitle: String,
        cleanArtist: String,
        initialSeekMs: Long,
        what: Int,
        extra: Int,
        allowAuthRetry: Boolean,
        autoRetryAttempt: Int = 0
    ) {
        val whatName = GlobalAudioEngine.decodeMediaErrorWhat(what)
        val extraName = GlobalAudioEngine.decodeMediaErrorExtra(extra)
        val redactedUrl = GlobalAudioEngine.redactUrlForLog(playableUrl)

        val probe = if (playableUrl.startsWith("http://") || playableUrl.startsWith("https://")) {
            probeRemoteStream(playableUrl, authToken)
        } else {
            val localFile = runCatching {
                android.net.Uri.parse(playableUrl).path?.let { java.io.File(it) }
            }.getOrNull()
            StreamProbeResult(
                detail = if (localFile != null) {
                    "localFile exists=${localFile.exists()} len=${localFile.length()}"
                } else {
                    "non-http uri=$redactedUrl"
                }
            )
        }

        Log.e(
            TAG,
            "Audio playback error gen=$sessionToken what=$whatName($what) extra=$extraName($extra) " +
                "file=${file.rawPath} url=$redactedUrl probe=[${probe.detail}]"
        )

        if (probe.httpStatus == 401 && allowAuthRetry && effectiveBase.isNotBlank() &&
            engine.generation.get() == sessionToken
        ) {
            Log.w(TAG, "Stream probe returned HTTP 401; regenerating access token and retrying gen=$sessionToken")
            val refreshedToken = withContext(Dispatchers.IO) {
                TokenManager.getInstance(appContext).handleUnauthorizedAndRegenerate(effectiveBase)
            }
            if (!refreshedToken.isNullOrBlank() && engine.generation.get() == sessionToken) {
                activeToken = refreshedToken
                val retriedUrl = rewriteStreamUrlToken(playableUrl, refreshedToken)
                _state.update { it.copy(streamUrl = retriedUrl, isBuffering = true, errorMessage = null) }
                prepareEngineWithAuthRetry(
                    sessionToken = sessionToken,
                    file = file,
                    playableUrl = retriedUrl,
                    effectiveBase = effectiveBase,
                    authToken = refreshedToken,
                    cleanTitle = cleanTitle,
                    cleanArtist = cleanArtist,
                    initialSeekMs = initialSeekMs,
                    allowAuthRetry = false,
                    autoRetryAttempt = autoRetryAttempt
                )
                return
            }
        }

        if (engine.generation.get() != sessionToken) return
        if ((playableUrl.startsWith("http://") || playableUrl.startsWith("https://")) &&
            isRetryableAudioHttpStatus(probe.httpStatus) &&
            scheduleAudioAutoRetry(
                sessionToken = sessionToken,
                file = file,
                playableUrl = playableUrl,
                effectiveBase = effectiveBase,
                authToken = authToken,
                cleanTitle = cleanTitle,
                cleanArtist = cleanArtist,
                initialSeekMs = initialSeekMs,
                autoRetryAttempt = autoRetryAttempt,
                reason = probe.exceptionSummary ?: "http=${probe.httpStatus ?: whatName}"
            )
        ) {
            return
        }

        val readableError = when {
            probe.httpStatus == 401 -> "Session expired (HTTP 401). Please sign in again."
            probe.httpStatus != null && probe.httpStatus >= 400 ->
                "Stream failed (HTTP ${probe.httpStatus}${probe.snippet?.let { ": $it" } ?: ""})"
            !probe.exceptionSummary.isNullOrBlank() -> "Stream error: ${probe.exceptionSummary}"
            else -> "Playback error ($whatName, $extraName)"
        }
        _state.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = readableError
            )
        }
        publishMediaSession()
    }

    private data class StreamProbeResult(
        val httpStatus: Int? = null,
        val snippet: String? = null,
        val exceptionSummary: String? = null,
        val detail: String
    )

    private suspend fun probeRemoteStream(url: String, token: String): StreamProbeResult =
        withContext(Dispatchers.IO) {
            try {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .get()
                    .header("Range", "bytes=0-1")
                if (token.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                HttpClientFactory.apiClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val contentType = resp.header("Content-Type").orEmpty()
                    val contentLen = resp.header("Content-Length").orEmpty()
                    val contentRange = resp.header("Content-Range").orEmpty()
                    val acceptRanges = resp.header("Accept-Ranges").orEmpty()
                    val snippet = if (!resp.isSuccessful) {
                        runCatching { resp.peekBody(512).string().replace('\n', ' ').trim() }.getOrNull()
                    } else null
                    val detail = buildString {
                        append("http=").append(resp.code).append(" ").append(resp.message)
                        append(" protocol=").append(resp.protocol)
                        if (contentType.isNotBlank()) append(" contentType=").append(contentType)
                        if (contentLen.isNotBlank()) append(" contentLength=").append(contentLen)
                        if (contentRange.isNotBlank()) append(" contentRange=").append(contentRange)
                        if (acceptRanges.isNotBlank()) append(" acceptRanges=").append(acceptRanges)
                        if (!snippet.isNullOrBlank()) append(" body=").append(snippet)
                    }
                    StreamProbeResult(
                        httpStatus = resp.code,
                        snippet = snippet?.take(90),
                        detail = detail
                    )
                }
            } catch (e: Exception) {
                val exName = "${e.javaClass.simpleName}: ${e.message}"
                StreamProbeResult(
                    exceptionSummary = e.message ?: e.javaClass.simpleName,
                    detail = "probeException=$exName"
                )
            }
        }

    private fun rewriteStreamUrlToken(url: String, token: String): String {
        if (token.isBlank()) return url
        val encoded = AaxionUrlBuilder.encodePath(token)
        return when {
            url.contains("tkn=") -> url.replace(Regex("([?&]tkn=)[^&]*"), "$1$encoded")
            url.contains('?') -> "$url&tkn=$encoded"
            else -> "$url?tkn=$encoded"
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val posDur = engine.currentPositionAndDuration()
                if (posDur != null) {
                    val nowElapsed = android.os.SystemClock.elapsedRealtime()
                    val guardTarget = seekGuardTargetMs
                    val waitingOnAsyncSeek = guardTarget >= 0L &&
                        nowElapsed < seekGuardUntilElapsedMs &&
                        kotlin.math.abs(posDur.first - guardTarget) > 1200L
                    if (!waitingOnAsyncSeek) {
                        seekGuardTargetMs = -1L
                        val durMs = posDur.second
                        val isLoopedWrap = _state.value.isLooping &&
                            durMs > 5_000L &&
                            lastTrackedPositionMs >= (durMs - 4_000L) &&
                            posDur.first < 3_000L
                        if (isLoopedWrap) {
                            val (oldCompleted, newLoop) = sessionStopwatch.restartForLoop(durMs)
                            persistStatsAsync(oldCompleted, forceSyncNow = true)
                            newLoop?.let {
                                statsSyncManager.wsClient.sendLiveTick(
                                    session = it,
                                    playbackStatus = "Playing",
                                    positionMs = posDur.first,
                                    artworkUrlOrPath = _state.value.artworkUrl,
                                    forceImmediate = true
                                )
                            }
                        }
                        lastTrackedPositionMs = posDur.first
                        val (preMidnight, curSession) = sessionStopwatch.tick(
                            isPlaying = true,
                            durationMs = durMs
                        )
                        persistStatsAsync(preMidnight, forceSyncNow = true)
                        if (curSession != null) {
                            if (sessionStopwatch.isPeriodicFlushDue()) {
                                sessionStopwatch.markFlushed()
                                persistStatsAsync(curSession, forceSyncNow = false)
                            }
                            statsSyncManager.wsClient.sendLiveTick(
                                session = curSession,
                                playbackStatus = "Playing",
                                positionMs = posDur.first,
                                artworkUrlOrPath = _state.value.artworkUrl
                            )
                        }
                        _state.update {
                            val bufFrac = activeRangeSource?.bufferedFraction(posDur.first, durMs) ?: it.bufferedFraction
                            it.copy(
                                currentPositionMs = posDur.first,
                                durationMs = durMs,
                                bufferedFraction = bufFrac,
                                isPlaying = true,
                                isBuffering = false
                            )
                        }
                        persistQueueProgressNow(force = false)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun finalizeActiveStatsSession(
        markCompleted: Boolean,
        closeSession: Boolean,
        playbackStatus: String,
        positionMs: Long
    ) {
        val finalized = sessionStopwatch.flushOrFinish(
            markCompleted = markCompleted,
            closeSession = closeSession
        ) ?: return
        persistStatsAsync(finalized, forceSyncNow = true)
        statsSyncManager.wsClient.sendLiveTick(
            session = finalized,
            playbackStatus = playbackStatus,
            positionMs = positionMs,
            artworkUrlOrPath = _state.value.artworkUrl,
            forceImmediate = true
        )
    }

    private fun persistStatsAsync(session: LocalPlaySession?, forceSyncNow: Boolean) {
        if (session == null || session.listenedMs <= 0L) return
        scope.launch(Dispatchers.IO) {
            statsSyncManager.recordAndNotifySession(session, forceSyncNow = forceSyncNow)
        }
    }

    fun updateTrackSubsPath(trackId: Long, subsPath: String) {
        if (subsPath.isBlank()) return
        _state.update { cur ->
            if (cur.musicTrackId == trackId) cur.copy(subsPath = subsPath) else cur
        }
    }

    private fun saveFullQueueSession(positionMs: Long) {
        if (queueController.isEmpty()) return
        val savedTracks = queueController.toSavedQueueTracks(
            baseUrl = activeBaseUrl,
            token = activeToken,
            siblingFiles = activeSiblingFiles
        )
        if (savedTracks.isEmpty()) return
        lastQueueProgressSyncAt = System.currentTimeMillis()
        val session = SavedAudioQueueSession(
            queueLabel = activeQueueLabel,
            currentIndex = queueController.currentIndex.coerceIn(0, savedTracks.size - 1),
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = _state.value.durationMs.coerceAtLeast(0L),
            isShuffled = queueController.isShuffled,
            items = savedTracks
        )
        RecentPlaybackManager.getInstance(appContext).saveAudioQueueSession(session)
        statsSyncManager.pushQueueReplace(session)
    }

    private fun persistQueueProgressNow(force: Boolean, explicitDurationMs: Long = 0L) {
        if (queueController.isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastQueueProgressSyncAt) < 3000L) return
        lastQueueProgressSyncAt = now
        val snap = _state.value
        val dur = if (explicitDurationMs > 0L) explicitDurationMs else snap.durationMs
        val curIdx = queueController.currentIndex
        RecentPlaybackManager.getInstance(appContext).updateAudioQueueProgress(
            index = curIdx,
            positionMs = snap.currentPositionMs,
            durationMs = dur
        )
        statsSyncManager.pushQueueCursor(
            currentIndex = curIdx,
            positionMs = snap.currentPositionMs,
            durationMs = dur,
            isShuffled = queueController.isShuffled,
            forceImmediate = force
        )
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun publishQueueState() {
        _queueItems.value = queueController.snapshotEntries(
            baseUrl = activeBaseUrl,
            token = activeToken,
            siblingFiles = activeSiblingFiles
        )
    }

    private fun publishMediaSession() {
        val current = _state.value
        if (!current.isVisible || current.currentFile == null) return
        sessionManager.updateForMedia(
            title = current.displayTitle ?: current.currentFile.name,
            subtitle = current.displayArtist ?: "Aaxion Audio",
            album = current.displayAlbum ?: "Aaxion Library",
            positionMs = current.currentPositionMs,
            durationMs = current.durationMs,
            artworkUrl = current.artworkUrl,
            isPlaying = current.isPlaying,
            speed = current.playbackSpeed,
            canSkipPrevious = true,
            canSkipNext = true
        )
    }

    private fun pauseCompetingVideoPlayers() {
        runCatching { VlcPlayerManager.getInstance(appContext).pause() }
        runCatching { MediaPlayerManager.getInstance(appContext).pause() }
    }

    private fun extractBaseUrl(url: String): String {
        return if (url.contains(ApiEndpoints.API_PREFIX)) url.substringBefore(ApiEndpoints.API_PREFIX) else ""
    }

    private fun extractToken(url: String): String {
        return if (url.contains("tkn=")) url.substringAfter("tkn=").substringBefore("&") else ""
    }
}

internal val AUDIO_AUTO_RETRY_DELAYS_MS = longArrayOf(1_500L, 3_000L, 5_000L, 8_000L)

internal fun nextAudioRetryDelayMs(attempt: Int): Long? =
    if (attempt in AUDIO_AUTO_RETRY_DELAYS_MS.indices) AUDIO_AUTO_RETRY_DELAYS_MS[attempt] else null

internal fun isRetryableAudioHttpStatus(httpStatus: Int?): Boolean =
    httpStatus == null || httpStatus == 408 || httpStatus == 429 || httpStatus >= 500

internal fun isPrematureAudioCompletion(
    currentPositionMs: Long,
    durationMs: Long,
    isHttpStream: Boolean
): Boolean {
    if (!isHttpStream || durationMs <= 30_000L) return false
    return currentPositionMs > 1_000L &&
        currentPositionMs < (durationMs * 0.85).toLong() &&
        (durationMs - currentPositionMs) > 30_000L
}
