package com.codershubinc.aaxion_mob.feature.drive.modals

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextSlateLight

private object DownloadModalSpacing {
    val ModalMaxWidth = 380.dp
    val OuterPadding = 20.dp
    val ContentPadding = 18.dp
    val SectionGap = 12.dp
    val RowGap = 10.dp
    val BadgeSize = 28.dp
    val BadgeIconSize = 15.dp
    val CloseSize = 28.dp
    val DividerIndent = 12.dp
}

/**
 * Obsidian Flagship confirmation modal before downloading non-previewable files.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadConfirmModal(
    file: FileItem,
    serverUri: String,
    token: String,
    onDismiss: () -> Unit,
    onConfirmDownload: () -> Unit
) {
    val accentColor = LocalAccentColor.current
    val fileStyle = resolveFileStyle(file)
    val modalShape = RoundedCornerShape(CornerRadiusModal)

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
                )
                .padding(DownloadModalSpacing.OuterPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = DownloadModalSpacing.ModalMaxWidth)
                    .fillMaxWidth()
                    .clip(modalShape)
                    .background(SurfaceModalOled)
                    .border(1.dp, GlassBrushes.modalTopLitBorder(), modalShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(DownloadModalSpacing.ContentPadding),
                verticalArrangement = Arrangement.spacedBy(DownloadModalSpacing.SectionGap)
            ) {
                // Header: Tinted Icon Badge + Title + Secondary Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DownloadModalSpacing.RowGap)
                ) {
                    val badgeShape = RoundedCornerShape(CornerRadiusSmall)
                    Box(
                        modifier = Modifier
                            .size(DownloadModalSpacing.BadgeSize)
                            .clip(badgeShape)
                            .background(fileStyle.tint.copy(alpha = 0.14f))
                            .border(0.8.dp, fileStyle.tint.copy(alpha = 0.35f), badgeShape),
                        contentAlignment = Alignment.Center
                    ) {
                        FileVisualIcon(
                            fileStyle = fileStyle,
                            iconSize = DownloadModalSpacing.BadgeIconSize
                        )
                    }
                    Text(
                        text = "Download File?",
                        color = TextPrimary,
                        fontSize = 15.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = DownloadModalSpacing.CloseSize,
                        iconSize = 14.dp
                    )
                }

                Text(
                    text = "This file cannot be previewed in-app. Would you like to download it to your device?",
                    color = TextSecondary,
                    fontFamily = ModernSans,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                // File Badges
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val pillShape = RoundedCornerShape(CornerRadiusPill)
                    if (file.extension.isNotBlank()) {
                        Text(
                            text = file.extension.uppercase().take(6),
                            color = accentColor,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(pillShape)
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(0.75.dp, accentColor.copy(alpha = 0.35f), pillShape)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = IntentUtils.formatFileSize(file.size),
                        color = TextSlateLight,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(pillShape)
                            .background(Surface2)
                            .border(0.75.dp, GlassHairline, pillShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Spec Card
                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusMedium,
                    backgroundColor = GlassSurfaceTint
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Name",
                            color = TextSecondary,
                            fontFamily = ModernSans,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = file.name,
                            color = TextPrimary,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.MiddleEllipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    InsetGlassDivider(startIndent = DownloadModalSpacing.DividerIndent)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Path",
                            color = TextSecondary,
                            fontFamily = ModernSans,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = file.rawPath,
                            color = TextSlateLight,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.MiddleEllipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DownloadModalSpacing.RowGap)
                ) {
                    AaxionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.MD,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    AaxionButton(
                        text = "Download",
                        onClick = onConfirmDownload,
                        variant = AaxionButtonVariant.PRIMARY,
                        size = AaxionButtonSize.MD,
                        icon = Icons.Default.Download,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
