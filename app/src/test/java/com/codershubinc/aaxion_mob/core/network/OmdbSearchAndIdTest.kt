package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.network.OmdbClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OmdbSearchAndIdTest {

    @Test
    fun testExtractImdbId() {
        // Plain tt-IDs
        assertEquals("tt1877830", OmdbClient.extractImdbId("tt1877830"))
        assertEquals("tt0372784", OmdbClient.extractImdbId("TT0372784"))
        assertEquals("tt11280740", OmdbClient.extractImdbId("  tt11280740  "))

        // URLs containing IMDb ID
        assertEquals("tt1877830", OmdbClient.extractImdbId("https://www.imdb.com/title/tt1877830/"))
        assertEquals("tt0372784", OmdbClient.extractImdbId("https://m.imdb.com/title/tt0372784?ref_=fn_al_tt_1"))
        assertEquals("tt1375666", OmdbClient.extractImdbId("imdb:tt1375666"))

        // Pure digits (6 to 9 digits) auto-prefixed with tt
        assertEquals("tt1877830", OmdbClient.extractImdbId("1877830"))
        assertEquals("tt0372784", OmdbClient.extractImdbId("0372784"))

        // Normal movie titles should NOT match as IMDb IDs
        assertNull(OmdbClient.extractImdbId("Inception"))
        assertNull(OmdbClient.extractImdbId("Batman Begins"))
        assertNull(OmdbClient.extractImdbId("The Batman 2022"))
        assertNull(OmdbClient.extractImdbId(""))
        assertNull(OmdbClient.extractImdbId("123")) // Too short
    }
}
