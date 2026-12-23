package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.ServerConnectionStatus
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerState
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionCardDivider
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun ActiveConnectionCard(
    serverState: ServerState,
    normalizedActiveUri: String,
    accent: Color,
    onPingClick: () -> Unit,
    onCopyUri: () -> Unit,
    onEditUrlClick: () -> Unit,
    onReauthenticate: (() -> Unit)?
) {
    val isLan = ServerEndpointNormalizer.isLocalServerUri(normalizedActiveUri)
    val routePrefix = if (isLan) "LAN" else "TUNNEL"
    val (statusColor, statusLabel) = when (serverState.status) {
        ServerConnectionStatus.CHECKING -> AccentAmber to "$routePrefix • CHECKING"
        ServerConnectionStatus.ONLINE_LOCAL,
        ServerConnectionStatus.ONLINE_TUNNEL -> AccentEmerald to "$routePrefix • ONLINE • ${serverState.latencyMs ?: 1} ms"
        ServerConnectionStatus.OFFLINE -> AaxionDanger to "$routePrefix • OFFLINE"
    }

    val resolvedServerName = serverState.storedDeviceName.ifBlank {
        serverState.serverTxtMetadata["device_name"].orEmpty().ifBlank {
            ServerEndpointNormalizer.extractHost(normalizedActiveUri).ifBlank { "Not Connected" }
        }
    }

    val hasUsername = serverState.storedUsername.isNotBlank()
    val hasServerId = serverState.storedDeviceId.isNotBlank()
    val needsReauth = !hasUsername || !hasServerId

    GlassCard(
        cornerRadius = CornerRadiusCard,
        accentHighlight = if (serverState.status == ServerConnectionStatus.ONLINE_LOCAL || serverState.status == ServerConnectionStatus.ONLINE_TUNNEL) AccentEmerald else accent,
        isHighlighted = true,
        contentPadding = PaddingValues(NetworkSpacing.CardPadding)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap + NetworkSpacing.MicroGap / 2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(NetworkSpacing.MicroGap / 2)
                ) {
                    Text(
                        text = "ACTIVE CONNECTION",
                        color = TextTertiary,
                        fontFamily = ModernSans,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = resolvedServerName,
                        color = TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                NetworkTagBadge(
                    text = statusLabel,
                    color = statusColor,
                    showDot = true,
                    onClick = onPingClick
                )
            }

            val urlBoxShape = RoundedCornerShape(CornerRadiusPill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(urlBoxShape)
                    .background(Surface2.copy(alpha = 0.78f))
                    .border(NetworkSpacing.BorderStandard, GlassHairline, urlBoxShape)
                    .padding(
                        start = NetworkSpacing.RowPaddingHorizontal,
                        end = NetworkSpacing.CompactGap,
                        top = NetworkSpacing.CompactGap,
                        bottom = NetworkSpacing.CompactGap
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
            ) {
                Text(
                    text = normalizedActiveUri.ifBlank { "No active server configured" },
                    color = TextPrimary,
                    style = MonoSmall,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f)
                )
                if (normalizedActiveUri.isNotBlank()) {
                    AaxionIconButton(
                        icon = Icons.Default.ContentCopy,
                        contentDescription = "Copy active server URL",
                        onClick = onCopyUri,
                        variant = AaxionButtonVariant.GHOST,
                        size = NetworkSpacing.CompactActionSize,
                        iconSize = NetworkSpacing.CompactIconSize,
                        accentColor = accent,
                        tintOverride = TextSecondary
                    )
                }
                AaxionButton(
                    text = "Edit URL",
                    icon = Icons.Default.Edit,
                    onClick = onEditUrlClick,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accent
                )
            }

            AnimatedVisibility(
                visible = serverState.status == ServerConnectionStatus.OFFLINE && !serverState.lastPingError.isNullOrBlank(),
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
                Text(
                    text = "Last error: ${serverState.lastPingError.orEmpty()}",
                    color = AaxionDanger,
                    style = MonoSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ActionCardDivider(startIndent = NetworkSpacing.MicroGap)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
                ) {
                    Icon(
                        imageVector = if (needsReauth) Icons.Default.WarningAmber else Icons.Default.Person,
                        contentDescription = null,
                        tint = if (needsReauth) AccentAmber else AccentEmerald,
                        modifier = Modifier.size(NetworkSpacing.CompactIconSize)
                    )
                    Text(
                        text = if (hasUsername) serverState.storedUsername else "Session unverified",
                        color = if (hasUsername) TextPrimary else TextSecondary,
                        fontFamily = ModernSans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = if (hasServerId) AccentEmerald else TextTertiary,
                        modifier = Modifier.size(NetworkSpacing.CompactIconSize - NetworkSpacing.MicroGap / 2)
                    )
                }

                if (needsReauth && onReauthenticate != null) {
                    AaxionButton(
                        text = if (hasUsername) "Re-auth" else "Sign In",
                        icon = Icons.AutoMirrored.Filled.Login,
                        onClick = onReauthenticate,
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        accentColor = AccentAmber
                    )
                }
            }
        }
    }
}
