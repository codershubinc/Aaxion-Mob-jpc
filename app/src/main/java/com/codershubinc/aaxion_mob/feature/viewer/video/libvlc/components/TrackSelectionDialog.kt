package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Simplified, modern modal dialog for quickly changing audio and subtitle tracks,
 * with optional expandable sync delay adjustment.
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
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var isDelayExpanded by remember { mutableStateOf(false) }
    val dialogShape = RoundedCornerShape(20.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 390.dp)
                .fillMaxWidth(0.92f)
                .clip(dialogShape)
                .background(Color(0xFF0F0F14).copy(alpha = 0.96f))
                .border(0.8.dp, GlassHairline, dialogShape)
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = StreamerOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Audio & Subtitles",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(3.dp)
                ) {
                    val activeSubLabel = if (selectedSubtitleId == -1) "Off" else "${actualSubtitleTracks.size}"
                    TabPill(
                        text = "Audio (${actualAudioTracks.size})",
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        isSelected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    TabPill(
                        text = "Subtitles ($activeSubLabel)",
                        icon = Icons.Default.Subtitles,
                        isSelected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Content
                if (selectedTab == 0) {
                    // Audio Tracks
                    if (actualAudioTracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No additional audio tracks found",
                                color = TextTertiary,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(actualAudioTracks, key = { it.id }) { track ->
                                val isSelected = track.id == selectedAudioId
                                SimplifiedTrackRow(
                                    title = track.name,
                                    isSelected = isSelected,
                                    accentColor = StreamerGreen,
                                    onClick = { onSelectAudio(track.id) }
                                )
                            }
                        }
                    }

                    // Optional Delay Expander
                    Spacer(modifier = Modifier.height(10.dp))
                    DelayExpanderSection(
                        isExpanded = isDelayExpanded,
                        onToggle = { isDelayExpanded = !isDelayExpanded },
                        currentDelayUs = audioDelayUs,
                        label = "Audio Delay",
                        onAdjust = onAdjustAudioDelay
                    )
                } else {
                    // Subtitles
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Subtitles Off Item
                        item(key = "subtitles_off") {
                            SimplifiedTrackRow(
                                title = "Off (Disable Subtitles)",
                                isSelected = selectedSubtitleId == -1,
                                accentColor = StreamerOrange,
                                onClick = { onSelectSubtitle(-1) }
                            )
                        }

                        items(actualSubtitleTracks, key = { it.id }) { track ->
                            val isSelected = track.id == selectedSubtitleId
                            SimplifiedTrackRow(
                                title = track.name,
                                isSelected = isSelected,
                                accentColor = StreamerOrange,
                                onClick = { onSelectSubtitle(track.id) }
                            )
                        }
                    }

                    // Optional Delay Expander
                    Spacer(modifier = Modifier.height(10.dp))
                    DelayExpanderSection(
                        isExpanded = isDelayExpanded,
                        onToggle = { isDelayExpanded = !isDelayExpanded },
                        currentDelayUs = subtitleDelayUs,
                        label = "Subtitle Delay",
                        onAdjust = onAdjustSubtitleDelay
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPill(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) StreamerOrange else TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            color = if (isSelected) Color.White else TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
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
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isSelected) accentColor.copy(alpha = 0.16f)
                else Color.White.copy(alpha = 0.05f)
            )
            .border(
                width = if (isSelected) 1.dp else 0.5.dp,
                color = if (isSelected) accentColor.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.06f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = if (isSelected) Color.White else TextSecondary,
            fontSize = 13.5.sp,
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
    onAdjust: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.5.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$label: ${TimeFormatHelper.formatDelayMs(currentDelayUs)}",
                    color = TextSecondary,
                    fontSize = 12.sp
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    DelayButton("-50ms") { onAdjust(-50_000L) }
                    DelayButton("-250ms") { onAdjust(-250_000L) }
                }

                if (currentDelayUs != 0L) {
                    DelayButton("Reset") { onAdjust(-currentDelayUs) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    DelayButton("+50ms") { onAdjust(50_000L) }
                    DelayButton("+250ms") { onAdjust(250_000L) }
                }
            }
        }
    }
}

@Composable
private fun DelayButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
