package com.codershubinc.aaxion_mob.feature.music.stats

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.ArtistStatSummary
import com.codershubinc.aaxion_mob.core.data.LocalDailyStatRow
import com.codershubinc.aaxion_mob.core.data.LocalSongStatRow
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.data.MusicStatsOverview
import com.codershubinc.aaxion_mob.core.data.SourceDeviceStatSummary
import com.codershubinc.aaxion_mob.core.media.stats.ImportReportDto
import com.codershubinc.aaxion_mob.core.media.stats.LocalPlaySession
import com.codershubinc.aaxion_mob.core.media.stats.MusicStatsBackupManager
import com.codershubinc.aaxion_mob.core.media.stats.NowPlayingStateDto
import com.codershubinc.aaxion_mob.core.media.stats.ServerSyncSupportState
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncUiStatus
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.feature.music.BoundedSquareThumb
import com.codershubinc.aaxion_mob.feature.music.player.OfflineMusicRecord
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.GlassModalBottomSheet
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.AaxionSuccess
import com.codershubinc.aaxion_mob.ui.theme.AaxionWarning
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBar
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCardCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicBorderSubtle
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicQuickCardBg
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class StatsTimeRange(val label: String) {
    TODAY("Today"),
    WEEK("7 Days"),
    ALL("All Time")
}

private enum class StatsDeviceScope(val label: String) {
    LOCAL("This Device"),
    ALL_DEVICES("All Devices")
}

/**
 * Full-page listening analytics view embedded inside the Music destination:
 * shows local-first & server-aggregated KPIs, 14-day chart, Top Songs/Artists,
 * Source breakdown, Recent Plays timeline, and `.json.gz` Backup / Export & Restore.
 */
@Composable
fun MusicStatsScreen(
    serverUri: String,
    token: String,
    allTracks: List<MusicTrack>,
    offlineRecords: Map<String, OfflineMusicRecord>,
    isCompactLayout: Boolean,
    onBack: () -> Unit,
    onPlaySong: (LocalSongStatRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current
    val statsDb = remember(context) { MusicStatsDb.getInstance(context) }
    val syncManager = remember(context) { StatsSyncManager.getInstance(context) }
    val backupManager = remember(context) { MusicStatsBackupManager.getInstance(context) }

    val localOverview by statsDb.overview.collectAsState()
    val syncStatus by syncManager.syncStatus.collectAsState()

    var selectedRange by remember { mutableStateOf(StatsTimeRange.WEEK) }
    var selectedScope by remember { mutableStateOf(StatsDeviceScope.LOCAL) }
    var showBackupSheet by remember { mutableStateOf(false) }

    val serverSummary = syncStatus.serverSummary
    val effectiveScope = if (selectedScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null) {
        StatsDeviceScope.ALL_DEVICES
    } else {
        StatsDeviceScope.LOCAL
    }

    val tracksByPath = remember(allTracks) { allTracks.associateBy { it.filePath } }
    val tracksById = remember(allTracks) { allTracks.associateBy { it.id } }

    val resolveSongArtwork: (LocalSongStatRow) -> String? = remember(
        serverUri,
        token,
        tracksByPath,
        tracksById,
        offlineRecords
    ) {
        { row ->
            val offlineArt = offlineRecords[row.rawPath]?.localArtworkPath
                ?.takeIf { it.isNotBlank() && File(it).exists() }
                ?.let { Uri.fromFile(File(it)).toString() }
            if (!offlineArt.isNullOrBlank()) {
                offlineArt
            } else {
                val imgPath = row.imagePath.ifBlank {
                    tracksById[row.trackId]?.imagePath
                        ?: tracksByPath[row.rawPath]?.imagePath
                        ?: offlineRecords[row.rawPath]?.imagePath
                        ?: ""
                }
                if (imgPath.isNotBlank() && serverUri.isNotBlank()) {
                    AaxionUrlBuilder.buildMusicArtworkUrl(serverUri, imgPath, token)
                } else {
                    backupManager.getArtworkFileForSongKey(row.songKey)
                        .takeIf { it.exists() }
                        ?.let { Uri.fromFile(it).toString() }
                }
            }
        }
    }

    val effectiveTopSongs: List<LocalSongStatRow> = remember(effectiveScope, localOverview, serverSummary) {
        if (effectiveScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null && serverSummary.topSongs.isNotEmpty()) {
            serverSummary.topSongs.map { s ->
                LocalSongStatRow(
                    songKey = s.songKey,
                    trackId = s.trackId,
                    title = s.title,
                    artists = s.artists,
                    album = s.album,
                    playCount = s.playCount,
                    totalListenMs = s.totalListenMs,
                    lastPlayedMs = s.lastPlayedMs,
                    rawPath = s.rawPath,
                    imagePath = s.imagePath
                )
            }
        } else {
            localOverview.topSongs
        }
    }

    val effectiveTopArtists: List<ArtistStatSummary> = remember(effectiveScope, localOverview, serverSummary) {
        if (effectiveScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null && serverSummary.topArtists.isNotEmpty()) {
            serverSummary.topArtists.map { a ->
                ArtistStatSummary(
                    artist = a.artist,
                    playCount = a.playCount,
                    totalListenMs = a.totalListenMs,
                    trackCount = a.trackCount
                )
            }
        } else {
            localOverview.topArtists
        }
    }

    val effectiveDaily: List<LocalDailyStatRow> = remember(effectiveScope, localOverview, serverSummary) {
        if (effectiveScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null && serverSummary.recentDaily.isNotEmpty()) {
            val map = serverSummary.recentDaily.associateBy { it.dateLocal }
            val today = LocalDate.now()
            (13 downTo 0).map { offset ->
                val key = today.minusDays(offset.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
                val remote = map[key]
                LocalDailyStatRow(
                    dateLocal = key,
                    playCount = remote?.playCount ?: 0L,
                    totalListenMs = remote?.totalListenMs ?: 0L
                )
            }
        } else {
            localOverview.dailyHistory
        }
    }

    val effectiveSources: List<SourceDeviceStatSummary> = remember(effectiveScope, localOverview, serverSummary) {
        if (effectiveScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null && serverSummary.perDevice.isNotEmpty()) {
            serverSummary.perDevice.map { d ->
                val label = listOfNotNull(
                    d.deviceName.takeIf { it.isNotBlank() },
                    d.platform.takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { d.sourceApp.ifBlank { "Device" } }
                SourceDeviceStatSummary(
                    sourceApp = label,
                    playCount = d.playCount,
                    totalListenMs = d.totalListenMs
                )
            }
        } else {
            localOverview.sourceBreakdown
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AaxionBg)
    ) {
        StatsTopBar(
            syncStatus = syncStatus,
            pendingDirtyCount = localOverview.pendingDirtyCount,
            accentColor = accentColor,
            isCompactLayout = isCompactLayout,
            onBack = onBack,
            onSyncNow = {
                syncManager.triggerManualSync()
                AaxionToast.show(context, "Checking server & syncing stats...")
            },
            onOpenBackups = { showBackupSheet = true }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            syncStatus.activeNowPlaying?.takeIf {
                it.title.isNotBlank() && it.playbackStatus.equals("Playing", ignoreCase = true)
            }?.let { liveNow ->
                item(key = "stats_live_now_playing") {
                    LiveNowPlayingBanner(
                        nowPlaying = liveNow,
                        accentColor = accentColor
                    )
                }
            }

            item(key = "stats_filters") {
                StatsFilterRow(
                    selectedRange = selectedRange,
                    selectedScope = effectiveScope,
                    hasServerSummary = serverSummary != null,
                    accentColor = accentColor,
                    onSelectRange = { selectedRange = it },
                    onSelectScope = { selectedScope = it }
                )
            }

            item(key = "stats_kpis") {
                StatsKpiSection(
                    range = selectedRange,
                    scope = effectiveScope,
                    localOverview = localOverview,
                    serverSummary = serverSummary,
                    accentColor = accentColor,
                    isCompactLayout = isCompactLayout
                )
            }

            item(key = "stats_chart") {
                DailyActivityChartCard(
                    days = effectiveDaily,
                    accentColor = accentColor
                )
            }

            item(key = "stats_top_songs") {
                TopSongsSectionCard(
                    songs = effectiveTopSongs.take(10),
                    accentColor = accentColor,
                    resolveArtwork = resolveSongArtwork,
                    onPlaySong = onPlaySong
                )
            }

            if (effectiveTopArtists.isNotEmpty() || effectiveSources.isNotEmpty()) {
                item(key = "stats_artists_sources") {
                    if (isCompactLayout) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (effectiveTopArtists.isNotEmpty()) {
                                TopArtistsCard(
                                    artists = effectiveTopArtists.take(8),
                                    accentColor = accentColor
                                )
                            }
                            if (effectiveSources.isNotEmpty()) {
                                SourceBreakdownCard(
                                    sources = effectiveSources,
                                    accentColor = accentColor
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (effectiveTopArtists.isNotEmpty()) {
                                TopArtistsCard(
                                    artists = effectiveTopArtists.take(8),
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (effectiveSources.isNotEmpty()) {
                                SourceBreakdownCard(
                                    sources = effectiveSources,
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "stats_recent_plays") {
                RecentSessionsCard(
                    sessions = localOverview.recentSessions.take(15),
                    accentColor = accentColor
                )
            }
        }
    }

    if (showBackupSheet) {
        StatsBackupSheet(
            backupManager = backupManager,
            syncManager = syncManager,
            statsDb = statsDb,
            accentColor = accentColor,
            onDismiss = { showBackupSheet = false }
        )
    }
}

@Composable
private fun LiveNowPlayingBanner(
    nowPlaying: NowPlayingStateDto,
    accentColor: Color
) {
    GlassCard(
        cornerRadius = CornerRadiusCardCompact,
        accentHighlight = AccentEmerald.copy(alpha = 0.45f),
        isHighlighted = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(AccentEmerald.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "LIVE • ${nowPlaying.deviceName.ifBlank { nowPlaying.platform.ifBlank { "Remote Device" } }}",
                    color = AccentEmerald,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = nowPlaying.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val artistLabel = nowPlaying.artists.joinToString(", ")
                if (artistLabel.isNotBlank()) {
                    Text(
                        text = artistLabel,
                        color = MusicTextSecondary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = formatStatsDuration(nowPlaying.positionMs),
                color = accentColor,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StatsTopBar(
    syncStatus: StatsSyncUiStatus,
    pendingDirtyCount: Int,
    accentColor: Color,
    isCompactLayout: Boolean,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenBackups: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            GlassPillIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Music Library",
                tint = TextPrimary
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Listening Stats",
                    color = TextPrimary,
                    fontSize = if (isCompactLayout) 20.sp else 23.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SyncStatusLine(
                    syncStatus = syncStatus,
                    pendingDirtyCount = pendingDirtyCount
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassPillIconButton(
                onClick = onOpenBackups,
                icon = Icons.Rounded.Backup,
                contentDescription = "Backup & Restore Stats",
                tint = accentColor
            )

            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.40f), RoundedCornerShape(CornerRadiusPill))
                    .clickable(onClick = onSyncNow)
                    .padding(horizontal = if (isCompactLayout) 10.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (syncStatus.isSyncing) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Sync Stats",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (!isCompactLayout) {
                    Text(
                        text = if (syncStatus.isSyncing) "Syncing" else "Sync",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

}

@Composable
private fun SyncStatusLine(
    syncStatus: StatsSyncUiStatus,
    pendingDirtyCount: Int
) {
    val (label, tint, icon) = when {
        syncStatus.wsConnected -> Triple("Live WS Sync Active", AaxionSuccess, Icons.Rounded.CloudDone)
        syncStatus.serverSyncState == ServerSyncSupportState.SUPPORTED -> Triple(
            "Server Sync Ready",
            AaxionSuccess,
            Icons.Rounded.CloudDone
        )
        syncStatus.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> Triple(
            "Local Tracking • Server Pending",
            AaxionWarning,
            Icons.Rounded.CloudQueue
        )
        syncStatus.serverSyncState == ServerSyncSupportState.OFFLINE -> Triple(
            "Offline • Saved Locally",
            MusicTextMuted,
            Icons.Rounded.CloudOff
        )
        else -> Triple("Local-First Tracking", MusicTextMuted, Icons.Rounded.CloudQueue)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        val suffix = if (pendingDirtyCount > 0) " • $pendingDirtyCount queued" else ""
        Text(
            text = "$label$suffix",
            color = MusicTextMuted,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatsFilterRow(
    selectedRange: StatsTimeRange,
    selectedScope: StatsDeviceScope,
    hasServerSummary: Boolean,
    accentColor: Color,
    onSelectRange: (StatsTimeRange) -> Unit,
    onSelectScope: (StatsDeviceScope) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatsTimeRange.entries.forEach { range ->
            val selected = range == selectedRange
            StatsFilterChip(
                label = range.label,
                selected = selected,
                accentColor = accentColor,
                onClick = { onSelectRange(range) }
            )
        }

        if (hasServerSummary) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(MusicCardBorder)
            )
            StatsDeviceScope.entries.forEach { scope ->
                val selected = scope == selectedScope
                StatsFilterChip(
                    label = scope.label,
                    selected = selected,
                    accentColor = AccentEmerald,
                    onClick = { onSelectScope(scope) }
                )
            }
        }
    }
}

@Composable
private fun StatsFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusChip)
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.20f) else MusicSpotlightDark)
            .border(
                width = 1.dp,
                color = if (selected) accentColor.copy(alpha = 0.65f) else MusicCardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accentColor else MusicTextSecondary,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun StatsKpiSection(
    range: StatsTimeRange,
    scope: StatsDeviceScope,
    localOverview: MusicStatsOverview,
    serverSummary: com.codershubinc.aaxion_mob.core.media.stats.MusicStatsSummaryResponse?,
    accentColor: Color,
    isCompactLayout: Boolean
) {
    val useServer = scope == StatsDeviceScope.ALL_DEVICES && serverSummary != null
    val listenMs: Long
    val playCount: Long
    val periodLabel: String

    when (range) {
        StatsTimeRange.TODAY -> {
            periodLabel = "Today"
            listenMs = if (useServer) serverSummary?.today?.totalListenMs ?: localOverview.todayListenMs else localOverview.todayListenMs
            playCount = if (useServer) serverSummary?.today?.playCount ?: localOverview.todayPlayCount else localOverview.todayPlayCount
        }
        StatsTimeRange.WEEK -> {
            periodLabel = "Last 7 Days"
            listenMs = localOverview.weekListenMs
            playCount = localOverview.weekPlayCount
        }
        StatsTimeRange.ALL -> {
            periodLabel = "All Time"
            listenMs = if (useServer) serverSummary?.totalListenMs ?: localOverview.totalListenMs else localOverview.totalListenMs
            playCount = if (useServer) serverSummary?.totalPlayCount ?: localOverview.totalPlayCount else localOverview.totalPlayCount
        }
    }

    val uniqueSongs = if (useServer) {
        serverSummary?.uniqueSongsCount ?: localOverview.uniqueSongsCount
    } else {
        localOverview.uniqueSongsCount
    }

    val cards = listOf(
        StatsKpiData(
            title = "Listen Time ($periodLabel)",
            value = formatStatsDuration(listenMs),
            subtitle = "${formatStatsDuration(localOverview.todayListenMs)} today",
            accent = accentColor,
            icon = Icons.Rounded.MusicNote
        ),
        StatsKpiData(
            title = "Counted Plays",
            value = playCount.toString(),
            subtitle = "${localOverview.totalPlayCount} total logged",
            accent = AccentEmerald,
            icon = Icons.Rounded.PlayArrow
        ),
        StatsKpiData(
            title = "Active Streak",
            value = "${localOverview.streakDays}d",
            subtitle = if (localOverview.streakDays > 0) "Daily listening active" else "Play a track today",
            accent = AccentAmber,
            icon = Icons.Rounded.LocalFireDepartment
        ),
        StatsKpiData(
            title = "Unique Tracks",
            value = uniqueSongs.toString(),
            subtitle = if (localOverview.pendingDirtyCount > 0) "${localOverview.pendingDirtyCount} queued for sync" else "All local sessions saved",
            accent = accentColor,
            icon = Icons.Rounded.Devices
        )
    )

    if (isCompactLayout) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatsKpiCard(cards[0], modifier = Modifier.weight(1f))
                StatsKpiCard(cards[1], modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatsKpiCard(cards[2], modifier = Modifier.weight(1f))
                StatsKpiCard(cards[3], modifier = Modifier.weight(1f))
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cards.forEach { card ->
                StatsKpiCard(card, modifier = Modifier.weight(1f))
            }
        }
    }
}

private data class StatsKpiData(
    val title: String,
    val value: String,
    val subtitle: String,
    val accent: Color,
    val icon: ImageVector
)

@Composable
private fun StatsKpiCard(
    data: StatsKpiData,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = CornerRadiusCardCompact,
        accentHighlight = data.accent.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = data.title,
                    color = MusicTextMuted,
                    fontSize = 11.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = data.accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = data.value,
                color = TextPrimary,
                fontSize = 22.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = data.subtitle,
                color = TextTertiary,
                fontSize = 10.5.sp,
                fontFamily = ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyActivityChartCard(
    days: List<LocalDailyStatRow>,
    accentColor: Color
) {
    var selectedIdx by remember(days) { mutableStateOf(days.lastIndex.coerceAtLeast(0)) }
    val maxMs = remember(days) { (days.maxOfOrNull { it.totalListenMs } ?: 0L).coerceAtLeast(1L) }
    val selectedDay = days.getOrNull(selectedIdx)

    GlassCard(
        cornerRadius = CornerRadiusCard,
        accentHighlight = accentColor.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "14-DAY LISTENING ACTIVITY",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    if (selectedDay != null) {
                        Text(
                            text = "${formatShortDateLabel(selectedDay.dateLocal)} • ${formatStatsDuration(selectedDay.totalListenMs)} • ${selectedDay.playCount} plays",
                            color = accentColor,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { index, day ->
                    val frac = if (day.totalListenMs > 0L) {
                        (day.totalListenMs.toFloat() / maxMs.toFloat()).coerceIn(0.10f, 1f)
                    } else {
                        0.06f
                    }
                    val isSelected = index == selectedIdx
                    val hasActivity = day.totalListenMs > 0L
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(CornerRadiusBar))
                            .clickable { selectedIdx = index },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac)
                                .clip(RoundedCornerShape(CornerRadiusBar))
                                .background(
                                    when {
                                        isSelected -> accentColor
                                        hasActivity -> accentColor.copy(alpha = 0.45f)
                                        else -> Surface2
                                    }
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = TextPrimary.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(CornerRadiusBar)
                                        )
                                    } else Modifier
                                )
                        )
                    }
                }
            }

            if (days.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatShortDateLabel(days.first().dateLocal),
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono
                    )
                    Text(
                        text = formatShortDateLabel(days[days.size / 2].dateLocal),
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono
                    )
                    Text(
                        text = "Today",
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono
                    )
                }
            }
        }
    }

}

@Composable
private fun TopSongsSectionCard(
    songs: List<LocalSongStatRow>,
    accentColor: Color,
    resolveArtwork: (LocalSongStatRow) -> String?,
    onPlaySong: (LocalSongStatRow) -> Unit
) {
    StatsSectionTitle(title = "TOP TRACKS", badge = songs.size.toString(), accentColor = accentColor)
    Spacer(modifier = Modifier.height(8.dp))

    if (songs.isEmpty()) {
        EmptyStatsPlaceholder(
            title = "No tracked songs yet",
            subtitle = "Play music in AaxionMob to build your listening rankings and time-of-day stats."
        )
        return
    }

    InsetGroupedGlassCard(accentHighlight = accentColor.copy(alpha = 0.22f)) {
        songs.forEachIndexed { idx, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlaySong(row) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${idx + 1}",
                    color = if (idx < 3) accentColor else TextTertiary,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(20.dp)
                )

                BoundedSquareThumb(
                    artworkUrl = resolveArtwork(row),
                    size = 42.dp,
                    cornerRadius = CornerRadiusSmall,
                    accentTint = accentColor,
                    fallbackIcon = Icons.Rounded.MusicNote
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = row.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = row.artists.joinToString(", ").ifBlank { row.album.ifBlank { "Aaxion Library" } },
                        color = MusicTextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${row.playCount} plays",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatStatsDuration(row.totalListenMs),
                        color = TextTertiary,
                        fontSize = 10.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono
                    )
                }
            }
            if (idx < songs.lastIndex) {
                InsetGlassDivider(startIndent = 84.dp)
            }
        }
    }
}

@Composable
private fun TopArtistsCard(
    artists: List<ArtistStatSummary>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        StatsSectionTitle(title = "TOP ARTISTS", badge = artists.size.toString(), accentColor = accentColor)
        Spacer(modifier = Modifier.height(8.dp))
        InsetGroupedGlassCard {
            artists.forEachIndexed { idx, artist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Surface2)
                            .border(1.dp, MusicCardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = if (idx < 3) accentColor else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.artist,
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${artist.trackCount} track(s) • ${artist.playCount} plays",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans
                        )
                    }
                    Text(
                        text = formatStatsDuration(artist.totalListenMs),
                        color = MusicTextSecondary,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (idx < artists.lastIndex) {
                    InsetGlassDivider(startIndent = 56.dp)
                }
            }
        }
    }

}

@Composable
private fun SourceBreakdownCard(
    sources: List<SourceDeviceStatSummary>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        StatsSectionTitle(title = "SOURCE BREAKDOWN", badge = sources.size.toString(), accentColor = AccentEmerald)
        Spacer(modifier = Modifier.height(8.dp))
        InsetGroupedGlassCard {
            val maxListen = (sources.maxOfOrNull { it.totalListenMs } ?: 1L).coerceAtLeast(1L)
            sources.forEachIndexed { idx, src ->
                val ratio = (src.totalListenMs.toFloat() / maxListen.toFloat()).coerceIn(0.06f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatSourceAppName(src.sourceApp),
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${src.playCount} plays • ${formatStatsDuration(src.totalListenMs)}",
                            color = MusicTextSecondary,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMono
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(CornerRadiusMicro))
                            .background(Surface2)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(CornerRadiusMicro))
                                .background(Brush.horizontalGradient(listOf(accentColor, AccentEmerald)))
                        )
                    }
                }
                if (idx < sources.lastIndex) {
                    InsetGlassDivider(startIndent = 14.dp)
                }
            }
        }
    }

}

@Composable
private fun RecentSessionsCard(
    sessions: List<LocalPlaySession>,
    accentColor: Color
) {
    StatsSectionTitle(title = "RECENT SESSIONS", badge = sessions.size.toString(), accentColor = accentColor)
    Spacer(modifier = Modifier.height(8.dp))

    if (sessions.isEmpty()) {
        EmptyStatsPlaceholder(
            title = "No recent listening sessions",
            subtitle = "Elapsed active playback is logged locally and stays safe across restarts and normal sign-outs."
        )
        return
    }

    InsetGroupedGlassCard {
        sessions.forEachIndexed { idx, s ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                        .background(if (s.countedPlay) accentColor.copy(alpha = 0.16f) else Surface2),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (s.countedPlay) Icons.Rounded.MusicNote else Icons.Rounded.History,
                        contentDescription = null,
                        tint = if (s.countedPlay) accentColor else TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.title,
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val artistsStr = s.artists.joinToString(", ").ifBlank { formatSourceAppName(s.sourceApp) }
                    Text(
                        text = "${formatSessionClock(s.startedAtMs)} • $artistsStr",
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = formatStatsDuration(s.listenedMs),
                        color = if (s.countedPlay) TextPrimary else MusicTextMuted,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            !s.dirty -> "Synced"
                            s.countedPlay -> "Counted • Queued"
                            else -> "Partial • Queued"
                        },
                        color = if (!s.dirty) AaxionSuccess else TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = ModernSans
                    )
                }
            }
            if (idx < sessions.lastIndex) {
                InsetGlassDivider(startIndent = 54.dp)
            }
        }
    }
}

@Composable
private fun StatsSectionTitle(
    title: String,
    badge: String,
    accentColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 12.5.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(CornerRadiusCompact))
                .background(accentColor.copy(alpha = 0.16f))
                .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusCompact))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = badge,
                color = accentColor,
                fontSize = 10.5.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyStatsPlaceholder(
    title: String,
    subtitle: String
) {
    GlassCard(cornerRadius = CornerRadiusCardCompact) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.5.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = MusicTextMuted,
                fontSize = 12.sp,
                fontFamily = ModernSans
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatsBackupSheet(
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
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Local Backups & Restore",
                color = TextPrimary,
                fontSize = 17.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Compressed daily `.json.gz` snapshots (7-day retention) protect your history. Import supports Aaxion `.json.gz` as well as legacy Synker `klient` & `synkerd` `.json` backups.",
                color = MusicTextSecondary,
                fontSize = 12.sp,
                fontFamily = ModernSans
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassButton(
                    text = "Export JSON",
                    icon = Icons.Rounded.FileUpload,
                    isPrimary = true,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        exportLauncher.launch("aaxion_stats_backup_$stamp.json")
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Import",
                    icon = Icons.Rounded.FileDownload,
                    isPrimary = false,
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
                GlassButton(
                    text = "Download Server Backup (.json.gz)",
                    icon = Icons.Rounded.CloudDone,
                    isPrimary = false,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        val stamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        exportServerGzLauncher.launch("aaxion_server_backup_$stamp.json.gz")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            GlassButton(
                text = "Save Daily Snapshot Now",
                icon = Icons.Rounded.Backup,
                isPrimary = false,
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
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (dailyBackups.isNotEmpty()) {
                Text(
                    text = "RECENT DAILY SNAPSHOTS (TAP TO RESTORE MERGE)",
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            InsetGlassDivider(startIndent = 36.dp)
                        }
                    }
                }
            }
        }
    }

    val dryRunReport = pendingDryRunReport
    val previewUri = pendingImportUri
    if (dryRunReport != null && previewUri != null) {
        GlassDialog(
            onDismissRequest = {
                pendingDryRunReport = null
                pendingImportUri = null
            },
            accentHighlight = accentColor
        ) {
            Text(
                text = "Confirm Streaming Import",
                color = TextPrimary,
                fontSize = 17.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Format: ${dryRunReport.format.ifBlank { "auto" }} • Device: ${dryRunReport.deviceName.ifBlank { dryRunReport.deviceId }}",
                color = accentColor,
                fontSize = 12.sp,
                fontFamily = JetBrainsMono
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildString {
                    appendLine("Tracks: ${dryRunReport.tracksImported} (linked: ${dryRunReport.linkedAaxionTracks})")
                    appendLine("Plays to import: ${dryRunReport.playsImported} (dupes skipped: ${dryRunReport.playsSkippedDupes})")
                    appendLine("Daily rows: ${dryRunReport.dailyStatsImported} • Artwork saved: ${dryRunReport.artworksSaved}")
                    if (dryRunReport.warnings.isNotEmpty()) {
                        append("Warnings: ${dryRunReport.warnings.joinToString("; ")}")
                    }
                }.trim(),
                color = MusicTextSecondary,
                fontSize = 12.sp,
                fontFamily = ModernSans
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassButton(
                    text = "Cancel",
                    isPrimary = false,
                    enabled = !busyAction,
                    accentColor = accentColor,
                    onClick = {
                        pendingDryRunReport = null
                        pendingImportUri = null
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Commit Import",
                    isPrimary = true,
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

private fun formatStatsDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    if (totalSec < 60L) return "${totalSec}s"
    val totalMin = totalSec / 60L
    val hours = totalMin / 60L
    val remMin = totalMin % 60L
    return if (hours > 0L) "${hours}h ${remMin}m" else "${totalMin}m"
}

private fun formatShortDateLabel(isoDate: String): String {
    return runCatching {
        val parsed = LocalDate.parse(isoDate, DateTimeFormatter.ISO_LOCAL_DATE)
        "${parsed.monthValue}/${parsed.dayOfMonth}"
    }.getOrElse { isoDate }
}

private fun formatSessionClock(utcMs: Long): String {
    if (utcMs <= 0L) return "--:--"
    return runCatching {
        val zdt = Instant.ofEpochMilli(utcMs).atZone(ZoneId.systemDefault())
        zdt.format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
    }.getOrElse { "--:--" }
}

private fun formatSourceAppName(sourceApp: String): String = when (sourceApp.lowercase()) {
    "aaxion_mob" -> "Aaxion Mob"
    "aaxion_desk" -> "Aaxion Desk"
    "com.apple.android.music" -> "Apple Music"
    else -> sourceApp.ifBlank { "Aaxion Mob" }
}
