package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor

/**
 * Backward-compatible facade delegating to [HttpClientFactory] and [RequestManager].
 * Preserved for seamless integration across existing ViewModels and components.
 */
class Fetcher private constructor() {

    companion object {
        @Volatile
        private var instance: Fetcher? = null

        fun getInstance(): Fetcher {
            return instance ?: synchronized(this) {
                instance ?: Fetcher().also { instance = it }
            }
        }
    }

    /**
     * Standard API OkHttpClient managed and pooled by [HttpClientFactory].
     */
    fun getClient(): OkHttpClient = HttpClientFactory.apiClient

    /**
     * Streaming upload OkHttpClient managed and pooled by [HttpClientFactory].
     */
    fun getUploadClient(): OkHttpClient = HttpClientFactory.uploadClient

    /**
     * Retrieves or instantiates the cached Retrofit [ApiService] for [baseUrl] (or the global active
     * server URI from [ServerHandler] when blank) via [RequestManager].
     */
    fun getService(baseUrl: String = ServerHandler.getServerUri()): ApiService {
        val effective = if (baseUrl.isBlank()) {
            ServerHandler.getServerUri()
        } else {
            ServerEndpointNormalizer.normalizeServerUri(baseUrl).ifBlank { baseUrl }
        }
        return RequestManager.getApiService(effective)
    }
}

internal fun shouldSkipHttpBodyLogging(path: String, contentType: String): Boolean {
    val p = path.lowercase()
    val ct = contentType.lowercase()
    val isFileUpload = p.contains("/upload") ||
        p.contains("/chunk") ||
        p.contains("/artwork") ||
        p.contains("/restore") ||
        p.contains("/import/synker") ||
        ct.contains("multipart") ||
        ct.contains("octet-stream") ||
        ct.contains("image/")
    val isBinaryDownload = p.contains("/download") ||
        p.contains("/stream") ||
        p.contains("/thumb") ||
        p.contains("/images/") ||
        p.contains("/backup")
    return isFileUpload || isBinaryDownload
}

/**
 * Selective HTTP logging interceptor that logs only concise request/status summaries ([HttpLoggingInterceptor.Level.BASIC])
 * for REST endpoints (omitting headers and response JSON bodies), and silences noisy binary/chunk/artwork transfers.
 */
class SelectiveHttpLoggingInterceptor : Interceptor {
    private val basicLogger = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
        redactHeader("Authorization")
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath
        val contentType = request.body?.contentType()?.toString().orEmpty()

        return if (shouldSkipHttpBodyLogging(path, contentType)) {
            chain.proceed(request)
        } else {
            basicLogger.intercept(chain)
        }
    }
}
