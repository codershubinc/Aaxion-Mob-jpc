package com.codershubinc.aaxion_mob.feature.music.immersive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicSubtitlesUiState
import com.codershubinc.aaxion_mob.core.model.ParsedEditorialTitle
import com.codershubinc.aaxion_mob.feature.music.ArtworkPaletteColors
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.feature.music.player.MusicQueueEntry
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro

/**
 * Tablet landscape split immersive stage with animated right-side Playing Queue drawer.
 */
@Composable
internal fun TabletImmersiveStage(
    stageMaxWidth: Dp,
    stageMaxHeight: Dp,
    meta: ImmersiveAudioMeta,
    editorial: ParsedEditorialTitle,
    palette: ArtworkPaletteColors,
    uiAccent: Color,
    onPaletteExtracted: (ArtworkPaletteColors) -> Unit,
    queueItems: List<MusicQueueEntry>,
    showLandscapeQueue: Boolean,
    showLyrics: Boolean,
    onToggleLandscapeQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    subsState: MusicSubtitlesUiState,
    onRetrySubtitles: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    queueSearchQuery: String,
    onQueueSearchQueryChange: (String) -> Unit,
    offlinePaths: Set<String>,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    dismissThresholdPx: Float,
    onDismissDragStart: () -> Unit,
    onDismissDragDelta: (Float) -> Unit,
    onDismissDragEnd: () -> Unit,
    onDismissDragCancel: () -> Unit,
    onShowSavePlaylistDialog: () -> Unit,
    onOpenExternal: () -> Unit,
    manager: MusicPlayerHandler,
    onCollapse: () -> Unit
) {
    // Never shrink artwork when lyrics are active — preserve generous hero art scale
    val heroArtTarget = if (showLandscapeQueue) {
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
        label = "hero_art_size"
    )
    val heroGap by animateDpAsState(
        targetValue = if (showLandscapeQueue) 20.dp else 28.dp,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "hero_gap"
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Left/Center Borderless Editorial Stage (supports swipe down anywhere to minimize)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(dismissThresholdPx) {
                    detectVerticalDragGestures(
                        onDragStart = { onDismissDragStart() },
                        onVerticalDrag = { change, dragAmount ->
                            onDismissDragDelta(dragAmount)
                            if (dragAmount > 0f) change.consume()
                        },
                        onDragEnd = { onDismissDragEnd() },
                        onDragCancel = { onDismissDragCancel() }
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
            TabletImmersiveTopBar(
                queueCount = queueItems.size,
                isQueueOpen = showLandscapeQueue,
                isLyricsOpen = showLyrics,
                subsState = subsState,
                primaryAccent = uiAccent,
                canToggleOffline = meta.musicTrackId != null,
                isOfflineCached = isOfflineCached,
                downloadProgress = downloadProgress,
                onToggleOffline = { manager.toggleCurrentTrackOffline() },
                onToggleQueue = onToggleLandscapeQueue,
                onToggleLyrics = onToggleLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles,
                onCollapse = onCollapse
            )

            meta.errorMessage?.let { error ->
                PlaybackErrorBanner(message = error)
            }

            // Centered Hero Row + Fixed-Position Apple Music 3-line pure text lyrics below without shifting hero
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
                        artworkUrl = meta.artworkUrl,
                        contentDescription = editorial.headline,
                        artSize = animatedArtSize,
                        primaryAccent = palette.primary,
                        isPlaying = meta.isPlaying,
                        onPaletteExtracted = onPaletteExtracted
                    )

                    if (meta.audioSpecLabel.isNotBlank()) {
                        VerticalTechnicalSpecRail(
                            specLabel = meta.audioSpecLabel,
                            accentColor = palette.primary
                        )
                    }

                    EditorialTrackTypographyStack(
                        editorial = editorial,
                        primaryAccent = palette.primary,
                        isCentered = false,
                        rawArtist = meta.artist.orEmpty(),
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
                        manager = manager,
                        isCentered = true,
                        onRetry = onRetrySubtitles,
                        onTryAutoCaptions = onTryAutoCaptions
                    )
                }
            }

            // Lower Stage: Drag-Safe Waveform Scrubber + Centered Transport & Device Volume
            val stageContentWidth = if (showLandscapeQueue) stageMaxWidth - 340.dp else stageMaxWidth - 40.dp
            Column(
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DragSafeWaveformScrubber(
                    seedKey = "${meta.rawPath}_${meta.title}",
                    durationMs = meta.durationMs,
                    manager = manager,
                    primaryAccent = uiAccent
                )

                if (stageContentWidth >= 680.dp) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        AudioOutputDeviceBadge(
                            primaryAccent = uiAccent,
                            modifier = Modifier.align(Alignment.CenterStart)
                        )

                        ImmersiveTransportCluster(
                            isPlaying = meta.isPlaying,
                            isShuffle = meta.isShuffle,
                            isLooping = meta.isLooping,
                            primaryAccent = uiAccent,
                            fabSize = 54.dp,
                            onToggleShuffle = { manager.toggleShuffle() },
                            onPrevious = { manager.playPrevious() },
                            onReplay10 = { manager.seekRelative(-10_000L) },
                            onTogglePlayPause = { manager.togglePlayPause() },
                            onForward10 = { manager.seekRelative(10_000L) },
                            onNext = { manager.playNext() },
                            onToggleRepeat = { manager.toggleLoop() },
                            modifier = Modifier.align(Alignment.Center)
                        )

                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeviceVolumeControl(
                                primaryAccent = uiAccent,
                                modifier = Modifier.width(156.dp)
                            )
                            ImmersiveGearMenuButton(
                                playbackSpeed = meta.playbackSpeed,
                                hasQueueItems = queueItems.isNotEmpty(),
                                primaryAccent = uiAccent,
                                onSelectSpeed = { manager.setPlaybackSpeed(it) },
                                onSavePlaylist = onShowSavePlaylistDialog,
                                onOpenExternal = onOpenExternal,
                                onClosePlayer = { manager.close() }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImmersiveTransportCluster(
                            isPlaying = meta.isPlaying,
                            isShuffle = meta.isShuffle,
                            isLooping = meta.isLooping,
                            primaryAccent = uiAccent,
                            fabSize = 54.dp,
                            onToggleShuffle = { manager.toggleShuffle() },
                            onPrevious = { manager.playPrevious() },
                            onReplay10 = { manager.seekRelative(-10_000L) },
                            onTogglePlayPause = { manager.togglePlayPause() },
                            onForward10 = { manager.seekRelative(10_000L) },
                            onNext = { manager.playNext() },
                            onToggleRepeat = { manager.toggleLoop() },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            AudioOutputDeviceBadge(primaryAccent = uiAccent)
                            DeviceVolumeControl(
                                primaryAccent = uiAccent,
                                modifier = Modifier.width(185.dp)
                            )
                            ImmersiveGearMenuButton(
                                playbackSpeed = meta.playbackSpeed,
                                hasQueueItems = queueItems.isNotEmpty(),
                                primaryAccent = uiAccent,
                                onSelectSpeed = { manager.setPlaybackSpeed(it) },
                                onSavePlaylist = onShowSavePlaylistDialog,
                                onOpenExternal = onOpenExternal,
                                onClosePlayer = { manager.close() }
                            )
                        }
                    }
                }
            }
        }

        // Right Floating Translucent Queue Card with smooth width collapse/expand
        AnimatedVisibility(
            visible = showLandscapeQueue,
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
                queueItems = queueItems,
                currentQueueIndex = meta.queueIndex,
                primaryAccent = uiAccent,
                searchQuery = queueSearchQuery,
                offlinePaths = offlinePaths,
                onSearchQueryChange = onQueueSearchQueryChange,
                onSelectIndex = { idx -> manager.playQueueAtIndex(idx) },
                onPlayNext = { idx -> manager.playQueueItemNext(idx) },
                onMoveItem = { fromIdx, toIdx -> manager.moveQueueItem(fromIdx, toIdx) },
                onRemoveItem = { idx -> manager.removeQueueItem(idx) },
                onToggleItemOffline = { idx -> manager.toggleQueueItemOffline(idx) },
                onSavePlaylist = onShowSavePlaylistDialog,
                modifier = Modifier
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .padding(start = 16.dp)
                    .width(300.dp)
                    .fillMaxHeight()
            )
        }
    }
}
