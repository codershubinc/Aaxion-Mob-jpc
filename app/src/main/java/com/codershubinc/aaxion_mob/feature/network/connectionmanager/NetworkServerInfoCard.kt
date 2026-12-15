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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerIdVerificationStatus
import com.codershubinc.aaxion_mob.core.server.ServerState
import com.codershubinc.aaxion_mob.core.server.verifyServerDeviceId
import com.codershubinc.aaxion_mob.feature.drive.fileactions.ActionSectionCard
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.MonoSmall
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun ServerInfoCard(
    serverState: ServerState,
    normalizedActiveUri: String,
    accent: Color,
    onCopyServerId: (String) -> Unit,
    onReauthenticate: (() -> Unit)? = null
) {
    val txt = serverState.serverTxtMetadata
    val activeEndpoint = remember(serverState.checkedEndpoints, normalizedActiveUri) {
        serverState.checkedEndpoints.firstOrNull { it.uri.equals(normalizedActiveUri, ignoreCase = true) }
    }
    val activeRoute = remember(serverState.discoveredRoutes, normalizedActiveUri) {
        serverState.discoveredRoutes[normalizedActiveUri]
    }
    val storedServerId = serverState.storedDeviceId
    val discoveredServerId = activeEndpoint?.deviceId?.takeIf { it.isNotBlank() }
        ?: txt["device_id"]?.takeIf { it.isNotBlank() }
    val verificationStatus = verifyServerDeviceId(storedServerId, discoveredServerId)
    val idBadgeColor = when (verificationStatus) {
        ServerIdVerificationStatus.VERIFIED -> AccentEmerald
        ServerIdVerificationStatus.MISMATCH -> AaxionDanger
        ServerIdVerificationStatus.SAVED -> accent
        ServerIdVerificationStatus.NO_ID -> AccentAmber
    }

    val resolvedServerName = serverState.storedDeviceName.ifBlank {
        txt["device_name"].orEmpty().ifBlank { "-" }
    }
    val routeSummary = remember(activeEndpoint, activeRoute, normalizedActiveUri) {
        val iface = activeEndpoint?.interfaceName?.ifBlank { null }
            ?: activeRoute?.interfaceName?.ifBlank { null }
        val ifaceType = activeEndpoint?.interfaceType?.ifBlank { null }
            ?: activeRoute?.interfaceType?.ifBlank { null }
            ?: if (normalizedActiveUri.isNotBlank() && !ServerEndpointNormalizer.isLocalServerUri(normalizedActiveUri)) "tunnel" else null
        listOfNotNull(iface, ifaceType).joinToString(" • ").ifBlank { "-" }
    }

    val sysInfo = serverState.serverInfo
    val versionSummary = remember(sysInfo, txt) {
        val ver = sysInfo?.version?.takeIf { it.isNotBlank() } ?: txt["version"].orEmpty()
        val codename = sysInfo?.codename?.takeIf { it.isNotBlank() } ?: txt["codename"].orEmpty()
        val channel = sysInfo?.channel?.takeIf { it.isNotBlank() } ?: txt["channel"].orEmpty()
        val buildNum = sysInfo?.buildNumber?.takeIf { it.isNotBlank() } ?: txt["build_number"].orEmpty()
        listOfNotNull(
            ver.takeIf { it.isNotBlank() },
            codename.takeIf { it.isNotBlank() },
            channel.takeIf { it.isNotBlank() },
            buildNum.takeIf { it.isNotBlank() }?.let { "build $it" }
        ).joinToString(" • ").ifBlank { "-" }
    }
    val platformSummary = remember(sysInfo) {
        listOfNotNull(
            sysInfo?.os?.takeIf { it.isNotBlank() },
            sysInfo?.arch?.takeIf { it.isNotBlank() }
        ).joinToString(" / ").ifBlank { "-" }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = idBadgeColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "SERVER INFO",
                        color = TextTertiary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                NetworkTagBadge(text = verificationStatus.label, color = idBadgeColor)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetadataPillColumn(
                    label = "SERVER NAME",
                    value = resolvedServerName,
                    modifier = Modifier.weight(1f)
                )
                MetadataPillColumn(
                    label = "ACTIVE ROUTE",
                    value = routeSummary,
                    modifier = Modifier.weight(1f)
                )
            }

            val displayServerId = storedServerId.ifBlank { discoveredServerId.orEmpty() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(Surface2.copy(alpha = 0.6f))
                    .border(0.75.dp, GlassHairline, RoundedCornerShape(CornerRadiusSmall))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (storedServerId.isNotBlank()) "SERVER ID (authenticated session)" else "SERVER ID (mDNS)",
                        color = TextTertiary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                    Text(
                        text = displayServerId.ifBlank { "-" },
                        color = TextPrimary,
                        style = MonoSmall,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis
                    )
                }
                if (displayServerId.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy Server ID",
                        tint = TextSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable { onCopyServerId(displayServerId) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetadataPillColumn(
                    label = "VERSION / BUILD",
                    value = versionSummary,
                    modifier = Modifier.weight(1.4f)
                )
                MetadataPillColumn(
                    label = "HOST PLATFORM",
                    value = platformSummary,
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedVisibility(
                visible = !txt["description"].isNullOrBlank(),
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(tween(140))
            ) {
                Text(
                    text = txt["description"].orEmpty(),
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
            }

            val missingUsername = serverState.storedUsername.isBlank()
            val missingServerId = storedServerId.isBlank()
            AnimatedVisibility(
                visible = missingUsername || missingServerId,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(200)),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(tween(150))
            ) {
                val missingLabel = when {
                    missingUsername && missingServerId -> "Username & Server ID not cached"
                    missingServerId -> "Server ID not cached"
                    else -> "Username not cached"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(AccentAmber.copy(alpha = 0.09f))
                        .border(1.dp, AccentAmber.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = missingLabel,
                            color = AccentAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "This session was signed in before username and server ID verification tracking was enabled. Re-authenticate to sync user details and verify this server's ID.",
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    if (onReauthenticate != null) {
                        NetworkTonalButton(
                            text = "Re-authenticate",
                            icon = Icons.AutoMirrored.Filled.Login,
                            accent = AccentAmber,
                            isPrimary = true,
                            onClick = onReauthenticate
                        )
                    }
                }
            }
        }
    }
}
