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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.ServerConnectionStatus
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerState
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionCardDivider
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun ActiveConnectionCard(
    serverState: ServerState,
    normalizedActiveUri: String,
    manualUriInput: String,
    onManualUriChange: (String) -> Unit,
    accent: Color,
    onCopyUri: () -> Unit,
    onConnectManual: () -> Unit
) {
    val isLan = ServerEndpointNormalizer.isLocalServerUri(normalizedActiveUri)
    val (statusColor, statusText) = when (serverState.status) {
        ServerConnectionStatus.CHECKING -> AccentAmber to "CHECKING"
        ServerConnectionStatus.ONLINE_LOCAL,
        ServerConnectionStatus.ONLINE_TUNNEL -> AccentEmerald to "ONLINE • ${serverState.latencyMs ?: 1} ms"
        ServerConnectionStatus.OFFLINE -> AaxionDanger to "OFFLINE"
    }
    val resolvedDeviceName = serverState.storedDeviceName.ifBlank {
        serverState.serverTxtMetadata["device_name"].orEmpty().ifBlank { "-" }
    }

    ActionSectionCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ACTIVE CONNECTION",
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NetworkTagBadge(
                        text = if (isLan) "LAN" else "TUNNEL",
                        color = if (isLan) AccentEmerald else accent
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .background(statusColor.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            color = statusColor,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(Surface2.copy(alpha = 0.75f))
                    .border(0.75.dp, GlassHairline, RoundedCornerShape(CornerRadiusSmall))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = normalizedActiveUri.ifBlank { "No active server configured" },
                    color = TextPrimary,
                    style = MonoSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (normalizedActiveUri.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy active server URL",
                        tint = TextSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onCopyUri)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetadataPillColumn(
                    label = "USER",
                    value = serverState.storedUsername.ifBlank { "-" },
                    modifier = Modifier.weight(1f)
                )
                MetadataPillColumn(
                    label = "SERVER DEVICE",
                    value = resolvedDeviceName,
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(
                visible = serverState.status == ServerConnectionStatus.OFFLINE && !serverState.lastPingError.isNullOrBlank(),
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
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

            ActionCardDivider(startIndent = 0.dp)

            Text(
                text = "SWITCH SERVER URL",
                color = TextTertiary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NetworkTextInput(
                    value = manualUriInput,
                    onValueChange = onManualUriChange,
                    placeholder = "http://192.168.1.150:8080",
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                NetworkTonalButton(
                    text = if (serverState.isSwitchingServer) "Verifying..." else "Connect",
                    icon = Icons.Default.SwapHoriz,
                    accent = accent,
                    isPrimary = true,
                    onClick = onConnectManual
                )
            }
        }
    }
}
