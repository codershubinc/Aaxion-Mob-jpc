package com.codershubinc.aaxion_mob.core.util.download

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast

object DownloadHelper {

    private var isReceiverRegistered = false

    /**
     * Enqueues a file download using system DownloadManager.
     * Shows system progress notifications and saves to standard Downloads directory.
     *
     * Security: Avoids attaching Authorization Bearer headers to DownloadManager.Request,
     * which would otherwise be persisted to the system download provider database and logs.
     * Authentication is handled via the scoped URL query token rotated every 4 hours.
     */
    fun enqueueDownload(
        context: Context,
        downloadUrl: String,
        fileName: String,
        token: String? = null,
        showToast: Boolean = true
    ): Long {
        try {
            val parsedUri = Uri.parse(downloadUrl)
            val effectiveUri = if (!token.isNullOrBlank() && parsedUri.getQueryParameter("tkn").isNullOrBlank()) {
                parsedUri.buildUpon().appendQueryParameter("tkn", token).build()
            } else {
                parsedUri
            }

            val request = DownloadManager.Request(effectiveUri).apply {
                setTitle(fileName)
                setDescription("Downloading from Aaxion Server...")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }

            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = manager.enqueue(request)

            if (showToast) {
                AaxionToast.show(context, "Download started: $fileName")
            }
            registerCompletionReceiverIfNeeded(context.applicationContext)
            return downloadId
        } catch (_: Exception) {
            // Fallback to browser download intent if DownloadManager fails or is disabled
            if (showToast) {
                AaxionToast.show(context, "Starting via browser...")
            }
            IntentUtils.launchDownloadIntent(context, downloadUrl)
            return -1L
        }
    }

    /**
     * Enqueues multiple file downloads in batch using system DownloadManager.
     * Displays a single consolidated toast message.
     */
    fun enqueueBatchDownload(
        context: Context,
        items: List<Pair<String, String>>,
        token: String? = null
    ): Int {
        if (items.isEmpty()) return 0
        var successCount = 0
        for ((downloadUrl, fileName) in items) {
            val id = enqueueDownload(context, downloadUrl, fileName, token, showToast = false)
            if (id != -1L) successCount++
        }
        if (successCount > 0) {
            AaxionToast.show(context, "Started downloading $successCount file${if (successCount > 1) "s" else ""}")
        } else {
            AaxionToast.show(context, "Failed to start downloads")
        }
        return successCount
    }

    private fun registerCompletionReceiverIfNeeded(context: Context) {
        if (isReceiverRegistered) return

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                    if (id != -1L && c != null) {
                        AaxionToast.show(c, "Download complete")
                    }
                }
            }
        }

        try {
            val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
            )
            isReceiverRegistered = true
        } catch (_: Exception) {
            // Receiver registration failed or already registered
        }
    }
}
