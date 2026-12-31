package com.codershubinc.aaxion_mob.feature.settings.modals

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.BuildConfig
import com.codershubinc.aaxion_mob.core.update.AppReleaseInfo
import com.codershubinc.aaxion_mob.core.update.AppUpdateManager
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBar
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * Obsidian Flagship dialog displaying a new GitHub release with grouped release specs,
 * scrollable changelog, and direct in-app APK download & install.
 */
@Composable
fun UpdateAvailableDialog(
    release: AppReleaseInfo,
    onDismiss: () -> Unit,
    onSkipVersion: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val scope = rememberCoroutineScope()

    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }

    val badgeShape = RoundedCornerShape(CornerRadiusSmall)

    GlassDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        accentHighlight = accentColor,
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(badgeShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.35f), badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = "Update Available",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "APP UPDATE",
                    color = accentColor,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "Update Available",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ModernSans
                )
            }
            AaxionIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Close",
                onClick = onDismiss,
                variant = AaxionButtonVariant.SECONDARY,
                size = 28.dp,
                iconSize = 14.dp,
                enabled = !isDownloading,
                cornerRadius = CornerRadiusSmall,
                accentColor = accentColor
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val metadataRows = buildList {
            add(Triple("Version", "${BuildConfig.VERSION_NAME} → ${release.versionName}", accentColor))
            if (release.releaseName.isNotBlank() && release.releaseName != release.tagName) {
                add(Triple("Release", release.releaseName, TextPrimary))
            }
            if (release.publishedAt.isNotBlank()) {
                add(Triple("Published", release.publishedAt, TextSecondary))
            }
            if (release.apkSizeBytes > 0L) {
                add(Triple("Package Size", IntentUtils.formatFileSize(release.apkSizeBytes), TextSecondary))
            }
        }

        InsetGroupedGlassCard(
            cornerRadius = CornerRadiusMedium,
            backgroundColor = GlassSurfaceTint
        ) {
            metadataRows.forEachIndexed { idx, (label, value, color) ->
                if (idx > 0) InsetGlassDivider(startIndent = 14.dp)
                UpdateMetaRow(
                    label = label,
                    value = value,
                    valueFont = if (label == "Release") ModernSans else JetBrainsMono,
                    valueColor = color
                )
            }
        }

        if (release.changelog.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            InsetGroupedGlassCard(
                cornerRadius = CornerRadiusMedium,
                backgroundColor = Surface1
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = release.changelog,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = ModernSans,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (isDownloading) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Downloading APK...",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = ModernSans
                    )
                    Text(
                        text = "$downloadProgress%",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(CornerRadiusBar)),
                    color = accentColor,
                    trackColor = Surface2
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSkipVersion != null) {
                    AaxionButton(
                        text = "Skip",
                        onClick = onSkipVersion,
                        variant = AaxionButtonVariant.GHOST,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
                AaxionButton(
                    text = "Later",
                    onClick = onDismiss,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
                AaxionButton(
                    text = if (!release.apkDownloadUrl.isNullOrBlank()) "Download" else "Open Release",
                    icon = if (!release.apkDownloadUrl.isNullOrBlank()) Icons.Default.Download else null,
                    onClick = {
                        if (!release.apkDownloadUrl.isNullOrBlank()) {
                            isDownloading = true
                            downloadProgress = 0
                            scope.launch {
                                val res = AppUpdateManager.downloadAndInstallApk(
                                    context = context,
                                    release = release,
                                    onProgress = { pct -> downloadProgress = pct }
                                )
                                isDownloading = false
                                res.onFailure { err ->
                                    AaxionToast.error(err.localizedMessage ?: "Update download failed")
                                }.onSuccess {
                                    onDismiss()
                                }
                            }
                        } else {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            onDismiss()
                        }
                    },
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun UpdateMetaRow(
    label: String,
    value: String,
    valueFont: FontFamily,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextTertiary,
            fontSize = 11.5.sp,
            fontFamily = ModernSans
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontFamily = valueFont,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
