package com.codershubinc.aaxion_mob.feature.drive.modals

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.core.util.FileOpenHelper
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Flagship "Open in App" modal modeled after native Android file manager dialogs.
 * Shown when an in-built viewer is not available or when the user wants to hand off
 * the file to an external app installed on the device.
 */
@Composable
fun OpenFileInAppModal(
    file: FileItem,
    serverUri: String,
    token: String,
    onDismiss: () -> Unit,
    onOpenAsText: (() -> Unit)? = null,
    onOpenAsCode: (() -> Unit)? = null,
    onOpenAsAudio: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600

    val accentColor = LocalAccentColor.current
    val fileStyle = resolveFileStyle(file)
    val cardShape = RoundedCornerShape(if (isTablet) CornerRadiusCard else CornerRadiusSearchPill)
    val modalWidth = if (isTablet) 360.dp else (configuration.screenWidthDp * 0.90f).dp.coerceIn(300.dp, 380.dp)

    var isPreparingFile by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    val downloadUrl = remember(file.rawPath, serverUri, token) {
        file.buildDownloadUrl(serverUri, token)
    }

    Dialog(
        onDismissRequest = { if (!isPreparingFile) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = !isPreparingFile,
            dismissOnClickOutside = !isPreparingFile
        )
    ) {
        SyncDialogWindow(clearDimBehind = true)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!isPreparingFile) onDismiss() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .width(modalWidth)
                    .clip(cardShape)
                    .background(ViewerSurfaceDark)
                    .border(1.dp, GlassHairline, cardShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Intercept taps inside card
                    )
                    .padding(if (isTablet) 20.dp else 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // File Visual Icon Squircle
                Box(
                    modifier = Modifier
                        .size(if (isTablet) 52.dp else 56.dp)
                        .clip(RoundedCornerShape(CornerRadiusCardCompact))
                        .background(fileStyle.containerBrush)
                        .border(1.dp, fileStyle.tint.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusCardCompact)),
                    contentAlignment = Alignment.Center
                ) {
                    FileVisualIcon(fileStyle = fileStyle, iconSize = 28.dp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Title
                Text(
                    text = "Open with App",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "Choose how you would like to open this file",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // File Details Card Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(Surface2)
                        .border(0.75.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill))
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.displayName(30),
                                color = TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = IntentUtils.formatFileSize(file.size),
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                        }

                        if (file.extension.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusCompact))
                                    .background(accentColor.copy(alpha = 0.15f))
                                    .border(0.6.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusCompact))
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = file.extension.uppercase().take(6),
                                    color = accentColor,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Preparing / Progress indicator
                AnimatedVisibility(
                    visible = isPreparingFile,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(CornerRadiusMicro)),
                            color = accentColor,
                            trackColor = Surface2
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (downloadProgress > 0f) "Downloading ${(downloadProgress * 100).toInt()}%..." else "Opening default app...",
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Action: Open in Default App
                GlassButton(
                    text = if (isPreparingFile) "Preparing..." else "Open in Default App",
                    icon = Icons.AutoMirrored.Filled.Launch,
                    isPrimary = true,
                    accentColor = accentColor,
                    cornerRadius = CornerRadiusCardCompact,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPreparingFile,
                    onClick = {
                        isPreparingFile = true
                        scope.launch {
                            val success = FileOpenHelper.cacheAndOpenWithApp(
                                context = context,
                                file = file,
                                downloadUrl = downloadUrl,
                                onProgress = { downloadProgress = it },
                                onError = {
                                    AaxionToast.show(context, it)
                                    isPreparingFile = false
                                }
                            )
                            isPreparingFile = false
                            if (success) {
                                onDismiss()
                            }
                        }
                    }
                )

                // Optional "Open As..." Quick Options
                val hasSecondaryViewers = onOpenAsText != null || onOpenAsCode != null || onOpenAsAudio != null
                if (hasSecondaryViewers && !isPreparingFile) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onOpenAsText != null) {
                            GlassButton(
                                text = "As Text",
                                icon = Icons.Default.Description,
                                isPrimary = false,
                                cornerRadius = CornerRadiusPill,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDismiss()
                                    onOpenAsText()
                                }
                            )
                        }
                        if (onOpenAsCode != null) {
                            GlassButton(
                                text = "As Code",
                                icon = Icons.Default.Code,
                                isPrimary = false,
                                cornerRadius = CornerRadiusPill,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDismiss()
                                    onOpenAsCode()
                                }
                            )
                        }
                        if (onOpenAsAudio != null) {
                            GlassButton(
                                text = "As Audio",
                                icon = Icons.Default.MusicNote,
                                isPrimary = false,
                                cornerRadius = CornerRadiusPill,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDismiss()
                                    onOpenAsAudio()
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action: Save to Downloads
                GlassButton(
                    text = "Save to Downloads",
                    icon = Icons.Default.Download,
                    isPrimary = false,
                    cornerRadius = CornerRadiusCardCompact,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPreparingFile,
                    onClick = {
                        DownloadHelper.enqueueDownload(context, downloadUrl, file.name, token)
                        onDismiss()
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Action: Cancel
                GlassButton(
                    text = "Cancel",
                    isPrimary = false,
                    cornerRadius = CornerRadiusCardCompact,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPreparingFile,
                    onClick = onDismiss
                )
            }
        }
    }
}
