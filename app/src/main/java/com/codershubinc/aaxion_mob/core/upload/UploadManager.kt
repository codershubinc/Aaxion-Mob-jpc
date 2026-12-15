package com.codershubinc.aaxion_mob.core.upload

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import com.codershubinc.aaxion_mob.core.data.UploadRepository
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

class UploadManager private constructor(
    private val appContext: Context,
    private val repository: UploadRepository = UploadRepository(appContext),
    private val worker: UploadQueueWorker = UploadQueueWorker(appContext, repository)
) {

    val tasks: StateFlow<List<UploadTask>> = worker.tasks
    val hasActiveUploads: StateFlow<Boolean> = worker.hasActiveUploads
    val activeSpeed: StateFlow<Long> = worker.activeSpeed
    val uploadCompletedEvents: SharedFlow<UploadTask> = worker.uploadCompletedEvents

    companion object {
        @Volatile
        private var instance: UploadManager? = null

        fun getInstance(context: Context): UploadManager {
            return instance ?: synchronized(this) {
                instance ?: UploadManager(context.applicationContext).also { instance = it }
            }
        }
    }
    fun isLocalServerUri(uriStr: String): Boolean = repository.isLocalServerUri(uriStr)

    fun resolveFileMetadata(context: Context, uri: Uri): Pair<String, Long>? =
        UploadFileResolver.resolveFileMetadata(context, uri)

    fun enqueueUploads(
        context: Context,
        serverUri: String = "",
        token: String,
        targetDir: String,
        uris: List<Uri>
    ) {
        val resolvedServerUri = ServerHandler.getServerUri(context, fallback = serverUri)
        if (uris.isEmpty() || resolvedServerUri.isBlank()) return

        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider does not support persistable permissions; ignore
            }
        }

        val newTasks = uris.mapNotNull { uri ->
            UploadFileResolver.resolveFileMetadata(context, uri)?.let { (name, size) ->
                UploadTask(
                    name = name,
                    uri = uri,
                    sizeBytes = size,
                    targetDir = targetDir,
                    serverUri = resolvedServerUri,
                    token = token,
                    status = UploadStatus.QUEUED
                )
            }
        }

        if (newTasks.isEmpty()) return

        worker.enqueue(newTasks)
        startServiceIfRunning(context)
    }

    /**
     * Cancels an ongoing or queued task.
     */
    fun cancelUpload(taskId: String) {
        worker.cancelUpload(taskId)
    }

    /**
     * Cancels all queued and active uploads.
     */
    fun cancelAll() {
        worker.cancelAll()
    }

    /**
     * Clears completed, cancelled, and failed tasks from the active task list.
     */
    fun clearFinished() {
        worker.clearFinished()
    }

    /**
     * Retries a failed or cancelled upload task by ID.
     */
    fun retryUpload(context: Context, taskId: String) {
        worker.retryUpload(taskId)
        startServiceIfRunning(context)
    }

    private fun startServiceIfRunning(context: Context) {
        val activeUris = worker.tasks.value
            .filter { it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING }
            .mapNotNull { it.uri }

        val serviceIntent = Intent(context, FileUploadService::class.java).apply {
            action = FileUploadService.ACTION_START_UPLOAD
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (activeUris.isNotEmpty()) {
                val firstUri = activeUris.first()
                val clipData = ClipData.newUri(context.contentResolver, "UploadURIs", firstUri)
                for (i in 1 until activeUris.size) {
                    clipData.addItem(ClipData.Item(activeUris[i]))
                }
                this.clipData = clipData
            }
        }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (_: Exception) {
        }
    }
}
