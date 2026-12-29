package com.codershubinc.aaxion_mob.feature.music.immersive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicSubtitlesRepository
import com.codershubinc.aaxion_mob.core.media.stats.NowPlayingStateDto
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.media.stats.SyncedAudioQueueDto
import com.codershubinc.aaxion_mob.core.model.buildSymmetricWaveformProfile
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.model.parseEditorialMusicTitle
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.music.ArtworkColorExtractor
import com.codershubinc.aaxion_mob.feature.music.ArtworkPaletteColors
import com.codershubinc.aaxion_mob.feature.music.player.MusicQueueEntry
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Full-screen AMOLED Remote Player Viewer reusing the Immersive Audio stage components
 * ([OrbitalVinylArtwork], [EditorialTrackTypographyStack], [VerticalTechnicalSpecRail],
 * [PlayingQueuePanel], 2-point ambient aura, and drag-safe symmetric waveform scrubber)
 * to monitor and control playback on another connected Aaxion device over WebSocket frames.
 */
@Composable
fun RemoteImmersiveViewerDialog(
    initialState: NowPlayingStateDto,
    resolveArtworkUrl: (NowPlayingStateDto) -> String?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        SyncDialogWindow()
        BackHandler(onBack = onDismiss)

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val uiAccent = LocalAccentColor.current
        val syncManager = remember(context) { StatsSyncManager.getInstance(context) }
        val syncStatus by syncManager.syncStatus.collectAsState()
        val token by remember(context) {
            TokenManager.getInstance(context).accessTokenState
        }.collectAsState()
        val subtitlesRepository = remember { MusicSubtitlesRepository.getInstance() }
        val subsState by subtitlesRepository.uiState.collectAsState()
        var showLyrics by rememberSaveable { mutableStateOf(true) }
        var showQueue by rememberSaveable { mutableStateOf(false) }
        var queueSearchQuery by rememberSaveable { mutableStateOf("") }
        var isRemoteShuffle by rememberSaveable { mutableStateOf(false) }
        var isRemoteLooping by rememberSaveable { mutableStateOf(false) }
        var selectedDeviceId by rememberSaveable { mutableStateOf(initialState.deviceId) }
        var remoteQueue by remember { mutableStateOf<SyncedAudioQueueDto?>(null) }
        var isLoadingQueue by remember { mutableStateOf(false) }

        val liveRemote = remember(syncStatus.deviceStates, syncStatus.activeNowPlaying, selectedDeviceId, initialState) {
            syncStatus.deviceStates.firstOrNull { it.deviceId == selectedDeviceId }
                ?: syncStatus.activeNowPlaying?.takeIf { it.deviceId == selectedDeviceId }
                ?: syncStatus.deviceStates.firstOrNull { it.playbackStatus.equals("Playing", ignoreCase = true) }
                ?: syncStatus.activeNowPlaying
                ?: initialState
        }

        val isPlaying = liveRemote.playbackStatus.equals("Playing", ignoreCase = true)
        var interpolatedPosMs by remember(liveRemote.sessionId, liveRemote.positionMs, isPlaying) {
            mutableLongStateOf(liveRemote.positionMs)
        }
        LaunchedEffect(liveRemote.sessionId, liveRemote.positionMs, liveRemote.updatedAtMs, isPlaying) {
            interpolatedPosMs = liveRemote.positionMs
            if (!isPlaying) return@LaunchedEffect
            val anchorWall = System.currentTimeMillis()
            while (isActive) {
                delay(500L)
                val elapsed = (System.currentTimeMillis() - anchorWall).coerceAtLeast(0L)
                val next = liveRemote.positionMs + elapsed
                interpolatedPosMs = if (liveRemote.durationMs > 0L) next.coerceAtMost(liveRemote.durationMs) else next
            }
        }

        val libraryTrack = remember(liveRemote.trackId, liveRemote.title) {
            val repo = MusicLibraryRepository.getInstance()
            liveRemote.trackId.takeIf { it > 0L }?.let { repo.findTrackById(it) }
                ?: repo.snapshot.value.tracks.firstOrNull {
                    cleanMusicTitle(it.title).equals(cleanMusicTitle(liveRemote.title), ignoreCase = true)
                }
        }
        val triggerRemoteLyricsFetch: (Boolean, Boolean) -> Unit = { tryAuto, force ->
            val targetId = libraryTrack?.id ?: liveRemote.trackId.takeIf { it > 0L }
            if (targetId != null || !libraryTrack?.ytUri.isNullOrBlank()) {
                scope.launch {
                    subtitlesRepository.loadSubtitles(
                        context = context,
                        trackId = targetId,
                        subsPath = libraryTrack?.subsPath.orEmpty(),
                        ytUri = libraryTrack?.ytUri.orEmpty(),
                        rawPath = libraryTrack?.filePath.orEmpty(),
                        tryAutoCaptions = tryAuto,
                        forceRefresh = force
                    )
                }
            }
        }
        LaunchedEffect(showLyrics, libraryTrack?.id, liveRemote.trackId, liveRemote.title) {
            if (showLyrics) {
                triggerRemoteLyricsFetch(false, false)
            }
        }

        val artworkUrl = remember(liveRemote.songKey, liveRemote.trackId, liveRemote.title) {
            resolveArtworkUrl(liveRemote)
        }
        val defaultPalette = remember {
            ArtworkPaletteColors(primary = AccentEmerald, secondary = AccentViolet)
        }
        var palette by remember(artworkUrl) {
            mutableStateOf(
                ArtworkColorExtractor.getCachedPalette(artworkUrl) ?: defaultPalette
            )
        }

        val editorial = remember(liveRemote.title, liveRemote.artists, liveRemote.album) {
            parseEditorialMusicTitle(
                rawTitle = liveRemote.title,
                artist = liveRemote.artists.joinToString(", "),
                album = liveRemote.album
            )
        }
        val deviceBadgeLabel = liveRemote.deviceName
            .ifBlank { liveRemote.platform.ifBlank { "Remote Device" } }
        val specLabel = buildString {
            append("REMOTE • ")
            append(liveRemote.platform.uppercase().ifBlank { "DEVICE" })
            if (liveRemote.sourceApp.isNotBlank()) {
                append(" • ")
                append(liveRemote.sourceApp.uppercase().take(18))
            }
        }

        val density = LocalDensity.current
        val dismissThresholdPx = remember(density) { with(density) { 96.dp.toPx() } }
        var dismissDragOffsetY by remember { mutableFloatStateOf(0f) }
        var isDismissDragging by remember { mutableStateOf(false) }
        val snappedOffsetY by animateFloatAsState(
            targetValue = if (isDismissDragging) dismissDragOffsetY else 0f,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "remote_immersive_drag_y"
        )
        val effectiveOffsetY = if (isDismissDragging) dismissDragOffsetY else snappedOffsetY

        val portraitScrollState = rememberScrollState()
        LaunchedEffect(portraitScrollState.isScrollInProgress) {
            if (!portraitScrollState.isScrollInProgress && isDismissDragging) {
                val shouldDismiss = dismissDragOffsetY >= dismissThresholdPx
                isDismissDragging = false
                dismissDragOffsetY = 0f
                if (shouldDismiss) onDismiss()
            }
        }
        val portraitPullDownConnection = remember(dismissThresholdPx, portraitScrollState) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (dismissDragOffsetY > 0f && available.y < 0f && source == NestedScrollSource.UserInput) {
                        isDismissDragging = true
                        val next = (dismissDragOffsetY + available.y).coerceAtLeast(0f)
                        val consumedY = next - dismissDragOffsetY
                        dismissDragOffsetY = next
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (source == NestedScrollSource.UserInput && available.y > 0f && portraitScrollState.value == 0) {
                        isDismissDragging = true
                        dismissDragOffsetY = (dismissDragOffsetY + available.y).coerceAtLeast(0f)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val pulled = dismissDragOffsetY
                    val shouldDismiss = pulled >= dismissThresholdPx || (pulled > 28f && available.y > 850f)
                    isDismissDragging = false
                    dismissDragOffsetY = 0f
                    if (shouldDismiss) {
                        onDismiss()
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        val queueRevision = syncStatus.remoteQueuePrompt?.revision ?: 0L
        LaunchedEffect(showQueue, liveRemote.deviceId, queueRevision) {
            if (!showQueue && remoteQueue != null && queueRevision <= (remoteQueue?.revision ?: 0L)) {
                return@LaunchedEffect
            }
            val base = ServerHandler.getServerUri(context)
            val accessToken = token.orEmpty()
            if (base.isBlank() || accessToken.isBlank()) return@LaunchedEffect

            isLoadingQueue = true
            val knownRev = if (showQueue && remoteQueue == null) 0L else (remoteQueue?.revision ?: 0L)
            val resp = runCatching {
                Fetcher.getInstance().getService(base).getPlaybackQueue(
                    sinceRevision = knownRev,
                    token = "Bearer $accessToken"
                )
            }.getOrNull()
            if (resp?.isSuccessful == true) {
                val body = resp.body()
                if (body != null && !body.unchanged && body.queue != null) {
                    remoteQueue = body.queue
                    isRemoteShuffle = body.queue.isShuffled
                }
            }
            isLoadingQueue = false
        }

        val serverBase = remember(context, liveRemote.deviceId, showQueue) {
            ServerHandler.getServerUri(context)
        }
        val queueEntries = remember(remoteQueue?.items, serverBase, token) {
            val accessToken = token.orEmpty()
            remoteQueue?.items.orEmpty().mapIndexed { idx, item ->
                val resolvedThumb = if (item.imagePath.isNotBlank() && serverBase.isNotBlank()) {
                    AaxionUrlBuilder.buildMusicArtworkUrl(serverBase, item.imagePath, accessToken)
                } else null
                MusicQueueEntry(
                    id = item.id,
                    index = idx,
                    title = item.title,
                    artist = item.artist,
                    album = item.album,
                    durationMs = item.durationMs,
                    codec = "",
                    rawPath = item.rawPath,
                    artworkUrl = resolvedThumb
                )
            }
        }
        val displayQueueCount = remoteQueue?.items?.size
            ?: syncStatus.remoteQueuePrompt?.itemCount
            ?: 0
        val activeQueueIndex = (remoteQueue?.currentIndex ?: -1).let { idx ->
            if (idx in queueEntries.indices) idx else {
                queueEntries.indexOfFirst { entry ->
                    cleanMusicTitle(entry.title).equals(cleanMusicTitle(liveRemote.title), ignoreCase = true)
                }
            }
        }

        val sendCommand: (String, Long) -> Unit = { action, posMs ->
            syncManager.wsClient.sendRemoteCommand(
                targetDeviceId = liveRemote.deviceId,
                action = action,
                positionMs = posMs
            )
        }

        val onSelectQueueIndex: (Int) -> Unit = { idx ->
            remoteQueue = remoteQueue?.copy(currentIndex = idx)
            syncManager.wsClient.sendQueueAction(
                action = "queue_jump",
                payload = JSONObject().put("index", idx),
                targetDeviceId = liveRemote.deviceId
            )
        }
        val onPlayQueueNext: (Int) -> Unit = { targetIdx ->
            val currentItems = remoteQueue?.items.orEmpty().toMutableList()
            val cur = activeQueueIndex.coerceAtLeast(0)
            if (targetIdx in currentItems.indices) {
                val dest = (if (targetIdx > cur) cur + 1 else cur).coerceIn(0, (currentItems.size - 1).coerceAtLeast(0))
                val moved = currentItems.removeAt(targetIdx)
                currentItems.add(dest, moved)
                remoteQueue = remoteQueue?.copy(items = currentItems)
                syncManager.wsClient.sendQueueAction(
                    action = "queue_move",
                    payload = JSONObject()
                        .put("fromIndex", targetIdx)
                        .put("toIndex", dest),
                    targetDeviceId = liveRemote.deviceId
                )
            }
        }
        val onMoveQueueItem: (Int, Int) -> Unit = { fromIdx, toIdx ->
            val currentItems = remoteQueue?.items.orEmpty().toMutableList()
            if (fromIdx in currentItems.indices && toIdx in currentItems.indices && fromIdx != toIdx) {
                val moved = currentItems.removeAt(fromIdx)
                currentItems.add(toIdx, moved)
                val updatedCurrent = when (activeQueueIndex) {
                    fromIdx -> toIdx
                    in (fromIdx + 1)..toIdx -> activeQueueIndex - 1
                    in toIdx until fromIdx -> activeQueueIndex + 1
                    else -> activeQueueIndex
                }
                remoteQueue = remoteQueue?.copy(items = currentItems, currentIndex = updatedCurrent)
                syncManager.wsClient.sendQueueAction(
                    action = "queue_move",
                    payload = JSONObject()
                        .put("fromIndex", fromIdx)
                        .put("toIndex", toIdx),
                    targetDeviceId = liveRemote.deviceId
                )
            }
        }
        val onRemoveQueueItem: (Int) -> Unit = { targetIdx ->
            val currentItems = remoteQueue?.items.orEmpty().toMutableList()
            if (targetIdx in currentItems.indices) {
                currentItems.removeAt(targetIdx)
                val updatedCurrent = when {
                    currentItems.isEmpty() -> -1
                    targetIdx < activeQueueIndex -> activeQueueIndex - 1
                    targetIdx == activeQueueIndex -> activeQueueIndex.coerceAtMost(currentItems.lastIndex)
                    else -> activeQueueIndex
                }
                remoteQueue = remoteQueue?.copy(items = currentItems, currentIndex = updatedCurrent)
                syncManager.wsClient.sendQueueAction(
                    action = "queue_remove",
                    payload = JSONObject().put("index", targetIdx),
                    targetDeviceId = liveRemote.deviceId
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = effectiveOffsetY
                    val maxH = size.height.coerceAtLeast(1f)
                    alpha = (1f - (effectiveOffsetY / (maxH * 0.65f))).coerceIn(0.45f, 1f)
                }
                .background(AaxionBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val stageMaxWidth = maxWidth
            val stageMaxHeight = maxHeight
            val isTabletLandscape = stageMaxWidth >= 600.dp && stageMaxWidth > stageMaxHeight

            val auraHorizontalShift by animateFloatAsState(
                targetValue = if (isTabletLandscape && showQueue) -0.06f else 0f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                label = "remote_aura_shift"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val primary = palette.primary
                        val secondary = palette.secondary
                        val auraOne = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.42f, size.height * 0.38f),
                            radius = (size.minDimension * 0.54f).coerceAtLeast(1f)
                        )
                        val auraTwo = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.20f), secondary.copy(alpha = 0.06f), Color.Transparent),
                            center = Offset(size.width * 0.62f, size.height * 0.58f),
                            radius = (size.minDimension * 0.46f).coerceAtLeast(1f)
                        )
                        onDrawBehind {
                            translate(left = size.width * auraHorizontalShift) {
                                drawRect(brush = auraOne, blendMode = BlendMode.Screen)
                                drawRect(brush = auraTwo, blendMode = BlendMode.Screen)
                            }
                        }
                    }
            ) {
                if (isTabletLandscape) {
                    val heroArtTarget = if (showQueue) {
                        minOf(stageMaxHeight * 0.54f, 300.dp).coerceAtLeast(200.dp)
                    } else {
                        minOf(stageMaxHeight * 0.60f, 348.dp).coerceAtLeast(225.dp)
                    }
                    val animatedArtSize by animateDpAsState(
                        targetValue = heroArtTarget,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "remote_hero_art_size"
                    )
                    val heroGap by animateDpAsState(
                        targetValue = if (showQueue) 20.dp else 28.dp,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        label = "remote_hero_gap"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pointerInput(dismissThresholdPx) {
                                    detectVerticalDragGestures(
                                        onDragStart = { isDismissDragging = true },
                                        onVerticalDrag = { change, dragAmount ->
                                            if (dragAmount > 0f || dismissDragOffsetY > 0f) {
                                                dismissDragOffsetY = (dismissDragOffsetY + dragAmount).coerceAtLeast(0f)
                                                change.consume()
                                            }
                                        },
                                        onDragEnd = {
                                            val shouldDismiss = dismissDragOffsetY >= dismissThresholdPx
                                            isDismissDragging = false
                                            dismissDragOffsetY = 0f
                                            if (shouldDismiss) onDismiss()
                                        },
                                        onDragCancel = {
                                            isDismissDragging = false
                                            dismissDragOffsetY = 0f
                                        }
                                    )
                                },
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(CornerRadiusMicro))
                                    .background(Color.White.copy(alpha = 0.24f))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                RemoteDeviceSelectorPill(
                                    liveRemote = liveRemote,
                                    isPlaying = isPlaying,
                                    deviceBadgeLabel = deviceBadgeLabel,
                                    devices = syncStatus.deviceStates.ifEmpty { listOf(liveRemote) },
                                    accentColor = uiAccent,
                                    onSelectDevice = { selectedDeviceId = it }
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LyricsTopBarButton(
                                        isLyricsOpen = showLyrics,
                                        compact = false,
                                        subsState = subsState,
                                        primaryAccent = uiAccent,
                                        onToggleLyrics = { showLyrics = !showLyrics },
                                        onTryAutoCaptions = { triggerRemoteLyricsFetch(true, false) },
                                        onForceRefreshSubtitles = { triggerRemoteLyricsFetch(false, true) }
                                    )
                                    RemoteQueueToggleButton(
                                        compact = false,
                                        queueCount = displayQueueCount,
                                        isQueueOpen = showQueue,
                                        accentColor = uiAccent,
                                        onClick = { showQueue = !showQueue }
                                    )
                                    GlassPillIconButton(
                                        onClick = onDismiss,
                                        icon = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Minimize Remote Player",
                                        size = 34.dp,
                                        iconSize = 18.dp,
                                        tint = TextSecondary
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(heroGap, Alignment.CenterHorizontally)
                                ) {
                                    OrbitalVinylArtwork(
                                        artworkUrl = artworkUrl,
                                        contentDescription = editorial.headline,
                                        artSize = animatedArtSize,
                                        primaryAccent = palette.primary,
                                        isPlaying = isPlaying,
                                        onPaletteExtracted = { palette = it }
                                    )
                                    VerticalTechnicalSpecRail(
                                        specLabel = specLabel,
                                        accentColor = palette.primary
                                    )
                                    EditorialTrackTypographyStack(
                                        editorial = editorial,
                                        primaryAccent = palette.primary,
                                        isCentered = false,
                                        rawArtist = liveRemote.artists.joinToString(", "),
                                        modifier = Modifier
                                            .widthIn(min = 200.dp, max = 380.dp)
                                            .weight(1f, fill = false)
                                    )
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showLyrics,
                                    enter = fadeIn(animationSpec = tween(240)),
                                    exit = fadeOut(animationSpec = tween(180)),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .widthIn(max = 640.dp)
                                        .padding(bottom = 4.dp)
                                ) {
                                    ImmersiveInlineLyricsStrip(
                                        subsState = subsState,
                                        manager = null,
                                        positionMsOverride = interpolatedPosMs,
                                        isCentered = true,
                                        onRetry = { triggerRemoteLyricsFetch(false, true) },
                                        onTryAutoCaptions = { triggerRemoteLyricsFetch(true, false) }
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .widthIn(max = 880.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RemoteWaveformScrubber(
                                    seedKey = liveRemote.songKey.ifBlank { liveRemote.title },
                                    currentPosMs = interpolatedPosMs,
                                    durationMs = liveRemote.durationMs,
                                    accentColor = uiAccent,
                                    onSeek = { targetMs ->
                                        interpolatedPosMs = targetMs
                                        sendCommand("seek", targetMs)
                                    }
                                )

                                ImmersiveTransportCluster(
                                    isPlaying = isPlaying,
                                    isShuffle = isRemoteShuffle,
                                    isLooping = isRemoteLooping,
                                    primaryAccent = uiAccent,
                                    fabSize = 54.dp,
                                    onToggleShuffle = {
                                        isRemoteShuffle = !isRemoteShuffle
                                        syncManager.wsClient.sendQueueAction(
                                            action = "queue_shuffle",
                                            payload = JSONObject().put("enabled", isRemoteShuffle),
                                            targetDeviceId = liveRemote.deviceId
                                        )
                                    },
                                    onPrevious = { sendCommand("previous", 0L) },
                                    onReplay10 = {
                                        val next = (interpolatedPosMs - 10_000L).coerceAtLeast(0L)
                                        interpolatedPosMs = next
                                        sendCommand("seek", next)
                                    },
                                    onTogglePlayPause = { sendCommand("playpause", 0L) },
                                    onForward10 = {
                                        val dur = liveRemote.durationMs
                                        val next = if (dur > 0L) {
                                            (interpolatedPosMs + 10_000L).coerceAtMost(dur)
                                        } else interpolatedPosMs + 10_000L
                                        interpolatedPosMs = next
                                        sendCommand("seek", next)
                                    },
                                    onNext = { sendCommand("next", 0L) },
                                    onToggleRepeat = {
                                        isRemoteLooping = !isRemoteLooping
                                        syncManager.wsClient.sendQueueAction(
                                            action = "queue_repeat",
                                            payload = JSONObject().put("mode", if (isRemoteLooping) "one" else "off"),
                                            targetDeviceId = liveRemote.deviceId
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Right-Side Animated Playing Queue Drawer (Tablet Landscape)
                        AnimatedVisibility(
                            visible = showQueue,
                            enter = expandHorizontally(
                                expandFrom = Alignment.Start,
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                            ) + slideInHorizontally(
                                initialOffsetX = { it / 2 },
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(durationMillis = 260)),
                            exit = shrinkHorizontally(
                                shrinkTowards = Alignment.Start,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            ) + slideOutHorizontally(
                                targetOffsetX = { it / 2 },
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            ) + fadeOut(animationSpec = tween(durationMillis = 200))
                        ) {
                            PlayingQueuePanel(
                                queueItems = queueEntries,
                                currentQueueIndex = activeQueueIndex,
                                primaryAccent = uiAccent,
                                searchQuery = queueSearchQuery,
                                offlinePaths = emptySet(),
                                isLoading = isLoadingQueue && queueEntries.isEmpty(),
                                onSearchQueryChange = { queueSearchQuery = it },
                                onSelectIndex = onSelectQueueIndex,
                                onPlayNext = onPlayQueueNext,
                                onMoveItem = onMoveQueueItem,
                                onRemoveItem = onRemoveQueueItem,
                                onToggleItemOffline = null,
                                onSavePlaylist = null,
                                modifier = Modifier
                                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                                    .padding(start = 16.dp)
                                    .width(300.dp)
                                    .fillMaxHeight()
                            )
                        }
                    }
                } else {
                    // Responsive Mobile / Portrait Editorial Stack + Slide-Up Queue Sheet
                    val maxSafeArtForHeight = (stageMaxHeight * 0.37f).coerceAtLeast(220.dp)
                    val artSize = minOf(stageMaxWidth * 0.68f, maxSafeArtForHeight).coerceIn(228.dp, 300.dp)

                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(portraitPullDownConnection)
                                .verticalScroll(portraitScrollState)
                                .pointerInput(dismissThresholdPx) {
                                    detectVerticalDragGestures(
                                        onDragStart = { isDismissDragging = true },
                                        onVerticalDrag = { change, dragAmount ->
                                            if ((dragAmount > 0f && portraitScrollState.value == 0) || dismissDragOffsetY > 0f) {
                                                dismissDragOffsetY = (dismissDragOffsetY + dragAmount).coerceAtLeast(0f)
                                                change.consume()
                                            }
                                        },
                                        onDragEnd = {
                                            val shouldDismiss = dismissDragOffsetY >= dismissThresholdPx
                                            isDismissDragging = false
                                            dismissDragOffsetY = 0f
                                            if (shouldDismiss) onDismiss()
                                        },
                                        onDragCancel = {
                                            isDismissDragging = false
                                            dismissDragOffsetY = 0f
                                        }
                                    )
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(CornerRadiusMicro))
                                    .background(Color.White.copy(alpha = 0.24f))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassPillIconButton(
                                    onClick = onDismiss,
                                    icon = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Minimize Remote Player",
                                    size = 34.dp,
                                    iconSize = 18.dp,
                                    tint = TextSecondary
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    RemoteDeviceSelectorPill(
                                        liveRemote = liveRemote,
                                        isPlaying = isPlaying,
                                        deviceBadgeLabel = deviceBadgeLabel,
                                        devices = syncStatus.deviceStates.ifEmpty { listOf(liveRemote) },
                                        accentColor = uiAccent,
                                        onSelectDevice = { selectedDeviceId = it }
                                    )
                                }
                                LyricsTopBarButton(
                                    isLyricsOpen = showLyrics,
                                    compact = true,
                                    subsState = subsState,
                                    primaryAccent = uiAccent,
                                    onToggleLyrics = { showLyrics = !showLyrics },
                                    onTryAutoCaptions = { triggerRemoteLyricsFetch(true, false) },
                                    onForceRefreshSubtitles = { triggerRemoteLyricsFetch(false, true) }
                                )
                                RemoteQueueToggleButton(
                                    compact = true,
                                    queueCount = displayQueueCount,
                                    isQueueOpen = showQueue,
                                    accentColor = uiAccent,
                                    onClick = { showQueue = !showQueue }
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OrbitalVinylArtwork(
                                artworkUrl = artworkUrl,
                                contentDescription = editorial.headline,
                                artSize = artSize,
                                primaryAccent = palette.primary,
                                isPlaying = isPlaying,
                                onPaletteExtracted = { palette = it }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusSmall))
                                    .background(MusicSearchFill)
                                    .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusSmall))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = specLabel,
                                    color = MusicTextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = JetBrainsMono,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            EditorialTrackTypographyStack(
                                editorial = editorial,
                                primaryAccent = palette.primary,
                                isCentered = true,
                                rawArtist = liveRemote.artists.joinToString(", "),
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Fixed-height lyrics slot prevents UI jumps or artwork shrinking
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(86.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showLyrics,
                                    enter = fadeIn(animationSpec = tween(240)),
                                    exit = fadeOut(animationSpec = tween(180))
                                ) {
                                    ImmersiveInlineLyricsStrip(
                                        subsState = subsState,
                                        manager = null,
                                        positionMsOverride = interpolatedPosMs,
                                        isCentered = true,
                                        onRetry = { triggerRemoteLyricsFetch(false, true) },
                                        onTryAutoCaptions = { triggerRemoteLyricsFetch(true, false) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            RemoteWaveformScrubber(
                                seedKey = liveRemote.songKey.ifBlank { liveRemote.title },
                                currentPosMs = interpolatedPosMs,
                                durationMs = liveRemote.durationMs,
                                accentColor = uiAccent,
                                onSeek = { targetMs ->
                                    interpolatedPosMs = targetMs
                                    sendCommand("seek", targetMs)
                                }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ImmersiveTransportCluster(
                                isPlaying = isPlaying,
                                isShuffle = isRemoteShuffle,
                                isLooping = isRemoteLooping,
                                primaryAccent = uiAccent,
                                fabSize = 58.dp,
                                onToggleShuffle = {
                                    isRemoteShuffle = !isRemoteShuffle
                                    syncManager.wsClient.sendQueueAction(
                                        action = "queue_shuffle",
                                        payload = JSONObject().put("enabled", isRemoteShuffle),
                                        targetDeviceId = liveRemote.deviceId
                                    )
                                },
                                onPrevious = { sendCommand("previous", 0L) },
                                onReplay10 = {
                                    val next = (interpolatedPosMs - 10_000L).coerceAtLeast(0L)
                                    interpolatedPosMs = next
                                    sendCommand("seek", next)
                                },
                                onTogglePlayPause = { sendCommand("playpause", 0L) },
                                onForward10 = {
                                    val dur = liveRemote.durationMs
                                    val next = if (dur > 0L) {
                                        (interpolatedPosMs + 10_000L).coerceAtMost(dur)
                                    } else interpolatedPosMs + 10_000L
                                    interpolatedPosMs = next
                                    sendCommand("seek", next)
                                },
                                onNext = { sendCommand("next", 0L) },
                                onToggleRepeat = {
                                    isRemoteLooping = !isRemoteLooping
                                    syncManager.wsClient.sendQueueAction(
                                        action = "queue_repeat",
                                        payload = JSONObject().put("mode", if (isRemoteLooping) "one" else "off"),
                                        targetDeviceId = liveRemote.deviceId
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        if (showQueue) {
                            BackHandler { showQueue = false }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ScrimDark)
                                    .clickable { showQueue = false }
                            )
                        }

                        AnimatedVisibility(
                            visible = showQueue,
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            PlayingQueuePanel(
                                queueItems = queueEntries,
                                currentQueueIndex = activeQueueIndex,
                                primaryAccent = uiAccent,
                                searchQuery = queueSearchQuery,
                                offlinePaths = emptySet(),
                                isLoading = isLoadingQueue && queueEntries.isEmpty(),
                                onSearchQueryChange = { queueSearchQuery = it },
                                onSelectIndex = onSelectQueueIndex,
                                onPlayNext = onPlayQueueNext,
                                onMoveItem = onMoveQueueItem,
                                onRemoveItem = onRemoveQueueItem,
                                onToggleItemOffline = null,
                                onSavePlaylist = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((stageMaxHeight * 0.62f).coerceIn(300.dp, 480.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteDeviceSelectorPill(
    liveRemote: NowPlayingStateDto,
    isPlaying: Boolean,
    deviceBadgeLabel: String,
    devices: List<NowPlayingStateDto>,
    accentColor: Color,
    onSelectDevice: (String) -> Unit
) {
    var showDeviceMenu by remember { mutableStateOf(false) }
    val pillShape = RoundedCornerShape(CornerRadiusSmall)

    Box {
        Row(
            modifier = Modifier
                .clip(pillShape)
                .background(Surface2)
                .border(1.dp, GlassBrushes.specularBorder(accentColor), pillShape)
                .clickable { showDeviceMenu = true }
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) AccentEmerald else accentColor)
            )
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = null,
                tint = if (isPlaying) AccentEmerald else TextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "${if (isPlaying) "PLAYING" else liveRemote.playbackStatus.uppercase()} ON $deviceBadgeLabel",
                color = accentColor,
                fontSize = 10.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        GlassContextMenu(
            expanded = showDeviceMenu,
            onDismissRequest = { showDeviceMenu = false },
            accentHighlight = accentColor
        ) {
            devices.forEachIndexed { index, dev ->
                val isSelected = dev.deviceId == liveRemote.deviceId
                val devName = dev.deviceName.ifBlank { dev.deviceId }.uppercase()
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = devName,
                                color = if (isSelected) accentColor else TextPrimary,
                                fontSize = 12.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (dev.title.isNotBlank()) {
                                Text(
                                    text = "${dev.playbackStatus.uppercase()} · ${dev.title}",
                                    color = TextSecondary,
                                    fontSize = 10.5.sp,
                                    fontFamily = ModernSans,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    onClick = {
                        onSelectDevice(dev.deviceId)
                        showDeviceMenu = false
                    }
                )
                if (index < devices.lastIndex) {
                    GlassMenuDivider()
                }
            }
        }
    }
}

@Composable
private fun RemoteQueueToggleButton(
    compact: Boolean,
    queueCount: Int,
    isQueueOpen: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(CornerRadiusPill)
    val bgColor = if (isQueueOpen) accentColor.copy(alpha = 0.16f) else Surface2
    val borderBrush = GlassBrushes.specularBorder(if (isQueueOpen) accentColor else null)
    val iconTint = if (isQueueOpen) accentColor else TextSecondary

    Row(
        modifier = Modifier
            .clip(pillShape)
            .background(bgColor)
            .border(1.dp, borderBrush, pillShape)
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 11.dp,
                vertical = 7.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = if (isQueueOpen) "Hide Queue" else "Open Queue",
            tint = iconTint,
            modifier = Modifier.size(if (compact) 15.dp else 16.dp)
        )
        Text(
            text = if (compact) queueCount.toString() else "QUEUE ($queueCount)",
            color = if (isQueueOpen) accentColor else if (compact) TextPrimary else TextSecondary,
            fontSize = 11.sp,
            fontFamily = JetBrainsMono,
            fontWeight = if (compact) FontWeight.SemiBold else FontWeight.Bold
        )
    }
}

@Composable
private fun RemoteWaveformScrubber(
    seedKey: String,
    currentPosMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeek: (Long) -> Unit
) {
    val profile = remember(seedKey) { buildSymmetricWaveformProfile(seedKey, barCount = 54) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val playbackFraction = if (durationMs > 0L) {
        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val activeFraction = if (isDragging) dragFraction else playbackFraction
    val displayElapsedMs = if (isDragging && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else currentPosMs

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimeMs(displayElapsedMs),
                color = if (isDragging) accentColor else TextPrimary.copy(alpha = 0.90f),
                fontSize = 14.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = formatTimeMs(durationMs),
                color = MusicTextSecondary,
                fontSize = 14.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(durationMs) {
                    if (durationMs <= 0L) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var currentFrac = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        isDragging = true
                        dragFraction = currentFrac
                        try {
                            var pointerUp = false
                            while (!pointerUp) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    pointerUp = true
                                } else {
                                    currentFrac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    dragFraction = currentFrac
                                    change.consume()
                                }
                            }
                            val targetMs = (currentFrac * durationMs).toLong()
                            onSeek(targetMs)
                        } finally {
                            isDragging = false
                        }
                    }
                }
        ) {
            val count = profile.size
            if (count == 0) return@Canvas
            val totalGap = size.width * 0.36f
            val barW = ((size.width - totalGap) / count).coerceAtLeast(2f)
            val gap = ((size.width - barW * count) / (count - 1).coerceAtLeast(1)).coerceAtLeast(1f)
            val midY = size.height / 2f
            val thumbX = (activeFraction * size.width).coerceIn(0f, size.width)

            profile.forEachIndexed { idx, amp ->
                val x = idx * (barW + gap)
                val barH = (size.height * amp).coerceAtLeast(4f)
                val top = midY - barH / 2f
                val isPlayed = (x + barW * 0.5f) <= thumbX
                drawRoundRect(
                    color = if (isPlayed) accentColor else Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(x, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }

            drawLine(
                color = TextPrimary,
                start = Offset(thumbX, 0f),
                end = Offset(thumbX, size.height),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
        }
    }
}
