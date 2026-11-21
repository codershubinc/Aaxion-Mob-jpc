package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close player",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // VLC Engine Badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(StreamerOrange.copy(alpha = 0.20f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "LIBVLC",
                                color = StreamerOrange,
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

            Spacer(modifier = Modifier.width(8.dp))

            // Right: Control actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Episodes List Button
                IconButton(
                    onClick = onOpenEpisodesClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.episodes.isNotEmpty()) StreamerOrange.copy(alpha = 0.20f)
                            else Color.White.copy(alpha = 0.10f)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = "Episode list (${state.episodes.size})",
                        tint = if (state.episodes.isNotEmpty()) StreamerOrange else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Aspect Ratio Button
                IconButton(
                    onClick = onCycleAspectRatio,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Icon(
                        imageVector = Icons.Default.AspectRatio,
                        contentDescription = "Aspect ratio: ${state.aspectRatio.label}",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Audio & Subtitle Tracks Button
                IconButton(
                    onClick = onOpenTracksClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.selectedSubtitleTrackId != -1) StreamerGreen.copy(alpha = 0.25f)
                            else Color.White.copy(alpha = 0.10f)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = "Audio and subtitle tracks",
                        tint = if (state.selectedSubtitleTrackId != -1) StreamerGreen else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Playback Speed Button Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.5.dp, GlassHairline, RoundedCornerShape(16.dp))
                ) {
                    IconButton(
                        onClick = onOpenSpeedClick,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "${state.playbackSpeed}x",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
