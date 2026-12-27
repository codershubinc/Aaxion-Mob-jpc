package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.model.IMDbCacheEntryDto
import com.codershubinc.aaxion_mob.core.model.IMDbCacheResponseDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class OmdbSearchAndIdTest {

    @Test
    fun testExtractImdbId() {
        // Plain tt-IDs (5 to 12 digits matching server regex)
        assertEquals("tt1877830", OmdbClient.extractImdbId("tt1877830"))
        assertEquals("tt0372784", OmdbClient.extractImdbId("TT0372784"))
        assertEquals("tt11280740", OmdbClient.extractImdbId("  tt11280740  "))
        assertEquals("tt123456789012", OmdbClient.extractImdbId("tt123456789012"))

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

    @Test
    fun testServerEndpointsAndHelpers() {
        assertEquals("/api/v1/imdb/cache", ApiEndpoints.IMDB.CACHE)
        assertEquals("/api/v1/imdb/cache/custom", ApiEndpoints.IMDB.CACHE_CUSTOM)

        assertEquals(
            "Interstellar.2014.1080p.mkv",
            OmdbClient.resolveCacheFilename(
                fileName = "Interstellar.2014.1080p.mkv",
                rawPath = "/Movies/Interstellar.2014.1080p.mkv",
                fallbackTitle = "Interstellar"
            )
        )
        assertEquals(
            "Fallback.mkv",
            OmdbClient.resolveCacheFilename(
                fileName = null,
                rawPath = "/Series/Show/Fallback.mkv",
                fallbackTitle = "Show"
            )
        )

        assertEquals("movie", OmdbClient.normalizeServerType("Movie"))
        assertEquals("series", OmdbClient.normalizeServerType("SERIES"))
        assertEquals("episode", OmdbClient.normalizeServerType("episode"))
        assertNull(OmdbClient.normalizeServerType("all"))
        assertNull(OmdbClient.normalizeServerType(""))
    }

    @Test
    fun testMapServerResponseSuccessCustomAndErrors() {
        val dto = IMDbCacheEntryDto(
            id = 7,
            filename = "My.Custom.Rip.mkv",
            searchTitle = "My Custom Rip",
            title = "Inception",
            imdbId = "tt1375666",
            year = "2010",
            type = "movie",
            rated = "PG-13",
            released = "16 Jul 2010",
            runtime = "148 min",
            genre = "Action, Adventure, Sci-Fi",
            director = "Christopher Nolan",
            actors = "Leonardo DiCaprio",
            plot = "A thief who steals corporate secrets.",
            poster = "https://example.com/inception.jpg",
            imdbRating = "8.8",
            imdbVotes = "2,500,000",
            isCustom = true,
            createdAtMs = 1000L,
            updatedAtMs = 2000L
        )
        val okResp = Response.success(IMDbCacheResponseDto(cached = true, data = dto))
        val successRes = OmdbClient.mapServerResponse(
            response = okResp,
            queryKey = "ignored_query_key",
            rawPath = "/Movies/My.Custom.Rip.mkv"
        )
        assertTrue(successRes is ServerImdbResult.Success)
        val s = successRes as ServerImdbResult.Success
        assertTrue(s.cachedOnServer)
        assertTrue(s.item.isCustom)
        assertEquals("custom:/movies/my.custom.rip.mkv", s.item.queryKey)
        assertEquals("tt1375666", s.item.imdbId)
        assertEquals("Inception", s.item.title)
        assertEquals("PG-13", s.item.rated)
        assertEquals("148 min", s.item.runtime)
        assertEquals("Christopher Nolan", s.item.director)
        assertEquals("8.8", s.item.rating)
        assertEquals(ServerImdbStatus.ACTIVE, OmdbClient.serverStatus.value)

        // 503 Unconfigured
        val err503 = Response.error<IMDbCacheResponseDto>(
            503,
            """{"error":"OMDB_API_KEY is not configured on the server"}""".toResponseBody("application/json".toMediaType())
        )
        val res503 = OmdbClient.mapServerResponse(err503, "movie", "/Movies/x.mkv")
        assertTrue(res503 is ServerImdbResult.NotConfigured)
        assertEquals("OMDB_API_KEY is not configured on the server", (res503 as ServerImdbResult.NotConfigured).message)
        assertEquals(ServerImdbStatus.KEY_NOT_CONFIGURED, OmdbClient.serverStatus.value)

        // 404 Not Found
        val err404 = Response.error<IMDbCacheResponseDto>(
            404,
            """{"error":"Movie not found!"}""".toResponseBody("application/json".toMediaType())
        )
        val res404 = OmdbClient.mapServerResponse(err404, "missing", "/Movies/missing.mkv")
        assertTrue(res404 is ServerImdbResult.NotFound)
        assertFalse(res404 is ServerImdbResult.Failure)

        // 401 Auth
        val err401 = Response.error<IMDbCacheResponseDto>(
            401,
            """{"error":"Unauthorized"}""".toResponseBody("application/json".toMediaType())
        )
        val res401 = OmdbClient.mapServerResponse(err401, "movie", "/Movies/x.mkv")
        assertTrue(res401 is ServerImdbResult.AuthError)
        assertEquals(ServerImdbStatus.AUTH_REQUIRED, OmdbClient.serverStatus.value)
    }

    @Test
    fun testValidPosterUrlInputAndManualCustomDto() {
        assertTrue(OmdbClient.isValidPosterUrlInput(""))
        assertTrue(OmdbClient.isValidPosterUrlInput("https://example.com/poster.jpg"))
        assertTrue(OmdbClient.isValidPosterUrlInput("http://192.168.1.5:8080/poster.png"))
        assertTrue(OmdbClient.isValidPosterUrlInput("N/A"))
        assertFalse(OmdbClient.isValidPosterUrlInput("ftp://example.com/poster.jpg"))
        assertFalse(OmdbClient.isValidPosterUrlInput("not-a-url"))

        val manualDto = com.codershubinc.aaxion_mob.core.model.IMDbCustomCacheRequestDto(
            filename = "Custom.mkv",
            title = "Custom Title",
            year = "2025",
            type = "movie",
            poster = "https://example.com/p.jpg",
            imdbRating = "8.4",
            manual = true
        )
        assertEquals("Custom.mkv", manualDto.filename)
        assertEquals(true, manualDto.manual)
        assertEquals("https://example.com/p.jpg", manualDto.poster)
    }
}
