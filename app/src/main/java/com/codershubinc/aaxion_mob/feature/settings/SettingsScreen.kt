package com.codershubinc.aaxion_mob.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.feature.account.resolveUserMediaUrl
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsSectionHeader
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsStatusPill
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import com.codershubinc.aaxion_mob.core.data.AppPreferencesStore
import com.codershubinc.aaxion_mob.core.data.LocalAppPreferences
import com.codershubinc.aaxion_mob.core.data.LocalAuthState
import com.codershubinc.aaxion_mob.core.data.LocalTokenManager
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.network.ServerImdbStatus
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsAppearanceAndStorageSection
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsBackgroundMusicSection
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsConnectionAndSecuritySection
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsIntegrationsAndAccountSection
import com.codershubinc.aaxion_mob.feature.settings.components.SettingsSpacing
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
    onOpenAccount: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    wrapWithBackground: Boolean = false
) {
    val accentColor = LocalAccentColor.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokenManager = LocalTokenManager.current ?: remember { TokenManager.getInstance(context) }
    val authState = LocalAuthState.current
    val prefsStore = LocalAppPreferences.current ?: remember { AppPreferencesStore.getInstance(context) }
    val prefsSnapshot by prefsStore.state.collectAsState()
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val liveServerState by serverHandler.state.collectAsState()
    val resolvedServerUri = liveServerState.activeServerUri.ifBlank {
        ServerHandler.resolveForRequest(serverUri)
    }

    val currentAccent = prefsSnapshot.accentTheme
    val hideStatusBar = prefsSnapshot.hideStatusBar
    val hideNavBar = prefsSnapshot.hideNavigationBar

    val isRefreshingToken = authState.isRefreshing
    val lastRefreshTs = authState.lastRefreshTimestamp
    val activeMasterToken = authState.masterToken
    val activeAccessToken = authState.accessToken
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    val omdbDb = remember { OmdbMetadataCacheDb.getInstance(context) }
    val cachedOmdbItems by omdbDb.cachedItems.collectAsState()
    val mediaDirManager = remember { MediaDirectoryManager.getInstance(context) }
    val designatedDirs by mediaDirManager.directoryTypes.collectAsState()
    val musicOfflineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val offlineMusicRecords by musicOfflineCacheManager.offlineRecords.collectAsState()
    val musicCacheBytes by musicOfflineCacheManager.cacheStorageBytes.collectAsState()

    val serverImdbStatus by OmdbClient.serverStatus.collectAsState()

    LaunchedEffect(context) {
        WatchLibraryStore.ensureInitialized(context)
    }
    val watchLibraryConfig by WatchLibraryStore.configState.collectAsState()
    val watchLibraryUrl = watchLibraryConfig.baseUrl
    val watchLibraryApiKey = watchLibraryConfig.apiKey
    val autoScrobbleEnabled = watchLibraryConfig.isAutoScrobbleEnabled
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
                            size = SettingsSpacing.HeaderButtonSize,
                            iconSize = SettingsSpacing.HeaderIconSize,
                            tint = TextPrimary,
                            accentHighlight = accentColor,
                            modifier = Modifier.padding(start = SettingsSpacing.CompactGap)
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
                    .padding(
                        horizontal = SettingsSpacing.ScreenHorizontal,
                        vertical = SettingsSpacing.ScreenVertical
                    ),
                verticalArrangement = Arrangement.spacedBy(SettingsSpacing.SectionGap)
            ) {
                SettingsSectionHeader("ACCOUNT & PROFILE")
                InsetGroupedGlassCard {
                    val avatarUrl = resolveUserMediaUrl(
                        resolvedServerUri,
                        authState.avatarUrl,
                        activeAccessToken?.ifBlank { null } ?: token
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAccount)
                            .padding(
                                horizontal = SettingsSpacing.RowHorizontal,
                                vertical = SettingsSpacing.RowVertical
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Surface2)
                                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = avatarUrl,
                                        contentDescription = authState.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(SettingsSpacing.ItemGap))
                            Column {
                                Text(
                                    text = authState.displayName.ifBlank { authState.username.ifBlank { "Account" } },
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (authState.username.isNotBlank()) "@${authState.username} · Profile, devices & sessions" else "Manage profile, devices & sessions",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(SettingsSpacing.CompactGap))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SettingsStatusPill(
                                text = if (authState.unreadNotifications > 0) "${authState.unreadNotifications} NEW" else authState.role.uppercase(),
                                color = if (authState.isAdmin) AccentAmber else accentColor,
                                showDot = authState.unreadNotifications > 0
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open Account",
                                tint = TextTertiary,
                                modifier = Modifier.size(SettingsSpacing.ChevronSize)
                            )
                        }
                    }
                }

                SettingsConnectionAndSecuritySection(
                    resolvedServerUri = resolvedServerUri,
                    connectionStatus = liveServerState.status,
                    latencyMs = liveServerState.latencyMs,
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
                        prefsStore.setAccentTheme(themeItem)
                    },
                    onToggleHideStatusBar = { hidden ->
                        prefsStore.setHideStatusBar(hidden)
                    },
                    onToggleHideNavBar = { hidden ->
                        prefsStore.setHideNavigationBar(hidden)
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
                            OmdbClient.clearLocalAttemptTracking()
                            withContext(Dispatchers.Main) {
                                AaxionToast.show(context, "IMDb cache cleared")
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
                    serverImdbStatus = serverImdbStatus,
                    accentColor = accentColor,
                    onEditWatchLibrary = { showWatchLibraryConfigDialog = true },
                    onToggleAutoScrobble = { checked ->
                        WatchLibraryManager.setAutoScrobbleEnabled(context, checked)
                        AaxionToast.show(context, if (checked) "Auto-scrobble enabled (50%)" else "Auto-scrobble disabled")
                    },
                    onOpenAbout = onOpenAbout,
                    onLogout = onLogout
                )

                SettingsBackgroundMusicSection(accentColor = accentColor)

                Spacer(modifier = Modifier.height(SettingsSpacing.BottomSpacer))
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

    if (showWatchLibraryConfigDialog) {
        WatchLibraryConfigDialog(
            initialUrl = watchLibraryUrl,
            initialApiKey = watchLibraryApiKey,
            accentColor = accentColor,
            onDismiss = { showWatchLibraryConfigDialog = false },
            onSaved = { _, _ -> }
        )
    }
}
