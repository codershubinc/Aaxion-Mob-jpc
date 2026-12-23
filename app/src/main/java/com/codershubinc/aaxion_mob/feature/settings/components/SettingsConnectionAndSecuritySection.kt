package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.ServerConnectionStatus
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun SettingsConnectionAndSecuritySection(
    resolvedServerUri: String,
    connectionStatus: ServerConnectionStatus,
    latencyMs: Long?,
    masterToken: String,
    bearerToken: String,
    lastRefreshLabel: String,
    isRefreshingToken: Boolean,
    accentColor: Color,
    onNavigateToConnectionManager: () -> Unit,
    onRefreshTokenNow: () -> Unit
) {
    val context = LocalContext.current
    var showTokensDrawer by rememberSaveable { mutableStateOf(false) }
    var showMasterToken by remember { mutableStateOf(false) }
    var showAccessToken by remember { mutableStateOf(false) }

    val routePrefix = if (ServerEndpointNormalizer.isLocalServerUri(resolvedServerUri)) "LAN" else "TUNNEL"
    val (statusText, statusColor) = when (connectionStatus) {
        ServerConnectionStatus.ONLINE_LOCAL,
        ServerConnectionStatus.ONLINE_TUNNEL -> "$routePrefix • ${latencyMs ?: 1} ms" to AccentEmerald
        ServerConnectionStatus.CHECKING -> "$routePrefix • CHECKING" to AccentAmber
        ServerConnectionStatus.OFFLINE -> "OFFLINE" to AaxionDanger
    }

    SettingsSectionHeader("CONNECTION & SECURITY")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Dns,
            iconTint = accentColor,
            title = "Server & Routes",
            subtitle = resolvedServerUri.ifBlank { "No Server Connected" },
            subtitleFont = JetBrainsMono,
            onClick = onNavigateToConnectionManager,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.CompactGap)
                ) {
                    SettingsStatusPill(
                        text = statusText,
                        color = statusColor,
                        showDot = true
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Manage server routes",
                        tint = TextTertiary,
                        modifier = Modifier.size(SettingsSpacing.ChevronSize)
                    )
                }
            }
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showTokensDrawer = !showTokensDrawer }
                .padding(
                    horizontal = SettingsSpacing.RowHorizontal,
                    vertical = SettingsSpacing.RowVertical
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                SettingsIconBadge(icon = Icons.Default.Security, tint = accentColor)
                Spacer(modifier = Modifier.width(SettingsSpacing.ItemGap))
                Column(verticalArrangement = Arrangement.spacedBy(SettingsSpacing.MicroGap / 2)) {
                    Text(
                        text = "Session Tokens",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Refreshed: $lastRefreshLabel",
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(SettingsSpacing.CompactGap))
            AaxionButton(
                text = "Refresh",
                icon = Icons.Default.Refresh,
                onClick = onRefreshTokenNow,
                variant = AaxionButtonVariant.TONAL,
                size = AaxionButtonSize.SM,
                isLoading = isRefreshingToken,
                enabled = !isRefreshingToken,
                accentColor = accentColor
            )
            Spacer(modifier = Modifier.width(SettingsSpacing.MicroGap))
            Icon(
                imageVector = if (showTokensDrawer) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (showTokensDrawer) "Hide tokens" else "Inspect tokens",
                tint = TextSecondary,
                modifier = Modifier.size(SettingsSpacing.ChevronSize)
            )
        }

        AnimatedVisibility(
            visible = showTokensDrawer,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeOut(tween(140))
        ) {
            Column {
                InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)
                TokenDisplayRow(
                    icon = Icons.Default.Lock,
                    iconTint = AccentAmber,
                    title = "Master Token",
                    tokenValue = masterToken,
                    emptyPlaceholder = "Not available",
                    isRevealed = showMasterToken,
                    accentColor = accentColor,
                    onToggleReveal = { showMasterToken = !showMasterToken },
                    onCopy = {
                        copyTextToClipboard(context, "Master Token", masterToken)
                        AaxionToast.show(context, "Master token copied to clipboard")
                    }
                )

                InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

                TokenDisplayRow(
                    icon = Icons.Default.Key,
                    iconTint = accentColor,
                    title = "Bearer Access Token",
                    tokenValue = bearerToken,
                    emptyPlaceholder = "Active session",
                    isRevealed = showAccessToken,
                    accentColor = accentColor,
                    onToggleReveal = { showAccessToken = !showAccessToken },
                    onCopy = {
                        copyTextToClipboard(context, "Bearer Access Token", bearerToken)
                        AaxionToast.show(context, "Bearer access token copied")
                    }
                )
            }
        }
    }
}

@Composable
private fun TokenDisplayRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    tokenValue: String,
    emptyPlaceholder: String,
    isRevealed: Boolean,
    accentColor: Color,
    onToggleReveal: () -> Unit,
    onCopy: () -> Unit
) {
    val formattedToken = if (tokenValue.isNotBlank()) {
        if (isRevealed) tokenValue else "••••••••••••${tokenValue.takeLast(6)}"
    } else {
        emptyPlaceholder
    }

    SettingsInfoActionRow(
        icon = icon,
        iconTint = iconTint,
        title = title,
        subtitle = formattedToken,
        subtitleFont = JetBrainsMono,
        trailing = if (tokenValue.isNotBlank()) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.MicroGap)
                ) {
                    AaxionIconButton(
                        icon = if (isRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle token visibility",
                        onClick = onToggleReveal,
                        variant = AaxionButtonVariant.GHOST,
                        size = SettingsSpacing.SmallActionSize,
                        iconSize = SettingsSpacing.SmallActionIconSize,
                        accentColor = accentColor,
                        tintOverride = TextSecondary
                    )
                    AaxionIconButton(
                        icon = Icons.Default.ContentCopy,
                        contentDescription = "Copy token",
                        onClick = onCopy,
                        variant = AaxionButtonVariant.GHOST,
                        size = SettingsSpacing.SmallActionSize,
                        iconSize = SettingsSpacing.SmallActionIconSize,
                        accentColor = accentColor,
                        tintOverride = TextSecondary
                    )
                }
            }
        } else null
    )
}
