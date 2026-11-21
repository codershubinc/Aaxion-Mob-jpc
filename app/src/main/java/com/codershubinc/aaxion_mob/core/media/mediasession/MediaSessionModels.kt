package com.codershubinc.aaxion_mob.core.media.mediasession

/**
 * Universal media metadata payload passed to MediaSession across all players.
 */
data class MediaSessionMetadata(
    val title: String,
    val subtitle: String,
    val album: String,
    val durationMs: Long,
    val positionMs: Long,
    val artworkUrl: String? = null,
    val isPlaying: Boolean = false,
    val speed: Float = 1.0f
)
