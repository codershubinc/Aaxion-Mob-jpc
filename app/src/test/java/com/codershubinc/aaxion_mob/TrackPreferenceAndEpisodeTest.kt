package com.codershubinc.aaxion_mob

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
}
