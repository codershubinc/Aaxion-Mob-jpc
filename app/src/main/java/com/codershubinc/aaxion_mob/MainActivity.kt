package com.codershubinc.aaxion_mob

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import okhttp3.OkHttpClient
import com.codershubinc.aaxion_mob.core.data.AppPreferencesStore
import com.codershubinc.aaxion_mob.core.data.LocalAppPreferences
import com.codershubinc.aaxion_mob.core.data.LocalAuthState
import com.codershubinc.aaxion_mob.core.data.LocalTokenManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.model.IconPackTheme
import com.codershubinc.aaxion_mob.core.network.HttpClientFactory
import com.codershubinc.aaxion_mob.core.server.LocalServerHandler
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.FullScreenVideoPlayer
import com.codershubinc.aaxion_mob.feature.auth.LoginScreen
import com.codershubinc.aaxion_mob.feature.drive.AaxionDriveScreen
import com.codershubinc.aaxion_mob.feature.drive.FileViewModel
import com.codershubinc.aaxion_mob.feature.network.connectionmanager.ConnectionManagerScreen
import com.codershubinc.aaxion_mob.feature.settings.SettingsScreen
import androidx.compose.animation.AnimatedContentTransitionScope
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.AaxionMobTheme
import com.codershubinc.aaxion_mob.ui.theme.AaxionPrimary
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.combine

class MainActivity : ComponentActivity() {

    private val vlcVideoResultLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val intentData = result.data
        val returnedPosition = intentData?.getFlexibleLong("extra_position")
            ?: intentData?.getFlexibleLong("position")
            ?: intentData?.getFlexibleLong("result_position")
            ?: intentData?.getFlexibleLong("time")
            ?: intentData?.getFlexibleLong("current_time")
            ?: -1L

        val returnedDuration = intentData?.getFlexibleLong("extra_duration", 0L)
            ?: intentData?.getFlexibleLong("duration", 0L)
            ?: intentData?.getFlexibleLong("length", 0L)
            ?: 0L

        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext).handleActivityResult(
            positionMs = returnedPosition,
            durationMs = returnedDuration
        )
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* result handled */ }

    @Suppress("DEPRECATION")
    private fun android.content.Intent.getFlexibleLong(key: String, default: Long = -1L): Long {
        val bundle = extras ?: return default
        val value = bundle.get(key) ?: return default
        return when (value) {
            is Number -> value.toLong()
            is String -> value.toLongOrNull() ?: default
            else -> default
        }
    }

    private val sharedUrisState = mutableStateOf<List<android.net.Uri>?>(null)
    private val sharedMusicUrlState = mutableStateOf<String?>(null)
    private val isInPipModeState = mutableStateOf(false)
    private var lastVideoSourceRect: android.graphics.Rect? = null

    private fun enterAaxionPipMode() {
        val vlcManager = com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext)
        if (vlcManager.inAppPlayerRequest.value == null) return
        if (!com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PipHelper.isPipSupported(this)) return
        if (isInPictureInPictureMode) return

        val pipState = vlcManager.inAppPipState.value
        val params = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PipHelper.buildPipParams(
            context = this,
            isPlaying = pipState.isPlaying,
            videoWidth = pipState.videoWidth,
            videoHeight = pipState.videoHeight,
            sourceRectHint = lastVideoSourceRect,
            autoEnterEnabled = true
        )
        try {
            enterPictureInPictureMode(params)
        } catch (_: Exception) {
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
            val vlcManager = com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext)
            if (vlcManager.inAppPlayerRequest.value != null) {
                enterAaxionPipMode()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext)
            .setInPictureInPictureMode(isInPictureInPictureMode)
        if (!isInPictureInPictureMode) {
            applySystemBars()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: android.content.Intent?) {
        if (intent == null) return
        val action = intent.action

        if (android.content.Intent.ACTION_SEND == action) {
            val sharedText = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
                ?: intent.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT)?.toString()
            val sharedUrl = com.codershubinc.aaxion_mob.feature.music.extractSharedMusicUrl(sharedText)
            if (!sharedUrl.isNullOrBlank()) {
                sharedMusicUrlState.value = sharedUrl
                return
            }

            val streamUri = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)
            } ?: intent.data
            if (streamUri != null) {
                sharedUrisState.value = listOf(streamUri)
            }
        } else if (android.content.Intent.ACTION_SEND_MULTIPLE == action) {
            val streamUris = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)
            }
            if (!streamUris.isNullOrEmpty()) {
                sharedUrisState.value = streamUris
            }
        }
    }

    companion object {
        var isStatusBarHiddenCached: Boolean = false
            internal set
        var isNavBarHiddenCached: Boolean = false
            internal set
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        isInPipModeState.value = isInPictureInPictureMode
        applySystemBars()
        handleShareIntent(intent)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val nm = getSystemService(android.content.Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            runCatching { nm?.deleteNotificationChannel("aaxion_bg_listener") }
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext).setLauncher(vlcVideoResultLauncher)
        publishAddMusicShareShortcut()

        val prefsStore = AppPreferencesStore.getInstance(applicationContext)
        lifecycleScope.launch {
            prefsStore.state.collect { prefs ->
                isStatusBarHiddenCached = prefs.hideStatusBar
                isNavBarHiddenCached = prefs.hideNavigationBar
                applySystemBars()
            }
        }

        HttpClientFactory.initialize(applicationContext)
        ServerHandler.initialize(applicationContext).start(lifecycleScope)
        com.codershubinc.aaxion_mob.feature.music.player.MusicBackgroundScheduler.syncSchedule(applicationContext)

        val coilOkHttpClient = HttpClientFactory.getMediaCoilClient(applicationContext)

        val imageLoader = ImageLoader.Builder(this)
            .okHttpClient(coilOkHttpClient)
            .diskCache {
                DiskCache.Builder()
                    .directory(this.cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.1)
                    .build()
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)
        setContent {
            val context = LocalContext.current
            val prefsStore = remember(context) { AppPreferencesStore.getInstance(context) }
            val prefsSnapshot by prefsStore.state.collectAsState()
            val tokenManager = remember(context) { TokenManager.getInstance(context) }
            val authSnapshot by tokenManager.authState.collectAsState()

            val window = (context as? ComponentActivity)?.window
            LaunchedEffect(prefsSnapshot.hideStatusBar, prefsSnapshot.hideNavigationBar, window) {
                isStatusBarHiddenCached = prefsSnapshot.hideStatusBar
                isNavBarHiddenCached = prefsSnapshot.hideNavigationBar
                applySystemBars()
            }

            AaxionMobTheme(
                accentTheme = prefsSnapshot.accentTheme,
                iconPackTheme = prefsSnapshot.iconPackTheme
            ) {
                val rootServerHandler = remember(context) { ServerHandler.getInstance(context) }
                CompositionLocalProvider(
                    LocalServerHandler provides rootServerHandler,
                    LocalAppPreferences provides prefsStore,
                    LocalTokenManager provides tokenManager,
                    LocalAuthState provides authSnapshot
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AaxionBg)
                    ) {
                        val sharedUris by sharedUrisState
                        val sharedMusicUrl by sharedMusicUrlState
                        AppNavigation(
                            sharedUris = sharedUris,
                            onClearSharedUris = { sharedUrisState.value = null }
                        )
                        SharedMusicDownloadOverlay(
                            sharedUrl = sharedMusicUrl,
                            serverHandler = rootServerHandler,
                            tokenManager = tokenManager,
                            authSnapshot = authSnapshot,
                            onDismiss = { sharedMusicUrlState.value = null }
                        )
                        com.codershubinc.aaxion_mob.ui.designsystem.AaxionToastHost()

                        // Global Built-in LibVLC Video Player Overlay (supports Android PiP)
                        val vlcManager = remember(context) { com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(context) }
                        val inAppVideoReq by vlcManager.inAppPlayerRequest.collectAsState()
                        val inAppPipState by vlcManager.inAppPipState.collectAsState()
                        val isInPipMode by isInPipModeState
                        val pipSupported = remember(context) {
                            com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PipHelper.isPipSupported(context)
                        }

                        LaunchedEffect(inAppVideoReq, inAppPipState.isPlaying, inAppPipState.videoWidth, inAppPipState.videoHeight) {
                            if (!pipSupported) return@LaunchedEffect
                            if (inAppVideoReq != null) {
                                val params = com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PipHelper.buildPipParams(
                                    context = this@MainActivity,
                                    isPlaying = inAppPipState.isPlaying,
                                    videoWidth = inAppPipState.videoWidth,
                                    videoHeight = inAppPipState.videoHeight,
                                    sourceRectHint = lastVideoSourceRect,
                                    autoEnterEnabled = true
                                )
                                try {
                                    setPictureInPictureParams(params)
                                } catch (_: Exception) {
                                }
                            } else {
                                com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.PipHelper.buildDisabledAutoEnterParams()?.let { params ->
                                    try {
                                        setPictureInPictureParams(params)
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                        }

                        inAppVideoReq?.let { req ->
                            FullScreenVideoPlayer(
                                file = req.file,
                                streamUrl = req.streamUrl,
                                token = req.token,
                                serverUri = req.serverUri,
                                artworkUrl = req.artworkUrl,
                                initialResumePositionMs = req.initialPositionMs,
                                isInPictureInPictureMode = isInPipMode,
                                onEnterPip = if (pipSupported) {
                                    { enterAaxionPipMode() }
                                } else null,
                                onVideoBoundsChanged = { rect ->
                                    lastVideoSourceRect = rect
                                },
                                onDismiss = { vlcManager.dismissInAppPlayer() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val isVideoActive = com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
            .getInstance(applicationContext).inAppPlayerRequest.value != null
        if (hasFocus && !isInPictureInPictureMode && !isVideoActive) {
            applySystemBars()
        }
    }

    private fun applySystemBars() {
        com.codershubinc.aaxion_mob.ui.designsystem.applyConfiguredSystemBars(
            window = window,
            hideStatusBar = isStatusBarHiddenCached,
            hideNavBar = isNavBarHiddenCached
        )
    }

    private fun publishAddMusicShareShortcut() {
        runCatching {
            val shortcut = androidx.core.content.pm.ShortcutInfoCompat.Builder(
                applicationContext,
                "aaxion_share_add_music"
            )
                .setShortLabel("Add / Download Music")
                .setLongLabel("Aaxion: Add / Download Music")
                .setIcon(
                    androidx.core.graphics.drawable.IconCompat.createWithResource(
                        applicationContext,
                        R.mipmap.ic_share_add_music
                    )
                )
                .setIntent(
                    android.content.Intent(
                        applicationContext,
                        com.codershubinc.aaxion_mob.feature.music.ShareAddMusicActivity::class.java
                    ).setAction(android.content.Intent.ACTION_SEND)
                )
                .setCategories(setOf("com.codershubinc.aaxion_mob.category.ADD_MUSIC_SHARE"))
                .setLongLived(true)
                .build()
            androidx.core.content.pm.ShortcutManagerCompat.pushDynamicShortcut(applicationContext, shortcut)
        }
    }

    override fun onResume() {
        super.onResume()
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext).onActivityResumed()
    }

    override fun onStop() {
        super.onStop()
        com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(applicationContext).flushStatsNow()
        com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager.getInstance(applicationContext)
            .pushPlaybackProgressThrottled(force = true)
    }

    override fun onDestroy() {
        super.onDestroy()
        com.codershubinc.aaxion_mob.core.media.VlcPlayerManager.getInstance(applicationContext).setLauncher(null)
        if (!isChangingConfigurations) {
            val musicHandler = com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(applicationContext)
            if (!musicHandler.hasActiveBackgroundSession()) {
                ServerHandler.getInstance(applicationContext).stop()
                musicHandler.release()
            }
            com.codershubinc.aaxion_mob.core.media.MediaPlayerManager.getInstance(applicationContext).release()
        }
    }
}

@Composable
private fun SharedMusicDownloadOverlay(
    sharedUrl: String?,
    serverHandler: ServerHandler,
    tokenManager: TokenManager,
    authSnapshot: com.codershubinc.aaxion_mob.core.data.AuthSnapshot,
    onDismiss: () -> Unit
) {
    val url = sharedUrl?.takeIf { it.isNotBlank() } ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val musicRepo = remember { com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository.getInstance() }
    val musicState by musicRepo.snapshot.collectAsState()
    val serverState by serverHandler.state.collectAsState()
    val activeServerUri = serverState.activeServerUri
    val activeToken = authSnapshot.accessToken.orEmpty()
    var autoTriggeredUrl by remember(url) { mutableStateOf<String?>(null) }

    val triggerAdd: (String) -> Unit = { targetUrl ->
        musicRepo.addTrackFromUriAsync(
            baseUrl = activeServerUri,
            token = activeToken,
            uri = targetUrl,
            tokenManager = tokenManager,
            context = context
        ) { success, message ->
            scope.launch {
                if (success) {
                    com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.success(message)
                    onDismiss()
                } else {
                    com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.error(message)
                }
            }
        }
    }

    LaunchedEffect(url, authSnapshot.isInitialized, authSnapshot.isLoggedIn, activeServerUri, activeToken) {
        if (!authSnapshot.isInitialized) return@LaunchedEffect
        if (authSnapshot.isLoggedIn && activeServerUri.isNotBlank() && activeToken.isNotBlank() && autoTriggeredUrl != url) {
            autoTriggeredUrl = url
            triggerAdd(url)
        }
    }

    val statusMsg = when {
        !authSnapshot.isInitialized || (authSnapshot.isLoggedIn && activeServerUri.isBlank()) ->
            "Connecting to Aaxion server..."
        !authSnapshot.isLoggedIn ->
            "Sign in to Aaxion to download this track."
        else -> musicState.addStatusMessage
    }

    com.codershubinc.aaxion_mob.feature.music.modals.AddMusicDialog(
        isAdding = musicState.isAddingTrack,
        statusMessage = statusMsg,
        initialUrl = url,
        onDismiss = onDismiss,
        onAdd = { enteredUrl ->
            if (!authSnapshot.isLoggedIn || activeServerUri.isBlank() || activeToken.isBlank()) {
                com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast.warning(
                    "Connect and sign in to your Aaxion server first."
                )
            } else {
                triggerAdd(enteredUrl)
            }
        }
    )
}

@Composable
fun AppNavigation(
    sharedUris: List<android.net.Uri>? = null,
    onClearSharedUris: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val tokenManager = remember { TokenManager.getInstance(context) }
    val serverHandler = remember { ServerHandler.getInstance(context) }
    val fileViewModel: FileViewModel = viewModel()

    val initialSnapshot = remember { serverHandler.state.value }
    val prioritizedServerUris by remember(serverHandler) {
        serverHandler.state.map { it.prioritizedUris }.distinctUntilChanged()
    }.collectAsState(initial = initialSnapshot.prioritizedUris)
    val savedTunnelUri by remember(serverHandler) {
        serverHandler.state.map { it.tunnelUri.ifBlank { null } }.distinctUntilChanged()
    }.collectAsState(initial = initialSnapshot.tunnelUri.ifBlank { null })
    val discoveredServerUris by remember(serverHandler) {
        serverHandler.state.map { it.discoveredLanUris }.distinctUntilChanged()
    }.collectAsState(initial = initialSnapshot.discoveredLanUris)
    val activeServerUri by remember(serverHandler) {
        serverHandler.state.map { it.activeServerUri }.distinctUntilChanged()
    }.collectAsState(initial = initialSnapshot.activeServerUri)

    // Load initial tokens and ensure periodic token refresh always targets the live ServerHandler URI
    LaunchedEffect(Unit) {
        tokenManager.loadInitialTokens()
        serverHandler.start(scope)
    }

    LaunchedEffect(activeServerUri) {
        if (activeServerUri.isNotBlank()) {
            tokenManager.startPeriodicRefresh(scope) { ServerHandler.getServerUri(context) }
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                tokenManager.refreshUserProfile(activeServerUri)
            }
        }
    }

    val isTokenManagerInitialized by tokenManager.isInitialized.collectAsState()
    val activeMasterToken by tokenManager.masterTokenState.collectAsState()
    val activeAccessToken by tokenManager.accessTokenState.collectAsState()

    // Seamless AMOLED boot state: Don't render until tokens are checked from disk
    if (!isTokenManagerInitialized) {
        AaxionSplashScreen()
        return
    }

    val isLoggedIn = !activeAccessToken.isNullOrBlank() && !activeMasterToken.isNullOrBlank()
    val startDestination = if (isLoggedIn) "drive" else "login"

    LaunchedEffect(isLoggedIn) {
        val syncManager = com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager.getInstance(context)
        if (!isLoggedIn) {
            syncManager.wsClient.disconnect()
            com.codershubinc.aaxion_mob.feature.music.player.MusicPlaybackService.stopAndClear(
                context,
                onlyIfLoggedOut = true
            )
            com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository.getInstance().clear()
        } else {
            syncManager.scheduleStartupOrLoginSync(forceProbe = false)
            com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler.getInstance(context)
                .restoreLastPlayedNotificationIfIdle()
        }
    }

    val safePopBackStack: () -> Unit = {
        if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
            navController.popBackStack()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier
            .fillMaxSize()
            .background(AaxionBg),
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            )
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                targetOffset = { it / 4 },
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            )
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                initialOffset = { it / 4 },
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            )
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(160, easing = FastOutSlowInEasing)
            )
        }
    ) {
        composable("login") {
            LoginScreen(
                serverUri = activeServerUri,
                onLoginSuccess = {
                    navController.navigate("drive") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }

        composable("drive") {
            AaxionDriveScreen(
                serverUri = activeServerUri,
                tunnelUri = savedTunnelUri,
                token = activeAccessToken ?: "",
                viewModel = fileViewModel,
                prioritizedServerUris = prioritizedServerUris,
                discoveredUris = discoveredServerUris.toList(),
                onLogout = {
                    scope.launch {
                        tokenManager.clearSession()
                        navController.navigate("login") {
                            popUpTo("drive") { inclusive = true }
                        }
                    }
                },
                onNavigateToConnectionManager = {
                    if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate("connection_manager") {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        // Backward-compatibility aliases
        composable("me") {
            AaxionDriveScreen(
                serverUri = activeServerUri,
                tunnelUri = savedTunnelUri,
                token = activeAccessToken ?: "",
                viewModel = fileViewModel,
                prioritizedServerUris = prioritizedServerUris,
                discoveredUris = discoveredServerUris.toList(),
                onLogout = {
                    scope.launch {
                        tokenManager.clearSession()
                        navController.navigate("login") {
                            popUpTo("me") { inclusive = true }
                        }
                    }
                },
                onNavigateToConnectionManager = {
                    if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate("connection_manager") {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable("explorer") {
            AaxionDriveScreen(
                serverUri = activeServerUri,
                tunnelUri = savedTunnelUri,
                token = activeAccessToken ?: "",
                viewModel = fileViewModel,
                prioritizedServerUris = prioritizedServerUris,
                discoveredUris = discoveredServerUris.toList(),
                onLogout = {
                    scope.launch {
                        tokenManager.clearSession()
                        navController.navigate("login") {
                            popUpTo("explorer") { inclusive = true }
                        }
                    }
                },
                onNavigateToConnectionManager = {
                    if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate("connection_manager") {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable("settings") {
            SettingsScreen(
                serverUri = activeServerUri,
                token = activeAccessToken ?: "",
                onBackClick = safePopBackStack,
                onLogout = {
                    scope.launch {
                        tokenManager.clearSession()
                        navController.navigate("login") {
                            popUpTo("drive") { inclusive = true }
                        }
                    }
                },
                onNavigateToConnectionManager = {
                    if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate("connection_manager") {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenAccount = {
                    if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                        navController.navigate("account") {
                            launchSingleTop = true
                        }
                    }
                },
                wrapWithBackground = true
            )
        }

        composable("account") {
            com.codershubinc.aaxion_mob.feature.account.AccountScreen(
                serverUri = activeServerUri,
                token = activeAccessToken ?: "",
                onBackClick = safePopBackStack,
                wrapWithBackground = true
            )
        }

        composable("connection_manager") {
            ConnectionManagerScreen(
                discoveredUris = discoveredServerUris,
                currentActiveUri = activeServerUri,
                initialPrioritizedUris = prioritizedServerUris,
                initialTunnelUri = savedTunnelUri,
                onBackClick = safePopBackStack,
                onRefresh = {
                    serverHandler.refreshDiscoveryAndRoutes()
                },
                onReauthenticate = {
                    scope.launch {
                        tokenManager.clearSession()
                        navController.navigate("login") {
                            popUpTo("drive") { inclusive = true }
                        }
                    }
                }
            )
        }
    }

    sharedUris?.let { uris ->
        if (uris.isNotEmpty() && isLoggedIn) {
            com.codershubinc.aaxion_mob.feature.drive.modals.ShareUploadDialog(
                sharedUris = uris,
                serverUri = activeServerUri,
                token = activeAccessToken ?: "",
                initialTargetDir = fileViewModel.currentPath,
                onDismiss = onClearSharedUris
            )
        }
    }
}

@Composable
fun AaxionSplashScreen() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val accentColor = LocalAccentColor.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(20.dp))
                    .background(accentColor.copy(alpha = 0.12f * alpha))
                    .border(
                        width = 1.5.dp,
                        color = accentColor.copy(alpha = 0.6f * alpha),
                        shape = RoundedCornerShape(20.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_logo),
                    contentDescription = "Aaxion",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "AAXION",
                color = Color.White.copy(alpha = alpha),
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp
            )
        }
    }
}

