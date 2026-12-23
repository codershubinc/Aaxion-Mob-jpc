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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.ServerEndpointNormalizer
import com.codershubinc.aaxion_mob.core.server.ServerIdVerificationStatus
import com.codershubinc.aaxion_mob.core.server.ServerState
import com.codershubinc.aaxion_mob.core.server.verifyServerDeviceId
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
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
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
    var isExpanded by rememberSaveable { mutableStateOf(true) }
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
            ?: ""
        val ifaceType = activeEndpoint?.interfaceType?.ifBlank { null }
            ?: activeRoute?.interfaceType?.ifBlank { null }
            ?: if (normalizedActiveUri.isNotBlank() && !ServerEndpointNormalizer.isLocalServerUri(normalizedActiveUri)) "tunnel" else ""
        if (iface.isBlank() && ifaceType.isBlank()) "-"
        else formatRouteDisplayName(interfaceName = iface, interfaceType = ifaceType, fallbackHost = "-")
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

    val missingUsername = serverState.storedUsername.isBlank()
    val missingServerId = storedServerId.isBlank()

    Column(verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)) {
        GlassCard(
            cornerRadius = CornerRadiusCard,
            contentPadding = PaddingValues(NetworkSpacing.CardPadding)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = !isExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = idBadgeColor,
                            modifier = Modifier.size(NetworkSpacing.CompactIconSize)
                        )
                        Text(
                            text = "SERVER INFO",
                            color = TextTertiary,
                            fontFamily = ModernSans,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
                    ) {
                        NetworkTagBadge(text = verificationStatus.label, color = idBadgeColor)
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse server info" else "Expand server info",
                            tint = TextSecondary,
                            modifier = Modifier.size(NetworkSpacing.CompactIconSize)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isExpanded,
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
                    Column(verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)) {
                        // 2x2 Grid: Server Name | Platform, Version / Build | Active Route
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
                        ) {
                            MetadataPillColumn(
                                label = "SERVER NAME",
                                value = resolvedServerName,
                                modifier = Modifier.weight(1f)
                            )
                            MetadataPillColumn(
                                label = "PLATFORM",
                                value = platformSummary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
                        ) {
                            MetadataPillColumn(
                                label = "VERSION / BUILD",
                                value = versionSummary,
                                modifier = Modifier.weight(1.2f)
                            )
                            MetadataPillColumn(
                                label = "ACTIVE ROUTE",
                                value = routeSummary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val displayServerId = discoveredServerId ?: storedServerId
                        val serverIdShape = RoundedCornerShape(CornerRadiusSmall)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(serverIdShape)
                                .background(Surface2.copy(alpha = 0.65f))
                                .border(NetworkSpacing.BorderStandard, GlassHairline, serverIdShape)
                                .padding(
                                    start = NetworkSpacing.RowPaddingHorizontal,
                                    end = NetworkSpacing.MicroGap,
                                    top = NetworkSpacing.PillPaddingVertical,
                                    bottom = NetworkSpacing.PillPaddingVertical
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.CompactGap)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(NetworkSpacing.MicroGap / 2)
                            ) {
                                Text(
                                    text = "SERVER ID (mDNS)",
                                    color = TextTertiary,
                                    fontFamily = ModernSans,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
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
                                AaxionIconButton(
                                    icon = Icons.Default.ContentCopy,
                                    contentDescription = "Copy Server ID",
                                    onClick = { onCopyServerId(displayServerId) },
                                    variant = AaxionButtonVariant.GHOST,
                                    size = NetworkSpacing.CompactActionSize,
                                    iconSize = NetworkSpacing.CompactIconSize,
                                    accentColor = accent,
                                    tintOverride = TextSecondary
                                )
                            }
                        }

                        if (!txt["description"].isNullOrBlank()) {
                            Text(
                                text = txt["description"].orEmpty(),
                                color = TextSecondary,
                                fontFamily = ModernSans,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = missingUsername || missingServerId,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeOut(tween(150))
        ) {
            val missingLabel = when {
                missingUsername && missingServerId -> "Username & Server ID not cached"
                missingServerId -> "Server ID not cached"
                else -> "Username not cached"
            }
            val warningShape = RoundedCornerShape(CornerRadiusPill)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(warningShape)
                    .background(AccentAmber.copy(alpha = 0.09f))
                    .border(NetworkSpacing.BorderEmphasis, AccentAmber.copy(alpha = 0.35f), warningShape)
                    .padding(NetworkSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NetworkSpacing.ItemGap)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(NetworkSpacing.CompactIconSize)
                        )
                        Text(
                            text = missingLabel,
                            color = AccentAmber,
                            fontFamily = ModernSans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onReauthenticate != null) {
                        AaxionButton(
                            text = "Re-authenticate",
                            icon = Icons.AutoMirrored.Filled.Login,
                            onClick = onReauthenticate,
                            variant = AaxionButtonVariant.TONAL,
                            size = AaxionButtonSize.SM,
                            accentColor = AccentAmber
                        )
                    }
                }
                Text(
                    text = "Re-authenticate to cache user details and bind server ID verification.",
                    color = TextSecondary,
                    fontFamily = ModernSans,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
