package com.codershubinc.aaxion_mob.feature.viewer.text

import com.codershubinc.aaxion_mob.feature.viewer.markdown.MarkdownDocumentView

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToastHost
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.core.util.text.TextContentOptimizer
import com.codershubinc.aaxion_mob.feature.drive.modals.FileShareModal
import com.codershubinc.aaxion_mob.feature.viewer.ViewerCommonOverflowItems
import com.codershubinc.aaxion_mob.feature.viewer.ViewerOverflowMenuItem
import com.codershubinc.aaxion_mob.feature.viewer.copyToViewerClipboard
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.nio.charset.StandardCharsets

/**
 * Built-in text and UTF code viewer modal.
 * Displays source code, markdown, logs, scripts, and plain text with line numbers,
 * optional word wrap, monospaced typography, clipboard copying, and file downloads.
 */
@Composable
fun TextViewerModal(
    file: FileItem,
    serverUri: String,
    token: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current

    val isMarkdown = remember(file.name, file.extension) {
        val ext = file.extension.lowercase(java.util.Locale.ROOT)
        val lowerName = file.name.lowercase(java.util.Locale.ROOT)
        ext in setOf("md", "markdown") || lowerName.startsWith("readme")
    }
    var isRawMode by remember { mutableStateOf(!isMarkdown) }
    var textContent by remember { mutableStateOf<String?>(null) }
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var wrapLines by remember { mutableStateOf(false) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showShareModal by remember { mutableStateOf(false) }

    // Fetch and optimize text content asynchronously
    val effectiveServerUri = ServerHandler.resolveForRequest(serverUri)
    LaunchedEffect(file.rawPath, effectiveServerUri, token) {
        isLoading = true
        errorMessage = null
        val downloadUrl = file.buildDownloadUrl(effectiveServerUri, token)

        try {
            val raw = withContext(Dispatchers.IO) {
                val client = Fetcher.getInstance().getClient()
                val request = Request.Builder()
                    .url(downloadUrl)
                    .build()
                val response = client.newCall(request).execute()

                if (response.isSuccessful) {
                    val bodyBytes = response.body?.bytes()
                    if (bodyBytes != null) {
                        String(bodyBytes, StandardCharsets.UTF_8)
                    } else {
                        throw IllegalStateException("Empty file response received.")
                    }
                } else {
                    throw IllegalStateException(
                        com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatOkHttpError(
                            response = response,
                            fallbackMessage = "Failed to load file."
                        )
                    )
                }
            }

            textContent = raw
            lines = TextContentOptimizer.optimize(
                rawText = raw,
                fileExtension = file.extension,
                fileName = file.name
            )
        } catch (e: Exception) {
            errorMessage = e.message ?: "Failed to load document content."
        } finally {
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        SyncDialogWindow()
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AaxionBg)
            ) {
            // Obsidian Glass Top Navigation Bar
            Surface(
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassBrushes.glassSurface())
                    .border(0.75.dp, GlassHairline, RoundedCornerShape(bottomStart = CornerRadiusMedium, bottomEnd = CornerRadiusMedium))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassPillIconButton(
                            onClick = onDismiss,
                            icon = Icons.Default.Close,
                            contentDescription = "Close",
                            size = 36.dp,
                            iconSize = 18.dp,
                            tint = TextPrimary,
                            accentHighlight = accentColor
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        // File Information
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = file.displayName(24),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                // Extension Badge
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CornerRadiusTiny))
                                        .background(accentColor.copy(alpha = 0.15f))
                                        .border(0.6.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusTiny))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (file.extension.isNotEmpty()) file.extension.uppercase().take(6) else file.name.uppercase().take(6).ifEmpty { "TXT" },
                                        color = accentColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            val linesCount = textContent?.lines()?.size ?: 0
                            Text(
                                text = if (textContent != null) {
                                    "$linesCount lines • ${IntentUtils.formatFileSize(file.size)}"
                                } else {
                                    IntentUtils.formatFileSize(file.size)
                                },
                                color = TextTertiary,
                                fontSize = 11.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Action 0: Toggle Markdown Formatted vs Raw View
                        if (isMarkdown) {
                            AaxionButton(
                                text = if (isRawMode) "Raw" else "Preview",
                                icon = if (isRawMode) Icons.Default.Visibility else Icons.Default.Code,
                                onClick = { isRawMode = !isRawMode },
                                variant = if (isRawMode) AaxionButtonVariant.SECONDARY else AaxionButtonVariant.TONAL,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        // Action 1: Find in text (when in raw/text mode)
                        if (!isMarkdown || isRawMode) {
                            AaxionIconButton(
                                icon = Icons.Default.Search,
                                contentDescription = "Find in text",
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) searchQuery = ""
                                },
                                variant = if (showSearchBar) AaxionButtonVariant.TONAL else AaxionButtonVariant.SECONDARY,
                                size = 34.dp,
                                iconSize = 17.dp,
                                accentColor = accentColor,
                                tintOverride = if (showSearchBar) accentColor else TextSecondary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        // Action 2: Share File (QR & Link)
                        if (effectiveServerUri.isNotBlank()) {
                            AaxionIconButton(
                                icon = Icons.Default.QrCode2,
                                contentDescription = "Share File (QR & Link)",
                                onClick = { showShareModal = true },
                                variant = AaxionButtonVariant.TONAL,
                                size = 34.dp,
                                iconSize = 17.dp,
                                accentColor = accentColor,
                                tintOverride = accentColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        // Action 3: Overflow Menu
                        Box {
                            AaxionIconButton(
                                icon = Icons.Default.MoreVert,
                                contentDescription = "Text viewer options",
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
                                if (!isMarkdown || isRawMode) {
                                    ViewerOverflowMenuItem(
                                        text = if (wrapLines) "Disable Word Wrap" else "Enable Word Wrap",
                                        icon = Icons.AutoMirrored.Filled.WrapText,
                                        tint = if (wrapLines) accentColor else TextSecondary,
                                        textColor = if (wrapLines) accentColor else TextPrimary,
                                        onClick = {
                                            showOverflowMenu = false
                                            wrapLines = !wrapLines
                                        }
                                    )
                                    ViewerOverflowMenuItem(
                                        text = if (showLineNumbers) "Hide Line Numbers" else "Show Line Numbers",
                                        icon = Icons.Default.FormatListNumbered,
                                        tint = if (showLineNumbers) accentColor else TextSecondary,
                                        textColor = if (showLineNumbers) accentColor else TextPrimary,
                                        onClick = {
                                            showOverflowMenu = false
                                            showLineNumbers = !showLineNumbers
                                        }
                                    )
                                    GlassMenuDivider()
                                }
                                if (!textContent.isNullOrEmpty()) {
                                    ViewerOverflowMenuItem(
                                        text = "Copy All Text",
                                        icon = Icons.Default.ContentCopy,
                                        onClick = {
                                            showOverflowMenu = false
                                            copyToViewerClipboard(context, "File Content", textContent!!, "Copied content to clipboard")
                                        }
                                    )
                                }
                                ViewerCommonOverflowItems(
                                    context = context,
                                    scope = scope,
                                    file = file,
                                    cachedFile = null,
                                    serverUri = effectiveServerUri,
                                    token = token,
                                    accentColor = accentColor,
                                    canShare = effectiveServerUri.isNotBlank(),
                                    onDismissMenu = { showOverflowMenu = false },
                                    onOpenShare = { showShareModal = true }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSearchBar && (!isMarkdown || isRawMode),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(CornerRadiusChip))
                                .background(Surface2)
                                .border(0.75.dp, GlassHairline, RoundedCornerShape(CornerRadiusChip))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                cursorBrush = SolidColor(accentColor),
                                textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                                modifier = Modifier.weight(1f),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Filter lines...",
                                            color = TextTertiary,
                                            fontSize = 13.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                AaxionIconButton(
                                    icon = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    onClick = { searchQuery = "" },
                                    variant = AaxionButtonVariant.GHOST,
                                    size = 24.dp,
                                    iconSize = 13.dp,
                                    accentColor = accentColor,
                                    tintOverride = TextTertiary
                                )
                            }
                        }
                    }
                }
            }

            // Body: Content Area with Line Numbers Gutter
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CloudLoadingIcon(
                                    color = accentColor,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Reading file content...",
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    errorMessage != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = AaxionDanger,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = errorMessage ?: "Failed to open document",
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                AaxionButton(
                                    text = "Download File",
                                    icon = Icons.Default.Download,
                                    onClick = {
                                        val downloadUrl = file.buildDownloadUrl(serverUri, token)
                                        DownloadHelper.enqueueDownload(context, downloadUrl, file.name, token)
                                    },
                                    variant = AaxionButtonVariant.PRIMARY,
                                    size = AaxionButtonSize.MD,
                                    accentColor = accentColor
                                )
                            }
                        }
                    }

                    textContent != null -> {
                        if (isMarkdown && !isRawMode) {
                            MarkdownDocumentView(
                                content = textContent!!,
                                modifier = Modifier.fillMaxSize(),
                                accentColor = accentColor
                            )
                        } else {
                            val lazyListState = rememberLazyListState()
                            val hScrollState = rememberScrollState()

                            val horizontalModifier = if (!wrapLines) {
                                Modifier.horizontalScroll(hScrollState)
                            } else {
                                Modifier
                            }

                            val displayLines = remember(lines, searchQuery) {
                                if (searchQuery.isBlank()) {
                                    lines.mapIndexed { idx, line -> idx + 1 to line }
                                } else {
                                    lines.mapIndexedNotNull { idx, line ->
                                        if (line.contains(searchQuery, ignoreCase = true)) (idx + 1 to line) else null
                                    }
                                }
                            }
                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 8.dp),
                                contentPadding = PaddingValues(bottom = 32.dp)
                            ) {
                                itemsIndexed(
                                    items = displayLines,
                                    key = { _, item -> item.first }
                                ) { _, (lineNumber, lineText) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(horizontalModifier)
                                            .padding(vertical = 1.5.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (showLineNumbers) {
                                            Text(
                                                text = "$lineNumber",
                                                color = TextTertiary,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier
                                                    .width(42.dp)
                                                    .padding(end = 12.dp)
                                            )

                                            Box(
                                                modifier = Modifier
                                                    .width(0.75.dp)
                                                    .height(18.dp)
                                                    .background(GlassHairline)
                                            )

                                            Spacer(modifier = Modifier.width(10.dp))
                                        } else {
                                            Spacer(modifier = Modifier.width(14.dp))
                                        }

                                        Text(
                                            text = if (lineText.isEmpty()) " " else lineText,
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            lineHeight = 18.sp,
                                            softWrap = wrapLines,
                                            modifier = Modifier
                                                .weight(1f, fill = wrapLines)
                                                .padding(end = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            AaxionToastHost()
        }

        if (showShareModal && effectiveServerUri.isNotBlank()) {
            FileShareModal(
                file = file,
                activeServerUri = effectiveServerUri,
                token = token,
                onDismiss = { showShareModal = false }
            )
        }
    }
}
}
