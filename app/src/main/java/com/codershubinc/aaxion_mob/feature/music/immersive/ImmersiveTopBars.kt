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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicSubtitlesUiState
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary

/**
 * Top action bar for tablet landscape split immersive stage.
 */
@Composable
internal fun TabletImmersiveTopBar(
    queueCount: Int,
    isQueueOpen: Boolean,
    isLyricsOpen: Boolean,
    subsState: MusicSubtitlesUiState,
    primaryAccent: Color,
    canToggleOffline: Boolean,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onCollapse: () -> Unit
) {
    val appAccent = LocalAccentColor.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(CornerRadiusSmall))
                .background(Surface2)
                .border(1.dp, GlassBrushes.specularBorder(appAccent), RoundedCornerShape(CornerRadiusSmall))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = "AAXIONMOB // IMMERSIVE AUDIO",
                color = appAccent,
                fontSize = 10.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LyricsTopBarButton(
                isLyricsOpen = isLyricsOpen,
                compact = false,
                subsState = subsState,
                primaryAccent = appAccent,
                onToggleLyrics = onToggleLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(if (isQueueOpen) appAccent.copy(alpha = 0.16f) else Surface2)
                    .border(
                        1.dp,
                        GlassBrushes.specularBorder(if (isQueueOpen) appAccent else null),
                        RoundedCornerShape(CornerRadiusPill)
                    )
                    .clickable(onClick = onToggleQueue)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = "Toggle Queue",
                    tint = if (isQueueOpen) appAccent else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "QUEUE ($queueCount)",
                    color = if (isQueueOpen) appAccent else TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }

            if (canToggleOffline) {
                TopBarOfflineButton(
                    isOfflineCached = isOfflineCached,
                    downloadProgress = downloadProgress,
                    primaryAccent = appAccent,
                    onClick = onToggleOffline
                )
            }
            GlassPillIconButton(
                onClick = onCollapse,
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = "Minimize",
                size = 34.dp,
                iconSize = 18.dp,
                tint = TextSecondary
            )
        }
    }
}

/**
 * Compact top action bar for phone portrait immersive view.
 */
@Composable
internal fun PortraitImmersiveTopBar(
    queueCount: Int,
    isLyricsOpen: Boolean,
    subsState: MusicSubtitlesUiState,
    primaryAccent: Color,
    canToggleOffline: Boolean,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: () -> Unit,
    onToggleLyrics: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onOpenQueue: () -> Unit,
    onCollapse: () -> Unit
) {
    val appAccent = LocalAccentColor.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPillIconButton(
                onClick = onCollapse,
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = "Minimize",
                size = 34.dp,
                iconSize = 18.dp,
                tint = TextSecondary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(Surface2)
                    .border(1.dp, GlassBrushes.specularBorder(appAccent), RoundedCornerShape(CornerRadiusSmall))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "NOW PLAYING",
                    color = appAccent,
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
            LyricsTopBarButton(
                isLyricsOpen = isLyricsOpen,
                compact = true,
                subsState = subsState,
                primaryAccent = appAccent,
                onToggleLyrics = onToggleLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(Surface2)
                    .border(1.dp, GlassBrushes.specularBorder(), RoundedCornerShape(CornerRadiusPill))
                    .clickable(onClick = onOpenQueue)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = "Open Queue",
                    tint = TextSecondary,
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
                    primaryAccent = appAccent,
                    onClick = onToggleOffline
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LyricsTopBarButton(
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
            val pillShape = RoundedCornerShape(CornerRadiusPill)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(pillShape)
                    .background(if (isLyricsOpen) primaryAccent.copy(alpha = 0.16f) else Surface2)
                    .border(
                        1.dp,
                        GlassBrushes.specularBorder(if (isLyricsOpen) primaryAccent else null),
                        pillShape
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
                    tint = if (isLyricsOpen) primaryAccent else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            val pillShape = RoundedCornerShape(CornerRadiusPill)
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(if (isLyricsOpen) primaryAccent.copy(alpha = 0.16f) else Surface2)
                    .border(
                        1.dp,
                        GlassBrushes.specularBorder(if (isLyricsOpen) primaryAccent else null),
                        pillShape
                    )
                    .combinedClickable(
                        onClick = onToggleLyrics,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    )
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lyrics,
                    contentDescription = "Lyrics (Long-press for options)",
                    tint = if (isLyricsOpen) primaryAccent else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "LYRICS",
                    color = if (isLyricsOpen) primaryAccent else TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        GlassContextMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            accentHighlight = primaryAccent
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
                    GlassMenuDivider()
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
                        tint = TextSecondary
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
                            tint = TextSecondary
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
    val pillShape = RoundedCornerShape(CornerRadiusPill)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(pillShape)
            .background(if (isOfflineCached) primaryAccent.copy(alpha = 0.16f) else Surface2)
            .border(
                width = 1.dp,
                brush = GlassBrushes.specularBorder(if (isOfflineCached) primaryAccent else null),
                shape = pillShape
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
                tint = if (isOfflineCached) primaryAccent else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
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
