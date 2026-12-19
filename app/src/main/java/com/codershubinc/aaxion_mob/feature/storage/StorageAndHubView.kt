package com.codershubinc.aaxion_mob.feature.storage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
fun StorageAndHubView(
    serverUri: String,
    token: String,
    masterToken: String? = null,
    lastRefreshTs: Long = 0L,
    isRefreshing: Boolean = false,
    showStorageDevices: Boolean = false,
    onSelectStorageDevice: ((String) -> Unit)? = null,
    onRefreshToken: () -> Unit = {},
    onOpenIpSelector: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "STORAGE & VOLUMES",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Server Storage Manager",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Primary Storage Tile (Disks, System Volume, External USB Volumes)
        StorageInfoTile(
            serverUri = serverUri,
            token = token,
            onSelectStorageDevice = onSelectStorageDevice
        )

        // Connected Server Card (Host IP & Switch/Pin action)
        InsetGroupedGlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenIpSelector() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(AccentPrimary.copy(alpha = 0.12f))
                            .border(1.dp, AccentPrimary.copy(alpha = 0.25f), RoundedCornerShape(CornerRadiusPill)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = AccentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Connected Server Host",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AccentEmerald)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (serverUri.isNotBlank()) serverUri else "http://192.168.1.150:8080",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            fontFamily = JetBrainsMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(Surface2)
                        .border(0.5.dp, HairlineBorder, RoundedCornerShape(CornerRadiusPill))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Switch / Pin",
                        color = AccentPrimary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = AccentPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Host Network & Node Health Card
        InsetGroupedGlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(AccentEmerald.copy(alpha = 0.12f))
                        .border(1.dp, AccentEmerald.copy(alpha = 0.25f), RoundedCornerShape(CornerRadiusPill)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lan,
                        contentDescription = null,
                        tint = AccentEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Network Host Health",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Real-time socket streaming & volume synchronization online",
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusTiny))
                        .background(AccentEmerald.copy(alpha = 0.16f))
                        .border(0.5.dp, AccentEmerald.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusTiny))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ONLINE",
                        color = AccentEmerald,
                        fontSize = 8.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Sign Out Card
        InsetGroupedGlassCard(accentHighlight = AaxionDanger) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLogout() }
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = AaxionDanger,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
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

        Spacer(modifier = Modifier.height(80.dp))
    }
}
