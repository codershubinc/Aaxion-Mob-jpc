package com.codershubinc.aaxion_mob.feature.music.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioAutoRetryPolicyTest {

    @Test
    fun retriesTransientFailuresWithIncreasingBackoffAndStopsAfterMaxAttempts() {
        assertEquals(1_500L, nextAudioRetryDelayMs(0))
        assertEquals(3_000L, nextAudioRetryDelayMs(1))
        assertEquals(5_000L, nextAudioRetryDelayMs(2))
        assertEquals(8_000L, nextAudioRetryDelayMs(3))
        assertNull(nextAudioRetryDelayMs(4))

        assertTrue(isRetryableAudioHttpStatus(null))
        assertTrue(isRetryableAudioHttpStatus(408))
        assertTrue(isRetryableAudioHttpStatus(429))
        assertTrue(isRetryableAudioHttpStatus(503))

        assertFalse(isRetryableAudioHttpStatus(401))
        assertFalse(isRetryableAudioHttpStatus(403))
        assertFalse(isRetryableAudioHttpStatus(404))
    }

    @Test
    fun detectsPrematureCompletionOnlyForHttpMidTrackDrop() {
        val songMs = 240_000L
        assertTrue(isPrematureAudioCompletion(90_000L, songMs, isHttpStream = true))
        assertFalse(isPrematureAudioCompletion(90_000L, songMs, isHttpStream = false))
        assertFalse(isPrematureAudioCompletion(225_000L, songMs, isHttpStream = true))
        assertFalse(isPrematureAudioCompletion(0L, songMs, isHttpStream = true))
    }
}
