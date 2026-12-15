package com.codershubinc.aaxion_mob.core.upload

import android.content.Context
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.data.UploadRepository
import com.codershubinc.aaxion_mob.core.data.UploadStepResult
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages the background worker coroutine loop, task queue state,
 * and concurrent cancellation tracking for file uploads.
 */
class UploadQueueWorker(
    private val appContext: Context,
    private val repository: UploadRepository,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
) {
    private val _tasks = MutableStateFlow<List<UploadTask>>(emptyList())
    val tasks: StateFlow<List<UploadTask>> = _tasks.asStateFlow()

    private val _hasActiveUploads = MutableStateFlow(false)
    val hasActiveUploads: StateFlow<Boolean> = _hasActiveUploads.asStateFlow()

    private val _activeSpeed = MutableStateFlow(0L)
    val activeSpeed: StateFlow<Long> = _activeSpeed.asStateFlow()

    private val _uploadCompletedEvents = MutableSharedFlow<UploadTask>(extraBufferCapacity = 32)
    val uploadCompletedEvents: SharedFlow<UploadTask> = _uploadCompletedEvents.asSharedFlow()

    private val cancelledTaskIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val workerTrigger = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (signal in workerTrigger) {
                while (isActive) {
                    val nextTask = _tasks.value.firstOrNull { it.status == UploadStatus.QUEUED } ?: break
                    _hasActiveUploads.value = true
                    executeSingleUpload(nextTask)
                }
                checkActiveState()
                if (_tasks.value.any { it.status == UploadStatus.QUEUED }) {
                    workerTrigger.trySend(Unit)
                }
            }
        }
    }

    /**
     * Appends new tasks to the queue and triggers the worker loop.
     */
    fun enqueue(newTasks: List<UploadTask>) {
        if (newTasks.isEmpty()) return
        _tasks.update { it + newTasks }
        triggerWorker()
    }

    /**
     * Signals the conflated channel to process queued tasks.
     */
    fun triggerWorker() {
        workerTrigger.trySend(Unit)
    }

    /**
     * Cancels a specific task by ID and sets its status to [UploadStatus.CANCELLED].
     */
    fun cancelUpload(taskId: String) {
        cancelledTaskIds.add(taskId)
        _tasks.update { list ->
            list.map { task ->
                if (task.id == taskId) {
                    task.copy(status = UploadStatus.CANCELLED, speedBytesPerSec = 0L)
                } else task
            }
        }
        checkActiveState()
    }

    /**
     * Cancels all queued or actively uploading tasks.
     */
    fun cancelAll() {
        val currentIds = _tasks.value.map { it.id }
        cancelledTaskIds.addAll(currentIds)
        _tasks.update { list ->
            list.map { task ->
                if (task.status == UploadStatus.QUEUED || task.status == UploadStatus.UPLOADING) {
                    task.copy(status = UploadStatus.CANCELLED, speedBytesPerSec = 0L)
                } else task
            }
        }
        checkActiveState()
    }

    /**
     * Removes completed, failed, and cancelled tasks from the queue list
     * and trims stale IDs from [cancelledTaskIds] to prevent unbounded memory growth.
     */
    fun clearFinished() {
        _tasks.update { list ->
            list.filter { it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING }
        }
        val remainingIds = _tasks.value.map { it.id }.toSet()
        cancelledTaskIds.retainAll(remainingIds)
        checkActiveState()
    }

    /**
     * Re-queues a failed or cancelled task.
     */
    fun retryUpload(taskId: String) {
        cancelledTaskIds.remove(taskId)
        _tasks.update { list ->
            list.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        status = UploadStatus.QUEUED,
                        bytesUploaded = 0L,
                        speedBytesPerSec = 0L,
                        errorMessage = null
                    )
                } else task
            }
        }
        triggerWorker()
    }

    /**
     * Synchronizes active upload flag and resets active speed when idle.
     */
    fun checkActiveState() {
        val active = _tasks.value.any { it.status == UploadStatus.QUEUED || it.status == UploadStatus.UPLOADING }
        _hasActiveUploads.value = active
        if (!active) {
            _activeSpeed.value = 0L
        }
    }

    private suspend fun executeSingleUpload(task: UploadTask) {
        if (cancelledTaskIds.contains(task.id)) {
            updateTaskStatus(task.id, UploadStatus.CANCELLED)
            return
        }

        updateTaskStatus(task.id, UploadStatus.UPLOADING)

        var effectiveToken = task.token
        val tokenManager = TokenManager.getInstance(appContext)
        val activeAccessToken = tokenManager.accessTokenState.value
        if (!activeAccessToken.isNullOrBlank()) {
            effectiveToken = activeAccessToken
        }

        val liveServerUri = ServerHandler.getServerUri(appContext, fallback = task.serverUri)
            .ifBlank { task.serverUri }
        val routedTask = if (liveServerUri != task.serverUri) task.copy(serverUri = liveServerUri) else task

        val result = performUpload(routedTask, effectiveToken)
        if (result is UploadStepResult.Failure && (result.httpCode == 401 || result.httpCode == 403) && !cancelledTaskIds.contains(task.id)) {
            // Attempt token refresh once if unauthorized (HTTP 401 or 403)
            val refreshed = tokenManager.refreshAccessToken(routedTask.serverUri)
            if (refreshed) {
                val newTok = tokenManager.accessTokenState.value ?: effectiveToken
                performUpload(routedTask, newTok)
            }
        }
    }

    private suspend fun performUpload(task: UploadTask, token: String): UploadStepResult {
        return repository.uploadWithRouting(
            task = task,
            token = token,
            isCancelled = { cancelledTaskIds.contains(task.id) },
            onProgress = { bytesWritten, speedBytesPerSec ->
                _activeSpeed.value = speedBytesPerSec
                _tasks.update { list ->
                    list.map { item ->
                        if (item.id == task.id) {
                            item.copy(
                                bytesUploaded = bytesWritten,
                                speedBytesPerSec = speedBytesPerSec
                            )
                        } else item
                    }
                }
            },
            onSuccess = { effectiveSize ->
                val finishedTask = task.copy(
                    status = UploadStatus.SUCCESS,
                    sizeBytes = effectiveSize,
                    bytesUploaded = effectiveSize,
                    speedBytesPerSec = 0L
                )
                _tasks.update { list ->
                    list.map { item ->
                        if (item.id == task.id) finishedTask else item
                    }
                }
                _uploadCompletedEvents.tryEmit(finishedTask)
            },
            onFailure = { httpCode, errorMessage ->
                val isCancelled = cancelledTaskIds.contains(task.id)
                val status = if (isCancelled) UploadStatus.CANCELLED else UploadStatus.FAILED
                val errMsg = if (isCancelled) null else errorMessage
                _tasks.update { list ->
                    list.map { item ->
                        if (item.id == task.id) {
                            item.copy(
                                status = status,
                                errorMessage = errMsg,
                                speedBytesPerSec = 0L
                            )
                        } else item
                    }
                }
            }
        )
    }

    private fun updateTaskStatus(taskId: String, status: UploadStatus) {
        _tasks.update { list ->
            list.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        status = status,
                        speedBytesPerSec = if (status == UploadStatus.UPLOADING) task.speedBytesPerSec else 0L
                    )
                } else task
            }
        }
    }
}
