package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun SettingsAppearanceAndStorageSection(
    currentAccent: AccentTheme,
    accentColor: Color,
    hideStatusBar: Boolean,
    hideNavBar: Boolean,
    imageCacheSizeLabel: String,
    omdbCacheCount: Int,
    offlineMusicTrackCount: Int,
    musicCacheBytes: Long,
    designatedDirsCount: Int,
    onSelectAccent: (AccentTheme) -> Unit,
    onToggleHideStatusBar: (Boolean) -> Unit,
    onToggleHideNavBar: (Boolean) -> Unit,
    onClearImageCache: () -> Unit,
    onClearOmdbCache: () -> Unit,
    onClearMusicCache: () -> Unit
) {
    val context = LocalContext.current

    SettingsSectionHeader("APPEARANCE & DISPLAY")
    InsetGroupedGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SettingsSpacing.RowHorizontal,
                    vertical = SettingsSpacing.RowVertical
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Accent Theme",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold
                )
                SettingsStatusPill(
                    text = "AMOLED BLACK",
                    color = AccentEmerald
                )
            }
            Spacer(modifier = Modifier.height(SettingsSpacing.MicroGap / 2))
            Text(
                text = "Highlights, badges, and interactive controls across every screen",
                color = TextTertiary,
                fontSize = 11.sp,
                fontFamily = ModernSans
            )
            Spacer(modifier = Modifier.height(SettingsSpacing.ItemGap))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(SettingsSpacing.ItemGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                val themes = AccentTheme.entries
                items(themes.size) { idx ->
                    val themeItem = themes[idx]
                    val isSelected = currentAccent == themeItem
                    val swatchColor = Color(themeItem.colorHex)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .clickable {
                                onSelectAccent(themeItem)
                                AaxionToast.show(context, "Accent set to ${themeItem.title}")
                            }
                            .padding(SettingsSpacing.MicroGap)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(SettingsSpacing.SwatchSize)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) SettingsSpacing.SwatchBorderSelected else SettingsSpacing.SwatchBorderThin,
                                    color = if (isSelected) TextPrimary else HairlineBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(SettingsSpacing.SmallActionIconSize)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(SettingsSpacing.MicroGap))
                        Text(
                            text = themeItem.title.substringBefore(" "),
                            color = if (isSelected) TextPrimary else TextTertiary,
                            fontSize = 10.sp,
                            fontFamily = ModernSans,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        InsetGlassDivider(startIndent = SettingsSpacing.DividerEdgeIndent)

        SettingsSwitchRow(
            title = "Hide Status Bar",
            subtitle = "Collapse top system bar for extra vertical room",
            checked = hideStatusBar,
            accentColor = accentColor,
            onCheckedChange = onToggleHideStatusBar
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerEdgeIndent)

        SettingsSwitchRow(
            title = "Hide Navigation Bar",
            subtitle = "Full-bleed edge-to-edge system gesture bar",
            checked = hideNavBar,
            accentColor = accentColor,
            onCheckedChange = onToggleHideNavBar
        )
    }

    SettingsSectionHeader("STORAGE & CACHES")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Image,
            iconTint = AccentAmber,
            title = "Image Disk Cache",
            subtitle = imageCacheSizeLabel,
            subtitleFont = JetBrainsMono,
            trailing = {
                AaxionButton(
                    text = "Clear",
                    onClick = onClearImageCache,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        SettingsInfoActionRow(
            icon = Icons.Default.Movie,
            iconTint = AccentViolet,
            title = "IMDb Posters & Info",
            subtitle = "$omdbCacheCount titles cached locally",
            subtitleFont = JetBrainsMono,
            trailing = if (omdbCacheCount > 0) {
                {
                    AaxionButton(
                        text = "Clear",
                        onClick = onClearOmdbCache,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
            } else null
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        val trackLabel = if (offlineMusicTrackCount == 1) "1 track" else "$offlineMusicTrackCount tracks"
        SettingsInfoActionRow(
            icon = Icons.Default.LibraryMusic,
            iconTint = AccentEmerald,
            title = "Music Track Cache",
            subtitle = "${IntentUtils.formatFileSize(musicCacheBytes)} used • $trackLabel",
            subtitleFont = JetBrainsMono,
            trailing = if (offlineMusicTrackCount > 0 || musicCacheBytes > 0L) {
                {
                    AaxionButton(
                        text = "Clear",
                        onClick = onClearMusicCache,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
            } else null
        )

        InsetGlassDivider(startIndent = SettingsSpacing.DividerIndent)

        SettingsInfoActionRow(
            icon = Icons.Default.FolderSpecial,
            iconTint = AccentViolet,
            title = "Designated Media Directories",
            subtitle = if (designatedDirsCount == 0) {
                "No directories designated"
            } else {
                "$designatedDirsCount active designations"
            }
        )
    }
}
