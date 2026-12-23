package com.codershubinc.aaxion_mob.feature.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildImageViewUrl
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.feature.viewer.code.CodeViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.doc.DocViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.image.ImageViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.pdf.PdfViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.text.TextViewerModal
import java.util.Locale

/**
 * Built-in viewer types supported natively within the application.
 */
enum class FileViewerType {
    IMAGE,
    TEXT,
    CODE,
    PDF,
    DOC,
    VIDEO,
    NONE
}

/**
 * Office, document, spreadsheet, presentation, and e-book file extensions.
 */
private val DOC_VIEWER_EXTS = setOf(
    "doc", "docx", "odt", "rtf",
    "xls", "xlsx", "ods", "csv", "tsv",
    "ppt", "pptx", "odp",
    "epub"
)

/**
 * Plain text, Markdown, and log document file extensions.
 */
private val TEXT_VIEWER_EXTS = setOf(
    "txt", "md", "markdown", "log"
)

/**
 * Code, script, markup, schema, and config file extensions.
 */
private val CODE_VIEWER_EXTS = setOf(
    "ts", "tsx", "js", "jsx", "mjs", "cjs", "json",
    "kt", "kts", "java", "py", "pyw", "go", "rs",
    "c", "cpp", "cc", "cxx", "h", "hpp", "cs",
    "html", "htm", "css", "scss", "sass", "less",
    "xml", "svg", "yaml", "yml", "toml", "sql",
    "sh", "bash", "zsh", "php", "rb", "swift", "dart",
    "lua", "r", "lock", "dockerfile", "makefile", "env",
    "ini", "cfg", "conf", "properties", "gradle"
)

private val TEXT_VIEWER_FILENAMES = setOf(
    "license", "licence", "readme", "changelog", "authors", "contributors",
    "copying", "notice", "patents", "todo", "version"
)

private val CODE_VIEWER_FILENAMES = setOf(
    "makefile", "gnumakefile", "dockerfile", "containerfile", "gemfile",
    "procfile", "vagrantfile", "rakefile", "brewfile", "cmakelists.txt",
    ".gitignore", ".gitattributes", ".gitmodules", ".env", ".editorconfig",
    ".prettierrc", ".eslintrc", ".npmrc", ".dockerignore", ".bashrc",
    ".zshrc", ".profile", ".bash_profile", ".bash_aliases", ".zprofile"
)

/**
 * Resolves the appropriate in-app viewer mode for the given [file].
 */
fun resolveFileViewerType(file: FileItem): FileViewerType {
    if (file.isDir) return FileViewerType.NONE
    val ext = file.extension.lowercase(Locale.ROOT)
    val lowerName = file.name.lowercase(Locale.ROOT)
    val isDotCode = lowerName.startsWith('.') && (lowerName.endsWith("rc") || lowerName.endsWith("profile") || lowerName in CODE_VIEWER_FILENAMES)

    return when {
        file.isVideo -> FileViewerType.VIDEO
        file.isImage -> FileViewerType.IMAGE
        ext == "pdf" -> FileViewerType.PDF
        ext in DOC_VIEWER_EXTS -> FileViewerType.DOC
        ext in CODE_VIEWER_EXTS || lowerName in CODE_VIEWER_FILENAMES || isDotCode -> FileViewerType.CODE
        ext in TEXT_VIEWER_EXTS || lowerName in TEXT_VIEWER_FILENAMES -> FileViewerType.TEXT
        else -> FileViewerType.NONE
    }
}

/**
 * Checks if the file can be opened directly within the application's built-in viewers.
 */
fun canOpenFileInViewer(file: FileItem): Boolean =
    resolveFileViewerType(file) != FileViewerType.NONE

/**
 * Single orchestrator host for all built-in file viewers.
 * Evaluates the file type and coordinates rendering the appropriate modal.
 */
@Composable
fun FileViewerHost(
    file: FileItem?,
    serverUri: String,
    token: String,
    streamUrl: String? = null,
    initialResumePositionMs: Long = 0L,
    onDismiss: () -> Unit
) {
    if (file == null) return

    val viewerType = remember(file.rawPath) { resolveFileViewerType(file) }

    when (viewerType) {
        FileViewerType.IMAGE -> {
            val imageUrl = remember(file.rawPath, serverUri, token, streamUrl) {
                streamUrl ?: file.buildImageViewUrl(serverUri, token)
            }
            ImageViewerModal(
                file = file,
                imageUrl = imageUrl,
                serverUri = serverUri,
                token = token,
                onDismiss = onDismiss
            )
        }

        FileViewerType.CODE -> {
            CodeViewerModal(
                file = file,
                serverUri = serverUri,
                token = token,
                onDismiss = onDismiss
            )
        }

        FileViewerType.TEXT -> {
            TextViewerModal(
                file = file,
                serverUri = serverUri,
                token = token,
                onDismiss = onDismiss
            )
        }

        FileViewerType.PDF -> {
            PdfViewerModal(
                file = file,
                serverUri = serverUri,
                token = token,
                onDismiss = onDismiss
            )
        }

        FileViewerType.DOC -> {
            DocViewerModal(
                file = file,
                serverUri = serverUri,
                token = token,
                onDismiss = onDismiss
            )
        }

        FileViewerType.VIDEO -> {
            val context = LocalContext.current
            val videoStream = remember(file.rawPath, serverUri, token, streamUrl) {
                streamUrl ?: file.buildStreamUrl(serverUri, token)
            }
            LaunchedEffect(file.rawPath, videoStream, initialResumePositionMs) {
                VlcPlayerManager.getInstance(context).launchVlc(
                    context = context,
                    file = file,
                    streamUrl = videoStream,
                    resume = initialResumePositionMs > 0L,
                    token = token,
                    serverUri = serverUri
                )
                onDismiss()
            }
        }

        FileViewerType.NONE -> {
            // No built-in viewer available
        }
    }
}

/**
 * Backwards-compatible alias for [FileViewerHost].
 */
@Composable
fun FileViewerModal(
    file: FileItem?,
    serverUri: String,
    token: String,
    onDismiss: () -> Unit
) = FileViewerHost(
    file = file,
    serverUri = serverUri,
    token = token,
    onDismiss = onDismiss
)
