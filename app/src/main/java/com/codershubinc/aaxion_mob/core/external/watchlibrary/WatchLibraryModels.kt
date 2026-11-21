package com.codershubinc.aaxion_mob.core.external.watchlibrary

/**
 * Model representing a media record in the Watch Library.
 */
data class WatchLibraryItem(
    val id: String = "",
    val title: String = "",
    val imdbId: String? = null,
    val tmdbId: String? = null,
    val type: String = "movie", // "movie" or "series"
    val status: String = "completed", // "completed", "watching", "plan_to_watch", "dropped"
    val season: Int? = null,
    val episode: Int? = null,
    val rating: Double? = null,
    val totalSeasons: Int? = null,
    val totalEpisodes: Int? = null
)

/**
 * Result wrapper for Watch Library API operations.
 */
sealed interface WatchLibraryResult<out T> {
    data class Success<out T>(val data: T) : WatchLibraryResult<T>
    data class Error(val message: String) : WatchLibraryResult<Nothing>
}

/**
 * Current status of the media item within the user's Watch Library database.
 */
sealed interface WatchLibraryMediaStatus {
    object Unconfigured : WatchLibraryMediaStatus
    object Idle : WatchLibraryMediaStatus
    object Checking : WatchLibraryMediaStatus
    data class InLibrary(val item: WatchLibraryItem) : WatchLibraryMediaStatus
    object NotInLibrary : WatchLibraryMediaStatus
    data class Error(val message: String) : WatchLibraryMediaStatus
}
