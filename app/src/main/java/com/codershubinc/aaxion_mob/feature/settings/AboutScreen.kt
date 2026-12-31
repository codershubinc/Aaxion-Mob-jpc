package com.codershubinc.aaxion_mob.feature.settings

import com.codershubinc.aaxion_mob.feature.settings.modals.UpdateAvailableDialog

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.BuildConfig
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.AppConstants
import com.codershubinc.aaxion_mob.core.update.AppReleaseInfo
import com.codershubinc.aaxion_mob.core.update.AppUpdateManager
import com.codershubinc.aaxion_mob.core.update.UpdateCheckResult
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBadgeMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSearchPill
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch

private object AboutSpacing {
    val ScreenHorizontal = 16.dp
    val TopBarHorizontal = 14.dp
    val TopBarVertical = 10.dp
    val SectionGap = 14.dp
    val RowHorizontal = 14.dp
    val RowVertical = 12.dp
    val ItemGap = 12.dp
    val HeroPadding = 20.dp
    val HeroLogoSize = 56.dp
    val IconBoxSize = 34.dp
    val IconSize = 18.dp
    val HeaderButtonSize = 36.dp
    val DividerIndent = 60.dp
    val BottomSpacer = 92.dp
    val BorderThin = 0.9.dp
}

/**
 * Dedicated About screen displaying AaxionMob project info, repository links,
 * stack overview, and interactive release checking.
 */
@Composable
fun AboutScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(context) {
        AppUpdateManager.ensureInitialized(context)
    }

    val isCheckingUpdate by AppUpdateManager.isChecking.collectAsState()
    val latestUpdateResult by AppUpdateManager.latestResult.collectAsState()
    val autoCheckEnabled by AppUpdateManager.autoCheckEnabled.collectAsState()
    var availableRelease by remember(latestUpdateResult) {
        mutableStateOf((latestUpdateResult as? UpdateCheckResult.UpdateAvailable)?.release)
    }
    var lastCheckStatus by remember(latestUpdateResult) {
        mutableStateOf(
            when (val r = latestUpdateResult) {
                is UpdateCheckResult.UpdateAvailable -> "Update available: v${r.release.versionName}"
                is UpdateCheckResult.UpToDate -> "Up to date (v${r.currentVersion})"
                is UpdateCheckResult.Error -> r.message
                else -> null
            }
        )
    }

    BackHandler(onBack = onBackClick)

    fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            AaxionToast.error("Unable to open link")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = AboutSpacing.TopBarHorizontal,
                    vertical = AboutSpacing.TopBarVertical
                )
        ) {
            GlassPillIconButton(
                onClick = onBackClick,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                size = AboutSpacing.HeaderButtonSize,
                iconSize = AboutSpacing.IconSize,
                tint = TextPrimary,
                accentHighlight = accentColor
            )

            Spacer(modifier = Modifier.width(AboutSpacing.ItemGap))

            Column {
                Text(
                    text = "About ${AppConstants.APP_NAME}",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Releases, links & build info",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = ModernSans
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AboutSpacing.ScreenHorizontal, vertical = AboutSpacing.TopBarVertical),
            verticalArrangement = Arrangement.spacedBy(AboutSpacing.SectionGap)
        ) {
            val heroShape = RoundedCornerShape(CornerRadiusSearchPill)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.16f),
                                Surface1.copy(alpha = 0.96f)
                            )
                        )
                    )
                    .border(AboutSpacing.BorderThin, accentColor.copy(alpha = 0.35f), heroShape)
                    .padding(AboutSpacing.HeroPadding)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_logo),
                    contentDescription = AppConstants.APP_NAME,
                    modifier = Modifier
                        .size(AboutSpacing.HeroLogoSize)
                        .clip(RoundedCornerShape(CornerRadiusMedium))
                )

                Spacer(modifier = Modifier.height(AboutSpacing.ItemGap))

                Text(
                    text = AppConstants.APP_NAME,
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = AppConstants.APP_TAGLINE,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(AboutSpacing.TopBarVertical))

                val chipShape = RoundedCornerShape(CornerRadiusPill)
                val versionLabel = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
                    "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE} • ${BuildConfig.VERSION_CODENAME}"
                } else {
                    "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}"
                }
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(AboutSpacing.BorderThin, accentColor.copy(alpha = 0.45f), chipShape)
                        .padding(horizontal = AboutSpacing.ItemGap, vertical = 5.dp)
                ) {
                    Text(
                        text = versionLabel,
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            AboutSectionLabel("UPDATES")
            InsetGroupedGlassCard(accentHighlight = accentColor) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AboutSpacing.RowHorizontal, vertical = AboutSpacing.RowVertical)
                ) {
                    AboutIconBox(icon = Icons.Default.SystemUpdate, tint = accentColor)
                    Spacer(modifier = Modifier.width(AboutSpacing.ItemGap))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCheckingUpdate) "Checking Releases..." else "App Updates",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = lastCheckStatus ?: "${AppConstants.REPO_OWNER}/${AppConstants.REPO_NAME}",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    AaxionButton(
                        text = "Check",
                        icon = Icons.Default.Refresh,
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        isLoading = isCheckingUpdate,
                        enabled = !isCheckingUpdate,
                        accentColor = accentColor,
                        onClick = {
                            scope.launch {
                                when (val result = AppUpdateManager.checkForUpdate()) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        availableRelease = result.release
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        AaxionToast.success("AaxionMob is up to date (v${result.currentVersion})")
                                    }
                                    is UpdateCheckResult.Error -> {
                                        AaxionToast.error(result.message)
                                    }
                                }
                            }
                        }
                    )
                }

                InsetGlassDivider(startIndent = AboutSpacing.DividerIndent)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AboutSpacing.RowHorizontal, vertical = AboutSpacing.TopBarVertical)
                ) {
                    AboutIconBox(icon = Icons.Default.AutoAwesome, tint = AccentEmerald)
                    Spacer(modifier = Modifier.width(AboutSpacing.ItemGap))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Check on Startup",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Automatically check GitHub releases for new versions",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans
                        )
                    }
                    Switch(
                        checked = autoCheckEnabled,
                        onCheckedChange = { enabled ->
                            AppUpdateManager.setAutoCheckEnabled(context, enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = TextTertiary,
                            uncheckedTrackColor = Surface2
                        )
                    )
                }
            }

            AboutSectionLabel("PROJECT")
            InsetGroupedGlassCard {
                AboutLinkRow(
                    icon = Icons.Default.Code,
                    tint = accentColor,
                    title = "Source Repository",
                    subtitle = AppConstants.REPO_URL,
                    onClick = { openUrl(AppConstants.REPO_URL) }
                )

                InsetGlassDivider(startIndent = AboutSpacing.DividerIndent)

                AboutLinkRow(
                    icon = Icons.Default.NewReleases,
                    tint = AccentAmber,
                    title = "Releases & Changelog",
                    subtitle = AppConstants.GITHUB_RELEASES_URL,
                    onClick = { openUrl(AppConstants.GITHUB_RELEASES_URL) }
                )

                InsetGlassDivider(startIndent = AboutSpacing.DividerIndent)

                AboutLinkRow(
                    icon = Icons.Default.BugReport,
                    tint = AccentViolet,
                    title = "Report an Issue",
                    subtitle = "Open GitHub Issues tracker",
                    onClick = { openUrl(AppConstants.GITHUB_ISSUES_URL) }
                )
            }

            AboutSectionLabel("STACK & MAINTAINER")
            InsetGroupedGlassCard {
                AboutInfoRow(
                    icon = Icons.Default.Layers,
                    tint = accentColor,
                    title = "UI Framework",
                    subtitle = "Jetpack Compose • Obsidian Glass"
                )
                InsetGlassDivider(startIndent = AboutSpacing.DividerIndent)
                AboutInfoRow(
                    icon = Icons.Default.PlayCircle,
                    tint = AccentAmber,
                    title = "Media Engine",
                    subtitle = "LibVLC • MediaSession • Floating Island"
                )
                InsetGlassDivider(startIndent = AboutSpacing.DividerIndent)
                AboutInfoRow(
                    icon = Icons.Default.MovieFilter,
                    tint = AccentViolet,
                    title = "Metadata & Sync",
                    subtitle = "OMDB • Watch Library • mDNS Failover"
                )
                InsetGlassDivider(startIndent = AboutSpacing.DividerIndent)
                AboutInfoRow(
                    icon = Icons.Default.Business,
                    tint = AccentEmerald,
                    title = "Maintainer",
                    subtitle = AppConstants.MAINTAINER
                )
            }

            Spacer(modifier = Modifier.height(AboutSpacing.BottomSpacer))
        }
    }

    availableRelease?.let { release ->
        UpdateAvailableDialog(
            release = release,
            onDismiss = { availableRelease = null }
        )
    }
}

@Composable
private fun AboutSectionLabel(text: String) {
    Text(
        text = text,
        color = TextTertiary,
        fontSize = 10.5.sp,
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun AboutIconBox(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(AboutSpacing.IconBoxSize)
            .clip(RoundedCornerShape(CornerRadiusBadgeMedium))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(AboutSpacing.IconSize)
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = AboutSpacing.RowHorizontal, vertical = AboutSpacing.RowVertical)
    ) {
        AboutIconBox(icon = icon, tint = tint)
        Spacer(modifier = Modifier.width(AboutSpacing.ItemGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = TextTertiary,
                fontSize = 11.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Open",
            tint = TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AboutSpacing.RowHorizontal, vertical = AboutSpacing.RowVertical)
    ) {
        AboutIconBox(icon = icon, tint = tint)
        Spacer(modifier = Modifier.width(AboutSpacing.ItemGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                fontFamily = ModernSans
            )
        }
    }
}
