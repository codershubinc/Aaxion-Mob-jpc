package com.codershubinc.aaxion_mob.feature.music.immersive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicSubtitlesRepository
import com.codershubinc.aaxion_mob.core.media.stats.NowPlayingStateDto
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.model.buildSymmetricWaveformProfile
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.model.parseEditorialMusicTitle
import com.codershubinc.aaxion_mob.feature.music.ArtworkColorExtractor
import com.codershubinc.aaxion_mob.feature.music.ArtworkPaletteColors
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.AaxionBg
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicBorderSubtle
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Full-screen AMOLED Remote Player Viewer reusing the Immersive Audio stage components
 * ([OrbitalVinylArtwork], [EditorialTrackTypographyStack], [VerticalTechnicalSpecRail],
 * 2-point ambient aura, and drag-safe symmetric waveform scrubber) to monitor and control
 * playback on another connected Aaxion device over WebSocket `COMMAND` frames.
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
        val subtitlesRepository = remember { MusicSubtitlesRepository.getInstance() }
        val subsState by subtitlesRepository.uiState.collectAsState()
        var showLyrics by rememberSaveable { mutableStateOf(true) }

        val liveRemote = remember(syncStatus, initialState.deviceId) {
            syncStatus.deviceStates.firstOrNull { it.deviceId == initialState.deviceId }
                ?: syncStatus.activeNowPlaying?.takeIf { it.deviceId == initialState.deviceId }
                ?: initialState
        }

        val isPlaying = liveRemote.playbackStatus.equals("Playing", ignoreCase = true)
        var interpolatedPosMs by remember(liveRemote.positionMs, liveRemote.updatedAtMs) {
            mutableLongStateOf(liveRemote.positionMs.coerceAtLeast(0L))
        }
        LaunchedEffect(liveRemote.positionMs, isPlaying, liveRemote.updatedAtMs, liveRemote.durationMs) {
            interpolatedPosMs = liveRemote.positionMs.coerceAtLeast(0L)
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
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 350f),
            label = "remote_immersive_drag_y"
        )
        val effectiveOffsetY = if (isDismissDragging) dismissDragOffsetY else snappedOffsetY

        val sendCommand: (String, Long) -> Unit = { action, posMs ->
            syncManager.wsClient.sendRemoteCommand(
                targetDeviceId = liveRemote.deviceId,
                action = action,
                positionMs = posMs
            )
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
                .drawWithCache {
                    val primary = palette.primary
                    val secondary = palette.secondary
                    val auraOne = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.42f, size.height * 0.36f),
                        radius = (size.minDimension * 0.56f).coerceAtLeast(1f)
                    )
                    val auraTwo = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.20f), secondary.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.64f, size.height * 0.60f),
                        radius = (size.minDimension * 0.48f).coerceAtLeast(1f)
                    )
                    onDrawBehind {
                        drawRect(brush = auraOne, blendMode = BlendMode.Screen)
                        drawRect(brush = auraTwo, blendMode = BlendMode.Screen)
                    }
                }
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
                }
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val stageMaxWidth = maxWidth
            val stageMaxHeight = maxHeight
            val isTabletLandscape = stageMaxWidth >= 600.dp && stageMaxWidth > stageMaxHeight

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isTabletLandscape) 32.dp else 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AaxionIconButton(
                        icon = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Minimize Remote Player",
                        variant = AaxionButtonVariant.SECONDARY,
                        size = 38.dp,
                        iconSize = 22.dp,
                        accentColor = uiAccent,
                        tintOverride = TextPrimary,
                        onClick = onDismiss
                    )

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusChip))
                            .background(MusicSearchFill)
                            .border(1.dp, MusicBorderSubtle, RoundedCornerShape(CornerRadiusChip))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isPlaying) AccentEmerald else uiAccent)
                        )
                        Icon(
                            imageVector = Icons.Default.Devices,
                            contentDescription = null,
                            tint = if (isPlaying) AccentEmerald else MusicTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${if (isPlaying) "PLAYING" else liveRemote.playbackStatus.uppercase()} ON $deviceBadgeLabel",
                            color = TextPrimary,
                            fontSize = 10.5.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AaxionIconButton(
                        icon = Icons.Default.Lyrics,
                        contentDescription = if (showLyrics) "Hide Lyrics" else "Show Lyrics",
                        variant = AaxionButtonVariant.SECONDARY,
                        active = showLyrics,
                        size = 38.dp,
                        iconSize = 18.dp,
                        accentColor = uiAccent,
                        onClick = { showLyrics = !showLyrics }
                    )
                }

                // Stage Hero
                if (isTabletLandscape) {
                    val artSize = (stageMaxHeight * 0.46f).coerceIn(220.dp, 310.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)
                    ) {
                        OrbitalVinylArtwork(
                            artworkUrl = artworkUrl,
                            contentDescription = editorial.headline,
                            artSize = artSize,
                            primaryAccent = uiAccent,
                            isPlaying = isPlaying,
                            onPaletteExtracted = { palette = it }
                        )
                        VerticalTechnicalSpecRail(
                            specLabel = specLabel,
                            accentColor = uiAccent
                        )
                        Column(
                            modifier = Modifier.widthIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            EditorialTrackTypographyStack(
                                editorial = editorial,
                                primaryAccent = uiAccent,
                                isCentered = false
                            )
                            AnimatedVisibility(
                                visible = showLyrics,
                                enter = expandVertically(animationSpec = tween(260)) + fadeIn(tween(220)),
                                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(tween(160))
                            ) {
                                ImmersiveInlineLyricsStrip(
                                    subsState = subsState,
                                    manager = null,
                                    positionMsOverride = interpolatedPosMs,
                                    isCentered = false,
                                    onRetry = { triggerRemoteLyricsFetch(false, true) },
                                    onTryAutoCaptions = { triggerRemoteLyricsFetch(true, false) }
                                )
                            }
                        }
                    }
                } else {
                    val artSize = (stageMaxWidth * 0.60f).coerceIn(200.dp, 260.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(CornerRadiusMicro))
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                        OrbitalVinylArtwork(
                            artworkUrl = artworkUrl,
                            contentDescription = editorial.headline,
                            artSize = artSize,
                            primaryAccent = uiAccent,
                            isPlaying = isPlaying,
                            onPaletteExtracted = { palette = it }
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        EditorialTrackTypographyStack(
                            editorial = editorial,
                            primaryAccent = uiAccent,
                            isCentered = true,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        AnimatedVisibility(
                            visible = showLyrics,
                            enter = expandVertically(animationSpec = tween(260)) + fadeIn(tween(220)),
                            exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(tween(160))
                        ) {
                            ImmersiveInlineLyricsStrip(
                                subsState = subsState,
                                manager = null,
                                positionMsOverride = interpolatedPosMs,
                                isCentered = true,
                                onRetry = { triggerRemoteLyricsFetch(false, true) },
                                onTryAutoCaptions = { triggerRemoteLyricsFetch(true, false) },
                                modifier = Modifier.padding(top = 12.dp, start = 10.dp, end = 10.dp)
                            )
                        }
                    }
                }

                // Bottom Waveform Scrubber & Remote Transport Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        AaxionIconButton(
                            icon = Icons.Default.SkipPrevious,
                            contentDescription = "Previous on $deviceBadgeLabel",
                            variant = AaxionButtonVariant.GHOST,
                            size = 44.dp,
                            iconSize = 28.dp,
                            accentColor = uiAccent,
                            tintOverride = TextPrimary,
                            onClick = { sendCommand("previous", 0L) }
                        )
                        AaxionIconButton(
                            icon = Icons.Default.Replay10,
                            contentDescription = "Seek back 10s",
                            variant = AaxionButtonVariant.SECONDARY,
                            size = 42.dp,
                            iconSize = 20.dp,
                            accentColor = uiAccent,
                            onClick = {
                                val next = (liveRemote.positionMs - 10_000L).coerceAtLeast(0L)
                                sendCommand("seek", next)
                            }
                        )
                        AaxionIconButton(
                            icon = if (isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause remote" else "Play remote",
                            variant = AaxionButtonVariant.PRIMARY,
                            size = 62.dp,
                            iconSize = 30.dp,
                            cornerRadius = 31.dp,
                            accentColor = uiAccent,
                            onClick = { sendCommand("playpause", 0L) }
                        )
                        AaxionIconButton(
                            icon = Icons.Default.Forward10,
                            contentDescription = "Seek forward 10s",
                            variant = AaxionButtonVariant.SECONDARY,
                            size = 42.dp,
                            iconSize = 20.dp,
                            accentColor = uiAccent,
                            onClick = {
                                val dur = liveRemote.durationMs
                                val next = if (dur > 0L) {
                                    (liveRemote.positionMs + 10_000L).coerceAtMost(dur)
                                } else liveRemote.positionMs + 10_000L
                                sendCommand("seek", next)
                            }
                        )
                        AaxionIconButton(
                            icon = Icons.Default.SkipNext,
                            contentDescription = "Next on $deviceBadgeLabel",
                            variant = AaxionButtonVariant.GHOST,
                            size = 44.dp,
                            iconSize = 28.dp,
                            accentColor = uiAccent,
                            tintOverride = TextPrimary,
                            onClick = { sendCommand("next", 0L) }
                        )
                    }
                }
            }
        }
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
                fontSize = 14.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = formatTimeMs(durationMs),
                color = MusicTextSecondary,
                fontSize = 14.sp,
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
