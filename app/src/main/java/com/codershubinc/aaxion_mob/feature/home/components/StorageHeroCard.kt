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
import androidx.compose.material.icons.rounded.Folder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.AccessibleDirDto
import com.codershubinc.aaxion_mob.core.model.AccessibleDirsResponse
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.*
import java.util.Locale

private data class HomeStorageDriveItem(
    val title: String,
    val mountPoint: String,
    val usedBytes: Long,
    val totalBytes: Long,
    val availableBytes: Long,
    val usagePercentage: Double,
    val icon: ImageVector,
    val baseTint: Color
)

/**
 * Simplified, compact storage volumes card displaying host & mounted external drives.
 */
@Composable
fun StorageHeroCard(
    storageInfo: StorageInfoResponse?,
    isLoading: Boolean,
    accentColor: Color,
    onOpenStorageHub: () -> Unit,
    onSelectMountPoint: (String) -> Unit,
    modifier: Modifier = Modifier,
    isTablet: Boolean = false,
    accessibleDirs: AccessibleDirsResponse? = null
) {
    val showAccessibleDirs = accessibleDirs != null && (
        accessibleDirs.restricted ||
            (storageInfo == null && accessibleDirs.directories.isNotEmpty())
        )
    val allDrives = remember(storageInfo, accentColor) {
        if (storageInfo == null) {
            emptyList()
        } else {
            val list = mutableListOf<HomeStorageDriveItem>()
            list.add(
                HomeStorageDriveItem(
                    title = "System Volume",
                    mountPoint = "/",
                    usedBytes = storageInfo.used,
                    totalBytes = storageInfo.total,
                    availableBytes = storageInfo.available,
                    usagePercentage = storageInfo.usagePercentage,
                    icon = Icons.Rounded.Dns,
                    baseTint = accentColor
                )
            )
            storageInfo.externalDevices.orEmpty().forEach { dev ->
                val driveName = dev.displayName
                list.add(
                    HomeStorageDriveItem(
                        title = driveName,
                        mountPoint = dev.mountPoint.ifBlank { "/" },
                        usedBytes = dev.used,
                        totalBytes = dev.total,
                        availableBytes = dev.available,
                        usagePercentage = dev.usagePercentage,
                        icon = Icons.Rounded.Usb,
                        baseTint = StreamerOrange
                    )
                )
            }
            list
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (showAccessibleDirs) "ACCESSIBLE DIRECTORIES" else "STORAGE VOLUMES",
                color = TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )

            if (!showAccessibleDirs) {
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
        }

        InsetGroupedGlassCard(accentHighlight = accentColor) {
            when {
                showAccessibleDirs -> {
                    val dirs = accessibleDirs!!.directories
                    if (!accessibleDirs.canReadFiles || dirs.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (!accessibleDirs.canReadFiles) {
                                    "You don't have permission to browse directories."
                                } else {
                                    "No accessible directories assigned."
                                },
                                color = TextTertiary,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        dirs.forEachIndexed { index, dir ->
                            if (index > 0) {
                                InsetGlassDivider(startIndent = 54.dp)
                            }
                            AccessibleDirTileRow(
                                dir = dir,
                                accentColor = accentColor,
                                onClick = { onSelectMountPoint(dir.path) }
                            )
                        }
                    }
                }
                allDrives.isNotEmpty() -> {
                    allDrives.forEachIndexed { index, drive ->
                        if (index > 0) {
                            InsetGlassDivider(startIndent = 54.dp)
                        }
                        CompactStorageDriveRow(
                            drive = drive,
                            onClick = { onSelectMountPoint(drive.mountPoint) }
                        )
                    }
                }
                isLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Syncing storage...",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenStorageHub)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Storage telemetry unavailable • Tap to inspect",
                            color = TextTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessibleDirTileRow(
    dir: AccessibleDirDto,
    accentColor: Color,
    onClick: () -> Unit
) {
    val tint = if (!dir.exists) AaxionDanger else if (dir.canWrite) AccentEmerald else accentColor
    val accessLabel = when {
        !dir.exists -> "MISSING"
        dir.canWrite -> "R/W"
        else -> "READ"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = dir.exists, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(CornerRadiusBadgeMedium))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = dir.name,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dir.name.ifBlank { dir.path },
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dir.path,
                color = TextTertiary,
                fontSize = 10.5.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(CornerRadiusPill))
                .background(tint.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = accessLabel,
                color = tint,
                fontSize = 10.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CompactStorageDriveRow(
    drive: HomeStorageDriveItem,
    onClick: () -> Unit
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

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(CornerRadiusBadgeMedium))
                .background(healthTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = drive.icon,
                contentDescription = drive.title,
                tint = healthTint,
                modifier = Modifier.size(17.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = drive.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${IntentUtils.formatFileSize(freeBytes)} free / ${IntentUtils.formatFileSize(drive.totalBytes)}",
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    fontFamily = JetBrainsMono
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Surface2)
            ) {
                if (animatedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(healthTint)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = String.format(Locale.US, "%.0f%%", safeUsage),
            color = healthTint,
            fontSize = 12.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold
        )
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
