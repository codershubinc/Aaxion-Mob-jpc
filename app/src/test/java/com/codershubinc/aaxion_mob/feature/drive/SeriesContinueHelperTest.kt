package com.codershubinc.aaxion_mob.feature.drive

import com.codershubinc.aaxion_mob.core.media.RecentMediaItem
import com.codershubinc.aaxion_mob.feature.drive.util.SeriesContinueHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesContinueHelperTest {

    private fun videoItem(path: String, ts: Long): RecentMediaItem {
        return RecentMediaItem(
            id = path,
            title = path.substringAfterLast('/'),
            rawPath = path,
            isVideo = true,
            isAudio = false,
            durationMs = 3_600_000L,
            progressMs = 900_000L,
            lastPlayedTs = ts
        )
    }

    private fun audioItem(path: String, ts: Long): RecentMediaItem {
        return RecentMediaItem(
            id = path,
            title = path.substringAfterLast('/'),
            rawPath = path,
            isVideo = false,
            isAudio = true,
            lastPlayedTs = ts
        )
    }

    @Test
    fun testFindsMostRecentEpisodeInSeriesAndNestedSeason() {
        val recents = listOf(
            videoItem("/Series/Severance/Season 1/S01E01.mkv", 100L),
            videoItem("/Series/Severance/Season 2/S02E03.mkv", 300L),
            videoItem("/Series/Severance/Season 2/S02E02.mkv", 200L),
            videoItem("/Movies/Inception.mkv", 500L)
        )

        val inShowDir = SeriesContinueHelper.findLastPlayedEpisode("/Series/Severance", recents)
        assertEquals("/Series/Severance/Season 2/S02E03.mkv", inShowDir?.rawPath)

        val inSeason1 = SeriesContinueHelper.findLastPlayedEpisode("/Series/Severance/Season 1", recents)
        assertEquals("/Series/Severance/Season 1/S01E01.mkv", inSeason1?.rawPath)

        val inSeriesRoot = SeriesContinueHelper.findLastPlayedEpisode("/Series", recents)
        assertEquals("/Series/Severance/Season 2/S02E03.mkv", inSeriesRoot?.rawPath)
    }

    @Test
    fun testDoesNotMatchSiblingPrefixOrAudio() {
        val recents = listOf(
            videoItem("/Series/Breaking Bad El Camino/movie.mkv", 999L),
            audioItem("/Series/Breaking Bad/soundtrack.mp3", 999L)
        )

        val found = SeriesContinueHelper.findLastPlayedEpisode("/Series/Breaking Bad", recents)
        assertNull(found)
    }
}
