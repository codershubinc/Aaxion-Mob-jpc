package com.codershubinc.aaxion_mob

import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubFilter
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubSort
import com.codershubinc.aaxion_mob.feature.mediahub.WatchLibraryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchLibraryApiTest {

    @Test
    fun testParseFilterAndSortByModifiedAndCreatedDate() {
        val moviesJson = """
            {
              "items": [
                {
                  "id": "m1",
                  "title": "Inception",
                  "imdbId": "tt1375666",
                  "type": "movie",
                  "status": "completed",
                  "rating": 8.8,
                  "year": "2010",
                  "posterUrl": "https://img.example/inception.jpg",
                  "overview": "A thief steals secrets through dreams.",
                  "genres": ["Action", "Sci-Fi"],
                  "createdAt": "2026-11-01T10:00:00Z",
                  "updatedAt": "2026-11-10T12:00:00Z"
                },
                {
                  "id": "m2",
                  "title": "The Batman",
                  "imdbId": "tt1877830",
                  "type": "movie",
                  "status": "watching",
                  "rating": 7.8,
                  "year": "2022",
                  "poster": "https://img.example/batman.jpg",
                  "genres": "Action, Crime",
                  "createdAt": "2026-11-25T10:00:00Z",
                  "updatedAt": "2026-11-29T18:00:00Z"
                }
              ]
            }
        """.trimIndent()

        val seriesJson = """
            [
              {
                "id": "s1",
                "title": "Severance",
                "imdbId": "tt11280740",
                "type": "series",
                "status": "watching",
                "rating": 8.7,
                "year": "2022",
                "genres": ["Drama", "Sci-Fi"],
                "progress": { "season": 2, "episode": 3 },
                "createdAt": "2026-11-20T09:00:00Z",
                "updatedAt": "2026-11-28T15:00:00Z"
              }
            ]
        """.trimIndent()

        val movies = WatchLibraryApi.parseEntriesJson(moviesJson, DirectoryMediaType.MOVIES)
        val series = WatchLibraryApi.parseEntriesJson(seriesJson, DirectoryMediaType.SERIES)
        val all = movies + series

        assertEquals(2, movies.size)
        assertEquals(1, series.size)
        assertEquals(2, series.first().season)
        assertEquals(3, series.first().episode)

        // Default MODIFIED sort: The Batman (Nov 29) -> Severance (Nov 28) -> Inception (Nov 10)
        val byModified = WatchLibraryApi.filterAndSort(
            entries = all,
            filter = MediaHubFilter.ALL,
            selectedStatus = null,
            selectedGenre = null,
            query = "",
            sort = MediaHubSort.MODIFIED
        )
        assertEquals(listOf("The Batman", "Severance", "Inception"), byModified.map { it.title })

        // Filter by SERIES
        val onlySeries = WatchLibraryApi.filterAndSort(
            entries = all,
            filter = MediaHubFilter.SERIES,
            selectedStatus = null,
            selectedGenre = null,
            query = "",
            sort = MediaHubSort.MODIFIED
        )
        assertEquals(1, onlySeries.size)
        assertEquals("Severance", onlySeries.first().title)

        // Filter by Status "Watching" & Genre "Sci-Fi"
        val watchingSciFi = WatchLibraryApi.filterAndSort(
            entries = all,
            filter = MediaHubFilter.ALL,
            selectedStatus = "Watching",
            selectedGenre = "Sci-Fi",
            query = "",
            sort = MediaHubSort.MODIFIED
        )
        assertEquals(1, watchingSciFi.size)
        assertEquals("Severance", watchingSciFi.first().title)

        val statuses = WatchLibraryApi.extractAvailableStatuses(all)
        assertTrue(statuses.contains("Completed"))
        assertTrue(statuses.contains("Watching"))
    }
}
