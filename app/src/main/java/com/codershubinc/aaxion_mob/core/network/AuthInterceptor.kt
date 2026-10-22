package com.codershubinc.aaxion_mob.core.network

import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenProvider: () -> String? = { HttpClientFactory.currentTokenProvider?.invoke() }
) : Interceptor {

    companion object {
        val EXTERNAL_DOMAINS = listOf(
            "omdbapi.com",
            "media-amazon.com",
            "imdb.com",
            "jsdelivr.net",
            "cloudfront.net"
        )

        fun isExternalHost(host: String): Boolean {
            val h = host.lowercase()
            return EXTERNAL_DOMAINS.any { h.contains(it) }
        }

        fun isUnauthenticatedPath(path: String): Boolean {
            val p = path.lowercase()
            return p.contains("/api/v1/auth/login") ||
                    p.contains("/api/v1/auth/register") ||
                    p.contains("/api/v1/ping") ||
                    p.contains("/api/v1/auth/token/generate")
        }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host.lowercase()


        if (isExternalHost(host)) {
            return chain.proceed(request)
        }

        val existingAuth = request.header("Authorization")
        if (existingAuth != null) {
            val trimmed = existingAuth.trim()

            if (!trimmed.startsWith("Bearer ", ignoreCase = true) && !trimmed.startsWith("Basic ", ignoreCase = true)) {
                val normalizedRequest = request.newBuilder()
                    .header("Authorization", "Bearer $trimmed")
                    .build()
                return chain.proceed(normalizedRequest)
            }
            return chain.proceed(request)
        }

        val path = request.url.encodedPath
        if (isUnauthenticatedPath(path)) {
            return chain.proceed(request)
        }


        val token = tokenProvider()
        if (!token.isNullOrBlank()) {
            val trimmed = token.trim()
            val headerValue = if (trimmed.startsWith("Bearer ", ignoreCase = true)) trimmed else "Bearer $trimmed"
            val authenticatedRequest = request.newBuilder()
                .header("Authorization", headerValue)
                .build()
            return chain.proceed(authenticatedRequest)
        }

        return chain.proceed(request)
    }
}
