package com.codershubinc.aaxion_mob.core.data

import android.content.Context
import android.net.Uri
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.CountingRequestBody
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.upload.UploadTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.io.IOException

/**
 * Structured outcome of an upload operation step or network call.
 */
sealed class UploadStepResult {
    object Success : UploadStepResult()
    data class Failure(val httpCode: Int? = null, val message: String) : UploadStepResult()
}

/**
 * Network transfer repository responsible for raw HTTP execution of file uploads.
 * Dispatches between direct streaming multipart upload (for local subnets or unknown sizes)
 * and 3-step chunked uploads (for remote/tunnel endpoints with proxy limits).
 */
class UploadRepository(private val appContext: Context) {

    /**
     * Determines whether [uriStr] points to a private local subnet, loopback, or LAN IP.
     */
    fun isLocalServerUri(uriStr: String): Boolean = ServerEndpointNormalizer.isLocalServerUri(uriStr)

    /**
     * Routes upload execution based on connection type (local IP vs remote tunnel) and file size.
     */
    suspend fun uploadWithRouting(
        task: UploadTask,
        token: String,
        isCancelled: () -> Boolean,
        onProgress: (bytesUploaded: Long, speedBytesPerSec: Long) -> Unit,
        onSuccess: (effectiveSize: Long) -> Unit,
        onFailure: (httpCode: Int?, errorMessage: String) -> Unit
    ): UploadStepResult {
        val activeServer = ServerHandler.getServerUri(appContext, fallback = task.serverUri)
            .ifBlank { task.serverUri }
        val routedTask = if (activeServer != task.serverUri) task.copy(serverUri = activeServer) else task
        val isLocal = isLocalServerUri(routedTask.serverUri)
        return if (isLocal || routedTask.sizeBytes <= 0L) {
            uploadDirect(routedTask, token, isCancelled, onProgress, onSuccess, onFailure)
        } else {
            uploadChunked(routedTask, token, isCancelled, onProgress, onSuccess, onFailure)
        }
    }

    /**
     * Direct streaming multipart upload for local network IPs or unknown file sizes.
     * Uses [Fetcher.getInstance().getUploadClient()] with extended timeouts.
     */
    suspend fun uploadDirect(
        task: UploadTask,
        token: String,
        isCancelled: () -> Boolean,
        onProgress: (bytesUploaded: Long, speedBytesPerSec: Long) -> Unit,
        onSuccess: (effectiveSize: Long) -> Unit,
        onFailure: (httpCode: Int?, errorMessage: String) -> Unit
    ): UploadStepResult = withContext(Dispatchers.IO) {
        var bytesStreamed = 0L
        try {
            val contentResolver = appContext.contentResolver
            val targetUri = task.uri ?: throw IOException("URI is null for: ${task.name}")
            val inputStream = contentResolver.openInputStream(targetUri)
                ?: throw IOException("Cannot open input stream for: ${task.name}")

            val mimeType = contentResolver.getType(targetUri) ?: "application/octet-stream"

            val streamBody = object : RequestBody() {
                override fun contentType() = mimeType.toMediaTypeOrNull()

                override fun contentLength(): Long = if (task.sizeBytes > 0L) task.sizeBytes else -1L

                override fun writeTo(sink: BufferedSink) {
                    inputStream.use { input ->
                        input.source().use { source ->
                            sink.writeAll(source)
                        }
                    }
                }
            }

            val countingBody = CountingRequestBody(
                delegate = streamBody,
                onProgress = { bytesWritten, _, speedBytesPerSec ->
                    bytesStreamed = bytesWritten
                    onProgress(bytesWritten, speedBytesPerSec)
                },
                isCancelled = isCancelled,
                knownTotalBytes = task.sizeBytes
            )

            val multipartBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", task.name, countingBody)
                .build()

            val encodedDir = AaxionUrlBuilder.encodePath(task.targetDir)
            val uploadUrl = "${ApiEndpoints.url(task.serverUri, ApiEndpoints.FILES.UPLOAD)}?dir=$encodedDir"

            val request = Request.Builder()
                .url(uploadUrl)
                .header("Authorization", "Bearer $token")
                .post(multipartBody)
                .build()

            val client = Fetcher.getInstance().getUploadClient()
            client.newCall(request).execute().use { response ->
                if (isCancelled()) {
                    return@withContext UploadStepResult.Failure(null, "Upload cancelled by user")
                }

                if (response.isSuccessful || response.code in 200..201) {
                    val effectiveSize = if (task.sizeBytes > 0L) task.sizeBytes else bytesStreamed
                    onSuccess(effectiveSize)
                    UploadStepResult.Success
                } else {
                    val errMsg = ApiErrorFormatter.formatOkHttpError(
                        response = response,
                        fallbackAction = "upload",
                        fallbackMessage = response.message.ifBlank { "Upload failed" }
                    )
                    onFailure(response.code, errMsg)
                    UploadStepResult.Failure(response.code, errMsg)
                }
            }
        } catch (e: Exception) {
            val errMsg = if (isCancelled()) "Upload cancelled by user" else (e.localizedMessage ?: "Upload error")
            onFailure(null, errMsg)
            UploadStepResult.Failure(null, errMsg)
        }
    }

    suspend fun uploadChunked(
        task: UploadTask,
        token: String,
        isCancelled: () -> Boolean,
        onProgress: (bytesUploaded: Long, speedBytesPerSec: Long) -> Unit,
        onSuccess: (effectiveSize: Long) -> Unit,
        onFailure: (httpCode: Int?, errorMessage: String) -> Unit
    ): UploadStepResult = withContext(Dispatchers.IO) {
        val client = Fetcher.getInstance().getUploadClient()
        val chunkSize = 50 * 1024 * 1024L
        val encodedFilename = AaxionUrlBuilder.encodePath(task.name)

        try {

            val startUrl = "${ApiEndpoints.url(task.serverUri, ApiEndpoints.CHUNKS.START)}?filename=$encodedFilename"
            val startRequest = Request.Builder()
                .url(startUrl)
                .header("Authorization", "Bearer $token")
                .post(ByteArray(0).toRequestBody(null))
                .build()

            client.newCall(startRequest).execute().use { response ->
                if (!response.isSuccessful && response.code !in 200..201) {
                    val errMsg = ApiErrorFormatter.formatOkHttpError(
                        response = response,
                        fallbackAction = "upload",
                        fallbackMessage = "Could not start upload"
                    )
                    onFailure(response.code, errMsg)
                    return@withContext UploadStepResult.Failure(response.code, errMsg)
                }
            }

            if (isCancelled()) {
                return@withContext UploadStepResult.Failure(null, "Upload cancelled by user")
            }


            val contentResolver = appContext.contentResolver
            val targetUri = task.uri ?: throw IOException("URI is null for: ${task.name}")
            val inputStream = contentResolver.openInputStream(targetUri)
                ?: throw IOException("Cannot open input stream for: ${task.name}")

            var chunkIndex = 0
            var totalBytesUploaded = 0L
            val buffer = ByteArray(chunkSize.toInt())

            inputStream.use { stream ->
                while (true) {
                    if (isCancelled()) {
                        return@withContext UploadStepResult.Failure(null, "Upload cancelled by user")
                    }

                    var bytesReadThisChunk = 0
                    while (bytesReadThisChunk < chunkSize) {
                        val read = stream.read(buffer, bytesReadThisChunk, (chunkSize - bytesReadThisChunk).toInt())
                        if (read == -1) break
                        bytesReadThisChunk += read
                    }

                    if (bytesReadThisChunk == 0) { 
                        if (chunkIndex == 0) {
                            val uploadChunkUrl = "${ApiEndpoints.url(task.serverUri, ApiEndpoints.CHUNKS.UPLOAD)}?filename=$encodedFilename&chunk_index=0"
                            val emptyBody = ByteArray(0).toRequestBody("application/octet-stream".toMediaTypeOrNull())
                            val req = Request.Builder()
                                .url(uploadChunkUrl)
                                .header("Authorization", "Bearer $token")
                                .post(emptyBody)
                                .build()
                            client.newCall(req).execute().close()
                        }
                        break
                    }

                    val chunkBytes = if (bytesReadThisChunk == buffer.size) {
                        buffer
                    } else {
                        buffer.copyOf(bytesReadThisChunk)
                    }

                    val rawBody = chunkBytes.toRequestBody("application/octet-stream".toMediaTypeOrNull())
                    val countingBody = CountingRequestBody(
                        delegate = rawBody,
                        onProgress = { written, _, speed ->
                            val liveUploaded = totalBytesUploaded + written
                            onProgress(liveUploaded, speed)
                        },
                        isCancelled = isCancelled,
                        knownTotalBytes = chunkBytes.size.toLong()
                    )

                    val uploadChunkUrl = "${ApiEndpoints.url(task.serverUri, ApiEndpoints.CHUNKS.UPLOAD)}?filename=$encodedFilename&chunk_index=$chunkIndex"
                    val chunkReq = Request.Builder()
                        .url(uploadChunkUrl)
                        .header("Authorization", "Bearer $token")
                        .post(countingBody)
                        .build()

                    client.newCall(chunkReq).execute().use { chunkRes ->
                        if (!chunkRes.isSuccessful && chunkRes.code !in 200..201) {
                            val errMsg = ApiErrorFormatter.formatOkHttpError(
                                response = chunkRes,
                                fallbackAction = "upload",
                                fallbackMessage = "Upload chunk failed"
                            )
                            onFailure(chunkRes.code, errMsg)
                            return@withContext UploadStepResult.Failure(chunkRes.code, errMsg)
                        }
                    }

                    totalBytesUploaded += bytesReadThisChunk
                    chunkIndex++
                }
            }

            // Step 3: Complete & Merge Chunks
            val encodedDir = AaxionUrlBuilder.encodePath(task.targetDir)
            val completeUrl = "${ApiEndpoints.url(task.serverUri, ApiEndpoints.CHUNKS.COMPLETE)}?filename=$encodedFilename&dir=$encodedDir"
            val completeRequest = Request.Builder()
                .url(completeUrl)
                .header("Authorization", "Bearer $token")
                .post(ByteArray(0).toRequestBody(null))
                .build()

            client.newCall(completeRequest).execute().use { response ->
                if (response.isSuccessful || response.code in 200..201) {
                    val effectiveSize = if (task.sizeBytes > 0L) task.sizeBytes else totalBytesUploaded
                    onSuccess(effectiveSize)
                    UploadStepResult.Success
                } else {
                    val errMsg = ApiErrorFormatter.formatOkHttpError(
                        response = response,
                        fallbackAction = "upload",
                        fallbackMessage = "Could not finish upload"
                    )
                    onFailure(response.code, errMsg)
                    UploadStepResult.Failure(response.code, errMsg)
                }
            }
        } catch (e: Exception) {
            val errMsg = if (isCancelled()) "Upload cancelled by user" else (e.localizedMessage ?: "Chunked upload error")
            onFailure(null, errMsg)
            UploadStepResult.Failure(null, errMsg)
        }
    }
}
