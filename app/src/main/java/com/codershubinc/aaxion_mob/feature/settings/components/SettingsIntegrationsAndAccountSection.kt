package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.BuildConfig
import com.codershubinc.aaxion_mob.core.AppConstants
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore
import com.codershubinc.aaxion_mob.core.network.ServerImdbStatus
import com.codershubinc.aaxion_mob.core.update.AppUpdateManager
import com.codershubinc.aaxion_mob.core.update.UpdateCheckResult
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun SettingsIntegrationsAndAccountSection(
    watchLibraryUrl: String,
    watchLibraryApiKey: String,
    autoScrobbleEnabled: Boolean,
    serverImdbStatus: ServerImdbStatus,
    accentColor: Color,
    onEditWatchLibrary: () -> Unit,
    onToggleAutoScrobble: (Boolean) -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val watchLibraryConfig by WatchLibraryStore.configState.collectAsState()
    val ignoredCount = watchLibraryConfig.ignoredCount
    val hasWatchKey = watchLibraryApiKey.isNotBlank()

    SettingsSectionHeader("INTEGRATIONS")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Dns,
            iconTint = accentColor,
            title = "Watch Library",
            subtitle = watchLibraryUrl.ifBlank { "Tap to configure endpoint & key" },
            subtitleFont = JetBrainsMono,
            onClick = onEditWatchLibrary,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.CompactGap)
                ) {
                    SettingsStatusPill(
                        text = if (hasWatchKey) "KEY SET" else "NO KEY",
                        color = if (hasWatchKey) AccentEmerald else AccentAmber
                    )
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Watch Library configuration",
                        tint = TextTertiary,
                        modifier = Modifier.size(SettingsSpacing.ChevronSize)
                    )
                }
            }
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        SettingsSwitchRow(
            title = "Auto-Scrobble at 50%",
            subtitle = "Scrobble movies and episodes after half watched",
            checked = autoScrobbleEnabled,
            accentColor = accentColor,
            leadingIcon = Icons.Default.Sync,
            iconTint = accentColor,
            onCheckedChange = onToggleAutoScrobble
        )

        if (ignoredCount > 0) {
            InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)
            SettingsInfoActionRow(
                icon = Icons.Default.Block,
                iconTint = AaxionDanger,
                title = "Ignored Titles",
                subtitle = "$ignoredCount title(s) excluded from auto-add",
                trailing = {
                    AaxionButton(
                        text = "Reset",
                        onClick = {
                            WatchLibraryManager.clearAllIgnored(context)
                            AaxionToast.show(context, "Cleared excluded titles")
                        },
                        variant = AaxionButtonVariant.DANGER,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
            )
        }

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        val (imdbSubtitle, imdbBadge, imdbBadgeColor) = when (serverImdbStatus) {
            ServerImdbStatus.KEY_NOT_CONFIGURED -> Triple(
                "Set OMDB_API_KEY on Aaxion server",
                "NO KEY",
                AccentAmber
            )
            ServerImdbStatus.AUTH_REQUIRED -> Triple(
                "Sign in with full-access token",
                "AUTH",
                AaxionDanger
            )
            ServerImdbStatus.ACTIVE -> Triple(
                "Synced via Aaxion Server (/api/v1/imdb/cache)",
                "LIVE",
                AccentEmerald
            )
            ServerImdbStatus.ERROR -> Triple(
                "Server lookup error • check connection",
                "ERROR",
                AaxionDanger
            )
            ServerImdbStatus.UNKNOWN -> Triple(
                "Managed by Aaxion Server (/api/v1/imdb/cache)",
                "SERVER",
                accentColor
            )
        }
        SettingsInfoActionRow(
            icon = Icons.Default.Movie,
            iconTint = accentColor,
            title = "IMDb / OMDb Metadata",
            subtitle = imdbSubtitle,
            subtitleFont = JetBrainsMono,
            trailing = {
                SettingsStatusPill(
                    text = imdbBadge,
                    color = imdbBadgeColor
                )
            }
        )
    }

    val latestUpdate by AppUpdateManager.latestResult.collectAsState()
    val updateBadgeVersion = (latestUpdate as? UpdateCheckResult.UpdateAvailable)?.release?.versionName

    SettingsSectionHeader("ABOUT & ACCOUNT")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Info,
            iconTint = accentColor,
            iconBackground = accentColor.copy(alpha = 0.14f),
            title = "About ${AppConstants.APP_NAME}",
            subtitle = "v${BuildConfig.VERSION_NAME} • Releases & project info",
            subtitleColor = TextTertiary,
            onClick = onOpenAbout,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.CompactGap)
                ) {
                    if (updateBadgeVersion != null) {
                        SettingsStatusPill(
                            text = "v$updateBadgeVersion",
                            color = AccentEmerald,
                            showDot = true
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Open About",
                        tint = TextTertiary,
                        modifier = Modifier.size(SettingsSpacing.ChevronSize)
                    )
                }
            }
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onLogout)
                .padding(
                    horizontal = SettingsSpacing.RowHorizontal,
                    vertical = SettingsSpacing.RowVertical
                )
        ) {
            SettingsIconBadge(icon = Icons.AutoMirrored.Filled.Logout, tint = AaxionDanger)
            Spacer(modifier = Modifier.width(SettingsSpacing.ItemGap))
            Column {
                Text(
                    text = "Sign Out",
                    color = AaxionDanger,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(SettingsSpacing.MicroGap / 2))
                Text(
                    text = "Clears session tokens (preserves local playback history)",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = ModernSans
                )
            }
        }
    }
}
