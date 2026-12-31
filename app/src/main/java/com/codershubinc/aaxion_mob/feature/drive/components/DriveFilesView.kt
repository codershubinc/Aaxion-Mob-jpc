package com.codershubinc.aaxion_mob.feature.drive.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.VideoProgress
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.network.buildImageViewUrl
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.FileViewModel
import com.codershubinc.aaxion_mob.feature.drive.modals.CreateFolderModal
import com.codershubinc.aaxion_mob.feature.drive.modals.FileActionModal
import com.codershubinc.aaxion_mob.feature.drive.modals.OpenFileInAppModal
import com.codershubinc.aaxion_mob.feature.drive.util.SeriesContinueHelper
import com.codershubinc.aaxion_mob.feature.viewer.FileViewerHost
import com.codershubinc.aaxion_mob.feature.viewer.canOpenFileInViewer
import com.codershubinc.aaxion_mob.feature.viewer.code.CodeViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.text.TextViewerModal
import com.codershubinc.aaxion_mob.feature.viewer.video.VideoResumeModal
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveFilesView(
    serverUri: String,
    token: String,
    viewModel: FileViewModel,
    isGridView: Boolean,
    onToggleView: () -> Unit,
    isSidebarVisible: Boolean,
    onToggleSidebar: () -> Unit,
    onOpenSettings: () -> Unit,
    isTablet: Boolean,
    isServerOnline: Boolean?,
    isLocalConnection: Boolean,
    onOpenConnectionManager: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val driveUiState by viewModel.uiState.collectAsState()
    val tokenManager = androidx.compose.runtime.remember { TokenManager.getInstance(context) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var activeViewingFile by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FileItem?>(null) }
    var activeViewingVideoResumeMs by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var pendingOpenInAppFile by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FileItem?>(null) }
    var forcedTextViewerFile by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FileItem?>(null) }
    var forcedCodeViewerFile by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FileItem?>(null) }
    var pendingResumeVideo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Triple<FileItem, String, VideoProgress>?>(null) }
    var showCreateFolderDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showVolumeSwitcher by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showDriveMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showAnonUploadModal by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showDirShareModal by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var dirShareInitialNames by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<List<String>>(emptyList()) }
    var showActiveLinksModal by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var singleFileActionTarget by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FileItem?>(null) }
    var shareTargetFile by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FileItem?>(null) }

    val selectedFiles = androidx.compose.runtime.remember { mutableStateListOf<FileItem>() }
    val isSelectionMode = androidx.compose.runtime.remember { derivedStateOf { selectedFiles.isNotEmpty() } }
    val isIslandDocked by FloatingIslandHostState.isPillDocked.collectAsState()
    val overlayBottomOffset by animateDpAsState(
        targetValue = when {
            isIslandDocked && isTablet -> 94.dp
            isIslandDocked -> 82.dp
            else -> 14.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drive_bottom_overlay_offset"
    )
    val listBottomExtra = if (isIslandDocked) 78.dp else 0.dp

    // Intercept Back button to clear selection when in multi-select mode
    BackHandler(enabled = isSelectionMode.value) {
        selectedFiles.clear()
    }

    // Intercept Back button to clear search filter if user is actively searching
    BackHandler(enabled = !isSelectionMode.value && driveUiState.searchQuery.isNotBlank()) {
        viewModel.searchQuery = ""
    }

    // Intercept Back button / gesture to navigate to previous directory in Drive
    BackHandler(enabled = !isSelectionMode.value && driveUiState.searchQuery.isBlank() && driveUiState.canNavigateUp) {
        viewModel.navigateUp(serverUri, token, tokenManager = tokenManager)
    }

    // Auto-clear selection when navigating to a different directory
    androidx.compose.runtime.LaunchedEffect(driveUiState.currentPath) {
        selectedFiles.clear()
    }

    val filePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            com.codershubinc.aaxion_mob.core.upload.UploadManager.getInstance(context).enqueueUploads(
                context = context,
                serverUri = serverUri,
                token = token,
                targetDir = driveUiState.currentPath,
                uris = uris
            )
            com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.show(
                context,
                "Uploading ${uris.size} file${if (uris.size > 1) "s" else ""} in background"
            )
        }
    }

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val currentDirType = driveUiState.currentDirectoryMediaType
    val dirManager = androidx.compose.runtime.remember(context) { com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context) }
    val dirTypesMap by dirManager.directoryTypes.collectAsState()
    val omdbDb = androidx.compose.runtime.remember(context) { com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb.getInstance(context) }
    val omdbMap by omdbDb.cachedItems.collectAsState()
    val recentManager = androidx.compose.runtime.remember(context) {
        com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager.getInstance(context)
    }
    val recentItems by recentManager.recentItems.collectAsState()
    val effectiveDirType = androidx.compose.runtime.remember(driveUiState.currentPath, dirTypesMap) {
        dirManager.resolveDirectoryType(driveUiState.currentPath)
    }
    val lastPlayedSeriesEpisode = androidx.compose.runtime.remember(
        effectiveDirType,
        driveUiState.currentPath,
        driveUiState.searchQuery,
        recentItems
    ) {
        if (effectiveDirType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES &&
            driveUiState.searchQuery.isBlank()
        ) {
            SeriesContinueHelper.findLastPlayedEpisode(driveUiState.currentPath, recentItems)
        } else {
            null
        }
    }

    val onResumeSeriesEpisode: (com.codershubinc.aaxion_mob.core.media.RecentMediaItem, String, String?, Boolean) -> Unit =
        { ep, formattedTitle, posterUrl, shouldResume ->
            val fileItem = driveUiState.files.firstOrNull { it.rawPath == ep.rawPath }
                ?: FileItem(
                    name = ep.rawPath.substringAfterLast('/').ifBlank { ep.title },
                    isDir = false,
                    size = ep.size,
                    path = ep.rawPath,
                    rawPath = ep.rawPath
                )
            val streamUrl = fileItem.buildStreamUrl(serverUri, token)
            VlcPlayerManager.getInstance(context).launchVlc(
                context = context,
                file = fileItem,
                streamUrl = streamUrl,
                resume = shouldResume,
                token = token,
                customTitle = formattedTitle,
                posterUrl = posterUrl,
                serverUri = serverUri
            )
        }

    // Sync directory media type when path changes
    androidx.compose.runtime.LaunchedEffect(driveUiState.currentPath) {
        viewModel.updateCurrentDirectoryType(context)
    }

    // Dynamically sync artwork when folder contents load or change
    androidx.compose.runtime.LaunchedEffect(driveUiState.files) {
        if (driveUiState.files.isNotEmpty()) {
            MusicPlayerHandler.getInstance(context).syncArtworkIfAvailable(driveUiState.files, serverUri, token)
            MediaPlayerManager.getInstance(context).syncArtworkIfAvailable(driveUiState.files, serverUri, token)
        }
    }

    // Auto-sync OMDB metadata when in Movies or Series directory
    androidx.compose.runtime.LaunchedEffect(driveUiState.files, currentDirType) {
        if (driveUiState.files.isNotEmpty() && currentDirType != com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE) {
            com.codershubinc.aaxion_mob.core.network.OmdbClient.syncDirectory(context, driveUiState.files, currentDirType)
        }
    }

    // Auto-refresh active directory when background upload finishes
    androidx.compose.runtime.LaunchedEffect(driveUiState.currentPath, serverUri, token) {
        com.codershubinc.aaxion_mob.core.upload.UploadManager.getInstance(context).uploadCompletedEvents.collect { completedTask ->
            val cur = driveUiState.currentPath.trimEnd('/')
            val target = completedTask.targetDir.trimEnd('/')
            val serverMatches = completedTask.serverUri.isBlank() || serverUri.isBlank() ||
                completedTask.serverUri.trimEnd('/').equals(serverUri.trimEnd('/'), ignoreCase = true)
            if (serverMatches && cur.equals(target, ignoreCase = true)) {
                viewModel.fetchFiles(
                    baseUrl = serverUri,
                    token = token,
                    path = driveUiState.currentPath,
                    tokenManager = tokenManager,
                    context = context
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    focusManager.clearFocus()
                })
            }
    ) {
        // Top Search & Actions Bar
        DriveTopBar(
            serverUri = serverUri,
            token = token,
            tokenManager = tokenManager,
            viewModel = viewModel,
            isGridView = isGridView,
            onToggleView = onToggleView,
            isSidebarVisible = isSidebarVisible,
            onToggleSidebar = onToggleSidebar,
            onOpenConnectionManager = onOpenConnectionManager,
            onOpenVolumeSwitcher = { showVolumeSwitcher = true },
            onUploadClick = { filePickerLauncher.launch(arrayOf("*/*")) },
            onCreateFolderClick = { showCreateFolderDialog = true },
            onShareFolderClick = {
                dirShareInitialNames = emptyList()
                showDirShareModal = true
            },
            onOpenDriveMenu = { showDriveMenu = true },
            isTablet = isTablet,
            isServerOnline = isServerOnline,
            isLocalConnection = isLocalConnection
        )

        // Files Area (Wrapped in PullToRefreshBox with Obsidian Glass styling)
        val pullRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = driveUiState.isLoading,
            onRefresh = {
                viewModel.fetchFiles(serverUri, token, driveUiState.currentPath, tokenManager = tokenManager)
            },
            state = pullRefreshState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            indicator = {
                PulseRefreshBar(
                    isRefreshing = driveUiState.isLoading,
                    distanceFraction = pullRefreshState.distanceFraction,
                    accentColor = accentColor,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        ) {
            if (driveUiState.isLoading && driveUiState.files.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CloudLoadingIcon(color = accentColor)
                }
            } else if (driveUiState.filteredFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (driveUiState.searchQuery.isNotEmpty()) "No files match '${driveUiState.searchQuery}'" else "Folder is empty",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else if (isGridView) {
                // 3-Column flagship grid on mobile (adaptive on tablet)
                LazyVerticalGrid(
                    columns = if (isTablet) GridCells.Adaptive(minSize = 136.dp) else GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 12.dp,
                        end = 16.dp,
                        bottom = (if (lastPlayedSeriesEpisode != null && !isSelectionMode.value) 136.dp else 96.dp) + listBottomExtra
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = driveUiState.filteredFiles,
                        key = { it.rawPath },
                        contentType = { if (it.isDir) "dir" else if (it.isImage) "image" else "file" }
                    ) { file ->
                        val isSelected = selectedFiles.any { it.rawPath == file.rawPath }
                        val isMediaPosterGrid = currentDirType != com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE ||
                            driveUiState.filteredFiles.any { it.isVideo }
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(140),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        ) {
                            FileGridItem(
                            file = file,
                            baseUrl = serverUri,
                            token = token,
                            isSelected = isSelected,
                            isSelectionMode = isSelectionMode.value,
                            isMediaPosterGrid = isMediaPosterGrid,
                            dirTypesMap = dirTypesMap,
                            omdbMap = omdbMap,
                            onClick = {
                                if (isSelectionMode.value) {
                                    if (isSelected) {
                                        selectedFiles.removeAll { it.rawPath == file.rawPath }
                                    } else {
                                        selectedFiles.add(file)
                                    }
                                } else {
                                    if (file.isDir) {
                                        viewModel.navigateTo(serverUri, token, file.rawPath, tokenManager = tokenManager)
                                    } else if (file.isAudio) {
                                        val streamUrl = file.buildStreamUrl(serverUri, token)
                                        MusicPlayerHandler.getInstance(context).playAudioFile(
                                            file = file,
                                            streamUrl = streamUrl,
                                            token = token,
                                            baseUrl = serverUri,
                                            siblingFiles = driveUiState.files
                                        )
                                    } else if (file.isVideo) {
                                        val streamUrl = file.buildStreamUrl(serverUri, token)
                                        val vlcManager = VlcPlayerManager.getInstance(context)
                                        val progress = vlcManager.getProgress(file.rawPath)
                                        if (progress != null && progress.positionMs >= 5000L) {
                                            pendingResumeVideo = Triple(file, streamUrl, progress)
                                        } else {
                                            vlcManager.launchVlc(context, file, streamUrl, resume = false, token = token, serverUri = serverUri)
                                        }
                                    } else if (canOpenFileInViewer(file)) {
                                        activeViewingFile = file
                                    } else {
                                        // Open in App modal for unsupported in-built formats
                                        pendingOpenInAppFile = file
                                    }
                                }
                            },
                            onLongClick = {
                                if (isSelected) {
                                    selectedFiles.removeAll { it.rawPath == file.rawPath }
                                } else {
                                    selectedFiles.add(file)
                                }
                            }
                        )
                        }
                    }
                }
            } else {
                // Responsive full-width list
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        top = 8.dp,
                        end = 8.dp,
                        bottom = (if (lastPlayedSeriesEpisode != null && !isSelectionMode.value) 136.dp else 96.dp) + listBottomExtra
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = driveUiState.filteredFiles,
                        key = { it.rawPath },
                        contentType = { if (it.isDir) "dir" else if (it.isImage) "image" else "file" }
                    ) { file ->
                        val isSelected = selectedFiles.any { it.rawPath == file.rawPath }
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(140),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        ) {
                            FileListItem(
                            file = file,
                            baseUrl = serverUri,
                            token = token,
                            isSelected = isSelected,
                            isSelectionMode = isSelectionMode.value,
                            dirTypesMap = dirTypesMap,
                            omdbMap = omdbMap,
                            onClick = {
                                if (isSelectionMode.value) {
                                    if (isSelected) {
                                        selectedFiles.removeAll { it.rawPath == file.rawPath }
                                    } else {
                                        selectedFiles.add(file)
                                    }
                                } else {
                                    if (file.isDir) {
                                        viewModel.navigateTo(serverUri, token, file.rawPath, tokenManager = tokenManager)
                                    } else if (file.isAudio) {
                                        val streamUrl = file.buildStreamUrl(serverUri, token)
                                        MusicPlayerHandler.getInstance(context).playAudioFile(
                                            file = file,
                                            streamUrl = streamUrl,
                                            token = token,
                                            baseUrl = serverUri,
                                            siblingFiles = driveUiState.files
                                        )
                                    } else if (file.isVideo) {
                                        val streamUrl = file.buildStreamUrl(serverUri, token)
                                        val vlcManager = VlcPlayerManager.getInstance(context)
                                        val progress = vlcManager.getProgress(file.rawPath)
                                        if (progress != null && progress.positionMs >= 5000L) {
                                            pendingResumeVideo = Triple(file, streamUrl, progress)
                                        } else {
                                            vlcManager.launchVlc(context, file, streamUrl, resume = false, token = token, serverUri = serverUri)
                                        }
                                    } else if (canOpenFileInViewer(file)) {
                                        activeViewingFile = file
                                    } else {
                                        // Open in App modal for unsupported in-built formats
                                        pendingOpenInAppFile = file
                                    }
                                }
                            },
                            onLongClick = {
                                if (isSelected) {
                                    selectedFiles.removeAll { it.rawPath == file.rawPath }
                                } else {
                                    selectedFiles.add(file)
                                }
                            }
                        )
                        }
                    }
                }
            }

            // Compact floating "Continue Episode" island over the bottom-right corner
            androidx.compose.animation.AnimatedVisibility(
                visible = lastPlayedSeriesEpisode != null && !isSelectionMode.value,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = overlayBottomOffset, end = 16.dp)
            ) {
                lastPlayedSeriesEpisode?.let { ep ->
                    SeriesContinueEpisodeHeader(
                        episode = ep,
                        omdbMap = omdbMap,
                        onResumeClick = { title, poster, resume ->
                            onResumeSeriesEpisode(ep, title, poster, resume)
                        }
                    )
                }
            }

            // Floating Multi-Select & Batch Download Bar
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelectionMode.value,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = overlayBottomOffset)
                    .fillMaxWidth()
            ) {
                val downloadableFiles: List<FileItem> = remember(selectedFiles.toList()) {
                    selectedFiles.filter { !it.isDir }
                }
                val totalDownloadBytes: Long = remember(downloadableFiles) {
                    downloadableFiles.sumOf { it.size }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusCard))
                        .border(1.dp, AaxionBorder, RoundedCornerShape(CornerRadiusCard)),
                    color = SurfaceSheetSolid.copy(alpha = 0.94f),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            AaxionIconButton(
                                icon = Icons.Default.Close,
                                contentDescription = "Cancel Selection",
                                onClick = { selectedFiles.clear() },
                                variant = AaxionButtonVariant.GHOST,
                                size = 32.dp,
                                iconSize = 18.dp,
                                accentColor = accentColor,
                                tintOverride = TextSecondary
                            )

                            Column {
                                Text(
                                    text = "${selectedFiles.size} selected",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Bold
                                )
                                if (downloadableFiles.isNotEmpty()) {
                                    Text(
                                        text = "${downloadableFiles.size} files • ${IntentUtils.formatFileSize(totalDownloadBytes)}",
                                        color = TextTertiary,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (selectedFiles.size == 1) {
                                val singleFile = selectedFiles.first()
                                if (!singleFile.isDir) {
                                    AaxionIconButton(
                                        icon = Icons.Default.QrCode2,
                                        contentDescription = "Share ${singleFile.name}",
                                        onClick = { shareTargetFile = singleFile },
                                        variant = AaxionButtonVariant.TONAL,
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        accentColor = accentColor,
                                        tintOverride = accentColor
                                    )
                                }
                                AaxionIconButton(
                                    icon = Icons.Default.Menu,
                                    contentDescription = "Options for ${singleFile.name}",
                                    onClick = { singleFileActionTarget = singleFile },
                                    variant = AaxionButtonVariant.SECONDARY,
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    accentColor = accentColor,
                                    tintOverride = TextPrimary
                                )
                            } else if (selectedFiles.size > 1) {
                                val authForShare = com.codershubinc.aaxion_mob.core.data.LocalAuthState.current
                                if (authForShare.isAdmin || authForShare.hasScope("READ_SHARE")) {
                                    AaxionIconButton(
                                        icon = Icons.Default.FolderShared,
                                        contentDescription = "Share selected files",
                                        onClick = {
                                            dirShareInitialNames = selectedFiles.map { it.name }
                                            showDirShareModal = true
                                        },
                                        variant = AaxionButtonVariant.TONAL,
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        accentColor = accentColor,
                                        tintOverride = accentColor
                                    )
                                }
                            }

                            val allCurrentSelected = driveUiState.filteredFiles.isNotEmpty() &&
                                selectedFiles.size >= driveUiState.filteredFiles.size
                            AaxionButton(
                                text = if (allCurrentSelected) "Deselect All" else "Select All",
                                onClick = {
                                    if (allCurrentSelected) {
                                        selectedFiles.clear()
                                    } else {
                                        selectedFiles.clear()
                                        selectedFiles.addAll(driveUiState.filteredFiles)
                                    }
                                },
                                variant = AaxionButtonVariant.SECONDARY,
                                size = AaxionButtonSize.SM,
                                accentColor = accentColor
                            )

                            AaxionButton(
                                text = "Download (${downloadableFiles.size})",
                                icon = Icons.Default.Download,
                                onClick = {
                                    if (downloadableFiles.isEmpty()) {
                                        AaxionToast.show(context, "No downloadable files selected")
                                    } else {
                                        val items = downloadableFiles.map { f: FileItem ->
                                            Pair(f.buildDownloadUrl(serverUri, token), f.name)
                                        }
                                        DownloadHelper.enqueueBatchDownload(
                                            context = context,
                                            items = items,
                                            token = token
                                        )
                                        selectedFiles.clear()
                                    }
                                },
                                variant = AaxionButtonVariant.PRIMARY,
                                size = AaxionButtonSize.SM,
                                enabled = downloadableFiles.isNotEmpty(),
                                accentColor = accentColor
                            )
                        }
                    }
                }
            }
        }
    }

    // Built-in File Viewers Manager (Images, Videos, Text/UTF, PDF)
    FileViewerHost(
        file = activeViewingFile,
        serverUri = serverUri,
        token = token,
        initialResumePositionMs = activeViewingVideoResumeMs,
        onDismiss = {
            activeViewingFile = null
            activeViewingVideoResumeMs = 0L
        }
    )

    // Open in App Modal for files without in-built preview or when handing off to external default apps
    pendingOpenInAppFile?.let { file ->
        OpenFileInAppModal(
            file = file,
            serverUri = serverUri,
            token = token,
            onDismiss = { pendingOpenInAppFile = null },
            onOpenAsText = { forcedTextViewerFile = file },
            onOpenAsCode = { forcedCodeViewerFile = file }
        )
    }

    // Forced Text & Code Viewers when requested via Open In App modal
    forcedTextViewerFile?.let { file ->
        TextViewerModal(
            file = file,
            serverUri = serverUri,
            token = token,
            onDismiss = { forcedTextViewerFile = null }
        )
    }

    forcedCodeViewerFile?.let { file ->
        CodeViewerModal(
            file = file,
            serverUri = serverUri,
            token = token,
            onDismiss = { forcedCodeViewerFile = null }
        )
    }

    // Video Resume Confirmation Modal
    pendingResumeVideo?.let { (file, streamUrl, progress) ->
        VideoResumeModal(
            file = file,
            progress = progress,
            onResume = {
                VlcPlayerManager.getInstance(context).launchVlc(context, file, streamUrl, resume = true, token = token, serverUri = serverUri)
                pendingResumeVideo = null
            },
            onStartOver = {
                VlcPlayerManager.getInstance(context).launchVlc(context, file, streamUrl, resume = false, token = token, serverUri = serverUri)
                pendingResumeVideo = null
            },
            onPlayInternal = {
                VlcPlayerManager.getInstance(context).launchExternalVlc(context, file, streamUrl, resume = true, token = token)
                pendingResumeVideo = null
            },
            onInspectIsland = {
                VlcPlayerManager.getInstance(context).inspectVideo(file, streamUrl, token = token)
                pendingResumeVideo = null
            },
            onDismiss = { pendingResumeVideo = null }
        )
    }

    // Share File QR & Local/Tunnel link modal
    shareTargetFile?.let { file ->
        com.codershubinc.aaxion_mob.feature.drive.modals.FileShareModal(
            file = file,
            activeServerUri = serverUri,
            token = token,
            onDismiss = { shareTargetFile = null }
        )
    }

    // Contextual options modal for single selected item from selection island
    singleFileActionTarget?.let { file ->
        FileActionModal(
            file = file,
            baseUrl = serverUri,
            token = token,
            onDismiss = { singleFileActionTarget = null },
            onOpenAsText = {
                singleFileActionTarget = null
                selectedFiles.clear()
                forcedTextViewerFile = file
            },
            onOpenAsCode = {
                singleFileActionTarget = null
                selectedFiles.clear()
                forcedCodeViewerFile = file
            },
            onOpen = {
                singleFileActionTarget = null
                selectedFiles.clear()
                if (file.isDir) {
                    viewModel.navigateTo(serverUri, token, file.rawPath, tokenManager = tokenManager)
                } else if (file.isAudio) {
                    val streamUrl = file.buildStreamUrl(serverUri, token)
                    MusicPlayerHandler.getInstance(context).playAudioFile(
                        file = file,
                        streamUrl = streamUrl,
                        token = token,
                        baseUrl = serverUri,
                        siblingFiles = driveUiState.files
                    )
                } else if (file.isVideo) {
                    val streamUrl = file.buildStreamUrl(serverUri, token)
                    val vlcManager = VlcPlayerManager.getInstance(context)
                    val progress = vlcManager.getProgress(file.rawPath)
                    if (progress != null && progress.positionMs >= 5000L) {
                        pendingResumeVideo = Triple(file, streamUrl, progress)
                    } else {
                        vlcManager.launchVlc(context, file, streamUrl, resume = false, token = token, serverUri = serverUri)
                    }
                } else if (canOpenFileInViewer(file)) {
                    activeViewingFile = file
                } else {
                    pendingOpenInAppFile = file
                }
            }
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderModal(
            parentPath = driveUiState.currentPath,
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                scope.launch {
                    val errorMessage = viewModel.createDirectory(serverUri, token, name, tokenManager, context)
                    if (errorMessage == null) {
                        com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.show(context, "Directory created")
                    } else {
                        com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.show(context, errorMessage)
                    }
                }
            }
        )
    }

    val authState = com.codershubinc.aaxion_mob.core.data.LocalAuthState.current
    if (showDriveMenu) {
        com.codershubinc.aaxion_mob.feature.drive.modals.DriveActionsModal(
            currentPath = driveUiState.currentPath,
            isGridView = isGridView,
            showHidden = driveUiState.showHidden,
            canWriteFiles = authState.isAdmin || authState.hasScope("WRITE_FILES"),
            canReadShare = authState.isAdmin || authState.hasScope("READ_SHARE"),
            canWriteShare = authState.isAdmin || authState.hasScope("WRITE_SHARE"),
            canReadHidden = authState.isAdmin || authState.hasScope("READ_HIDDEN"),
            onDismiss = { showDriveMenu = false },
            onNewFolder = { showCreateFolderDialog = true },
            onUploadFiles = { filePickerLauncher.launch(arrayOf("*/*")) },
            onCopyPath = {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("Folder Path", driveUiState.currentPath))
                AaxionToast.success("Path copied to clipboard")
            },
            onRefresh = {
                viewModel.fetchFiles(serverUri, token, driveUiState.currentPath, tokenManager = tokenManager)
            },
            onToggleView = onToggleView,
            onToggleHidden = { viewModel.toggleShowHidden() },
            onSwitchVolume = { showVolumeSwitcher = true },
            onOpenConnectionManager = onOpenConnectionManager,
            onAnonymousUploadLink = { showAnonUploadModal = true },
            onShareDirOrFiles = {
                dirShareInitialNames = emptyList()
                showDirShareModal = true
            },
            onManageActiveLinks = { showActiveLinksModal = true }
        )
    }

    if (showAnonUploadModal) {
        com.codershubinc.aaxion_mob.feature.drive.modals.AnonymousUploadModal(
            targetDir = driveUiState.currentPath.ifBlank { "/" },
            activeServerUri = serverUri,
            token = token,
            onDismiss = { showAnonUploadModal = false }
        )
    }

    if (showDirShareModal) {
        com.codershubinc.aaxion_mob.feature.drive.modals.DirShareModal(
            baseDir = driveUiState.currentPath.ifBlank { "/" },
            availableItems = driveUiState.files,
            initialSelectedNames = dirShareInitialNames,
            activeServerUri = serverUri,
            token = token,
            onDismiss = {
                showDirShareModal = false
                dirShareInitialNames = emptyList()
            }
        )
    }

    if (showActiveLinksModal) {
        com.codershubinc.aaxion_mob.feature.drive.modals.ActiveLinksModal(
            serverUri = serverUri,
            token = token,
            canReadShare = authState.isAdmin || authState.hasScope("READ_SHARE"),
            canWriteShare = authState.isAdmin || authState.hasScope("WRITE_SHARE"),
            onDismiss = { showActiveLinksModal = false }
        )
    }

    if (showVolumeSwitcher) {
        var storageInfo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.codershubinc.aaxion_mob.core.model.StorageInfoResponse?>(null) }
        var accessibleDirs by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.codershubinc.aaxion_mob.core.model.AccessibleDirsResponse?>(null) }

        val resolvedVolumeServerUri = ServerHandler.resolveForRequest(serverUri)
        androidx.compose.runtime.LaunchedEffect(resolvedVolumeServerUri, token, authState.isAdmin) {
            try {
                val service = Fetcher.getInstance().getService(resolvedVolumeServerUri)
                val dirsResp = tokenManager.withAuthRetry(resolvedVolumeServerUri, token) { auth ->
                    service.getAccessibleDirs("Bearer $auth")
                }
                if (dirsResp.isSuccessful) {
                    accessibleDirs = dirsResp.body()
                }
                if (authState.isAdmin) {
                    val resp = tokenManager.withAuthRetry(resolvedVolumeServerUri, token) { auth ->
                        service.getStorageInfo("Bearer $auth")
                    }
                    if (resp.isSuccessful) {
                        storageInfo = resp.body()
                    }
                }
            } catch (_: Exception) {}
        }

        GlassModalBottomSheet(
            onDismissRequest = { showVolumeSwitcher = false },
            accentHighlight = accentColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Switch Volume or Server",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Quickly navigate between server volumes, mounted disks, or switch active server endpoint.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                InsetGroupedGlassCard {
                    val restrictedInfo = accessibleDirs
                    if (restrictedInfo != null && restrictedInfo.restricted) {
                        restrictedInfo.directories.forEachIndexed { idx, dir ->
                            if (idx > 0) InsetGlassDivider(startIndent = 54.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showVolumeSwitcher = false
                                        viewModel.navigateTo(serverUri, token, dir.path, tokenManager = tokenManager)
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(CornerRadiusPill))
                                        .background(accentColor.copy(alpha = 0.15f))
                                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dir.name.ifBlank { dir.path }, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${dir.path} • ${if (dir.canWrite) "Read & Write" else "Read only"}",
                                        color = TextTertiary,
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMono
                                    )
                                }
                                if (driveUiState.currentPath.startsWith(dir.path)) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                    // Host Volume
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showVolumeSwitcher = false
                                viewModel.navigateTo(serverUri, token, "/", tokenManager = tokenManager)
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(CornerRadiusPill))
                                .background(AccentPrimary.copy(alpha = 0.15f))
                                .border(1.dp, AccentPrimary.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Dns, contentDescription = null, tint = AccentPrimary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Host System Volume (/)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (storageInfo != null) "${IntentUtils.formatFileSize(storageInfo!!.available)} free of ${IntentUtils.formatFileSize(storageInfo!!.total)}" else "Active root filesystem",
                                color = TextTertiary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                        }
                        if (driveUiState.currentPath == "/") {
                            Icon(Icons.Default.Check, contentDescription = null, tint = AccentPrimary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // External mounted devices
                    storageInfo?.externalDevices?.forEach { dev ->
                        InsetGlassDivider(startIndent = 54.dp)
                        val devName = dev.displayName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showVolumeSwitcher = false
                                    viewModel.navigateTo(serverUri, token, dev.mountPoint.ifBlank { "/" }, tokenManager = tokenManager)
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusPill))
                                    .background(AccentAmber.copy(alpha = 0.15f))
                                    .border(1.dp, AccentAmber.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Usb, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(devName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${dev.mountPoint} • ${IntentUtils.formatFileSize(dev.total - dev.used)} free",
                                    color = TextTertiary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }
                            if (driveUiState.currentPath.startsWith(dev.mountPoint) && dev.mountPoint.isNotBlank()) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    }
                }

                // Server Connection Row
                InsetGroupedGlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showVolumeSwitcher = false
                                onOpenConnectionManager?.invoke()
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(CornerRadiusPill))
                                    .background(Surface2)
                                    .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Router, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Connected Host IP", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(serverUri.ifBlank { "No server" }, color = TextTertiary, fontSize = 11.sp, fontFamily = JetBrainsMono)
                            }
                        }
                        Text("Switch IP >", color = AccentPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
