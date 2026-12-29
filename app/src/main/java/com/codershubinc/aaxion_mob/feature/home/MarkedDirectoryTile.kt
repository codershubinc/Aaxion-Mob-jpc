package com.codershubinc.aaxion_mob.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
internal fun MarkedDirectoryTile(
    path: String,
    mediaType: DirectoryMediaType,
    isAvailable: Boolean?,
    itemCount: Int?,
    onClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showUnmarkDialog by remember { mutableStateOf(false) }

    val tileTint = when (mediaType) {
        DirectoryMediaType.MOVIES -> AccentAmber
        DirectoryMediaType.SERIES -> AccentViolet
        else -> AccentEmerald
    }

    val typeBadgeText = when (mediaType) {
        DirectoryMediaType.MOVIES -> "MOVIES"
        DirectoryMediaType.SERIES -> "SERIES"
        else -> "MEDIA"
    }

    val folderName = remember(path) {
        val clean = path.trimEnd('/')
        clean.substringAfterLast('/').ifBlank { "Root" }
    }

    val parentPath = remember(path) {
        val clean = path.trimEnd('/')
        val parent = clean.substringBeforeLast('/', "")
        if (parent.isBlank()) "/" else parent
    }

    GlassCard(
        modifier = modifier.height(118.dp),
        cornerRadius = CornerRadiusCard,
        accentHighlight = tileTint,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        onLongClick = if (onRemoveClick != null) { { showUnmarkDialog = true } } else null
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Media Type Icon & Pill Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(Surface2)
                            .border(1.dp, tileTint.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (mediaType) {
                                DirectoryMediaType.MOVIES -> Icons.Default.Movie
                                DirectoryMediaType.SERIES -> Icons.Default.Tv
                                else -> Icons.Default.Folder
                            },
                            contentDescription = typeBadgeText,
                            tint = tileTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    // Refined micro-badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusCompact))
                            .background(tileTint.copy(alpha = 0.12f))
                            .border(0.5.dp, tileTint.copy(alpha = 0.30f), RoundedCornerShape(CornerRadiusCompact))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = typeBadgeText,
                            color = tileTint,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }

                // Availability Status Indicator Pill (e.g. 15 items, 4 items)
                val statusTint = when (isAvailable) {
                    true -> AccentEmerald
                    false -> AaxionDanger
                    null -> TextTertiary
                }
                val statusText = when (isAvailable) {
                    true -> if (itemCount != null) "$itemCount items" else "ONLINE"
                    false -> "OFFLINE"
                    null -> "CHECKING"
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(statusTint.copy(alpha = 0.12f))
                        .border(0.5.dp, statusTint.copy(alpha = 0.25f), RoundedCornerShape(CornerRadiusCompact))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                        Text(
                            text = statusText,
                            color = statusTint,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Bottom Area: Folder Name and mount path in truncated monospace font
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = folderName,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = "Open Directory",
                        tint = TextTertiary,
                        modifier = Modifier.size(11.dp)
                    )
                }

                // Truncated monospace mount path e.g. /run/media/swap/HDD
                Text(
                    text = if (isAvailable == false) {
                        "Unmounted or path missing"
                    } else {
                        parentPath
                    },
                    color = if (isAvailable == false) AaxionDanger else TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showUnmarkDialog && onRemoveClick != null) {
        GlassDialog(
            onDismissRequest = { showUnmarkDialog = false },
            title = "Unmark Directory",
            accentHighlight = tileTint,
            confirmButton = {
                AaxionButton(
                    text = "Unmark",
                    onClick = {
                        showUnmarkDialog = false
                        onRemoveClick()
                    },
                    variant = AaxionButtonVariant.DANGER,
                    size = AaxionButtonSize.SM
                )
            },
            dismissButton = {
                AaxionButton(
                    text = "Cancel",
                    onClick = { showUnmarkDialog = false },
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = tileTint
                )
            }
        ) {
            Text(
                text = "Remove '$folderName' from your marked directories? This will remove its shortcut from the home screen.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}
