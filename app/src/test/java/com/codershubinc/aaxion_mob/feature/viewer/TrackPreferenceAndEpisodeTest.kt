package com.codershubinc.aaxion_mob.feature.viewer

import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.AudioTrack
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.SubtitleTrack
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.EpisodeHelper
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TrackPreferenceManager
import org.junit.Assert.*
import org.junit.Test

class TrackPreferenceAndEpisodeTest {

    @Test
    fun testParentDirectoryResolution() {
        assertEquals("/Anime/Solo Leveling", EpisodeHelper.getParentDirectory("/Anime/Solo Leveling/S01E01.mkv"))
        assertEquals("/Movies", EpisodeHelper.getParentDirectory("/Movies/Inception.mp4"))
        assertEquals("/", EpisodeHelper.getParentDirectory("/movie.mkv"))
        assertEquals("/", EpisodeHelper.getParentDirectory("movie.mkv"))
    }

    @Test
    fun testDirectoryDisplayName() {
        assertEquals("Solo Leveling", EpisodeHelper.getDirectoryDisplayName("/Anime/Solo Leveling"))
        assertEquals("Videos", EpisodeHelper.getDirectoryDisplayName("/"))
    }

    @Test
    fun testNaturalFilenameComparison() {
        val list = listOf("Episode 10.mkv", "Episode 1.mkv", "Episode 2.mkv")
        val sorted = list.sortedWith { a, b -> EpisodeHelper.naturalCompare(a, b) }
        assertEquals(listOf("Episode 1.mkv", "Episode 2.mkv", "Episode 10.mkv"), sorted)
    }

    @Test
    fun testLanguageNormalization() {
        assertEquals("english", TrackPreferenceManager.normalizeLanguage("Track 1 - [English]"))
        assertEquals("english", TrackPreferenceManager.normalizeLanguage("English (US)"))
        assertEquals("english", TrackPreferenceManager.normalizeLanguage("eng"))
        assertEquals("japanese", TrackPreferenceManager.normalizeLanguage("Japanese [Original]"))
        assertEquals("japanese", TrackPreferenceManager.normalizeLanguage("jpn"))
        assertEquals("hindi", TrackPreferenceManager.normalizeLanguage("Hindi [Audio]"))
        assertEquals("spanish", TrackPreferenceManager.normalizeLanguage("Spanish (Latin America)"))
    }

    @Test
    fun testAudioTrackMatching() {
        val tracks = listOf(
            AudioTrack(id = 1, name = "Japanese [Original]"),
            AudioTrack(id = 2, name = "English [Dub]"),
            AudioTrack(id = 3, name = "Spanish [Dub]")
        )

        val matchedEnglish = TrackPreferenceManager.matchAudioTrack(tracks, "english")
        assertNotNull(matchedEnglish)
        assertEquals(2, matchedEnglish?.id)

        val matchedJapanese = TrackPreferenceManager.matchAudioTrack(tracks, "japanese")
        assertNotNull(matchedJapanese)
        assertEquals(1, matchedJapanese?.id)

        val matchedNonExistent = TrackPreferenceManager.matchAudioTrack(tracks, "german")
        assertNull(matchedNonExistent)
    }

    @Test
    fun testSubtitleTrackMatching() {
        val tracks = listOf(
            SubtitleTrack(id = 1, name = "Track 1 - [jpn]"),
            SubtitleTrack(id = 2, name = "Track 2 - [eng]"),
            SubtitleTrack(id = 3, name = "Track 3 - [fra]")
        )

        val matchedEng = TrackPreferenceManager.matchSubtitleTrack(tracks, "english")
        assertNotNull(matchedEng)
        assertEquals(2, matchedEng?.id)

        val matchedFra = TrackPreferenceManager.matchSubtitleTrack(tracks, "french")
        assertNotNull(matchedFra)
        assertEquals(3, matchedFra?.id)

        val matchedNotFound = TrackPreferenceManager.matchSubtitleTrack(tracks, "hindi")
        assertNull(matchedNotFound)
    }

    @Test
    fun testRawNameTrackMatching() {
        val subTracks = listOf(
            SubtitleTrack(id = 1, name = "English [Standard]"),
            SubtitleTrack(id = 2, name = "English [SDH]"),
            SubtitleTrack(id = 3, name = "Japanese")
        )

        // When raw name is provided, it should prioritize the exact raw name match
        val matchedSDH = TrackPreferenceManager.matchSubtitleTrack(subTracks, "english", "English [SDH]")
        assertNotNull(matchedSDH)
        assertEquals(2, matchedSDH?.id)

        // If raw name doesn't match any track, fallback to canonical language matching (first match)
        val fallback = TrackPreferenceManager.matchSubtitleTrack(subTracks, "english", "English [Commentary]")
        assertNotNull(fallback)
        assertEquals(1, fallback?.id)
    }

    @Test
    fun testSeriesCuratedMetadataResolution() {
        val file = com.codershubinc.aaxion_mob.core.model.FileItem(
            name = "Breaking.Bad.S01E01.Pilot.1080p.mkv",
            isDir = false,
            size = 1000L,
            path = "Series/Breaking Bad/Breaking.Bad.S01E01.Pilot.1080p.mkv",
            rawPath = "/Series/Breaking Bad/Breaking.Bad.S01E01.Pilot.1080p.mkv"
        )
        val parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name, isSeriesHint = true)
        val omdb = com.codershubinc.aaxion_mob.core.data.OmdbMediaItem(
            queryKey = "breaking bad",
            title = "Breaking Bad",
            year = "2008–2013",
            rating = "9.5",
            genre = "Crime, Drama, Thriller",
            posterUrl = "https://example.com/poster.jpg"
        )

        val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.formatCuratedMetadata(
            file = file,
            dirType = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES,
            parsed = parsed,
            omdb = omdb
        )

        assertTrue(curated.isMarkedSeries)
        assertFalse(curated.isMarkedMovie)
        assertEquals("Breaking Bad S01E01 • Pilot", curated.title)
        assertEquals("Season 1 • 2008–2013 • ★ 9.5", curated.subtitle)
        assertEquals("Season 1 • 2008–2013", curated.playerSubtitle)
        assertEquals("Crime, Drama, Thriller", curated.album)
        assertEquals("★ 9.5", curated.omdbItem?.formattedRating)
        assertEquals("https://example.com/poster.jpg", curated.posterUrl)
    }

    @Test
    fun testMovieCuratedMetadataResolution() {
        val file = com.codershubinc.aaxion_mob.core.model.FileItem(
            name = "Inception.2010.1080p.mkv",
            isDir = false,
            size = 2000L,
            path = "Movies/Inception.2010.1080p.mkv",
            rawPath = "/Movies/Inception.2010.1080p.mkv"
        )
        val parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name, isSeriesHint = false)
        val omdb = com.codershubinc.aaxion_mob.core.data.OmdbMediaItem(
            queryKey = "inception",
            title = "Inception",
            year = "2010",
            rating = "8.8",
            runtime = "148 min",
            genre = "Action, Sci-Fi",
            posterUrl = "https://example.com/inception.jpg"
        )

        val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.formatCuratedMetadata(
            file = file,
            dirType = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES,
            parsed = parsed,
            omdb = omdb
        )

        assertFalse(curated.isMarkedSeries)
        assertTrue(curated.isMarkedMovie)
        assertEquals("Inception (2010)", curated.title)
        assertEquals("2010 • ★ 8.8 • 148 min", curated.subtitle)
        assertEquals("2010 • 148 min", curated.playerSubtitle)
        assertEquals("Action, Sci-Fi", curated.album)
        assertEquals("★ 8.8", curated.omdbItem?.formattedRating)
    }

    @Test
    fun testUnmarkedDirectoryFallback() {
        val file = com.codershubinc.aaxion_mob.core.model.FileItem(
            name = "random_clip.mp4",
            isDir = false,
            size = 500L,
            path = "Downloads/random_clip.mp4",
            rawPath = "/Downloads/random_clip.mp4"
        )
        val parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name, isSeriesHint = false)

        val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.formatCuratedMetadata(
            file = file,
            dirType = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE,
            parsed = parsed,
            omdb = null,
            customTitle = "My Custom Title"
        )

        assertFalse(curated.isMarkedSeries)
        assertFalse(curated.isMarkedMovie)
        assertEquals("My Custom Title", curated.title)
    }

    @Test
    fun testSeasonExtractionFromPath() {
        assertEquals(2, com.codershubinc.aaxion_mob.core.media.MediaTitleParser.extractSeasonFromPath("/HDD/Series/Breaking Bad/Season 2/01.mkv"))
        assertEquals(1, com.codershubinc.aaxion_mob.core.media.MediaTitleParser.extractSeasonFromPath("/HDD/Series/Solo Leveling/S01/Episode 1.mp4"))
        assertEquals(4, com.codershubinc.aaxion_mob.core.media.MediaTitleParser.extractSeasonFromPath("/HDD/Series/Stranger Things/Season_04/01.mkv"))
        assertNull(com.codershubinc.aaxion_mob.core.media.MediaTitleParser.extractSeasonFromPath("/HDD/Series/Solo Leveling/Solo Leveling - 01.mkv"))
    }

    @Test
    fun testHyphenAndNumericEpisodeParsing() {
        val parsedHyphen = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse("[SubsPlease] Solo Leveling - 01 [1080p].mkv", isSeriesHint = true)
        assertEquals(1, parsedHyphen.episodeNumber)
        assertTrue(parsedHyphen.isSeries)

        val parsedLeading = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse("05 - Rebirth.mkv", isSeriesHint = true)
        assertEquals(5, parsedLeading.episodeNumber)
        assertEquals("Rebirth", parsedLeading.episodeTitle)
        assertTrue(parsedLeading.isSeries)

        val parsedStandalone = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse("12.mkv", isSeriesHint = true)
        assertEquals(12, parsedStandalone.episodeNumber)
        assertTrue(parsedStandalone.isSeries)
    }

    @Test
    fun testSeriesCuratedMetadataWithNestedSeasonFolder() {
        val file = com.codershubinc.aaxion_mob.core.model.FileItem(
            name = "05.mkv",
            isDir = false,
            size = 1000L,
            path = "Series/Breaking Bad/Season 2/05.mkv",
            rawPath = "/Series/Breaking Bad/Season 2/05.mkv"
        )
        val parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name, isSeriesHint = true)
        val omdb = com.codershubinc.aaxion_mob.core.data.OmdbMediaItem(
            queryKey = "breaking bad",
            title = "Breaking Bad",
            year = "2008–2013",
            rating = "9.5",
            genre = "Crime, Drama, Thriller",
            posterUrl = "https://example.com/poster.jpg"
        )

        val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.formatCuratedMetadata(
            file = file,
            dirType = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES,
            parsed = parsed,
            omdb = omdb
        )

        assertTrue(curated.isMarkedSeries)
        assertEquals("Breaking Bad S02E05", curated.title)
        assertEquals("Season 2 • 2008–2013 • ★ 9.5", curated.subtitle)
        assertEquals("Season 2 • 2008–2013", curated.playerSubtitle)
    }

    @Test
    fun testSeriesCuratedMetadataWithHyphenEpisodeAndNoSeasonInFilename() {
        val file = com.codershubinc.aaxion_mob.core.model.FileItem(
            name = "Solo Leveling - 01.mkv",
            isDir = false,
            size = 1000L,
            path = "Series/Solo Leveling/Solo Leveling - 01.mkv",
            rawPath = "/Series/Solo Leveling/Solo Leveling - 01.mkv"
        )
        val parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name, isSeriesHint = true)
        val omdb = com.codershubinc.aaxion_mob.core.data.OmdbMediaItem(
            queryKey = "solo leveling",
            title = "Solo Leveling",
            year = "2024",
            rating = "8.3",
            genre = "Animation, Action",
            posterUrl = "https://example.com/solo.jpg"
        )

        val curated = com.codershubinc.aaxion_mob.core.media.VideoCuratedMetadataResolver.formatCuratedMetadata(
            file = file,
            dirType = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES,
            parsed = parsed,
            omdb = omdb
        )

        assertTrue(curated.isMarkedSeries)
        assertEquals("Solo Leveling S01E01", curated.title)
        assertEquals("Season 1 • 2024 • ★ 8.3", curated.subtitle)
        assertEquals("Season 1 • 2024", curated.playerSubtitle)
    }

    @Test
    fun testDirectorySeriesVsMoviesClassificationAndUpNextGuard() {
        val dirTypeMovies = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES
        val dirTypeSeries = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES
        val dirTypeNone = com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE

        assertFalse(
            EpisodeHelper.classifyDirectoryAsSeries(
                dirTypeMovies,
                "Inception.2010.1080p.mkv",
                listOf("Inception.2010.1080p.mkv", "Interstellar.2014.1080p.mkv")
            )
        )
        assertTrue(
            EpisodeHelper.classifyDirectoryAsSeries(
                dirTypeSeries,
                "Pilot.mkv",
                listOf("Pilot.mkv", "Episode 2.mkv")
            )
        )
        assertFalse(
            EpisodeHelper.classifyDirectoryAsSeries(
                dirTypeNone,
                "The.Green.Mile.1999.1080p.mkv",
                listOf("The.Green.Mile.1999.1080p.mkv", "Inception.2010.1080p.mkv")
            )
        )
        assertTrue(
            EpisodeHelper.classifyDirectoryAsSeries(
                dirTypeNone,
                "Severance.S02E01.1080p.mkv",
                listOf("Severance.S02E01.1080p.mkv", "Severance.S02E02.1080p.mkv")
            )
        )

        val f1 = com.codershubinc.aaxion_mob.core.model.FileItem("A.mkv", false, 100L, "/Movies/A.mkv", "/Movies/A.mkv")
        val f2 = com.codershubinc.aaxion_mob.core.model.FileItem("B.mkv", false, 100L, "/Movies/B.mkv", "/Movies/B.mkv")
        val items = listOf(
            com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem(
                file = f1,
                parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(f1.name),
                isCurrent = true
            ),
            com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem(
                file = f2,
                parsed = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(f2.name),
                isCurrent = false
            )
        )

        val movieState = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState(
            episodes = items,
            isSeriesContext = false,
            durationMs = 7_200_000L,
            currentPositionMs = 7_190_000L
        )
        assertFalse(movieState.hasNextEpisode)
        assertFalse(movieState.showUpNextOverlay)

        val seriesState = movieState.copy(isSeriesContext = true)
        assertTrue(seriesState.hasNextEpisode)
        assertTrue(seriesState.showUpNextOverlay)
    }
}
