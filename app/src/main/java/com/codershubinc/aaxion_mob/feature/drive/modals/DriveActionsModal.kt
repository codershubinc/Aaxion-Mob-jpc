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
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

/**
 * Obsidian three-dot options sheet for the Drive top bar.
 * Houses actions moved off Row 1 plus folder sharing, anonymous uploads, and active links management.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveActionsModal(
    currentPath: String,
    isGridView: Boolean,
    canWriteFiles: Boolean,
    canReadShare: Boolean,
    canWriteShare: Boolean,
    onDismiss: () -> Unit,
    onNewFolder: () -> Unit,
    onUploadFiles: () -> Unit,
    onCopyPath: () -> Unit,
    onRefresh: () -> Unit,
    onToggleView: () -> Unit,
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
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "DRIVE OPTIONS",
                        color = accent,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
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
                    contentDescription = "Close Drive options",
                    size = 34.dp,
                    iconSize = 16.dp,
                    tint = TextSecondary,
                    accentHighlight = accent
                )
            }

            if (canReadShare || (canWriteShare && canWriteFiles)) {
                DriveSectionLabel("SHARING & GUEST ACCESS")
                InsetGroupedGlassCard {
                    var added = false
                    if (canWriteShare && canWriteFiles) {
                        DriveActionRow(
                            title = "Anonymous Upload Link",
                            subtitle = "File limit, expiry & auto 4-digit PIN",
                            icon = Icons.Default.UploadFile,
                            tint = AccentEmerald,
                            onClick = {
                                onDismiss()
                                onAnonymousUploadLink()
                            }
                        )
                        added = true
                    }
                    if (canReadShare) {
                        if (added) InsetGlassDivider(startIndent = 56.dp)
                        DriveActionRow(
                            title = "Share Folder or Select Files",
                            subtitle = "Pick ticked files or entire folder with expiry",
                            icon = Icons.Default.FolderShared,
                            tint = accent,
                            onClick = {
                                onDismiss()
                                onShareDirOrFiles()
                            }
                        )
                        added = true
                    }
                    if (added) InsetGlassDivider(startIndent = 56.dp)
                    DriveActionRow(
                        title = "Active Links & Uploads",
                        subtitle = "Check remaining slots, copy links or revoke",
                        icon = Icons.Default.Link,
                        tint = TextSecondary,
                        onClick = {
                            onDismiss()
                            onManageActiveLinks()
                        }
                    )
                }
            }

            DriveSectionLabel("FOLDER ACTIONS")
            InsetGroupedGlassCard {
                var added = false
                if (canWriteFiles) {
                    DriveActionRow(
                        title = "New Folder",
                        subtitle = "Create a subfolder here",
                        icon = Icons.Default.CreateNewFolder,
                        tint = accent,
                        onClick = {
                            onDismiss()
                            onNewFolder()
                        }
                    )
                    InsetGlassDivider(startIndent = 56.dp)
                    DriveActionRow(
                        title = "Upload Files",
                        subtitle = "Upload directly from this device",
                        icon = Icons.Default.CloudUpload,
                        tint = AccentEmerald,
                        onClick = {
                            onDismiss()
                            onUploadFiles()
                        }
                    )
                    added = true
                }
                if (added) InsetGlassDivider(startIndent = 56.dp)
                DriveActionRow(
                    title = "Copy Folder Path",
                    subtitle = "Copy current path to clipboard",
                    icon = Icons.Default.ContentCopy,
                    tint = TextSecondary,
                    onClick = {
                        onDismiss()
                        onCopyPath()
                    }
                )
                InsetGlassDivider(startIndent = 56.dp)
                DriveActionRow(
                    title = "Refresh",
                    subtitle = "Reload directory listing",
                    icon = Icons.Default.Refresh,
                    tint = TextSecondary,
                    onClick = {
                        onDismiss()
                        onRefresh()
                    }
                )
            }

            DriveSectionLabel("VIEW & STORAGE")
            InsetGroupedGlassCard {
                DriveActionRow(
                    title = if (isGridView) "Switch to List View" else "Switch to Grid View",
                    subtitle = "Currently showing ${if (isGridView) "grid" else "list"} layout",
                    icon = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    tint = accent,
                    onClick = {
                        onDismiss()
                        onToggleView()
                    }
                )
                InsetGlassDivider(startIndent = 56.dp)
                DriveActionRow(
                    title = "Switch Storage Volume",
                    subtitle = "Jump between drives or allowed folders",
                    icon = Icons.Default.Dns,
                    tint = TextSecondary,
                    onClick = {
                        onDismiss()
                        onSwitchVolume()
                    }
                )
                if (onOpenConnectionManager != null) {
                    InsetGlassDivider(startIndent = 56.dp)
                    DriveActionRow(
                        title = "Connection & Server",
                        subtitle = "Inspect LAN/Tunnel routes or switch host",
                        icon = Icons.Default.Router,
                        tint = TextSecondary,
                        onClick = {
                            onDismiss()
                            onOpenConnectionManager()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DriveSectionLabel(text: String) {
    Text(
        text = text,
        color = TextTertiary,
        fontFamily = JetBrainsMono,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun DriveActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val badgeShape = RoundedCornerShape(CornerRadiusSmall)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(badgeShape)
                .background(tint.copy(alpha = 0.14f))
                .border(0.75.dp, tint.copy(alpha = 0.35f), badgeShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = TextTertiary,
                fontFamily = ModernSans,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}
