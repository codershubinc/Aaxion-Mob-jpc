package com.codershubinc.aaxion_mob.feature.music.player

import com.codershubinc.aaxion_mob.core.model.FileItem

/**
 * Immutable global playback state exposed by [MusicPlayerHandler] across the entire app.
 */
data class MusicPlayerState(
    val currentFile: FileItem? = null,
    val streamUrl: String = "",
    val artworkUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isShuffle: Boolean = false,
    val isLooping: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedFraction: Float = 0f,
    val isExpanded: Boolean = false,
    val isVisible: Boolean = false,
    val isQueueVisible: Boolean = true,
    val errorMessage: String? = null,
    val queueSize: Int = 0,
    val queueIndex: Int = -1,
    val displayTitle: String? = null,
    val displayArtist: String? = null,
    val displayAlbum: String? = null,
    val musicTrackId: Long? = null,
    val subsPath: String = "",
    val ytUri: String = "",
    val audioSpecLabel: String = ""
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * Immutable item snapshot representing an entry inside the active music queue.
 */
data class MusicQueueEntry(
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
