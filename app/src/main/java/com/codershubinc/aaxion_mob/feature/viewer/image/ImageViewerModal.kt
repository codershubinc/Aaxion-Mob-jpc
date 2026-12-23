package com.codershubinc.aaxion_mob.feature.viewer.image

import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToastHost
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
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
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Enhanced full-screen image viewer modal.
 * Features pinch-to-zoom, pan navigation, double-tap zoom toggling,
 * glassmorphic navigation header, download integration, and zoom status pill.
 */
@Composable
fun ImageViewerModal(
    file: FileItem,
    imageUrl: String,
    serverUri: String = "",
    token: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showShareModal by remember { mutableStateOf(false) }

    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AaxionBg)
        ) {
            // Interactive Image Canvas with Pinch-to-Zoom & Pan
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            if (newScale > 1f) {
                                offset += pan
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .crossfade(true)
                        .apply {
                            if (token.isNotEmpty()) {
                                addHeader("Authorization", "Bearer $token")
                            }
                        }
                        .build(),
                    imageLoader = imageLoader,
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        ),
                    loading = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CloudLoadingIcon(
                                    color = accentColor,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Loading image...",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    },
                    error = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Failed to load image preview",
                                    color = AaxionDanger,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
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
                )
            }

            // Top Scrim Gradient & Glass Navigation Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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

                    // Center: Filename & File Size Info
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = file.displayName(30),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = IntentUtils.formatFileSize(file.size),
                            color = TextTertiary,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Right Actions: Reset Zoom (if zoomed) & Download
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedVisibility(
                            visible = scale > 1.05f,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            AaxionIconButton(
                                icon = Icons.Default.RestartAlt,
                                contentDescription = "Reset Zoom",
                                onClick = {
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                                variant = AaxionButtonVariant.SECONDARY,
                                size = 36.dp,
                                iconSize = 18.dp,
                                accentColor = accentColor,
                                tintOverride = accentColor
                            )
                        }

                        if (serverUri.isNotBlank()) {
                            AaxionIconButton(
                                icon = Icons.Default.QrCode2,
                                contentDescription = "Share File (QR & Link)",
                                onClick = { showShareModal = true },
                                variant = AaxionButtonVariant.TONAL,
                                size = 36.dp,
                                iconSize = 18.dp,
                                accentColor = accentColor,
                                tintOverride = accentColor
                            )
                        }

                        Box {
                            AaxionIconButton(
                                icon = Icons.Default.MoreVert,
                                contentDescription = "More options",
                                onClick = { showOverflowMenu = true },
                                variant = AaxionButtonVariant.SECONDARY,
                                size = 36.dp,
                                iconSize = 18.dp,
                                accentColor = accentColor,
                                tintOverride = TextPrimary
                            )
                            GlassContextMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                accentHighlight = accentColor
                            ) {
                                ViewerCommonOverflowItems(
                                    context = context,
                                    scope = scope,
                                    file = file,
                                    cachedFile = null,
                                    serverUri = serverUri,
                                    token = token,
                                    accentColor = accentColor,
                                    canShare = serverUri.isNotBlank(),
                                    onDismissMenu = { showOverflowMenu = false },
                                    onOpenShare = { showShareModal = true }
                                )
                                if (imageUrl.isNotBlank()) {
                                    ViewerOverflowMenuItem(
                                        text = "Copy Image Link",
                                        icon = Icons.Default.RestartAlt,
                                        onClick = {
                                            showOverflowMenu = false
                                            copyToViewerClipboard(context, "Image URL", imageUrl, "Image link copied")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Scrim Gradient & Zoom Indicator Capsule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                val zoomPct = (scale * 100).toInt()
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(0.8.dp, GlassHairline, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (scale > 1f) "$zoomPct% (Double-tap to reset)" else "Double-tap or pinch to zoom",
                        color = if (scale > 1f) accentColor else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            AaxionToastHost()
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
