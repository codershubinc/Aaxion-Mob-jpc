package com.codershubinc.aaxion_mob.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Storage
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
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
fun BentoWorkspaceGrid(
    accentColor: Color,
    displayHost: String,
    isServerOnline: Boolean?,
    onNavigateToDrive: (path: String?) -> Unit,
    onNavigateToMusic: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "WORKSPACES",
            actionText = "Browse Root",
            accentColor = AccentPrimary,
            onActionClick = { onNavigateToDrive("/") }
        )

        // 2x2 Bento Grid with 12px gap
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoWorkspaceTile(
                title = "My Drive",
                subtitle = "Host filesystem & files",
                badge = "FILES",
                icon = Icons.Default.Folder,
                tint = AccentPrimary,
                onClick = { onNavigateToDrive(null) },
                modifier = Modifier.weight(1f)
            )
            BentoWorkspaceTile(
                title = "Music Library",
                subtitle = "Audio streamer & tracks",
                badge = "AUDIO",
                icon = Icons.Default.Headphones,
                tint = AccentEmerald,
                onClick = onNavigateToMusic,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoWorkspaceTile(
                title = "Storage & Hub",
                subtitle = "Disks, volumes & telemetry",
                badge = "SYSTEM",
                icon = Icons.Default.Storage,
                tint = AccentViolet,
                onClick = onNavigateToStorage,
                modifier = Modifier.weight(1f)
            )
            BentoWorkspaceTile(
                title = "Network & Host",
                subtitle = displayHost,
                badge = if (isServerOnline == true) "ACTIVE" else "OFFLINE",
                icon = Icons.Default.Dns,
                tint = if (isServerOnline == true) AccentEmerald else AccentAmber,
                onClick = onNavigateToConnectionManager,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun BentoWorkspaceTile(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.height(118.dp),
        cornerRadius = CornerRadiusCard,
        accentHighlight = tint,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Squircle Icon container + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(Surface2)
                        .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Refined micro-badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(tint.copy(alpha = 0.12f))
                        .border(0.5.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(CornerRadiusCompact))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        color = tint,
                        fontSize = 9.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    )
                }
            }

            // Bottom Row: Title, concise subtitle, and subtle chevron
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
