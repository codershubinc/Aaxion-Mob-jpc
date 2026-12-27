package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc

import android.content.Context
import android.net.Uri
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.VlcOptionsHelper
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Listener interface for low-level LibVLC playback and track lifecycle events.
 */
interface VlcPlaybackListener {
    fun onPlaying()
    fun onPaused()
    fun onStopped()
    fun onEndReached()
    fun onBuffering(bufferPercent: Float)
    fun onTimeChanged(currentTimeMs: Long)
    fun onLengthChanged(durationMs: Long)
    fun onVideoSizeChanged(width: Int, height: Int)
    fun onTracksUpdated()
    fun onError(message: String)
}

/**
 * Low-level controller encapsulating LibVLC instance, Media, and MediaPlayer lifecycles,
 * codec hardware acceleration options, track queries, and view attachments.
 */
class VlcPlayerHandler(
    private val context: Context,
    private val listener: VlcPlaybackListener? = null
) {
    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentMedia: Media? = null
    private var isAttached: Boolean = false

    init {
        initializeLibVlc()
    }

    private fun initializeLibVlc() {
        try {
            val options = VlcOptionsHelper.buildOptions(
                networkCachingMs = 3000,
                enableHardwareAcceleration = true
            )
            libVlc = LibVLC(context.applicationContext, options)
            mediaPlayer = MediaPlayer(libVlc).apply {
                setEventListener { event ->
                    handleVlcEvent(event)
                }
            }
        } catch (e: Exception) {
            listener?.onError("Failed to initialize VLC core: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun handleVlcEvent(event: MediaPlayer.Event) {
        val player = mediaPlayer ?: return
        when (event.type) {
            MediaPlayer.Event.Playing -> listener?.onPlaying()
            MediaPlayer.Event.Paused -> listener?.onPaused()
            MediaPlayer.Event.Stopped -> listener?.onStopped()
            MediaPlayer.Event.EndReached -> listener?.onEndReached()
            MediaPlayer.Event.Buffering -> listener?.onBuffering(event.buffering)
            MediaPlayer.Event.TimeChanged -> listener?.onTimeChanged(event.timeChanged)
            MediaPlayer.Event.LengthChanged -> listener?.onLengthChanged(event.lengthChanged)
            MediaPlayer.Event.Vout -> {
                val vout = player.currentVideoTrack
                if (vout != null) {
                    listener?.onVideoSizeChanged(vout.width, vout.height)
                }
                listener?.onTracksUpdated()
            }
            MediaPlayer.Event.ESAdded,
            MediaPlayer.Event.ESDeleted,
            MediaPlayer.Event.ESSelected -> {
                listener?.onTracksUpdated()
            }
            MediaPlayer.Event.EncounteredError -> {
                listener?.onError("VLC encountered an error while playing stream.")
            }
        }
    }

    /**
     * Attaches LibVLC video rendering output to the provided [VLCVideoLayout].
     */
    fun attachViews(layout: VLCVideoLayout) {
        val player = mediaPlayer ?: return
        if (!isAttached) {
            player.attachViews(layout, null, true, false)
            isAttached = true
        }
    }

    /**
     * Detaches LibVLC video rendering output.
     */
    fun detachViews() {
        val player = mediaPlayer ?: return
        if (isAttached) {
            player.detachViews()
            isAttached = false
        }
    }

    /**
     * Starts playing media from the given [streamUri].
     */
    fun playMedia(
        streamUri: Uri,
        token: String? = null,
        startPositionMs: Long = 0L
    ) {
        val vlc = libVlc ?: return
        val player = mediaPlayer ?: return

        try {
            currentMedia?.release()
            currentMedia = Media(vlc, streamUri).apply {
                if (!token.isNullOrBlank()) {
                    addOption(":http-header=Authorization: Bearer $token")
                }
                // Media caching and HTTP reconnect flags
                addOption(":network-caching=3000")
                addOption(":file-caching=1500")
                addOption(":http-reconnect")
            }

            player.media = currentMedia
            player.play()

            if (startPositionMs > 0L) {
                player.time = startPositionMs
            }
        } catch (e: Exception) {
            listener?.onError("Failed to play media: ${e.localizedMessage}")
        }
    }

    fun play() {
        mediaPlayer?.play()
    }

    fun pause() {
        mediaPlayer?.pause()
    }

    fun stop() {
        mediaPlayer?.stop()
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val target = positionMs.coerceIn(0L, player.length.coerceAtLeast(0L))
        player.time = target
    }

    fun seekDelta(deltaMs: Long) {
        val player = mediaPlayer ?: return
        val target = (player.time + deltaMs).coerceIn(0L, player.length.coerceAtLeast(0L))
        player.time = target
    }

    fun setPlaybackRate(rate: Float) {
        mediaPlayer?.rate = rate.coerceIn(0.25f, 4.0f)
    }

    fun setAspectRatio(mode: AspectRatio) {
        val player = mediaPlayer ?: return
        player.aspectRatio = mode.vlcRatio
        player.scale = mode.scale
    }

    /**
     * Retrieves all available audio tracks from the media file (excluding the internal -1 track).
     */
    fun getAudioTracks(): List<AudioTrack> {
        val player = mediaPlayer ?: return emptyList()
        val descriptions = player.audioTracks ?: return emptyList()
        val selectedId = player.audioTrack

        return descriptions
            .filter { it.id != -1 }
            .map { desc ->
                AudioTrack(
                    id = desc.id,
                    name = desc.name ?: "Audio Track ${desc.id}",
                    isSelected = desc.id == selectedId
                )
            }
    }

    /**
     * Returns the currently active audio track ID or -1 if disabled/unavailable.
     */
    fun getSelectedAudioTrackId(): Int {
        return mediaPlayer?.audioTrack ?: -1
    }

    /**
     * Selects an audio track by ID (-1 to disable).
     */
    fun setAudioTrack(trackId: Int): Boolean {
        val player = mediaPlayer ?: return false
        return player.setAudioTrack(trackId)
    }

    /**
     * Retrieves all available subtitle (SPU) tracks from the media file (excluding the internal -1 track).
     */
    fun getSubtitleTracks(): List<SubtitleTrack> {
        val player = mediaPlayer ?: return emptyList()
        val descriptions = player.spuTracks ?: return emptyList()
        val selectedId = player.spuTrack

        return descriptions
            .filter { it.id != -1 }
            .map { desc ->
                SubtitleTrack(
                    id = desc.id,
                    name = desc.name ?: "Subtitle ${desc.id}",
                    isSelected = desc.id == selectedId
                )
            }
    }

    /**
     * Returns the currently active subtitle (SPU) track ID or -1 if disabled/unavailable.
     */
    fun getSelectedSubtitleTrackId(): Int {
        return mediaPlayer?.spuTrack ?: -1
    }

    /**
     * Selects a subtitle track by ID (-1 to disable).
     */
    fun setSubtitleTrack(trackId: Int): Boolean {
        val player = mediaPlayer ?: return false
        return player.setSpuTrack(trackId)
    }

    /**
     * Sets subtitle synchronization delay in microseconds (e.g. +500_000 for +500ms).
     */
    fun setSubtitleDelay(delayUs: Long) {
        mediaPlayer?.setSpuDelay(delayUs)
    }

    /**
     * Sets audio synchronization delay in microseconds.
     */
    fun setAudioDelay(delayUs: Long) {
        mediaPlayer?.setAudioDelay(delayUs)
    }

    /**
     * Attaches an external sidecar subtitle track (e.g., from an SRT/ASS URI).
     */
    fun addExternalSubtitle(uri: Uri, selectImmediately: Boolean = true) {
        val player = mediaPlayer ?: return
        try {
            player.addSlave(IMedia.Slave.Type.Subtitle, uri, selectImmediately)
        } catch (_: Exception) {
            // Ignore format parsing issues
        }
    }

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    fun getCurrentTime(): Long = mediaPlayer?.time ?: 0L

    fun getDuration(): Long = mediaPlayer?.length ?: 0L

    fun readTechnicalDetails(
        rawPath: String,
        fileSize: Long,
        durationMs: Long,
        fallbackWidth: Int = 0,
        fallbackHeight: Int = 0
    ): MediaTechnicalDetails {
        val player = mediaPlayer
        val media = currentMedia
        val vTrack = runCatching { player?.currentVideoTrack }.getOrNull()
        val selectedAudioId = runCatching { player?.audioTrack ?: -1 }.getOrDefault(-1)
        val audioTracks = mutableListOf<IMedia.AudioTrack>()
        var mediaVideoTrack: IMedia.VideoTrack? = null
        if (media != null) {
            runCatching {
                val count = media.trackCount
                for (i in 0 until count) {
                    when (val track = media.getTrack(i)) {
                        is IMedia.AudioTrack -> audioTracks.add(track)
                        is IMedia.VideoTrack -> if (mediaVideoTrack == null) mediaVideoTrack = track
                    }
                }
            }
        }
        val activeVideo = vTrack ?: mediaVideoTrack
        val aTrack = audioTracks.firstOrNull { it.id == selectedAudioId } ?: audioTracks.firstOrNull()
        val stats = runCatching { media?.stats }.getOrNull()

        val width = activeVideo?.width?.takeIf { it > 0 } ?: fallbackWidth
        val height = activeVideo?.height?.takeIf { it > 0 } ?: fallbackHeight

        return buildMediaTechnicalDetails(
            rawPath = rawPath,
            fileSize = fileSize,
            durationMs = durationMs,
            width = width,
            height = height,
            videoCodecRaw = activeVideo?.originalCodec?.takeIf { it.isNotBlank() } ?: activeVideo?.codec,
            frameRateNum = activeVideo?.frameRateNum ?: 0,
            frameRateDen = activeVideo?.frameRateDen ?: 0,
            videoBitrateBps = activeVideo?.bitrate ?: 0,
            audioCodecRaw = aTrack?.originalCodec?.takeIf { it.isNotBlank() } ?: aTrack?.codec,
            audioChannels = aTrack?.channels ?: 0,
            audioSampleRateHz = aTrack?.rate ?: 0,
            audioBitrateBps = aTrack?.bitrate ?: 0,
            droppedFrames = stats?.lostPictures ?: 0
        )
    }

    /**
     * Releases media, player, and LibVLC core resources.
     */
    fun release() {
        try {
            detachViews()
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null

            currentMedia?.release()
            currentMedia = null

            libVlc?.release()
            libVlc = null
        } catch (_: Exception) {
            // Safe cleanup
        }
    }
}
