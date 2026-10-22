package com.codershubinc.aaxion_mob.core.upload

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

/**
 * Encapsulates file metadata resolution (display name and size in bytes) from Android Content URIs,
 * providing robust fallbacks when [OpenableColumns.SIZE] returns null, 0, or -1.
 */
object UploadFileResolver {

    /**
     * Resolves the display name and total size in bytes for a given [uri].
     * If the size cannot be determined via [OpenableColumns], falls back to file descriptor
     * length or input stream inspection.
     */
    fun resolveFileMetadata(context: Context, uri: Uri): Pair<String, Long>? {
        return try {
            var name = uri.lastPathSegment ?: "uploaded_file"
            var size = 0L

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex != -1) {
                        val n = cursor.getString(nameIndex)
                        if (!n.isNullOrBlank()) name = n
                    }
                    if (sizeIndex != -1) {
                        size = cursor.getLong(sizeIndex)
                    }
                }
            }

            if (size <= 0L) {
                val fdSize = try {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                } catch (_: Exception) {
                    null
                } ?: try {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize }
                } catch (_: Exception) {
                    null
                }

                if (fdSize != null && fdSize > 0L) {
                    size = fdSize
                } else {
                    // Stream inspection fallback
                    try {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val available = stream.available().toLong()
                            if (available > 0L) {
                                size = available
                            }
                        }
                    } catch (_: Exception) {
                        // Ignore stream inspection errors
                    }
                }
            }

            Pair(name, size.coerceAtLeast(0L))
        } catch (e: Exception) {
            val fallbackSize = try {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            } catch (_: Exception) {
                null
            }?.coerceAtLeast(0L) ?: 0L
            Pair(uri.lastPathSegment ?: "file", fallbackSize)
        }
    }
}
