package com.codershubinc.aaxion_mob.feature.music.immersive

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicSubtitlesUiState
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary

/**
 * Top action bar for tablet landscape split immersive stage.
 */
@Composable
internal fun TabletImmersiveTopBar(
    playbackSpeed: Float,
    queueCount: Int,
    isQueueOpen: Boolean,
    isLyricsOpen: Boolean,
    subsState: MusicSubtitlesUiState,
    primaryAccent: Color,
    canToggleOffline: Boolean,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onOpenQueueSearch: () -> Unit,
    onOpenExternal: () -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(primaryAccent.copy(alpha = 0.14f))
                    .border(1.dp, primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "AAXIONMOB // IMMERSIVE AUDIO",
                    color = primaryAccent,
                    fontSize = 10.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            SpeedPillButton(speed = playbackSpeed, accentColor = primaryAccent, onClick = onCycleSpeed)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LyricsTopBarButton(
                isLyricsOpen = isLyricsOpen,
                compact = false,
                subsState = subsState,
                primaryAccent = primaryAccent,
                onToggleLyrics = onToggleLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusChip))
                    .background(if (isQueueOpen) primaryAccent.copy(alpha = 0.20f) else MusicSearchFill)
                    .border(
                        1.dp,
                        if (isQueueOpen) primaryAccent.copy(alpha = 0.45f) else MusicCardBorder,
                        RoundedCornerShape(CornerRadiusChip)
                    )
                    .clickable(onClick = onToggleQueue)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = "Toggle Queue",
                    tint = if (isQueueOpen) primaryAccent else MusicTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "QUEUE ($queueCount)",
                    color = if (isQueueOpen) primaryAccent else MusicTextSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }

            if (canToggleOffline) {
                TopBarOfflineButton(
                    isOfflineCached = isOfflineCached,
                    downloadProgress = downloadProgress,
                    primaryAccent = primaryAccent,
                    onClick = onToggleOffline
                )
            }
            TopBarCircleIcon(icon = Icons.Default.Search, description = "Search Queue", onClick = onOpenQueueSearch)
            TopBarCircleIcon(icon = Icons.AutoMirrored.Filled.Launch, description = "Open External", onClick = onOpenExternal)
            TopBarCircleIcon(icon = Icons.Default.KeyboardArrowDown, description = "Minimize", onClick = onCollapse)
            TopBarCircleIcon(icon = Icons.Default.Close, description = "Close Player", onClick = onClose)
        }
    }
}

/**
 * Compact top action bar for phone portrait immersive view.
 */
@Composable
internal fun PortraitImmersiveTopBar(
    playbackSpeed: Float,
    queueCount: Int,
    isLyricsOpen: Boolean,
    subsState: MusicSubtitlesUiState,
    primaryAccent: Color,
    canToggleOffline: Boolean,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleLyrics: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenExternal: () -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TopBarCircleIcon(icon = Icons.Default.KeyboardArrowDown, description = "Minimize", onClick = onCollapse)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(primaryAccent.copy(alpha = 0.14f))
                    .border(1.dp, primaryAccent.copy(alpha = 0.32f), RoundedCornerShape(CornerRadiusSmall))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "NOW PLAYING",
                    color = primaryAccent,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SpeedPillButton(speed = playbackSpeed, accentColor = primaryAccent, onClick = onCycleSpeed)

            LyricsTopBarButton(
                isLyricsOpen = isLyricsOpen,
                compact = true,
                subsState = subsState,
                primaryAccent = primaryAccent,
                onToggleLyrics = onToggleLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusChip))
                    .background(MusicSearchFill)
                    .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusChip))
                    .clickable(onClick = onOpenQueue)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = "Open Queue",
                    tint = MusicTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = queueCount.toString(),
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (canToggleOffline) {
                TopBarOfflineButton(
                    isOfflineCached = isOfflineCached,
                    downloadProgress = downloadProgress,
                    primaryAccent = primaryAccent,
                    onClick = onToggleOffline
                )
            }
            TopBarCircleIcon(icon = Icons.AutoMirrored.Filled.Launch, description = "Open External", onClick = onOpenExternal)
            TopBarCircleIcon(icon = Icons.Default.Close, description = "Close Player", onClick = onClose)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricsTopBarButton(
    isLyricsOpen: Boolean,
    compact: Boolean,
    subsState: MusicSubtitlesUiState,
    primaryAccent: Color,
    onToggleLyrics: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    onForceRefreshSubtitles: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val ready = subsState as? MusicSubtitlesUiState.Ready
    val unsupported = (subsState as? MusicSubtitlesUiState.NotFound)?.isUnsupportedTrack == true

    Box {
        if (compact) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isLyricsOpen) primaryAccent.copy(alpha = 0.20f) else MusicSearchFill)
                    .border(
                        1.dp,
                        if (isLyricsOpen) primaryAccent.copy(alpha = 0.50f) else MusicCardBorder,
                        CircleShape
                    )
                    .combinedClickable(
                        onClick = onToggleLyrics,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = "Lyrics (Long-press for options)",
                    tint = if (isLyricsOpen) primaryAccent else MusicTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusChip))
                    .background(if (isLyricsOpen) primaryAccent.copy(alpha = 0.20f) else MusicSearchFill)
                    .border(
                        1.dp,
                        if (isLyricsOpen) primaryAccent.copy(alpha = 0.45f) else MusicCardBorder,
                        RoundedCornerShape(CornerRadiusChip)
                    )
                    .combinedClickable(
                        onClick = onToggleLyrics,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = "Lyrics (Long-press for options)",
                    tint = if (isLyricsOpen) primaryAccent else MusicTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "LYRICS",
                    color = if (isLyricsOpen) primaryAccent else MusicTextSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = SurfaceModalOled
        ) {
            if (ready != null) {
                val badge = buildString {
                    if (ready.language.isNotBlank()) append(ready.language.uppercase())
                    if (ready.format.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(ready.format.uppercase())
                    }
                    if (ready.isAutoCaptions) {
                        if (isNotEmpty()) append(" • ")
                        append("AUTO-CC")
                    }
                }
                if (badge.isNotBlank()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Loaded: $badge",
                                color = primaryAccent,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        onClick = { showMenu = false }
                    )
                }
            }

            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isLyricsOpen) "Hide Lyrics" else "Show Lyrics",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isLyricsOpen) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = MusicTextSecondary
                    )
                },
                onClick = {
                    showMenu = false
                    onToggleLyrics()
                }
            )

            if (!unsupported) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Try YouTube Auto-Captions",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = primaryAccent
                        )
                    },
                    onClick = {
                        showMenu = false
                        if (!isLyricsOpen) onToggleLyrics()
                        onTryAutoCaptions()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Force Refresh Subtitles",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = MusicTextSecondary
                        )
                    },
                    onClick = {
                        showMenu = false
                        if (!isLyricsOpen) onToggleLyrics()
                        onForceRefreshSubtitles()
                    }
                )
            }
        }
    }
}

@Composable
internal fun TopBarOfflineButton(
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    primaryAccent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (isOfflineCached) primaryAccent.copy(alpha = 0.20f) else MusicSearchFill)
            .border(
                width = 1.dp,
                color = if (isOfflineCached) primaryAccent.copy(alpha = 0.55f) else MusicCardBorder,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (downloadProgress != null) {
            CircularProgressIndicator(
                progress = { downloadProgress.coerceIn(0f, 1f) },
                color = primaryAccent,
                trackColor = Color.White.copy(alpha = 0.16f),
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(
                imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                contentDescription = if (isOfflineCached) "Remove offline track" else "Save offline",
                tint = if (isOfflineCached) primaryAccent else MusicTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun SpeedPillButton(
    speed: Float,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(CornerRadiusSmall))
            .background(MusicSearchFill)
            .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusSmall))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = "${speed}x",
            color = if (speed != 1.0f) accentColor else MusicTextSecondary,
            fontSize = 11.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun TopBarCircleIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MusicSearchFill)
            .border(1.dp, MusicCardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MusicTextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Compact error strip shown below immersive top bars when playback reports an error.
 */
@Composable
internal fun PlaybackErrorBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadiusChip))
            .background(AaxionDanger.copy(alpha = 0.14f))
            .border(1.dp, AaxionDanger.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusChip))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = AaxionDanger,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = message,
            color = AaxionDanger,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
