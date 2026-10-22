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
     */
    fun resolveMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isBlank()) return "*/*"

        // 1. Android system MimeTypeMap lookup
        val systemMime = try {
            MimeTypeMap.getSingleton()?.getMimeTypeFromExtension(ext)
        } catch (_: Exception) {
            null
        }
        if (!systemMime.isNullOrBlank()) return systemMime

        // 2. Comprehensive fallback for Office, documents, archives, and binaries
        return when (ext) {
            // Word & Text Documents
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "rtf" -> "application/rtf"
            "txt", "log" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "csv" -> "text/csv"
            "tsv" -> "text/tab-separated-values"

            // Spreadsheets
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "ods" -> "application/vnd.oasis.opendocument.spreadsheet"

            // Presentations
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "odp" -> "application/vnd.oasis.opendocument.presentation"

            // PDF & E-Books
            "pdf" -> "application/pdf"
            "epub" -> "application/epub+zip"
            "mobi" -> "application/x-mobipocket-ebook"

            // Packages & Archives
            "apk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "rar" -> "application/x-rar-compressed"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "bz2" -> "application/x-bzip2"
            "xz" -> "application/x-xz"
            "iso" -> "application/x-iso9660-image"

            // Web & markup
            "html", "htm" -> "text/html"
            "json" -> "application/json"
            "xml" -> "application/xml"

            // Audio & Video
            "mp4", "mkv", "avi", "mov", "webm", "flv" -> "video/*"
            "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus" -> "audio/*"
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg" -> "image/*"

            else -> "*/*"
        }
    }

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
