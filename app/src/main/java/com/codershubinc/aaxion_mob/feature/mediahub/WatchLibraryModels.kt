package com.codershubinc.aaxion_mob.feature.mediahub

import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType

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
