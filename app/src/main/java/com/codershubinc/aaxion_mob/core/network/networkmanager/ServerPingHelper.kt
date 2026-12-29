package com.codershubinc.aaxion_mob.core.network.networkmanager

import android.util.Log
import com.codershubinc.aaxion_mob.core.model.SystemInfoResponse
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.google.gson.Gson
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Rich endpoint probe outcome including reachability, auth verification, latency, and failure reason.
 */
data class EndpointProbeResult(
    val uri: String,
    val latencyMs: Long?,
    val isReachable: Boolean,
    val authVerified: Boolean,
    val errorMessage: String? = null
)

/**
 * Reusable helper for server latency pings and health checks.
 */
object ServerPingHelper {

    private val gson by lazy { Gson() }

    val fastPingClient: OkHttpClient get() = HttpClientFactory.pingClient

    suspend fun pingServer(
        client: OkHttpClient = HttpClientFactory.pingClient,
        uri: String
    ): Long? {
        if (uri.isBlank()) return null
        val pingUrl = ApiEndpoints.pingUrl(uri)
        return try {
            val request = Request.Builder()
                .url(pingUrl)
                .header("Connection", "keep-alive")
                .get()
                .build()
            val startNs = System.nanoTime()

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
                            continuation.resume(null)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            // Drain body to allow connection reuse in pool
                            try {
                                res.body?.source()?.skip(Long.MAX_VALUE)
                            } catch (_: Throwable) {}
                            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                            if (continuation.isActive) {
                                if (res.isSuccessful || res.code in 200..499) {
                                    continuation.resume(elapsedMs.coerceAtLeast(1L))
                                } else {
                                    continuation.resume(null)
                                }
                            }
                        }
                    }
                })
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Executes ping request against /api/v1/ping and parses the PingResponse payload.
     */
    suspend fun fetchPing(
        client: OkHttpClient = HttpClientFactory.pingClient,
        uri: String
    ): Pair<Long, com.codershubinc.aaxion_mob.core.model.PingResponse>? {
        if (uri.isBlank()) return null
        val pingUrl = ApiEndpoints.pingUrl(uri)
        return try {
            val request = Request.Builder()
                .url(pingUrl)
                .header("Connection", "keep-alive")
                .get()
                .build()
            val startNs = System.nanoTime()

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
                            continuation.resume(null)
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            val bodyStr = try {
                                res.body?.string() ?: ""
                            } catch (_: Throwable) {
                                ""
                            }
                            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                            if (continuation.isActive) {
                                if (res.isSuccessful && bodyStr.isNotBlank()) {
                                    val parsed = gson.fromJson(
                                        bodyStr,
                                        com.codershubinc.aaxion_mob.core.model.PingResponse::class.java
                                    )
                                    continuation.resume(Pair(elapsedMs.coerceAtLeast(1L), parsed))
                                } else {
                                    continuation.resume(null)
                                }
                            }
                        }
                    }
                })
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Probes [uri] reachability via `/api/v1/ping` and optionally verifies bearer authentication
     * against `/api/v1/system/root_path` when [accessToken] is provided.
     */
    suspend fun probeEndpoint(
        client: OkHttpClient = HttpClientFactory.pingClient,
        uri: String,
        accessToken: String? = null
    ): EndpointProbeResult {
        val cleanUri = ServerEndpointNormalizer.normalizeServerUri(uri)
        if (cleanUri.isBlank()) {
            return EndpointProbeResult(
                uri = cleanUri,
                latencyMs = null,
                isReachable = false,
                authVerified = false,
                errorMessage = "Empty server URL"
            )
        }

        val pingResult = executeRequest(
            client = client,
            request = Request.Builder()
                .url(ApiEndpoints.pingUrl(cleanUri))
                .header("Connection", "keep-alive")
                .get()
                .build()
        )
        if (!pingResult.isReachable) {
            return EndpointProbeResult(
                uri = cleanUri,
                latencyMs = null,
                isReachable = false,
                authVerified = false,
                errorMessage = pingResult.errorMessage ?: "Unreachable"
            )
        }

        if (accessToken.isNullOrBlank()) {
            return EndpointProbeResult(
                uri = cleanUri,
                latencyMs = pingResult.latencyMs,
                isReachable = true,
                authVerified = true
            )
        }

        val authUrl = ApiEndpoints.url(cleanUri, ApiEndpoints.SYSTEM.GET_ROOT_PATH)
        val authResult = executeRequest(
            client = client,
            request = Request.Builder()
                .url(authUrl)
                .header("Connection", "keep-alive")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build(),
            require2xx = true
        )
        val finalAuthResult = if (!authResult.isReachable) {
            executeRequest(
                client = client,
                request = Request.Builder()
                    .url(ApiEndpoints.url(cleanUri, ApiEndpoints.AUTH.ME))
                    .header("Connection", "keep-alive")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build(),
                require2xx = true
            )
        } else {
            authResult
        }
        return EndpointProbeResult(
            uri = cleanUri,
            latencyMs = pingResult.latencyMs,
            isReachable = true,
            authVerified = finalAuthResult.isReachable,
            errorMessage = if (finalAuthResult.isReachable) null else finalAuthResult.errorMessage ?: "Auth failed"
        )
    }

    /**
     * Fetches public server metadata from `/api/v1/system/info`.
     */
    suspend fun fetchSystemInfo(
        client: OkHttpClient = HttpClientFactory.pingClient,
        uri: String
    ): SystemInfoResponse? {
        val cleanUri = ServerEndpointNormalizer.normalizeServerUri(uri)
        if (cleanUri.isBlank()) return null
        val url = ApiEndpoints.url(cleanUri, ApiEndpoints.SYSTEM.INFO)
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Connection", "keep-alive")
                .get()
                .build()
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(request)
                continuation.invokeOnCancellation {
                    runCatching { call.cancel() }
                }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resume(null)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            val bodyStr = runCatching { res.body?.string() }.getOrNull().orEmpty()
                            if (continuation.isActive) {
                                val parsed = if (res.isSuccessful && bodyStr.isNotBlank()) {
                                    runCatching { gson.fromJson(bodyStr, SystemInfoResponse::class.java) }.getOrNull()
                                } else null
                                continuation.resume(parsed)
                            }
                        }
                    }
                })
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class RawCallOutcome(
        val isReachable: Boolean,
        val latencyMs: Long? = null,
        val errorMessage: String? = null
    )

    private suspend fun executeRequest(
        client: OkHttpClient,
        request: Request,
        require2xx: Boolean = false
    ): RawCallOutcome = try {
        val startNs = System.nanoTime()
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                runCatching { call.cancel() }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        val reason = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                        continuation.resume(RawCallOutcome(isReachable = false, errorMessage = reason))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        runCatching { res.body?.source()?.skip(Long.MAX_VALUE) }
                        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        val ok = if (require2xx) res.isSuccessful else (res.isSuccessful || res.code in 200..499)
                        if (continuation.isActive) {
                            continuation.resume(
                                RawCallOutcome(
                                    isReachable = ok,
                                    latencyMs = if (ok) elapsedMs else null,
                                    errorMessage = if (ok) null else "HTTP ${res.code}"
                                )
                            )
                        }
                    }
                }
            })
        }
    } catch (e: Exception) {
        RawCallOutcome(isReachable = false, errorMessage = e.localizedMessage ?: "Request error")
    }
}

