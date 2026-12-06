package com.codershubinc.aaxion_mob.core.external.watchlibrary

import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryItem
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryResult
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.AutoScrobbleMilestoneState
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PlayerWatchLibraryHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchLibraryIntegrationTest {

    @Test
    fun testWatchLibraryEndpoints() {
        assertEquals("http://10.0.2.2:3001", ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL)
        assertEquals("/api/webhooks/scrobble", ApiEndpoints.WATCH_LIBRARY.SCROBBLE)
        assertEquals("/api/imdb/", ApiEndpoints.WATCH_LIBRARY.IMDB_CHECK)
        assertEquals("/api/movies", ApiEndpoints.WATCH_LIBRARY.MOVIES)
        assertEquals("/api/series", ApiEndpoints.WATCH_LIBRARY.SERIES)

        val fullScrobbleUrl = ApiEndpoints.url("http://10.0.2.2:3001", ApiEndpoints.WATCH_LIBRARY.SCROBBLE)
        assertEquals("http://10.0.2.2:3001/api/webhooks/scrobble", fullScrobbleUrl)

        val fullCheckUrl = ApiEndpoints.url("http://10.0.2.2:3001", "${ApiEndpoints.WATCH_LIBRARY.IMDB_CHECK}tt1375666")
        assertEquals("http://10.0.2.2:3001/api/imdb/tt1375666", fullCheckUrl)
    }

    @Test
    fun testWatchLibraryItemModel() {
        val movieItem = WatchLibraryItem(
            id = "item_123",
            title = "Inception",
            imdbId = "tt1375666",
            tmdbId = "414906",
            type = "movie",
            status = "completed",
            rating = 9.0
        )
        assertEquals("item_123", movieItem.id)
        assertEquals("Inception", movieItem.title)
        assertEquals("tt1375666", movieItem.imdbId)
        assertEquals("414906", movieItem.tmdbId)
        assertEquals("movie", movieItem.type)
        assertEquals("completed", movieItem.status)
        assertEquals(9.0, movieItem.rating ?: 0.0, 0.001)

        val seriesItem = WatchLibraryItem(
            id = "series_456",
            title = "Severance",
            imdbId = "tt11280740",
            tmdbId = "95396",
            type = "series",
            status = "watching",
            season = 2,
            episode = 1
        )
        assertEquals("series", seriesItem.type)
        assertEquals("tt11280740", seriesItem.imdbId)
        assertEquals("95396", seriesItem.tmdbId)
        assertEquals(2, seriesItem.season)
        assertEquals(1, seriesItem.episode)
    }

    @Test
    fun testWatchLibraryMediaStatusHierarchy() {
        val item = WatchLibraryItem(id = "1", title = "Dune", type = "movie")
        val inLibStatus: WatchLibraryMediaStatus = WatchLibraryMediaStatus.InLibrary(item)
        val notInLibStatus: WatchLibraryMediaStatus = WatchLibraryMediaStatus.NotInLibrary
        val checkingStatus: WatchLibraryMediaStatus = WatchLibraryMediaStatus.Checking
        val unconfiguredStatus: WatchLibraryMediaStatus = WatchLibraryMediaStatus.Unconfigured
        val errorStatus: WatchLibraryMediaStatus = WatchLibraryMediaStatus.Error("Network Timeout")

        assertTrue(inLibStatus is WatchLibraryMediaStatus.InLibrary)
        assertEquals("Dune", (inLibStatus as WatchLibraryMediaStatus.InLibrary).item.title)
        assertTrue(notInLibStatus is WatchLibraryMediaStatus.NotInLibrary)
        assertTrue(checkingStatus is WatchLibraryMediaStatus.Checking)
        assertTrue(unconfiguredStatus is WatchLibraryMediaStatus.Unconfigured)
        assertTrue(errorStatus is WatchLibraryMediaStatus.Error)
        assertEquals("Network Timeout", (errorStatus as WatchLibraryMediaStatus.Error).message)
    }

    @Test
    fun testWatchLibraryResult() {
        val successResult = WatchLibraryResult.Success("Scrobbled")
        val errorResult = WatchLibraryResult.Error("API key invalid")

        assertEquals("Scrobbled", successResult.data)
        assertEquals("API key invalid", errorResult.message)
    }

    @Test
    fun testMovieAutoScrobbleMilestones() {
        val dur = 100_000L
        val state = AutoScrobbleMilestoneState()

        // 1. On start -> watching
        assertEquals("watching", PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 0L, dur, false, state))
        // Repeated call before 50% -> null
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 25_000L, dur, false, state))

        // 2. At 50% -> watching
        assertEquals("watching", PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 50_000L, dur, false, state))
        // Repeated call before 70% -> null
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 65_000L, dur, false, state))

        // 3. At 70% -> completed
        assertEquals("completed", PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 70_000L, dur, false, state))
        // Repeated call / end reached -> null
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 100_000L, dur, true, state))

        // 4. Resuming directly past 70% -> immediately completed without sending watching
        val resumeLateState = AutoScrobbleMilestoneState()
        assertEquals("completed", PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 80_000L, dur, false, resumeLateState))
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(false, 90_000L, dur, false, resumeLateState))
    }

    @Test
    fun testSeriesAutoScrobbleMilestones() {
        val dur = 100_000L
        val state = AutoScrobbleMilestoneState()
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(true, 10_000L, dur, false, state, isLastEpisode = false))
        assertEquals("watching", PlayerWatchLibraryHelper.nextAutoScrobbleStatus(true, 50_000L, dur, false, state, isLastEpisode = false))
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(true, 80_000L, dur, true, state, isLastEpisode = false))

        // Last episode in series -> completed at 50%
        val lastEpState = AutoScrobbleMilestoneState()
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(true, 20_000L, dur, false, lastEpState, isLastEpisode = true))
        assertEquals("completed", PlayerWatchLibraryHelper.nextAutoScrobbleStatus(true, 50_000L, dur, false, lastEpState, isLastEpisode = true))
        assertNull(PlayerWatchLibraryHelper.nextAutoScrobbleStatus(true, 100_000L, dur, true, lastEpState, isLastEpisode = true))
    }
}
