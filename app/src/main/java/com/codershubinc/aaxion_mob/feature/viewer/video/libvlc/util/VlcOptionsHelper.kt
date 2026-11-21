package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util

import com.codershubinc.aaxion_mob.BuildConfig

/**
 * Helper to construct optimized LibVLC command-line arguments for maximum codec compatibility,
 * smooth network streaming, hardware decoding, and subtitle rendering.
 */
object VlcOptionsHelper {

    /**
     * Builds the LibVLC launch arguments.
     *
     * @param networkCachingMs network buffer duration in ms (default 3000ms for robust HTTP streaming)
     * @param enableHardwareAcceleration whether to attempt hardware decoding first (MediaCodec)
     */
    fun buildOptions(
        networkCachingMs: Int = 3000,
        enableHardwareAcceleration: Boolean = true
    ): ArrayList<String> {
        return ArrayList<String>().apply {
            // Buffer and caching settings
            add("--network-caching=$networkCachingMs")
            add("--file-caching=1500")
            add("--live-caching=1500")

            // Frame drop options for smooth playback under network pressure
            add("--drop-late-frames")
            add("--skip-frames")

            // Hardware acceleration & Codec fallbacks
            if (enableHardwareAcceleration) {
                // Try MediaCodec NDK first, fallback to JNI, then native software decoders
                add("--codec=mediacodec_ndk,mediacodec_jni,all")
            } else {
                add("--codec=all")
            }

            // Subtitle encoding & rendering defaults
            add("--subsdec-encoding=UTF-8")
            add("--freetype-rel-fontsize=16")
            add("--sub-autodetect-file")

            // Audio resampling
            add("--audio-resampler=soxr")

            // Verbosity (debugging vs production)
            if (BuildConfig.DEBUG) {
                add("-vvv")
            } else {
                add("-v")
            }
        }
    }
}
