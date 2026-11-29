package com.codershubinc.aaxion_mob

import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubAggregator
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubFilter
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubSort
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaHubAggregatorTest {

    private fun omdb(
        key: String,
        path: String,
        title: String,
        year: String,
        type: String,
        genre: String,
        rating: String
    ) = OmdbMediaItem(
        queryKey = key,
        rawPath = path,
        imdbId = "tt1234567",
        title = title,
        year = year,
        type = type,
        genre = genre,
        rating = rating
    )

    @Test
    fun testBuildFilterAndSortEntries() {
        val items = listOf(
            omdb("k1", "/Movies/Inception.2010.mkv", "Inception", "2010", "movie", "Action, Sci-Fi", "8.8"),
            omdb("k1_dup", "/Movies/Inception.2010.mkv/", "Inception", "2010", "movie", "Action, Sci-Fi", "8.8"),
            omdb("k2", "/Series/Severance", "Severance", "2022–", "series", "Drama, Mystery, Sci-Fi", "8.7"),
            omdb("k3", "/Movies/Dune.2021.mkv", "Dune", "2021", "movie", "Action, Adventure, Sci-Fi", "8.0"),
            OmdbMediaItem(queryKey = "nf", rawPath = "/Movies/Unknown.mkv", imdbId = "NOT_FOUND", title = "Unknown", posterUrl = "NOT_FOUND")
        )

        val entries = MediaHubAggregator.buildEntries(
            omdbItems = items,
            resolveDirType = { path ->
                when {
                    path.startsWith("/Series") -> DirectoryMediaType.SERIES
                    path.startsWith("/Movies") -> DirectoryMediaType.MOVIES
                    else -> DirectoryMediaType.NONE
                }
            }
        )

        // Duplicate path and NOT_FOUND are excluded
        assertEquals(3, entries.size)

        // Filter by SERIES
        val seriesOnly = MediaHubAggregator.filterAndSort(
            entries = entries,
            filter = MediaHubFilter.SERIES,
            selectedGenre = null,
            query = "",
            sort = MediaHubSort.TITLE
        )
        assertEquals(1, seriesOnly.size)
        assertEquals("Severance", seriesOnly.first().title)

        // Filter by MOVIES + Genre + Sort by RATING
        val actionMovies = MediaHubAggregator.filterAndSort(
            entries = entries,
            filter = MediaHubFilter.MOVIES,
            selectedGenre = "Action",
            query = "",
            sort = MediaHubSort.RATING
        )
        assertEquals(2, actionMovies.size)
        assertEquals("Inception", actionMovies[0].title)
        assertEquals("Dune", actionMovies[1].title)

        // Genres extracted
        val genres = MediaHubAggregator.extractAvailableGenres(entries)
        assertEquals("Sci-Fi", genres.first())
    }
}
