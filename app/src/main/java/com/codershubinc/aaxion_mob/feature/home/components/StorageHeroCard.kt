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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.theme.*
import java.util.Locale

/**
 * Data representation of a storage drive volume (host root or mounted external drive).
 */
private data class HomeStorageDriveItem(
    val title: String,
    val subtitleBadge: String,
    val mountPoint: String,
    val usedBytes: Long,
    val totalBytes: Long,
    val availableBytes: Long,
    val usagePercentage: Double,
    val icon: ImageVector,
    val baseTint: Color,
    val isHost: Boolean
)

/**
 * Renders all available storage drives and volumes on the home dashboard.
 * Displays the primary host system storage alongside all attached external storage devices.
 */
@Composable
fun StorageHeroCard(
    storageInfo: StorageInfoResponse?,
    isLoading: Boolean,
    accentColor: Color,
    onOpenStorageHub: () -> Unit,
    onSelectMountPoint: (String) -> Unit,
    modifier: Modifier = Modifier,
    isTablet: Boolean = false
) {
    // Resolve all available storage drives (Host root volume + all external partitions)
    val allDrives = remember(storageInfo, accentColor) {
        if (storageInfo == null) {
            emptyList()
        } else {
            val list = mutableListOf<HomeStorageDriveItem>()
            // 1. Primary Host System Drive
            list.add(
                HomeStorageDriveItem(
                    title = "System Volume",
                    subtitleBadge = "HOST",
                    mountPoint = "/",
                    usedBytes = storageInfo.used,
                    totalBytes = storageInfo.total,
                    availableBytes = storageInfo.available,
                    usagePercentage = storageInfo.usagePercentage,
                    icon = Icons.Rounded.Dns,
                    baseTint = accentColor,
                    isHost = true
                )
            )
            // 2. All Mounted External Devices / USB Drives
            storageInfo.externalDevices.orEmpty().forEach { dev ->
                val driveName = dev.device.substringAfterLast('/').ifBlank { "External Drive" }
                val fsBadge = if (dev.filesystemType.isNotBlank()) dev.filesystemType.uppercase() else "USB"
                list.add(
                    HomeStorageDriveItem(
                        title = driveName,
                        subtitleBadge = fsBadge,
                        mountPoint = dev.mountPoint.ifBlank { "/" },
                        usedBytes = dev.used,
                        totalBytes = dev.total,
                        availableBytes = dev.available,
                        usagePercentage = dev.usagePercentage,
                        icon = Icons.Rounded.Usb,
                        baseTint = StreamerOrange,
                        isHost = false
                    )
                )
            }
            list
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Command Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = "STORAGE VOLUMES",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                if (allDrives.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(0.5.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${allDrives.size} AVAILABLE",
                            color = accentColor,
                            fontSize = 8.5.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick shortcut to Storage Hub
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .clickable(onClick = onOpenStorageHub)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Storage Hub",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open Storage Hub",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Drive Tiles Display
        if (allDrives.isNotEmpty()) {
            if (isTablet && allDrives.size > 1) {
                allDrives.chunked(2).forEach { rowDrives ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowDrives.forEach { drive ->
                            StorageDriveTile(
                                drive = drive,
                                onClick = { onSelectMountPoint(drive.mountPoint) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowDrives.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                allDrives.forEach { drive ->
                    StorageDriveTile(
                        drive = drive,
                        onClick = { onSelectMountPoint(drive.mountPoint) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else if (isLoading) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CornerRadiusCard,
                accentHighlight = accentColor.copy(alpha = 0.3f),
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenStorageHub
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Syncing volume telemetry...",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CornerRadiusCard,
                accentHighlight = AccentAmber,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenStorageHub
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(Surface2)
                            .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Storage Telemetry Offline",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tap to inspect storage hubs and devices",
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual volume tile displaying status telemetry, capsule progress, and space breakdown.
 */
@Composable
private fun StorageDriveTile(
    drive: HomeStorageDriveItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeUsage = if (drive.usagePercentage.isNaN()) 0.0 else drive.usagePercentage.coerceIn(0.0, 100.0)
    val rawProgress = (safeUsage / 100.0).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "drive_progress_${drive.mountPoint}"
    )

    val healthTint = when {
        rawProgress >= 0.90f -> AaxionDanger
        rawProgress >= 0.75f -> AccentAmber
        else -> drive.baseTint
    }

    val freeBytes = if (drive.availableBytes > 0L) {
        drive.availableBytes
    } else {
        (drive.totalBytes - drive.usedBytes).coerceAtLeast(0L)
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = CornerRadiusCard,
        accentHighlight = healthTint,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header Row: Icon + Title/Badge/Mount + Usage % & Health Label
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(healthTint.copy(alpha = 0.15f))
                        .border(0.75.dp, healthTint.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = drive.icon,
                        contentDescription = drive.title,
                        tint = healthTint,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = drive.title,
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(healthTint.copy(alpha = 0.16f))
                                .border(0.5.dp, healthTint.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = drive.subtitleBadge,
                                color = healthTint,
                                fontSize = 8.5.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = drive.mountPoint,
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = String.format(Locale.US, "%.0f%%", safeUsage),
                        color = healthTint,
                        fontSize = 18.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            rawProgress >= 0.90f -> "CRITICAL"
                            rawProgress >= 0.75f -> "WARNING"
                            else -> "HEALTHY"
                        },
                        color = healthTint.copy(alpha = 0.8f),
                        fontSize = 8.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Smooth Rounded Capsule Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Surface2)
            ) {
                if (animatedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        healthTint.copy(alpha = 0.65f),
                                        healthTint
                                    )
                                )
                            )
                    )
                }
            }

            // Footer Row: Free / Total space and Used space
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${IntentUtils.formatFileSize(freeBytes)} free of ${IntentUtils.formatFileSize(drive.totalBytes)}",
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${IntentUtils.formatFileSize(drive.usedBytes)} used",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono
                )
            }
        }
    }
}

/**
 * Compact pill for volume chips. Retained for UI compatibility.
 */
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
