package com.codershubinc.aaxion_mob.feature.music.immersive

/**
 * Immutable metadata snapshot for [ImmersiveAudioScreen] excluding `currentPositionMs`
 * so the stage, artwork, orbital vinyl, and queue avoid recomposing on 250ms playback ticks.
 */
internal data class ImmersiveAudioMeta(
    val musicTrackId: Long? = null,
    val title: String = "Untitled Track",
    val artist: String? = null,
    val album: String? = null,
    val rawPath: String = "",
    val subsPath: String = "",
    val ytUri: String = "",
    val artworkUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isShuffle: Boolean = false,
    val isLooping: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val isQueueVisible: Boolean = true,
    val durationMs: Long = 0L,
    val queueSize: Int = 0,
    val queueIndex: Int = -1,
    val audioSpecLabel: String = "",
    val errorMessage: String? = null
)
