package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc

import android.content.Context
import android.net.Uri
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryResult
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.BrightnessHelper
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.EpisodeHelper
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TrackPreferenceManager
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.VolumeHelper
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * State manager coordinating LibVLC playback engine, user gestures, HUD overlay visibility timers,
 * track selections, series episode discovery/navigation, and local persistent resume progress caching.
 */
class VlcPlayerStateManager(
    private val context: Context,
    file: FileItem,
    streamUrl: String,
    token: String? = null,
    serverUri: String? = null,
    initialArtworkUrl: String? = null,
    private val initialResumePositionMs: Long = 0L,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
) : VlcPlaybackListener, com.codershubinc.aaxion_mob.core.media.InAppVideoController {

    private var currentFile: FileItem = file
    private var currentStreamUrl: String = streamUrl
    private var currentArtworkUrl: String? = initialArtworkUrl

    private val effectiveServerUri: String = serverUri?.takeIf { it.isNotBlank() }
        ?: Uri.parse(streamUrl).let { uri ->
            if (uri.scheme != null && uri.authority != null) "${uri.scheme}://${uri.authority}" else ""
        }

    private val effectiveToken: String = token?.takeIf { it.isNotBlank() }
        ?: Uri.parse(streamUrl).getQueryParameter("tkn")
        ?: TokenManager.getInstance(context).accessTokenState.value
        ?: ""

    private val _uiState = MutableStateFlow(
        VlcPlayerState(
            title = file.name,
            rawPath = file.rawPath,
            fileSize = file.size,
            currentPositionMs = initialResumePositionMs,
            volumePercent = (VolumeHelper.getCurrentVolume(context).toFloat() / VolumeHelper.getMaxVolume(context) * 100).toInt(),
            brightnessPercent = BrightnessHelper.getScreenBrightness(context)
        )
    )
    val uiState: StateFlow<VlcPlayerState> = _uiState.asStateFlow()

    private val _gestureState = MutableStateFlow(GestureOverlayState())
    val gestureState: StateFlow<GestureOverlayState> = _gestureState.asStateFlow()

    private val handler: VlcPlayerHandler = VlcPlayerHandler(context, this)
    private var controlsHideJob: Job? = null
    private var isPopupActive: Boolean = false

    fun setPopupActive(active: Boolean) {
        isPopupActive = active
        if (active) {
            refreshTechnicalDetails()
            controlsHideJob?.cancel()
            _uiState.update { it.copy(areControlsVisible = true) }
        } else {
            scheduleControlsAutoHide()
        }
    }

    fun refreshTechnicalDetails() {
        val snap = _uiState.value
        val details = handler.readTechnicalDetails(
            rawPath = currentFile.rawPath,
            fileSize = currentFile.size,
            durationMs = snap.durationMs,
            fallbackWidth = snap.videoWidth,
            fallbackHeight = snap.videoHeight
        )
        _uiState.update { it.copy(technicalDetails = details) }
    }
    private var gestureHideJob: Job? = null
    private var skipBadgeJob: Job? = null
    private var upNextCountdownJob: Job? = null
    private var connectionTimeoutJob: Job? = null
    private var lastRecordedProgressMs: Long = 0L
    private var lastKnownPlayPositionMs: Long = initialResumePositionMs
    private var pendingSeekRestoreMs: Long? = null
    private var autoRecoveryAttempted: Boolean = false
    private var volumeFraction: Float = {
        val max = VolumeHelper.getMaxVolume(context)
        val cur = VolumeHelper.getCurrentVolume(context)
        if (max > 0) (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0.5f
    }()

    // Track auto-selection and user overrides
    private var hasAutoAppliedAudio = false
    private var hasAutoAppliedSubtitles = false
    private var userSelectedAudioId: Int? = null
    private var userSelectedSubtitleId: Int? = null
    private val autoScrobbleMilestones = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.AutoScrobbleMilestoneState()

    init {
        com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(context.applicationContext).pause()
        com.codershubinc.aaxion_mob.core.media.MediaPlayerManager.getInstance(context.applicationContext).pause()
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).registerInAppController(this)
        // Start playback
        val uri = Uri.parse(currentStreamUrl).buildUpon()
            .appendQueryParameter("fn", currentFile.name)
            .build()
        handler.playMedia(uri, effectiveToken.takeIf { it.isNotBlank() }, initialResumePositionMs)
        scheduleControlsAutoHide()

        // Resolve curated title and info right away
        val initialCurated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.resolve(
            context = context,
            file = currentFile,
            fallbackArtworkUrl = resolveArtworkCandidate()
        )
        val dirManager = com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context)
        val dirType = dirManager.resolveDirectoryType(currentFile.rawPath)
        val inCustomDir = dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES ||
            dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES
        val initialIsSeries = EpisodeHelper.classifyDirectoryAsSeries(dirType, currentFile.name, emptyList())

        _uiState.update {
            it.copy(
                title = initialCurated.title,
                curatedSubtitle = initialCurated.playerSubtitle,
                curatedRating = initialCurated.omdbItem?.formattedRating?.takeIf { r -> r.isNotBlank() },
                curatedPosterUrl = initialCurated.posterUrl,
                omdbItem = initialCurated.omdbItem,
                rawPath = currentFile.rawPath,
                fileSize = currentFile.size,
                isSeriesContext = initialIsSeries,
                isInCustomMediaDir = inCustomDir
            )
        }

        loadDirectoryEpisodes()
        loadArtworkForCurrentMedia()
        checkWatchLibraryStatus()
    }

    fun attachVideoLayout(layout: VLCVideoLayout) {
        handler.attachViews(layout)
    }

    fun detachVideoLayout() {
        handler.detachViews()
    }

    override fun play() {
        if (_uiState.value.isLocked) return
        com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(context.applicationContext).pause()
        com.codershubinc.aaxion_mob.core.media.MediaPlayerManager.getInstance(context.applicationContext).pause()
        if (_uiState.value.isEnded) {
            handler.seekTo(0L)
        }
        handler.play()
        _uiState.update { it.copy(isPlaying = true) }
        resetControlsTimer()
    }

    override fun togglePlayPause() {
        if (_uiState.value.isLocked) return
        if (_uiState.value.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    override fun pause() {
        handler.pause()
        _uiState.update { it.copy(isPlaying = false) }
        saveProgress(_uiState.value.currentPositionMs, force = true)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs
        )
        syncMediaSession(isPlaying = false)
    }

    override fun seekTo(positionMs: Long) {
        if (_uiState.value.isLocked) return
        handler.seekTo(positionMs)
        _uiState.update { it.copy(currentPositionMs = positionMs) }
        saveProgress(positionMs, force = true)
        resetControlsTimer()
    }

    override fun seekDelta(deltaMs: Long) {
        if (_uiState.value.isLocked) return
        handler.seekDelta(deltaMs)
        val newPos = (_uiState.value.currentPositionMs + deltaMs).coerceAtLeast(0L)
        _uiState.update { it.copy(currentPositionMs = newPos) }
        saveProgress(newPos, force = true)
        resetControlsTimer()
    }

    fun setAspectRatio(mode: AspectRatio) {
        handler.setAspectRatio(mode)
        _uiState.update { it.copy(aspectRatio = mode) }
        resetControlsTimer()
    }

    fun cycleAspectRatio() {
        val modes = AspectRatio.entries
        val nextIndex = (modes.indexOf(_uiState.value.aspectRatio) + 1) % modes.size
        setAspectRatio(modes[nextIndex])
    }

    fun setPlaybackSpeed(speed: Float) {
        handler.setPlaybackRate(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
        resetControlsTimer()
    }

    fun selectAudioTrack(trackId: Int) {
        userSelectedAudioId = trackId
        hasAutoAppliedAudio = true
        handler.setAudioTrack(trackId)
        val selectedTrack = _uiState.value.audioTracks.firstOrNull { it.id == trackId }
            ?: handler.getAudioTracks().firstOrNull { it.id == trackId }
        if (selectedTrack != null) {
            TrackPreferenceManager.setPreferredAudio(context, selectedTrack.name)
            StatsSyncManager.getInstance(context).markPlaybackPrefsDirty()
        }
        _uiState.update {
            it.copy(
                selectedAudioTrackId = trackId,
                audioTracks = it.audioTracks.map { track -> track.copy(isSelected = track.id == trackId) }
            )
        }
    }

    fun selectSubtitleTrack(trackId: Int) {
        userSelectedSubtitleId = trackId
        hasAutoAppliedSubtitles = true
        handler.setSubtitleTrack(trackId)
        if (trackId == -1) {
            TrackPreferenceManager.disableSubtitles(context)
            StatsSyncManager.getInstance(context).markPlaybackPrefsDirty()
        } else {
            val selectedTrack = _uiState.value.subtitleTracks.firstOrNull { it.id == trackId }
                ?: handler.getSubtitleTracks().firstOrNull { it.id == trackId }
            if (selectedTrack != null) {
                TrackPreferenceManager.setPreferredSubtitle(context, selectedTrack.name)
                StatsSyncManager.getInstance(context).markPlaybackPrefsDirty()
            }
        }
        _uiState.update {
            it.copy(
                selectedSubtitleTrackId = trackId,
                subtitleTracks = it.subtitleTracks.map { track -> track.copy(isSelected = track.id == trackId) }
            )
        }
    }

    fun adjustSubtitleDelay(deltaUs: Long) {
        val newDelay = _uiState.value.subtitleDelayUs + deltaUs
        handler.setSubtitleDelay(newDelay)
        _uiState.update { it.copy(subtitleDelayUs = newDelay) }
        saveProgress(_uiState.value.currentPositionMs, force = true)
    }

    fun adjustAudioDelay(deltaUs: Long) {
        val newDelay = _uiState.value.audioDelayUs + deltaUs
        handler.setAudioDelay(newDelay)
        _uiState.update { it.copy(audioDelayUs = newDelay) }
        saveProgress(_uiState.value.currentPositionMs, force = true)
    }

    fun toggleControls() {
        if (_uiState.value.isLocked) {
            _uiState.update { it.copy(areControlsVisible = !it.areControlsVisible) }
            return
        }
        val willShow = !_uiState.value.areControlsVisible
        _uiState.update { it.copy(areControlsVisible = willShow) }
        if (willShow) {
            scheduleControlsAutoHide()
        } else {
            controlsHideJob?.cancel()
        }
    }

    fun setLocked(locked: Boolean) {
        _uiState.update { it.copy(isLocked = locked) }
        if (locked) {
            scheduleControlsAutoHide()
        }
    }

    // --- Gesture handlers ---

    fun onBrightnessGesture(deltaFraction: Float) {
        if (_uiState.value.isLocked) return
        val current = _uiState.value.brightnessPercent
        val updated = (current + deltaFraction).coerceIn(0.01f, 1.0f)
        BrightnessHelper.setScreenBrightness(context, updated)
        _uiState.update { it.copy(brightnessPercent = updated) }

        _gestureState.update { it.copy(brightnessLevel = updated) }
        scheduleGestureAutoHide()
    }

    fun onVolumeGestureStart() {
        val max = VolumeHelper.getMaxVolume(context)
        val cur = VolumeHelper.getCurrentVolume(context)
        if (max > 0) {
            volumeFraction = (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        }
    }

    fun onVolumeGesture(deltaFraction: Float) {
        if (_uiState.value.isLocked) return
        val max = VolumeHelper.getMaxVolume(context)
        volumeFraction = VolumeHelper.adjustVolumeDelta(context, volumeFraction, deltaFraction)
        val percent = (volumeFraction * 100).toInt()
        _uiState.update { it.copy(volumePercent = percent) }

        _gestureState.update { it.copy(volumeLevel = volumeFraction, maxVolume = max) }
        scheduleGestureAutoHide()
    }

    fun onSeekGesture(deltaMs: Long) {
        if (_uiState.value.isLocked) return
        val duration = _uiState.value.durationMs
        val target = (_uiState.value.currentPositionMs + deltaMs).coerceIn(0L, duration)
        _gestureState.update {
            it.copy(
                seekTargetMs = target,
                seekDeltaMs = deltaMs
            )
        }
    }

    fun commitSeekGesture() {
        val target = _gestureState.value.seekTargetMs
        if (target != null) {
            seekTo(target)
        }
        _gestureState.update { it.copy(seekTargetMs = null, seekDeltaMs = 0L) }
    }

    fun onDoubleTapSkip(deltaMs: Long) {
        if (_uiState.value.isLocked) return
        seekDelta(deltaMs)
        val isForward = deltaMs > 0
        _gestureState.update {
            it.copy(
                skipBadge = SkipBadgeState(
                    isForward = isForward,
                    seconds = Math.abs(deltaMs / 1000).toInt()
                )
            )
        }
        skipBadgeJob?.cancel()
        skipBadgeJob = scope.launch {
            delay(800)
            _gestureState.update { it.copy(skipBadge = null) }
        }
    }

    // --- Series / Directory Episode Navigation ---

    /**
     * Discovers all video siblings in the parent directory and updates the episodes state.
     */
    fun loadDirectoryEpisodes() {
        val parentDir = EpisodeHelper.getParentDirectory(currentFile.rawPath)
        val dirDisplayName = EpisodeHelper.getDirectoryDisplayName(parentDir)
        _uiState.update { it.copy(directoryName = dirDisplayName, isLoadingEpisodes = true) }

        scope.launch {
            val cacheDb = VideoMetadataCacheDb.getInstance(context)
            val result = EpisodeHelper.fetchDirectoryEpisodes(
                currentFile = currentFile,
                serverUri = effectiveServerUri,
                token = effectiveToken.takeIf { it.isNotBlank() },
                cacheDb = cacheDb,
                context = context
            )
            _uiState.update {
                it.copy(
                    episodes = result.items,
                    isSeriesContext = result.isSeriesContext,
                    isLoadingEpisodes = false
                )
            }
        }
    }

    /**
     * Resolves the best available artwork source for the currently playing media:
     * 1. Cached high-res OMDB poster on local disk
     * 2. Remote OMDB poster URL
     * 3. Server-generated video thumbnail endpoint
     */
    private fun resolveArtworkCandidate(): String? {
        val resolved = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerArtworkHelper.resolveArtworkCandidate(
            context = context,
            file = currentFile,
            serverUri = effectiveServerUri,
            token = effectiveToken,
            cachedArtworkUrl = currentArtworkUrl
        )
        if (!resolved.isNullOrBlank()) {
            currentArtworkUrl = resolved
        }
        return resolved
    }

    private fun loadArtworkForCurrentMedia() {
        scope.launch(Dispatchers.IO) {
            val (effectiveUrl, curated) = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerArtworkHelper.loadCuratedMetadata(
                context = context,
                file = currentFile,
                serverUri = effectiveServerUri,
                token = effectiveToken,
                existingArtworkUrl = currentArtworkUrl
            )
            if (!effectiveUrl.isNullOrBlank()) {
                currentArtworkUrl = effectiveUrl
            }

            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    current.copy(
                        title = curated.title,
                        curatedSubtitle = curated.playerSubtitle,
                        curatedRating = curated.omdbItem?.formattedRating?.takeIf { it.isNotBlank() },
                        curatedPosterUrl = curated.posterUrl,
                        omdbItem = curated.omdbItem,
                        rawPath = currentFile.rawPath,
                        fileSize = currentFile.size
                    )
                }
                syncMediaSession(_uiState.value.isPlaying)
                val recentMgr = com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context)
                val existing = recentMgr.recentItems.value.firstOrNull { it.rawPath == currentFile.rawPath }
                if (existing != null) {
                    recentMgr.recordPlayback(
                        existing.copy(
                            title = curated.title,
                            subtitle = curated.subtitle,
                            artworkUrl = curated.posterUrl ?: existing.artworkUrl
                        )
                    )
                }
                if (_uiState.value.watchLibraryStatus !is WatchLibraryMediaStatus.InLibrary) {
                    checkWatchLibraryStatus(curated.omdbItem?.imdbId)
                }
            }
        }
    }

    /**
     * Synchronizes system MediaSession metadata (artwork, title, subtitle, duration)
     * and lockscreen media notifications.
     */
    private fun syncMediaSession(isPlaying: Boolean) {
        val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.resolve(
            context = context,
            file = currentFile,
            fallbackArtworkUrl = currentArtworkUrl ?: resolveArtworkCandidate()
        )

        try {
            com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager.getInstance(context).updateForMedia(
                title = curated.title,
                subtitle = curated.subtitle,
                album = curated.album,
                positionMs = _uiState.value.currentPositionMs,
                durationMs = _uiState.value.durationMs,
                artworkUrl = curated.posterUrl,
                isPlaying = isPlaying
            )
        } catch (_: Exception) {}
    }

    /**
     * Switches playback to a new episode file in the in-app player.
     */
    fun switchEpisode(newFile: FileItem) {
        if (currentFile.rawPath == newFile.rawPath) return

        scope.launch {
            // 1. Save progress of current media before switching
            saveProgress(_uiState.value.currentPositionMs, force = true)
            com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context).updateProgress(
                rawPath = currentFile.rawPath,
                positionMs = _uiState.value.currentPositionMs,
                durationMs = _uiState.value.durationMs
            )

            // 2. Query cached resume progress for the new episode
            val cacheDb = VideoMetadataCacheDb.getInstance(context)
            val savedMeta = withContext(Dispatchers.IO) {
                cacheDb.get(newFile.rawPath)
            }
            val resumePos = if (savedMeta != null && savedMeta.positionMs > 5000L &&
                (savedMeta.durationMs <= 0 || savedMeta.positionMs < savedMeta.durationMs - 10000L)) {
                savedMeta.positionMs
            } else {
                0L
            }

            // 3. Formulate new stream URL
            val newStreamUrl = if (effectiveServerUri.isNotBlank()) {
                com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder.buildStreamUrl(
                    baseUrl = effectiveServerUri,
                    rawPath = newFile.rawPath,
                    token = effectiveToken
                )
            } else {
                val uri = Uri.parse(currentStreamUrl).buildUpon()
                    .clearQuery()
                    .appendQueryParameter("path", newFile.rawPath)
                    .apply {
                        if (effectiveToken.isNotBlank()) {
                            appendQueryParameter("tkn", effectiveToken)
                        }
                    }
                    .build()
                uri.toString()
            }

            currentFile = newFile
            currentStreamUrl = newStreamUrl
            currentArtworkUrl = null
            lastRecordedProgressMs = resumePos
            lastKnownPlayPositionMs = resumePos
            pendingSeekRestoreMs = null
            autoRecoveryAttempted = false
            connectionTimeoutJob?.cancel()
            hasAutoAppliedAudio = false
            hasAutoAppliedSubtitles = false
            userSelectedAudioId = null
            userSelectedSubtitleId = null
            autoScrobbleMilestones.reset()
            upNextCountdownJob?.cancel()
            upNextCountdownJob = null

            // 4. Update UI title & state
            val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.resolve(
                context = context,
                file = newFile,
                fallbackArtworkUrl = resolveArtworkCandidate()
            )

            val dirManager = com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context)
            val dirType = dirManager.resolveDirectoryType(newFile.rawPath)
            val inCustomDir = dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES ||
                dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES

            _uiState.update { current ->
                current.copy(
                    title = curated.title,
                    curatedSubtitle = curated.playerSubtitle,
                    curatedRating = curated.omdbItem?.formattedRating?.takeIf { it.isNotBlank() },
                    curatedPosterUrl = curated.posterUrl,
                    omdbItem = curated.omdbItem,
                    rawPath = newFile.rawPath,
                    fileSize = newFile.size,
                    currentPositionMs = resumePos,
                    durationMs = savedMeta?.durationMs ?: 0L,
                    isPlaying = true,
                    isBuffering = true,
                    isEnded = false,
                    errorMessage = null,
                    audioTracks = emptyList(),
                    subtitleTracks = emptyList(),
                    isRecoveringConnection = false,
                    isInCustomMediaDir = inCustomDir,
                    upNextCountdownSeconds = null,
                    isUpNextDismissed = false,
                    episodes = current.episodes.map { ep ->
                        ep.copy(isCurrent = ep.file.rawPath == newFile.rawPath)
                    }
                )
            }

            // 5. Play new media
            val uri = Uri.parse(newStreamUrl).buildUpon()
                .appendQueryParameter("fn", newFile.name)
                .build()
            handler.playMedia(uri, effectiveToken.takeIf { it.isNotBlank() }, resumePos)

            // 6. Record new episode in VlcPlayerManager and RecentPlaybackManager (Continue Playing)
            val vlcManager = com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context)
            vlcManager.switchInAppMedia(
                file = newFile,
                streamUrl = newStreamUrl,
                token = effectiveToken.takeIf { it.isNotBlank() },
                serverUri = effectiveServerUri,
                startPositionMs = resumePos,
                durationMs = savedMeta?.durationMs ?: 0L,
                customTitle = curated.title
            )
            loadArtworkForCurrentMedia()
            checkWatchLibraryStatus()
            syncMediaSession(isPlaying = true)

            resetControlsTimer()
        }
    }

    /**
     * Advances playback to the next episode in the directory playlist if available.
     */
    fun playNextEpisode() {
        upNextCountdownJob?.cancel()
        upNextCountdownJob = null
        val list = _uiState.value.episodes
        val currentIdx = list.indexOfFirst { it.isCurrent }
        if (currentIdx != -1 && currentIdx + 1 < list.size) {
            switchEpisode(list[currentIdx + 1].file)
        }
    }

    /**
     * Dismisses the Up Next overlay and cancels any active auto-play countdown for the current episode.
     */
    fun dismissUpNext() {
        upNextCountdownJob?.cancel()
        upNextCountdownJob = null
        _uiState.update { it.copy(upNextCountdownSeconds = null, isUpNextDismissed = true) }
    }

    private fun startUpNextCountdown() {
        if (!_uiState.value.hasNextEpisode || _uiState.value.isUpNextDismissed) return
        if (upNextCountdownJob?.isActive == true) return
        upNextCountdownJob = scope.launch {
            for (sec in 5 downTo 1) {
                if (_uiState.value.isUpNextDismissed || !_uiState.value.hasNextEpisode) return@launch
                _uiState.update { it.copy(upNextCountdownSeconds = sec) }
                delay(1000L)
            }
            if (!_uiState.value.isUpNextDismissed && _uiState.value.hasNextEpisode) {
                playNextEpisode()
            }
        }
    }

    /**
     * Steps back to the previous episode in the directory playlist if available.
     */
    fun playPreviousEpisode() {
        val list = _uiState.value.episodes
        val currentIdx = list.indexOfFirst { it.isCurrent }
        if (currentIdx > 0) {
            switchEpisode(list[currentIdx - 1].file)
        }
    }

    private fun scheduleControlsAutoHide() {
        controlsHideJob?.cancel()
        if (isPopupActive) return
        controlsHideJob = scope.launch {
            delay(4000)
            if (_uiState.value.isPlaying && !isPopupActive) {
                _uiState.update { it.copy(areControlsVisible = false) }
            }
        }
    }

    fun resetControlsTimer() {
        _uiState.update { it.copy(areControlsVisible = true) }
        if (!isPopupActive) {
            scheduleControlsAutoHide()
        }
    }

    private fun scheduleGestureAutoHide() {
        gestureHideJob?.cancel()
        gestureHideJob = scope.launch {
            delay(1200)
            _gestureState.update {
                it.copy(
                    brightnessLevel = null,
                    volumeLevel = null
                )
            }
        }
    }

    private fun tryAutoScrobbleCurrentMedia(
        currentMs: Long = _uiState.value.currentPositionMs,
        durationMs: Long = _uiState.value.durationMs,
        isEnded: Boolean = false
    ) {
        val canScrobble = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper.shouldAutoScrobble(
            context = context,
            file = currentFile,
            omdb = _uiState.value.omdbItem,
            isNeverAddToWatchLibrary = _uiState.value.isNeverAddToWatchLibrary
        )
        if (!canScrobble) return

        val parsed = MediaTitleParser.parse(currentFile.name)
        val isSeries = parsed.isSeries || parsed.seasonNumber != null || parsed.episodeNumber != null
        val state = _uiState.value
        val isLastEpisode = isSeries &&
            state.episodes.isNotEmpty() &&
            state.currentEpisodeIndex != -1 &&
            !state.hasNextEpisode
        val targetStatus = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper.nextAutoScrobbleStatus(
            isSeries = isSeries,
            currentMs = currentMs,
            durationMs = durationMs,
            isEnded = isEnded,
            milestones = autoScrobbleMilestones,
            isLastEpisode = isLastEpisode
        )
        if (targetStatus != null) {
            scrobbleToWatchLibrary(isManual = false, status = targetStatus)
        }
    }

    private fun saveProgress(currentMs: Long, force: Boolean = false, markWatched: Boolean = false) {
        if (force || Math.abs(currentMs - lastRecordedProgressMs) > 1000L) {
            lastRecordedProgressMs = currentMs
            val activeFile = currentFile
            val snapshot = _uiState.value
            val duration = snapshot.durationMs
            val parsed = MediaTitleParser.parse(activeFile.name)
            val isWatchedNow = markWatched || (duration > 0L && currentMs >= (duration * 0.90).toLong())
            val sanitizedArtHint = VideoPlaybackMeta.sanitizeArtworkHint(
                snapshot.curatedPosterUrl ?: currentArtworkUrl.orEmpty()
            )

            // Watch Library milestone auto-scrobble check (start / 50% / 70%)
            tryAutoScrobbleCurrentMedia(currentMs = currentMs, durationMs = duration, isEnded = markWatched)

            scope.launch(Dispatchers.IO) {
                val db = VideoMetadataCacheDb.getInstance(context)
                val nowMs = System.currentTimeMillis()
                val mediaType = if (parsed.isSeries) "series" else "movie"
                val syncManager = StatsSyncManager.getInstance(context)
                db.upsert(
                    meta = VideoPlaybackMeta(
                        rawPath = activeFile.rawPath,
                        title = activeFile.name,
                        streamUrl = "",
                        durationMs = duration,
                        positionMs = currentMs,
                        fileSize = activeFile.size,
                        lastWatchedTs = nowMs,
                        source = "LIBVLC_INAPP",
                        dirty = true,
                        mediaType = mediaType,
                        isWatched = isWatchedNow,
                        artworkHint = sanitizedArtHint,
                        audioDelayUs = snapshot.audioDelayUs,
                        subtitleDelayUs = snapshot.subtitleDelayUs,
                        subtitle = snapshot.curatedSubtitle.orEmpty()
                    ),
                    allowZeroOverwrite = markWatched
                )
                com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context).updateProgress(
                    rawPath = activeFile.rawPath,
                    positionMs = currentMs,
                    durationMs = duration
                )
                syncManager.pushPlaybackProgressThrottled(force = force)
                if (force && syncManager.wsClient.isConnected()) {
                    syncManager.wsClient.sendPlaybackProgress(
                        com.codershubinc.aaxion_mob.core.media.stats.PlaybackSyncItemDto(
                            rawPath = activeFile.rawPath,
                            mediaType = mediaType,
                            title = activeFile.name,
                            subtitle = snapshot.curatedSubtitle.orEmpty(),
                            artworkHint = sanitizedArtHint,
                            positionMs = currentMs,
                            durationMs = duration,
                            isWatched = isWatchedNow,
                            audioDelayUs = snapshot.audioDelayUs,
                            subtitleDelayUs = snapshot.subtitleDelayUs,
                            fileSize = activeFile.size,
                            updatedAtMs = nowMs
                        )
                    )
                }
            }
        }
    }

    /**
     * Checks whether the current media exists in the Watch Library backend, updating UI state.
     */
    fun checkWatchLibraryStatus(explicitImdbId: String? = null) {
        val prefState = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper.inspectPreferences(
            context = context,
            file = currentFile,
            explicitImdbId = explicitImdbId
        )
        _uiState.update {
            it.copy(
                isNeverAddToWatchLibrary = prefState.isIgnored,
                isInCustomMediaDir = prefState.inCustomDir
            )
        }

        if (WatchLibraryManager.getBaseUrl(context).isBlank()) {
            _uiState.update { it.copy(watchLibraryStatus = WatchLibraryMediaStatus.Unconfigured) }
            return
        }

        scope.launch {
            _uiState.update { it.copy(watchLibraryStatus = WatchLibraryMediaStatus.Checking) }
            val newStatus = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper.fetchStatus(
                context = context,
                identifier = prefState.identifier
            )
            _uiState.update { it.copy(watchLibraryStatus = newStatus) }
        }
    }

    fun toggleNeverAddToWatchLibrary(neverAdd: Boolean) {
        val prefState = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper.inspectPreferences(
            context = context,
            file = currentFile
        )
        val omdbId = _uiState.value.omdbItem?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
        WatchLibraryManager.setNeverAddToWatchLibrary(context, omdbId, prefState.title, neverAdd)
        _uiState.update { it.copy(isNeverAddToWatchLibrary = neverAdd) }

        if (neverAdd) {
            AaxionToast.info("Title excluded from Watch Library (saved locally)")
        } else {
            AaxionToast.info("Title unblocked for Watch Library")
            checkWatchLibraryStatus(omdbId)
        }
    }

    fun scrobbleToWatchLibrary(isManual: Boolean = true, status: String? = null) {
        scope.launch {
            if (WatchLibraryManager.getApiKey(context).isBlank()) {
                if (isManual) AaxionToast.warning("Watch Library API key is not configured in Settings")
                return@launch
            }
            _uiState.update { it.copy(isScrobbling = true) }
            val outcome = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper.scrobble(
                context = context,
                file = currentFile,
                omdb = _uiState.value.omdbItem,
                status = status
            )
            _uiState.update { it.copy(isScrobbling = false) }
            if (outcome.item != null) {
                if (status == null || status == "completed") {
                    autoScrobbleMilestones.completedSent = true
                }
                _uiState.update { it.copy(watchLibraryStatus = WatchLibraryMediaStatus.InLibrary(outcome.item)) }
                outcome.successMessage?.let { AaxionToast.success(it) }
            } else if (isManual && outcome.errorMessage != null) {
                AaxionToast.error(outcome.errorMessage)
            }
        }
    }

    // --- VlcPlaybackListener Callbacks ---

    fun retryPlayback() {
        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = null
        autoRecoveryAttempted = false
        launchReloadFromCurrentPosition(startTimeoutGuard = true)
    }

    private fun resolveLatestStreamUrlAndToken(): Pair<String, String> {
        val latestServer = com.codershubinc.aaxion_mob.core.server.ServerHandler
            .getInstance(context).state.value.activeServerUri
            .takeIf { it.isNotBlank() }
            ?: effectiveServerUri
        val latestToken = TokenManager.getInstance(context).accessTokenState.value
            ?.takeIf { it.isNotBlank() }
            ?: effectiveToken

        val rebuiltUrl = if (latestServer.isNotBlank()) {
            AaxionUrlBuilder.buildStreamUrl(
                baseUrl = latestServer,
                rawPath = currentFile.rawPath,
                token = latestToken
            )
        } else {
            currentStreamUrl
        }
        return rebuiltUrl to latestToken
    }

    private fun launchReloadFromCurrentPosition(startTimeoutGuard: Boolean) {
        val resumePos = _uiState.value.currentPositionMs
            .coerceAtLeast(lastKnownPlayPositionMs)
            .coerceAtLeast(0L)
        pendingSeekRestoreMs = resumePos.takeIf { it > 0L }

        val (rebuiltUrl, latestToken) = resolveLatestStreamUrlAndToken()
        currentStreamUrl = rebuiltUrl

        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = true,
                isEnded = false,
                isRecoveringConnection = true,
                errorMessage = null,
                areControlsVisible = true,
                currentPositionMs = resumePos
            )
        }

        val uri = Uri.parse(rebuiltUrl).buildUpon()
            .appendQueryParameter("fn", currentFile.name)
            .build()
        handler.playMedia(uri, latestToken.takeIf { it.isNotBlank() }, resumePos)

        if (startTimeoutGuard) {
            val formattedPos = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper.formatDuration(resumePos)
            startConnectionTimeout("Connection lost at $formattedPos. Check your network and try again.")
        }
    }

    private fun startConnectionTimeout(timeoutMessage: String) {
        if (connectionTimeoutJob?.isActive == true) return
        connectionTimeoutJob = scope.launch {
            if (!autoRecoveryAttempted) {
                delay(3_500L)
                val stillRecovering = _uiState.value.isBuffering && !_uiState.value.isPlaying && !_uiState.value.isEnded
                val serverOnline = com.codershubinc.aaxion_mob.core.server.ServerHandler
                    .getInstance(context).state.value.isOnline == true
                if (stillRecovering && serverOnline) {
                    autoRecoveryAttempted = true
                    launchReloadFromCurrentPosition(startTimeoutGuard = false)
                }
                delay(6_500L)
            } else {
                delay(STREAM_RECOVERY_TIMEOUT_MS)
            }

            if (!_uiState.value.isPlaying && !_uiState.value.isEnded) {
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        isRecoveringConnection = false,
                        areControlsVisible = true,
                        errorMessage = timeoutMessage
                    )
                }
            }
        }
    }

    private fun cancelConnectionTimeout() {
        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = null
    }

    override fun onPlaying() {
        cancelConnectionTimeout()
        autoRecoveryAttempted = false
        val restoreMs = pendingSeekRestoreMs
        if (restoreMs != null && restoreMs > 2_000L && _uiState.value.durationMs > restoreMs && handler.getCurrentTime() < 2_000L) {
            handler.seekTo(restoreMs)
            pendingSeekRestoreMs = null
        }
        _uiState.update {
            it.copy(
                isPlaying = true,
                isBuffering = false,
                isEnded = false,
                isRecoveringConnection = false,
                errorMessage = null
            )
        }
        scheduleControlsAutoHide()
        refreshTechnicalDetails()
        tryAutoScrobbleCurrentMedia(
            currentMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs,
            isEnded = false
        )
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = true,
            positionMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs
        )
        syncMediaSession(isPlaying = true)
    }

    override fun onPaused() {
        cancelConnectionTimeout()
        _uiState.update { it.copy(isPlaying = false) }
        saveProgress(_uiState.value.currentPositionMs)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs
        )
        syncMediaSession(isPlaying = false)
    }

    override fun onStopped() {
        _uiState.update { it.copy(isPlaying = false) }
        saveProgress(_uiState.value.currentPositionMs)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs
        )
    }

    override fun onEndReached() {
        val snapshot = _uiState.value
        val savedPos = snapshot.currentPositionMs
            .coerceAtLeast(lastKnownPlayPositionMs)
            .coerceAtLeast(0L)

        // LibVLC fires EndReached on mid-stream HTTP drops/EOF; only treat as completed near actual end.
        if (!isGenuineCompletionPosition(savedPos, snapshot.durationMs)) {
            saveProgress(savedPos, force = true, markWatched = false)
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = true,
                    isEnded = false,
                    isRecoveringConnection = true,
                    errorMessage = null,
                    currentPositionMs = savedPos,
                    areControlsVisible = true
                )
            }
            com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
                isPlaying = false,
                positionMs = savedPos,
                durationMs = snapshot.durationMs
            )
            val formattedPos = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper.formatDuration(savedPos)
            startConnectionTimeout("Stream connection dropped at $formattedPos. Check your network and try again.")
            return
        }

        cancelConnectionTimeout()
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isEnded = true,
                isRecoveringConnection = false,
                currentPositionMs = it.durationMs,
                areControlsVisible = true
            )
        }
        tryAutoScrobbleCurrentMedia(
            currentMs = _uiState.value.durationMs,
            durationMs = _uiState.value.durationMs,
            isEnded = true
        )
        saveProgress(0L, force = true, markWatched = true)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = 0L,
            durationMs = _uiState.value.durationMs
        )
        startUpNextCountdown()
    }

    override fun onBuffering(bufferPercent: Float) {
        val buffering = bufferPercent < 100f
        if (buffering && _uiState.value.isPlaying) {
            val savedPos = _uiState.value.currentPositionMs.coerceAtLeast(lastKnownPlayPositionMs)
            val formattedPos = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper.formatDuration(savedPos)
            startConnectionTimeout("Buffering timed out at $formattedPos. Tap Reload to reconnect.")
        } else if (!buffering && _uiState.value.isPlaying) {
            cancelConnectionTimeout()
        }
        _uiState.update { it.copy(isBuffering = buffering) }
    }

    override fun onTimeChanged(currentTimeMs: Long) {
        if (currentTimeMs > 0L) {
            lastKnownPlayPositionMs = currentTimeMs
        }
        if (_uiState.value.isPlaying && currentTimeMs > 0L) {
            cancelConnectionTimeout()
            autoRecoveryAttempted = false
        }
        val restoreMs = pendingSeekRestoreMs
        if (restoreMs != null && restoreMs > 2_000L && _uiState.value.durationMs > restoreMs && currentTimeMs < 2_000L) {
            handler.seekTo(restoreMs)
            pendingSeekRestoreMs = null
            return
        }
        pendingSeekRestoreMs = null
        _uiState.update {
            it.copy(
                currentPositionMs = currentTimeMs,
                isRecoveringConnection = false,
                errorMessage = null
            )
        }
        saveProgress(currentTimeMs)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = _uiState.value.isPlaying,
            positionMs = currentTimeMs,
            durationMs = _uiState.value.durationMs
        )
    }

    override fun onLengthChanged(durationMs: Long) {
        _uiState.update { it.copy(durationMs = durationMs) }
        refreshTechnicalDetails()
        val restoreMs = pendingSeekRestoreMs
        if (restoreMs != null && restoreMs > 2_000L && durationMs > restoreMs && handler.getCurrentTime() < 2_000L) {
            handler.seekTo(restoreMs)
            pendingSeekRestoreMs = null
        }
    }

    override fun onVideoSizeChanged(width: Int, height: Int) {
        _uiState.update { it.copy(videoWidth = width, videoHeight = height) }
        refreshTechnicalDetails()
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context)
            .updateInAppVideoSize(width, height)
    }

    override fun onTracksUpdated() {
        val audio = handler.getAudioTracks()
        val subs = handler.getSubtitleTracks()

        // 1. Audio track management
        var activeAudioId = userSelectedAudioId
        if (activeAudioId != null) {
            // User explicitly chose a track during this playback session; keep it
            if (audio.any { it.id == activeAudioId }) {
                if (handler.getSelectedAudioTrackId() != activeAudioId) {
                    handler.setAudioTrack(activeAudioId)
                }
            } else {
                activeAudioId = handler.getSelectedAudioTrackId()
            }
        } else if (!hasAutoAppliedAudio && audio.isNotEmpty()) {
            val prefAudioLang = TrackPreferenceManager.getPreferredAudioLanguage(context)
            val prefAudioRaw = TrackPreferenceManager.getPreferredAudioRawName(context)
            val matchedAudio = TrackPreferenceManager.matchAudioTrack(audio, prefAudioLang, prefAudioRaw)
            if (matchedAudio != null) {
                handler.setAudioTrack(matchedAudio.id)
                activeAudioId = matchedAudio.id
            } else {
                activeAudioId = handler.getSelectedAudioTrackId()
            }
            hasAutoAppliedAudio = true
        } else {
            activeAudioId = handler.getSelectedAudioTrackId()
        }

        // 2. Subtitle track management
        var activeSubId = userSelectedSubtitleId
        if (activeSubId != null) {
            // User explicitly selected a subtitle or disabled it during this session; respect it completely
            if (activeSubId == -1) {
                if (handler.getSelectedSubtitleTrackId() != -1) {
                    handler.setSubtitleTrack(-1)
                }
            } else if (subs.any { it.id == activeSubId }) {
                if (handler.getSelectedSubtitleTrackId() != activeSubId) {
                    handler.setSubtitleTrack(activeSubId)
                }
            } else {
                activeSubId = handler.getSelectedSubtitleTrackId()
            }
        } else if (!hasAutoAppliedSubtitles && subs.isNotEmpty()) {
            if (TrackPreferenceManager.hasExplicitSubtitlePreference(context)) {
                val subsEnabled = TrackPreferenceManager.areSubtitlesEnabled(context)
                if (subsEnabled) {
                    val prefSubLang = TrackPreferenceManager.getPreferredSubtitleLanguage(context)
                    val prefSubRaw = TrackPreferenceManager.getPreferredSubtitleRawName(context)
                    val matchedSub = TrackPreferenceManager.matchSubtitleTrack(subs, prefSubLang, prefSubRaw)
                    if (matchedSub != null) {
                        handler.setSubtitleTrack(matchedSub.id)
                        activeSubId = matchedSub.id
                    } else {
                        activeSubId = handler.getSelectedSubtitleTrackId()
                    }
                } else {
                    handler.setSubtitleTrack(-1)
                    activeSubId = -1
                }
            } else {
                // User has not set an explicit subtitle preference yet; keep player's default
                activeSubId = handler.getSelectedSubtitleTrackId()
            }
            hasAutoAppliedSubtitles = true
        } else {
            activeSubId = handler.getSelectedSubtitleTrackId()
        }

        _uiState.update { current ->
            current.copy(
                audioTracks = audio.map { it.copy(isSelected = it.id == activeAudioId) },
                selectedAudioTrackId = activeAudioId,
                subtitleTracks = subs.map { it.copy(isSelected = it.id == activeSubId) },
                selectedSubtitleTrackId = activeSubId
            )
        }
        refreshTechnicalDetails()
    }

    override fun onError(message: String) {
        val savedPos = _uiState.value.currentPositionMs
            .coerceAtLeast(lastKnownPlayPositionMs)
            .coerceAtLeast(0L)
        saveProgress(savedPos, force = true, markWatched = false)
        _uiState.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                isEnded = false,
                isRecoveringConnection = true,
                errorMessage = null,
                areControlsVisible = true,
                currentPositionMs = savedPos
            )
        }
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = savedPos,
            durationMs = _uiState.value.durationMs
        )
        startConnectionTimeout("$message Tap Reload to retry loading.")
    }

    fun release() {
        try {
            handler.pause()
            handler.stop()
        } catch (_: Exception) {}
        saveProgress(_uiState.value.currentPositionMs)
        BrightnessHelper.restoreDefaultBrightness(context)
        controlsHideJob?.cancel()
        gestureHideJob?.cancel()
        skipBadgeJob?.cancel()
        upNextCountdownJob?.cancel()
        connectionTimeoutJob?.cancel()
        val vlcManager = com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context)
        vlcManager.unregisterInAppController(this)
        vlcManager.dismissInAppPlayer()
        try {
            com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager.getInstance(context).clear()
            com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(context)
                .restoreLastPlayedNotificationIfIdle()
        } catch (_: Exception) {}
        scope.cancel()
        handler.release()
    }
}

internal const val STREAM_RECOVERY_TIMEOUT_MS = 10_000L

/**
 * Returns true only when [currentPositionMs] indicates the media genuinely reached its end
 * rather than aborting prematurely mid-stream due to a dropped HTTP socket.
 */
internal fun isGenuineCompletionPosition(
    currentPositionMs: Long,
    durationMs: Long
): Boolean {
    if (durationMs <= 0L) return false
    val nearEndThreshold = (durationMs - 15_000L).coerceAtLeast((durationMs * 0.92).toLong())
    return currentPositionMs >= nearEndThreshold
}
