package com.codershubinc.aaxion_mob.core.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaFormat
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import android.view.Surface
import android.util.Log
import com.codershubinc.aaxion_mob.core.media.mediasession.AaxionMediaSessionManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.formatAudioSpecLabel
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.feature.music.player.GlobalAudioEngine
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import java.util.concurrent.atomic.AtomicLong
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.buildImageViewUrl
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.core.network.buildThumbUrl
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * State representing active media playback in the Floating Island Player.
 */
data class MediaPlaybackState(
    val currentFile: FileItem? = null,
    val streamUrl: String = "",
    val artworkUrl: String? = null,
    val isVideo: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLooping: Boolean = false,
    val isShuffle: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val isExpanded: Boolean = false,
    val isVisible: Boolean = false,
    val errorMessage: String? = null,
    val queueSize: Int = 0,
    val queueIndex: Int = -1,
    val displayTitle: String? = null,
    val displayArtist: String? = null,
    val displayAlbum: String? = null,
    val musicTrackId: Long? = null,
    val audioSpecLabel: String = ""
) {
    val progressFraction: Float
        get() = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * Lightweight immutable snapshot of an item inside the active playback queue.
 */
data class PlaybackQueueItem(
    val index: Int,
    val id: Long?,
    val title: String,
    val artist: String,
    val album: String,
    val codec: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val rawPath: String
)

/**
 * Resolves local folder artwork for a track by checking for same-named image files
 * or standard cover art in the same directory.
 */
object ArtworkResolver {
    fun findArtworkUrl(
        trackFile: FileItem,
        siblingFiles: List<FileItem>?,
        baseUrl: String,
        token: String
    ): String? {
        if (siblingFiles.isNullOrEmpty()) {
            return if (trackFile.isVideo) trackFile.buildThumbUrl(baseUrl, token) else null
        }

        val trackBaseName = trackFile.nameWithoutExtension.trim()
        if (trackBaseName.isEmpty()) return null

        // 1. Exact match on track base name (e.g. "Song.jpg" for "Song.mp3")
        val exactMatch = siblingFiles.firstOrNull { sibling ->
            sibling.isImage && sibling.nameWithoutExtension.equals(trackBaseName, ignoreCase = true)
        }
        if (exactMatch != null) {
            return exactMatch.buildImageViewUrl(baseUrl, token)
        }

        // 2. Exact match ignoring punctuation and special characters
        val cleanTrack = trackBaseName.lowercase().filter { it.isLetterOrDigit() }
        if (cleanTrack.isNotEmpty()) {
            val normalizedMatch = siblingFiles.firstOrNull { sibling ->
                sibling.isImage && sibling.nameWithoutExtension.lowercase().filter { it.isLetterOrDigit() } == cleanTrack
            }
            if (normalizedMatch != null) {
                return normalizedMatch.buildImageViewUrl(baseUrl, token)
            }
        }

        // 3. Common directory album art names (cover, folder, album, poster, artwork, front)
        val directoryArtNames = setOf(
            "cover", "folder", "album", "poster", "artwork", "front", "albumart",
            "default", "backdrop", "fanart"
        )
        val directoryArt = siblingFiles.firstOrNull { sibling ->
            sibling.isImage && sibling.nameWithoutExtension.lowercase() in directoryArtNames
        }
        if (directoryArt != null) {
            return directoryArt.buildImageViewUrl(baseUrl, token)
        }

        // 4. Any image that starts with or contains the track name
        val prefixMatch = siblingFiles.firstOrNull { sibling ->
            sibling.isImage && (
                sibling.nameWithoutExtension.startsWith(trackBaseName, ignoreCase = true) ||
                trackBaseName.startsWith(sibling.nameWithoutExtension, ignoreCase = true)
            )
        }
        if (prefixMatch != null) {
            return prefixMatch.buildImageViewUrl(baseUrl, token)
        }

        // 5. Fallback for video thumbnails
        return if (trackFile.isVideo) trackFile.buildThumbUrl(baseUrl, token) else null
    }
}

/**
 * Centralized, singleton media player manager that powers in-app floating island playback.
 * Supports continuous background streaming for audio and video while users navigate the app.
 */
class MediaPlayerManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var mediaPlayer: MediaPlayer? = null
    private var currentSurface: Surface? = null
    private var playJob: Job? = null
    private var progressJob: Job? = null
    private val playbackGeneration = AtomicLong(0L)

    private var activeQueue: List<FileItem> = emptyList()
    private var originalFileQueue: List<FileItem> = emptyList()
    private var activeMusicQueue: List<MusicTrack>? = null
    private var originalMusicQueue: List<MusicTrack>? = null
    private var activeQueueIndex: Int = -1
    private var activeBaseUrl: String? = null
    private var activeToken: String? = null
    private var activeSiblingFiles: List<FileItem>? = null

    private val _state = MutableStateFlow(MediaPlaybackState())
    val state: StateFlow<MediaPlaybackState> = _state.asStateFlow()

    private val _queueItems = MutableStateFlow<List<PlaybackQueueItem>>(emptyList())
    val queueItems: StateFlow<List<PlaybackQueueItem>> = _queueItems.asStateFlow()

    private val sessionManager = AaxionMediaSessionManager.getInstance(appContext)

    init {
        scope.launch {
            _state.collect { state ->
                sessionManager.update(state)
            }
        }
    }

    companion object {
        @Volatile
        private var instance: MediaPlayerManager? = null

        fun getInstance(context: Context): MediaPlayerManager {
            return instance ?: synchronized(this) {
                instance ?: MediaPlayerManager(context.applicationContext).also { instance = it }
            }
        }
    }

    /**
     * Starts playback for a given FileItem and direct stream URL.
     * Automatically scans siblingFiles in the same directory for matching album art / poster image.
     */
    fun play(
        file: FileItem,
        streamUrl: String,
        isVideo: Boolean = file.isVideo,
        token: String? = null,
        baseUrl: String? = null,
        siblingFiles: List<FileItem>? = null,
        artworkUrlOverride: String? = null,
        displayTitle: String? = null,
        displayArtist: String? = null,
        displayAlbum: String? = null,
        musicTrackId: Long? = null
    ) {
        if (!isVideo) {
            MusicPlayerHandler.getInstance(appContext).playAudioFile(
                file = file,
                streamUrl = streamUrl,
                token = token,
                baseUrl = baseUrl,
                siblingFiles = siblingFiles,
                artworkUrlOverride = artworkUrlOverride,
                displayTitle = displayTitle,
                displayArtist = displayArtist,
                displayAlbum = displayAlbum
            )
            return
        }

        playJob?.cancel()
        val generation = playbackGeneration.incrementAndGet()
        runCatching { MusicPlayerHandler.getInstance(appContext).pause() }
        runCatching { VlcPlayerManager.getInstance(appContext).pause() }
        stopAndResetPlayer()

        playJob = scope.launch {
            if (!isActive || playbackGeneration.get() != generation) return@launch

            val effectiveBaseUrl = baseUrl ?: extractBaseUrl(streamUrl)
            val effectiveToken = token ?: extractToken(streamUrl)

            val omdb = com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb.getInstance(appContext).get(file.rawPath)
            val parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name)
            val cleanTitle = displayTitle
                ?: parsed.getFormattedTitle(omdb?.title)
                ?: omdb?.title
                ?: file.displayName(40)
            val resolvedArt = artworkUrlOverride
                ?: omdb?.posterUrl
                ?: if (effectiveBaseUrl.isNotEmpty()) {
                    ArtworkResolver.findArtworkUrl(file, siblingFiles, effectiveBaseUrl, effectiveToken)
                } else null
            val cleanArtist = displayArtist
                ?: when {
                    parsed.seasonBadgeLong != null -> "${parsed.seasonBadgeLong} • Aaxion Player"
                    omdb?.year?.isNotBlank() == true -> "${omdb.year} • Aaxion Player"
                    isVideo -> "Video • Aaxion Player"
                    else -> "Audio • Aaxion Player"
                }
            val cleanAlbum = displayAlbum
                ?: omdb?.genre?.takeIf { it.isNotBlank() && it != "N/A" }
                ?: (if (isVideo) "Movies & Series" else "Aaxion Library")

            val initialCodec = file.extension.uppercase().ifBlank { if (isVideo) "VIDEO" else "AUDIO" }
            val currentAudioSpec = if (!isVideo) formatAudioSpecLabel(initialCodec) else ""

            _state.update {
                it.copy(
                    currentFile = file,
                    streamUrl = streamUrl,
                    artworkUrl = resolvedArt,
                    isVideo = isVideo,
                    isPlaying = false,
                    isBuffering = true,
                    playbackSpeed = 1.0f,
                    currentPositionMs = 0L,
                    durationMs = 0L,
                    videoWidth = 0,
                    videoHeight = 0,
                    isExpanded = isVideo || it.isExpanded,
                    isVisible = true,
                    errorMessage = null,
                    displayTitle = cleanTitle,
                    displayArtist = cleanArtist,
                    displayAlbum = cleanAlbum,
                    musicTrackId = musicTrackId,
                    audioSpecLabel = currentAudioSpec
                )
            }

            if (activeMusicQueue == null && activeQueue.isEmpty()) {
                activeQueue = listOf(file)
                activeQueueIndex = 0
                activeBaseUrl = effectiveBaseUrl
                activeToken = effectiveToken
                activeSiblingFiles = siblingFiles
                publishQueueSnapshot()
            }

            RecentPlaybackManager.getInstance(appContext).recordPlayback(
                RecentMediaItem(
                    id = file.rawPath,
                    title = displayTitle ?: file.displayName(40),
                    subtitle = displayArtist ?: if (isVideo) "Video" else "Audio",
                    rawPath = file.rawPath,
                    isVideo = isVideo,
                    isAudio = !isVideo,
                    artworkUrl = resolvedArt,
                    durationMs = 0L,
                    progressMs = 0L,
                    size = file.size
                )
            )

            try {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    try {
                        setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                    } catch (e: Exception) {
                        // ignore permission issue if any
                    }

                    if (isVideo && currentSurface != null && currentSurface!!.isValid) {
                        setSurface(currentSurface)
                    }

                    val uri = Uri.parse(streamUrl)
                    if (!effectiveToken.isNullOrBlank()) {
                        val headers = mapOf("Authorization" to "Bearer $effectiveToken")
                        setDataSource(appContext, uri, headers)
                    } else {
                        setDataSource(appContext, uri)
                    }

                    setOnPreparedListener { player ->
                        if (playbackGeneration.get() != generation || player !== mediaPlayer) {
                            runCatching { player.reset(); player.release() }
                            return@setOnPreparedListener
                        }
                        val dur = try { player.duration.toLong().coerceAtLeast(0L) } catch (e: Exception) { 0L }
                        val resolvedSpec = if (!isVideo) {
                            extractAudioSpecFromPreparedPlayer(player, file, dur)
                        } else ""
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = true,
                                durationMs = dur,
                                audioSpecLabel = resolvedSpec.ifEmpty { it.audioSpecLabel }
                            )
                        }
                        RecentPlaybackManager.getInstance(appContext).updateProgress(file.rawPath, 0L, dur)
                        player.isLooping = _state.value.isLooping
                        applyPlaybackSpeed(player, _state.value.playbackSpeed)
                        player.start()
                        startProgressTracker()
                    }

                    setOnVideoSizeChangedListener { _, width, height ->
                        if (width > 0 && height > 0) {
                            _state.update { it.copy(videoWidth = width, videoHeight = height) }
                        }
                    }

                    setOnBufferingUpdateListener { _, _ ->
                        // Buffering update
                    }

                    setOnInfoListener { _, what, _ ->
                        when (what) {
                            MediaPlayer.MEDIA_INFO_BUFFERING_START ->
                                _state.update { it.copy(isBuffering = true) }
                            MediaPlayer.MEDIA_INFO_BUFFERING_END ->
                                _state.update { it.copy(isBuffering = false) }
                        }
                        false
                    }

                    setOnCompletionListener {
                        if (!_state.value.isLooping && hasNextTrack()) {
                            playNext()
                        } else if (!_state.value.isLooping) {
                            _state.update { it.copy(isPlaying = false, currentPositionMs = it.durationMs) }
                            stopProgressTracker()
                        }
                    }

                    setOnErrorListener { _, what, extra ->
                        Log.e(
                            "MediaPlayerManager",
                            "MediaPlayer error what=${GlobalAudioEngine.decodeMediaErrorWhat(what)}($what) " +
                                "extra=${GlobalAudioEngine.decodeMediaErrorExtra(extra)}($extra) " +
                                "file=${file.rawPath} url=${GlobalAudioEngine.redactUrlForLog(streamUrl)}"
                        )
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Playback error (${GlobalAudioEngine.decodeMediaErrorWhat(what)}, ${GlobalAudioEngine.decodeMediaErrorExtra(extra)})"
                            )
                        }
                        stopProgressTracker()
                        true
                    }

                    prepareAsync()
                }

                mediaPlayer = mp
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = e.message ?: "Failed to initialize playback"
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        try {
            if (mp.isPlaying) {
                mp.pause()
                _state.update { it.copy(isPlaying = false) }
                stopProgressTracker()
            } else {
                mp.start()
                _state.update { it.copy(isPlaying = true) }
                startProgressTracker()
            }
        } catch (e: Exception) {
            // Player might be in an invalid state
        }
    }

    fun play() {
        val mp = mediaPlayer ?: return
        try {
            if (!mp.isPlaying) {
                mp.start()
                _state.update { it.copy(isPlaying = true) }
                startProgressTracker()
            }
        } catch (_: Exception) {}
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        try {
            if (mp.isPlaying) {
                mp.pause()
                _state.update { it.copy(isPlaying = false) }
                stopProgressTracker()
            }
        } catch (_: Exception) {}
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        try {
            val clamped = positionMs.coerceIn(0L, _state.value.durationMs)
            mp.seekTo(clamped.toInt())
            _state.update { it.copy(currentPositionMs = clamped) }
        } catch (e: Exception) {
            // ignore
        }
    }

    fun seekRelative(offsetMs: Long) {
        val current = _state.value.currentPositionMs
        seekTo(current + offsetMs)
    }

    fun toggleLoop() {
        val newLoop = !_state.value.isLooping
        _state.update { it.copy(isLooping = newLoop) }
        try {
            mediaPlayer?.isLooping = newLoop
        } catch (e: Exception) {
            // ignore
        }
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { it.copy(isExpanded = expanded) }
    }

    fun toggleExpanded() {
        _state.update { it.copy(isExpanded = !it.isExpanded) }
    }

    /**
     * If artwork was missing at start, dynamically resolves it from current folder files.
     */
    fun syncArtworkIfAvailable(siblingFiles: List<FileItem>, baseUrl: String, token: String) {
        val current = _state.value.currentFile ?: return
        if (_state.value.artworkUrl == null) {
            val art = ArtworkResolver.findArtworkUrl(current, siblingFiles, baseUrl, token)
            if (art != null) {
                _state.update { it.copy(artworkUrl = art) }
            }
        }
    }

    /**
     * Sets playback speed (0.75x, 1.0x, 1.25x, 1.5x, 2.0x).
     */
    fun setPlaybackSpeed(speed: Float) {
        val mp = mediaPlayer ?: return
        applyPlaybackSpeed(mp, speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
        val current = _state.value.playbackSpeed
        val nextIdx = (speeds.indexOf(current) + 1).let { if (it in speeds.indices) it else 0 }
        setPlaybackSpeed(speeds[nextIdx])
    }

    /**
     * Starts playback for a single server-indexed MusicTrack.
     */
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

    /**
     * Starts queue playback for a list of server-indexed MusicTracks with optional shuffle.
     */
    fun playMusicQueue(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        token: String,
        baseUrl: String
    ) {
        if (tracks.isEmpty()) return
        originalMusicQueue = tracks
        originalFileQueue = emptyList()
        val safeStart = startIndex.coerceIn(0, tracks.size - 1)
        val queue = if (shuffle) {
            val selected = tracks[safeStart]
            listOf(selected) + tracks.filterIndexed { index, _ -> index != safeStart }.shuffled()
        } else {
            tracks
        }
        val effectiveIdx = if (shuffle) 0 else safeStart
        activeMusicQueue = queue
        activeQueue = emptyList()
        activeBaseUrl = baseUrl
        activeToken = token
        activeSiblingFiles = null
        activeQueueIndex = effectiveIdx
        _state.update { it.copy(isShuffle = shuffle, queueSize = queue.size, queueIndex = effectiveIdx) }
        publishQueueSnapshot()
        playMusicQueueTrack(queue[effectiveIdx], baseUrl, token)
    }

    /**
     * Starts playback for a list of tracks with optional shuffle.
     * Automatically sets the active queue and starts with startIndex.
     */
    fun playQueue(
        tracks: List<FileItem>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        token: String? = null,
        baseUrl: String? = null,
        siblingFiles: List<FileItem>? = null
    ) {
        if (tracks.isEmpty()) return
        originalFileQueue = tracks
        originalMusicQueue = null
        val safeStart = startIndex.coerceIn(0, tracks.size - 1)
        val queue = if (shuffle) {
            val selected = tracks[safeStart]
            listOf(selected) + tracks.filterIndexed { index, _ -> index != safeStart }.shuffled()
        } else {
            tracks
        }
        val effectiveIdx = if (shuffle) 0 else safeStart
        activeMusicQueue = null
        activeQueue = queue
        activeBaseUrl = baseUrl
        activeToken = token
        activeSiblingFiles = siblingFiles
        activeQueueIndex = effectiveIdx
        _state.update { it.copy(isShuffle = shuffle, queueSize = queue.size, queueIndex = effectiveIdx) }
        publishQueueSnapshot()
        playFileQueueItem(queue[effectiveIdx], baseUrl, token, siblingFiles)
    }

    /**
     * Toggles shuffle mode on the active queue while keeping the playing track active.
     */
    fun toggleShuffle() {
        val mQueue = activeMusicQueue
        if (!mQueue.isNullOrEmpty()) {
            val newShuffle = !_state.value.isShuffle
            val currentItem = mQueue.getOrNull(activeQueueIndex) ?: mQueue.first()
            val updatedQueue = if (newShuffle) {
                listOf(currentItem) + mQueue.filter { it.id != currentItem.id || it !== currentItem }.shuffled()
            } else {
                originalMusicQueue ?: mQueue
            }
            val newIndex = updatedQueue.indexOfFirst { it.id == currentItem.id && it.filePath == currentItem.filePath }
                .coerceAtLeast(0)
            activeMusicQueue = updatedQueue
            activeQueueIndex = newIndex
            _state.update { it.copy(isShuffle = newShuffle, queueIndex = newIndex, queueSize = updatedQueue.size) }
            publishQueueSnapshot()
            return
        }

        if (activeQueue.isNotEmpty()) {
            val newShuffle = !_state.value.isShuffle
            val currentFile = activeQueue.getOrNull(activeQueueIndex) ?: activeQueue.first()
            val updatedQueue = if (newShuffle) {
                listOf(currentFile) + activeQueue.filter { it !== currentFile && it.rawPath != currentFile.rawPath }.shuffled()
            } else {
                originalFileQueue.ifEmpty { activeQueue }
            }
            val newIndex = updatedQueue.indexOfFirst { it.rawPath == currentFile.rawPath }
                .coerceAtLeast(0)
            activeQueue = updatedQueue
            activeQueueIndex = newIndex
            _state.update { it.copy(isShuffle = newShuffle, queueIndex = newIndex, queueSize = updatedQueue.size) }
            publishQueueSnapshot()
        }
    }

    /**
     * Jumps playback directly to [index] inside the active queue.
     */
    fun playQueueAtIndex(index: Int) {
        val mQueue = activeMusicQueue
        if (!mQueue.isNullOrEmpty()) {
            if (index !in mQueue.indices) return
            activeQueueIndex = index
            _state.update { it.copy(queueIndex = index) }
            playMusicQueueTrack(mQueue[index], activeBaseUrl ?: "", activeToken ?: "")
            return
        }

        if (index in activeQueue.indices) {
            activeQueueIndex = index
            _state.update { it.copy(queueIndex = index) }
            playFileQueueItem(activeQueue[index], activeBaseUrl, activeToken, activeSiblingFiles)
        }
    }

    fun playNext() {
        val mQueue = activeMusicQueue
        if (!mQueue.isNullOrEmpty()) {
            val nextIdx = if (activeQueueIndex + 1 < mQueue.size) {
                activeQueueIndex + 1
            } else if (_state.value.isLooping) {
                0
            } else return
            playQueueAtIndex(nextIdx)
            return
        }

        if (activeQueue.isEmpty()) return
        val nextIdx = if (activeQueueIndex + 1 < activeQueue.size) {
            activeQueueIndex + 1
        } else if (_state.value.isLooping) {
            0
        } else return
        playQueueAtIndex(nextIdx)
    }

    fun playPrevious() {
        val total = activeMusicQueue?.size ?: activeQueue.size
        if (total == 0) return
        if (_state.value.currentPositionMs > 3000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (activeQueueIndex - 1 >= 0) {
            activeQueueIndex - 1
        } else {
            0
        }
        playQueueAtIndex(prevIdx)
    }

    private fun playMusicQueueTrack(track: MusicTrack, baseUrl: String, token: String) {
        val fileItem = track.toFileItem()
        val streamUrl = AaxionUrlBuilder.buildMusicStreamUrl(baseUrl, track.id, token)
        val artworkUrl = if (track.imagePath.isNotBlank()) {
            AaxionUrlBuilder.buildMusicArtworkUrl(baseUrl, track.imagePath, token)
        } else null

        play(
            file = fileItem,
            streamUrl = streamUrl,
            isVideo = false,
            token = token,
            baseUrl = baseUrl,
            artworkUrlOverride = artworkUrl,
            displayTitle = track.displayTitle,
            displayArtist = track.displayArtist,
            displayAlbum = track.album,
            musicTrackId = track.id
        )
    }

    private fun playFileQueueItem(
        target: FileItem,
        baseUrl: String?,
        token: String?,
        siblingFiles: List<FileItem>?
    ) {
        val effectiveBase = baseUrl ?: extractBaseUrl(target.rawPath)
        val effectiveTkn = token ?: ""
        val streamUrl = target.buildStreamUrl(effectiveBase, effectiveTkn)
        play(
            file = target,
            streamUrl = streamUrl,
            isVideo = target.isVideo,
            token = effectiveTkn,
            baseUrl = effectiveBase,
            siblingFiles = siblingFiles
        )
    }

    private fun publishQueueSnapshot() {
        val base = activeBaseUrl ?: ""
        val tkn = activeToken ?: ""
        val mQueue = activeMusicQueue
        if (!mQueue.isNullOrEmpty()) {
            _queueItems.value = mQueue.mapIndexed { idx, track ->
                PlaybackQueueItem(
                    index = idx,
                    id = track.id,
                    title = track.cleanTitle,
                    artist = track.displayArtist,
                    album = track.album,
                    codec = track.codecLabel,
                    durationMs = (track.duration * 1000.0).toLong().coerceAtLeast(0L),
                    artworkUrl = if (track.imagePath.isNotBlank()) {
                        AaxionUrlBuilder.buildMusicArtworkUrl(base, track.imagePath, tkn)
                    } else null,
                    rawPath = track.filePath
                )
            }
            return
        }

        _queueItems.value = activeQueue.mapIndexed { idx, file ->
            PlaybackQueueItem(
                index = idx,
                id = null,
                title = file.nameWithoutExtension.ifBlank { file.name },
                artist = file.path.substringBeforeLast('/').substringAfterLast('/', "Drive Library"),
                album = "",
                codec = file.extension.uppercase().ifBlank { "AUDIO" },
                durationMs = 0L,
                artworkUrl = if (base.isNotEmpty()) {
                    ArtworkResolver.findArtworkUrl(file, activeSiblingFiles, base, tkn)
                } else null,
                rawPath = file.rawPath
            )
        }
    }

    private fun extractAudioSpecFromPreparedPlayer(
        player: MediaPlayer,
        file: FileItem,
        durationMs: Long
    ): String {
        val codec = file.extension.uppercase().ifBlank { "AUDIO" }
        var sampleRate = 0
        var channels = 2
        var bitrateKbps = 0

        try {
            val audioTrack = player.trackInfo?.firstOrNull {
                it.trackType == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO
            }
            val fmt = audioTrack?.format
            if (fmt != null) {
                if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    bitrateKbps = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                }
            }
        } catch (_: Exception) {
            // Some codecs do not expose TrackInfo format metadata
        }

        if (bitrateKbps <= 0 && file.size > 0L && durationMs > 0L) {
            val est = ((file.size * 8.0) / durationMs).toInt()
            if (est in 32..6000) bitrateKbps = est
        }

        return formatAudioSpecLabel(
            codec = codec,
            sampleRateHz = sampleRate,
            channelCount = channels,
            bitrateKbps = bitrateKbps
        )
    }

    fun hasNextTrack(): Boolean {
        val size = activeMusicQueue?.size ?: activeQueue.size
        return size > 0 && (activeQueueIndex + 1 < size || _state.value.isLooping)
    }

    fun hasPreviousTrack(): Boolean {
        val size = activeMusicQueue?.size ?: activeQueue.size
        return size > 0 && activeQueueIndex > 0
    }

    private fun applyPlaybackSpeed(player: MediaPlayer, speed: Float) {
        try {
            val params = player.playbackParams
            params.speed = speed
            player.playbackParams = params
        } catch (e: Exception) {
            // ignore if unsupported on current audio device
        }
    }

    private fun extractBaseUrl(url: String): String {
        return if (url.contains(ApiEndpoints.API_PREFIX)) url.substringBefore(ApiEndpoints.API_PREFIX) else ""
    }

    private fun extractToken(url: String): String {
        return if (url.contains("tkn=")) url.substringAfter("tkn=").substringBefore("&") else ""
    }

    fun attachSurface(surface: Surface?) {
        if (currentSurface != null && currentSurface != surface) {
            try {
                currentSurface?.release()
            } catch (e: Exception) {
                // ignore
            }
        }
        currentSurface = surface
        try {
            if (surface != null && surface.isValid) {
                mediaPlayer?.setSurface(surface)
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    fun detachSurface() {
        try {
            mediaPlayer?.setSurface(null)
        } catch (e: Exception) {
            // ignore
        }
        try {
            currentSurface?.release()
        } catch (e: Exception) {
            // ignore
        }
        currentSurface = null
    }

    fun close() {
        val wasVisible = _state.value.isVisible
        stopProgressTracker()
        stopAndResetPlayer()
        detachSurface()
        activeMusicQueue = null
        originalMusicQueue = null
        activeQueue = emptyList()
        originalFileQueue = emptyList()
        activeQueueIndex = -1
        _queueItems.value = emptyList()
        _state.update { MediaPlaybackState() }
        // Only touch the shared MediaSession if this video player actually owned it
        if (wasVisible) {
            val musicHandler = com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(appContext)
            if (musicHandler.hasActiveBackgroundSession()) {
                musicHandler.restoreLastPlayedNotificationIfIdle()
            } else {
                sessionManager.clear()
                musicHandler.restoreLastPlayedNotificationIfIdle()
            }
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    try {
                        if (mp.isPlaying) {
                            val pos = mp.currentPosition.toLong()
                            val dur = mp.duration.toLong().coerceAtLeast(0L)
                            _state.update { it.copy(currentPositionMs = pos, durationMs = dur, isPlaying = true) }
                        }
                    } catch (e: Exception) {
                        // ignore state query error during transition
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun stopAndResetPlayer() {
        stopProgressTracker()
        val existing = mediaPlayer
        mediaPlayer = null
        existing?.let { mp ->
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    fun release() {
        // Never release the shared process-wide AaxionMediaSessionManager singleton here;
        // MusicPlayerHandler shares it for background playback, artwork, and Bluetooth controls.
        close()
    }
}
