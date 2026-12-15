package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.CheckedServerEndpoint
import com.codershubinc.aaxion_mob.core.server.ResolvedDiscoveryCandidate
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun DiscoveredCheckedIpsCard(
    checkedEndpoints: List<CheckedServerEndpoint>,
    uncheckedDiscoveredUris: List<String>,
    discoveredRoutes: Map<String, ResolvedDiscoveryCandidate>,
    normalizedActiveUri: String,
    serverTxtMetadata: Map<String, String>,
    storedDeviceName: String,
    isCheckingEndpoints: Boolean,
    isScanningLan: Boolean,
    isSwitchingServer: Boolean,
    accent: Color,
    onUseEndpoint: (String) -> Unit
) {
    val totalEndpoints = checkedEndpoints.size + uncheckedDiscoveredUris.size
    ActionSectionCard {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = AccentEmerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "DISCOVERED & CHECKED IPS ($totalEndpoints)",
                        color = TextTertiary,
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

            if (totalEndpoints == 0) {
                Text(
                    text = "Listening on _aaxion._tcp.local. Tap 'Check All IPs' or 'Scan & Failover' to probe reachable addresses.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            } else {
                checkedEndpoints.forEachIndexed { idx, ep ->
                    CheckedEndpointRow(
                        rank = idx + 1,
                        endpoint = ep,
                        isActive = ep.uri.equals(normalizedActiveUri, ignoreCase = true),
                        accent = accent,
                        enabled = !isSwitchingServer,
                        onUseEndpoint = { onUseEndpoint(ep.uri) }
                    )
                }
                uncheckedDiscoveredUris.forEach { uri ->
                    val route = discoveredRoutes[uri]
                    val fallbackName = serverTxtMetadata["device_name"]
                        ?.takeIf { it.isNotBlank() }
                        ?: storedDeviceName.takeIf { it.isNotBlank() }
                        ?: ServerEndpointNormalizer.extractHost(uri)
                    val ifaceLabel = listOfNotNull(
                        route?.interfaceName?.takeIf { it.isNotBlank() },
                        route?.interfaceType?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    val isActive = uri.equals(normalizedActiveUri, ignoreCase = true)
                    EndpointItemRow(
                        title = if (ifaceLabel.isNotBlank()) "$fallbackName ($ifaceLabel)" else fallbackName,
                        subtitle = uri,
                        badge = if (isActive) "ACTIVE" else "FOUND",
                        badgeColor = if (isActive) AccentEmerald else accent,
                        isActive = isActive,
                        accent = accent,
                        actionLabel = if (isActive) "Connected" else "Use",
                        onAction = { onUseEndpoint(uri) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckedEndpointRow(
    rank: Int,
    endpoint: CheckedServerEndpoint,
    isActive: Boolean,
    accent: Color,
    enabled: Boolean,
    onUseEndpoint: () -> Unit
) {
    val badgeColor = when {
        endpoint.isReachable && endpoint.authVerified -> AccentEmerald
        endpoint.isReachable -> AccentAmber
        else -> AaxionDanger
    }
    val statusBadge = when {
        endpoint.isReachable && endpoint.authVerified -> "#$rank • ${endpoint.latencyMs ?: 1}ms"
        endpoint.isReachable -> "#$rank AUTH FAIL"
        else -> "#$rank OFFLINE"
    }
    val ifaceLabel = listOfNotNull(
        endpoint.interfaceName.ifBlank { if (endpoint.interfaceType == "tunnel") null else "lan" },
        endpoint.interfaceType.takeIf { it.isNotBlank() }
    ).joinToString(" • ")

    val displayName = endpoint.deviceName.ifBlank { endpoint.host }
    val title = if (ifaceLabel.isNotBlank()) "$displayName ($ifaceLabel)" else displayName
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
        isActive = isActive,
        accent = accent,
        actionLabel = if (isActive) "Connected" else if (endpoint.isReachable) "Use" else "Test",
        onAction = { if (enabled) onUseEndpoint() }
    )
}
