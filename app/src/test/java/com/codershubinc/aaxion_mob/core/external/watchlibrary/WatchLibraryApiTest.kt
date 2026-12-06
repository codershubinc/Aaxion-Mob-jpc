package com.codershubinc.aaxion_mob.core.external.watchlibrary

import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.external.watchlibrary.MediaHubFilter
import com.codershubinc.aaxion_mob.core.external.watchlibrary.MediaHubSort
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchLibraryApiTest {

    @Test
    fun testParsePaginatedLibraryResponseAndSort() {
        val libraryJson = """
            {
              "items": [
                {
                  "_id": "6b0c89179ddfeebb5f013ae0",
                  "id": "6b0c89179ddfeebb5f013ae0",
                  "title": "Doctor Strange in the Multiverse of Madness",
                  "type": "movie",
                  "imdbId": "tt9419884",
                  "tmdbId": null,
                  "posterUrl": "https://img.example/ds.jpg",
                  "backdropUrl": null,
                  "releaseYear": 2022,
                  "status": "completed",
                  "rating": 6.8,
                  "genres": ["Action", "Adventure", "Fantasy"],
                  "plot": "Doctor Strange travels across multiverses.",
                  "director": "Sam Raimi",
                  "durationMinutes": 126,
                  "totalSeasons": null,
                  "totalEpisodes": null,
                  "network": null,
                  "lastSeen": "2026-11-29T20:20:38.370Z",
                  "progress": null,
                  "createdAt": "2026-11-29T20:20:38.370Z",
                  "updatedAt": "2026-11-29T20:20:38.370Z"
                },
                {
                  "id": "s1",
                  "title": "Severance",
                  "imdbId": "tt11280740",
                  "type": "series",
                  "status": "watching",
                  "rating": 8.7,
                  "releaseYear": 2022,
                  "genres": ["Drama", "Sci-Fi"],
                  "progress": { "season": 2, "episode": 3 },
                  "createdAt": "2026-11-20T09:00:00Z",
                  "updatedAt": "2026-11-30T10:00:00Z"
                }
              ],
              "total": 53
            }
        """.trimIndent()

        val page1 = WatchLibraryApi.parseLibraryPageJson(libraryJson, page = 1, limit = 20)
        assertEquals(53, page1.total)
        assertEquals(2, page1.items.size)

        val movie = page1.items[0]
        assertEquals(DirectoryMediaType.MOVIES, movie.mediaType)
        assertEquals("2022", movie.year)
        assertEquals("Sam Raimi", movie.director)
        assertEquals("126 min", movie.runtime)

        val series = page1.items[1]
        assertEquals(DirectoryMediaType.SERIES, series.mediaType)
        assertEquals(2, series.season)
        assertEquals(3, series.episode)

        // Default MODIFIED sort: Severance (Nov 30) -> Doctor Strange (Nov 29)
        val sorted = WatchLibraryApi.filterAndSort(
            entries = page1.items,
            filter = MediaHubFilter.ALL,
            selectedStatus = null,
            selectedGenre = null,
            query = "",
            sort = MediaHubSort.MODIFIED
        )
        assertEquals(listOf("Severance", "Doctor Strange in the Multiverse of Madness"), sorted.map { it.title })

        val onlySeries = WatchLibraryApi.filterAndSort(
            entries = page1.items,
            filter = MediaHubFilter.SERIES,
            selectedStatus = null,
            selectedGenre = null,
            query = "",
            sort = MediaHubSort.MODIFIED
        )
        assertEquals(1, onlySeries.size)
        assertEquals("Severance", onlySeries.first().title)

        val statuses = WatchLibraryApi.extractAvailableStatuses(page1.items)
        assertTrue(statuses.contains("Completed"))
        assertTrue(statuses.contains("Watching"))
    }
}
