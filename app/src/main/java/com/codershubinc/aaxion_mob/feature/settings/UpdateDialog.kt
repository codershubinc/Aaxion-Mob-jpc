package com.codershubinc.aaxion_mob.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.BuildConfig
import com.codershubinc.aaxion_mob.core.update.AppReleaseInfo
import com.codershubinc.aaxion_mob.core.update.AppUpdateManager
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Obsidian Glass dialog displaying a new GitHub release with changelog,
 * direct in-app APK download & install, or fallback browser link.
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

    GlassDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        accentHighlight = accentColor
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusPill)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = "Update Available",
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Update Available",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ModernSans
                )
                Text(
                    text = "${BuildConfig.VERSION_NAME} → ${release.versionName}",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (release.releaseName.isNotBlank() && release.releaseName != release.tagName) {
            Text(
                text = release.releaseName,
                color = TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = ModernSans
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        val metaLine = buildString {
            if (release.publishedAt.isNotBlank()) append("Released ${release.publishedAt}")
            if (release.apkSizeBytes > 0L) {
                if (isNotEmpty()) append(" • ")
                append(IntentUtils.formatFileSize(release.apkSizeBytes))
            }
        }
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                color = TextTertiary,
                fontSize = 11.sp,
                fontFamily = JetBrainsMono
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (release.changelog.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(Surface1)
                    .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill))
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
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (isDownloading) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Downloading APK...", color = TextSecondary, fontSize = 12.sp)
                    Text("$downloadProgress%", color = accentColor, fontSize = 12.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(CornerRadiusBar)),
                    color = accentColor,
                    trackColor = Color.White.copy(alpha = 0.1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSkipVersion != null) {
                    GlassButton(
                        text = "Skip",
                        onClick = onSkipVersion,
                        isPrimary = false,
                        cornerRadius = CornerRadiusChip
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                GlassButton(
                    text = "Later",
                    onClick = onDismiss,
                    isPrimary = false,
                    cornerRadius = CornerRadiusChip
                )
                Spacer(modifier = Modifier.width(6.dp))
                GlassButton(
                    text = if (!release.apkDownloadUrl.isNullOrBlank()) "Download & Install" else "Open Release",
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
                    isPrimary = true,
                    accentColor = accentColor,
                    cornerRadius = CornerRadiusPill
                )
            }
        }
    }
}
