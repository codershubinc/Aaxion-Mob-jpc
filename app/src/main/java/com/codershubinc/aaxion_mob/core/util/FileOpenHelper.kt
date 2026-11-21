package com.codershubinc.aaxion_mob.core.util

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

/**
 * Utility helper for resolving file MIME types, caching remote files securely into app cache,
 * and opening them in external default applications using [FileProvider] content URIs.
 */
object FileOpenHelper {

    /**
     * Resolves the MIME type for [fileName] using [MimeTypeMap] and comprehensive fallback mappings.
     * Delegates to [com.codershubinc.aaxion_mob.core.fileclassifier.resolveMimeType].
     */
    fun resolveMimeType(fileName: String): String =
        com.codershubinc.aaxion_mob.core.fileclassifier.resolveMimeType(fileName)

    /**
     * Downloads or retrieves the cached local copy of [file].
     * Avoids re-downloading if an identical cached file already exists.
     */
    suspend fun prepareLocalFile(
        context: Context,
        file: FileItem,
        downloadUrl: String,
        onProgress: (Float) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        try {
            val cacheDir = File(context.cacheDir, "opened_files").apply { mkdirs() }
            val sanitizedName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(cacheDir, sanitizedName)

            // Cache hit check: if file already exists with matching size > 0, return it
            if (targetFile.exists() && file.size > 0L && targetFile.length() == file.size) {
                onProgress(1f)
                return@withContext targetFile
            }

            val client = Fetcher.getInstance().getUploadClient()
            val request = Request.Builder().url(downloadUrl).build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                return@withContext null
            }

            val body = response.body ?: return@withContext null
            val contentLength = body.contentLength()
            val tempFile = File(cacheDir, "${sanitizedName}.tmp")

            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var bytesCopied = 0L
                    var read: Int

                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        bytesCopied += read
                        if (contentLength > 0L) {
                            val progress = (bytesCopied.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                            onProgress(progress)
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            tempFile.renameTo(targetFile)
            onProgress(1f)
            targetFile
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Launches external system chooser to view [localFile] with its registered default app.
     */
    fun openWithDefaultApp(
        context: Context,
        localFile: File,
        mimeType: String = "*/*",
        title: String? = null
    ): Boolean {
        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, localFile)
            val effectiveMime = if (mimeType == "*/*") resolveMimeType(localFile.name) else mimeType

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, effectiveMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooserTitle = title ?: "Open ${localFile.name} with..."
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            AaxionToast.show(context, "No app found to open this file: ${e.localizedMessage}")
            false
        }
    }

    /**
     * One-step workflow: caches remote file into cache directory and triggers system "Open with..." sheet.
     */
    suspend fun cacheAndOpenWithApp(
        context: Context,
        file: FileItem,
        downloadUrl: String,
        onProgress: (Float) -> Unit = {},
        onError: (String) -> Unit = {}
    ): Boolean {
        val localFile = prepareLocalFile(context, file, downloadUrl, onProgress)
        if (localFile == null || !localFile.exists()) {
            onError("Failed to download file for opening")
            return false
        }
        val mime = resolveMimeType(file.name)
        return openWithDefaultApp(context, localFile, mime, "Open ${file.name} with...")
    }
}
