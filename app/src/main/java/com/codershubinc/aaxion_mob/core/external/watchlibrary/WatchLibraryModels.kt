package com.codershubinc.aaxion_mob.core.external.watchlibrary

import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType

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

enum class MediaHubFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SERIES("Series")
}

enum class MediaHubSort(val label: String, val apiSort: String, val apiOrder: String) {
    MODIFIED("Recent", "updatedAt", "desc"),
    CREATED("Created", "createdAt", "desc"),
    RATING("Top Rated", "rating", "desc"),
    TITLE("A–Z", "title", "asc")
}

data class WatchLibraryMediaEntry(
    val id: String,
    val title: String,
    val imdbId: String = "",
    val tmdbId: String = "",
    val mediaType: DirectoryMediaType,
    val status: String = "",
    val rating: Double? = null,
    val year: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val overview: String = "",
    val genres: List<String> = emptyList(),
    val runtime: String = "",
    val director: String = "",
    val network: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val totalSeasons: Int? = null,
    val totalEpisodes: Int? = null,
    val lastSeen: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    val hasPoster: Boolean
        get() = posterUrl.isNotBlank() && !posterUrl.equals("N/A", ignoreCase = true)

    val effectiveSortMs: Long
        get() = if (updatedAtMs > 0L) updatedAtMs else createdAtMs

    val formattedStatus: String
        get() = status.replace("_", " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
}

data class WatchLibraryPage(
    val items: List<WatchLibraryMediaEntry>,
    val total: Int,
    val page: Int,
    val limit: Int
)
