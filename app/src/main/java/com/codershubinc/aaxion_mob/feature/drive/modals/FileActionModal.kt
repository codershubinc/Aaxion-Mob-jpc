package com.codershubinc.aaxion_mob.feature.drive.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.feature.drive.fileactions.AudioActionSection
import com.codershubinc.aaxion_mob.feature.drive.fileactions.CommonFileFooterSection
import com.codershubinc.aaxion_mob.feature.drive.fileactions.DirectoryActionSection
import com.codershubinc.aaxion_mob.feature.drive.fileactions.DocumentActionSection
import com.codershubinc.aaxion_mob.feature.drive.fileactions.FileActionSpacing
import com.codershubinc.aaxion_mob.feature.drive.fileactions.FileModalHeader
import com.codershubinc.aaxion_mob.feature.drive.fileactions.VideoActionSection
import com.codershubinc.aaxion_mob.feature.viewer.code.CodeViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.text.TextViewerModal
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Modularized file option modal presenting contextual actions based on file type.
 * Uses an opaque OLED container surface and themed scrim overlay.
 */
@Composable
fun FileActionModal(
    file: FileItem,
    baseUrl: String,
    token: String,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenAsText: (() -> Unit)? = null,
    onOpenAsCode: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentAccent = LocalAccentColor.current

    val streamUrl = remember(baseUrl, file.rawPath, token) {
        file.buildStreamUrl(baseUrl, token)
    }
    val downloadUrl = remember(baseUrl, file.rawPath, token) {
        file.buildDownloadUrl(baseUrl, token)
    }

    val fileStyle = resolveFileStyle(file)

    val dirManager = remember(context) { MediaDirectoryManager.getInstance(context) }
    val directoryTypesMap by dirManager.directoryTypes.collectAsState()

    val currentExplicitType = remember(directoryTypesMap, file.rawPath) {
        dirManager.getExplicitType(file.rawPath)
    }
    val resolvedDirType = remember(file.rawPath, currentExplicitType) {
        dirManager.resolveDirectoryType(file.rawPath)
    }

    val parsedMedia = remember(file.name, file.isDir, resolvedDirType, currentExplicitType) {
        when {
            file.isVideo -> MediaTitleParser.parse(
                file.name,
                isSeriesHint = resolvedDirType == DirectoryMediaType.SERIES
            )
            file.isDir && resolvedDirType == DirectoryMediaType.SERIES && currentExplicitType == DirectoryMediaType.NONE ->
                MediaTitleParser.parse(file.name, isSeriesHint = true)
            else -> null
        }
    }

    val omdbDb = remember(context) { OmdbMetadataCacheDb.getInstance(context) }
    val omdbMap by omdbDb.cachedItems.collectAsState()
    var cachedOmdb by remember(omdbMap, file.rawPath, parsedMedia) {
        mutableStateOf(omdbDb.getForMedia(parsedMedia, file.rawPath) ?: omdbDb.getByPath(file.rawPath))
    }
    var showShareModal by remember(file.rawPath) { mutableStateOf(false) }
    var showInlineTextViewer by remember(file.rawPath) { mutableStateOf(false) }
    var showInlineCodeViewer by remember(file.rawPath) { mutableStateOf(false) }

    if (showShareModal) {
        FileShareModal(
            file = file,
            activeServerUri = baseUrl,
            token = token,
            onDismiss = {
                showShareModal = false
                onDismiss()
            }
        )
        return
    }

    if (showInlineTextViewer) {
        TextViewerModal(
            file = file,
            serverUri = baseUrl,
            token = token,
            onDismiss = {
                showInlineTextViewer = false
                onDismiss()
            }
        )
        return
    }

    if (showInlineCodeViewer) {
        CodeViewerModal(
            file = file,
            serverUri = baseUrl,
            token = token,
            onDismiss = {
                showInlineCodeViewer = false
                onDismiss()
            }
        )
        return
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
                .background(ScrimDark)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .padding(bottom = FileActionSpacing.CardGap)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(CornerRadiusMicro))
                        .background(TextTertiary.copy(alpha = 0.45f))
                )

                val modalShape = RoundedCornerShape(CornerRadiusModal)
                val modalSurfaceColor = SurfaceModalOled

                // Deep OLED Glassmorphic Container with top-lit gradient border and bottom scroll fade
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .clip(modalShape)
                        .background(modalSurfaceColor)
                        .border(
                            width = 1.dp,
                            brush = GlassBrushes.modalTopLitBorder(),
                            shape = modalShape
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = FileActionSpacing.HorizontalPadding)
                    ) {
                        // 1. File Summary & IMDb Synopsis Header
                        FileModalHeader(
                            file = file,
                            baseUrl = baseUrl,
                            token = token,
                            cachedOmdb = cachedOmdb,
                            parsedMedia = parsedMedia,
                            resolvedDirType = resolvedDirType,
                            currentExplicitType = currentExplicitType,
                            fileStyle = fileStyle
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(FileActionSpacing.CardGap)
                        ) {
                            // 2. Type-Specific Actions
                            when {
                                file.isDir -> {
                                    DirectoryActionSection(
                                        file = file,
                                        cachedOmdb = cachedOmdb,
                                        parsedMedia = parsedMedia,
                                        onOmdbUpdated = { cachedOmdb = it },
                                        onOpen = onOpen
                                    )
                                }
                                file.isVideo -> {
                                    VideoActionSection(
                                        file = file,
                                        streamUrl = streamUrl,
                                        token = token,
                                        baseUrl = baseUrl,
                                        cachedOmdb = cachedOmdb,
                                        parsedMedia = parsedMedia,
                                        resolvedDirType = resolvedDirType,
                                        onOmdbUpdated = { cachedOmdb = it },
                                        onOpen = onOpen,
                                        onDismiss = onDismiss
                                    )
                                }
                                file.isAudio -> {
                                    AudioActionSection(
                                        file = file,
                                        streamUrl = streamUrl,
                                        token = token,
                                        baseUrl = baseUrl,
                                        onDismiss = onDismiss
                                    )
                                }
                                else -> {
                                    DocumentActionSection(
                                        file = file,
                                        downloadUrl = downloadUrl,
                                        onOpen = onOpen,
                                        onDismiss = onDismiss,
                                        onOpenAsText = {
                                            if (onOpenAsText != null) {
                                                onOpenAsText()
                                            } else {
                                                showInlineTextViewer = true
                                            }
                                        },
                                        onOpenAsCode = {
                                            if (onOpenAsCode != null) {
                                                onOpenAsCode()
                                            } else {
                                                showInlineCodeViewer = true
                                            }
                                        }
                                    )
                                }
                            }

                            // 3. Common Footer: Share QR/Link, Download, Copy Stream URL & Path
                            CommonFileFooterSection(
                                file = file,
                                streamUrl = streamUrl,
                                downloadUrl = downloadUrl,
                                token = token,
                                onDismiss = onDismiss,
                                onShareFile = if (!file.isDir) {
                                    { showShareModal = true }
                                } else null
                            )
                        }
                    }

                    // Bottom scroll fade overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        modalSurfaceColor
                                    )
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(FileActionSpacing.CardGap))

                AaxionButton(
                    text = "Close",
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.LG,
                    accentColor = currentAccent,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
