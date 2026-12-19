package com.codershubinc.aaxion_mob.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Dedicated About screen displaying AaxionMob project info, repository links,
 * tech stack, and interactive update checking.
 */
@Composable
fun AboutScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val scope = rememberCoroutineScope()

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var autoCheckEnabled by remember { mutableStateOf(AppUpdateManager.isAutoCheckEnabled(context)) }
    var lastCheckStatus by remember { mutableStateOf<String?>(null) }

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
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Surface2)
                    .border(0.8.dp, GlassHairline, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "About ${AppConstants.APP_NAME}",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Project info, releases & updates",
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero App Identity Card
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
                    .border(0.9.dp, accentColor.copy(alpha = 0.35f), heroShape)
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_logo),
                    contentDescription = AppConstants.APP_NAME,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(CornerRadiusMedium))
                )

                Spacer(modifier = Modifier.height(12.dp))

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

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusPill))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    val versionLabel = if (BuildConfig.VERSION_CODENAME.isNotBlank()) {
                        "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE} • ${BuildConfig.VERSION_CODENAME}"
                    } else {
                        "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}"
                    }
                    Text(
                        text = versionLabel,
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 2. Auto-Update & Releases
            AboutSectionLabel("UPDATES")
            InsetGroupedGlassCard(accentHighlight = accentColor) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isCheckingUpdate) {
                            isCheckingUpdate = true
                            lastCheckStatus = null
                            scope.launch {
                                when (val result = AppUpdateManager.checkForUpdate()) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        availableRelease = result.release
                                        lastCheckStatus = "Update available: v${result.release.versionName}"
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        lastCheckStatus = "Up to date (v${result.currentVersion})"
                                        AaxionToast.success("AaxionMob is up to date (v${result.currentVersion})")
                                    }
                                    is UpdateCheckResult.Error -> {
                                        lastCheckStatus = result.message
                                        AaxionToast.error(result.message)
                                    }
                                }
                                isCheckingUpdate = false
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp)
                ) {
                    AboutIconBox(icon = Icons.Default.SystemUpdate, tint = accentColor)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCheckingUpdate) "Checking GitHub Releases..." else "Check for Updates",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = lastCheckStatus ?: "Check ${AppConstants.REPO_OWNER}/${AppConstants.REPO_NAME}",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = accentColor,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Check Updates",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                InsetGlassDivider(startIndent = 62.dp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    AboutIconBox(icon = Icons.Default.AutoAwesome, tint = AccentEmerald)
                    Spacer(modifier = Modifier.width(12.dp))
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
                            autoCheckEnabled = enabled
                            AppUpdateManager.setAutoCheckEnabled(context, enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = AccentEmerald
                        )
                    )
                }
            }

            // 3. Project & Repository Links
            AboutSectionLabel("PROJECT")
            InsetGroupedGlassCard {
                AboutLinkRow(
                    icon = Icons.Default.Code,
                    tint = AccentPrimary,
                    title = "Source Repository",
                    subtitle = AppConstants.REPO_URL,
                    onClick = { openUrl(AppConstants.REPO_URL) }
                )

                InsetGlassDivider(startIndent = 62.dp)

                AboutLinkRow(
                    icon = Icons.Default.NewReleases,
                    tint = AccentAmber,
                    title = "Releases & Changelog",
                    subtitle = AppConstants.GITHUB_RELEASES_URL,
                    onClick = { openUrl(AppConstants.GITHUB_RELEASES_URL) }
                )

                InsetGlassDivider(startIndent = 62.dp)

                AboutLinkRow(
                    icon = Icons.Default.BugReport,
                    tint = AccentViolet,
                    title = "Report an Issue",
                    subtitle = "Open GitHub Issues tracker",
                    onClick = { openUrl(AppConstants.GITHUB_ISSUES_URL) }
                )
            }

            // 4. Tech Stack & Credits
            AboutSectionLabel("ARCHITECTURE & STACK")
            InsetGroupedGlassCard {
                AboutInfoRow(
                    icon = Icons.Default.Layers,
                    tint = AccentPrimary,
                    title = "UI Framework",
                    subtitle = "Jetpack Compose (Material 3) • Obsidian Glass"
                )
                InsetGlassDivider(startIndent = 62.dp)
                AboutInfoRow(
                    icon = Icons.Default.PlayCircle,
                    tint = AccentAmber,
                    title = "Media Engine",
                    subtitle = "LibVLC In-App Player • MediaSession • Floating Island"
                )
                InsetGlassDivider(startIndent = 62.dp)
                AboutInfoRow(
                    icon = Icons.Default.MovieFilter,
                    tint = AccentViolet,
                    title = "Metadata & Sync",
                    subtitle = "OMDB Posters • Watch Library Scrobble • mDNS Failover"
                )
                InsetGlassDivider(startIndent = 62.dp)
                AboutInfoRow(
                    icon = Icons.Default.Business,
                    tint = AccentEmerald,
                    title = "Maintainer",
                    subtitle = AppConstants.MAINTAINER
                )
            }

            Spacer(modifier = Modifier.height(92.dp))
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
        fontFamily = ModernSans,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun AboutIconBox(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(CornerRadiusBadgeMedium))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AboutIconBox(icon = icon, tint = tint)
        Spacer(modifier = Modifier.width(12.dp))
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AboutIconBox(icon = icon, tint = tint)
        Spacer(modifier = Modifier.width(12.dp))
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
