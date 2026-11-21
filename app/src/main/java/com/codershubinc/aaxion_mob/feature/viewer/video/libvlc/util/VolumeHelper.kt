package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import android.content.Context
import android.media.AudioManager

/**
 * Utility for querying and controlling media stream volume.
 */
object VolumeHelper {

    private fun getAudioManager(context: Context): AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    /**
     * Retrieves the maximum volume level for the media stream.
     */
    fun getMaxVolume(context: Context): Int {
        val am = getAudioManager(context) ?: return 15
        return try {
            am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        } catch (_: Exception) {
            15
        }
    }

    /**
     * Retrieves the current volume level for the media stream.
     */
    fun getCurrentVolume(context: Context): Int {
        val am = getAudioManager(context) ?: return 7
        return try {
            am.getStreamVolume(AudioManager.STREAM_MUSIC)
        } catch (_: Exception) {
            7
        }
    }

    /**
     * Sets the media stream volume level clamped to [0..maxVolume].
     */
    fun setVolume(context: Context, volume: Int) {
        val am = getAudioManager(context) ?: return
        val max = getMaxVolume(context)
        val target = volume.coerceIn(0, max)
        try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: Exception) {
            // Ignore volume permission restrictions if any
        }
    }

    /**
     * Adjusts the volume by a normalized fraction delta [-1.0f..1.0f].
     * Returns the updated normalized volume fraction [0f..1f].
     */
    fun adjustVolumeDelta(context: Context, currentFraction: Float, deltaFraction: Float): Float {
        val max = getMaxVolume(context)
        val updated = (currentFraction + deltaFraction).coerceIn(0f, 1f)
        val target = (updated * max).toInt().coerceIn(0, max)
        setVolume(context, target)
        return updated
    }
}
