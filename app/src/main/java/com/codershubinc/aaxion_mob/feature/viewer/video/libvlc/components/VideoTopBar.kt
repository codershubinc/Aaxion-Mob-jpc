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
