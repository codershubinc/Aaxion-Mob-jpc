package com.codershubinc.aaxion_mob.feature.music.player

import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

internal data class StreamProbeResult(
    val httpStatus: Int? = null,
    val snippet: String? = null,
    val exceptionSummary: String? = null,
    val detail: String
)

internal suspend fun probeRemoteStream(url: String, token: String): StreamProbeResult =
    withContext(Dispatchers.IO) {
        try {
            val reqBuilder = Request.Builder()
                .url(url)
                .get()
                .header("Range", "bytes=0-1")
            if (token.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            HttpClientFactory.apiClient.newCall(reqBuilder.build()).execute().use { resp ->
                val contentType = resp.header("Content-Type").orEmpty()
                val contentLen = resp.header("Content-Length").orEmpty()
                val contentRange = resp.header("Content-Range").orEmpty()
                val acceptRanges = resp.header("Accept-Ranges").orEmpty()
                val snippet = if (!resp.isSuccessful) {
                    runCatching { resp.peekBody(512).string().replace('\n', ' ').trim() }.getOrNull()
                } else null
                val detail = buildString {
                    append("http=").append(resp.code).append(" ").append(resp.message)
                    append(" protocol=").append(resp.protocol)
                    if (contentType.isNotBlank()) append(" contentType=").append(contentType)
                    if (contentLen.isNotBlank()) append(" contentLength=").append(contentLen)
                    if (contentRange.isNotBlank()) append(" contentRange=").append(contentRange)
                    if (acceptRanges.isNotBlank()) append(" acceptRanges=").append(acceptRanges)
                    if (!snippet.isNullOrBlank()) append(" body=").append(snippet)
                }
                StreamProbeResult(
                    httpStatus = resp.code,
                    snippet = snippet?.take(90),
                    detail = detail
                )
            }
        } catch (e: Exception) {
            val exName = "${e.javaClass.simpleName}: ${e.message}"
            StreamProbeResult(
                exceptionSummary = e.message ?: e.javaClass.simpleName,
                detail = "probeException=$exName"
            )
        }
    }

internal fun rewriteStreamUrlToken(url: String, token: String): String {
    if (token.isBlank()) return url
    val encoded = AaxionUrlBuilder.encodePath(token)
    return when {
        url.contains("tkn=") -> url.replace(Regex("([?&]tkn=)[^&]*"), "$1$encoded")
        url.contains('?') -> "$url&tkn=$encoded"
        else -> "$url?tkn=$encoded"
    }
}

internal val AUDIO_AUTO_RETRY_DELAYS_MS = longArrayOf(1_500L, 3_000L, 5_000L, 8_000L)

internal fun nextAudioRetryDelayMs(attempt: Int): Long? =
    if (attempt in AUDIO_AUTO_RETRY_DELAYS_MS.indices) AUDIO_AUTO_RETRY_DELAYS_MS[attempt] else null

internal fun isRetryableAudioHttpStatus(httpStatus: Int?): Boolean =
    httpStatus == null || httpStatus == 408 || httpStatus == 429 || httpStatus >= 500

internal fun isPrematureAudioCompletion(
    currentPositionMs: Long,
    durationMs: Long,
    isHttpStream: Boolean
): Boolean {
    if (!isHttpStream || durationMs <= 30_000L) return false
    return currentPositionMs > 1_000L &&
        currentPositionMs < (durationMs * 0.85).toLong() &&
        (durationMs - currentPositionMs) > 30_000L
}
