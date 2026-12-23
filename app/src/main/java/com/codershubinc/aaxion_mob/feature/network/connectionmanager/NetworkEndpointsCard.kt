package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.CheckedServerEndpoint
import com.codershubinc.aaxion_mob.core.server.ResolvedDiscoveryCandidate
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun DiscoveredCheckedIpsCard(
    checkedEndpoints: List<CheckedServerEndpoint>,
    uncheckedDiscoveredUris: List<String>,
    discoveredRoutes: Map<String, ResolvedDiscoveryCandidate>,
    normalizedActiveUri: String,
    savedTunnelUri: String,
    isCheckingEndpoints: Boolean,
    isScanningLan: Boolean,
    isSwitchingServer: Boolean,
    accent: Color,
    onUseEndpoint: (String) -> Unit,
    onConfigureTunnelClick: () -> Unit
) {
    val tunnelAlreadyListed = remember(checkedEndpoints, uncheckedDiscoveredUris, savedTunnelUri) {
        savedTunnelUri.isNotBlank() && (
            checkedEndpoints.any { it.uri.equals(savedTunnelUri, ignoreCase = true) } ||
                uncheckedDiscoveredUris.any { it.equals(savedTunnelUri, ignoreCase = true) }
            )
    }
    val totalEndpoints = checkedEndpoints.size + uncheckedDiscoveredUris.size + if (tunnelAlreadyListed) 0 else 1

    GlassCard(
        cornerRadius = CornerRadiusCard,
        contentPadding = PaddingValues(NetworkSpacing.CardPadding)
    ) {
        Column(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = AccentEmerald,
                        modifier = Modifier.size(NetworkSpacing.CompactIconSize)
                    )
                    Text(
                        text = "ENDPOINTS & ROUTES ($totalEndpoints)",
                        color = TextTertiary,
                        fontFamily = ModernSans,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                Text(
                    text = when {
                        isCheckingEndpoints -> "Probing..."
                        isScanningLan -> "Scanning..."
                        else -> "Auto-watch"
                    },
                    color = if (isCheckingEndpoints || isScanningLan) accent else AccentEmerald,
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp
                )
            }

            if (checkedEndpoints.isEmpty() && uncheckedDiscoveredUris.isEmpty()) {
                Text(
                    text = "Listening on _aaxion._tcp.local. Tap Refresh or Scan & Failover to probe LAN endpoints.",
                    color = TextSecondary,
                    fontFamily = ModernSans,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            checkedEndpoints.forEachIndexed { idx, ep ->
                val isTunnelRow = ep.interfaceType.equals("tunnel", ignoreCase = true) ||
                    (savedTunnelUri.isNotBlank() && ep.uri.equals(savedTunnelUri, ignoreCase = true))
                CheckedEndpointRow(
                    rank = idx + 1,
                    endpoint = ep,
                    isActive = ep.uri.equals(normalizedActiveUri, ignoreCase = true),
                    isFallbackTunnelRow = isTunnelRow && (savedTunnelUri.isBlank() || ep.uri.equals(savedTunnelUri, ignoreCase = true)),
                    accent = accent,
                    enabled = !isSwitchingServer,
                    onUseEndpoint = { onUseEndpoint(ep.uri) },
                    onConfigureTunnelClick = onConfigureTunnelClick
                )
            }

            uncheckedDiscoveredUris.forEach { uri ->
                val route = discoveredRoutes[uri]
                val isTunnel = savedTunnelUri.isNotBlank() && uri.equals(savedTunnelUri, ignoreCase = true)
                val ifaceType = route?.interfaceType.orEmpty().ifBlank {
                    if (isTunnel || !ServerEndpointNormalizer.isLocalServerUri(uri)) "tunnel" else ""
                }
                val title = formatRouteDisplayName(
                    interfaceName = route?.interfaceName.orEmpty(),
                    interfaceType = ifaceType,
                    fallbackHost = ServerEndpointNormalizer.extractHost(uri)
                )
                val isActive = uri.equals(normalizedActiveUri, ignoreCase = true)
                EndpointItemRow(
                    title = title,
                    subtitle = uri,
                    badge = if (isActive) "ACTIVE" else "FOUND",
                    badgeColor = if (isActive) AccentEmerald else accent,
                    icon = routeDisplayIcon(ifaceType, isActive),
                    isActive = isActive,
                    accent = accent,
                    trailingSecondary = if (isTunnel) {
                        {
                            TunnelSettingsIconButton(accent = accent, onClick = onConfigureTunnelClick)
                        }
                    } else null,
                    trailingPrimary = {
                        EndpointActionButton(
                            label = if (isActive) "Connected" else "Use",
                            isActive = isActive,
                            accent = accent,
                            enabled = !isSwitchingServer,
                            onClick = { onUseEndpoint(uri) }
                        )
                    }
                )
            }

            if (!tunnelAlreadyListed) {
                val isTunnelConfigured = savedTunnelUri.isNotBlank()
                val isTunnelActive = isTunnelConfigured && savedTunnelUri.equals(normalizedActiveUri, ignoreCase = true)
                EndpointItemRow(
                    title = "Fallback Tunnel",
                    subtitle = if (isTunnelConfigured) savedTunnelUri else "Not configured • tap settings to add HTTPS URL",
                    badge = when {
                        isTunnelActive -> "ACTIVE"
                        isTunnelConfigured -> "CONFIGURED"
                        else -> "NOT SET"
                    },
                    badgeColor = when {
                        isTunnelActive -> AccentEmerald
                        isTunnelConfigured -> accent
                        else -> TextTertiary
                    },
                    icon = routeDisplayIcon("tunnel", isTunnelActive),
                    isActive = isTunnelActive,
                    accent = accent,
                    trailingSecondary = {
                        TunnelSettingsIconButton(accent = accent, onClick = onConfigureTunnelClick)
                    },
                    trailingPrimary = {
                        if (isTunnelConfigured) {
                            EndpointActionButton(
                                label = if (isTunnelActive) "Connected" else "Use",
                                isActive = isTunnelActive,
                                accent = accent,
                                enabled = !isSwitchingServer,
                                onClick = { onUseEndpoint(savedTunnelUri) }
                            )
                        } else {
                            EndpointActionButton(
                                label = "Set",
                                isActive = false,
                                accent = accent,
                                enabled = true,
                                onClick = onConfigureTunnelClick
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CheckedEndpointRow(
    rank: Int,
    endpoint: CheckedServerEndpoint,
    isActive: Boolean,
    isFallbackTunnelRow: Boolean,
    accent: Color,
    enabled: Boolean,
    onUseEndpoint: () -> Unit,
    onConfigureTunnelClick: () -> Unit
) {
    val badgeColor = when {
        endpoint.isReachable && endpoint.authVerified -> AccentEmerald
        endpoint.isReachable -> AccentAmber
        else -> AaxionDanger
    }
    val statusBadge = when {
        endpoint.isReachable && endpoint.authVerified -> "#$rank • ${endpoint.latencyMs ?: 1} ms"
        endpoint.isReachable -> "#$rank • Auth Fail"
        else -> "#$rank • Offline"
    }
    val effectiveType = if (isFallbackTunnelRow) "tunnel" else endpoint.interfaceType
    val title = formatRouteDisplayName(
        interfaceName = endpoint.interfaceName,
        interfaceType = effectiveType,
        fallbackHost = endpoint.host
    )
    val subtitle = buildString {
        append(endpoint.uri)
        if (!endpoint.isReachable && !endpoint.errorMessage.isNullOrBlank()) {
            append("  •  ")
            append(endpoint.errorMessage)
        }
    }
    EndpointItemRow(
        title = title,
        subtitle = subtitle,
        badge = statusBadge,
        badgeColor = badgeColor,
        icon = if (isFallbackTunnelRow && !isActive) Icons.Default.Public else routeDisplayIcon(effectiveType, isActive),
        isActive = isActive,
        accent = accent,
        trailingSecondary = if (isFallbackTunnelRow) {
            {
                TunnelSettingsIconButton(accent = accent, onClick = onConfigureTunnelClick)
            }
        } else null,
        trailingPrimary = {
            EndpointActionButton(
                label = when {
                    isActive -> "Connected"
                    endpoint.isReachable -> "Use"
                    else -> "Test"
                },
                isActive = isActive,
                accent = accent,
                enabled = enabled,
                onClick = onUseEndpoint
            )
        }
    )
}

@Composable
private fun TunnelSettingsIconButton(
    accent: Color,
    onClick: () -> Unit
) {
    AaxionIconButton(
        icon = Icons.Default.Settings,
        contentDescription = "Edit fallback tunnel settings",
        onClick = onClick,
        variant = AaxionButtonVariant.SECONDARY,
        size = NetworkSpacing.CompactActionSize,
        iconSize = NetworkSpacing.CompactIconSize,
        accentColor = accent,
        tintOverride = TextSecondary
    )
}

@Composable
private fun EndpointActionButton(
    label: String,
    isActive: Boolean,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    AaxionButton(
        text = label,
        onClick = onClick,
        variant = if (isActive) AaxionButtonVariant.SUCCESS else AaxionButtonVariant.TONAL,
        size = AaxionButtonSize.SM,
        enabled = enabled,
        accentColor = accent
    )
}
