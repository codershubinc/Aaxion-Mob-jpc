package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc

import android.graphics.Rect
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToastHost
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components.*
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.BrightnessHelper
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.DragMode
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.GestureRegion
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.VideoGestureHelper
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import org.videolan.libvlc.util.VLCVideoLayout
import kotlin.math.roundToInt

/**
 * Full-screen in-app VLC Video Player supporting all formats (MKV, MP4, AVI, WebM, etc.),
 * multi-track audio switching, embedded/external subtitles (ASS/SRT), speed control,
 * touch gestures (brightness, volume, seeking), persistent playback progress, and Android PiP.
 */
@Composable
fun FullScreenVideoPlayer(
    file: FileItem,
    streamUrl: String,
    token: String? = null,
    serverUri: String? = null,
    artworkUrl: String? = null,
    initialResumePositionMs: Long = 0L,
    isInPictureInPictureMode: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    onVideoBoundsChanged: ((Rect) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val stateManager = remember(file.rawPath, streamUrl) {
        VlcPlayerStateManager(
            context = context,
            file = file,
            streamUrl = streamUrl,
            token = token,
            serverUri = serverUri,
            initialArtworkUrl = artworkUrl,
            initialResumePositionMs = initialResumePositionMs
        )
    }

    val view = LocalView.current
    val activity = remember(context) { BrightnessHelper.findActivity(context) }
    val latestInPip by rememberUpdatedState(isInPictureInPictureMode)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, stateManager, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    val inPip = activity?.isInPictureInPictureMode == true || latestInPip
                    if (!inPip) {
                        stateManager.pause()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    // Always pause when stopped (user dismissed PiP window or left app without PiP)
                    stateManager.pause()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stateManager.release()
        }
    }

    val handleExit: () -> Unit = {
        stateManager.pause()
        onDismiss()
    }

    val state by stateManager.uiState.collectAsState()
    val gestureState by stateManager.gestureState.collectAsState()

    var showEpisodesSheet by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    var activeDragMode by remember { mutableStateOf(DragMode.NONE) }
    var totalDragDeltaX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isInPictureInPictureMode) {
        if (isInPictureInPictureMode) {
            showEpisodesSheet = false
            showSpeedDialog = false
            activeDragMode = DragMode.NONE
            totalDragDeltaX = 0f
        }
    }

    // Keep screen on and sync system bars (status/notification + navigation bars) with controls visibility
    DisposableEffect(view, activity) {
        val actWindow = activity?.window
        if (actWindow != null) {
            val insets = WindowCompat.getInsetsController(actWindow, actWindow.decorView)
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            actWindow.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        onDispose {
            if (actWindow != null) {
                com.codershubinc.aaxion_mob.ui.designsystem.applyConfiguredSystemBars(
                    window = actWindow,
                    hideStatusBar = com.codershubinc.aaxion_mob.MainActivity.isStatusBarHiddenCached,
                    hideNavBar = com.codershubinc.aaxion_mob.MainActivity.isNavBarHiddenCached
                )
                actWindow.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    LaunchedEffect(state.areControlsVisible, state.isLocked, isInPictureInPictureMode, activity) {
        if (isInPictureInPictureMode) return@LaunchedEffect
        val actWindow = activity?.window ?: return@LaunchedEffect
        val showSystemBars = state.areControlsVisible && !state.isLocked
        val insets = WindowCompat.getInsetsController(actWindow, actWindow.decorView)
        if (showSystemBars) {
            insets.show(WindowInsetsCompat.Type.systemBars())
        } else {
            insets.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(enabled = !isInPictureInPictureMode) {
        when {
            state.isLocked -> stateManager.setLocked(false)
            showEpisodesSheet -> showEpisodesSheet = false
            showSpeedDialog -> showSpeedDialog = false
            else -> handleExit()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewportSize = it }
            .onGloballyPositioned { coords ->
                if (!isInPictureInPictureMode && onVideoBoundsChanged != null) {
                    val b = coords.boundsInWindow()
                    onVideoBoundsChanged(
                        Rect(
                            b.left.roundToInt(),
                            b.top.roundToInt(),
                            b.right.roundToInt(),
                            b.bottom.roundToInt()
                        )
                    )
                }
            }
            .pointerInput(viewportSize, isInPictureInPictureMode) {
                if (isInPictureInPictureMode) return@pointerInput
                detectTapGestures(
                    onTap = {
                        stateManager.toggleControls()
                    },
                    onDoubleTap = { offset ->
                        val skipDelta = VideoGestureHelper.resolveDoubleTapSkip(offset.x, viewportSize.width.toFloat())
                        if (skipDelta != 0L) {
                            stateManager.onDoubleTapSkip(skipDelta)
                        } else {
                            stateManager.togglePlayPause()
                        }
                    }
                )
            }
            .pointerInput(viewportSize, state.isLocked, isInPictureInPictureMode) {
                if (state.isLocked || isInPictureInPictureMode) return@pointerInput

                detectDragGestures(
                    onDragStart = { offset ->
                        totalDragDeltaX = 0f
                        val region = VideoGestureHelper.resolveRegion(offset.x, viewportSize.width.toFloat())
                        activeDragMode = when (region) {
                            GestureRegion.LEFT_BRIGHTNESS -> DragMode.BRIGHTNESS
                            GestureRegion.RIGHT_VOLUME -> {
                                stateManager.onVolumeGestureStart()
                                DragMode.VOLUME
                            }
                            GestureRegion.CENTER_SEEK -> DragMode.SEEK
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        when (activeDragMode) {
                            DragMode.BRIGHTNESS -> {
                                // Vertical drag: upward is positive brightness delta
                                val deltaFraction = -dragAmount.y / (viewportSize.height.toFloat().coerceAtLeast(1f) * 0.75f)
                                stateManager.onBrightnessGesture(deltaFraction)
                            }
                            DragMode.VOLUME -> {
                                // Vertical drag: upward is positive volume delta
                                val deltaFraction = -dragAmount.y / (viewportSize.height.toFloat().coerceAtLeast(1f) * 0.75f)
                                stateManager.onVolumeGesture(deltaFraction)
                            }
                            DragMode.SEEK -> {
                                // Horizontal drag
                                totalDragDeltaX += dragAmount.x
                                val deltaMs = VideoGestureHelper.calculateSeekDelta(
                                    dragDeltaX = totalDragDeltaX,
                                    totalWidth = viewportSize.width.toFloat(),
                                    durationMs = state.durationMs
                                )
                                stateManager.onSeekGesture(deltaMs)
                            }
                            DragMode.NONE -> {}
                        }
                    },
                    onDragEnd = {
                        if (activeDragMode == DragMode.SEEK) {
                            stateManager.commitSeekGesture()
                        }
                        activeDragMode = DragMode.NONE
                        totalDragDeltaX = 0f
                    },
                    onDragCancel = {
                        activeDragMode = DragMode.NONE
                        totalDragDeltaX = 0f
                    }
                )
            }
    ) {
        // 1. VLC Surface / Video Layout
        AndroidView(
            factory = { ctx ->
                val frameLayout = FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val videoLayout = VLCVideoLayout(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                frameLayout.addView(videoLayout)
                stateManager.attachVideoLayout(videoLayout)
                frameLayout
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Gesture Overlays (hidden during PiP except compact buffering indicator)
        if (!isInPictureInPictureMode) {
            VideoGestureOverlay(
                gestureState = gestureState,
                isBuffering = state.isBuffering,
                errorMessage = state.errorMessage,
                isRecoveringConnection = state.isRecoveringConnection,
                onRetry = { stateManager.retryPlayback() },
                accentColor = accentColor
            )
        } else if (state.isBuffering && state.errorMessage == null) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
            )
        }

        // 3. Locked indicator floating pill when screen is locked
        if (!isInPictureInPictureMode && state.isLocked && state.areControlsVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp)
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(accentColor, accentColor.copy(alpha = 0.85f))
                        )
                    )
                    .border(1.dp, GlassBrushes.specularBorder(Color.White.copy(alpha = 0.40f)), CircleShape)
                    .clickable(onClick = { stateManager.setLocked(false) }),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Unlock screen controls",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // 4. Interactive HUD Overlays (TopBar & BottomControls)
        AnimatedVisibility(
            visible = !isInPictureInPictureMode && state.areControlsVisible && !state.isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                VideoTopBar(
                    state = state,
                    onBackClick = handleExit,
                    onCycleAspectRatio = { stateManager.cycleAspectRatio() },
                    onOpenSpeedClick = { showSpeedDialog = true },
                    onOpenEpisodesClick = { showEpisodesSheet = true },
                    onScrobbleClick = { status -> stateManager.scrobbleToWatchLibrary(isManual = true, status = status) },
                    onToggleNeverAdd = { neverAdd -> stateManager.toggleNeverAddToWatchLibrary(neverAdd) },
                    onPopupActiveChanged = { active -> stateManager.setPopupActive(active) },
                    onSelectAudio = { trackId -> stateManager.selectAudioTrack(trackId) },
                    onSelectSubtitle = { trackId -> stateManager.selectSubtitleTrack(trackId) },
                    onAdjustAudioDelay = { deltaUs -> stateManager.adjustAudioDelay(deltaUs) },
                    onAdjustSubtitleDelay = { deltaUs -> stateManager.adjustSubtitleDelay(deltaUs) },
                    onEnterPip = onEnterPip,
                    accentColor = accentColor,
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                // Bottom Controls
                VideoBottomControls(
                    state = state,
                    onTogglePlayPause = { stateManager.togglePlayPause() },
                    onSeekTo = { pos -> stateManager.seekTo(pos) },
                    onSeekDelta = { delta -> stateManager.seekDelta(delta) },
                    onToggleLock = { stateManager.setLocked(true) },
                    onPreviousEpisode = { stateManager.playPreviousEpisode() },
                    onNextEpisode = { stateManager.playNextEpisode() },
                    onOpenEpisodes = { showEpisodesSheet = true },
                    accentColor = accentColor,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // 5. Episode List Drawer / Sheet
        AnimatedVisibility(
            visible = !isInPictureInPictureMode && showEpisodesSheet,
            enter = fadeIn() + slideInHorizontally { it / 2 },
            exit = fadeOut() + slideOutHorizontally { it / 2 }
        ) {
            EpisodeListSheet(
                episodes = state.episodes,
                directoryName = state.directoryName,
                isSeriesContext = state.isSeriesContext,
                isLoading = state.isLoadingEpisodes,
                onSelectEpisode = { newEpisode ->
                    stateManager.switchEpisode(newEpisode)
                },
                onDismiss = { showEpisodesSheet = false },
                accentColor = accentColor
            )
        }

        // 6. Playback Speed Selector Modal
        if (!isInPictureInPictureMode && showSpeedDialog) {
            PlaybackSpeedDialog(
                currentSpeed = state.playbackSpeed,
                onSelectSpeed = { speed -> stateManager.setPlaybackSpeed(speed) },
                onDismiss = { showSpeedDialog = false },
                accentColor = accentColor
            )
        }

        // 7. Auto-Play Next Episode ("Up Next") Floating Overlay
        val nextEp = state.nextEpisode
        AnimatedVisibility(
            visible = !isInPictureInPictureMode && state.showUpNextOverlay && nextEp != null && !showEpisodesSheet && !state.isLocked,
            enter = fadeIn() + slideInHorizontally { it / 2 },
            exit = fadeOut() + slideOutHorizontally { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(
                    end = 16.dp,
                    bottom = if (state.areControlsVisible) 96.dp else 20.dp
                )
        ) {
            if (nextEp != null) {
                UpNextOverlay(
                    nextEpisode = nextEp,
                    countdownSeconds = state.upNextCountdownSeconds,
                    accentColor = accentColor,
                    onPlayNow = { stateManager.playNextEpisode() },
                    onDismiss = { stateManager.dismissUpNext() }
                )
            }
        }

        // 8. In-Player Toast Host
        if (!isInPictureInPictureMode) {
            AaxionToastHost()
        }
    }
}
