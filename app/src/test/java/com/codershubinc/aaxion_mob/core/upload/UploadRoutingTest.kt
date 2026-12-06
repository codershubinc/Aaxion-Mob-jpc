package com.codershubinc.aaxion_mob.core.upload

import android.net.Uri
import com.codershubinc.aaxion_mob.core.data.UploadStepResult
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.CountingRequestBody
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.upload.UploadStatus
import com.codershubinc.aaxion_mob.core.upload.UploadTask
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadRoutingTest {

    private fun isLocalTestHost(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true) || host == "127.0.0.1") return true
        if (host.startsWith("192.168.")) return true
        if (host.startsWith("10.")) return true
        if (host.startsWith("172.")) {
            val parts = host.split(".")
            if (parts.size >= 2) {
                val second = parts[1].toIntOrNull()
                if (second != null && second in 16..31) return true
            }
        }
        return false
    }

    @Test
    fun testLocalIpVsTunnelDetection() {
        assertTrue(isLocalTestHost("192.168.1.50"))
        assertTrue(isLocalTestHost("127.0.0.1"))
        assertTrue(isLocalTestHost("localhost"))
        assertTrue(isLocalTestHost("10.0.2.2"))
        assertTrue(isLocalTestHost("172.20.10.4"))

        assertFalse(isLocalTestHost("aaxion-tunnel.trycloudflare.com"))
        assertFalse(isLocalTestHost("myserver.ngrok.io"))
        assertFalse(isLocalTestHost("cloud.example.org"))
        assertFalse(isLocalTestHost("8.8.8.8"))
    }

    @Test
    fun testUploadTaskProgressAndFormatting() {
        val task = UploadTask(
            name = "video.mp4",
            uri = null,
            sizeBytes = 100 * 1024 * 1024L, // 100 MB
            targetDir = "/home/user/Movies",
            serverUri = "http://192.168.1.50:8080",
            token = "token_abc",
            status = UploadStatus.UPLOADING,
            bytesUploaded = 50 * 1024 * 1024L, // 50 MB (50%)
            speedBytesPerSec = 2 * 1024 * 1024L // 2 MB/s
        )

        assertEquals(0.5f, task.progress, 0.001f)
        assertEquals(50, task.progressPercent)
        assertEquals("2.00 MB/s", task.formattedSpeed)
        assertEquals("100.0 MB", task.formattedSize)
        assertEquals("50.0 MB", task.formattedUploaded)
    }

    @Test
    fun testUploadEndpointsMatchSpecification() {
        assertEquals("/api/v1/files/directory/create", ApiEndpoints.FILES.CREATE_DIR)
        assertEquals("/api/v1/files/upload", ApiEndpoints.FILES.UPLOAD)
        assertEquals("/api/v1/files/upload/chunk/start", ApiEndpoints.CHUNKS.START)
        assertEquals("/api/v1/files/upload/chunk", ApiEndpoints.CHUNKS.UPLOAD)
        assertEquals("/api/v1/files/upload/chunk/complete", ApiEndpoints.CHUNKS.COMPLETE)
    }

    @Test
    fun testTargetDirMatchingForRefresh() {
        fun shouldRefresh(currentDir: String, uploadDir: String): Boolean {
            val cur = currentDir.trimEnd('/')
            val target = uploadDir.trimEnd('/')
            return cur.equals(target, ignoreCase = true)
        }

        assertTrue(shouldRefresh("/home/user/Movies", "/home/user/Movies"))
        assertTrue(shouldRefresh("/home/user/Movies/", "/home/user/Movies"))
        assertTrue(shouldRefresh("/home/user/Movies", "/home/user/Movies/"))
        assertTrue(shouldRefresh("/", "/"))
        assertTrue(shouldRefresh("", "/"))
        assertTrue(shouldRefresh("/", ""))
        assertFalse(shouldRefresh("/home/user/Movies", "/home/user/Downloads"))
    }

    @Test
    fun testUploadClientExtendedTimeouts() {
        val uploadClient = Fetcher.getInstance().getUploadClient()
        assertEquals(30_000, uploadClient.connectTimeoutMillis)
        assertEquals(300_000, uploadClient.writeTimeoutMillis) // 5 minutes
        assertEquals(300_000, uploadClient.readTimeoutMillis)  // 5 minutes
        assertEquals(0, uploadClient.callTimeoutMillis)        // 0 = no call timeout

        val standardClient = Fetcher.getInstance().getClient()
        assertEquals(15_000, standardClient.connectTimeoutMillis)
        assertEquals(30_000, standardClient.writeTimeoutMillis)
        assertEquals(30_000, standardClient.readTimeoutMillis)
    }

    @Test
    fun testCountingRequestBodyWithKnownAndUnknownSizes() {
        val testData = "Hello Aaxion Hub!".toByteArray()
        val rawBody = testData.toRequestBody(null)

        // 1. With known size
        var reportedTotal = -1L
        val countingBody = CountingRequestBody(
            delegate = rawBody,
            onProgress = { _, total, _ -> reportedTotal = total }
        )
        val sink = okio.Buffer()
        countingBody.writeTo(sink)
        assertEquals(testData.size.toLong(), reportedTotal)

        // 2. With unknown (-1L) delegate size but fallback supplied
        val streamingBody = object : okhttp3.RequestBody() {
            override fun contentType() = null
            override fun contentLength() = -1L
            override fun writeTo(sink: okio.BufferedSink) { sink.write(testData) }
        }
        var streamReportedTotal = -1L
        val countingStreamingBody = CountingRequestBody(
            delegate = streamingBody,
            onProgress = { _, total, _ -> streamReportedTotal = total },
            knownTotalBytes = testData.size.toLong()
        )
        val streamSink = okio.Buffer()
        countingStreamingBody.writeTo(streamSink)
        assertEquals(testData.size.toLong(), streamReportedTotal)
    }

    @Test
    fun testTokenRefreshConditionRestrictedToUnauthorizedOnly() {
        fun shouldRefreshTokenOnFailure(httpCode: Int?): Boolean {
            return httpCode == 401 || httpCode == 403
        }

        assertTrue(shouldRefreshTokenOnFailure(401))
        assertTrue(shouldRefreshTokenOnFailure(403))
        assertFalse(shouldRefreshTokenOnFailure(null)) // Network/Socket timeout
        assertFalse(shouldRefreshTokenOnFailure(400))
        assertFalse(shouldRefreshTokenOnFailure(404))
        assertFalse(shouldRefreshTokenOnFailure(500))
        assertFalse(shouldRefreshTokenOnFailure(502))
        assertFalse(shouldRefreshTokenOnFailure(507)) // Insufficient storage
    }

    @Test
    fun testUploadStepResultVariants() {
        val success: UploadStepResult = UploadStepResult.Success
        assertTrue(success is UploadStepResult.Success)

        val failureWithCode = UploadStepResult.Failure(401, "Unauthorized")
        assertEquals(401, failureWithCode.httpCode)
        assertEquals("Unauthorized", failureWithCode.message)

        val failureWithoutCode = UploadStepResult.Failure(null, "Socket timeout")
        assertEquals(null, failureWithoutCode.httpCode)
        assertEquals("Socket timeout", failureWithoutCode.message)
    }
}

