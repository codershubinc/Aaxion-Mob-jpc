package com.codershubinc.aaxion_mob.feature.drive.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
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
import com.codershubinc.aaxion_mob.feature.drive.fileactions.*
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Modularized file actions modal presenting contextual actions based on file type.
 * Uses an opaque dark surface (#0D1117) and heavy scrim overlay to prevent background bleed-through.
 */
@Composable
fun FileActionModal(
    file: FileItem,
    baseUrl: String,
    token: String,
    onDismiss: () -> Unit,
    onOpen: () -> Unit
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

        val configuration = LocalConfiguration.current
        val isTablet = configuration.screenWidthDp >= 600

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f))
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
                        onClick = {} // Intercept clicks inside card
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(CornerRadiusMicro))
                        .background(Color.White.copy(alpha = 0.25f))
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
                            .padding(bottom = 14.dp)
                    ) {
                        // 1. File Summary & OMDB Header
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        onOpen = onOpen
                                    )
                                }
                            }

                            // 3. Common Footer: Download, Copy Stream Link, Copy Path
                            CommonFileFooterSection(
                                file = file,
                                streamUrl = streamUrl,
                                downloadUrl = downloadUrl,
                                token = token,
                                onDismiss = onDismiss
                            )
                        }
                    }

                    // Bottom 20.dp scroll fade overlay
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

                Spacer(modifier = Modifier.height(10.dp))

                // Dismiss Action Button
                GlassButton(
                    text = "Cancel",
                    isPrimary = false,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
