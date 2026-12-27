package com.codershubinc.aaxion_mob.feature.music.player

import android.media.MediaDataSource
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

sealed class RangeWarmResult {
    data class Ready(val totalSize: Long) : RangeWarmResult()
    data class HttpError(val code: Int, val detail: String) : RangeWarmResult()
    data class Failure(val detail: String) : RangeWarmResult()
}

internal data class ContentRangeHeader(
    val start: Long?,
    val end: Long?,
    val totalSize: Long?
)

/**
 * Thread-safe OkHttp byte-range chunk fetcher with bounded in-memory LRU caching,
 * single-flight deduplication per chunk, async lookahead prefetching, and immediate
 * call cancellation on close.
 *
 * Pure JVM (no Android framework calls) so it can be unit tested directly against MockWebServer/HttpServer.
 */
internal class RangeByteCacheFetcher(
    private val streamUrl: String,
    private val authToken: String,
    private val httpClient: OkHttpClient = HttpClientFactory.apiClient,
    knownFileSize: Long = -1L,
    val chunkSizeBytes: Int = DEFAULT_CHUNK_SIZE,
    private val maxCachedChunks: Int = DEFAULT_MAX_CACHED_CHUNKS,
    private val onNetworkWaitChanged: ((Boolean) -> Unit)? = null,
    private val onBufferProgressChanged: (() -> Unit)? = null,
    private val endpointResolver: (() -> Pair<String, String>)? = null,
    private val retryDelaysMs: LongArray = DEFAULT_CHUNK_RETRY_DELAYS_MS
) : Closeable {

    private sealed class ChunkFetchOutcome {
        data class Data(val bytes: ByteArray) : ChunkFetchOutcome()
        data object EndOfStream : ChunkFetchOutcome()
        data class Error(val httpCode: Int?, val message: String) : ChunkFetchOutcome()
    }

    private val cacheLock = Any()
    private val lruChunks = object : LinkedHashMap<Long, ByteArray>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean {
            return size > maxCachedChunks
        }
    }

    private val inFlight = ConcurrentHashMap<Long, CompletableFuture<ChunkFetchOutcome>>()
    private val activeCalls = Collections.synchronizedSet(mutableSetOf<Call>())
    private val activeNetworkWaiters = AtomicInteger(0)
    private val activePrefetchWorkers = AtomicInteger(0)
    private val prefetchAnchorChunk = AtomicLong(0L)
    private val prefetchCursorChunk = AtomicLong(1L)
    private val prefetchHorizonChunk = AtomicLong(-1L)

    @Volatile
    private var resolvedTotalSize: Long = if (knownFileSize > 0L) knownFileSize else -1L

    @Volatile
    private var trackDurationMs: Long = 0L

    @Volatile
    private var lastReadPositionBytes: Long = 0L

    @Volatile
    private var closed: Boolean = false

    @Volatile
    var lastErrorStatus: Int? = null
        private set

    @Volatile
    var lastErrorMessage: String? = null
        private set

    fun knownTotalSize(): Long = resolvedTotalSize

    fun setDurationMs(durationMs: Long) {
        if (durationMs <= 0L || closed) return
        trackDurationMs = durationMs
        scheduleLookaheadIfNeeded(prefetchAnchorChunk.get())
    }

    fun bufferedFraction(currentPosMs: Long, durationMs: Long): Float {
        if (closed) return 0f
        val total = resolvedTotalSize
        if (total <= 0L) return 0f

        val effectiveDur = if (durationMs > 0L) durationMs else trackDurationMs
        val playbackByte = if (effectiveDur > 0L) {
            ((currentPosMs.coerceAtLeast(0L).toDouble() / effectiveDur.toDouble()) * total.toDouble())
                .toLong()
                .coerceIn(0L, total)
        } else {
            lastReadPositionBytes.coerceIn(0L, total)
        }

        val startChunk = (playbackByte / chunkSizeBytes.toLong()).coerceAtLeast(0L)
        var contiguousEndByte = startChunk * chunkSizeBytes.toLong()
        synchronized(cacheLock) {
            var idx = startChunk
            while (true) {
                val bytes = lruChunks[idx] ?: break
                contiguousEndByte = (idx * chunkSizeBytes.toLong()) + bytes.size.toLong()
                if (contiguousEndByte >= total) {
                    contiguousEndByte = total
                    break
                }
                idx++
            }
        }
        return (contiguousEndByte.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Pre-fetches chunk 0 (`bytes=0-(chunkSize-1)`) so container headers and total file size are
     * already in RAM before `MediaPlayer.prepareAsync()` starts scanning frames.
     */
    fun warmInitialChunk(): RangeWarmResult {
        if (closed) return RangeWarmResult.Failure("Source already closed")
        val outcome = getOrFetchChunk(0L, scheduleLookahead = true)
        return when (outcome) {
            is ChunkFetchOutcome.Data -> RangeWarmResult.Ready(resolvedTotalSize)
            is ChunkFetchOutcome.EndOfStream -> RangeWarmResult.Ready(resolvedTotalSize.coerceAtLeast(0L))
            is ChunkFetchOutcome.Error -> {
                if (outcome.httpCode != null) {
                    RangeWarmResult.HttpError(outcome.httpCode, outcome.message)
                } else {
                    RangeWarmResult.Failure(outcome.message)
                }
            }
        }
    }

    fun getSize(): Long {
        if (closed) return -1L
        val current = resolvedTotalSize
        if (current > 0L) return current
        warmInitialChunk()
        return resolvedTotalSize
    }

    fun readBytesAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (closed) return -1
        if (position < 0L || offset < 0 || size < 0 || offset + size > buffer.size) {
            throw IllegalArgumentException("Invalid readAt bounds: pos=$position offset=$offset size=$size")
        }
        if (size == 0) return 0

        val total = getSize()
        if (total == 0L || (total > 0L && position >= total)) {
            return -1
        }

        val chunkIdx = position / chunkSizeBytes.toLong()
        val inChunkOffset = (position % chunkSizeBytes.toLong()).toInt()
        lastReadPositionBytes = position

        val cachedHit = getCachedChunk(chunkIdx)
        val chunkBytes = if (cachedHit != null) {
            if (inChunkOffset >= cachedHit.size) return -1
            scheduleLookaheadIfNeeded(chunkIdx)
            cachedHit
        } else {
            val outcome = fetchWithWaitNotification(chunkIdx)
            when (outcome) {
                is ChunkFetchOutcome.Data -> {
                    scheduleLookaheadIfNeeded(chunkIdx)
                    outcome.bytes
                }
                is ChunkFetchOutcome.EndOfStream -> return -1
                is ChunkFetchOutcome.Error -> throw IOException(outcome.message)
            }
        }

        if (inChunkOffset >= chunkBytes.size) return -1
        val available = chunkBytes.size - inChunkOffset
        val count = minOf(size, available)
        System.arraycopy(chunkBytes, inChunkOffset, buffer, offset, count)
        return count
    }

    private fun fetchWithWaitNotification(chunkIdx: Long): ChunkFetchOutcome {
        val waitersBefore = activeNetworkWaiters.incrementAndGet()
        if (waitersBefore == 1) {
            onNetworkWaitChanged?.invoke(true)
        }
        return try {
            getOrFetchChunk(chunkIdx, scheduleLookahead = false)
        } finally {
            val waitersAfter = activeNetworkWaiters.decrementAndGet()
            if (waitersAfter <= 0) {
                onNetworkWaitChanged?.invoke(false)
            }
        }
    }

    private fun getCachedChunk(chunkIdx: Long): ByteArray? = synchronized(cacheLock) {
        lruChunks[chunkIdx]
    }

    private fun putCachedChunk(chunkIdx: Long, data: ByteArray) {
        if (closed) return
        synchronized(cacheLock) {
            lruChunks[chunkIdx] = data
        }
    }

    private fun computeTargetLastChunkIdx(fromChunkIdx: Long): Long {
        val total = resolvedTotalSize
        if (total <= 0L) return fromChunkIdx + 1L
        val lastPossibleChunk = ((total - 1L) / chunkSizeBytes.toLong()).coerceAtLeast(0L)
        val maxSafeSpan = (maxCachedChunks - 4).coerceAtLeast(4).toLong()
        val durMs = trackDurationMs

        val desiredSpanChunks = when {
            durMs in 1L..SHORT_TRACK_FULL_BUFFER_MS -> lastPossibleChunk - fromChunkIdx
            durMs > SHORT_TRACK_FULL_BUFFER_MS -> {
                val bytesPerMs = total.toDouble() / durMs.toDouble()
                val minAheadBytes = (bytesPerMs * MIN_AHEAD_BUFFER_MS.toDouble()).toLong()
                val ratioAheadBytes = (total.toDouble() * TARGET_TRACK_PREFETCH_RATIO).toLong()
                val targetBytes = maxOf(minAheadBytes, ratioAheadBytes)
                ((targetBytes + chunkSizeBytes - 1L) / chunkSizeBytes.toLong()).coerceAtLeast(8L)
            }
            total <= UNKNOWN_DURATION_FULL_BUFFER_MAX_BYTES -> lastPossibleChunk - fromChunkIdx
            else -> DEFAULT_UNKNOWN_DURATION_LOOKAHEAD_CHUNKS
        }

        val boundedSpan = desiredSpanChunks.coerceIn(1L, maxSafeSpan)
        return minOf(lastPossibleChunk, fromChunkIdx + boundedSpan)
    }

    private fun scheduleLookaheadIfNeeded(currentChunkIdx: Long) {
        if (closed) return
        val total = resolvedTotalSize
        if (total == 0L) return

        val targetLast = computeTargetLastChunkIdx(currentChunkIdx)
        val prevAnchor = prefetchAnchorChunk.getAndSet(currentChunkIdx)
        prefetchHorizonChunk.set(targetLast)

        // Reset cursor if seeked outside previous window or backward
        if (currentChunkIdx < prevAnchor || currentChunkIdx > prefetchCursorChunk.get()) {
            prefetchCursorChunk.set(currentChunkIdx + 1L)
        } else if (prefetchCursorChunk.get() <= currentChunkIdx) {
            prefetchCursorChunk.set(currentChunkIdx + 1L)
        }

        val neededWorkers = minOf(PREFETCH_CONCURRENCY, (targetLast - currentChunkIdx).coerceAtLeast(0L).toInt())
        while (activePrefetchWorkers.get() < neededWorkers && !closed) {
            if (activePrefetchWorkers.incrementAndGet() > PREFETCH_CONCURRENCY) {
                activePrefetchWorkers.decrementAndGet()
                break
            }
            prefetchExecutor.execute {
                try {
                    runPrefetchWorkerLoop()
                } finally {
                    activePrefetchWorkers.decrementAndGet()
                }
            }
        }
    }

    private fun runPrefetchWorkerLoop() {
        while (!closed) {
            val horizon = prefetchHorizonChunk.get()
            val nextIdx = prefetchCursorChunk.getAndIncrement()
            if (nextIdx > horizon) {
                // Keep cursor clamped just beyond horizon so newly expanded horizon can resume cleanly
                prefetchCursorChunk.compareAndSet(nextIdx + 1L, horizon + 1L)
                return
            }
            val nextStart = nextIdx * chunkSizeBytes.toLong()
            val total = resolvedTotalSize
            if (total > 0L && nextStart >= total) return
            if (getCachedChunk(nextIdx) != null) continue

            val outcome = getOrFetchChunk(nextIdx, scheduleLookahead = false)
            if (outcome is ChunkFetchOutcome.Data) {
                onBufferProgressChanged?.invoke()
            } else if (outcome is ChunkFetchOutcome.Error) {
                // Pause aggressive prefetch on terminal HTTP/network failures
                return
            }
        }
    }

    private fun getOrFetchChunk(chunkIdx: Long, scheduleLookahead: Boolean): ChunkFetchOutcome {
        if (closed) return ChunkFetchOutcome.EndOfStream
        getCachedChunk(chunkIdx)?.let { cached ->
            if (scheduleLookahead) scheduleLookaheadIfNeeded(chunkIdx)
            return ChunkFetchOutcome.Data(cached)
        }

        val chunkStart = chunkIdx * chunkSizeBytes.toLong()
        val knownTotal = resolvedTotalSize
        if (knownTotal == 0L || (knownTotal > 0L && chunkStart >= knownTotal)) {
            return ChunkFetchOutcome.EndOfStream
        }

        var isOwner = false
        val future = inFlight.computeIfAbsent(chunkIdx) {
            isOwner = true
            CompletableFuture()
        }

        if (!isOwner) {
            return runCatching { future.get() }.getOrElse { ChunkFetchOutcome.EndOfStream }
        }

        val outcome = try {
            executeChunkFetch(chunkIdx, chunkStart)
        } finally {
            inFlight.remove(chunkIdx, future)
        }

        if (outcome is ChunkFetchOutcome.Data) {
            putCachedChunk(chunkIdx, outcome.bytes)
            if (scheduleLookahead) {
                scheduleLookaheadIfNeeded(chunkIdx)
            }
        } else if (outcome is ChunkFetchOutcome.Error) {
            lastErrorStatus = outcome.httpCode
            lastErrorMessage = outcome.message
        }
        future.complete(outcome)
        return outcome
    }

    private fun executeChunkFetch(chunkIdx: Long, chunkStart: Long): ChunkFetchOutcome {
        if (closed) return ChunkFetchOutcome.EndOfStream
        val knownTotal = resolvedTotalSize
        val targetChunkSize = if (knownTotal > 0L) {
            minOf(chunkSizeBytes.toLong(), knownTotal - chunkStart).toInt()
        } else {
            chunkSizeBytes
        }
        if (targetChunkSize <= 0) return ChunkFetchOutcome.EndOfStream

        val out = ByteArrayOutputStream(targetChunkSize)
        var cursor = chunkStart
        var ioRetries = 0

        while (!closed && out.size() < targetChunkSize) {
            val remainingNeeded = targetChunkSize - out.size()
            val reqEnd = cursor + remainingNeeded - 1L
            val (activeUrl, activeToken) = endpointResolver?.invoke() ?: (streamUrl to authToken)

            val reqBuilder = Request.Builder()
                .url(activeUrl)
                .get()
                .header("Range", "bytes=$cursor-$reqEnd")
            if (activeToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $activeToken")
            }

            val call = httpClient.newCall(reqBuilder.build())
            activeCalls.add(call)
            var shouldRetryIo = false
            try {
                call.execute().use { resp ->
                    when (resp.code) {
                        206 -> {
                            val cr = parseContentRange(resp.header("Content-Range"))
                            if (cr?.totalSize != null && cr.totalSize > 0L) {
                                resolvedTotalSize = cr.totalSize
                            }
                            val bodyBytes = resp.body?.bytes() ?: ByteArray(0)
                            if (bodyBytes.isEmpty()) {
                                return@use
                            }
                            val copyLen = minOf(bodyBytes.size, remainingNeeded)
                            out.write(bodyBytes, 0, copyLen)
                            cursor += copyLen

                            val knownSizeNow = resolvedTotalSize
                            if (knownSizeNow > 0L && cursor >= knownSizeNow) {
                                return ChunkFetchOutcome.Data(out.toByteArray())
                            }
                        }
                        200 -> {
                            val contentLen = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                            if (contentLen > 0L) {
                                resolvedTotalSize = contentLen
                            }
                            val consumed = readFromFullStreamFallback(resp, cursor, remainingNeeded)
                            out.write(consumed)
                            return if (out.size() == 0) {
                                ChunkFetchOutcome.EndOfStream
                            } else {
                                ChunkFetchOutcome.Data(out.toByteArray())
                            }
                        }
                        416 -> {
                            val cr = parseContentRange(resp.header("Content-Range"))
                            if (cr?.totalSize != null && cr.totalSize >= 0L) {
                                resolvedTotalSize = cr.totalSize
                            }
                            return if (out.size() > 0) {
                                ChunkFetchOutcome.Data(out.toByteArray())
                            } else {
                                ChunkFetchOutcome.EndOfStream
                            }
                        }
                        else -> {
                            val snippet = runCatching { resp.body?.string()?.replace('\n', ' ')?.trim()?.take(120) }.getOrNull()
                            val msg = "HTTP ${resp.code}${snippet?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""}"
                            Log.w(TAG, "Chunk $chunkIdx fetch failed: $msg")
                            return ChunkFetchOutcome.Error(resp.code, msg)
                        }
                    }
                }
            } catch (e: IOException) {
                if (closed || call.isCanceled()) {
                    return ChunkFetchOutcome.EndOfStream
                }
                if (ioRetries < retryDelaysMs.size) {
                    val delayMs = retryDelaysMs[ioRetries++]
                    Log.w(TAG, "Chunk $chunkIdx I/O error (${e.message}), retrying in ${delayMs}ms ($ioRetries/${retryDelaysMs.size})")
                    if (delayMs > 0L) {
                        try {
                            Thread.sleep(delayMs)
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            return ChunkFetchOutcome.EndOfStream
                        }
                    }
                    if (closed) return ChunkFetchOutcome.EndOfStream
                    shouldRetryIo = true
                } else {
                    val msg = e.message ?: "Network I/O error"
                    Log.w(TAG, "Chunk $chunkIdx I/O exception: $msg")
                    return ChunkFetchOutcome.Error(null, msg)
                }
            } catch (e: Exception) {
                if (closed) return ChunkFetchOutcome.EndOfStream
                return ChunkFetchOutcome.Error(null, e.message ?: e.javaClass.simpleName)
            } finally {
                activeCalls.remove(call)
            }

            if (shouldRetryIo) continue
            if (out.size() == 0) break
            // Re-clamp loop termination if authoritative totalSize shrank below initial target
            val updatedTotal = resolvedTotalSize
            if (updatedTotal > 0L && cursor >= updatedTotal) break
        }

        val resultBytes = out.toByteArray()
        return if (resultBytes.isEmpty()) ChunkFetchOutcome.EndOfStream else ChunkFetchOutcome.Data(resultBytes)
    }

    /**
     * Defensive fallback when an upstream proxy strips `Range` and responds HTTP 200.
     * Skips cleanly to [cursor], caches intermediate chunks up to the target window, and closes early.
     */
    private fun readFromFullStreamFallback(
        resp: Response,
        cursor: Long,
        countNeeded: Int
    ): ByteArray {
        val stream = resp.body?.byteStream() ?: return ByteArray(0)
        val scratch = ByteArray(16 * 1024)
        var pos = 0L
        val targetOut = ByteArrayOutputStream(countNeeded)
        val targetEnd = cursor + countNeeded

        while (!closed && pos < targetEnd) {
            val read = stream.read(scratch)
            if (read <= 0) break
            val blockEnd = pos + read
            if (blockEnd > cursor) {
                val copyStart = maxOf(0, (cursor - pos).toInt())
                val copyEnd = minOf(read, (targetEnd - pos).toInt())
                if (copyEnd > copyStart) {
                    targetOut.write(scratch, copyStart, copyEnd - copyStart)
                }
            }
            pos = blockEnd
        }
        return targetOut.toByteArray()
    }

    override fun close() {
        if (closed) return
        closed = true
        synchronized(activeCalls) {
            activeCalls.forEach { runCatching { it.cancel() } }
            activeCalls.clear()
        }
        inFlight.values.forEach { future ->
            runCatching { future.complete(ChunkFetchOutcome.EndOfStream) }
        }
        inFlight.clear()
        synchronized(cacheLock) {
            lruChunks.clear()
        }
        if (activeNetworkWaiters.getAndSet(0) > 0) {
            onNetworkWaitChanged?.invoke(false)
        }
    }

    companion object {
        private const val TAG = "RangeByteCacheFetcher"
        const val DEFAULT_CHUNK_SIZE = 128 * 1024 // 128 KB fast startup chunk
        const val DEFAULT_MAX_CACHED_CHUNKS = 512 // ~64 MB bounded RAM LRU
        const val SHORT_TRACK_FULL_BUFFER_MS = 8 * 60_000L // < 8 min -> buffer 100%
        const val MIN_AHEAD_BUFFER_MS = 6 * 60_000L        // >= 8 min -> keep >= 6 min ahead
        const val TARGET_TRACK_PREFETCH_RATIO = 0.85       // or up to 85% of track within RAM cap
        const val UNKNOWN_DURATION_FULL_BUFFER_MAX_BYTES = 32L * 1024L * 1024L
        const val DEFAULT_UNKNOWN_DURATION_LOOKAHEAD_CHUNKS = 64L
        const val PREFETCH_CONCURRENCY = 4
        val DEFAULT_CHUNK_RETRY_DELAYS_MS = longArrayOf(400L, 1200L)

        private val CONTENT_RANGE_REGEX = Regex("""bytes\s+(?:(\d+)-(\d+)|\*)/(\d+|\*)""", RegexOption.IGNORE_CASE)

        private val prefetchExecutor = Executors.newFixedThreadPool(PREFETCH_CONCURRENCY) { runnable ->
            Thread(runnable, "aaxion-audio-prefetch").apply { isDaemon = true }
        }

        internal fun parseContentRange(header: String?): ContentRangeHeader? {
            val raw = header?.trim() ?: return null
            val match = CONTENT_RANGE_REGEX.find(raw) ?: return null
            val start = match.groupValues[1].toLongOrNull()
            val end = match.groupValues[2].toLongOrNull()
            val total = match.groupValues[3].toLongOrNull()
            return ContentRangeHeader(start = start, end = end, totalSize = total)
        }
    }
}

/**
 * Android [MediaDataSource] streaming audio over pooled OkHttp byte-range requests
 * instead of MediaPlayer's legacy unbuffered `MediaHTTPConnection`.
 */
internal class RangeHttpMediaDataSource(
    streamUrl: String,
    authToken: String,
    knownFileSize: Long = -1L,
    onBufferingChanged: ((Boolean) -> Unit)? = null,
    onBufferProgressChanged: (() -> Unit)? = null,
    endpointResolver: (() -> Pair<String, String>)? = null
) : MediaDataSource() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var delayedBufferingRunnable: Runnable? = null

    private val fetcher = RangeByteCacheFetcher(
        streamUrl = streamUrl,
        authToken = authToken,
        httpClient = HttpClientFactory.apiClient,
        knownFileSize = knownFileSize,
        onNetworkWaitChanged = onBufferingChanged?.let { cb ->
            { waiting -> dispatchBufferingWait(waiting, cb) }
        },
        onBufferProgressChanged = onBufferProgressChanged,
        endpointResolver = endpointResolver
    )

    val lastErrorStatus: Int?
        get() = fetcher.lastErrorStatus

    val lastErrorMessage: String?
        get() = fetcher.lastErrorMessage

    fun knownTotalSize(): Long = fetcher.knownTotalSize()

    fun setDurationMs(durationMs: Long) = fetcher.setDurationMs(durationMs)

    fun bufferedFraction(currentPosMs: Long, durationMs: Long): Float =
        fetcher.bufferedFraction(currentPosMs, durationMs)

    fun warmInitialChunk(): RangeWarmResult = fetcher.warmInitialChunk()

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int =
        fetcher.readBytesAt(position, buffer, offset, size)

    override fun getSize(): Long = fetcher.getSize()

    override fun close() {
        delayedBufferingRunnable?.let { mainHandler.removeCallbacks(it) }
        delayedBufferingRunnable = null
        fetcher.close()
    }

    private fun dispatchBufferingWait(waiting: Boolean, cb: (Boolean) -> Unit) {
        delayedBufferingRunnable?.let { mainHandler.removeCallbacks(it) }
        if (waiting) {
            // Only show mid-track spinner if a chunk fetch stalls beyond 180ms
            val runnable = Runnable { cb(true) }
            delayedBufferingRunnable = runnable
            mainHandler.postDelayed(runnable, 180L)
        } else {
            delayedBufferingRunnable = null
            mainHandler.post { cb(false) }
        }
    }
}
