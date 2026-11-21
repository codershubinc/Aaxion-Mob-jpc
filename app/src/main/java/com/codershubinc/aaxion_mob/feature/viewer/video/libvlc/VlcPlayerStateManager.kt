package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc

import android.content.Context
import android.net.Uri
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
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
            controlsHideJob?.cancel()
            _uiState.update { it.copy(areControlsVisible = true) }
        } else {
            scheduleControlsAutoHide()
        }
    }
    private var gestureHideJob: Job? = null
    private var skipBadgeJob: Job? = null
    private var lastRecordedProgressMs: Long = 0L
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
    private var hasAutoScrobbledCurrentMedia = false

    init {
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

        _uiState.update {
            it.copy(
                title = initialCurated.title,
                curatedSubtitle = initialCurated.playerSubtitle,
                curatedRating = initialCurated.omdbItem?.formattedRating?.takeIf { r -> r.isNotBlank() },
                curatedPosterUrl = initialCurated.posterUrl,
                omdbItem = initialCurated.omdbItem,
                rawPath = currentFile.rawPath,
                fileSize = currentFile.size,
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
        saveProgress(_uiState.value.currentPositionMs)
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
        saveProgress(positionMs)
        resetControlsTimer()
    }

    override fun seekDelta(deltaMs: Long) {
        if (_uiState.value.isLocked) return
        handler.seekDelta(deltaMs)
        val newPos = (_uiState.value.currentPositionMs + deltaMs).coerceAtLeast(0L)
        _uiState.update { it.copy(currentPositionMs = newPos) }
        saveProgress(newPos)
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
        } else {
            val selectedTrack = _uiState.value.subtitleTracks.firstOrNull { it.id == trackId }
                ?: handler.getSubtitleTracks().firstOrNull { it.id == trackId }
            if (selectedTrack != null) {
                TrackPreferenceManager.setPreferredSubtitle(context, selectedTrack.name)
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
    }

    fun adjustAudioDelay(deltaUs: Long) {
        val newDelay = _uiState.value.audioDelayUs + deltaUs
        handler.setAudioDelay(newDelay)
        _uiState.update { it.copy(audioDelayUs = newDelay) }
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
            val episodesList = EpisodeHelper.fetchDirectoryEpisodes(
                currentFile = currentFile,
                serverUri = effectiveServerUri,
                token = effectiveToken.takeIf { it.isNotBlank() },
                cacheDb = cacheDb
            )
            _uiState.update {
                it.copy(
                    episodes = episodesList,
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
        if (!currentArtworkUrl.isNullOrBlank()) {
            return currentArtworkUrl
        }
        val omdbDb = OmdbMetadataCacheDb.getInstance(context)
        val parsed = MediaTitleParser.parse(currentFile.name, isSeriesHint = true)
        val omdb = omdbDb.getForMedia(parsed, currentFile.rawPath) ?: omdbDb.get(currentFile.rawPath)

        val poster = omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }
        if (!poster.isNullOrBlank()) {
            val cached = PosterCacheManager.getInstance(context).getCachedFile(poster)
            val resolved = if (cached != null && cached.exists()) cached.absolutePath else poster
            currentArtworkUrl = resolved
            return resolved
        }

        if (currentFile.isVideo && effectiveServerUri.isNotBlank()) {
            val thumb = AaxionUrlBuilder.buildThumbUrl(effectiveServerUri, currentFile.rawPath, effectiveToken)
            currentArtworkUrl = thumb
            return thumb
        }
        return null
    }

    /**
     * Background query that resolves OMDB poster metadata (fetching from OMDB if not cached yet),
     * caches the poster to disk, and updates the system MediaSession notification with high-res artwork.
     */
    private fun loadArtworkForCurrentMedia() {
        scope.launch(Dispatchers.IO) {
            val dirManager = com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context)
            val dirType = dirManager.resolveDirectoryType(currentFile.rawPath)
            val isSeries = dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES ||
                (dirType != com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES)

            val omdbDb = OmdbMetadataCacheDb.getInstance(context)
            val parsed = MediaTitleParser.parse(currentFile.name, isSeriesHint = isSeries)
            var omdb = omdbDb.getForMedia(parsed, currentFile.rawPath) ?: omdbDb.get(currentFile.rawPath)

            if (omdb == null) {
                omdb = OmdbClient.fetchMetadata(context, parsed, currentFile.rawPath)
            }

            val poster = omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }
            val resolved = if (!poster.isNullOrBlank()) {
                val cached = PosterCacheManager.getInstance(context).getCachedFile(poster)
                if (cached != null && cached.exists()) cached.absolutePath else poster
            } else if (currentFile.isVideo && effectiveServerUri.isNotBlank()) {
                AaxionUrlBuilder.buildThumbUrl(effectiveServerUri, currentFile.rawPath, effectiveToken)
            } else null

            if (!resolved.isNullOrBlank() && resolved != currentArtworkUrl) {
                currentArtworkUrl = resolved
            }

            val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.resolve(
                context = context,
                file = currentFile,
                fallbackArtworkUrl = currentArtworkUrl ?: resolved
            )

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
                val currentItems = recentMgr.recentItems.value
                val existing = currentItems.firstOrNull { it.rawPath == currentFile.rawPath }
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
            com.codershubinc.aaxion_mob.core.media.AaxionMediaSessionManager.getInstance(context).updateForMedia(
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
            saveProgress(_uiState.value.currentPositionMs)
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
            hasAutoAppliedAudio = false
            hasAutoAppliedSubtitles = false
            userSelectedAudioId = null
            userSelectedSubtitleId = null
            hasAutoScrobbledCurrentMedia = false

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
                    isInCustomMediaDir = inCustomDir,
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
        val list = _uiState.value.episodes
        val currentIdx = list.indexOfFirst { it.isCurrent }
        if (currentIdx != -1 && currentIdx + 1 < list.size) {
            switchEpisode(list[currentIdx + 1].file)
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

    private fun saveProgress(currentMs: Long) {
        if (Math.abs(currentMs - lastRecordedProgressMs) > 1000L) {
            lastRecordedProgressMs = currentMs
            val activeFile = currentFile
            val activeStream = currentStreamUrl
            val duration = _uiState.value.durationMs

            // 50% Watch Library auto-scrobble check
            if (!hasAutoScrobbledCurrentMedia && duration > 10_000L && currentMs >= (duration * 0.50f)) {
                val dirManager = com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context)
                val dirType = dirManager.resolveDirectoryType(activeFile.rawPath)
                val isInCustomDir = dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES ||
                    dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES

                val parsed = MediaTitleParser.parse(activeFile.name)
                val omdb = _uiState.value.omdbItem
                val isIgnored = _uiState.value.isNeverAddToWatchLibrary ||
                    WatchLibraryManager.isNeverAddToWatchLibrary(context, omdb?.imdbId, omdb?.title ?: parsed.cleanTitle)

                // Only auto-scrobble if the video is inside a designated Movies/Series custom directory
                if (isInCustomDir && !isIgnored && WatchLibraryManager.isAutoScrobbleEnabled(context) && WatchLibraryManager.getApiKey(context).isNotBlank()) {
                    hasAutoScrobbledCurrentMedia = true
                    scrobbleToWatchLibrary(isManual = false)
                }
            }

            scope.launch(Dispatchers.IO) {
                val db = VideoMetadataCacheDb.getInstance(context)
                db.upsert(
                    VideoPlaybackMeta(
                        rawPath = activeFile.rawPath,
                        title = activeFile.name,
                        streamUrl = activeStream,
                        positionMs = currentMs,
                        durationMs = duration,
                        fileSize = activeFile.size,
                        lastWatchedTs = System.currentTimeMillis(),
                        source = "LIBVLC_INAPP"
                    )
                )
                com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context).updateProgress(
                    rawPath = activeFile.rawPath,
                    positionMs = currentMs,
                    durationMs = duration
                )
            }
        }
    }

    /**
     * Checks whether the current media exists in the Watch Library backend, updating UI state.
     */
    fun checkWatchLibraryStatus(explicitImdbId: String? = null) {
        val dirManager = com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context)
        val dirType = dirManager.resolveDirectoryType(currentFile.rawPath)
        val inCustomDir = dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES ||
            dirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES

        val parsed = MediaTitleParser.parse(currentFile.name)
        val omdb = OmdbMetadataCacheDb.getInstance(context).getForMedia(parsed, currentFile.rawPath)
        val title = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
        val identifier = explicitImdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
            ?: omdb?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
            ?: parsed.cleanTitle

        val isIgnored = WatchLibraryManager.isNeverAddToWatchLibrary(context, identifier, title)
        _uiState.update { it.copy(isNeverAddToWatchLibrary = isIgnored, isInCustomMediaDir = inCustomDir) }

        val baseUrl = WatchLibraryManager.getBaseUrl(context)
        if (baseUrl.isBlank()) {
            _uiState.update { it.copy(watchLibraryStatus = WatchLibraryMediaStatus.Unconfigured) }
            return
        }

        scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(watchLibraryStatus = WatchLibraryMediaStatus.Checking) }
            }

            val res = WatchLibraryManager.checkMediaExists(context, identifier)
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    val newStatus = when (res) {
                        is WatchLibraryResult.Success -> {
                            if (res.data != null) WatchLibraryMediaStatus.InLibrary(res.data)
                            else WatchLibraryMediaStatus.NotInLibrary
                        }
                        is WatchLibraryResult.Error -> {
                            WatchLibraryMediaStatus.Error(res.message)
                        }
                    }
                    current.copy(watchLibraryStatus = newStatus)
                }
            }
        }
    }

    /**
     * Toggles the "Never add to Watch Library" local preference for the current media title/show.
     */
    fun toggleNeverAddToWatchLibrary(neverAdd: Boolean) {
        val omdb = _uiState.value.omdbItem
        val parsed = MediaTitleParser.parse(currentFile.name)
        val title = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
        val imdbId = omdb?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }

        WatchLibraryManager.setNeverAddToWatchLibrary(context, imdbId, title, neverAdd)
        _uiState.update { it.copy(isNeverAddToWatchLibrary = neverAdd) }

        if (neverAdd) {
            AaxionToast.info("Title excluded from Watch Library (saved locally)")
        } else {
            AaxionToast.info("Title unblocked for Watch Library")
            checkWatchLibraryStatus(imdbId)
        }
    }

    /**
     * Scrobbles current media to Watch Library (either automatically at 50% or manually on user demand).
     */
    fun scrobbleToWatchLibrary(isManual: Boolean = true) {
        scope.launch {
            val apiKey = WatchLibraryManager.getApiKey(context)
            if (apiKey.isBlank()) {
                if (isManual) {
                    AaxionToast.warning("Watch Library API key is not configured in Settings")
                }
                return@launch
            }

            _uiState.update { it.copy(isScrobbling = true) }

            val currentState = _uiState.value
            val omdb = currentState.omdbItem
            val parsed = MediaTitleParser.parse(currentFile.name)
            val isSeries = parsed.isSeries || parsed.seasonNumber != null || parsed.episodeNumber != null

            val title = omdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
            var imdbId = omdb?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }

            if (imdbId == null) {
                val omdbFetched = withContext(Dispatchers.IO) {
                    OmdbClient.fetchMetadata(context, parsed, currentFile.rawPath)
                }
                imdbId = omdbFetched?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
            }

            val resolvedImdbId = imdbId ?: ("tt" + Math.abs((parsed.cleanTitle + (parsed.year ?: "")).hashCode()))
            val ratingDouble = omdb?.rating?.toDoubleOrNull()
            val season = parsed.seasonNumber ?: 1
            val episode = parsed.episodeNumber ?: 1

            val result = withContext(Dispatchers.IO) {
                WatchLibraryManager.scrobble(
                    context = context,
                    imdbId = resolvedImdbId,
                    type = if (isSeries) "series" else "movie",
                    title = title,
                    season = if (isSeries) season else null,
                    episode = if (isSeries) episode else null,
                    rating = ratingDouble
                )
            }

            _uiState.update { it.copy(isScrobbling = false) }

            when (result) {
                is WatchLibraryResult.Success -> {
                    hasAutoScrobbledCurrentMedia = true
                    _uiState.update { it.copy(watchLibraryStatus = WatchLibraryMediaStatus.InLibrary(result.data)) }
                    val displayMsg = if (isSeries) {
                        "Scrobbled to Watch Library: $title S%02dE%02d".format(season, episode)
                    } else {
                        "Scrobbled to Watch Library: $title"
                    }
                    AaxionToast.success(displayMsg)
                }
                is WatchLibraryResult.Error -> {
                    if (isManual) {
                        AaxionToast.error("Scrobble failed: ${result.message}")
                    }
                }
            }
        }
    }

    // --- VlcPlaybackListener Callbacks ---

    override fun onPlaying() {
        _uiState.update {
            it.copy(
                isPlaying = true,
                isBuffering = false,
                isEnded = false,
                errorMessage = null
            )
        }
        scheduleControlsAutoHide()
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = true,
            positionMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs
        )
        syncMediaSession(isPlaying = true)
    }

    override fun onPaused() {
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
        _uiState.update {
            it.copy(
                isPlaying = false,
                isEnded = true,
                currentPositionMs = it.durationMs,
                areControlsVisible = true
            )
        }
        saveProgress(0L)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = 0L,
            durationMs = _uiState.value.durationMs
        )
    }

    override fun onBuffering(bufferPercent: Float) {
        val buffering = bufferPercent < 100f
        _uiState.update { it.copy(isBuffering = buffering) }
    }

    override fun onTimeChanged(currentTimeMs: Long) {
        _uiState.update { it.copy(currentPositionMs = currentTimeMs) }
        saveProgress(currentTimeMs)
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = _uiState.value.isPlaying,
            positionMs = currentTimeMs,
            durationMs = _uiState.value.durationMs
        )
    }

    override fun onLengthChanged(durationMs: Long) {
        _uiState.update { it.copy(durationMs = durationMs) }
    }

    override fun onVideoSizeChanged(width: Int, height: Int) {
        _uiState.update { it.copy(videoWidth = width, videoHeight = height) }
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
    }

    override fun onError(message: String) {
        _uiState.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = message
            )
        }
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context).updateInAppPlaybackState(
            isPlaying = false,
            positionMs = _uiState.value.currentPositionMs,
            durationMs = _uiState.value.durationMs
        )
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
        val vlcManager = com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context)
        vlcManager.unregisterInAppController(this)
        vlcManager.dismissInAppPlayer()
        try {
            com.codershubinc.aaxion_mob.core.media.AaxionMediaSessionManager.getInstance(context).clear()
        } catch (_: Exception) {}
        scope.cancel()
        handler.release()
    }
}
