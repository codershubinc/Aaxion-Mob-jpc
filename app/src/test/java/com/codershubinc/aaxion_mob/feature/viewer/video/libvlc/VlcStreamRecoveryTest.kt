package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VlcStreamRecoveryTest {

    @Test
    fun midVideoConnectionDropIsNeverTreatedAsCompletion() {
        val twoHoursMs = 2 * 60 * 60 * 1000L
        assertFalse(isGenuineCompletionPosition(0L, 0L))
        assertFalse(isGenuineCompletionPosition(15_000L, 0L))
        assertFalse(isGenuineCompletionPosition(25 * 60 * 1000L, twoHoursMs))
        assertFalse(isGenuineCompletionPosition(twoHoursMs - 120_000L, twoHoursMs))
    }

    @Test
    fun nearEndPlaybackIsTreatedAsGenuineCompletion() {
        val twoHoursMs = 2 * 60 * 60 * 1000L
        assertTrue(isGenuineCompletionPosition(twoHoursMs, twoHoursMs))
        assertTrue(isGenuineCompletionPosition(twoHoursMs - 5_000L, twoHoursMs))

        // Short 20s clip: 92% threshold applies (18.4s+)
        val shortClipMs = 20_000L
        assertFalse(isGenuineCompletionPosition(10_000L, shortClipMs))
        assertTrue(isGenuineCompletionPosition(19_000L, shortClipMs))
    }

    @Test
    fun technicalDetailsComputesQualityBitrateSizeAndTracks() {
        val details = buildMediaTechnicalDetails(
            rawPath = "/media/movies/Sample.Movie.2025.1080p.HEVC.mkv",
            fileSize = 2_400_000_000L,
            durationMs = 4_000_000L,
            width = 1920,
            height = 1080,
            videoCodecRaw = "hevc",
            frameRateNum = 24000,
            frameRateDen = 1001,
            videoBitrateBps = 4_200_000,
            audioCodecRaw = "eac3",
            audioChannels = 6,
            audioSampleRateHz = 48_000,
            audioBitrateBps = 640_000,
            droppedFrames = 2
        )

        assertEquals("Sample.Movie.2025.1080p.HEVC.mkv", details.filename)
        assertEquals("MKV", details.container)
        assertEquals("1080p FHD", details.qualityLabel)
        assertEquals("1920×1080", details.resolutionText)
        assertEquals("HEVC", details.videoCodec)
        assertEquals("23.98 fps", details.fpsText)
        assertEquals("4.2 Mbps", details.videoBitrateText)
        assertEquals("4.8 Mbps", details.avgBitrateText)
        assertEquals("EAC3", details.audioCodec)
        assertEquals("5.1", details.audioChannelsText)
        assertEquals("48 kHz", details.audioSampleRateText)
        assertEquals("640 kbps", details.audioBitrateText)
        assertTrue(details.fileSizeText.contains("GB"))
        assertEquals(2, details.droppedFrames)
    }
}
