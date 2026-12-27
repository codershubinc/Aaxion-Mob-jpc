package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Modal dialog for selecting video playback rate / speed, styled with Aaxion Obsidian Flagship tokens.
 */
@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current
) {
    val dialogShape = RoundedCornerShape(CornerRadiusModal)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 380.dp)
                .clip(dialogShape)
                .background(SurfaceModalOled)
                .border(1.dp, GlassBrushes.modalTopLitBorder(), dialogShape)
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Playback Speed",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close dialog",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = 28.dp,
                        iconSize = 14.dp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Speeds Grid (2 columns) using AaxionButton
                val speeds = PlaybackSpeed.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in speeds.indices step 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val speed1 = speeds[i]
                            val isSelected1 = Math.abs(speed1.speed - currentSpeed) < 0.05f
                            AaxionButton(
                                text = speed1.label,
                                onClick = {
                                    onSelectSpeed(speed1.speed)
                                    onDismiss()
                                },
                                variant = AaxionButtonVariant.SECONDARY,
                                size = AaxionButtonSize.MD,
                                active = isSelected1,
                                accentColor = accentColor,
                                fullWidth = true,
                                modifier = Modifier.weight(1f)
                            )

                            if (i + 1 < speeds.size) {
                                val speed2 = speeds[i + 1]
                                val isSelected2 = Math.abs(speed2.speed - currentSpeed) < 0.05f
                                AaxionButton(
                                    text = speed2.label,
                                    onClick = {
                                        onSelectSpeed(speed2.speed)
                                        onDismiss()
                                    },
                                    variant = AaxionButtonVariant.SECONDARY,
                                    size = AaxionButtonSize.MD,
                                    active = isSelected2,
                                    accentColor = accentColor,
                                    fullWidth = true,
                                    modifier = Modifier.weight(1f)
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
