package com.codershubinc.aaxion_mob.feature.network.connectionmanager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.CheckedServerEndpoint
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FallbackTunnelCard(
    savedTunnelUri: String,
    tunnelUriInput: String,
    onTunnelUriChange: (String) -> Unit,
    normalizedActiveUri: String,
    checkedEndpoints: List<CheckedServerEndpoint>,
    isSwitchingServer: Boolean,
    accent: Color,
    onSaveTunnel: (String) -> Unit,
    onUseTunnel: () -> Unit,
    onClearTunnel: () -> Unit
) {
    val tunnelEndpoint = remember(checkedEndpoints, savedTunnelUri) {
        if (savedTunnelUri.isBlank()) null
        else checkedEndpoints.firstOrNull { it.uri.equals(savedTunnelUri, ignoreCase = true) }
    }

    ActionSectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "FALLBACK TUNNEL URI",
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                if (savedTunnelUri.isNotBlank()) {
                    val (badgeText, badgeColor) = when {
                        tunnelEndpoint?.isReachable == true -> "ONLINE • ${tunnelEndpoint.latencyMs ?: 1} ms" to AccentEmerald
                        tunnelEndpoint != null -> "OFFLINE" to AaxionDanger
                        else -> "CONFIGURED" to accent
                    }
                    NetworkTagBadge(text = badgeText, color = badgeColor)
                } else {
                    NetworkTagBadge(text = "NOT SET", color = TextTertiary)
                }
            }

            Text(
                text = "Auto-used when LAN is unreachable and as the Remote option in Share File.",
                color = TextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )

            NetworkTextInput(
                value = tunnelUriInput,
                onValueChange = onTunnelUriChange,
                placeholder = "https://your-server.trycloudflare.com",
                accent = accent,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NetworkTonalButton(
                    text = "Save",
                    icon = Icons.Default.Save,
                    accent = accent,
                    isPrimary = true,
                    onClick = { onSaveTunnel(tunnelUriInput) }
                )
                AnimatedVisibility(
                    visible = savedTunnelUri.isNotBlank() && !savedTunnelUri.equals(normalizedActiveUri, ignoreCase = true),
                    enter = expandHorizontally(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(tween(180)),
                    exit = shrinkHorizontally(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(tween(140))
                ) {
                    NetworkTonalButton(
                        text = "Use",
                        icon = Icons.Default.SwapHoriz,
                        accent = accent,
                        onClick = { if (!isSwitchingServer) onUseTunnel() }
                    )
                }
                AnimatedVisibility(
                    visible = savedTunnelUri.isNotBlank(),
                    enter = expandHorizontally(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(tween(180)),
                    exit = shrinkHorizontally(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeOut(tween(140))
                ) {
                    NetworkTonalButton(
                        text = "Clear",
                        icon = Icons.Default.Close,
                        accent = accent,
                        onClick = onClearTunnel
                    )
                }
            }
        }
    }
}
