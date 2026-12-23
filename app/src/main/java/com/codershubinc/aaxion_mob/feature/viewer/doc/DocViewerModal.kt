package com.codershubinc.aaxion_mob.feature.viewer.doc

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.core.util.FileOpenHelper
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.modals.FileShareModal
import com.codershubinc.aaxion_mob.feature.viewer.ViewerCommonOverflowItems
import com.codershubinc.aaxion_mob.feature.viewer.ViewerOverflowMenuItem
import com.codershubinc.aaxion_mob.feature.viewer.copyToViewerClipboard
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.util.Locale
import java.util.zip.ZipInputStream

private enum class DocViewTab {
    READER,
    ONLINE
}

private data class DocParagraph(
    val text: String,
    val isHeading: Boolean = false,
    val headingLevel: Int = 1,
    val isBullet: Boolean = false
)

private data class ParsedDoc(
    val paragraphs: List<DocParagraph>,
    val tableRows: List<List<String>> = emptyList(),
    val wordCount: Int = 0,
    val charCount: Int = 0
)

/**
 * Built-in document viewer modal supporting Office documents (Word .docx/.doc, Excel .xlsx/.xls/.csv,
 * PowerPoint .pptx/.ppt, OpenDocument .odt/.ods), e-books, and rich text documents.
 * Features structured offline text parsing, spreadsheet table grid inspector,
 * optional embedded visual viewer, and instant 1-tap "Open in External App" handoff.
 */
@Composable
fun DocViewerModal(
    file: FileItem,
    serverUri: String,
    token: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current
    val fileStyle = resolveFileStyle(file)

    var currentTab by remember { mutableStateOf(DocViewTab.READER) }
    var isLoading by remember { mutableStateOf(true) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var parsedDoc by remember { mutableStateOf<ParsedDoc?>(null) }
    var cachedLocalFile by remember { mutableStateOf<File?>(null) }
    var isOpeningExternal by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showShareModal by remember { mutableStateOf(false) }

    val downloadUrl = remember(file.rawPath, serverUri, token) {
        file.buildDownloadUrl(serverUri, token)
    }

    val ext = remember(file.name) {
        file.extension.lowercase(Locale.ROOT)
    }

    val isSpreadsheet = remember(ext) {
        ext in setOf("csv", "tsv", "xlsx", "xls", "ods")
    }

    // Load and parse document content
    LaunchedEffect(file.rawPath, serverUri, token) {
        isLoading = true
        errorMessage = null
        withContext(Dispatchers.IO) {
            try {
                val localFile = FileOpenHelper.prepareLocalFile(
                    context = context,
                    file = file,
                    downloadUrl = downloadUrl,
                    onProgress = { downloadProgress = it }
                )

                if (localFile == null || !localFile.exists()) {
                    errorMessage = "Could not download document file"
                    isLoading = false
                    return@withContext
                }

                cachedLocalFile = localFile
                val parsed = parseDocumentFile(localFile, ext)
                parsedDoc = parsed
                isLoading = false
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to parse document"
                isLoading = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        SyncDialogWindow(clearDimBehind = true)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            ) {
                // Top Action Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ViewerSurfaceDark)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Document Icon Squircle
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(CornerRadiusChip))
                            .background(fileStyle.containerBrush)
                            .border(0.8.dp, fileStyle.tint.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusChip)),
                        contentAlignment = Alignment.Center
                    ) {
                        FileVisualIcon(fileStyle = fileStyle, iconSize = 20.dp)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.displayName(32),
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = IntentUtils.formatFileSize(file.size),
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                            parsedDoc?.let { doc ->
                                if (doc.wordCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• ${doc.wordCount} words",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                } else if (doc.tableRows.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• ${doc.tableRows.size} rows",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    // Share File (QR & Link)
                    if (serverUri.isNotBlank()) {
                        AaxionIconButton(
                            icon = Icons.Default.QrCode2,
                            contentDescription = "Share Document (QR & Link)",
                            onClick = { showShareModal = true },
                            variant = AaxionButtonVariant.TONAL,
                            size = 34.dp,
                            iconSize = 17.dp,
                            accentColor = accentColor,
                            tintOverride = accentColor
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Overflow Menu (Copy Document Text, Open App, Download, Copy Path)
                    Box {
                        AaxionIconButton(
                            icon = Icons.Default.MoreVert,
                            contentDescription = "Document options",
                            onClick = { showOverflowMenu = true },
                            variant = AaxionButtonVariant.SECONDARY,
                            size = 34.dp,
                            iconSize = 17.dp,
                            accentColor = accentColor,
                            tintOverride = TextPrimary
                        )
                        GlassContextMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            accentHighlight = accentColor
                        ) {
                            val textToCopy = remember(parsedDoc) {
                                parsedDoc?.paragraphs?.joinToString("\n\n") { it.text }
                                    ?: parsedDoc?.tableRows?.joinToString("\n") { it.joinToString("\t") }
                                    ?: ""
                            }
                            if (textToCopy.isNotBlank()) {
                                ViewerOverflowMenuItem(
                                    text = if (isSpreadsheet) "Copy Table Data" else "Copy Document Text",
                                    icon = Icons.Default.ContentCopy,
                                    onClick = {
                                        showOverflowMenu = false
                                        copyToViewerClipboard(context, file.name, textToCopy, "Document text copied")
                                    }
                                )
                            }
                            ViewerCommonOverflowItems(
                                context = context,
                                scope = scope,
                                file = file,
                                cachedFile = cachedLocalFile,
                                serverUri = serverUri,
                                token = token,
                                accentColor = accentColor,
                                canShare = serverUri.isNotBlank(),
                                onDismissMenu = { showOverflowMenu = false },
                                onOpenShare = { showShareModal = true }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Close Button
                    GlassPillIconButton(
                        onClick = onDismiss,
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        size = 34.dp,
                        iconSize = 17.dp,
                        tint = TextPrimary,
                        accentHighlight = accentColor
                    )
                }

                // Subheader / View Mode Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceSheetSolid)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabPill(
                        title = if (isSpreadsheet) "Table Grid" else "Document Reader",
                        isSelected = currentTab == DocViewTab.READER,
                        accentColor = accentColor,
                        onClick = { currentTab = DocViewTab.READER }
                    )
                    TabPill(
                        title = "Online Preview",
                        isSelected = currentTab == DocViewTab.ONLINE,
                        accentColor = accentColor,
                        onClick = { currentTab = DocViewTab.ONLINE }
                    )
                }

                InsetGlassDivider(startIndent = 0.dp)

                // Main Content Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(AaxionBg)
                ) {
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CloudLoadingIcon(color = accentColor)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = if (downloadProgress in 0.01f..0.99f) {
                                        "Downloading document ${(downloadProgress * 100).toInt()}%..."
                                    } else {
                                        "Preparing document preview..."
                                    },
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        errorMessage != null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = errorMessage ?: "Failed to preview document",
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                AaxionButton(
                                    text = "Open in External App",
                                    icon = Icons.AutoMirrored.Filled.Launch,
                                    variant = AaxionButtonVariant.PRIMARY,
                                    size = AaxionButtonSize.MD,
                                    accentColor = accentColor,
                                    onClick = {
                                        scope.launch {
                                            FileOpenHelper.cacheAndOpenWithApp(context, file, downloadUrl)
                                        }
                                    }
                                )
                            }
                        }

                        currentTab == DocViewTab.ONLINE -> {
                            // Online Google Docs Viewer Embed
                            val embeddedUrl = "https://docs.google.com/gview?embedded=true&url=$downloadUrl"
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.loadWithOverviewMode = true
                                        settings.useWideViewPort = true
                                        webViewClient = WebViewClient()
                                        loadUrl(embeddedUrl)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        parsedDoc != null -> {
                            val doc = parsedDoc!!
                            if (doc.tableRows.isNotEmpty()) {
                                // Spreadsheet Table Grid View
                                SpreadsheetTableView(rows = doc.tableRows, accentColor = accentColor)
                            } else if (doc.paragraphs.isNotEmpty()) {
                                // Document Reader View
                                DocumentReaderView(paragraphs = doc.paragraphs, accentColor = accentColor)
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = TextTertiary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Document structure is empty or binary-protected",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    AaxionButton(
                                        text = "Open with External App",
                                        icon = Icons.AutoMirrored.Filled.Launch,
                                        variant = AaxionButtonVariant.PRIMARY,
                                        size = AaxionButtonSize.MD,
                                        accentColor = accentColor,
                                        onClick = {
                                            cachedLocalFile?.let {
                                                FileOpenHelper.openWithDefaultApp(context, it)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showShareModal && serverUri.isNotBlank()) {
                FileShareModal(
                    file = file,
                    activeServerUri = serverUri,
                    token = token,
                    onDismiss = { showShareModal = false }
                )
            }
        }
    }
}

@Composable
private fun TabPill(
    title: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    AaxionButton(
        text = title,
        onClick = onClick,
        variant = if (isSelected) AaxionButtonVariant.TONAL else AaxionButtonVariant.GHOST,
        size = AaxionButtonSize.SM,
        accentColor = accentColor
    )
}

@Composable
private fun DocumentReaderView(
    paragraphs: List<DocParagraph>,
    accentColor: Color
) {
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(paragraphs) { _, para ->
            when {
                para.isHeading -> {
                    val fontSize = when (para.headingLevel) {
                        1 -> 20.sp
                        2 -> 17.sp
                        else -> 15.sp
                    }
                    Text(
                        text = para.text,
                        color = Color.White,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (fontSize.value * 1.3f).sp,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                }

                para.isBullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            color = accentColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = para.text,
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        )
                    }
                }

                else -> {
                    Text(
                        text = para.text,
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SpreadsheetTableView(
    rows: List<List<String>>,
    accentColor: Color
) {
    val horizontalScroll = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(horizontalScroll)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .padding(12.dp)
        ) {
            itemsIndexed(rows) { rowIndex, row ->
                val isHeader = rowIndex == 0
                Row(
                    modifier = Modifier
                        .background(if (isHeader) Surface2 else if (rowIndex % 2 == 0) Surface1 else AaxionBg)
                        .border(0.5.dp, GlassHairline)
                ) {
                    // Row Number Column
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .border(0.5.dp, GlassHairline)
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isHeader) "#" else rowIndex.toString(),
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono
                        )
                    }

                    // Cell Columns
                    row.forEachIndexed { _, cell ->
                        Box(
                            modifier = Modifier
                                .width(130.dp)
                                .border(0.5.dp, GlassHairline)
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = cell,
                                color = if (isHeader) accentColor else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Extracts structured text or tabular records from local document file based on extension.
 */
private fun parseDocumentFile(file: File, ext: String): ParsedDoc {
    return when (ext) {
        "docx" -> parseDocxFile(file)
        "odt" -> parseOdtFile(file)
        "csv" -> parseCsvFile(file, delimiter = ',')
        "tsv" -> parseCsvFile(file, delimiter = '\t')
        "html", "htm" -> parseHtmlFile(file)
        "txt", "rtf", "log" -> parsePlainTextFile(file)
        else -> parsePlainTextFile(file)
    }
}

private fun parseDocxFile(file: File): ParsedDoc {
    val paragraphs = mutableListOf<DocParagraph>()
    var totalWords = 0
    var totalChars = 0

    FileInputStream(file).use { fis ->
        ZipInputStream(fis).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val content = zis.bufferedReader().readText()
                    val xmlParser: XmlPullParser = XmlPullParserFactory.newInstance().newPullParser()
                    xmlParser.setInput(StringReader(content))

                    var eventType = xmlParser.eventType
                    var currentText = StringBuilder()
                    var isInsideP = false
                    var isHeading = false

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                when (xmlParser.name) {
                                    "p" -> {
                                        isInsideP = true
                                        isHeading = false
                                        currentText = StringBuilder()
                                    }
                                    "pStyle" -> {
                                        val styleVal = xmlParser.getAttributeValue(null, "val") ?: ""
                                        if (styleVal.contains("Heading", ignoreCase = true) || styleVal.contains("Title", ignoreCase = true)) {
                                            isHeading = true
                                        }
                                    }
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (isInsideP) {
                                    currentText.append(xmlParser.text)
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (xmlParser.name == "p") {
                                    val text = currentText.toString().trim()
                                    if (text.isNotBlank()) {
                                        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                                        totalWords += words
                                        totalChars += text.length
                                        paragraphs.add(
                                            DocParagraph(
                                                text = text,
                                                isHeading = isHeading,
                                                headingLevel = if (isHeading) 1 else 0
                                            )
                                        )
                                    }
                                    isInsideP = false
                                }
                            }
                        }
                        eventType = xmlParser.next()
                    }
                    break
                }
                entry = zis.nextEntry
            }
        }
    }

    return ParsedDoc(
        paragraphs = paragraphs,
        wordCount = totalWords,
        charCount = totalChars
    )
}

private fun parseOdtFile(file: File): ParsedDoc {
    val paragraphs = mutableListOf<DocParagraph>()
    var totalWords = 0

    FileInputStream(file).use { fis ->
        ZipInputStream(fis).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "content.xml") {
                    val content = zis.bufferedReader().readText()
                    val parser = XmlPullParserFactory.newInstance().newPullParser()
                    parser.setInput(StringReader(content))

                    var eventType = parser.eventType
                    var currentText = StringBuilder()
                    var isInsideP = false
                    var isHeading = false

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                val name = parser.name
                                if (name == "p" || name.endsWith(":p")) {
                                    isInsideP = true
                                    isHeading = false
                                    currentText = StringBuilder()
                                } else if (name == "h" || name.endsWith(":h")) {
                                    isInsideP = true
                                    isHeading = true
                                    currentText = StringBuilder()
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (isInsideP) {
                                    currentText.append(parser.text)
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                val name = parser.name
                                if (name == "p" || name.endsWith(":p") || name == "h" || name.endsWith(":h")) {
                                    val text = currentText.toString().trim()
                                    if (text.isNotBlank()) {
                                        totalWords += text.split(Regex("\\s+")).size
                                        paragraphs.add(DocParagraph(text, isHeading = isHeading))
                                    }
                                    isInsideP = false
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                    break
                }
                entry = zis.nextEntry
            }
        }
    }

    return ParsedDoc(paragraphs = paragraphs, wordCount = totalWords)
}

private fun parseCsvFile(file: File, delimiter: Char): ParsedDoc {
    val rows = mutableListOf<List<String>>()
    file.bufferedReader().useLines { lines ->
        lines.take(500).forEach { line ->
            val cols = line.split(delimiter).map { it.trim().trim('"', '\'') }
            if (cols.any { it.isNotBlank() }) {
                rows.add(cols)
            }
        }
    }
    return ParsedDoc(paragraphs = emptyList(), tableRows = rows)
}

private fun parseHtmlFile(file: File): ParsedDoc {
    val rawText = file.readText()
    val clean = rawText
        .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    val paragraphs = clean.lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { DocParagraph(it) }

    val words = paragraphs.sumOf { it.text.split(Regex("\\s+")).size }
    return ParsedDoc(paragraphs = paragraphs, wordCount = words)
}

private fun parsePlainTextFile(file: File): ParsedDoc {
    val paragraphs = file.readLines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { DocParagraph(it) }

    val words = paragraphs.sumOf { it.text.split(Regex("\\s+")).size }
    return ParsedDoc(paragraphs = paragraphs, wordCount = words)
}
