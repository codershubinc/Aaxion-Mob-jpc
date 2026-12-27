package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.AudioTrack
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.SubtitleTrack
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Simplified, modern modal dialog for quickly changing audio and subtitle tracks,
 * with optional expandable sync delay adjustment styled to Aaxion's glass theme.
 */
@Composable
fun TrackSelectionDialog(
    audioTracks: List<AudioTrack>,
    selectedAudioId: Int,
    subtitleTracks: List<SubtitleTrack>,
    selectedSubtitleId: Int,
    audioDelayUs: Long,
    subtitleDelayUs: Long,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int) -> Unit,
    onAdjustAudioDelay: (Long) -> Unit,
    onAdjustSubtitleDelay: (Long) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TrackSelectionPopupContent(
            audioTracks = audioTracks,
            selectedAudioId = selectedAudioId,
            subtitleTracks = subtitleTracks,
            selectedSubtitleId = selectedSubtitleId,
            audioDelayUs = audioDelayUs,
            subtitleDelayUs = subtitleDelayUs,
            onSelectAudio = onSelectAudio,
            onSelectSubtitle = onSelectSubtitle,
            onAdjustAudioDelay = onAdjustAudioDelay,
            onAdjustSubtitleDelay = onAdjustSubtitleDelay,
            onDismiss = onDismiss,
            accentColor = accentColor
        )
    }
}

/**
 * Anchored popup card for audio and subtitle track switching positioned directly
 * beneath the Top Bar audio/subtitle button.
 */
@Composable
fun TrackSelectionPopupContent(
    audioTracks: List<AudioTrack>,
    selectedAudioId: Int,
    subtitleTracks: List<SubtitleTrack>,
    selectedSubtitleId: Int,
    audioDelayUs: Long,
    subtitleDelayUs: Long,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int) -> Unit,
    onAdjustAudioDelay: (Long) -> Unit,
    onAdjustSubtitleDelay: (Long) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var isDelayExpanded by remember { mutableStateOf(false) }
    val popupShape = RoundedCornerShape(CornerRadiusModal)

    Box(
        modifier = modifier
            .widthIn(min = 310.dp, max = 380.dp)
            .clip(popupShape)
            .background(SurfaceModalOled)
            .border(1.dp, GlassBrushes.modalTopLitBorder(), popupShape)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Audio & Subtitles",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                AaxionIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = 28.dp,
                    iconSize = 14.dp
                )
            }

            // Filter out any internal -1 tracks so they don't conflict with manual Off option
            val actualAudioTracks = remember(audioTracks) {
                audioTracks.filter { it.id != -1 }
            }
            val actualSubtitleTracks = remember(subtitleTracks) {
                subtitleTracks.filter { it.id != -1 }
            }

            // Segmented Tabs: [Audio (N)] [Subtitles (N)]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CornerRadiusMedium))
                    .background(GlassSurfaceTint)
                    .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusMedium))
                    .padding(3.dp)
            ) {
                val activeSubLabel = if (selectedSubtitleId == -1) "Off" else "${actualSubtitleTracks.size}"
                TabPill(
                    text = "Audio (${actualAudioTracks.size})",
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    isSelected = selectedTab == 0,
                    accentColor = accentColor,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                TabPill(
                    text = "Subtitles ($activeSubLabel)",
                    icon = Icons.Default.Subtitles,
                    isSelected = selectedTab == 1,
                    accentColor = accentColor,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            // Content
            if (selectedTab == 0) {
                // Audio Tracks
                if (actualAudioTracks.isEmpty()) {
                    InsetGroupedGlassCard(
                        cornerRadius = CornerRadiusMedium,
                        backgroundColor = GlassSurfaceTint
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No additional audio tracks found",
                                color = TextTertiary,
                                fontSize = 12.sp,
                                fontFamily = ModernSans
                            )
                        }
                    }
                } else {
                    InsetGroupedGlassCard(
                        cornerRadius = CornerRadiusMedium,
                        backgroundColor = GlassSurfaceTint
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 210.dp)
                        ) {
                            itemsIndexed(actualAudioTracks, key = { _, t -> t.id }) { idx, track ->
                                val isSelected = track.id == selectedAudioId
                                SimplifiedTrackRow(
                                    title = track.name,
                                    isSelected = isSelected,
                                    accentColor = accentColor,
                                    onClick = { onSelectAudio(track.id) }
                                )
                                if (idx < actualAudioTracks.lastIndex) {
                                    InsetGlassDivider(startIndent = 14.dp)
                                }
                            }
                        }
                    }
                }

                // Delay Expander
                DelayExpanderSection(
                    isExpanded = isDelayExpanded,
                    onToggle = { isDelayExpanded = !isDelayExpanded },
                    currentDelayUs = audioDelayUs,
                    label = "Audio Delay",
                    accentColor = accentColor,
                    onAdjust = onAdjustAudioDelay
                )
            } else {
                // Subtitles
                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusMedium,
                    backgroundColor = GlassSurfaceTint
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp)
                    ) {
                        // Subtitles Off Item
                        item(key = "subtitles_off") {
                            SimplifiedTrackRow(
                                title = "Off (Disable Subtitles)",
                                isSelected = selectedSubtitleId == -1,
                                accentColor = accentColor,
                                onClick = { onSelectSubtitle(-1) }
                            )
                            if (actualSubtitleTracks.isNotEmpty()) {
                                InsetGlassDivider(startIndent = 14.dp)
                            }
                        }

                        itemsIndexed(actualSubtitleTracks, key = { _, t -> t.id }) { idx, track ->
                            val isSelected = track.id == selectedSubtitleId
                            SimplifiedTrackRow(
                                title = track.name,
                                isSelected = isSelected,
                                accentColor = accentColor,
                                onClick = { onSelectSubtitle(track.id) }
                            )
                            if (idx < actualSubtitleTracks.lastIndex) {
                                InsetGlassDivider(startIndent = 14.dp)
                            }
                        }
                    }
                }

                // Delay Expander
                DelayExpanderSection(
                    isExpanded = isDelayExpanded,
                    onToggle = { isDelayExpanded = !isDelayExpanded },
                    currentDelayUs = subtitleDelayUs,
                    label = "Subtitle Delay",
                    accentColor = accentColor,
                    onAdjust = onAdjustSubtitleDelay
                )
            }
        }
    }
}

@Composable
private fun TabPill(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(CornerRadiusChip)
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (isSelected) 0.8.dp else 0.dp,
                color = if (isSelected) accentColor.copy(alpha = 0.42f) else Color.Transparent,
                shape = pillShape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) accentColor else TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            color = if (isSelected) TextPrimary else TextSecondary,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun SimplifiedTrackRow(
    title: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) accentColor.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = if (isSelected) TextPrimary else TextSlateLight,
            fontSize = 13.sp,
            fontFamily = ModernSans,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DelayExpanderSection(
    isExpanded: Boolean,
    onToggle: () -> Unit,
    currentDelayUs: Long,
    label: String,
    accentColor: Color,
    onAdjust: (Long) -> Unit
) {
    InsetGroupedGlassCard(
        cornerRadius = CornerRadiusMedium,
        backgroundColor = GlassSurfaceTint
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = TimeFormatHelper.formatDelayMs(currentDelayUs),
                    color = TextPrimary,
                    fontSize = 11.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(16.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                InsetGlassDivider(startIndent = 12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DelayButton("-50ms") { onAdjust(-50_000L) }
                        DelayButton("-250ms") { onAdjust(-250_000L) }
                    }

                    if (currentDelayUs != 0L) {
                        DelayButton("Reset", accentColor = accentColor) { onAdjust(-currentDelayUs) }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DelayButton("+50ms") { onAdjust(50_000L) }
                        DelayButton("+250ms") { onAdjust(250_000L) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DelayButton(
    text: String,
    accentColor: Color? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusCompact)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (accentColor != null) accentColor.copy(alpha = 0.16f) else GlassTonalFill)
            .border(
                width = 0.7.dp,
                color = accentColor?.copy(alpha = 0.42f) ?: GlassTonalBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.5.dp)
    ) {
        Text(
            text = text,
            color = accentColor ?: TextSlateLight,
            fontSize = 11.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.SemiBold
        )
    }
}
