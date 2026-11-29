package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc

import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.model.FileItem

/**
 * Aspect ratio presentation modes supported by the VLC Video Player.
 */
enum class AspectRatio(val label: String, val vlcRatio: String?, val scale: Float) {
    FIT_SCREEN("Fit to Screen", null, 0f),
    FILL_SCREEN("Fill / Crop", null, 1.35f),
    RATIO_16_9("16:9 Widescreen", "16:9", 0f),
    RATIO_4_3("4:3 Standard", "4:3", 0f),
    ORIGINAL("Original 1:1", null, 1.0f)
}

/**
 * Represents an audio stream or language track inside the media file.
 */
data class AudioTrack(
    val id: Int,
    val name: String,
    val isSelected: Boolean = false
)

/**
 * Represents a subtitle track (embedded SPU or external sidecar file like SRT/ASS).
 */
data class SubtitleTrack(
    val id: Int,
    val name: String,
    val isSelected: Boolean = false
)

/**
 * Supported playback speeds.
 */
enum class PlaybackSpeed(val speed: Float, val label: String) {
    SPEED_0_25(0.25f, "0.25x"),
    SPEED_0_5(0.5f, "0.5x"),
    SPEED_0_75(0.75f, "0.75x"),
    SPEED_1_0(1.0f, "1.0x (Normal)"),
    SPEED_1_25(1.25f, "1.25x"),
    SPEED_1_5(1.5f, "1.5x"),
    SPEED_1_75(1.75f, "1.75x"),
    SPEED_2_0(2.0f, "2.0x");

    companion object {
        fun fromSpeed(speed: Float): PlaybackSpeed =
            entries.minByOrNull { Math.abs(it.speed - speed) } ?: SPEED_1_0
    }
}

/**
 * State representing a double-tap 10-second skip ripple animation.
 */
data class SkipBadgeState(
    val isForward: Boolean,
    val seconds: Int = 10
)

/**
 * Represents an episode or video sibling from the same directory for playlist navigation.
 */
data class EpisodeItem(
    val file: FileItem,
    val parsed: ParsedMediaInfo,
    val isCurrent: Boolean,
    val progressMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val progressFraction: Float
        get() = if (durationMs > 0) (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isWatched: Boolean
        get() = durationMs > 0 && progressMs >= durationMs * 0.90f
}

/**
 * Transient gesture overlay feedback displayed on top of the video surface.
 */
data class GestureOverlayState(
    val brightnessLevel: Float? = null,
    val volumeLevel: Float? = null,
    val maxVolume: Int = 15,
    val seekTargetMs: Long? = null,
    val seekDeltaMs: Long = 0L,
    val skipBadge: SkipBadgeState? = null
)

/**
 * Comprehensive UI & playback state for the In-App VLC Video Player.
 */
data class VlcPlayerState(
    val title: String = "",
    val curatedSubtitle: String? = null,
    val curatedRating: String? = null,
    val curatedPosterUrl: String? = null,
    val omdbItem: com.codershubinc.aaxion_mob.core.data.OmdbMediaItem? = null,
    val rawPath: String = "",
    val fileSize: Long = 0L,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isEnded: Boolean = false,
    val volumePercent: Int = 50,
    val brightnessPercent: Float = 0.5f,
    val aspectRatio: AspectRatio = AspectRatio.FIT_SCREEN,
    val playbackSpeed: Float = 1.0f,
    val isLocked: Boolean = false,
    val areControlsVisible: Boolean = true,
    val audioTracks: List<AudioTrack> = emptyList(),
    val selectedAudioTrackId: Int = -1,
    val subtitleTracks: List<SubtitleTrack> = emptyList(),
    val selectedSubtitleTrackId: Int = -1,
    val audioDelayUs: Long = 0L,
    val subtitleDelayUs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val errorMessage: String? = null,
    val episodes: List<EpisodeItem> = emptyList(),
    val directoryName: String = "",
    val isLoadingEpisodes: Boolean = false,
    val watchLibraryStatus: WatchLibraryMediaStatus = WatchLibraryMediaStatus.Idle,
    val isNeverAddToWatchLibrary: Boolean = false,
    val isInCustomMediaDir: Boolean = false,
    val isScrobbling: Boolean = false,
    val upNextCountdownSeconds: Int? = null,
    val isUpNextDismissed: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val currentEpisodeIndex: Int
        get() = episodes.indexOfFirst { it.isCurrent }

    val hasNextEpisode: Boolean
        get() = currentEpisodeIndex != -1 && currentEpisodeIndex + 1 < episodes.size

    val nextEpisode: EpisodeItem?
        get() = if (hasNextEpisode) episodes[currentEpisodeIndex + 1] else null

    val showUpNextOverlay: Boolean
        get() {
            if (!hasNextEpisode || isUpNextDismissed) return false
            if (upNextCountdownSeconds != null) return true
            return durationMs > 30_000L &&
                currentPositionMs > 0L &&
                (durationMs - currentPositionMs) in 1L..25_000L
        }

    val hasPreviousEpisode: Boolean
        get() = currentEpisodeIndex > 0

    val currentEpisode: EpisodeItem?
        get() = episodes.getOrNull(currentEpisodeIndex)
}
