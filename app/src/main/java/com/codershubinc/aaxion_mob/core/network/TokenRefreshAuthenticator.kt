package com.codershubinc.aaxion_mob.core.network

import android.util.Log
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * OkHttp Authenticator triggered automatically on HTTP 401 Unauthorized responses.
 * Performs synchronized token refresh and retries the request once with the refreshed token.
 */
class TokenRefreshAuthenticator(
    private val tokenProvider: () -> String? = { HttpClientFactory.currentTokenProvider?.invoke() },
    private val refreshAction: (serverUri: String) -> Boolean = { serverUri ->
        HttpClientFactory.currentRefreshAction?.invoke(serverUri) ?: false
    }
) : Authenticator {

    companion object {
        private const val TAG = "TokenRefreshAuth"
        const val HEADER_RETRY_AUTH = "X-Retry-Auth"
        private val refreshLock = Any()

        fun extractServerUri(request: Request): String {
            val url = request.url
            return if ((url.scheme == "http" && url.port == 80) || (url.scheme == "https" && url.port == 443)) {
                "${url.scheme}://${url.host}"
            } else {
                "${url.scheme}://${url.host}:${url.port}"
            }
        }
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request

        // 1. Guard against infinite loops: if this request was already retried, give up
        if (request.header(HEADER_RETRY_AUTH) != null || responseCount(response) >= 2) {
            Log.w(TAG, "Request already retried once after 401; aborting refresh retry loop.")
            return null
        }

        // 2. Do not attempt to refresh for unauthenticated or auth-generating endpoints
        val path = request.url.encodedPath
        if (AuthInterceptor.isUnauthenticatedPath(path)) {
            return null
        }

        val originalAuthHeader = request.header("Authorization")
        val originalToken = originalAuthHeader?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim()

        synchronized(refreshLock) {
            val currentToken = tokenProvider()?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim()

            // 3. Concurrency check: If another thread already refreshed the token while this request was running
            if (!currentToken.isNullOrBlank() && currentToken != originalToken) {
                Log.d(TAG, "Token already refreshed concurrently by another request. Retrying with new token.")
                return request.newBuilder()
                    .header("Authorization", "Bearer $currentToken")
                    .header(HEADER_RETRY_AUTH, "true")
                    .build()
            }

            // 4. Perform synchronized refresh
            val serverUri = extractServerUri(request)
            Log.d(TAG, "Refreshing access token for server $serverUri...")
            val success = refreshAction(serverUri)
            if (success) {
                val newToken = tokenProvider()?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim()
                if (!newToken.isNullOrBlank()) {
                    Log.i(TAG, "Token refreshed successfully. Retrying request.")
                    return request.newBuilder()
                        .header("Authorization", "Bearer $newToken")
                        .header(HEADER_RETRY_AUTH, "true")
                        .build()
                }
            } else {
                Log.w(TAG, "Synchronous token refresh failed for $serverUri.")
            }
        }

        return null
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
