package com.codershubinc.aaxion_mob.feature.home.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.util.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.theme.*
import java.util.Locale

@Composable
fun StorageHeroCard(
    storageInfo: StorageInfoResponse?,
    isLoading: Boolean,
    accentColor: Color,
    onOpenStorageHub: () -> Unit,
    onSelectMountPoint: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val usagePct = storageInfo?.usagePercentage ?: 0.0
    val rawProgress = (usagePct / 100.0).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "hero_storage_bar"
    )

    val healthTint = when {
        rawProgress >= 0.90f -> AaxionDanger
        rawProgress >= 0.75f -> AccentAmber
        else -> AccentPrimary
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = CornerRadiusCard,
        accentHighlight = healthTint,
        contentPadding = PaddingValues(16.dp),
        onClick = onOpenStorageHub
    ) {
        // Top Row: Icon, Storage Summary & Big Percentage
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(Surface2)
                        .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = AccentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "System Storage",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (storageInfo != null) {
                            "${IntentUtils.formatFileSize(storageInfo.available)} available of ${IntentUtils.formatFileSize(storageInfo.total)}"
                        } else if (isLoading) {
                            "Syncing volume telemetry..."
                        } else {
                            "Tap to inspect storage volumes"
                        },
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            if (storageInfo != null) {
                Text(
                    text = String.format(Locale.US, "%.0f%%", storageInfo.usagePercentage),
                    color = healthTint,
                    fontSize = 20.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            } else if (isLoading) {
                CircularProgressIndicator(
                    color = AccentPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Smooth Segmented Progress Bar
        val extDevices = storageInfo?.externalDevices ?: emptyList()
        val hasExt = extDevices.isNotEmpty()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(Surface2)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Host system progress segment
                val hostWeight = if (hasExt) 0.65f else 1.0f
                Box(
                    modifier = Modifier
                        .weight(hostWeight)
                        .fillMaxHeight()
                        .padding(end = if (hasExt) 2.dp else 0.dp)
                        .clip(CircleShape)
                        .background(Surface2)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(AccentPrimary.copy(alpha = 0.65f), AccentPrimary)
                                )
                            )
                    )
                }

                // External storage segment (amber)
                if (hasExt) {
                    val firstExt = extDevices.first()
                    val extUsage = (firstExt.usagePercentage / 100.0).toFloat().coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Surface2)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(extUsage)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(AccentAmber.copy(alpha = 0.65f), AccentAmber)
                                    )
                                )
                        )
                    }
                }
            }
        }

        // Interactive volume pills below: Host (/) 72% in blue, sda1 36% in amber
        if (storageInfo != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VolumeQuickPill(
                    label = "Host (/)",
                    usedPct = String.format(Locale.US, "%.0f%%", storageInfo.usagePercentage),
                    icon = Icons.Default.Folder,
                    tint = AccentPrimary,
                    onClick = { onSelectMountPoint("/") }
                )

                storageInfo.externalDevices?.take(2)?.forEach { ext ->
                    val name = ext.device.substringAfterLast('/').ifBlank { "sda1" }
                    VolumeQuickPill(
                        label = name,
                        usedPct = String.format(Locale.US, "%.0f%%", ext.usagePercentage),
                        icon = Icons.Default.Usb,
                        tint = AccentAmber,
                        onClick = { onSelectMountPoint(ext.mountPoint.ifBlank { "/" }) }
                    )
                }
            }
        }
    }
}

@Composable
fun VolumeQuickPill(
    label: String,
    usedPct: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(CornerRadiusPill))
            .background(Surface2)
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = usedPct,
            color = tint,
            fontSize = 11.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold
        )
    }
}
