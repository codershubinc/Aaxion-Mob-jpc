package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.ApiResult
import com.codershubinc.aaxion_mob.core.network.AuthInterceptor
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.network.RequestManager
import com.codershubinc.aaxion_mob.core.network.TokenRefreshAuthenticator
import com.codershubinc.aaxion_mob.core.network.networkmanager.ConnectionStatus
import com.codershubinc.aaxion_mob.core.network.networkmanager.NetworkManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class NetworkArchitectureTest {

    // Helper fake chain to test interceptors in isolation
    private class FakeChain(
        private val request: Request,
        private val responseHandler: (Request) -> Response = { req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("{}".toResponseBody())
                .build()
        }
    ) : Interceptor.Chain {
        var interceptedRequest: Request? = null

        override fun request(): Request = request

        override fun proceed(request: Request): Response {
            interceptedRequest = request
            return responseHandler(request)
        }

        override fun connection() = null
        override fun call(): okhttp3.Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis() = 10_000
        override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        override fun readTimeoutMillis() = 10_000
        override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        override fun writeTimeoutMillis() = 10_000
        override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
    }

    @Test
    fun testAuthInterceptorSkipsExternalDomains() {
        val interceptor = AuthInterceptor(tokenProvider = { "my_secret_token" })

        val externalUrls = listOf(
            "https://m.media-amazon.com/images/M/poster.jpg",
            "https://www.omdbapi.com/?t=Inception",
            "https://cdn.jsdelivr.net/npm/some-lib.js",
            "https://d12345.cloudfront.net/asset.png"
        )

        for (url in externalUrls) {
            val request = Request.Builder().url(url).build()
            val chain = FakeChain(request)
            interceptor.intercept(chain)

            // Should NOT have injected Authorization header
            assertNull("External domain should not receive auth header: $url", chain.interceptedRequest?.header("Authorization"))
        }
    }

    @Test
    fun testAuthInterceptorSkipsUnauthenticatedEndpoints() {
        val interceptor = AuthInterceptor(tokenProvider = { "valid_access_token" })

        val unauthUrls = listOf(
            "http://192.168.1.100:8080/api/v1/auth/login",
            "http://192.168.1.100:8080/api/v1/auth/register",
            "http://192.168.1.100:8080/api/v1/ping",
            "http://192.168.1.100:8080/api/v1/auth/token/generate"
        )

        for (url in unauthUrls) {
            val request = Request.Builder().url(url).build()
            val chain = FakeChain(request)
            interceptor.intercept(chain)

            assertNull("Unauthenticated endpoint should not receive auto-injected token: $url", chain.interceptedRequest?.header("Authorization"))
        }
    }

    @Test
    fun testAuthInterceptorInjectsBearerTokenWhenMissing() {
        val interceptor = AuthInterceptor(tokenProvider = { "my_access_token_123" })

        val request = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view?dir=/")
            .build()
        val chain = FakeChain(request)
        interceptor.intercept(chain)

        assertEquals("Bearer my_access_token_123", chain.interceptedRequest?.header("Authorization"))
    }

    @Test
    fun testAuthInterceptorNormalizesRawAuthorizationToken() {
        val interceptor = AuthInterceptor(tokenProvider = { "fallback_token" })

        // Caller provided a raw token without "Bearer " prefix
        val request = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view?dir=/")
            .header("Authorization", "raw_token_xyz")
            .build()
        val chain = FakeChain(request)
        interceptor.intercept(chain)

        assertEquals("Bearer raw_token_xyz", chain.interceptedRequest?.header("Authorization"))
    }

    @Test
    fun testAuthInterceptorPreservesExistingBearerAndBasicHeaders() {
        val interceptor = AuthInterceptor(tokenProvider = { "fallback_token" })

        // Existing Bearer
        val bearerReq = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view")
            .header("Authorization", "Bearer existing_token")
            .build()
        val chain1 = FakeChain(bearerReq)
        interceptor.intercept(chain1)
        assertEquals("Bearer existing_token", chain1.interceptedRequest?.header("Authorization"))

        // Existing Basic
        val basicReq = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view")
            .header("Authorization", "Basic dXNlcjpwYXNz")
            .build()
        val chain2 = FakeChain(basicReq)
        interceptor.intercept(chain2)
        assertEquals("Basic dXNlcjpwYXNz", chain2.interceptedRequest?.header("Authorization"))
    }

    @Test
    fun testTokenRefreshAuthenticatorPreventsInfiniteRetryLoop() {
        val authenticator = TokenRefreshAuthenticator(
            tokenProvider = { "new_token" },
            refreshAction = { true }
        )

        // Request already tagged with X-Retry-Auth
        val retriedRequest = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view")
            .header("Authorization", "Bearer stale_token")
            .header(TokenRefreshAuthenticator.HEADER_RETRY_AUTH, "true")
            .build()

        val response = Response.Builder()
            .request(retriedRequest)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body("{}".toResponseBody())
            .build()

        val nextRequest = authenticator.authenticate(null, response)
        assertNull("Should not retry if X-Retry-Auth header is already present", nextRequest)
    }

    @Test
    fun testTokenRefreshAuthenticatorDetectsConcurrentRefresh() {
        var currentToken = "refreshed_token_abc"
        var refreshCallCount = 0

        val authenticator = TokenRefreshAuthenticator(
            tokenProvider = { currentToken },
            refreshAction = {
                refreshCallCount++
                true
            }
        )

        // Request that failed used the old "stale_token"
        val request = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view")
            .header("Authorization", "Bearer stale_token")
            .build()

        val response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body("{}".toResponseBody())
            .build()

        val retried = authenticator.authenticate(null, response)

        assertNotNull(retried)
        assertEquals("Bearer refreshed_token_abc", retried?.header("Authorization"))
        assertEquals("true", retried?.header(TokenRefreshAuthenticator.HEADER_RETRY_AUTH))
        assertEquals("Should NOT call refreshAction when token was already refreshed concurrently", 0, refreshCallCount)
    }

    @Test
    fun testTokenRefreshAuthenticatorRefreshesAndRetries() {
        var currentToken = "stale_token"
        val refreshCallCount = AtomicInteger(0)

        val authenticator = TokenRefreshAuthenticator(
            tokenProvider = { currentToken },
            refreshAction = { serverUri ->
                assertEquals("http://192.168.1.100:8080", serverUri)
                refreshCallCount.incrementAndGet()
                currentToken = "brand_new_token_456"
                true
            }
        )

        val request = Request.Builder()
            .url("http://192.168.1.100:8080/api/v1/files/view")
            .header("Authorization", "Bearer stale_token")
            .build()

        val response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body("{}".toResponseBody())
            .build()

        val retried = authenticator.authenticate(null, response)

        assertNotNull(retried)
        assertEquals("Bearer brand_new_token_456", retried?.header("Authorization"))
        assertEquals("true", retried?.header(TokenRefreshAuthenticator.HEADER_RETRY_AUTH))
        assertEquals(1, refreshCallCount.get())
    }

    @Test
    fun testHttpClientFactorySpecializedTimeoutsAndConnectionPool() {
        val base = HttpClientFactory.baseClient
        val api = HttpClientFactory.apiClient
        val upload = HttpClientFactory.uploadClient
        val ping = HttpClientFactory.pingClient

        // Verify shared pool across clients
        assertEquals(HttpClientFactory.connectionPool, base.connectionPool)
        assertEquals(HttpClientFactory.connectionPool, api.connectionPool)
        assertEquals(HttpClientFactory.connectionPool, upload.connectionPool)
        assertEquals(HttpClientFactory.connectionPool, ping.connectionPool)

        // API timeouts
        assertEquals(15_000, api.connectTimeoutMillis)
        assertEquals(30_000, api.readTimeoutMillis)
        assertEquals(30_000, api.writeTimeoutMillis)

        // Upload timeouts
        assertEquals(30_000, upload.connectTimeoutMillis)
        assertEquals(300_000, upload.readTimeoutMillis)
        assertEquals(300_000, upload.writeTimeoutMillis)
        assertEquals(0, upload.callTimeoutMillis)

        // Fast Ping timeouts
        assertEquals(1500, ping.connectTimeoutMillis)
        assertEquals(1500, ping.readTimeoutMillis)
        assertEquals(1500, ping.writeTimeoutMillis)
        assertEquals(2000, ping.callTimeoutMillis)
        assertFalse(ping.retryOnConnectionFailure)
    }

    @Test
    fun testRequestManagerBaseUrlNormalizationAndCache() {
        assertEquals("http://192.168.1.50:8080/", RequestManager.cleanBaseUrl("http://192.168.1.50:8080"))
        assertEquals("http://192.168.1.50:8080/", RequestManager.cleanBaseUrl("http://192.168.1.50:8080/"))
        assertEquals("https://tunnel.example.com/", RequestManager.cleanBaseUrl(" https://tunnel.example.com "))

        val service1 = RequestManager.getApiService("http://192.168.1.50:8080")
        val service2 = RequestManager.getApiService("http://192.168.1.50:8080/")
        val service3 = RequestManager.getApiService("https://tunnel.example.com")

        // Identical base URL with/without trailing slash should hit cache (same reference)
        org.junit.Assert.assertSame(service1, service2)
        // Different base URL creates distinct cached service instance
        org.junit.Assert.assertNotSame(service1, service3)
    }

    @Test
    fun testApiResultSealedClass() {
        val success = ApiResult.Success("data_payload", 200)
        assertTrue(success.isSuccess)
        assertFalse(success.isError)
        assertEquals("data_payload", success.getOrNull())
        assertNull(success.exceptionOrNull())

        val ex = java.io.IOException("Socket timeout")
        val error = ApiResult.Error(504, "Gateway Timeout", ex)
        assertTrue(error.isError)
        assertFalse(error.isSuccess)
        assertNull(error.getOrNull())
        assertEquals(ex, error.exceptionOrNull())
        assertEquals(504, error.httpCode)
    }

    @Test
    fun testNetworkManagerHostExtractionAndLocalDetection() {
        // Local detection
        assertTrue(NetworkManager.isLocalConnection("http://192.168.1.100:8080"))
        assertTrue(NetworkManager.isLocalConnection("http://192.168.0.1:3000"))
        assertTrue(NetworkManager.isLocalConnection("http://10.0.2.2:8080"))
        assertTrue(NetworkManager.isLocalConnection("http://172.16.0.5:8080"))
        assertTrue(NetworkManager.isLocalConnection("http://172.31.255.255:8080"))
        assertTrue(NetworkManager.isLocalConnection("http://127.0.0.1:8080"))
        assertTrue(NetworkManager.isLocalConnection("http://localhost:8080"))
        assertTrue(NetworkManager.isLocalConnection("192.168.1.50:8080"))

        // Remote / Tunnel detection
        assertFalse(NetworkManager.isLocalConnection("https://aaxion-demo.trycloudflare.com"))
        assertFalse(NetworkManager.isLocalConnection("https://myserver.ngrok.io"))
        assertFalse(NetworkManager.isLocalConnection("http://8.8.8.8:8080"))
        assertFalse(NetworkManager.isLocalConnection("http://172.32.0.1:8080")) // Outside private range (16..31)
        assertFalse(NetworkManager.isLocalConnection("http://172.15.255.255:8080")) // Outside private range (16..31)
        assertFalse(NetworkManager.isLocalConnection(""))

        // Host extraction
        assertEquals("192.168.1.100", NetworkManager.extractHost("http://192.168.1.100:8080/api/v1/ping"))
        assertEquals("aaxion.tunnel.io", NetworkManager.extractHost("https://aaxion.tunnel.io/some/path?param=1"))
        assertEquals("[fe80::1]", NetworkManager.extractHost("http://[fe80::1]:8080/"))
    }

    @Test
    fun testFetcherDelegationToHttpClientFactoryAndRequestManager() {
        val fetcher = Fetcher.getInstance()

        // getClient() should yield HttpClientFactory.apiClient
        assertEquals(HttpClientFactory.apiClient, fetcher.getClient())

        // getUploadClient() should yield HttpClientFactory.uploadClient
        assertEquals(HttpClientFactory.uploadClient, fetcher.getUploadClient())

        // getService() should yield cached service from RequestManager
        val serviceFromFetcher = fetcher.getService("http://192.168.1.50:8080")
        val serviceFromReqManager = RequestManager.getApiService("http://192.168.1.50:8080")
        org.junit.Assert.assertSame(serviceFromReqManager, serviceFromFetcher)
    }

    @Test
    fun testBatchDownloadEmptyItemsReturnsZero() {
        val dummyContext = object : android.content.ContextWrapper(null) {}

        val count = com.codershubinc.aaxion_mob.core.util.download.DownloadHelper.enqueueBatchDownload(
            context = dummyContext,
            items = emptyList()
        )
        assertEquals(0, count)
    }

    @Test
    fun testConnectionStatusEnumValues() {
        val statuses = ConnectionStatus.values()
        assertTrue(statuses.contains(ConnectionStatus.ONLINE_LOCAL))
        assertTrue(statuses.contains(ConnectionStatus.ONLINE_TUNNEL))
        assertTrue(statuses.contains(ConnectionStatus.OFFLINE))
        assertTrue(statuses.contains(ConnectionStatus.CHECKING))
    }

    @Test
    fun testDefaultPingIntervalIs30Seconds() {
        assertEquals(30_000L, NetworkManager.DEFAULT_PING_INTERVAL_MS)
    }
}
