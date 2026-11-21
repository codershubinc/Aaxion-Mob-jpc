package com.codershubinc.aaxion_mob.core.util.text

import java.util.Locale

/**
 * General-purpose string, size, and duration formatting utilities.
 */
object StringFormatters {

    /**
     * Formats bytes into human-readable B, KB, MB, GB, TB, PB.
     */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        val unitIndex = digitGroups.coerceIn(0, units.size - 1)
        val value = bytes / Math.pow(1024.0, unitIndex.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
    }

    /**
     * Formats millisecond duration into mm:ss or hh:mm:ss string representation.
     */
    fun formatDurationMs(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSeconds = ms / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

/**
 * Extension on Long to convert raw byte counts directly to human-readable file size strings.
 */
fun Long.toReadableSize(): String = StringFormatters.formatFileSize(this)
