package com.codershubinc.aaxion_mob.feature.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.DarkMode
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusTiny
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface2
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
        SettingsInfoActionRow(
            icon = Icons.Default.DarkMode,
            iconTint = TextPrimary,
            iconBackground = Surface2,
            title = "Theme Canvas",
            subtitle = "AMOLED True Black (#000000)",
            subtitleFont = JetBrainsMono,
            trailing = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusTiny))
                        .background(AccentEmerald.copy(alpha = 0.16f))
                        .border(0.5.dp, AccentEmerald.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusTiny))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ACTIVE",
                        color = AccentEmerald,
                        fontSize = 8.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Accent Color",
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Interactive highlights, status indicators, and micro-badges",
                color = TextTertiary,
                fontSize = 11.sp,
                fontFamily = ModernSans
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AccentTheme.values().size) { idx ->
                    val themeItem = AccentTheme.values()[idx]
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
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 0.5.dp,
                                    color = if (isSelected) Color.White else HairlineBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = themeItem.title.substringBefore(" "),
                            color = if (isSelected) Color.White else TextTertiary,
                            fontSize = 10.sp,
                            fontFamily = ModernSans,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        InsetGlassDivider(startIndent = 16.dp)

        SettingsSwitchRow(
            title = "Hide Status Bar",
            subtitle = "Maximize screen real estate by collapsing top system bar",
            checked = hideStatusBar,
            accentColor = accentColor,
            onCheckedChange = onToggleHideStatusBar
        )

        InsetGlassDivider(startIndent = 16.dp)

        SettingsSwitchRow(
            title = "Hide Navigation Bar",
            subtitle = "Enable immersive full-bleed edge-to-edge gestures",
            checked = hideNavBar,
            accentColor = accentColor,
            onCheckedChange = onToggleHideNavBar
        )
    }

    SettingsSectionHeader("STORAGE, CACHE & METADATA")
    InsetGroupedGlassCard {
        SettingsInfoActionRow(
            icon = Icons.Default.Image,
            iconTint = AccentAmber,
            title = "Image Disk Cache",
            subtitle = imageCacheSizeLabel,
            subtitleFont = JetBrainsMono,
            trailing = {
                GlassButton(
                    text = "Clear",
                    onClick = onClearImageCache,
                    isPrimary = false,
                    cornerRadius = CornerRadiusChip,
                    accentColor = accentColor
                )
            }
        )

        InsetGlassDivider(startIndent = 62.dp)

        SettingsInfoActionRow(
            icon = Icons.Default.Movie,
            iconTint = AccentViolet,
            title = "OMDB Posters & Info Cache",
            subtitle = "$omdbCacheCount titles cached in SQLite",
            subtitleFont = JetBrainsMono,
            trailing = if (omdbCacheCount > 0) {
                {
                    GlassButton(
                        text = "Clear",
                        onClick = onClearOmdbCache,
                        isPrimary = false,
                        cornerRadius = CornerRadiusChip,
                        accentColor = accentColor
                    )
                }
            } else null
        )

        InsetGlassDivider(startIndent = 62.dp)

        val trackLabel = if (offlineMusicTrackCount == 1) "1 track" else "$offlineMusicTrackCount tracks"
        SettingsInfoActionRow(
            icon = Icons.Default.LibraryMusic,
            iconTint = AccentEmerald,
            title = "Music Track Cache",
            subtitle = "${IntentUtils.formatFileSize(musicCacheBytes)} used • $trackLabel",
            subtitleFont = JetBrainsMono,
            trailing = if (offlineMusicTrackCount > 0 || musicCacheBytes > 0L) {
                {
                    GlassButton(
                        text = "Clear",
                        onClick = onClearMusicCache,
                        isPrimary = false,
                        cornerRadius = CornerRadiusChip,
                        accentColor = accentColor
                    )
                }
            } else null
        )

        InsetGlassDivider(startIndent = 62.dp)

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
