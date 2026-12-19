package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.GestureOverlayState
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Overlay presenting HUD feedback for touch gestures:
 * Brightness level, Volume level, Horizontal seek delta, Double-tap skip ripples, and Buffering spinners.
 */
@Composable
fun VideoGestureOverlay(
    gestureState: GestureOverlayState,
    isBuffering: Boolean,
    errorMessage: String?,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // 1. Buffering Spinner
        if (isBuffering && errorMessage == null) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, GlassHairline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // 2. Error Message HUD
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .clip(RoundedCornerShape(CornerRadiusMedium))
                    .background(SurfaceModalOled.copy(alpha = 0.94f))
                    .border(1.dp, AaxionDanger.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusMedium))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Error",
                        tint = AaxionDanger,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = errorMessage,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 3. Brightness HUD (Left Side)
        if (gestureState.brightnessLevel != null) {
            val percent = (gestureState.brightnessLevel * 100).toInt()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 32.dp)
                    .clip(RoundedCornerShape(CornerRadiusHero))
                    .background(Color.Black.copy(alpha = 0.75f))
                    .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusHero))
                    .padding(horizontal = 14.dp, vertical = 18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BrightnessMedium,
                        contentDescription = "Brightness",
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )

                    // Vertical Progress Indicator
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(80.dp)
                            .clip(RoundedCornerShape(CornerRadiusBar))
                            .background(Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(gestureState.brightnessLevel.coerceIn(0f, 1f))
                                .background(accentColor)
                        )
                    }

                    Text(
                        text = "$percent%",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 4. Volume HUD (Right Side)
        if (gestureState.volumeLevel != null) {
            val fraction = gestureState.volumeLevel.coerceIn(0f, 1f)
            val percent = (fraction * 100).toInt()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 32.dp)
                    .clip(RoundedCornerShape(CornerRadiusHero))
                    .background(Color.Black.copy(alpha = 0.75f))
                    .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusHero))
                    .padding(horizontal = 14.dp, vertical = 18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (percent == 0) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Volume",
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )

                    // Vertical Progress Indicator
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(80.dp)
                            .clip(RoundedCornerShape(CornerRadiusBar))
                            .background(Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction)
                                .background(accentColor)
                        )
                    }

                    Text(
                        text = "$percent%",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 5. Seek Gesture HUD (Center)
        if (gestureState.seekTargetMs != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusCard))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusCard))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = TimeFormatHelper.formatDuration(gestureState.seekTargetMs),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    val formattedDelta = TimeFormatHelper.formatSeekDelta(gestureState.seekDeltaMs)
                    Text(
                        text = "[$formattedDelta]",
                        color = if (gestureState.seekDeltaMs >= 0) StreamerGreen else accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 6. Double Tap Skip Badge (Left or Right)
        if (gestureState.skipBadge != null) {
            val isForward = gestureState.skipBadge.isForward
            Box(
                modifier = Modifier
                    .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 48.dp)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(1.dp, GlassHairline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "${gestureState.skipBadge.seconds}s",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
