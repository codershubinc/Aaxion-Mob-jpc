package com.codershubinc.aaxion_mob.feature.drive.modals

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.util.FileOpenHelper
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * Obsidian Flagship modal shown when handing off a remote file to an external Android app
 * or switching to an alternate built-in viewer.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    val modalShape = RoundedCornerShape(CornerRadiusModal)
    val badgeShape = RoundedCornerShape(CornerRadiusSmall)
    val modalWidth = if (isTablet) 390.dp else (configuration.screenWidthDp * 0.90f).dp.coerceIn(308.dp, 400.dp)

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
                .background(ScrimDark)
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
                    .clip(modalShape)
                    .background(SurfaceModalOled)
                    .border(1.dp, GlassBrushes.modalTopLitBorder(), modalShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(badgeShape)
                            .background(fileStyle.tint.copy(alpha = 0.14f))
                            .border(0.8.dp, fileStyle.tint.copy(alpha = 0.35f), badgeShape),
                        contentAlignment = Alignment.Center
                    ) {
                        FileVisualIcon(fileStyle = fileStyle, iconSize = 15.dp)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "OPEN WITH APP",
                            color = accentColor,
                            fontSize = 10.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "External Handoff & Viewers",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = 28.dp,
                        iconSize = 14.dp,
                        enabled = !isPreparingFile,
                        cornerRadius = CornerRadiusSmall,
                        accentColor = accentColor
                    )
                }

                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusMedium,
                    backgroundColor = GlassSurfaceTint
                ) {
                    OpenFileSpecRow(label = "File", value = file.displayName(36))
                    InsetGlassDivider(startIndent = 14.dp)
                    OpenFileSpecRow(
                        label = "Size",
                        value = IntentUtils.formatFileSize(file.size),
                        valueFont = JetBrainsMono,
                        valueColor = TextSecondary
                    )
                    if (file.extension.isNotBlank()) {
                        InsetGlassDivider(startIndent = 14.dp)
                        OpenFileSpecRow(
                            label = "Format",
                            value = file.extension.uppercase().take(8),
                            valueFont = JetBrainsMono,
                            valueColor = accentColor
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isPreparingFile,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    InsetGroupedGlassCard(
                        cornerRadius = CornerRadiusSmall,
                        backgroundColor = Surface2,
                        accentHighlight = accentColor
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (downloadProgress > 0f) "Caching file for handoff..." else "Opening default app...",
                                    color = TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontFamily = ModernSans
                                )
                                if (downloadProgress > 0f) {
                                    Text(
                                        text = "${(downloadProgress * 100).toInt()}%",
                                        color = accentColor,
                                        fontSize = 11.5.sp,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(CornerRadiusMicro)),
                                color = accentColor,
                                trackColor = Surface1
                            )
                        }
                    }
                }

                AaxionButton(
                    text = if (isPreparingFile) "Preparing..." else "Open in Default App",
                    icon = Icons.AutoMirrored.Filled.Launch,
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.MD,
                    isLoading = isPreparingFile,
                    enabled = !isPreparingFile,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxWidth(),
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

                val hasSecondaryViewers = onOpenAsText != null || onOpenAsCode != null || onOpenAsAudio != null
                if (hasSecondaryViewers && !isPreparingFile) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenAsText != null) {
                            AaxionButton(
                                text = "As Text",
                                icon = Icons.Default.Description,
                                variant = AaxionButtonVariant.TONAL,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor,
                                onClick = {
                                    onDismiss()
                                    onOpenAsText()
                                }
                            )
                        }
                        if (onOpenAsCode != null) {
                            AaxionButton(
                                text = "As Code",
                                icon = Icons.Default.Code,
                                variant = AaxionButtonVariant.TONAL,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor,
                                onClick = {
                                    onDismiss()
                                    onOpenAsCode()
                                }
                            )
                        }
                        if (onOpenAsAudio != null) {
                            AaxionButton(
                                text = "As Audio",
                                icon = Icons.Default.MusicNote,
                                variant = AaxionButtonVariant.TONAL,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor,
                                onClick = {
                                    onDismiss()
                                    onOpenAsAudio()
                                }
                            )
                        }
                    }
                }

                AaxionButton(
                    text = "Save to Downloads",
                    icon = Icons.Default.Download,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.MD,
                    enabled = !isPreparingFile,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        DownloadHelper.enqueueDownload(context, downloadUrl, file.name, token)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun OpenFileSpecRow(
    label: String,
    value: String,
    valueFont: FontFamily = ModernSans,
    valueColor: Color = TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextTertiary,
            fontSize = 12.sp,
            fontFamily = ModernSans
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.5.sp,
            fontFamily = valueFont,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
