package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Utility for formatting playback durations, timestamps, and delay offsets.
 */
object TimeFormatHelper {

    /**
     * Formats milliseconds into standard playback time representation.
     * Output: "m:ss" (e.g. 3:45) or "h:mm:ss" (e.g. 1:24:05).
     */
    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"

        val totalSeconds = ms / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600

        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /**
     * Formats signed seeking delta (e.g. "+00:15" or "-00:10").
     */
    fun formatSeekDelta(deltaMs: Long): String {
        val sign = if (deltaMs >= 0) "+" else "-"
        val absSec = Math.abs(deltaMs) / 1000
        val sec = absSec % 60
        val min = absSec / 60
        return String.format(Locale.US, "%s%02d:%02d", sign, min, sec)
    }

    /**
     * Formats track delay in milliseconds (e.g. "+250 ms" or "-100 ms").
     */
    fun formatDelayMs(delayUs: Long): String {
        val ms = delayUs / 1000
        val sign = if (ms > 0) "+" else ""
        return "$sign$ms ms"
    }
}
