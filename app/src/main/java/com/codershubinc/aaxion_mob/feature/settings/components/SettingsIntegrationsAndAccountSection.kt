package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.BuildConfig
import com.codershubinc.aaxion_mob.core.AppConstants
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun SettingsIntegrationsAndAccountSection(
    watchLibraryUrl: String,
    watchLibraryApiKey: String,
    autoScrobbleEnabled: Boolean,
    currentOmdbKey: String,
    accentColor: Color,
    onEditWatchLibrary: () -> Unit,
    onToggleAutoScrobble: (Boolean) -> Unit,
    onEditOmdbKey: () -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var ignoredCount by remember { mutableIntStateOf(WatchLibraryManager.getIgnoredCount(context)) }

    SettingsSectionHeader("API KEYS & INTEGRATIONS")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Dns,
            iconTint = accentColor,
            title = "Watch Library URL",
            subtitle = watchLibraryUrl,
            subtitleFont = JetBrainsMono,
            onClick = onEditWatchLibrary,
            trailing = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Watch Library URL",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        SettingsInfoActionRow(
            icon = Icons.Default.Key,
            iconTint = accentColor,
            title = "Watch Library API Key",
            subtitle = if (watchLibraryApiKey.isBlank()) {
                "Not Configured (Tap to set)"
            } else {
                "Configured (••••${watchLibraryApiKey.takeLast(4)})"
            },
            subtitleColor = if (watchLibraryApiKey.isBlank()) AccentAmber else TextSecondary,
            subtitleFont = JetBrainsMono,
            onClick = onEditWatchLibrary,
            trailing = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Watch Library API Key",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        SettingsSwitchRow(
            title = "Auto-Scrobble at 50% Progress",
            subtitle = "Automatically scrobble movie or episode once 50% played",
            checked = autoScrobbleEnabled,
            accentColor = accentColor,
            leadingIcon = Icons.Default.Sync,
            iconTint = accentColor,
            onCheckedChange = onToggleAutoScrobble
        )

        if (ignoredCount > 0) {
            InsetGlassDivider(startIndent = 62.dp)
            SettingsInfoActionRow(
                icon = Icons.Default.Block,
                iconTint = AaxionDanger,
                title = "Ignored Watch Library Titles",
                subtitle = "$ignoredCount title(s) set to never add",
                trailing = {
                    GlassButton(
                        text = "Reset",
                        onClick = {
                            WatchLibraryManager.clearAllIgnored(context)
                            ignoredCount = 0
                            AaxionToast.show(context, "Cleared excluded titles")
                        },
                        isPrimary = false,
                        accentColor = AaxionDanger,
                        cornerRadius = CornerRadiusSmall
                    )
                }
            )
        }

        InsetGlassDivider(startIndent = 62.dp)

        SettingsInfoActionRow(
            icon = Icons.Default.Movie,
            iconTint = AccentAmber,
            title = "OMDB API Key",
            subtitle = if (currentOmdbKey == OmdbClient.DEFAULT_OMDB_KEY) {
                "Default Community Key ($currentOmdbKey)"
            } else {
                "Custom Key (••••${currentOmdbKey.takeLast(4)})"
            },
            subtitleFont = JetBrainsMono,
            onClick = onEditOmdbKey,
            trailing = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit OMDB Key",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }

    SettingsSectionHeader("ABOUT & UPDATES")
    InsetGroupedGlassCard(accentHighlight = accentColor) {
        SettingsInfoActionRow(
            icon = Icons.Default.Info,
            iconTint = accentColor,
            iconBackground = accentColor.copy(alpha = 0.14f),
            title = "About ${AppConstants.APP_NAME}",
            subtitle = "v${BuildConfig.VERSION_NAME} • Updates, repository & project info",
            subtitleColor = TextTertiary,
            onClick = onOpenAbout,
            trailing = {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open About",
                    tint = TextTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        )
    }

    SettingsSectionHeader("ACCOUNT")
    InsetGroupedGlassCard(accentHighlight = AaxionDanger) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onLogout)
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                    text = "Sign Out & Terminate Session",
                    color = AaxionDanger,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Clears master and access tokens (preserves local playback history)",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = ModernSans
                )
            }
        }
    }
}
