package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun SettingsConnectionAndSecuritySection(
    resolvedServerUri: String,
    masterToken: String,
    bearerToken: String,
    lastRefreshLabel: String,
    isRefreshingToken: Boolean,
    accentColor: Color,
    onNavigateToConnectionManager: () -> Unit,
    onRefreshTokenNow: () -> Unit
) {
    val context = LocalContext.current
    var showMasterToken by remember { mutableStateOf(false) }
    var showAccessToken by remember { mutableStateOf(false) }

    SettingsSectionHeader("SERVER & CONNECTION")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Dns,
            iconTint = accentColor,
            title = "Target Server Host",
            subtitle = resolvedServerUri.ifBlank { "No Server Connected" },
            subtitleFont = JetBrainsMono,
            onClick = onNavigateToConnectionManager,
            trailing = {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Switch Server",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsIconBadge(icon = Icons.Default.CheckCircle, tint = AccentEmerald)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Connection State",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AccentEmerald)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Connected & Active",
                        color = AccentEmerald,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    SettingsSectionHeader("SECURITY & TOKEN ENGINE")
    InsetGroupedGlassCard {
        TokenDisplayRow(
            icon = Icons.Default.Lock,
            iconTint = AccentAmber,
            title = "Master Token",
            tokenValue = masterToken,
            emptyPlaceholder = "Not available",
            isRevealed = showMasterToken,
            onToggleReveal = { showMasterToken = !showMasterToken },
            onCopy = {
                copyTextToClipboard(context, "Master Token", masterToken)
                AaxionToast.show(context, "Master token copied to clipboard")
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        TokenDisplayRow(
            icon = Icons.Default.Key,
            iconTint = accentColor,
            title = "Bearer Access Token",
            tokenValue = bearerToken,
            emptyPlaceholder = "Active session",
            isRevealed = showAccessToken,
            onToggleReveal = { showAccessToken = !showAccessToken },
            onCopy = {
                copyTextToClipboard(context, "Bearer Access Token", bearerToken)
                AaxionToast.show(context, "Bearer access token copied")
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Last Token Refresh",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = lastRefreshLabel,
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono
                )
            }

            GlassButton(
                text = "Refresh Now",
                onClick = onRefreshTokenNow,
                isLoading = isRefreshingToken,
                enabled = !isRefreshingToken,
                cornerRadius = CornerRadiusChip,
                accentColor = accentColor
            )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleReveal, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (isRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle Visibility",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Token",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else null
    )
}
