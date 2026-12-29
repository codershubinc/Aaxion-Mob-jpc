package com.codershubinc.aaxion_mob.feature.viewer.video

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.VideoProgress
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.StreamerGreen
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextSlateLight

private object VideoResumeSpacing {
    val ModalMaxWidth = 400.dp
    val OuterPadding = 20.dp
    val ContentPadding = 18.dp
    val SectionGap = 12.dp
    val ActionGap = 8.dp
    val BadgeSize = 28.dp
    val BadgeIcon = 15.dp
    val CloseSize = 28.dp
    val DividerIndent = 12.dp
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoResumeModal(
    file: FileItem,
    progress: VideoProgress,
    onResume: () -> Unit,
    onStartOver: () -> Unit,
    onPlayInternal: (() -> Unit)? = null,
    onInspectIsland: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val dialogShape = RoundedCornerShape(CornerRadiusModal)
    val cachedMeta = remember(file.rawPath) {
        VideoMetadataCacheDb.getInstance(context).get(file.rawPath)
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
                )
                .padding(VideoResumeSpacing.OuterPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = VideoResumeSpacing.ModalMaxWidth)
                    .fillMaxWidth()
                    .clip(dialogShape)
                    .background(SurfaceModalOled)
                    .border(1.dp, GlassBrushes.modalTopLitBorder(), dialogShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(VideoResumeSpacing.ContentPadding),
                verticalArrangement = Arrangement.spacedBy(VideoResumeSpacing.SectionGap)
            ) {
                // Header: Tinted Icon Badge + Title + Secondary Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        val badgeShape = RoundedCornerShape(CornerRadiusSmall)
                        Box(
                            modifier = Modifier
                                .size(VideoResumeSpacing.BadgeSize)
                                .clip(badgeShape)
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(0.8.dp, accentColor.copy(alpha = 0.35f), badgeShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(VideoResumeSpacing.BadgeIcon)
                            )
                        }
                        Text(
                            text = "Resume Video",
                            color = TextPrimary,
                            fontFamily = ModernSans,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = VideoResumeSpacing.CloseSize,
                        iconSize = 14.dp
                    )
                }

                // Spec Card: File Name + Last Watched Position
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
                            text = "Title",
                            color = TextSecondary,
                            fontFamily = ModernSans,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = file.name,
                            color = TextPrimary,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    InsetGlassDivider(startIndent = VideoResumeSpacing.DividerIndent)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Last watched",
                            color = TextSecondary,
                            fontFamily = ModernSans,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = progress.formattedPosition,
                            color = accentColor,
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Telemetry Pills
                if (cachedMeta != null && (cachedMeta.resolutionLabel.isNotEmpty() || cachedMeta.formattedBitrate.isNotEmpty())) {
                    val pillShape = RoundedCornerShape(CornerRadiusPill)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (cachedMeta.resolutionLabel.isNotEmpty()) {
                            Text(
                                text = cachedMeta.resolutionLabel,
                                color = TextPrimary,
                                fontFamily = JetBrainsMono,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(Surface2)
                                    .border(0.75.dp, GlassHairline, pillShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (cachedMeta.formattedBitrate.isNotEmpty()) {
                            Text(
                                text = cachedMeta.formattedBitrate,
                                color = TextSecondary,
                                fontFamily = JetBrainsMono,
                                fontSize = 10.5.sp,
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(Surface2)
                                    .border(0.75.dp, GlassHairline, pillShape)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "DB CACHED",
                            color = StreamerGreen,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(pillShape)
                                .background(StreamerGreen.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(VideoResumeSpacing.ActionGap)) {
                    AaxionButton(
                        text = "Resume from ${progress.formattedPosition}",
                        onClick = {
                            onDismiss()
                            onResume()
                        },
                        variant = AaxionButtonVariant.PRIMARY,
                        size = AaxionButtonSize.MD,
                        icon = Icons.Default.PlayArrow,
                        accentColor = accentColor,
                        fullWidth = true
                    )
                    AaxionButton(
                        text = "Play from Beginning",
                        onClick = {
                            onDismiss()
                            onStartOver()
                        },
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.MD,
                        icon = Icons.Default.Replay,
                        accentColor = accentColor,
                        fullWidth = true
                    )
                    if (onPlayInternal != null) {
                        AaxionButton(
                            text = "Play in External VLC Player",
                            onClick = {
                                onDismiss()
                                onPlayInternal()
                            },
                            variant = AaxionButtonVariant.TONAL,
                            size = AaxionButtonSize.MD,
                            icon = Icons.Default.PlayArrow,
                            accentColor = accentColor,
                            fullWidth = true
                        )
                    }
                    if (onInspectIsland != null) {
                        AaxionButton(
                            text = "Inspect Video Stats in Island",
                            onClick = {
                                onDismiss()
                                onInspectIsland()
                            },
                            variant = AaxionButtonVariant.TONAL,
                            size = AaxionButtonSize.MD,
                            icon = Icons.Default.Info,
                            accentColor = accentColor,
                            fullWidth = true
                        )
                    }
                }
            }
        }
    }
}
