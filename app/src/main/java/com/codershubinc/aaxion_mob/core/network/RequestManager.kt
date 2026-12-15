package com.codershubinc.aaxion_mob.core.network

import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Standardized result wrapper for API network calls.
 */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val httpCode: Int = 200) : ApiResult<T>()
    data class Error(val httpCode: Int? = null, val message: String, val exception: Throwable? = null) : ApiResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isError: Boolean get() = this is Error

    fun getOrNull(): T? = (this as? Success)?.data
    fun exceptionOrNull(): Throwable? = (this as? Error)?.exception
}

/**
 * Manages Retrofit API services across multiple base URLs with concurrent caching
 * and safe coroutine request execution.
 */
object RequestManager {

    private val serviceCache = ConcurrentHashMap<String, ApiService>()

    fun cleanBaseUrl(url: String): String {
        val raw = if (url.isBlank()) ServerHandler.getServerUri() else url
        val normalized = ServerEndpointNormalizer.normalizeServerUri(raw).ifBlank { raw.trim() }
        return if (normalized.endsWith("/")) normalized else "$normalized/"
    }

    /**
     * Retrieves or creates a cached [ApiService] instance for the given base URL
     * (defaulting to the global active [ServerHandler] URI when omitted/blank).
     */
    fun getApiService(
        baseUrl: String = ServerHandler.getServerUri(),
        client: OkHttpClient = HttpClientFactory.apiClient
    ): ApiService {
        val normalized = cleanBaseUrl(baseUrl)
        require(normalized.startsWith("http://") || normalized.startsWith("https://")) {
            "Server URI is not configured or invalid: '$baseUrl'"
        }
        val cacheKey = "$normalized#${System.identityHashCode(client)}"
        return serviceCache.computeIfAbsent(cacheKey) {
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService::class.java)
        }
    }

    /**
     * Clears all cached Retrofit service instances.
     */
    fun clearCache() {
        serviceCache.clear()
    }

    /**
     * Executes an API block safely, wrapping results in [ApiResult.Success] or [ApiResult.Error].
     */
    suspend fun <T> executeApi(
        baseUrl: String,
        client: OkHttpClient = HttpClientFactory.apiClient,
        block: suspend (ApiService) -> retrofit2.Response<T>
    ): ApiResult<T> {
        return try {
            val service = getApiService(baseUrl, client)
            val response = block(service)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    ApiResult.Success(body, response.code())
                } else if (response.code() == 204 || response.code() == 200) {
                    @Suppress("UNCHECKED_CAST")
                    ApiResult.Success(Unit as T, response.code())
                } else {
                    ApiResult.Error(response.code(), "Empty response body from server")
                }
            } else {
                val errorMsg = try {
                    response.errorBody()?.string()
                } catch (_: Throwable) {
                    null
                } ?: response.message()
                val finalMsg = if (!errorMsg.isNullOrBlank()) errorMsg else "HTTP ${response.code()}"
                ApiResult.Error(response.code(), finalMsg)
            }
        } catch (e: Throwable) {
            ApiResult.Error(null, e.localizedMessage ?: "Network error", e)
        }
    }

    /**
     * Cancellable coroutine wrapper around OkHttp raw requests.
     * Cancelling the calling coroutine immediately cancels the underlying OkHttp call.
     */
    suspend fun executeRawCall(client: OkHttpClient, request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                try {
                    call.cancel()
                } catch (_: Throwable) {}
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }
}
