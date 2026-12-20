package com.codershubinc.aaxion_mob.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.settings.components.OmdbApiKeyDialog
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsAppearanceAndStorageSection
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsConnectionAndSecuritySection
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsIntegrationsAndAccountSection
import com.codershubinc.aaxion_mob.feature.settings.components.WatchLibraryConfigDialog
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    serverUri: String,
    token: String,
    onBackClick: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToConnectionManager: () -> Unit,
    onOpenAbout: () -> Unit = {},
    wrapWithBackground: Boolean = false
) {
    val accentColor = LocalAccentColor.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokenManager = remember { TokenManager.getInstance(context) }
    val dataStoreManager = remember { DataStoreManager(context) }
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val liveServerState by serverHandler.state.collectAsState()
    val resolvedServerUri = liveServerState.activeServerUri.ifBlank {
        ServerHandler.resolveForRequest(serverUri)
    }

    val savedAccentId by dataStoreManager.accentTheme.collectAsState(initial = null)
    val hideStatusBar by dataStoreManager.hideStatusBar.collectAsState(initial = false)
    val hideNavBar by dataStoreManager.hideNavigationBar.collectAsState(initial = false)
    val currentAccent = remember(savedAccentId) { AccentTheme.fromId(savedAccentId) }

    val isRefreshingToken by tokenManager.isRefreshing.collectAsState()
    val lastRefreshTs by tokenManager.lastRefreshTimestamp.collectAsState()
    val activeMasterToken by tokenManager.masterTokenState.collectAsState()
    val activeAccessToken by tokenManager.accessTokenState.collectAsState()
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    val omdbDb = remember { OmdbMetadataCacheDb.getInstance(context) }
    val cachedOmdbItems by omdbDb.cachedItems.collectAsState()
    val mediaDirManager = remember { MediaDirectoryManager.getInstance(context) }
    val designatedDirs by mediaDirManager.directoryTypes.collectAsState()
    val musicOfflineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val offlineMusicRecords by musicOfflineCacheManager.offlineRecords.collectAsState()
    val musicCacheBytes by musicOfflineCacheManager.cacheStorageBytes.collectAsState()

    var currentOmdbKey by remember { mutableStateOf(OmdbClient.getApiKey(context)) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    var watchLibraryUrl by remember { mutableStateOf(WatchLibraryManager.getBaseUrl(context)) }
    var watchLibraryApiKey by remember { mutableStateOf(WatchLibraryManager.getApiKey(context)) }
    var autoScrobbleEnabled by remember { mutableStateOf(WatchLibraryManager.isAutoScrobbleEnabled(context)) }
    var showWatchLibraryConfigDialog by remember { mutableStateOf(false) }

    val initialCacheSize = remember {
        Coil.imageLoader(context).diskCache?.size?.let { IntentUtils.formatFileSize(it) }
    }
    var cacheSizeString by remember { mutableStateOf(initialCacheSize ?: "Calculating...") }
    LaunchedEffect(Unit) {
        if (initialCacheSize == null) {
            withContext(Dispatchers.IO) {
                val cacheDir = context.cacheDir.resolve("image_cache")
                val sizeBytes = if (cacheDir.exists()) {
                    cacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
                } else 0L
                cacheSizeString = IntentUtils.formatFileSize(sizeBytes)
            }
        }
    }

    val content = @Composable {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = if (wrapWithBackground) ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Settings",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        GlassPillIconButton(
                            onClick = onBackClick,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            size = 36.dp,
                            iconSize = 18.dp,
                            tint = TextPrimary,
                            accentHighlight = accentColor,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsConnectionAndSecuritySection(
                    resolvedServerUri = resolvedServerUri,
                    masterToken = activeMasterToken.orEmpty(),
                    bearerToken = if (activeAccessToken.isNullOrBlank()) token else activeAccessToken!!,
                    lastRefreshLabel = if (lastRefreshTs > 0) dateFormat.format(Date(lastRefreshTs)) else "Upon sign-in",
                    isRefreshingToken = isRefreshingToken,
                    accentColor = accentColor,
                    onNavigateToConnectionManager = onNavigateToConnectionManager,
                    onRefreshTokenNow = {
                        scope.launch {
                            val success = tokenManager.refreshAccessToken(resolvedServerUri)
                            AaxionToast.show(
                                context,
                                if (success) "Access token refreshed (valid 4 hours)" else "Token refresh failed"
                            )
                        }
                    }
                )

                SettingsAppearanceAndStorageSection(
                    currentAccent = currentAccent,
                    accentColor = accentColor,
                    hideStatusBar = hideStatusBar,
                    hideNavBar = hideNavBar,
                    imageCacheSizeLabel = cacheSizeString,
                    omdbCacheCount = cachedOmdbItems.size,
                    offlineMusicTrackCount = offlineMusicRecords.size,
                    musicCacheBytes = musicCacheBytes,
                    designatedDirsCount = designatedDirs.size,
                    onSelectAccent = { themeItem ->
                        scope.launch { dataStoreManager.setAccentTheme(themeItem.id) }
                    },
                    onToggleHideStatusBar = { hidden ->
                        scope.launch { dataStoreManager.setHideStatusBar(hidden) }
                    },
                    onToggleHideNavBar = { hidden ->
                        scope.launch { dataStoreManager.setHideNavigationBar(hidden) }
                    },
                    onClearImageCache = {
                        val imageLoader = Coil.imageLoader(context)
                        imageLoader.memoryCache?.clear()
                        imageLoader.diskCache?.clear()
                        scope.launch(Dispatchers.IO) {
                            val cacheDir = context.cacheDir.resolve("image_cache")
                            if (cacheDir.exists()) cacheDir.deleteRecursively()
                            withContext(Dispatchers.Main) {
                                cacheSizeString = "0 B"
                                AaxionToast.show(context, "Image cache cleared")
                            }
                        }
                    },
                    onClearOmdbCache = {
                        scope.launch(Dispatchers.IO) {
                            omdbDb.clear()
                            withContext(Dispatchers.Main) {
                                AaxionToast.show(context, "OMDB cache cleared")
                            }
                        }
                    },
                    onClearMusicCache = {
                        scope.launch(Dispatchers.IO) {
                            musicOfflineCacheManager.clearAll()
                            withContext(Dispatchers.Main) {
                                AaxionToast.show(context, "Music track cache cleared")
                            }
                        }
                    }
                )

                SettingsIntegrationsAndAccountSection(
                    watchLibraryUrl = watchLibraryUrl,
                    watchLibraryApiKey = watchLibraryApiKey,
                    autoScrobbleEnabled = autoScrobbleEnabled,
                    currentOmdbKey = currentOmdbKey,
                    accentColor = accentColor,
                    onEditWatchLibrary = { showWatchLibraryConfigDialog = true },
                    onToggleAutoScrobble = { checked ->
                        autoScrobbleEnabled = checked
                        WatchLibraryManager.setAutoScrobbleEnabled(context, checked)
                        AaxionToast.show(context, if (checked) "Auto-scrobble enabled (50%)" else "Auto-scrobble disabled")
                    },
                    onEditOmdbKey = { showApiKeyDialog = true },
                    onOpenAbout = onOpenAbout,
                    onLogout = onLogout
                )

                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    if (wrapWithBackground) {
        AmoledGlassBackground(accentColor = accentColor) {
            content()
        }
    } else {
        content()
    }

    if (showApiKeyDialog) {
        OmdbApiKeyDialog(
            initialKey = currentOmdbKey,
            accentColor = accentColor,
            onDismiss = { showApiKeyDialog = false },
            onSaved = { currentOmdbKey = it }
        )
    }

    if (showWatchLibraryConfigDialog) {
        WatchLibraryConfigDialog(
            initialUrl = watchLibraryUrl,
            initialApiKey = watchLibraryApiKey,
            accentColor = accentColor,
            onDismiss = { showWatchLibraryConfigDialog = false },
            onSaved = { url, key ->
                watchLibraryUrl = url
                watchLibraryApiKey = key
            }
        )
    }
}
