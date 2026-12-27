package com.codershubinc.aaxion_mob.feature.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*
import java.util.Locale

@Composable
fun HomeHeaderBar(
    greeting: String,
    displayHost: String,
    isServerOnline: Boolean?,
    serverLatencyMs: Long?,
    accentColor: Color,
    showSidebarToggle: Boolean = false,
    onToggleSidebar: (() -> Unit)? = null,
    onNavigateToConnectionManager: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when (isServerOnline) {
        true -> AccentEmerald
        false -> AaxionDanger
        null -> TextTertiary
    }
    val latencyLabel = when (isServerOnline) {
        true -> if (serverLatencyMs != null) "${serverLatencyMs}ms" else "online"
        false -> "offline"
        null -> "checking..."
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // Compact greeting: 11px uppercase tracked muted text
            Text(
                text = greeting.uppercase(Locale.US),
                color = TextTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp
            )
            Spacer(modifier = Modifier.height(2.dp))

            // Bold title: "Aaxion Hub" with brand emblem and optional Show Sidebar button
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = showSidebarToggle && onToggleSidebar != null,
                    enter = expandHorizontally() + fadeIn(),
                    exit = shrinkHorizontally() + fadeOut()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassPillIconButton(
                            onClick = { onToggleSidebar?.invoke() },
                            icon = Icons.Default.Menu,
                            contentDescription = "Show Sidebar",
                            size = 34.dp,
                            iconSize = 18.dp,
                            tint = accentColor,
                            accentHighlight = accentColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Image(
                    painter = painterResource(id = R.drawable.aaxion_logo),
                    contentDescription = "Aaxion",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Aaxion Hub",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            // Inline live status pill (● aaxioncdn.codershubinc.com + 770ms in monospace emerald badge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(Surface2)
                    .border(
                        width = 1.dp,
                        color = GlassHairline,
                        shape = RoundedCornerShape(CornerRadiusPill)
                    )
                    .clickable(onClick = onNavigateToConnectionManager)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                // Live status dot
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                // Host text
                Text(
                    text = displayHost,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                // Monospace emerald badge for latency
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(AccentEmerald.copy(alpha = 0.16f))
                        .border(0.5.dp, AccentEmerald.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusCompact))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = latencyLabel,
                        color = AccentEmerald,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right side: Quick Refresh and Settings icon buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPillIconButton(
                onClick = onRefresh,
                icon = Icons.Default.Refresh,
                contentDescription = "Refresh Telemetry",
                size = 38.dp,
                iconSize = 18.dp,
                tint = TextSecondary,
                accentHighlight = accentColor
            )

            GlassPillIconButton(
                onClick = onNavigateToSettings,
                icon = Icons.Default.Settings,
                contentDescription = "Settings",
                size = 38.dp,
                iconSize = 18.dp,
                tint = TextSecondary,
                accentHighlight = accentColor
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    accentColor: Color = AccentPrimary,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = TextTertiary,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                color = accentColor,
                fontSize = 12.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusCompact))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

