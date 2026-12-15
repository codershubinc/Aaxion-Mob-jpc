package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.ArtworkResolver
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueSession
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.formatAudioSpecLabel
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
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

/**
 * Application-scoped Music playback coordinator managing queues, playback state,
 * MediaSession metadata, and the single reused [GlobalAudioEngine] across all screens.
 */
class MusicPlayerHandler private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val engine = GlobalAudioEngine(appContext)
    private val queueController = MusicQueueController()
    private val sessionManager = AaxionMediaSessionManager.getInstance(appContext)

    private var playJob: Job? = null
    private var progressJob: Job? = null

    private var activeBaseUrl: String = ""
    private var activeToken: String = ""
    private var activeSiblingFiles: List<FileItem>? = null
    private var activeQueueLabel: String = "Music Queue"
    private var lastQueueProgressSyncAt: Long = 0L
    @Volatile
    private var seekGuardUntilElapsedMs: Long = 0L
    @Volatile
    private var seekGuardTargetMs: Long = -1L

    private val _state = MutableStateFlow(MusicPlayerState())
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
        @Volatile
        private var instance: MusicPlayerHandler? = null

        fun getInstance(context: Context): MusicPlayerHandler {
            return instance ?: synchronized(this) {
                instance ?: MusicPlayerHandler(context.applicationContext).also { instance = it }
            }
        }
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
            val musicTracks = session.items.mapNotNull { item ->
                val trackId = item.id ?: return@mapNotNull null
                MusicTrack(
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
            _state.update { it.copy(isPlaying = true) }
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
        engine.pause()
        stopProgressTracker()
        _state.update { it.copy(isPlaying = false) }
        persistQueueProgressNow(force = true)
        publishMediaSession()
        MusicPlaybackService.detachOnPause(appContext)
    }

    fun seekTo(positionMs: Long) {
        val clamped = engine.seekTo(positionMs, _state.value.durationMs)
        seekGuardTargetMs = clamped
        seekGuardUntilElapsedMs = android.os.SystemClock.elapsedRealtime() + 800L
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

    fun close() {
        persistQueueProgressNow(force = true)
        playJob?.cancel()
        playJob = null
        stopProgressTracker()
        engine.stopAndReset()
        queueController.clear()
        _queueItems.value = emptyList()
        _state.update { MusicPlayerState() }
        sessionManager.clear()
        MusicPlaybackService.stop(appContext)
    }

    fun release() {
        persistQueueProgressNow(force = true)
        playJob?.cancel()
        playJob = null
        stopProgressTracker()
        engine.release()
        queueController.clear()
        _queueItems.value = emptyList()
        _state.update { MusicPlayerState() }
        sessionManager.clear()
        MusicPlaybackService.stop(appContext)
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
        stopProgressTracker()
        val sessionToken = engine.beginNewGenerationAndReset()
        pauseCompetingVideoPlayers()

        playJob = scope.launch {
            val effectiveBase = ServerHandler.getServerUri(appContext, fallback = baseUrl ?: extractBaseUrl(streamUrl))
            val effectiveStreamUrl = ServerHandler.rewriteUrlToActive(streamUrl, effectiveBase)
            val effectiveToken = token ?: extractToken(streamUrl)

            val omdb = OmdbMetadataCacheDb.getInstance(appContext).get(file.rawPath)
            val parsed = MediaTitleParser.parse(file.name)
            val cleanTitle = displayTitle
                ?: parsed.getFormattedTitle(omdb?.title)
                ?: omdb?.title
                ?: file.displayName(40)
            val resolvedArt = artworkUrlOverride
                ?: omdb?.posterUrl
                ?: if (effectiveBase.isNotEmpty()) {
                    ArtworkResolver.findArtworkUrl(file, siblingFiles, effectiveBase, effectiveToken)
                } else null
            val cleanArtist = displayArtist
                ?: omdb?.year?.takeIf { it.isNotBlank() }?.let { "$it • Aaxion Audio" }
                ?: "Audio • Aaxion Player"
            val cleanAlbum = displayAlbum
                ?: omdb?.genre?.takeIf { it.isNotBlank() && it != "N/A" }
                ?: "Aaxion Library"

            val codec = file.extension.uppercase().ifBlank { "AUDIO" }
            val initialSpec = formatAudioSpecLabel(codec)

            if (!isActive || engine.generation.get() != sessionToken) return@launch

            _state.update {
                it.copy(
                    currentFile = file,
                    streamUrl = streamUrl,
                    artworkUrl = resolvedArt,
                    isPlaying = false,
                    isBuffering = true,
                    playbackSpeed = it.playbackSpeed,
                    currentPositionMs = initialSeekMs,
                    durationMs = 0L,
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
            publishMediaSession()

            if (!isActive || engine.generation.get() != sessionToken) return@launch

            val effectivePlayableUrl = MusicOfflineCacheManager
                .getInstance(appContext)
                .resolvePlayableUriOrRemote(file.rawPath, streamUrl)

            try {
                engine.prepareAndPlay(
                    sessionToken = sessionToken,
                    file = file,
                    streamUrl = effectivePlayableUrl,
                    authToken = effectiveToken,
                    isLooping = _state.value.isLooping,
                    playbackSpeed = _state.value.playbackSpeed,
                    initialSeekMs = initialSeekMs,
                    onPrepared = { durMs, specLabel, autoStarted ->
                        val effectivePos = if (initialSeekMs > 0L && (durMs <= 0L || initialSeekMs < durMs)) {
                            initialSeekMs
                        } else 0L
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = autoStarted,
                                currentPositionMs = effectivePos,
                                durationMs = durMs,
                                audioSpecLabel = specLabel.ifEmpty { it.audioSpecLabel }
                            )
                        }
                        persistQueueProgressNow(force = true, explicitDurationMs = durMs)
                        publishMediaSession()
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
                    onCompletion = {
                        if (!_state.value.isLooping && hasNextTrack()) {
                            playNext()
                        } else if (!_state.value.isLooping) {
                            stopProgressTracker()
                            _state.update { it.copy(isPlaying = false, currentPositionMs = it.durationMs) }
                            persistQueueProgressNow(force = true)
                            publishMediaSession()
                            MusicPlaybackService.detachOnPause(appContext)
                        }
                    },
                    onError = { what, extra ->
                        stopProgressTracker()
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Playback error ($what, $extra)"
                            )
                        }
                        publishMediaSession()
                    }
                )
            } catch (e: Exception) {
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
                        _state.update {
                            it.copy(
                                currentPositionMs = posDur.first,
                                durationMs = posDur.second,
                                isPlaying = true
                            )
                        }
                        persistQueueProgressNow(force = false)
                    }
                }
                delay(250L)
            }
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
        RecentPlaybackManager.getInstance(appContext).saveAudioQueueSession(
            SavedAudioQueueSession(
                queueLabel = activeQueueLabel,
                currentIndex = queueController.currentIndex.coerceIn(0, savedTracks.size - 1),
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = _state.value.durationMs.coerceAtLeast(0L),
                isShuffled = queueController.isShuffled,
                items = savedTracks
            )
        )
    }

    private fun persistQueueProgressNow(force: Boolean, explicitDurationMs: Long = 0L) {
        if (queueController.isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastQueueProgressSyncAt) < 3000L) return
        lastQueueProgressSyncAt = now
        val snap = _state.value
        val dur = if (explicitDurationMs > 0L) explicitDurationMs else snap.durationMs
        RecentPlaybackManager.getInstance(appContext).updateAudioQueueProgress(
            index = queueController.currentIndex,
            positionMs = snap.currentPositionMs,
            durationMs = dur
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
            speed = current.playbackSpeed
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
