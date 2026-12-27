package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Bottom control overlay featuring seek bar scrubber, playback controls,
 * timestamp indicators, and screen lock toggle styled with Aaxion's native glass theme.
 */
@Composable
fun VideoBottomControls(
    state: VlcPlayerState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekDelta: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onPreviousEpisode: (() -> Unit)? = null,
    onNextEpisode: (() -> Unit)? = null,
    onOpenEpisodes: () -> Unit = {},
    accentColor: Color = LocalAccentColor.current,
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

            // Seeker Slider with active Accent Color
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
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.20f)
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
                GlassPillIconButton(
                    onClick = onToggleLock,
                    icon = if (state.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = if (state.isLocked) "Unlock screen" else "Lock screen",
                    size = 40.dp,
                    iconSize = 19.dp,
                    tint = if (state.isLocked) accentColor else Color.White,
                    accentHighlight = if (state.isLocked) accentColor else null
                )

                // Center: Prev Episode, Rewind 10s, Flagship Glass Play/Pause, Forward 10s, Next Episode
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Previous Episode (if available in directory playlist)
                    if (state.hasPreviousEpisode && onPreviousEpisode != null) {
                        GlassPillIconButton(
                            onClick = onPreviousEpisode,
                            icon = Icons.Default.SkipPrevious,
                            contentDescription = "Previous Episode",
                            size = 42.dp,
                            iconSize = 22.dp,
                            tint = Color.White
                        )
                    }

                    // Rewind 10s
                    GlassPillIconButton(
                        onClick = { onSeekDelta(-10000L) },
                        icon = Icons.Default.Replay10,
                        contentDescription = "Rewind 10 seconds",
                        size = 42.dp,
                        iconSize = 22.dp,
                        tint = Color.White
                    )

                    // Flagship Primary Glass Play / Pause Button (circular when playing, rounded corner when paused/other)
                    val playInteractionSource = remember { MutableInteractionSource() }
                    val isPlayPressed by playInteractionSource.collectIsPressedAsState()
                    val playScale by animateFloatAsState(
                        targetValue = if (isPlayPressed) 0.92f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "play_btn_scale"
                    )
                    val playCornerRadius by animateDpAsState(
                        targetValue = if (state.isPlaying) CornerRadiusSheetLarge else CornerRadiusMedium,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "video_play_corner_radius"
                    )
                    val playShape = RoundedCornerShape(playCornerRadius)

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(playShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        accentColor,
                                        accentColor.copy(alpha = 0.85f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                GlassBrushes.specularBorder(Color.White.copy(alpha = 0.35f)),
                                playShape
                            )
                            .clickable(
                                interactionSource = playInteractionSource,
                                indication = ripple(color = Color.White),
                                onClick = onTogglePlayPause
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Forward 10s
                    GlassPillIconButton(
                        onClick = { onSeekDelta(10000L) },
                        icon = Icons.Default.Forward10,
                        contentDescription = "Forward 10 seconds",
                        size = 42.dp,
                        iconSize = 22.dp,
                        tint = Color.White
                    )

                    // Next Episode (if available in directory playlist)
                    if (state.hasNextEpisode && onNextEpisode != null) {
                        GlassPillIconButton(
                            onClick = onNextEpisode,
                            icon = Icons.Default.SkipNext,
                            contentDescription = "Next Episode",
                            size = 42.dp,
                            iconSize = 22.dp,
                            tint = Color.White
                        )
                    }
                }

                // Right: Context-aware Series Episodes or Movie Showcase Tile
                val hasItems = state.episodes.isNotEmpty()
                val isSeries = state.isSeriesContext
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(if (hasItems) accentColor.copy(alpha = 0.16f) else GlassSurfaceTint)
                        .border(
                            1.dp,
                            GlassBrushes.specularBorder(if (hasItems) accentColor else null),
                            RoundedCornerShape(CornerRadiusPill)
                        )
                        .clickable(onClick = onOpenEpisodes)
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isSeries) Icons.Default.VideoLibrary else Icons.Default.Movie,
                            contentDescription = if (isSeries) "Open episodes" else "Open movies",
                            tint = if (hasItems) accentColor else TextSlateLight,
                            modifier = Modifier.size(15.dp)
                        )
                        val tileText = when {
                            isSeries && state.episodes.size > 1 && state.currentEpisodeIndex >= 0 ->
                                "EP ${state.currentEpisodeIndex + 1}/${state.episodes.size}"
                            isSeries && hasItems ->
                                "${state.episodes.size} Ep"
                            isSeries -> "Episodes"
                            hasItems -> "${state.episodes.size} ${if (state.episodes.size == 1) "Movie" else "Movies"}"
                            else -> "Movies"
                        }
                        Text(
                            text = tileText,
                            color = if (hasItems) TextPrimary else TextSecondary,
                            fontSize = 11.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
