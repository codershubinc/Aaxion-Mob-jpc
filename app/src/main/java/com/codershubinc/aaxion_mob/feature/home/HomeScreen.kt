package com.codershubinc.aaxion_mob.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.codershubinc.aaxion_mob.core.data.LocalAuthState
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.AccessibleDirsResponse
import com.codershubinc.aaxion_mob.core.model.StorageInfoResponse
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.home.components.*
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import java.util.Calendar

@Composable
fun HomeScreen(
    serverUri: String,
    token: String,
    onNavigateToDrive: (path: String?) -> Unit,
    onNavigateToMusic: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onNavigateToMediaHub: () -> Unit = {},
    isServerOnline: Boolean?,
    serverLatencyMs: Long?,
    isTablet: Boolean,
    showSidebarToggle: Boolean = false,
    onToggleSidebar: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val tokenManager = remember { TokenManager.getInstance(context) }
    val authState = LocalAuthState.current
    val effectiveServerUri = ServerHandler.resolveForRequest(serverUri)

    var storageInfo by remember { mutableStateOf<StorageInfoResponse?>(null) }
    var accessibleDirs by remember { mutableStateOf<AccessibleDirsResponse?>(null) }
    var isLoadingStorage by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    // Fetch accessible directories and (for admins) storage capacity telemetry
    LaunchedEffect(effectiveServerUri, token, refreshTrigger, authState.isAdmin) {
        if (effectiveServerUri.isNotBlank() && token.isNotBlank()) {
            isLoadingStorage = true
            try {
                val service = Fetcher.getInstance().getService(effectiveServerUri)
                val dirsResp = runCatching {
                    tokenManager.withAuthRetry(effectiveServerUri, token) { auth ->
                        service.getAccessibleDirs("Bearer $auth")
                    }
                }.getOrNull()
                if (dirsResp?.isSuccessful == true) {
                    accessibleDirs = dirsResp.body()
                }
                if (authState.isAdmin && dirsResp?.body()?.restricted != true) {
                    val response = tokenManager.withAuthRetry(effectiveServerUri, token) { auth ->
                        service.getStorageInfo("Bearer $auth")
                    }
                    if (response.isSuccessful) {
                        storageInfo = response.body()
                    }
                } else {
                    storageInfo = null
                }
            } catch (_: Exception) {
            } finally {
                isLoadingStorage = false
            }
        }
    }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Late Night Session"
        }
    }
    val displayHost = remember(serverUri) {
        runCatching { serverUri.toUri().host }.getOrNull() ?: serverUri.ifBlank { "No Host Configured" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = if (isTablet) 24.dp else 16.dp, end = if (isTablet) 24.dp else 16.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        HomeHeaderBar(
            greeting = greeting,
            displayHost = displayHost,
            isServerOnline = isServerOnline,
            serverLatencyMs = serverLatencyMs,
            accentColor = accentColor,
            showSidebarToggle = showSidebarToggle,
            onToggleSidebar = onToggleSidebar,
            onNavigateToConnectionManager = onNavigateToConnectionManager,
            onNavigateToSettings = onNavigateToSettings,
            onRefresh = { refreshTrigger++ }
        )
        StorageHeroCard(
            storageInfo = storageInfo,
            accessibleDirs = accessibleDirs,
            isLoading = isLoadingStorage,
            accentColor = accentColor,
            isTablet = isTablet,
            onOpenStorageHub = onNavigateToStorage,
            onSelectMountPoint = { path -> onNavigateToDrive(path) }
        )
        MediaHubBannerCard(onOpenMediaHub = onNavigateToMediaHub)
        MusicContinueAndRemoteSlot(
            serverUri = serverUri,
            token = token,
            isWideLayout = isTablet,
            showLocalContinue = true,
            onOpenMusicLibrary = onNavigateToMusic
        )
        MarkedDirectoriesSection(
            serverUri = serverUri,
            token = token,
            isServerOnline = isServerOnline,
            refreshTrigger = refreshTrigger,
            accentColor = accentColor,
            onNavigateToDrive = onNavigateToDrive
        )
        ContinuePlayingSection(
            serverUri = serverUri,
            token = token,
            accentColor = accentColor,
            onNavigateToDrive = onNavigateToDrive
        )
    }
}