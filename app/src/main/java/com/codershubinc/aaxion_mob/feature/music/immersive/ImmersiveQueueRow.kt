package com.codershubinc.aaxion_mob.feature.music.immersive

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.feature.music.BoundedSquareThumb
import com.codershubinc.aaxion_mob.feature.music.player.MusicQueueEntry
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Interactive Playing Queue row supporting tap-to-play, inline edit reorder/remove controls,
 * and tap-and-hold long-press popup options (`Play Next in Queue`, `Play Now`, `Move to End`,
 * `Save Offline`, and `Remove from Queue`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlayingQueueRow(
    item: MusicQueueEntry,
    isCurrent: Boolean,
    currentQueueIndex: Int,
    queueSize: Int,
    isEditMode: Boolean,
    allowReorder: Boolean,
    isOfflineCached: Boolean,
    primaryAccent: Color,
    onSelect: () -> Unit,
    onPlayNext: ((Int) -> Unit)?,
    onMoveItem: ((Int, Int) -> Unit)?,
    onRemoveItem: ((Int) -> Unit)?,
    onToggleOffline: ((Int) -> Unit)?
) {
    val haptics = LocalHapticFeedback.current
    var showOptionsMenu by remember(item.index, item.rawPath) { mutableStateOf(false) }
    val itemShape = RoundedCornerShape(CornerRadiusChip)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(itemShape)
                .background(if (isCurrent) primaryAccent.copy(alpha = 0.14f) else Color.Transparent)
                .combinedClickable(
                    onClick = onSelect,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showOptionsMenu = true
                    }
                )
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left active accent indicator bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(CornerRadiusMicro))
                    .background(if (isCurrent) primaryAccent else Color.Transparent)
            )

            Spacer(modifier = Modifier.width(6.dp))

            BoundedSquareThumb(
                artworkUrl = item.artworkUrl,
                size = 38.dp,
                cornerRadius = CornerRadiusSmall,
                accentTint = if (isCurrent) primaryAccent else MusicTextMuted
            )

            Spacer(modifier = Modifier.width(9.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = if (isCurrent) primaryAccent else TextPrimary,
                    fontSize = 12.5.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.artist,
                    color = MusicTextMuted,
                    fontSize = 11.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            if (isEditMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onMoveItem != null && allowReorder) {
                        val canMoveUp = item.index > 0
                        val canMoveDown = item.index < queueSize - 1
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Move up",
                            tint = if (canMoveUp) MusicTextSecondary else Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(enabled = canMoveUp) {
                                    onMoveItem(item.index, item.index - 1)
                                }
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Move down",
                            tint = if (canMoveDown) MusicTextSecondary else Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(enabled = canMoveDown) {
                                    onMoveItem(item.index, item.index + 1)
                                }
                        )
                    }
                    if (onRemoveItem != null) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove from queue",
                            tint = AaxionDanger.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onRemoveItem(item.index) }
                        )
                    }
                }
            } else if (isCurrent) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = "Active track",
                    tint = primaryAccent,
                    modifier = Modifier.size(16.dp)
                )
            } else if (item.durationMs > 0L) {
                Text(
                    text = formatTimeMs(item.durationMs),
                    color = TextTertiary,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        QueueItemOptionsMenu(
            expanded = showOptionsMenu,
            onDismiss = { showOptionsMenu = false },
            item = item,
            isCurrent = isCurrent,
            currentQueueIndex = currentQueueIndex,
            queueSize = queueSize,
            isOfflineCached = isOfflineCached,
            primaryAccent = primaryAccent,
            onPlayNow = onSelect,
            onPlayNext = onPlayNext,
            onMoveToEnd = if (onMoveItem != null) {
                { idx -> onMoveItem(idx, queueSize - 1) }
            } else null,
            onToggleOffline = onToggleOffline,
            onRemoveItem = onRemoveItem
        )
    }
}

@Composable
private fun QueueItemOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    item: MusicQueueEntry,
    isCurrent: Boolean,
    currentQueueIndex: Int,
    queueSize: Int,
    isOfflineCached: Boolean,
    primaryAccent: Color,
    onPlayNow: () -> Unit,
    onPlayNext: ((Int) -> Unit)?,
    onMoveToEnd: ((Int) -> Unit)?,
    onToggleOffline: ((Int) -> Unit)?,
    onRemoveItem: ((Int) -> Unit)?
) {
    val isAlreadyNext = currentQueueIndex >= 0 && item.index == currentQueueIndex + 1

    GlassContextMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        accentHighlight = primaryAccent
    ) {
        if (!isCurrent) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Play Now",
                        color = TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    onDismiss()
                    onPlayNow()
                }
            )

            if (onPlayNext != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isAlreadyNext) "Already Up Next" else "Play Next in Queue",
                            color = if (isAlreadyNext) MusicTextMuted else TextPrimary,
                            fontFamily = ModernSans,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = if (isAlreadyNext) MusicTextMuted else primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    enabled = !isAlreadyNext,
                    onClick = {
                        onDismiss()
                        onPlayNext(item.index)
                    }
                )
            }
        }

        if (onMoveToEnd != null && !isCurrent && item.index < queueSize - 1) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Move to End",
                        color = TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = MusicTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    onDismiss()
                    onMoveToEnd(item.index)
                }
            )
        }

        if (onToggleOffline != null && item.id != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isOfflineCached) "Remove Offline Copy" else "Save Offline",
                        color = if (isOfflineCached) primaryAccent else TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (isOfflineCached) primaryAccent else MusicTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    onDismiss()
                    onToggleOffline(item.index)
                }
            )
        }

        if (onRemoveItem != null) {
            GlassMenuDivider(modifier = Modifier.padding(vertical = 2.dp))
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Remove from Queue",
                        color = AaxionDanger,
                        fontFamily = ModernSans,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = AaxionDanger,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    onDismiss()
                    onRemoveItem(item.index)
                }
            )
        }
    }
}
