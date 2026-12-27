package com.codershubinc.aaxion_mob.feature.storage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.server.ServerConnectionStatus
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Suppress("UNUSED_PARAMETER")
@Composable
fun StorageAndHubView(
    serverUri: String,
    token: String,
    masterToken: String? = null,
    lastRefreshTs: Long = 0L,
    isRefreshing: Boolean = false,
    showStorageDevices: Boolean = false,
    showSidebarToggle: Boolean = false,
    onToggleSidebar: (() -> Unit)? = null,
    onSelectStorageDevice: ((String) -> Unit)? = null,
    onRefreshToken: () -> Unit = {},
    onOpenIpSelector: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val serverState by serverHandler.state.collectAsState()
    val effectiveUri = serverState.activeServerUri.ifBlank { serverUri }

    val statusDotColor = when (serverState.status) {
        ServerConnectionStatus.ONLINE_LOCAL,
        ServerConnectionStatus.ONLINE_TUNNEL -> AccentEmerald
        ServerConnectionStatus.CHECKING -> AccentAmber
        ServerConnectionStatus.OFFLINE -> AaxionDanger
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = StorageSpacing.ScreenHorizontal,
                vertical = StorageSpacing.ScreenVertical
            ),
        verticalArrangement = Arrangement.spacedBy(StorageSpacing.SectionGap)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = StorageSpacing.TinyGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showSidebarToggle && onToggleSidebar != null) {
                GlassPillIconButton(
                    onClick = onToggleSidebar,
                    icon = Icons.Default.Menu,
                    contentDescription = "Show Sidebar",
                    size = StorageSpacing.BadgeSize,
                    iconSize = StorageSpacing.BadgeIconSize,
                    tint = accentColor,
                    accentHighlight = accentColor
                )
                Spacer(modifier = Modifier.width(StorageSpacing.CompactGap))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "STORAGE & VOLUMES",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(StorageSpacing.TinyGap / 2))
                Text(
                    text = "Server Storage Manager",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        StorageInfoTile(
            serverUri = serverUri,
            token = token,
            onSelectStorageDevice = onSelectStorageDevice
        )

        InsetGroupedGlassCard {
            val badgeShape = RoundedCornerShape(CornerRadiusPill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenIpSelector() }
                    .padding(StorageSpacing.CardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(StorageSpacing.BadgeSize)
                            .clip(badgeShape)
                            .background(accentColor.copy(alpha = 0.12f))
                            .border(StorageSpacing.BorderEmphasis, accentColor.copy(alpha = 0.25f), badgeShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(StorageSpacing.BadgeIconSize)
                        )
                    }
                    Spacer(modifier = Modifier.width(StorageSpacing.InnerPadding))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Connected Server Host",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(StorageSpacing.MicroGap))
                            Box(
                                modifier = Modifier
                                    .size(StorageSpacing.DotSize)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                        }
                        Spacer(modifier = Modifier.height(StorageSpacing.TinyGap / 2))
                        Text(
                            text = effectiveUri.ifBlank { "No server configured" },
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            fontFamily = JetBrainsMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(StorageSpacing.CompactGap))

                AaxionButton(
                    text = "Manage",
                    trailingIcon = Icons.Default.ChevronRight,
                    onClick = onOpenIpSelector,
                    variant = AaxionButtonVariant.TONAL,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
        }

        InsetGroupedGlassCard(accentHighlight = AaxionDanger) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLogout() }
                    .padding(StorageSpacing.CardPadding)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = AaxionDanger,
                    modifier = Modifier.size(StorageSpacing.BadgeIconSize)
                )
                Spacer(modifier = Modifier.width(StorageSpacing.InnerPadding))
                Column {
                    Text(
                        text = "Sign Out & Disconnect",
                        color = AaxionDanger,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Disconnects from server and clears active tokens",
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(StorageSpacing.BottomSpacer))
    }
}
