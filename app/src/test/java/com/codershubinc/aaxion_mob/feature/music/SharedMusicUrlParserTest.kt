package com.codershubinc.aaxion_mob.feature.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedMusicUrlParserTest {

    @Test
    fun extractsYoutubeMusicUrlFromMultilineShareText() {
        val payload = "Blinding Lights - The Weeknd\nhttps://music.youtube.com/watch?v=fHI8X4OXluQ&si=abc123"
        assertEquals(
            "https://music.youtube.com/watch?v=fHI8X4OXluQ&si=abc123",
            extractSharedMusicUrl(payload)
        )
    }

    @Test
    fun stripsTrailingPunctuationFromSharedUrl() {
        val payload = "Listen to this: (https://youtu.be/dQw4w9WgXcQ)."
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            extractSharedMusicUrl(payload)
        )
    }

    @Test
    fun returnsNullWhenNoHttpUrlPresent() {
        assertNull(extractSharedMusicUrl("Just plain song title without link"))
        assertNull(extractSharedMusicUrl("   "))
        assertNull(extractSharedMusicUrl(null))
    }
}
