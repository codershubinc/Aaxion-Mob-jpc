package com.codershubinc.aaxion_mob.feature.drive.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.designsystem.GlassModalBottomSheet
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Simplified Obsidian three-dot sheet for Drive:
 * quick-access icon bar on top plus one compact grouped menu below.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveActionsModal(
    currentPath: String,
    isGridView: Boolean,
    showHidden: Boolean,
    canWriteFiles: Boolean,
    canReadShare: Boolean,
    canWriteShare: Boolean,
    canReadHidden: Boolean,
    onDismiss: () -> Unit,
    onNewFolder: () -> Unit,
    onUploadFiles: () -> Unit,
    onCopyPath: () -> Unit,
    onRefresh: () -> Unit,
    onToggleView: () -> Unit,
    onToggleHidden: () -> Unit,
    onSwitchVolume: () -> Unit,
    onOpenConnectionManager: (() -> Unit)?,
    onAnonymousUploadLink: () -> Unit,
    onShareDirOrFiles: () -> Unit,
    onManageActiveLinks: () -> Unit
) {
    val accent = LocalAccentColor.current
    val folderName = currentPath.trimEnd('/').substringAfterLast('/').ifBlank { "Root" }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        accentHighlight = accent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = folderName,
                        color = TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentPath.ifBlank { "/" },
                        color = TextTertiary,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis
                    )
                }
                GlassPillIconButton(
                    onClick = onDismiss,
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    size = 32.dp,
                    iconSize = 15.dp,
                    tint = TextSecondary,
                    accentHighlight = accent
                )
            }

            // Quick-access icon bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canWriteFiles) {
                    QuickActionTile(
                        label = "Upload",
                        icon = Icons.Default.CloudUpload,
                        tint = AccentEmerald,
                        onClick = {
                            onDismiss()
                            onUploadFiles()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = "Folder",
                        icon = Icons.Default.CreateNewFolder,
                        tint = accent,
                        onClick = {
                            onDismiss()
                            onNewFolder()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (canReadShare) {
                    QuickActionTile(
                        label = "Share",
                        icon = Icons.Default.FolderShared,
                        tint = accent,
                        onClick = {
                            onDismiss()
                            onShareDirOrFiles()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                QuickActionTile(
                    label = "Refresh",
                    icon = Icons.Default.Refresh,
                    tint = TextSecondary,
                    onClick = {
                        onDismiss()
                        onRefresh()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Single compact grouped list
            InsetGroupedGlassCard {
                var hasPrevious = false
                @Composable
                fun addDivider() {
                    if (hasPrevious) InsetGlassDivider(startIndent = 48.dp)
                    hasPrevious = true
                }

                if (canWriteShare && canWriteFiles) {
                    addDivider()
                    CompactDriveRow(
                        title = "Guest Upload Link",
                        icon = Icons.Default.UploadFile,
                        tint = AccentEmerald,
                        onClick = {
                            onDismiss()
                            onAnonymousUploadLink()
                        }
                    )
                }
                if (canReadShare || (canWriteShare && canWriteFiles)) {
                    addDivider()
                    CompactDriveRow(
                        title = "Active Links",
                        icon = Icons.Default.Link,
                        tint = TextSecondary,
                        onClick = {
                            onDismiss()
                            onManageActiveLinks()
                        }
                    )
                }
                addDivider()
                CompactDriveRow(
                    title = if (isGridView) "List View" else "Grid View",
                    icon = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    tint = accent,
                    onClick = {
                        onDismiss()
                        onToggleView()
                    }
                )
                if (canReadHidden) {
                    addDivider()
                    CompactDriveRow(
                        title = if (showHidden) "Hide Hidden" else "Show Hidden",
                        icon = if (showHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        tint = if (showHidden) accent else TextSecondary,
                        onClick = {
                            onDismiss()
                            onToggleHidden()
                        }
                    )
                }
                addDivider()
                CompactDriveRow(
                    title = "Copy Path",
                    icon = Icons.Default.ContentCopy,
                    tint = TextSecondary,
                    onClick = {
                        onDismiss()
                        onCopyPath()
                    }
                )
                addDivider()
                CompactDriveRow(
                    title = "Storage Volume",
                    icon = Icons.Default.Dns,
                    tint = TextSecondary,
                    onClick = {
                        onDismiss()
                        onSwitchVolume()
                    }
                )
                if (onOpenConnectionManager != null) {
                    addDivider()
                    CompactDriveRow(
                        title = "Connection",
                        icon = Icons.Default.Router,
                        tint = TextSecondary,
                        onClick = {
                            onDismiss()
                            onOpenConnectionManager()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusMedium)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Surface2)
            .border(0.75.dp, GlassHairline, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = TextPrimary,
            fontFamily = ModernSans,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactDriveRow(
    title: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val badgeShape = RoundedCornerShape(CornerRadiusSmall)
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(badgeShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontFamily = ModernSans,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}
