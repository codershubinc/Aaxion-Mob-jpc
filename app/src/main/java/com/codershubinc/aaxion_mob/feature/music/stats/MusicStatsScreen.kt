package com.codershubinc.aaxion_mob.feature.music.stats

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.codershubinc.aaxion_mob.core.data.ArtistStatSummary
import com.codershubinc.aaxion_mob.core.data.LocalDailyStatRow
import com.codershubinc.aaxion_mob.core.data.LocalSongStatRow
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.data.SourceDeviceStatSummary
import com.codershubinc.aaxion_mob.core.media.stats.MusicStatsBackupManager
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.feature.music.player.OfflineMusicRecord
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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

    val effectiveTopSongs: List<LocalSongStatRow> = remember(selectedRange, effectiveScope, localOverview, serverSummary) {
        when (selectedRange) {
            StatsTimeRange.TODAY -> localOverview.todayTopSongs
            StatsTimeRange.WEEK -> localOverview.weekTopSongs
            StatsTimeRange.ALL -> if (effectiveScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null && serverSummary.topSongs.isNotEmpty()) {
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
    }

    val effectiveTopArtists: List<ArtistStatSummary> = remember(effectiveScope, localOverview, serverSummary) {
        if (effectiveScope == StatsDeviceScope.ALL_DEVICES && serverSummary != null && serverSummary.topArtists.isNotEmpty()) {
            serverSummary.topArtists.map { a ->
                ArtistStatSummary(
                    artist = a.artist,
                    playCount = a.playCount,
                    totalListenMs = a.totalListenMs,
                    trackCount = a.trackCount,
                    artistKey = a.artistKey,
                    imageUrl = a.imageUrl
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
            contentPadding = PaddingValues(top = StatsSpacing.CompactGap, bottom = StatsSpacing.ListBottomPadding),
            verticalArrangement = Arrangement.spacedBy(StatsSpacing.SectionGap)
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
                        Column(verticalArrangement = Arrangement.spacedBy(StatsSpacing.SectionGap)) {
                            if (effectiveTopArtists.isNotEmpty()) {
                                TopArtistsCard(
                                    artists = effectiveTopArtists.take(8),
                                    serverUri = serverUri,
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
                            horizontalArrangement = Arrangement.spacedBy(StatsSpacing.SectionGap)
                        ) {
                            if (effectiveTopArtists.isNotEmpty()) {
                                TopArtistsCard(
                                    artists = effectiveTopArtists.take(8),
                                    serverUri = serverUri,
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
