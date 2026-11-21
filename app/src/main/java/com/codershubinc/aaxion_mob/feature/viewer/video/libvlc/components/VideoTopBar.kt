package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.AspectRatio
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Top control bar displaying video metadata, quick aspect ratio switcher,
 * audio/subtitle track toggles, and speed control.
 */
@Composable
fun VideoTopBar(
    state: VlcPlayerState,
    onBackClick: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenTracksClick: () -> Unit,
    onOpenSpeedClick: () -> Unit,
    onOpenEpisodesClick: () -> Unit = {},
    onTitleClick: () -> Unit = {},
    onScrobbleClick: () -> Unit = {},
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.85f),
                        Color.Black.copy(alpha = 0.40f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Back button + Title & Resolution
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                GlassPillIconButton(
                    onClick = onBackClick,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close player",
                    size = 38.dp,
                    iconSize = 18.dp,
                    tint = Color.White
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Black.copy(alpha = 0.52f)
                                )
                            )
                        )
                        .border(
                            0.5.dp,
                            GlassBrushes.specularBorder(Color.White.copy(alpha = 0.15f)),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(onClick = onTitleClick)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Column {
                        Text(
                            text = state.title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // IMDb Rating Badge (e.g. ★ 8.3)
                            if (!state.curatedRating.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFF5C518).copy(alpha = 0.20f))
                                        .border(0.5.dp, Color(0xFFF5C518).copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = state.curatedRating!!,
                                        color = Color(0xFFF5C518),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Curated Subtitle (Season / Year / Runtime)
                            if (!state.curatedSubtitle.isNullOrBlank()) {
                                Text(
                                    text = state.curatedSubtitle!!,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Engine Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accentColor.copy(alpha = 0.18f))
                                    .border(0.5.dp, GlassBrushes.specularBorder(accentColor), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "LIBVLC",
                                    color = accentColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (state.videoWidth > 0 && state.videoHeight > 0) {
                                val resLabel = when {
                                    state.videoWidth >= 3840 -> "4K UHD"
                                    state.videoWidth >= 1920 -> "1080p FHD"
                                    state.videoWidth >= 1280 -> "720p HD"
                                    else -> "${state.videoWidth}x${state.videoHeight}"
                                }
                                Text(
                                    text = resLabel,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Watch Library Status Pill right next to title div
                Spacer(modifier = Modifier.width(8.dp))
                WatchLibraryStatusPill(
                    state = state,
                    onClick = onScrobbleClick,
                    accentColor = accentColor
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: Control actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Episodes List Button
                GlassPillIconButton(
                    onClick = onOpenEpisodesClick,
                    icon = Icons.Default.VideoLibrary,
                    contentDescription = "Episode list (${state.episodes.size})",
                    size = 36.dp,
                    iconSize = 18.dp,
                    tint = if (state.episodes.isNotEmpty()) accentColor else Color.White,
                    accentHighlight = if (state.episodes.isNotEmpty()) accentColor else null
                )

                // Aspect Ratio Button
                GlassPillIconButton(
                    onClick = onCycleAspectRatio,
                    icon = Icons.Default.AspectRatio,
                    contentDescription = "Aspect ratio: ${state.aspectRatio.label}",
                    size = 36.dp,
                    iconSize = 18.dp,
                    tint = Color.White
                )

                // Audio & Subtitle Tracks Button
                val hasSubActive = state.selectedSubtitleTrackId != -1
                GlassPillIconButton(
                    onClick = onOpenTracksClick,
                    icon = Icons.Default.Subtitles,
                    contentDescription = "Audio and subtitle tracks",
                    size = 36.dp,
                    iconSize = 18.dp,
                    tint = if (hasSubActive) accentColor else Color.White,
                    accentHighlight = if (hasSubActive) accentColor else null
                )

                // Playback Speed Button Chip
                val hasSpeedOverride = Math.abs(state.playbackSpeed - 1.0f) > 0.05f
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(if (hasSpeedOverride) accentColor.copy(alpha = 0.20f) else Surface2)
                        .border(
                            1.dp,
                            GlassBrushes.specularBorder(if (hasSpeedOverride) accentColor else null),
                            RoundedCornerShape(CornerRadiusPill)
                        )
                        .clickable(onClick = onOpenSpeedClick)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "${state.playbackSpeed}x",
                        color = if (hasSpeedOverride) accentColor else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Compact Watch Library status badge and one-tap scrobbler pill positioned next to the video title.
 */
@Composable
private fun WatchLibraryStatusPill(
    state: VlcPlayerState,
    onClick: () -> Unit,
    accentColor: Color
) {
    val status = state.watchLibraryStatus
    if (status is WatchLibraryMediaStatus.Unconfigured) return

    val isAdded = status is WatchLibraryMediaStatus.InLibrary
    val isChecking = status is WatchLibraryMediaStatus.Checking
    val isScrobbling = state.isScrobbling
    val isError = status is WatchLibraryMediaStatus.Error

    val pillShape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(
                when {
                    isScrobbling -> Surface2.copy(alpha = 0.85f)
                    isAdded -> Color(0xFF142E1F).copy(alpha = 0.85f)
                    isError -> Color(0xFF331616).copy(alpha = 0.85f)
                    isChecking -> Surface2.copy(alpha = 0.70f)
                    else -> Color.Black.copy(alpha = 0.70f)
                }
            )
            .border(
                width = 0.8.dp,
                color = when {
                    isScrobbling -> accentColor.copy(alpha = 0.6f)
                    isAdded -> Color(0xFF2E7D32).copy(alpha = 0.65f)
                    isError -> AaxionDanger.copy(alpha = 0.6f)
                    isChecking -> GlassHairline
                    else -> AccentAmber.copy(alpha = 0.65f)
                },
                shape = pillShape
            )
            .clickable(
                enabled = !isScrobbling && !isChecking,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            when {
                isScrobbling -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = accentColor,
                        strokeWidth = 1.8.dp
                    )
                    Text(
                        text = "Adding...",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                isAdded -> {
                    val item = (status as WatchLibraryMediaStatus.InLibrary).item
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "In Watch Library",
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(13.5.dp)
                    )
                    val label = if (item.type == "series") {
                        if (item.season != null && item.episode != null) {
                            "WL • S%02dE%02d".format(item.season, item.episode)
                        } else {
                            "WL • Watching"
                        }
                    } else {
                        "WL • Watched"
                    }
                    Text(
                        text = label,
                        color = Color(0xFF81C784),
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                isChecking -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = accentColor,
                        strokeWidth = 1.8.dp
                    )
                    Text(
                        text = "WL...",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono
                    )
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = "Watch Library Offline",
                        tint = AaxionDanger,
                        modifier = Modifier.size(13.5.dp)
                    )
                    Text(
                        text = "WL Offline",
                        color = AaxionDanger,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = "Add to Watch Library",
                        tint = AccentAmber,
                        modifier = Modifier.size(13.5.dp)
                    )
                    Text(
                        text = "+ Watch Library",
                        color = AccentAmber,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
