package com.codershubinc.aaxion_mob.feature.music.stats

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.media.stats.ImportReportDto
import com.codershubinc.aaxion_mob.core.media.stats.MusicStatsBackupManager
import com.codershubinc.aaxion_mob.core.media.stats.ServerSyncSupportState
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.GlassModalBottomSheet
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicQuickCardBg
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsBackupSheet(
    backupManager: MusicStatsBackupManager,
    syncManager: StatsSyncManager,
    statsDb: MusicStatsDb,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncStatus by syncManager.syncStatus.collectAsState()
    var dailyBackups by remember { mutableStateOf(backupManager.listDailyBackups()) }
    var busyAction by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingDryRunReport by remember { mutableStateOf<ImportReportDto?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busyAction = true
                val ok = backupManager.exportBackupToUri(uri)
                busyAction = false
                AaxionToast.show(
                    context,
                    if (ok) "Stats & playback backup exported" else "Failed to export backup"
                )
            }
        }
    }

    val exportServerGzLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gzip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busyAction = true
                val ok = syncManager.exportServerBackupToUri(uri)
                busyAction = false
                AaxionToast.show(
                    context,
                    if (ok) "Server backup streamed (.json.gz)" else "Server backup unavailable"
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busyAction = true
                if (syncStatus.serverSyncState == ServerSyncSupportState.SUPPORTED) {
                    val preview = syncManager.uploadSynkerImportFile(uri = uri, dryRun = true)
                    busyAction = false
                    if (preview != null) {
                        pendingImportUri = uri
                        pendingDryRunReport = preview
                        return@launch
                    }
                }
                val fileSizeBytes = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                }.getOrDefault(-1L)
                if (fileSizeBytes > 15L * 1024L * 1024L) {
                    busyAction = false
                    AaxionToast.show(
                        context,
                        "Large backup (${fileSizeBytes / (1024 * 1024)} MB). Connect to server to stream import safely."
                    )
                    return@launch
                }
                val res = backupManager.importBackupFromUri(uri)
                busyAction = false
                if (res != null) {
                    statsDb.refreshOverview()
                    val formatLabel = when (res.importedFormat) {
                        "klient" -> "Synker Klient"
                        "synkerd" -> "Synker Daemon"
                        else -> "Aaxion Backup"
                    }
                    AaxionToast.show(
                        context,
                        "Imported $formatLabel: ${res.mergedMusicSessions} records"
                    )
                    syncManager.syncDirtyMusicSessions(forceProbe = false)
                } else {
                    AaxionToast.show(context, "Invalid backup archive")
                }
            }
        }
    }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StatsSpacing.SheetHorizontal)
                .padding(bottom = StatsSpacing.SheetBottom),
            verticalArrangement = Arrangement.spacedBy(StatsSpacing.SectionGap)
        ) {
            Text(
                text = "Local Backups & Restore",
                color = TextPrimary,
                fontSize = 17.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Daily `.json.gz` snapshots keep 7 days locally. Import merges Aaxion `.json.gz` and Synker `.json` backups.",
                color = MusicTextSecondary,
                fontSize = 12.sp,
                fontFamily = ModernSans
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
            ) {
                AaxionButton(
                    text = "Export JSON",
                    icon = Icons.Rounded.FileUpload,
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.MD,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        exportLauncher.launch("aaxion_stats_backup_$stamp.json")
                    },
                    modifier = Modifier.weight(1f)
                )
                AaxionButton(
                    text = "Import",
                    icon = Icons.Rounded.FileDownload,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.MD,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        importLauncher.launch(
                            arrayOf("application/json", "application/gzip", "application/octet-stream", "*/*")
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (syncStatus.serverSyncState == ServerSyncSupportState.SUPPORTED) {
                AaxionButton(
                    text = "Download Server Backup (.json.gz)",
                    icon = Icons.Rounded.CloudDone,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.MD,
                    fullWidth = true,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        exportServerGzLauncher.launch("aaxion_server_backup_$stamp.json.gz")
                    }
                )
            }

            AaxionButton(
                text = "Save Daily Snapshot Now",
                icon = Icons.Rounded.Backup,
                variant = AaxionButtonVariant.TONAL,
                size = AaxionButtonSize.MD,
                fullWidth = true,
                isLoading = busyAction,
                enabled = !busyAction,
                accentColor = accentColor,
                onClick = {
                    scope.launch {
                        busyAction = true
                        val file = backupManager.ensureDailyBackup(forceOverwrite = true)
                        dailyBackups = backupManager.listDailyBackups()
                        busyAction = false
                        AaxionToast.show(
                            context,
                            if (file != null) "Snapshot updated: ${file.name}" else "Snapshot failed"
                        )
                    }
                }
            )

            if (dailyBackups.isNotEmpty()) {
                Text(
                    text = "DAILY SNAPSHOTS (TAP TO RESTORE MERGE)",
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                InsetGroupedGlassCard(backgroundColor = MusicQuickCardBg) {
                    dailyBackups.take(5).forEachIndexed { idx, file ->
                        val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !busyAction) {
                                    scope.launch {
                                        busyAction = true
                                        val res = backupManager.importBackupFromFile(file)
                                        busyAction = false
                                        if (res != null) {
                                            statsDb.refreshOverview()
                                            AaxionToast.show(
                                                context,
                                                "Restored ${res.mergedMusicSessions} sessions & ${res.mergedPlaybackItems} items"
                                            )
                                        } else {
                                            AaxionToast.show(context, "Could not read snapshot")
                                        }
                                    }
                                }
                                .padding(horizontal = StatsSpacing.CardPadding, vertical = StatsSpacing.RowVertical),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.ItemGap),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = file.name,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${sizeKb} KB",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                fontFamily = JetBrainsMono
                            )
                        }
                        if (idx < minOf(4, dailyBackups.lastIndex)) {
                            InsetGlassDivider(startIndent = StatsSpacing.HeaderButtonSize)
                        }
                    }
                }
            }
        }
    }

    val dryRunReport = pendingDryRunReport
    val previewUri = pendingImportUri
    if (dryRunReport != null && previewUri != null) {
        val badgeShape = RoundedCornerShape(CornerRadiusSmall)
        GlassDialog(
            onDismissRequest = {
                pendingDryRunReport = null
                pendingImportUri = null
            },
            accentHighlight = accentColor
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
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "IMPORT PREVIEW",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "Confirm Streaming Import",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                }
                AaxionIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = {
                        pendingDryRunReport = null
                        pendingImportUri = null
                    },
                    variant = AaxionButtonVariant.SECONDARY,
                    size = 28.dp,
                    iconSize = 14.dp,
                    enabled = !busyAction,
                    cornerRadius = CornerRadiusSmall,
                    accentColor = accentColor
                )
            }
            Spacer(modifier = Modifier.height(StatsSpacing.ItemGap))
            val previewRows = listOf(
                "Format" to dryRunReport.format.ifBlank { "auto" },
                "Device" to dryRunReport.deviceName.ifBlank { dryRunReport.deviceId },
                "Tracks Imported" to "${dryRunReport.tracksImported} (${dryRunReport.linkedAaxionTracks} linked)",
                "Plays to Import" to "${dryRunReport.playsImported} (${dryRunReport.playsSkippedDupes} skipped)",
                "Daily Rows" to dryRunReport.dailyStatsImported.toString(),
                "Artworks Saved" to dryRunReport.artworksSaved.toString()
            )
            InsetGroupedGlassCard(
                cornerRadius = CornerRadiusMedium,
                backgroundColor = GlassSurfaceTint
            ) {
                previewRows.forEachIndexed { idx, (label, value) ->
                    if (idx > 0) InsetGlassDivider(startIndent = 14.dp)
                    ImportPreviewSpecRow(label = label, value = value)
                }
            }
            if (dryRunReport.warnings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(StatsSpacing.CompactGap))
                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusSmall,
                    backgroundColor = AccentAmber.copy(alpha = 0.10f),
                    accentHighlight = AccentAmber
                ) {
                    Text(
                        text = "Warnings: ${dryRunReport.warnings.joinToString("; ")}",
                        color = AccentAmber,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(StatsSpacing.CardPadding))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
            ) {
                AaxionButton(
                    text = "Cancel",
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        pendingDryRunReport = null
                        pendingImportUri = null
                    },
                    modifier = Modifier.weight(1f)
                )
                AaxionButton(
                    text = "Commit Import",
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.SM,
                    isLoading = busyAction,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        scope.launch {
                            busyAction = true
                            val committed = syncManager.uploadSynkerImportFile(uri = previewUri, dryRun = false)
                            busyAction = false
                            pendingDryRunReport = null
                            pendingImportUri = null
                            AaxionToast.show(
                                context,
                                if (committed != null) {
                                    "Imported ${committed.playsImported} play(s) & ${committed.tracksImported} track(s)"
                                } else {
                                    "Import failed"
                                }
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ImportPreviewSpecRow(label: String, value: String) {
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
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 12.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
