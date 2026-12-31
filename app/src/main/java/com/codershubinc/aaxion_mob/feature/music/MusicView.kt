package com.codershubinc.aaxion_mob.feature.music

import com.codershubinc.aaxion_mob.feature.music.modals.AddMusicDialog
import com.codershubinc.aaxion_mob.feature.music.modals.AddTrackToPlaylistDialog
import com.codershubinc.aaxion_mob.feature.music.modals.EditTrackMetadataDialog
import com.codershubinc.aaxion_mob.feature.music.modals.MusicTrackDetailsDialog
import com.codershubinc.aaxion_mob.feature.music.modals.MusicTrackOptionsMenu
import com.codershubinc.aaxion_mob.feature.music.modals.RenamePlaylistDialog

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.feature.drive.FileViewModel
import com.codershubinc.aaxion_mob.feature.home.components.ContinueMusicCard
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlaylistRepository
import com.codershubinc.aaxion_mob.feature.music.player.OfflineBatchDownloadState
import com.codershubinc.aaxion_mob.feature.music.player.musicTracksToSavedItems
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicBorderSubtle
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Lightweight playback snapshot excluding high-frequency position ticks so
 * the track grid only recomposes on track or play-state transitions.
 */
private data class TrackPlaybackIdentity(
    val musicTrackId: Long? = null,
    val currentRawPath: String? = null,
    val currentTitle: String? = null,
    val currentArtworkUrl: String? = null,
    val isPlaying: Boolean = false,
    val isVisible: Boolean = false
)

/**
 * Responsive Music Library screen tailored for AMOLED portrait phones (< 600dp)
 * and tablet/landscape screens (>= 600dp).
 */
@Composable
fun MusicView(
    serverUri: String,
    token: String,
    viewModel: FileViewModel? = null,
    musicViewModel: MusicViewModel = viewModel(factory = MusicViewModel.sharedFactory()),
    tokenManager: TokenManager? = null,
    isSidebarVisible: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    isTablet: Boolean = false,
    isServerOnline: Boolean? = true
) {
    val context = LocalContext.current
    val manager = remember(context) { MusicPlayerHandler.getInstance(context) }
    val recentManager = remember(context) { RecentPlaybackManager.getInstance(context) }
    val offlineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val playlistRepository = remember(context) { MusicPlaylistRepository.getInstance(context) }

    val activeTrackState by remember(manager) {
        manager.state.map { s ->
            TrackPlaybackIdentity(
                musicTrackId = s.musicTrackId,
                currentRawPath = s.currentFile?.rawPath,
                currentTitle = s.displayTitle,
                currentArtworkUrl = s.artworkUrl,
                isPlaying = s.isPlaying,
                isVisible = s.isVisible && s.currentFile != null
            )
        }.distinctUntilChanged()
    }.collectAsState(initial = TrackPlaybackIdentity())

    val savedQueue by recentManager.savedAudioQueue.collectAsState()
    val offlineRecords by offlineCacheManager.offlineRecords.collectAsState()
    val downloadingProgress by offlineCacheManager.downloadingProgress.collectAsState()
    val batchDownloadState by offlineCacheManager.batchDownloadState.collectAsState()
    val savedPlaylists by playlistRepository.playlists.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showStatsScreen by remember { mutableStateOf(false) }
    var menuTargetTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var playlistDialogTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var editMetadataTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var infoDialogTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var renamePlaylistTarget by remember { mutableStateOf<com.codershubinc.aaxion_mob.feature.music.player.MusicPlaylist?>(null) }
    var libraryViewMode by remember { mutableStateOf(MusicLibraryViewMode.GRID) }

    BackHandler(enabled = showStatsScreen) {
        showStatsScreen = false
    }

    LaunchedEffect(Unit) {
        musicViewModel.loadFavorites(context)
    }

    LaunchedEffect(offlineRecords) {
        musicViewModel.updateOfflinePaths(
            paths = offlineRecords.keys,
            cachedTracksFallback = offlineCacheManager.getOfflineMusicTracks()
        )
    }

    LaunchedEffect(serverUri, token, isServerOnline) {
        if (isServerOnline == false || serverUri.isBlank() || token.isBlank()) {
            musicViewModel.activateOfflineFallback(context)
        } else {
            musicViewModel.fetchTracks(
                baseUrl = serverUri,
                token = token,
                tokenManager = tokenManager,
                context = context,
                isServerOnline = isServerOnline
            )
        }
    }

    val allTracks = musicViewModel.tracks
    val displayTracks = musicViewModel.filteredTracks
    val libraryStats = musicViewModel.libraryStats
    val ambientMixTracks = musicViewModel.ambientMixTracks
    val accentColor = LocalAccentColor.current
    val cachedCount = remember(allTracks, offlineRecords) {
        allTracks.count { it.filePath in offlineRecords }
    }
    val showOfflineBanner = musicViewModel.isOfflineFallbackMode ||
        (isServerOnline == false && allTracks.isNotEmpty())
    val statsSubtitle = when {
        musicViewModel.isLoading && allTracks.isEmpty() -> "Syncing library..."
        showOfflineBanner -> "${libraryStats.formattedSummary} • Offline"
        else -> libraryStats.formattedSummary
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AaxionBg)
            .statusBarsPadding()
            .then(if (isTablet) Modifier.navigationBarsPadding() else Modifier)
            .imePadding()
    ) {
        val isCompactLayout = maxWidth < 600.dp
        val gridColumns = remember(isCompactLayout) {
            if (isCompactLayout) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 180.dp)
        }

        AnimatedContent(
            targetState = showStatsScreen,
            transitionSpec = {
                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
            },
            label = "music_stats_view_transition",
            modifier = Modifier.fillMaxSize()
        ) { showingStats ->
            if (showingStats) {
                com.codershubinc.aaxion_mob.feature.music.stats.MusicStatsScreen(
                    serverUri = serverUri,
                    token = token,
                    allTracks = allTracks,
                    offlineRecords = offlineRecords,
                    isCompactLayout = isCompactLayout,
                    onBack = { showStatsScreen = false },
                    onPlaySong = { statRow ->
                        val matchedIndex = allTracks.indexOfFirst { t ->
                            (statRow.trackId > 0L && t.id == statRow.trackId) ||
                                (statRow.rawPath.isNotBlank() && t.filePath == statRow.rawPath)
                        }
                        if (matchedIndex >= 0) {
                            manager.playMusicQueue(
                                tracks = allTracks,
                                startIndex = matchedIndex,
                                shuffle = false,
                                token = token,
                                baseUrl = serverUri
                            )
                        } else if (statRow.rawPath.isNotBlank()) {
                            val cached = offlineRecords[statRow.rawPath]?.toMusicTrack()
                            if (cached != null) {
                                manager.playMusicTrack(cached, token = token, baseUrl = serverUri)
                            } else {
                                AaxionToast.show(context, "Track not currently available in library")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isCompactLayout) 14.dp else 20.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isCompactLayout) 14.dp else 20.dp)
                ) {
                    MusicTopBar(
                        subtitle = statsSubtitle,
                        accentColor = accentColor,
                        isLoading = musicViewModel.isLoading,
                        isCompactLayout = isCompactLayout,
                        showSidebarToggle = !isSidebarVisible,
                        hasTracks = allTracks.isNotEmpty(),
                        cachedCount = cachedCount,
                        totalCount = allTracks.size,
                        batchDownloadState = batchDownloadState,
                        isServerOnline = isServerOnline,
                        onToggleSidebar = onToggleSidebar,
                        onOpenStats = { showStatsScreen = true },
                        onShuffleAll = {
                    val queue = displayTracks.ifEmpty { allTracks }
                    if (queue.isNotEmpty()) {
                        manager.playMusicQueue(
                            tracks = queue,
                            startIndex = 0,
                            shuffle = true,
                            token = token,
                            baseUrl = serverUri
                        )
                    }
                },
                onDownloadAll = {
                    if (batchDownloadState.isRunning) {
                        offlineCacheManager.cancelAllDownloads()
                        AaxionToast.show(context, "Cancelled offline download")
                    } else if (allTracks.isNotEmpty()) {
                        val pending = allTracks.count { it.filePath !in offlineRecords }
                        if (pending == 0) {
                            offlineCacheManager.downloadAllOffline(allTracks, serverUri, token)
                            AaxionToast.show(context, "All ${allTracks.size} tracks saved offline")
                        } else {
                            AaxionToast.show(context, "Downloading $pending track(s) & artwork offline")
                            offlineCacheManager.downloadAllOffline(allTracks, serverUri, token) { completed, failed ->
                                val msg = if (failed > 0) {
                                    "Saved $completed track(s) offline ($failed failed)"
                                } else {
                                    "Saved $completed track(s) & artwork offline"
                                }
                                AaxionToast.show(context, msg)
                            }
                        }
                    }
                },
                onAddTrack = { showAddDialog = true },
                onSyncLibrary = {
                    musicViewModel.fetchTracks(
                        baseUrl = serverUri,
                        token = token,
                        tokenManager = tokenManager,
                        context = context,
                        forceRefresh = true,
                        isServerOnline = isServerOnline
                    )
                }
            )

            AnimatedVisibility(
                visible = showOfflineBanner,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(animationSpec = tween(200)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeOut(animationSpec = tween(160))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(MusicSpotlightDark)
                        .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(CornerRadiusChip))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "No server connection • Showing $cachedCount offline track(s)",
                            color = TextPrimary,
                            fontSize = 11.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Retry",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusChip))
                            .clickable {
                                musicViewModel.fetchTracks(
                                    baseUrl = serverUri,
                                    token = token,
                                    tokenManager = tokenManager,
                                    context = context,
                                    forceRefresh = true,
                                    isServerOnline = isServerOnline
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            AnimatedContent(
                targetState = when {
                    musicViewModel.isLoading && allTracks.isEmpty() -> 0
                    allTracks.isEmpty() -> 1
                    else -> 2
                },
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "music_library_empty_toggle"
            ) { libraryMode ->
            when (libraryMode) {
                0 -> MusicLibrarySkeletonGrid(
                    isCompactLayout = isCompactLayout,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxSize()
                )
                1 -> MusicEmptyState(
                    currentPath = "Library",
                    onAddTrackFromYouTube = { showAddDialog = true },
                    onNavigateToMusicFolder = if (viewModel != null) {
                        { viewModel.navigateTo(serverUri, token, "/Music", tokenManager = tokenManager) }
                    } else null,
                    modifier = Modifier.fillMaxSize()
                )
                else -> {
                val recentUrls = remember(savedQueue, serverUri, token) {
                    savedQueue?.items
                        ?.mapNotNull { item ->
                            when {
                                item.isLibraryTrack && item.imagePath.isNotBlank() ->
                                    AaxionUrlBuilder.buildMusicArtworkUrl(serverUri, item.imagePath, token)
                                else -> item.artworkUrl?.takeIf(String::isNotBlank)
                            }
                        }
                        ?.distinct()
                        .orEmpty()
                }
                val savedCount = savedQueue?.items?.size ?: 0

                val spotlightData = remember(
                    allTracks,
                    recentUrls,
                    savedCount,
                    ambientMixTracks,
                    activeTrackState,
                    serverUri,
                    token
                ) {
                    resolveSpotlightData(
                        tracks = allTracks,
                        recentArtworkUrls = recentUrls,
                        recentCount = savedCount,
                        ambientTracks = ambientMixTracks,
                        activeTrackId = activeTrackState.musicTrackId,
                        activeRawPath = activeTrackState.currentRawPath,
                        activeTitle = activeTrackState.currentTitle,
                        activeArtworkUrl = activeTrackState.currentArtworkUrl,
                        isPlaying = activeTrackState.isPlaying,
                        serverUri = serverUri,
                        token = token
                    )
                }

                LazyVerticalGrid(
                    columns = gridColumns,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 148.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(
                        key = "music_library_header",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Spacer(modifier = Modifier.height(6.dp))

                            MusicSearchBar(
                                searchQuery = musicViewModel.searchQuery,
                                onSearchQueryChange = { query ->
                                    musicViewModel.searchTracks(serverUri, token, query, tokenManager)
                                }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            com.codershubinc.aaxion_mob.feature.home.components.MusicContinueAndRemoteSlot(
                                serverUri = serverUri,
                                token = token,
                                isWideLayout = !isCompactLayout,
                                showLocalContinue = !activeTrackState.isVisible && savedQueue?.activeTrack != null,
                                onOpenMusicLibrary = {}
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            SpotlightQuickMixStrip(
                                data = spotlightData,
                                isCompactLayout = isCompactLayout,
                                onSpotlightClick = {
                                    if (activeTrackState.musicTrackId != null || !activeTrackState.currentRawPath.isNullOrBlank()) {
                                        manager.setExpanded(true)
                                    } else if (allTracks.isNotEmpty()) {
                                        manager.playMusicQueue(
                                            tracks = allTracks,
                                            startIndex = 0,
                                            shuffle = false,
                                            token = token,
                                            baseUrl = serverUri
                                        )
                                    }
                                },
                                onRecentlyPlayedClick = {
                                    val queueToResume = savedQueue
                                    if (queueToResume != null && queueToResume.items.isNotEmpty()) {
                                        manager.resumeSavedQueue(queueToResume, token, serverUri)
                                    } else {
                                        val fallbackQueue = allTracks.take(10)
                                        if (fallbackQueue.isNotEmpty()) {
                                            manager.playMusicQueue(
                                                tracks = fallbackQueue,
                                                startIndex = 0,
                                                shuffle = false,
                                                token = token,
                                                baseUrl = serverUri
                                            )
                                        }
                                    }
                                },
                                onAmbientMixClick = {
                                    if (ambientMixTracks.isNotEmpty()) {
                                        manager.playMusicQueue(
                                            tracks = ambientMixTracks,
                                            startIndex = 0,
                                            shuffle = true,
                                            token = token,
                                            baseUrl = serverUri
                                        )
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            AnimatedVisibility(
                                visible = savedPlaylists.isNotEmpty(),
                                enter = expandVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(animationSpec = tween(220)),
                                exit = shrinkVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeOut(animationSpec = tween(180))
                            ) {
                                Column {
                                    SavedPlaylistsStrip(
                                        playlists = savedPlaylists,
                                        serverUri = serverUri,
                                        token = token,
                                        onPlayPlaylist = { playlist ->
                                            manager.playPlaylist(playlist, token, serverUri)
                                        },
                                        onShufflePlaylist = { playlist ->
                                            val plTracks = playlist.toMusicTracks()
                                            if (plTracks.isNotEmpty()) {
                                                manager.playMusicQueue(
                                                    tracks = plTracks,
                                                    startIndex = 0,
                                                    shuffle = true,
                                                    token = token,
                                                    baseUrl = serverUri
                                                )
                                            }
                                        },
                                        onSavePlaylistOffline = { playlist ->
                                            val plTracks = playlist.toMusicTracks()
                                            if (plTracks.isNotEmpty()) {
                                                offlineCacheManager.downloadAllOffline(plTracks, serverUri, token) { completed, _ ->
                                                    AaxionToast.show(context, "Saved $completed track(s) from ${playlist.name} offline")
                                                }
                                            }
                                        },
                                        onRenamePlaylist = { playlist -> renamePlaylistTarget = playlist },
                                        onDeletePlaylist = { playlist ->
                                            playlistRepository.deletePlaylist(playlist.id)
                                        }
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                            }

                            MusicFilterChipRow(
                                selectedFilter = musicViewModel.selectedFilter,
                                totalTrackCount = libraryStats.totalTracks,
                                filteredTrackCount = displayTracks.size,
                                isCompactLayout = isCompactLayout,
                                viewMode = libraryViewMode,
                                onViewModeChange = { libraryViewMode = it },
                                onSelectFilter = { filter -> musicViewModel.selectedFilter = filter }
                            )

                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    if (displayTracks.isEmpty()) {
                        item(
                            key = "music_filter_empty",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = tween(200),
                                        fadeOutSpec = tween(150),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = when {
                                            musicViewModel.isLoading -> "Loading music tracks..."
                                            musicViewModel.selectedFilter == MusicFilterTab.FAVORITES ->
                                                "No favorite tracks yet"
                                            musicViewModel.selectedFilter == MusicFilterTab.OFFLINE ->
                                                "No offline cached tracks yet"
                                            else -> "No tracks match your filter"
                                        },
                                        color = MusicTextSecondary,
                                        fontSize = 14.sp,
                                        fontFamily = ModernSans,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (!musicViewModel.isLoading) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(CornerRadiusChip))
                                                .background(accentColor.copy(alpha = 0.16f))
                                                .border(
                                                    1.dp,
                                                    accentColor.copy(alpha = 0.40f),
                                                    RoundedCornerShape(CornerRadiusChip)
                                                )
                                                .clickable {
                                                    musicViewModel.searchQuery = ""
                                                    musicViewModel.selectedFilter = MusicFilterTab.ALL
                                                }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = "Show All Tracks",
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
                    } else if (libraryViewMode == MusicLibraryViewMode.LIST) {
                        itemsIndexed(
                            items = displayTracks,
                            key = { _, track -> "row-${track.id}" },
                            span = { _, _ -> GridItemSpan(maxLineSpan) }
                        ) { index, track ->
                            val isCurrentTrack = activeTrackState.musicTrackId == track.id ||
                                activeTrackState.currentRawPath == track.filePath
                            val isOffline = track.filePath in offlineRecords
                            val trackDownloadProgress = downloadingProgress[track.filePath]
                            val isFavorite = track.id in musicViewModel.favoriteTrackIds

                            MusicTrackListRow(
                                index = index,
                                track = track,
                                isCurrentTrack = isCurrentTrack,
                                isPlaying = isCurrentTrack && activeTrackState.isPlaying,
                                serverUri = serverUri,
                                token = token,
                                isFavorite = isFavorite,
                                isOfflineCached = isOffline,
                                downloadProgress = trackDownloadProgress,
                                onLongClick = { menuTargetTrack = track },
                                menuContent = {
                                    MusicTrackOptionsMenu(
                                        expanded = menuTargetTrack?.id == track.id,
                                        onDismiss = { menuTargetTrack = null },
                                        track = track,
                                        isCurrentTrack = isCurrentTrack,
                                        isPlaying = isCurrentTrack && activeTrackState.isPlaying,
                                        isFavorite = isFavorite,
                                        isOfflineCached = isOffline,
                                        isDownloading = trackDownloadProgress != null,
                                        accentColor = accentColor,
                                        onPlayOrTogglePause = {
                                            if (isCurrentTrack) {
                                                manager.togglePlayPause()
                                            } else {
                                                manager.playMusicQueue(
                                                    tracks = displayTracks,
                                                    startIndex = index,
                                                    shuffle = false,
                                                    token = token,
                                                    baseUrl = serverUri
                                                )
                                            }
                                        },
                                        onPlayNext = {
                                            manager.playNextInQueue(track, token = token, baseUrl = serverUri)
                                            AaxionToast.show(context, "Playing next: ${track.cleanTitle}")
                                        },
                                        onAddToQueue = {
                                            manager.addToQueue(track, token = token, baseUrl = serverUri)
                                            AaxionToast.show(context, "Added to queue: ${track.cleanTitle}")
                                        },
                                        onToggleFavorite = {
                                            musicViewModel.toggleFavorite(context, track.id)
                                        },
                                        onToggleOffline = {
                                            offlineCacheManager.toggleOfflineTrack(
                                                track = track,
                                                baseUrl = serverUri,
                                                token = token
                                            )
                                        },
                                        onAddToPlaylist = {
                                            playlistDialogTrack = track
                                        },
                                        onDownloadFile = {
                                            if (serverUri.isBlank() || token.isBlank()) {
                                                AaxionToast.error("Server connection required to download")
                                            } else {
                                                val downloadUrl = AaxionUrlBuilder.buildDownloadUrl(serverUri, track.filePath, token)
                                                val ext = track.filePath.substringAfterLast('.', "mp3")
                                                val fileName = "${track.cleanTitle}.$ext"
                                                DownloadHelper.enqueueDownload(context, downloadUrl, fileName, token)
                                            }
                                        },
                                        onEditMetadata = {
                                            editMetadataTrack = track
                                        },
                                        onShowDetails = {
                                            infoDialogTrack = track
                                        }
                                    )
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(200),
                                    fadeOutSpec = tween(150),
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                                onClick = {
                                    manager.playMusicQueue(
                                        tracks = displayTracks,
                                        startIndex = index,
                                        shuffle = false,
                                        token = token,
                                        baseUrl = serverUri
                                    )
                                }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = displayTracks,
                            key = { _, track -> track.id }
                        ) { index, track ->
                            val isCurrentTrack = activeTrackState.musicTrackId == track.id ||
                                activeTrackState.currentRawPath == track.filePath
                            val isOffline = track.filePath in offlineRecords
                            val trackDownloadProgress = downloadingProgress[track.filePath]
                            val isFavorite = track.id in musicViewModel.favoriteTrackIds

                            MusicTrackCard(
                                track = track,
                                isCurrentTrack = isCurrentTrack,
                                isPlaying = isCurrentTrack && activeTrackState.isPlaying,
                                serverUri = serverUri,
                                token = token,
                                isFavorite = isFavorite,
                                onToggleFavorite = {
                                    musicViewModel.toggleFavorite(context, track.id)
                                },
                                isOfflineCached = isOffline,
                                downloadProgress = trackDownloadProgress,
                                onToggleOffline = {
                                    offlineCacheManager.toggleOfflineTrack(
                                        track = track,
                                        baseUrl = serverUri,
                                        token = token
                                    )
                                },
                                onLongClick = { menuTargetTrack = track },
                                menuContent = {
                                    MusicTrackOptionsMenu(
                                        expanded = menuTargetTrack?.id == track.id,
                                        onDismiss = { menuTargetTrack = null },
                                        track = track,
                                        isCurrentTrack = isCurrentTrack,
                                        isPlaying = isCurrentTrack && activeTrackState.isPlaying,
                                        isFavorite = isFavorite,
                                        isOfflineCached = isOffline,
                                        isDownloading = trackDownloadProgress != null,
                                        accentColor = accentColor,
                                        onPlayOrTogglePause = {
                                            if (isCurrentTrack) {
                                                manager.togglePlayPause()
                                            } else {
                                                manager.playMusicQueue(
                                                    tracks = displayTracks,
                                                    startIndex = index,
                                                    shuffle = false,
                                                    token = token,
                                                    baseUrl = serverUri
                                                )
                                            }
                                        },
                                        onPlayNext = {
                                            manager.playNextInQueue(track, token = token, baseUrl = serverUri)
                                            AaxionToast.show(context, "Playing next: ${track.cleanTitle}")
                                        },
                                        onAddToQueue = {
                                            manager.addToQueue(track, token = token, baseUrl = serverUri)
                                            AaxionToast.show(context, "Added to queue: ${track.cleanTitle}")
                                        },
                                        onToggleFavorite = {
                                            musicViewModel.toggleFavorite(context, track.id)
                                        },
                                        onToggleOffline = {
                                            offlineCacheManager.toggleOfflineTrack(
                                                track = track,
                                                baseUrl = serverUri,
                                                token = token
                                            )
                                        },
                                        onAddToPlaylist = {
                                            playlistDialogTrack = track
                                        },
                                        onDownloadFile = {
                                            if (serverUri.isBlank() || token.isBlank()) {
                                                AaxionToast.error("Server connection required to download")
                                            } else {
                                                val downloadUrl = AaxionUrlBuilder.buildDownloadUrl(serverUri, track.filePath, token)
                                                val ext = track.filePath.substringAfterLast('.', "mp3")
                                                val fileName = "${track.cleanTitle}.$ext"
                                                DownloadHelper.enqueueDownload(context, downloadUrl, fileName, token)
                                            }
                                        },
                                        onEditMetadata = {
                                            editMetadataTrack = track
                                        },
                                        onShowDetails = {
                                            infoDialogTrack = track
                                        }
                                    )
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(200),
                                    fadeOutSpec = tween(150),
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                                onClick = {
                                    manager.playMusicQueue(
                                        tracks = displayTracks,
                                        startIndex = index,
                                        shuffle = false,
                                        token = token,
                                        baseUrl = serverUri
                                    )
                                },
                                onPlayPauseToggle = {
                                    if (isCurrentTrack) {
                                        manager.togglePlayPause()
                                    } else {
                                        manager.playMusicQueue(
                                            tracks = displayTracks,
                                            startIndex = index,
                                            shuffle = false,
                                            token = token,
                                            baseUrl = serverUri
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
            }
            }
        }
            }
        }
    }

    if (showAddDialog) {
        AddMusicDialog(
            isAdding = musicViewModel.isAddingTrack,
            statusMessage = musicViewModel.addStatusMessage,
            onDismiss = { showAddDialog = false },
            onAdd = { uri ->
                musicViewModel.addTrackFromUri(
                    baseUrl = serverUri,
                    token = token,
                    uri = uri,
                    tokenManager = tokenManager
                ) { success, _ ->
                    if (success) {
                        showAddDialog = false
                    }
                }
            }
        )
    }

    playlistDialogTrack?.let { target ->
        AddTrackToPlaylistDialog(
            track = target,
            playlists = savedPlaylists,
            accentColor = accentColor,
            onDismiss = { playlistDialogTrack = null },
            onAddToExisting = { playlist ->
                val item = musicTracksToSavedItems(listOf(target)).firstOrNull()
                if (item != null) {
                    playlistRepository.addTrackToPlaylist(playlist.id, item)
                    AaxionToast.success("Added to ${playlist.name}")
                }
                playlistDialogTrack = null
            },
            onCreatePlaylist = { name ->
                val items = musicTracksToSavedItems(listOf(target))
                val created = playlistRepository.createPlaylist(name = name, initialItems = items)
                if (created != null) {
                    AaxionToast.success("Created playlist ${created.name}")
                    playlistDialogTrack = null
                } else {
                    AaxionToast.error("Enter a valid playlist name")
                }
            }
        )
    }

    editMetadataTrack?.let { target ->
        EditTrackMetadataDialog(
            track = target,
            accentColor = accentColor,
            onDismiss = { editMetadataTrack = null },
            onSave = { req ->
                musicViewModel.updateTrack(
                    baseUrl = serverUri,
                    token = token,
                    request = req,
                    tokenManager = tokenManager
                ) { ok ->
                    if (ok) {
                        AaxionToast.success("Updated track metadata")
                    } else {
                        AaxionToast.error("Failed to update track metadata")
                    }
                    editMetadataTrack = null
                }
            }
        )
    }

    renamePlaylistTarget?.let { target ->
        RenamePlaylistDialog(
            playlist = target,
            accentColor = accentColor,
            onDismiss = { renamePlaylistTarget = null },
            onConfirm = { newName ->
                playlistRepository.renamePlaylist(target.id, newName)
                renamePlaylistTarget = null
            }
        )
    }

    infoDialogTrack?.let { target ->
        MusicTrackDetailsDialog(
            track = target,
            accentColor = accentColor,
            isOfflineCached = target.filePath in offlineRecords,
            onDismiss = { infoDialogTrack = null }
        )
    }
}

@Composable
private fun MusicTopBar(
    subtitle: String,
    accentColor: Color,
    isLoading: Boolean,
    isCompactLayout: Boolean,
    showSidebarToggle: Boolean,
    hasTracks: Boolean,
    cachedCount: Int,
    totalCount: Int,
    batchDownloadState: OfflineBatchDownloadState,
    isServerOnline: Boolean?,
    onToggleSidebar: () -> Unit,
    onOpenStats: () -> Unit,
    onShuffleAll: () -> Unit,
    onDownloadAll: () -> Unit,
    onAddTrack: () -> Unit,
    onSyncLibrary: () -> Unit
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
            AnimatedVisibility(
                visible = showSidebarToggle,
                enter = expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(animationSpec = tween(180)),
                exit = shrinkHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeOut(animationSpec = tween(140))
            ) {
                IconButton(
                    onClick = onToggleSidebar,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(Surface1)
                        .border(1.dp, MusicBorderSubtle, RoundedCornerShape(CornerRadiusChip))
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Show Sidebar",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Music Library",
                    color = TextPrimary,
                    fontSize = if (isCompactLayout) 21.sp else 24.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = MusicTextMuted,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(
                visible = !isCompactLayout && hasTracks,
                enter = expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(animationSpec = tween(180)),
                exit = shrinkHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeOut(animationSpec = tween(140))
            ) {
                AaxionButton(
                    text = "Shuffle",
                    icon = Icons.Default.Shuffle,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor,
                    onClick = onShuffleAll
                )
            }

            AnimatedVisibility(
                visible = hasTracks && (isServerOnline != false || batchDownloadState.isRunning),
                enter = expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(animationSpec = tween(180)),
                exit = shrinkHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeOut(animationSpec = tween(140))
            ) {
                val allSaved = totalCount > 0 && cachedCount >= totalCount
                val isDownloadingBatch = batchDownloadState.isRunning
                val highlightButton = allSaved || isDownloadingBatch
                if (isDownloadingBatch) {
                    AaxionButton(
                        text = "${batchDownloadState.completedCount}/${batchDownloadState.totalCount}",
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        isLoading = false,
                        accentColor = accentColor,
                        onClick = onDownloadAll
                    )
                } else if (isCompactLayout) {
                    AaxionIconButton(
                        icon = if (allSaved) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                        contentDescription = if (allSaved) "All Saved Offline" else "Download All Music",
                        variant = if (highlightButton) AaxionButtonVariant.TONAL else AaxionButtonVariant.SECONDARY,
                        size = 34.dp,
                        iconSize = 16.dp,
                        accentColor = accentColor,
                        onClick = onDownloadAll
                    )
                } else {
                    AaxionButton(
                        text = if (allSaved) "Saved All" else "Save All",
                        icon = if (allSaved) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                        variant = if (highlightButton) AaxionButtonVariant.TONAL else AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor,
                        onClick = onDownloadAll
                    )
                }
            }

            if (isCompactLayout) {
                AaxionIconButton(
                    icon = Icons.Rounded.BarChart,
                    contentDescription = "Listening Stats",
                    variant = AaxionButtonVariant.SECONDARY,
                    size = 34.dp,
                    iconSize = 16.dp,
                    accentColor = accentColor,
                    tintOverride = accentColor,
                    onClick = onOpenStats
                )
            } else {
                AaxionButton(
                    text = "Stats",
                    icon = Icons.Rounded.BarChart,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor,
                    onClick = onOpenStats
                )
            }

            AaxionButton(
                text = "Add",
                icon = Icons.Default.Add,
                variant = AaxionButtonVariant.TONAL,
                size = AaxionButtonSize.SM,
                accentColor = accentColor,
                onClick = onAddTrack
            )

            AaxionIconButton(
                icon = Icons.Default.Sync,
                contentDescription = "Sync Library",
                variant = AaxionButtonVariant.SECONDARY,
                active = isLoading,
                isLoading = isLoading,
                size = 34.dp,
                iconSize = 17.dp,
                accentColor = accentColor,
                tintOverride = accentColor,
                onClick = onSyncLibrary
            )
        }
    }
}
