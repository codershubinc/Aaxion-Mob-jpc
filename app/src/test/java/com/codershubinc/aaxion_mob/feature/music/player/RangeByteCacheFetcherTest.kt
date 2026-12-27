package com.codershubinc.aaxion_mob.feature.music.player

import com.sun.net.httpserver.HttpServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class RangeByteCacheFetcherTest {

    private var server: HttpServer? = null

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
    }

    @Test
    fun parsesContentRangeHeadersCorrectly() {
        val full = RangeByteCacheFetcher.parseContentRange("bytes 0-131071/4857600")
        assertNotNull(full)
        assertEquals(0L, full!!.start)
        assertEquals(131071L, full.end)
        assertEquals(4857600L, full.totalSize)

        val star = RangeByteCacheFetcher.parseContentRange("bytes */1024")
        assertNotNull(star)
        assertNull(star!!.start)
        assertEquals(1024L, star.totalSize)

        assertNull(RangeByteCacheFetcher.parseContentRange(null))
        assertNull(RangeByteCacheFetcher.parseContentRange("invalid"))
    }

    @Test
    fun streamsSmallBoundedChunksReassemblesSmallerServerCapsAndCachesInLru() {
        // 400 KB deterministic synthetic track
        val totalSize = 400 * 1024
        val payload = ByteArray(totalSize) { idx -> (idx % 251).toByte() }
        val serverChunkCap = 48 * 1024 // Smaller than client 64 KB chunk to test slice loop too
        val clientChunkSize = 64 * 1024

        val requestedRanges = CopyOnWriteArrayList<String>()
        val authHeaders = CopyOnWriteArrayList<String>()

        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/v1/music/stream") { exchange ->
                authHeaders.add(exchange.requestHeaders.getFirst("Authorization").orEmpty())
                val range = exchange.requestHeaders.getFirst("Range").orEmpty()
                requestedRanges.add(range)

                val match = Regex("""bytes=(\d+)-(\d*)""").find(range)
                if (match == null) {
                    exchange.sendResponseHeaders(400, -1)
                    exchange.close()
                    return@createContext
                }
                val start = match.groupValues[1].toInt()
                val reqEnd = match.groupValues[2].toIntOrNull() ?: (start + serverChunkCap - 1)
                val end = minOf(reqEnd, start + serverChunkCap - 1, totalSize - 1)
                if (start >= totalSize) {
                    exchange.responseHeaders.add("Content-Range", "bytes */$totalSize")
                    exchange.sendResponseHeaders(416, -1)
                    exchange.close()
                    return@createContext
                }
                val slice = payload.copyOfRange(start, end + 1)
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("Content-Range", "bytes $start-$end/$totalSize")
                exchange.responseHeaders.add("Content-Type", "audio/mpeg")
                exchange.sendResponseHeaders(206, slice.size.toLong())
                exchange.responseBody.use { it.write(slice) }
            }
            start()
        }
        server = httpServer
        val url = "http://127.0.0.1:${httpServer.address.port}/api/v1/music/stream?id=7"

        val fetcher = RangeByteCacheFetcher(
            streamUrl = url,
            authToken = "tok-abc",
            httpClient = OkHttpClient(),
            knownFileSize = -1L,
            chunkSizeBytes = clientChunkSize,
            maxCachedChunks = 8
        )

        fetcher.use { src ->
            val warm = src.warmInitialChunk()
            assertTrue(warm is RangeWarmResult.Ready)
            assertEquals(totalSize.toLong(), (warm as RangeWarmResult.Ready).totalSize)
            assertEquals(totalSize.toLong(), src.getSize())

            // Wait briefly for optional async lookahead of chunk 1
            Thread.sleep(80)

            // Every request must contain a strict Range header & Bearer auth (never whole-file un-ranged)
            assertTrue(requestedRanges.all { it.startsWith("bytes=") })
            assertTrue(authHeaders.all { it == "Bearer tok-abc" })

            // Read start, middle, and tail slices cleanly
            val bufHead = ByteArray(1024)
            val n1 = src.readBytesAt(0L, bufHead, 0, bufHead.size)
            assertEquals(1024, n1)
            assertArrayEquals(payload.copyOfRange(0, 1024), bufHead)

            // Tail read (simulating MediaExtractor ID3v1 / seek table probe)
            val tailPos = (totalSize - 512).toLong()
            val bufTail = ByteArray(512)
            val nTail = src.readBytesAt(tailPos, bufTail, 0, bufTail.size)
            assertEquals(512, nTail)
            assertArrayEquals(payload.copyOfRange(tailPos.toInt(), totalSize), bufTail)

            // Reading again at offset 0 should hit Chunk 0 in LRU RAM with zero extra requests
            val countBeforeReRead = requestedRanges.size
            val bufHead2 = ByteArray(2048)
            val n2 = src.readBytesAt(0L, bufHead2, 0, bufHead2.size)
            assertEquals(2048, n2)
            assertArrayEquals(payload.copyOfRange(0, 2048), bufHead2)
            assertEquals(countBeforeReRead, requestedRanges.size)

            // Read beyond EOF returns -1
            assertEquals(-1, src.readBytesAt(totalSize.toLong(), ByteArray(16), 0, 16))
        }
    }

    @Test
    fun reportsHttpUnauthorizedAndNotFoundDuringWarm() {
        val statusCode = AtomicInteger(401)
        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/v1/music/stream") { exchange ->
                val msg = if (statusCode.get() == 401) "Unauthorized" else "Track not found"
                val bytes = msg.toByteArray()
                exchange.sendResponseHeaders(statusCode.get(), bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }
        server = httpServer
        val url = "http://127.0.0.1:${httpServer.address.port}/api/v1/music/stream?id=99"

        RangeByteCacheFetcher(url, "bad", OkHttpClient()).use { src401 ->
            val r401 = src401.warmInitialChunk()
            assertTrue(r401 is RangeWarmResult.HttpError)
            assertEquals(401, (r401 as RangeWarmResult.HttpError).code)
        }

        statusCode.set(404)
        RangeByteCacheFetcher(url, "tok", OkHttpClient()).use { src404 ->
            val r404 = src404.warmInitialChunk()
            assertTrue(r404 is RangeWarmResult.HttpError)
            assertEquals(404, (r404 as RangeWarmResult.HttpError).code)
        }
    }

    @Test
    fun chunkFetcherRetriesTransientIoDropAndSwitchesEndpointViaResolver() {
        val totalSize = 128 * 1024
        val payload = ByteArray(totalSize) { idx -> (idx % 199).toByte() }

        val healthyServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/v1/music/stream") { exchange ->
                val slice = payload.copyOfRange(0, totalSize)
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("Content-Range", "bytes 0-${totalSize - 1}/$totalSize")
                exchange.sendResponseHeaders(206, slice.size.toLong())
                exchange.responseBody.use { it.write(slice) }
            }
            start()
        }
        server = healthyServer

        val healthyUrl = "http://127.0.0.1:${healthyServer.address.port}/api/v1/music/stream?id=10"
        val deadUrl = "http://127.0.0.1:1/api/v1/music/stream?id=10"
        val attempts = AtomicInteger(0)

        RangeByteCacheFetcher(
            streamUrl = deadUrl,
            authToken = "tok",
            httpClient = OkHttpClient(),
            endpointResolver = {
                if (attempts.getAndIncrement() == 0) deadUrl to "tok"
                else healthyUrl to "tok2"
            },
            retryDelaysMs = longArrayOf(10L)
        ).use { fetcher ->
            val warm = fetcher.warmInitialChunk()
            assertTrue(warm is RangeWarmResult.Ready)
            assertEquals(2, attempts.get())
            val out = ByteArray(1024)
            assertEquals(1024, fetcher.readBytesAt(0L, out, 0, out.size))
            assertArrayEquals(payload.copyOfRange(0, 1024), out)
        }
    }

    @Test
    fun prefetchesRemainingChunksConcurrentlyUpToFullShortTrackAndReportsBufferedFraction() {
        val totalSize = 512 * 1024 // 8 chunks of 64 KB
        val chunkSize = 64 * 1024
        val payload = ByteArray(totalSize) { idx -> (idx % 211).toByte() }
        val requestCount = AtomicInteger(0)

        val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/v1/music/stream") { exchange ->
                requestCount.incrementAndGet()
                val range = exchange.requestHeaders.getFirst("Range").orEmpty()
                val match = Regex("""bytes=(\d+)-(\d*)""").find(range)!!
                val start = match.groupValues[1].toInt()
                val end = minOf(match.groupValues[2].toInt(), totalSize - 1)
                val slice = payload.copyOfRange(start, end + 1)
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("Content-Range", "bytes $start-$end/$totalSize")
                exchange.sendResponseHeaders(206, slice.size.toLong())
                exchange.responseBody.use { it.write(slice) }
            }
            start()
        }
        server = httpServer
        val url = "http://127.0.0.1:${httpServer.address.port}/api/v1/music/stream?id=77"

        RangeByteCacheFetcher(
            streamUrl = url,
            authToken = "tok",
            httpClient = OkHttpClient(),
            chunkSizeBytes = chunkSize,
            maxCachedChunks = 32
        ).use { fetcher ->
            val warm = fetcher.warmInitialChunk()
            assertTrue(warm is RangeWarmResult.Ready)
            fetcher.setDurationMs(240_000L) // 4 min (< 8 min -> buffers 100%)

            repeat(40) {
                if (fetcher.bufferedFraction(0L, 240_000L) >= 0.999f) return@repeat
                Thread.sleep(25)
            }
            assertEquals(1.0f, fetcher.bufferedFraction(0L, 240_000L), 0.001f)
            assertTrue("Expected >= 8 chunk fetches, got ${requestCount.get()}", requestCount.get() >= 8)
        }
    }
}
