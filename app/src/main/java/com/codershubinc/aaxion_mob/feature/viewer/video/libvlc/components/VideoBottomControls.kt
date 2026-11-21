package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Bottom control overlay featuring seek bar scrubber, playback controls,
 * timestamp indicators, and screen lock toggle.
 */
@Composable
fun VideoBottomControls(
    state: VlcPlayerState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekDelta: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onNextEpisode: (() -> Unit)? = null,
    onOpenEpisodes: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderScrubPositionMs by remember { mutableStateOf(0L) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.50f),
                        Color.Black.copy(alpha = 0.90f)
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Timestamp and Aspect Ratio label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val displayPosition = if (isDraggingSlider) sliderScrubPositionMs else state.currentPositionMs
                Text(
                    text = "${TimeFormatHelper.formatDuration(displayPosition)} / ${TimeFormatHelper.formatDuration(state.durationMs)}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = state.aspectRatio.label,
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Seeker Slider
            val sliderValue = if (state.durationMs > 0L) {
                val current = if (isDraggingSlider) sliderScrubPositionMs else state.currentPositionMs
                (current.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Slider(
                value = sliderValue,
                onValueChange = { fraction ->
                    isDraggingSlider = true
                    sliderScrubPositionMs = (fraction * state.durationMs).toLong()
                },
                onValueChangeFinished = {
                    onSeekTo(sliderScrubPositionMs)
                    isDraggingSlider = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = StreamerOrange,
                    activeTrackColor = StreamerOrange,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Transport Control Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Screen Lock Button
                IconButton(
                    onClick = onToggleLock,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.isLocked) StreamerOrange.copy(alpha = 0.25f)
                            else Color.White.copy(alpha = 0.10f)
                        )
                ) {
                    Icon(
                        imageVector = if (state.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (state.isLocked) "Unlock screen" else "Lock screen",
                        tint = if (state.isLocked) StreamerOrange else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Center: Rewind 10s, Large Play/Pause, Forward 10s
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Rewind 10s
                    IconButton(
                        onClick = { onSeekDelta(-10000L) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Main Play / Pause Button
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(StreamerOrange)
                            .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    // Forward 10s
                    IconButton(
                        onClick = { onSeekDelta(10000L) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Next Episode (if next episode available)
                    if (state.hasNextEpisode && onNextEpisode != null) {
                        IconButton(
                            onClick = onNextEpisode,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Next Episode",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Right: Small Interactive Episode Tile next to controllers
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (state.episodes.isNotEmpty()) StreamerOrange.copy(alpha = 0.18f)
                            else Color.White.copy(alpha = 0.10f)
                        )
                        .border(
                            0.8.dp,
                            if (state.episodes.isNotEmpty()) StreamerOrange.copy(alpha = 0.40f) else GlassHairline,
                            RoundedCornerShape(20.dp)
                        )
                        .clickable(onClick = onOpenEpisodes)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VideoLibrary,
                            contentDescription = "Open episodes",
                            tint = if (state.episodes.isNotEmpty()) StreamerOrange else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        val tileText = when {
                            state.episodes.size > 1 && state.currentEpisodeIndex >= 0 ->
                                "EP ${state.currentEpisodeIndex + 1}/${state.episodes.size}"
                            state.episodes.isNotEmpty() ->
                                "${state.episodes.size} Ep"
                            else -> "Episodes"
                        }
                        Text(
                            text = tileText,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
