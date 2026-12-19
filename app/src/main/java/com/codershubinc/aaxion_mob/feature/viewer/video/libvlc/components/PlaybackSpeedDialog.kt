package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.PlaybackSpeed
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Modal dialog for selecting video playback rate / speed, styled with Aaxion's glass theme.
 */
@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current
) {
    val dialogShape = RoundedCornerShape(CornerRadiusSearchPill)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .clip(dialogShape)
                .background(GlassBrushes.elevatedPopupSurface(accentColor))
                .border(1.dp, GlassBrushes.specularBorder(accentColor.copy(alpha = 0.35f)), dialogShape)
                .padding(20.dp)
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
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Playback Speed",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    GlassPillIconButton(
                        onClick = onDismiss,
                        icon = Icons.Default.Close,
                        contentDescription = "Close dialog",
                        size = 30.dp,
                        iconSize = 16.dp,
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Speeds Grid (2 columns)
                val speeds = PlaybackSpeed.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in speeds.indices step 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val speed1 = speeds[i]
                            val isSelected1 = Math.abs(speed1.speed - currentSpeed) < 0.05f
                            SpeedChip(
                                label = speed1.label,
                                isSelected = isSelected1,
                                accentColor = accentColor,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onSelectSpeed(speed1.speed)
                                    onDismiss()
                                }
                            )

                            if (i + 1 < speeds.size) {
                                val speed2 = speeds[i + 1]
                                val isSelected2 = Math.abs(speed2.speed - currentSpeed) < 0.05f
                                SpeedChip(
                                    label = speed2.label,
                                    isSelected = isSelected2,
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSelectSpeed(speed2.speed)
                                        onDismiss()
                                    }
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedChip(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(CornerRadiusPill))
            .background(
                if (isSelected) accentColor.copy(alpha = 0.20f)
                else Surface2
            )
            .border(
                width = if (isSelected) 1.dp else 0.5.dp,
                brush = GlassBrushes.specularBorder(if (isSelected) accentColor else null),
                shape = RoundedCornerShape(CornerRadiusPill)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected) accentColor else Color.White,
            fontSize = 13.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
