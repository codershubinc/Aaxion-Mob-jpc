package com.codershubinc.aaxion_mob.core.util.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.core.util.text.StringFormatters
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast

object IntentUtils {

    /**
     * Attempts to stream a video or audio URL directly to VLC (org.videolan.vlc).
     * Falls back to general media player chooser or browser if VLC is not installed.
     */
    fun launchStreamIntent(
        context: Context,
        streamUrl: String,
        isVideo: Boolean,
        title: String? = null,
        posterUrl: String? = null
    ) {
        val mimeType = if (isVideo) "video/*" else "audio/*"
        val uri = Uri.parse(streamUrl)
        val streamTitle = title ?: uri.lastPathSegment ?: "Media Stream"

        // 1. Try launching VLC directly
        val vlcIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            setPackage("org.videolan.vlc")
            putExtra("title", streamTitle)
            putExtra("extra_title", streamTitle)
            putExtra(Intent.EXTRA_TITLE, streamTitle)
            if (!posterUrl.isNullOrBlank()) {
                putExtra("artworkURL", posterUrl)
                putExtra("poster", posterUrl)
                putExtra("extra_artwork", posterUrl)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(vlcIntent)
            return
        } catch (_: Exception) {
            // VLC package not found or unable to handle directly, fall back to chooser / general player
        }

        // 2. Try generic media player intent (allowing system app chooser)
        try {
            val genericIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                putExtra("title", streamTitle)
                putExtra("extra_title", streamTitle)
                putExtra(Intent.EXTRA_TITLE, streamTitle)
                if (!posterUrl.isNullOrBlank()) {
                    putExtra("artworkURL", posterUrl)
                    putExtra("poster", posterUrl)
                    putExtra("extra_artwork", posterUrl)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(genericIntent, "Play with...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            // 3. Fallback to browser
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
            } catch (_: Exception) {
                AaxionToast.show(context, "Could not open stream")
            }
        }
    }

    /**
     * Enqueues a download using system DownloadManager with notifications,
     * falling back to browser intent if needed.
     */
    fun launchDownloadIntent(
        context: Context,
        downloadUrl: String,
        fileName: String? = null,
        token: String? = null
    ) {
        val targetName = fileName ?: Uri.parse(downloadUrl).lastPathSegment ?: "download"
        DownloadHelper.enqueueDownload(context, downloadUrl, targetName, token)
    }

    /**
     * Launches a system intent to view a URL or file with an external application.
     */
    fun launchViewIntent(context: Context, url: String, mimeType: String = "*/*") {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(url), mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
            } catch (_: Exception) {
                AaxionToast.show(context, "Could not open document")
            }
        }
    }

    /**
     * Formats bytes into human-readable B, KB, MB, GB, TB, PB.
     * Delegates to [StringFormatters.formatFileSize].
     */
    fun formatFileSize(bytes: Long): String = StringFormatters.formatFileSize(bytes)
}

/**
 * Extension on Long to convert raw byte counts directly to human-readable file size strings.
 */
fun Long.toReadableSize(): String = StringFormatters.formatFileSize(this)

/**
 * Android Context extensions for launching system intents directly.
 */
fun Context.launchStreamIntent(
    streamUrl: String,
    isVideo: Boolean,
    title: String? = null,
    posterUrl: String? = null
) = IntentUtils.launchStreamIntent(this, streamUrl, isVideo, title, posterUrl)

fun Context.launchDownloadIntent(
    downloadUrl: String,
    fileName: String? = null,
    token: String? = null
) = IntentUtils.launchDownloadIntent(this, downloadUrl, fileName, token)

fun Context.launchViewIntent(
    url: String,
    mimeType: String = "*/*"
) = IntentUtils.launchViewIntent(this, url, mimeType)
