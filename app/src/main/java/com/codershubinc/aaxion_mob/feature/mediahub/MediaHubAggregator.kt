package com.codershubinc.aaxion_mob.feature.mediahub

import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import java.util.Locale

enum class MediaHubFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SERIES("Series")
}

enum class MediaHubSort(val label: String) {
    TITLE("A–Z"),
    RATING("Top Rated"),
    YEAR("Newest")
}

data class MediaHubEntry(
    val rawPath: String,
    val title: String,
    val year: String,
    val mediaType: DirectoryMediaType,
    val omdb: OmdbMediaItem,
    val progressMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val ratingValue: Double
        get() = omdb.rating.toDoubleOrNull() ?: 0.0

    val genres: List<String>
        get() = omdb.genre
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }

    val progressFraction: Float
        get() = if (durationMs > 0L && progressMs > 0L) {
            (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

object MediaHubAggregator {

    /**
     * Aggregates cached OMDB items that belong to designated Movies or Series directories,
     * deduplicating by path/IMDb ID and enriching with playback progress.
     */
    fun buildEntries(
        omdbItems: Collection<OmdbMediaItem>,
        resolveDirType: (rawPath: String) -> DirectoryMediaType,
        getProgress: (rawPath: String) -> Pair<Long, Long>? = { null }
    ): List<MediaHubEntry> {
        val seenPaths = HashSet<String>()
        val result = ArrayList<MediaHubEntry>()

        for (item in omdbItems) {
            if (item.isNotFound || item.rawPath.isBlank()) continue
            val normalizedPath = item.rawPath.trimEnd('/')
            if (!seenPaths.add(normalizedPath)) continue

            val dirType = resolveDirType(item.rawPath)
            val resolvedType = when {
                dirType != DirectoryMediaType.NONE -> dirType
                item.type.equals("series", ignoreCase = true) -> DirectoryMediaType.SERIES
                item.type.equals("movie", ignoreCase = true) -> DirectoryMediaType.MOVIES
                else -> DirectoryMediaType.NONE
            }
            if (resolvedType == DirectoryMediaType.NONE) continue

            val fileName = item.rawPath.substringAfterLast('/')
            val parsed = MediaTitleParser.parse(fileName, isSeriesHint = resolvedType == DirectoryMediaType.SERIES)
            val displayTitle = item.title.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
            val prog = getProgress(item.rawPath)

            result.add(
                MediaHubEntry(
                    rawPath = item.rawPath,
                    title = displayTitle,
                    year = item.year.takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) } ?: (parsed.year ?: ""),
                    mediaType = resolvedType,
                    omdb = item,
                    progressMs = prog?.first ?: 0L,
                    durationMs = prog?.second ?: 0L
                )
            )
        }

        return result
    }

    fun filterAndSort(
        entries: List<MediaHubEntry>,
        filter: MediaHubFilter,
        selectedGenre: String?,
        query: String,
        sort: MediaHubSort
    ): List<MediaHubEntry> {
        val trimmedQuery = query.trim().lowercase(Locale.US)
        val filtered = entries.filter { entry ->
            val matchesType = when (filter) {
                MediaHubFilter.ALL -> true
                MediaHubFilter.MOVIES -> entry.mediaType == DirectoryMediaType.MOVIES
                MediaHubFilter.SERIES -> entry.mediaType == DirectoryMediaType.SERIES
            }
            val matchesGenre = selectedGenre.isNullOrBlank() ||
                entry.genres.any { it.equals(selectedGenre, ignoreCase = true) }
            val matchesQuery = trimmedQuery.isBlank() ||
                entry.title.lowercase(Locale.US).contains(trimmedQuery) ||
                entry.year.contains(trimmedQuery) ||
                entry.omdb.genre.lowercase(Locale.US).contains(trimmedQuery)

            matchesType && matchesGenre && matchesQuery
        }

        return when (sort) {
            MediaHubSort.TITLE -> filtered.sortedBy { it.title.lowercase(Locale.US) }
            MediaHubSort.RATING -> filtered.sortedByDescending { it.ratingValue }
            MediaHubSort.YEAR -> filtered.sortedByDescending { it.year.take(4).toIntOrNull() ?: 0 }
        }
    }

    fun extractAvailableGenres(entries: List<MediaHubEntry>): List<String> {
        return entries
            .flatMap { it.genres }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)
    }
}
