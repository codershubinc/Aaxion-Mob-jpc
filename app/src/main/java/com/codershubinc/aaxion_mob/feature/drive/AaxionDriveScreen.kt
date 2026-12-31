package com.codershubinc.aaxion_mob.feature.drive

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Image
import com.codershubinc.aaxion_mob.R
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.LocalAuthState
import com.codershubinc.aaxion_mob.core.data.LocalTokenManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.networkmanager.ServerPingHelper
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.core.update.AppReleaseInfo
import com.codershubinc.aaxion_mob.core.update.AppUpdateManager
import com.codershubinc.aaxion_mob.core.update.UpdateCheckResult
import com.codershubinc.aaxion_mob.feature.drive.components.MobileUploadStatus
import com.codershubinc.aaxion_mob.feature.drive.components.Sidebar
import com.codershubinc.aaxion_mob.feature.account.AccountScreen
import com.codershubinc.aaxion_mob.feature.settings.AboutScreen
import com.codershubinc.aaxion_mob.feature.settings.SettingsScreen
import com.codershubinc.aaxion_mob.feature.settings.modals.UpdateAvailableDialog
import com.codershubinc.aaxion_mob.feature.music.MusicView
import com.codershubinc.aaxion_mob.feature.home.HomeScreen
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubScreen
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.feature.storage.StorageAndHubView
import com.codershubinc.aaxion_mob.feature.storage.StorageInfoTile
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionCard
import com.codershubinc.aaxion_mob.ui.designsystem.*
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AaxionDriveScreen(
    serverUri: String,
    tunnelUri: String? = null,
    token: String,
    viewModel: FileViewModel,
    prioritizedServerUris: List<String> = emptyList(),
    discoveredUris: List<String> = emptyList(),
    onLogout: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onNavigateToSettings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp
    val isMobile = screenWidth < 600
    val isDesktop = screenWidth >= 840
    val isTablet = !isMobile && !isDesktop

    val tokenManager = LocalTokenManager.current ?: remember { TokenManager.getInstance(context) }
    val authState = LocalAuthState.current
    val isRefreshingToken = authState.isRefreshing
    val lastRefreshTs = authState.lastRefreshTimestamp
    val activeAccessToken = authState.accessToken
    val activeMasterToken = authState.masterToken

    val effectiveToken = if (!activeAccessToken.isNullOrBlank()) activeAccessToken else token

    // Tabs: 0 = Home, 1 = Drive, 2 = Music, 3 = Storage & Hub, 4 = Settings, 5 = Watch Library, 6 = About, 7 = Account
    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var isSidebarVisible by remember(isDesktop) { mutableStateOf(isDesktop) }
    var showMoreNavMenu by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        WatchLibraryStore.ensureInitialized(context)
    }
    val watchLibraryConfig by WatchLibraryStore.configState.collectAsState()

    // Intercept Back gesture to close sidebar if open on tablet layout
    BackHandler(enabled = !isDesktop && isSidebarVisible) {
        isSidebarVisible = false
    }

    // Intercept Back gesture when on non-home tab (Drive, Music, Storage, Settings) to return to Home
    BackHandler(enabled = currentTab != 0) {
        currentTab = 0
    }

    val playerManager = remember { MediaPlayerManager.getInstance(context) }
    val musicHandler = remember { MusicPlayerHandler.getInstance(context) }
    val isVideoVisible by remember(playerManager) {
        playerManager.state.map { it.isVisible }.distinctUntilChanged()
    }.collectAsState(initial = false)
    val isMusicVisible by remember(musicHandler) {
        musicHandler.state.map { it.isVisible }.distinctUntilChanged()
    }.collectAsState(initial = false)
    val isIslandDocked by FloatingIslandHostState.isPillDocked.collectAsState()
    val isPlayerVisible = isVideoVisible || isMusicVisible || isIslandDocked

    // Live server ping, discovery, and LAN <-> Tunnel failover managed centrally by ServerHandler
    val serverHandler = remember(context) { ServerHandler.getInstance(context) }
    val serverState by serverHandler.state.collectAsState()

    val isServerOnline = serverState.isOnline
    val activeServerUri = serverState.activeServerUri.ifBlank { serverUri }
    val isLocalConnection = serverState.isLocalConnection
    val serverLatencyMs = serverState.latencyMs

    LaunchedEffect(Unit) {
        serverHandler.start(scope)
    }

    LaunchedEffect(discoveredUris) {
        discoveredUris.forEach { serverHandler.addDiscoveredUri(it) }
    }

    var pendingUpdateRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

    // Silent background auto-update check on startup (reactive via AppUpdateManager)
    LaunchedEffect(Unit) {
        AppUpdateManager.ensureInitialized(context)
        if (AppUpdateManager.shouldRunAutoCheck(context)) {
            AppUpdateManager.recordAutoCheckTimestamp(context)
            val result = AppUpdateManager.checkForUpdate()
            if (result is UpdateCheckResult.UpdateAvailable &&
                !AppUpdateManager.isReleaseSkipped(context, result.release.tagName)
            ) {
                pendingUpdateRelease = result.release
            }
        }
    }

    // Initial load
    LaunchedEffect(activeServerUri, effectiveToken) {
        if (activeServerUri.isNotBlank() && effectiveToken.isNotBlank()) {
            if (viewModel.files.isEmpty()) {
                viewModel.fetchFiles(activeServerUri, effectiveToken, "/", tokenManager = tokenManager)
            }
        }
    }

    AmoledGlassBackground(accentColor = accentColor) {
        if (!isMobile) {
            // ==========================================
            // TABLET/DESKTOP RESPONSIVE LAYOUT (Collapsible / Fixed Sidebar)
            // ==========================================
            Box(modifier = Modifier.fillMaxSize()) {
                // Main Content Canvas (Uses full screen or left-padded for desktop sidebar)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(start = if (isDesktop && isSidebarVisible) 236.dp else 0.dp)
                ) {
                    when (currentTab) {
                        0 -> HomeScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            onNavigateToDrive = { path ->
                                currentTab = 1
                                if (path != null) {
                                    viewModel.navigateTo(activeServerUri, effectiveToken, path, tokenManager = tokenManager)
                                }
                            },
                            onNavigateToMusic = { currentTab = 2 },
                            onNavigateToStorage = { currentTab = 3 },
                            onNavigateToSettings = { currentTab = 4 },
                            onNavigateToConnectionManager = onNavigateToConnectionManager,
                            onNavigateToMediaHub = { currentTab = 5 },
                            isServerOnline = isServerOnline,
                            serverLatencyMs = serverLatencyMs,
                            isTablet = true,
                            showSidebarToggle = !isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible }
                        )
                        1 -> DriveScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            viewModel = viewModel,
                            isSidebarVisible = isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible },
                            onOpenSettings = {
                                currentTab = 4
                            },
                            isTablet = true,
                            isServerOnline = isServerOnline,
                            isLocalConnection = isLocalConnection,
                            onOpenConnectionManager = onNavigateToConnectionManager
                        )
                        2 -> MusicView(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            viewModel = viewModel,
                            tokenManager = tokenManager,
                            isSidebarVisible = isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible },
                            isTablet = true,
                            isServerOnline = isServerOnline
                        )
                        3 -> StorageAndHubView(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            masterToken = activeMasterToken,
                            lastRefreshTs = lastRefreshTs,
                            isRefreshing = isRefreshingToken,
                            showSidebarToggle = !isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible },
                            onSelectStorageDevice = { targetPath ->
                                currentTab = 1
                                if (!isDesktop) {
                                    isSidebarVisible = false
                                }
                                viewModel.navigateTo(activeServerUri, effectiveToken, targetPath, tokenManager = tokenManager)
                            },
                            onRefreshToken = {
                                scope.launch {
                                    val success = tokenManager.refreshAccessToken(activeServerUri)
                                    val msg = if (success) "Access token refreshed" else "Refresh failed"
                                    AaxionToast.show(context, msg)
                                }
                            },
                            onOpenIpSelector = onNavigateToConnectionManager,
                            onLogout = onLogout
                        )
                        4 -> SettingsScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            onBackClick = { currentTab = 0 },
                            onLogout = onLogout,
                            onNavigateToConnectionManager = onNavigateToConnectionManager,
                            onOpenAccount = { currentTab = 7 },
                            onOpenAbout = { currentTab = 6 }
                        )
                        7 -> AccountScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            onBackClick = { currentTab = 4 }
                        )
                        6 -> AboutScreen(
                            onBackClick = { currentTab = 4 }
                        )
                        5 -> MediaHubScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            isTablet = true,
                            onBack = { currentTab = 0 },
                            onNavigateToDrive = { path ->
                                currentTab = 1
                                if (path != null) {
                                    viewModel.navigateTo(activeServerUri, effectiveToken, path, tokenManager = tokenManager)
                                }
                            }
                        )
                    }
                }

            }
        } else {
            // ==========================================
            // MOBILE RESPONSIVE LAYOUT (Full Screen + Bottom Bar)
            // ==========================================
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    val dockShape = RoundedCornerShape(CornerRadiusSheetLarge)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .height(64.dp)
                            .clip(dockShape)
                            .background(Surface3)
                            .border(
                                width = 1.dp,
                                brush = GlassBrushes.specularBorder(),
                                shape = dockShape
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val tabs = listOf(
                                Triple("Home", Icons.Default.Home, 0),
                                Triple("My Drive", Icons.Default.Folder, 1),
                                Triple("Music", Icons.Default.Headphones, 2),
                                Triple("Settings", Icons.Default.Settings, 4),
                                Triple("More", Icons.Default.Menu, -1)
                            )

                            tabs.forEach { (title, icon, index) ->
                                val isOverflowTab = index == -1
                                val isOverflowRouteActive = currentTab == 3 || currentTab == 5 || currentTab == 6 || currentTab == 7
                                val isSelected = if (isOverflowTab) {
                                    isOverflowRouteActive || showMoreNavMenu
                                } else {
                                    currentTab == index
                                }
                                val tabColor = when (index) {
                                    0 -> AccentPrimary
                                    1 -> AccentPrimary
                                    2 -> AccentEmerald
                                    -1 -> when (currentTab) {
                                        3 -> AccentViolet
                                        5 -> AccentAmber
                                        else -> accentColor
                                    }
                                    else -> accentColor
                                }

                                val scale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.05f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "dock_tab_scale"
                                )

                                val pillAlpha by animateFloatAsState(
                                    targetValue = if (isSelected) 0.15f else 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "dock_pill_alpha"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 6.dp, horizontal = 2.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clip(RoundedCornerShape(CornerRadiusPill))
                                        .background(tabColor.copy(alpha = pillAlpha))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true, color = tabColor),
                                            onClick = {
                                                if (isOverflowTab) {
                                                    showMoreNavMenu = true
                                                } else {
                                                    currentTab = index
                                                }
                                            }
                                        )
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        if (index == 2) {
                                            Image(
                                                painter = androidx.compose.ui.res.painterResource(id = R.drawable.aaxion_music_logo),
                                                contentDescription = title,
                                                modifier = Modifier
                                                    .size(21.dp)
                                                    .clip(RoundedCornerShape(CornerRadiusCompact))
                                                    .graphicsLayer { alpha = if (isSelected) 1f else 0.72f }
                                            )
                                        } else {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = title,
                                                tint = if (isSelected) tabColor else TextTertiary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = title,
                                            color = if (isSelected) tabColor else TextTertiary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }

                                    if (isOverflowTab) {
                                        GlassContextMenu(
                                            expanded = showMoreNavMenu,
                                            onDismissRequest = { showMoreNavMenu = false },
                                            accentHighlight = accentColor,
                                            offset = androidx.compose.ui.unit.DpOffset(0.dp, (-10).dp)
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Account & Devices",
                                                        color = if (currentTab == 7) accentColor else TextPrimary,
                                                        fontFamily = ModernSans,
                                                        fontWeight = if (currentTab == 7) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Person,
                                                        contentDescription = null,
                                                        tint = if (currentTab == 7) accentColor else TextSecondary
                                                    )
                                                },
                                                onClick = {
                                                    showMoreNavMenu = false
                                                    currentTab = 7
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Storage & Hub",
                                                        color = if (currentTab == 3) AccentViolet else TextPrimary,
                                                        fontFamily = ModernSans,
                                                        fontWeight = if (currentTab == 3) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Storage,
                                                        contentDescription = null,
                                                        tint = if (currentTab == 3) AccentViolet else TextSecondary
                                                    )
                                                },
                                                onClick = {
                                                    showMoreNavMenu = false
                                                    currentTab = 3
                                                }
                                            )
                                            if (watchLibraryConfig.isConfigured) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "Watch Library",
                                                            color = if (currentTab == 5) AccentAmber else TextPrimary,
                                                            fontFamily = ModernSans,
                                                            fontWeight = if (currentTab == 5) FontWeight.SemiBold else FontWeight.Normal
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.MovieFilter,
                                                            contentDescription = null,
                                                            tint = if (currentTab == 5) AccentAmber else TextSecondary
                                                        )
                                                    },
                                                    onClick = {
                                                        showMoreNavMenu = false
                                                        currentTab = 5
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Network Manager",
                                                        color = TextPrimary,
                                                        fontFamily = ModernSans
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Dns,
                                                        contentDescription = null,
                                                        tint = accentColor
                                                    )
                                                },
                                                onClick = {
                                                    showMoreNavMenu = false
                                                    onNavigateToConnectionManager()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "About Aaxion",
                                                        color = if (currentTab == 6) accentColor else TextPrimary,
                                                        fontFamily = ModernSans,
                                                        fontWeight = if (currentTab == 6) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Info,
                                                        contentDescription = null,
                                                        tint = if (currentTab == 6) accentColor else TextSecondary
                                                    )
                                                },
                                                onClick = {
                                                    showMoreNavMenu = false
                                                    currentTab = 6
                                                }
                                            )
                                            GlassMenuDivider()
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Open Sidebar",
                                                        color = accentColor,
                                                        fontFamily = ModernSans,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.MenuOpen,
                                                        contentDescription = null,
                                                        tint = accentColor
                                                    )
                                                },
                                                onClick = {
                                                    showMoreNavMenu = false
                                                    isSidebarVisible = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    when (currentTab) {
                        0 -> HomeScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            onNavigateToDrive = { path ->
                                currentTab = 1
                                if (path != null) {
                                    viewModel.navigateTo(activeServerUri, effectiveToken, path, tokenManager = tokenManager)
                                }
                            },
                            onNavigateToMusic = { currentTab = 2 },
                            onNavigateToStorage = { currentTab = 3 },
                            onNavigateToSettings = { currentTab = 4 },
                            onNavigateToConnectionManager = onNavigateToConnectionManager,
                            onNavigateToMediaHub = { currentTab = 5 },
                            isServerOnline = isServerOnline,
                            serverLatencyMs = serverLatencyMs,
                            isTablet = false,
                            showSidebarToggle = !isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible }
                        )
                        1 -> DriveScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            viewModel = viewModel,
                            isSidebarVisible = isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible },
                            onOpenSettings = {
                                currentTab = 4
                            },
                            isTablet = false,
                            isServerOnline = isServerOnline,
                            isLocalConnection = isLocalConnection,
                            onOpenConnectionManager = onNavigateToConnectionManager
                        )
                        2 -> MusicView(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            viewModel = viewModel,
                            tokenManager = tokenManager,
                            isSidebarVisible = isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible },
                            isTablet = false,
                            isServerOnline = isServerOnline
                        )
                        3 -> StorageAndHubView(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            masterToken = activeMasterToken,
                            lastRefreshTs = lastRefreshTs,
                            isRefreshing = isRefreshingToken,
                            showSidebarToggle = !isSidebarVisible,
                            onToggleSidebar = { isSidebarVisible = !isSidebarVisible },
                            onSelectStorageDevice = { targetPath ->
                                currentTab = 1
                                if (!isDesktop) {
                                    isSidebarVisible = false
                                }
                                viewModel.navigateTo(activeServerUri, effectiveToken, targetPath, tokenManager = tokenManager)
                            },
                            onRefreshToken = {
                                scope.launch {
                                    val success = tokenManager.refreshAccessToken(activeServerUri)
                                    val msg = if (success) "Access token refreshed" else "Refresh failed"
                                    AaxionToast.show(context, msg)
                                }
                            },
                            onOpenIpSelector = onNavigateToConnectionManager,
                            onLogout = onLogout
                        )
                        4 -> SettingsScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            onBackClick = { currentTab = 0 },
                            onLogout = onLogout,
                            onNavigateToConnectionManager = onNavigateToConnectionManager,
                            onOpenAccount = { currentTab = 7 },
                            onOpenAbout = { currentTab = 6 }
                        )
                        7 -> AccountScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            onBackClick = { currentTab = 4 }
                        )
                        6 -> AboutScreen(
                            onBackClick = { currentTab = 4 }
                        )
                        5 -> MediaHubScreen(
                            serverUri = activeServerUri,
                            token = effectiveToken,
                            isTablet = false,
                            onBack = { currentTab = 0 },
                            onNavigateToDrive = { path ->
                                currentTab = 1
                                if (path != null) {
                                    viewModel.navigateTo(activeServerUri, effectiveToken, path, tokenManager = tokenManager)
                                }
                            }
                        )
                    }
                }
            }
        }
        Sidebar(
            isVisible = isSidebarVisible,
            isDesktop = isDesktop,
            serverUri = activeServerUri,
            activeServerUri = activeServerUri,
            effectiveToken = effectiveToken,
            prioritizedServerUris = prioritizedServerUris,
            currentTab = currentTab,
            onTabSelected = { tab ->
                currentTab = tab
                if (!isDesktop) {
                    isSidebarVisible = false
                }
            },
            onCloseSidebar = { isSidebarVisible = false },
            onNavigateToConnectionManager = {
                if (!isDesktop) {
                    isSidebarVisible = false
                }
                onNavigateToConnectionManager()
            },
            onSelectStorageDevice = { targetPath ->
                currentTab = 1
                if (!isDesktop) {
                    isSidebarVisible = false
                }
                viewModel.navigateTo(activeServerUri, effectiveToken, targetPath, tokenManager = tokenManager)
            }
        )

        // Mobile & collapsed floating upload status pill
        if (isMobile || !isSidebarVisible) {
            MobileUploadStatus(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isPlayerVisible) 142.dp else if (isMobile) 82.dp else 16.dp)
            )
        }

        // Built-in Floating Island Media Player (background streaming + capsule / card viewer docked at bottom)
        FloatingIslandPlayer(
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        pendingUpdateRelease?.let { release ->
            UpdateAvailableDialog(
                release = release,
                onDismiss = { pendingUpdateRelease = null },
                onSkipVersion = {
                    AppUpdateManager.skipReleaseTag(context, release.tagName)
                    pendingUpdateRelease = null
                }
            )
        }
    }
}

