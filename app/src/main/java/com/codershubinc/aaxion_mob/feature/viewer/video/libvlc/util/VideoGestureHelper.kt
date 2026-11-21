package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import androidx.compose.ui.geometry.Offset

/**
 * Classification of touch gesture regions across the video player viewport.
 */
enum class GestureRegion {
    LEFT_BRIGHTNESS,
    RIGHT_VOLUME,
    CENTER_SEEK
}

/**
 * Active drag mode during pointer movement.
 */
enum class DragMode {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK
}

/**
 * Utility for mapping screen coordinates to playback gesture regions and drag delta calculations.
 */
object VideoGestureHelper {

    /**
     * Resolves which screen zone a touch initiated in.
     */
    fun resolveRegion(x: Float, totalWidth: Float): GestureRegion {
        if (totalWidth <= 0f) return GestureRegion.CENTER_SEEK
        val fraction = x / totalWidth
        return when {
            fraction < 0.38f -> GestureRegion.LEFT_BRIGHTNESS
            fraction > 0.62f -> GestureRegion.RIGHT_VOLUME
            else -> GestureRegion.CENTER_SEEK
        }
    }

    /**
     * Resolves the double-tap target action based on horizontal tap coordinate.
     * @return Negative delta ms for rewind (-10000L), positive for forward (+10000L), or 0L for center toggle.
     */
    fun resolveDoubleTapSkip(x: Float, totalWidth: Float): Long {
        if (totalWidth <= 0f) return 0L
        val fraction = x / totalWidth
        return when {
            fraction < 0.40f -> -10000L
            fraction > 0.60f -> 10000L
            else -> 0L
        }
    }

    /**
     * Calculates seek delta in milliseconds based on horizontal drag distance.
     * Scaling factor adapts based on total video length (longer video = faster scrub).
     */
    fun calculateSeekDelta(
        dragDeltaX: Float,
        totalWidth: Float,
        durationMs: Long
    ): Long {
        if (totalWidth <= 0f || durationMs <= 0L) return 0L
        val fraction = dragDeltaX / totalWidth
        // Base range of 90 seconds scrub, or scaled proportionally to video length (capped at 10% of total video)
        val maxScrub = (durationMs * 0.15f).coerceIn(60_000f, 600_000f)
        return (fraction * maxScrub).toLong()
    }
}
