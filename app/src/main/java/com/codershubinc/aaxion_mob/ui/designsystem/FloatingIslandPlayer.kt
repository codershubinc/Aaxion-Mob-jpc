package com.codershubinc.aaxion_mob.ui.designsystem

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.MediaPlaybackState
import com.codershubinc.aaxion_mob.core.media.VlcPlaybackSession
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.media.stats.MusicStatsBackupManager
import com.codershubinc.aaxion_mob.core.media.stats.NowPlayingStateDto
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.home.components.resolveRemoteArtworkUrl
import com.codershubinc.aaxion_mob.feature.home.components.selectRemoteNowPlaying
import com.codershubinc.aaxion_mob.feature.music.immersive.AudioOutputDeviceBadge
import com.codershubinc.aaxion_mob.feature.music.immersive.ImmersiveAudioScreen
import com.codershubinc.aaxion_mob.feature.music.immersive.RemoteImmersiveViewerDialog
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.theme.*
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Shared runtime visibility flag for the bottom-docked compact Floating Island capsule,
 * allowing Drive selection / continue overlays to offset cleanly above the active island.
 */
object FloatingIslandHostState {
    private val _isPillDocked = MutableStateFlow(false)
    val isPillDocked: StateFlow<Boolean> = _isPillDocked.asStateFlow()

    internal fun setPillDocked(docked: Boolean) {
        _isPillDocked.value = docked
    }
}

/**
 * Format milliseconds into standard mm:ss or hh:mm:ss string.
 */
fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000
    val sec = totalSec % 60
    val min = (totalSec / 60) % 60
    val hours = totalSec / 3600
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, min, sec)
    } else {
        String.format(Locale.US, "%02d:%02d", min, sec)
    }
}

/**
 * In-built Media Player that doubles as a Floating Island capsule / card docked at the bottom.
 * Plays audio & video continuously in the background while users explore files,
 * and tracks video sessions, playback stats, and metadata.
 */
/**
 * Lightweight header snapshot for [CompactIslandView] excluding position ticks
 * so progress updates only recompose the thin leaf progress bar.
 */
private data class CompactMiniPlayerMeta(
    val isVisible: Boolean = false,
    val isExpanded: Boolean = false,
    val hasFile: Boolean = false,
    val isVideo: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val title: String = "Media",
    val artist: String? = null,
    val codec: String = "",
    val artworkUrl: String? = null,
    val errorMessage: String? = null,
    val hasQueuePrevious: Boolean = false,
    val hasQueueNext: Boolean = false,
    val isQueueVisible: Boolean = true
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FloatingIslandPlayer(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val musicHandler = remember(context) { MusicPlayerHandler.getInstance(context) }
    val videoManager = remember(context) { MediaPlayerManager.getInstance(context) }
    val vlcManager = remember(context) { VlcPlayerManager.getInstance(context) }

    val musicMeta by remember(musicHandler) {
        musicHandler.state.map { s ->
            val rawName = s.displayTitle ?: s.currentFile?.nameWithoutExtension ?: s.currentFile?.name ?: "Media"
            CompactMiniPlayerMeta(
                isVisible = s.isVisible,
                isExpanded = s.isExpanded,
                hasFile = s.currentFile != null,
                isVideo = false,
                isPlaying = s.isPlaying,
                isBuffering = s.isBuffering,
                title = cleanMusicTitle(rawName),
                artist = s.displayArtist?.takeIf { it.isNotBlank() },
                codec = s.currentFile?.extension?.uppercase().orEmpty(),
                artworkUrl = s.artworkUrl,
                errorMessage = s.errorMessage,
                hasQueuePrevious = s.queueIndex > 0 || s.queueSize > 1 || s.currentPositionMs > 3000L,
                hasQueueNext = s.queueSize > 1,
                isQueueVisible = s.isQueueVisible
            )
        }.distinctUntilChanged()
    }.collectAsState(initial = CompactMiniPlayerMeta())

    val videoMeta by remember(videoManager) {
        videoManager.state.map { s ->
            val rawName = s.displayTitle ?: s.currentFile?.nameWithoutExtension ?: s.currentFile?.name ?: "Media"
            CompactMiniPlayerMeta(
                isVisible = s.isVisible,
                isExpanded = s.isExpanded,
                hasFile = s.currentFile != null,
                isVideo = s.isVideo,
                isPlaying = s.isPlaying,
                isBuffering = s.isBuffering,
                title = cleanMusicTitle(rawName),
                artist = s.displayArtist?.takeIf { it.isNotBlank() },
                codec = s.currentFile?.extension?.uppercase().orEmpty(),
                artworkUrl = s.artworkUrl,
                errorMessage = s.errorMessage,
                hasQueuePrevious = s.queueIndex > 0 || s.queueSize > 1,
                hasQueueNext = s.queueSize > 1
            )
        }.distinctUntilChanged()
    }.collectAsState(initial = CompactMiniPlayerMeta())

    val vlcSession by vlcManager.activeSession.collectAsState()
    val syncManager = remember(context) { StatsSyncManager.getInstance(context) }
    val syncStatus by syncManager.syncStatus.collectAsState()
    val localDeviceId = remember(context) { DataStoreManager.getOrCreateStatsIdentity(context).deviceId }
    val remoteState = remember(syncStatus.activeNowPlaying, syncStatus.deviceStates, localDeviceId) {
        selectRemoteNowPlaying(syncStatus.activeNowPlaying, syncStatus.deviceStates, localDeviceId)
    }

    var dismissedRemoteKey by remember { mutableStateOf<String?>(null) }
    val remoteDismissKey = remoteState?.let { "${it.deviceId}|${it.songKey}|${it.title}" }
    var isRemoteViewerOpen by remember { mutableStateOf(false) }

    val hasMusic = musicMeta.isVisible && musicMeta.hasFile
    val hasInternalVideo = !hasMusic && videoMeta.isVisible && videoMeta.hasFile
    val hasVlc = !hasMusic && !hasInternalVideo && vlcSession != null && vlcSession?.isVisible == true
    val hasRemote = !hasMusic && !hasInternalVideo && !hasVlc &&
        remoteState != null &&
        remoteDismissKey != dismissedRemoteKey

    // Clear dismissed flag when remote stops or switches to a new track
    LaunchedEffect(remoteDismissKey) {
        if (remoteDismissKey != null && remoteDismissKey != dismissedRemoteKey) {
            dismissedRemoteKey = null
        }
    }

    var isVlcExpanded by remember { mutableStateOf(false) }

    val isCompactPillDocked = (hasMusic && !musicMeta.isExpanded) ||
        (hasInternalVideo && !videoMeta.isExpanded) ||
        (hasVlc && !isVlcExpanded) ||
        (hasRemote && !isRemoteViewerOpen)

    LaunchedEffect(isCompactPillDocked) {
        FloatingIslandHostState.setPillDocked(isCompactPillDocked)
    }
    DisposableEffect(Unit) {
        onDispose { FloatingIslandHostState.setPillDocked(false) }
    }

    if (!hasMusic && !hasInternalVideo && !hasVlc && !hasRemote) return

    val appAccentColor = LocalAccentColor.current
    val mediaAccent = when {
        hasMusic -> appAccentColor
        hasInternalVideo && videoMeta.isVideo -> StreamerOrange
        hasInternalVideo -> appAccentColor
        else -> StreamerOrange
    }

    val configuration = LocalConfiguration.current
    val isMobile = configuration.screenWidthDp < 600

    // Dock cleanly above bottom navigation bar on mobile phones
    val bottomMargin = if (isMobile) 84.dp else 16.dp

    // 1. Active Player Compact Slim Pill
    if (hasMusic) {
        val musicProgressFlow = remember(musicHandler) {
            musicHandler.state.map { it.progressFraction }.distinctUntilChanged()
        }
        val musicBufferedFlow = remember(musicHandler) {
            musicHandler.state.map { it.bufferedFraction }.distinctUntilChanged()
        }
        AnimatedVisibility(
            visible = musicMeta.isVisible && !musicMeta.isExpanded,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)),
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = bottomMargin)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                CompactIslandView(
                    meta = musicMeta,
                    progressFlow = musicProgressFlow,
                    bufferedFlow = musicBufferedFlow,
                    accentColor = appAccentColor,
                    onPreviousTrack = { musicHandler.playPrevious() },
                    onTogglePlay = { musicHandler.togglePlayPause() },
                    onNextTrack = { musicHandler.playNext() },
                    onExpand = { musicHandler.setExpanded(true) },
                    onClose = { musicHandler.close() }
                )
            }
        }
    } else if (hasInternalVideo) {
        val videoProgressFlow = remember(videoManager) {
            videoManager.state.map { it.progressFraction }.distinctUntilChanged()
        }
        AnimatedVisibility(
            visible = videoMeta.isVisible && !videoMeta.isExpanded,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)),
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = bottomMargin)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                CompactIslandView(
                    meta = videoMeta,
                    progressFlow = videoProgressFlow,
                    accentColor = mediaAccent,
                    onPreviousTrack = { videoManager.playPrevious() },
                    onTogglePlay = { videoManager.togglePlayPause() },
                    onNextTrack = { videoManager.playNext() },
                    onExpand = { videoManager.setExpanded(true) },
                    onClose = { videoManager.close() }
                )
            }
        }
    } else if (hasVlc && vlcSession != null) {
        // 2. Video Stats Floating Island Capsule
        AnimatedVisibility(
            visible = !isVlcExpanded,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)),
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = bottomMargin)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                CompactVideoIslandView(
                    session = vlcSession!!,
                    accentColor = StreamerOrange,
                    onResume = {
                        vlcManager.launchVlc(
                            context = context,
                            file = vlcSession!!.file,
                            streamUrl = vlcSession!!.streamUrl,
                            resume = true
                        )
                    },
                    onExpand = { isVlcExpanded = true },
                    onClose = { vlcManager.dismissSession() }
                )
            }
        }
    } else if (hasRemote && remoteState != null) {
        val backupManager = remember(context) { MusicStatsBackupManager.getInstance(context) }
        val serverUri = remember(syncStatus.lastSyncedAtMs) { ServerHandler.getServerUri(context) }
        val accessToken = TokenManager.getInstance(context).accessTokenState.collectAsState().value.orEmpty()
        val remoteArtworkUrl = remember(remoteState.songKey, remoteState.trackId, serverUri, accessToken) {
            resolveRemoteArtworkUrl(remoteState, backupManager, serverUri, accessToken)
        }
        val remoteIsPlaying = remoteState.playbackStatus.equals("Playing", ignoreCase = true)
        val remoteDeviceName = remoteState.deviceName.ifBlank { remoteState.platform.ifBlank { "Remote" } }
        val remoteArtistLabel = buildString {
            append(remoteDeviceName)
            val artists = remoteState.artists.joinToString(", ")
            if (artists.isNotBlank()) {
                append(" • ")
                append(artists)
            }
        }
        val remoteProgress = remember(remoteState.positionMs, remoteState.durationMs) {
            val frac = if (remoteState.durationMs > 0L) {
                (remoteState.positionMs.toFloat() / remoteState.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            kotlinx.coroutines.flow.flowOf(frac)
        }
        val remoteMeta = remember(remoteState, remoteArtworkUrl, remoteIsPlaying, remoteArtistLabel) {
            CompactMiniPlayerMeta(
                isVisible = true,
                isExpanded = isRemoteViewerOpen,
                hasFile = true,
                isVideo = false,
                isPlaying = remoteIsPlaying,
                isBuffering = false,
                title = cleanMusicTitle(remoteState.title),
                artist = remoteArtistLabel,
                codec = "REMOTE",
                artworkUrl = remoteArtworkUrl,
                hasQueuePrevious = true,
                hasQueueNext = true
            )
        }

        AnimatedVisibility(
            visible = !isRemoteViewerOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)),
            modifier = modifier
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = bottomMargin)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                CompactIslandView(
                    meta = remoteMeta,
                    progressFlow = remoteProgress,
                    accentColor = appAccentColor,
                    onPreviousTrack = {
                        syncManager.wsClient.sendRemoteCommand(remoteState.deviceId, "previous")
                    },
                    onTogglePlay = {
                        syncManager.wsClient.sendRemoteCommand(remoteState.deviceId, "playpause")
                    },
                    onNextTrack = {
                        syncManager.wsClient.sendRemoteCommand(remoteState.deviceId, "next")
                    },
                    onExpand = { isRemoteViewerOpen = true },
                    onClose = { dismissedRemoteKey = remoteDismissKey }
                )
            }
        }

        if (isRemoteViewerOpen) {
            RemoteImmersiveViewerDialog(
                initialState = remoteState,
                resolveArtworkUrl = { s ->
                    resolveRemoteArtworkUrl(s, backupManager, serverUri, accessToken)
                },
                onDismiss = { isRemoteViewerOpen = false }
            )
        }
    }

    // Expanded Music Immersive Stage
    if (hasMusic && musicMeta.isExpanded) {
        val currentQueueVisible = musicHandler.state.value.isQueueVisible
        Dialog(
            onDismissRequest = { musicHandler.setExpanded(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            SyncDialogWindow(clearDimBehind = true)
            ImmersiveAudioScreen(
                manager = musicHandler,
                initialQueueVisible = currentQueueVisible,
                onCollapse = { musicHandler.setExpanded(false) }
            )
        }
    } else if (hasInternalVideo && videoMeta.isExpanded) {
        val state by videoManager.state.collectAsState()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        GlassModalBottomSheet(
            onDismissRequest = { videoManager.setExpanded(false) },
            sheetState = sheetState,
            accentHighlight = mediaAccent
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                ExpandedIslandView(
                    state = state,
                    manager = videoManager,
                    accentColor = mediaAccent,
                    onCollapse = { videoManager.setExpanded(false) },
                    onClose = { videoManager.close() },
                    onOpenExternal = {
                        state.currentFile?.let { file ->
                            IntentUtils.launchStreamIntent(
                                context = context,
                                streamUrl = state.streamUrl,
                                isVideo = state.isVideo,
                                title = file.name
                            )
                        }
                    }
                )
            }
        }
    }

    // Expanded Video Stats & Metadata HUD Sheet
    if (!hasMusic && !hasInternalVideo && hasVlc && isVlcExpanded && vlcSession != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        GlassModalBottomSheet(
            onDismissRequest = { isVlcExpanded = false },
            sheetState = sheetState,
            accentHighlight = StreamerOrange
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                ExpandedVideoStatsHud(
                    session = vlcSession!!,
                    vlcManager = vlcManager,
                    accentColor = StreamerOrange,
                    onDismiss = { isVlcExpanded = false },
                    onPlayInternal = {
                        isVlcExpanded = false
                        vlcManager.dismissSession()
                        MediaPlayerManager.getInstance(context).play(
                            file = vlcSession!!.file,
                            streamUrl = vlcSession!!.streamUrl
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun CompactIslandView(
    meta: CompactMiniPlayerMeta,
    progressFlow: Flow<Float>,
    bufferedFlow: Flow<Float>? = null,
    accentColor: Color,
    onPreviousTrack: () -> Unit,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val artPx = remember(density) { with(density) { 44.dp.roundToPx().coerceIn(64, 192) } }
    val pillShape = RoundedCornerShape(CornerRadiusMedium)
    var artFailed by remember(meta.artworkUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .widthIn(min = 260.dp, max = 540.dp)
            .fillMaxWidth()
            .height(66.dp)
            .shadow(
                elevation = 18.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.90f),
                spotColor = Color.Black.copy(alpha = 0.95f)
            )
            .clip(pillShape)
            .background(MiniPlayerBg.copy(alpha = 0.95f))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        MiniPlayerBorder
                    )
                ),
                shape = pillShape
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    when {
                        dragAmount < -12f -> onExpand()
                        dragAmount > 26f -> onClose()
                    }
                }
            }
            .clickable(onClick = onExpand)
    ) {
        // Frosted internal blurred accent aura layered cleanly over solid dark obsidian core
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(22.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.24f),
                            MiniPlayerBg.copy(alpha = 0.88f),
                            MiniPlayerBg.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        // Thin 2dp leaf-only progress indicator (only node recomposing on 250ms ticks)
        MiniPlayerProgressBar(
            progressFlow = progressFlow,
            bufferedFlow = bufferedFlow,
            accentColor = accentColor,
            modifier = Modifier.align(Alignment.TopStart)
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: cover art cropped identically to Immersive ratio
            val artShape = RoundedCornerShape(CornerRadiusChip)
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
                    .clip(artShape)
                    .background(Surface2)
                    .border(1.dp, MiniPlayerBorder, artShape),
                contentAlignment = Alignment.Center
            ) {
                if (!meta.artworkUrl.isNullOrBlank() && !artFailed) {
                    val artModel = remember(meta.artworkUrl, meta.isVideo, artPx) {
                        if (!meta.isVideo) {
                            MusicArtworkCache.buildImageRequest(
                                context = context,
                                artworkUrl = meta.artworkUrl,
                                sizePx = artPx
                            )
                        } else {
                            ImageRequest.Builder(context)
                                .data(meta.artworkUrl)
                                .size(artPx)
                                .crossfade(false)
                                .build()
                        }
                    }
                    AsyncImage(
                        model = artModel,
                        contentDescription = meta.title,
                        contentScale = ContentScale.Crop,
                        onSuccess = {
                            if (!meta.isVideo) {
                                MusicOfflineCacheManager.getInstance(context)
                                    .persistUsedArtworkAsync(meta.artworkUrl)
                            }
                        },
                        onError = { artFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.aaxion_music_logo),
                        contentDescription = meta.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Track title + artist / active output device row
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = meta.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                if (meta.errorMessage != null) {
                    Text(
                        text = meta.errorMessage,
                        color = AaxionDanger,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    val subtitleText = buildString {
                        if (!meta.artist.isNullOrBlank()) {
                            append(meta.artist)
                            if (meta.codec.isNotEmpty()) append(" • ")
                        }
                        if (meta.codec.isNotEmpty()) {
                            append(meta.codec)
                        }
                    }.ifEmpty { "Streaming" }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = subtitleText,
                            color = MusicTextSecondary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (meta.isBuffering) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 1.5.dp,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        AudioOutputDeviceBadge(
                            primaryAccent = accentColor,
                            compact = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Right: Prev, 36dp Play/Pause circle button, Next, and Expand chevron
            val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                IconButton(
                    onClick = onPreviousTrack,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Track",
                        tint = if (meta.hasQueuePrevious) TextPrimary else MusicTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (meta.isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (meta.isPlaying) "Pause" else "Play",
                        tint = onAccentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onNextTrack,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Track",
                        tint = if (meta.hasQueueNext) TextPrimary else MusicTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onExpand,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Expand Player",
                        tint = MusicTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Leaf composable reading playback progress fraction independently so the
 * mini-player container and grid cards avoid 250ms tick recompositions.
 */
@Composable
private fun MiniPlayerProgressBar(
    progressFlow: Flow<Float>,
    bufferedFlow: Flow<Float>? = null,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsState(initial = 0f)
    val buffered by (bufferedFlow ?: kotlinx.coroutines.flow.flowOf(0f)).collectAsState(initial = 0f)

    if (progress > 0f || buffered > 0f) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.06f))
        ) {
            if (buffered > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(buffered.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.34f))
                )
            }
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
private fun ExpandedIslandView(
    state: MediaPlaybackState,
    manager: MediaPlayerManager,
    accentColor: Color,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val cardShape = RoundedCornerShape(CornerRadiusIsland)
    val fileName = state.displayTitle ?: state.currentFile?.name ?: "Media"
    val isVideo = state.isVideo

    Box(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .drawBehind {
                // Frosted ambient radial backlight glow
                val glowRadius = size.maxDimension * 0.70f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.28f),
                            accentColor.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    )
                )
            }
            .clip(cardShape)
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.50f),
                        accentColor.copy(alpha = 0.45f),
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = cardShape
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 20f) {
                        onCollapse()
                    }
                }
            }
    ) {
        // Near-opaque spatial glass surface to obscure UI underneath and eliminate visual clutter
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(SurfaceModalOled.copy(alpha = 0.98f), cardShape)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(GlassBrushes.elevatedPopupSurface(accentColor), cardShape)
        )

        // Top specular reflection line
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.94f)
                .height(1.2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // TOP DRAG HANDLE (Invites swiping down to collapse)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(CornerRadiusMicro))
                    .background(Color.White.copy(alpha = 0.35f))
            )

        Spacer(modifier = Modifier.height(10.dp))

        // HEADER: Type badge, Speed toggle chip, External link, Collapse, Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isVideo) "VIDEO PLAYER" else "AUDIO PLAYER",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Playback speed pill chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(CornerRadiusCompact))
                        .clickable { manager.cyclePlaybackSpeed() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${state.playbackSpeed}x",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (state.isBuffering) {
                    Spacer(modifier = Modifier.width(6.dp))
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Open in External Player (e.g. VLC)
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = "Open in External Player",
                        tint = TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Collapse into Island Pill
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Minimize to Island",
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Stop & Close
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (state.errorMessage != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(AaxionDanger.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = AaxionDanger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Decoder issue. Tap launch icon above to stream in external player (e.g. VLC).",
                        color = AaxionDanger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // VIEWPORT: Embedded Video or High-Res Album Art / Audio Visualizer
        if (isVideo) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(CornerRadiusCardCompact))
                    .background(Color.Black)
                    .border(0.5.dp, GlassHairline, RoundedCornerShape(CornerRadiusCardCompact)),
                contentAlignment = Alignment.Center
            ) {
                if (state.artworkUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(state.artworkUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                VideoTextureSurface(manager = manager)

                if (state.isBuffering) {
                    CircularProgressIndicator(
                        color = accentColor,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        } else {
            // Audio Viewport: High-Res Album Artwork Card or Wave Visualizer
            if (state.artworkUrl != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(170.dp)
                            .aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
                            .clip(RoundedCornerShape(CornerRadiusHero))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .border(1.2.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusHero)),
                        contentAlignment = Alignment.Center
                    ) {
                        val artCtx = LocalContext.current
                        val artRequest = remember(state.artworkUrl) {
                            MusicArtworkCache.buildImageRequest(
                                context = artCtx,
                                artworkUrl = state.artworkUrl!!,
                                crossfade = true
                            )
                        }
                        AsyncImage(
                            model = artRequest,
                            contentDescription = "Track Artwork",
                            onSuccess = {
                                MusicOfflineCacheManager.getInstance(artCtx)
                                    .persistUsedArtworkAsync(state.artworkUrl)
                            },
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    AnimatedAudioWaveVisualizer(isPlaying = state.isPlaying, color = accentColor)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .clip(RoundedCornerShape(CornerRadiusCardCompact))
                        .background(accentColor.copy(alpha = 0.08f))
                        .border(0.5.dp, accentColor.copy(alpha = 0.2f), RoundedCornerShape(CornerRadiusCardCompact)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.aaxion_music_logo),
                            contentDescription = "Audio Track",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(CornerRadiusPill))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        AnimatedAudioWaveVisualizer(isPlaying = state.isPlaying, color = accentColor)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // FILE INFO
        Text(
            text = fileName,
            color = TextPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val artistAlbumSubtitle = buildString {
            if (!state.displayArtist.isNullOrBlank()) {
                append(state.displayArtist)
            }
            if (!state.displayAlbum.isNullOrBlank() && state.displayAlbum != fileName) {
                if (isNotEmpty()) append(" • ")
                append(state.displayAlbum)
            }
        }
        if (artistAlbumSubtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = artistAlbumSubtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // SCRUBBER / SEEK SLIDER
        var isDraggingSlider by remember { mutableStateOf(false) }
        var dragPositionMs by remember { mutableFloatStateOf(0f) }

        val currentSliderPos = if (isDraggingSlider) {
            dragPositionMs
        } else {
            state.currentPositionMs.toFloat()
        }

        Slider(
            value = currentSliderPos,
            onValueChange = {
                isDraggingSlider = true
                dragPositionMs = it
            },
            onValueChangeFinished = {
                manager.seekTo(dragPositionMs.toLong())
                isDraggingSlider = false
            },
            valueRange = 0f..(state.durationMs.coerceAtLeast(1L).toFloat()),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.12f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTimeMs(if (isDraggingSlider) dragPositionMs.toLong() else state.currentPositionMs),
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = formatTimeMs(state.durationMs),
                color = TextTertiary,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // CONTROLS BAR: Loop, -10s, Play/Pause, +10s, Speed
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Loop button
            IconButton(
                onClick = { manager.toggleLoop() },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = if (state.isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Loop",
                    tint = if (state.isLooping) accentColor else TextTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Seek backward 10s
            IconButton(
                onClick = { manager.seekRelative(-10000L) },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Replay10,
                    contentDescription = "-10 seconds",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Play / Pause prominent circular button
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accentColor, accentColor.copy(alpha = 0.85f))
                        )
                    )
                    .clickable { manager.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Seek forward 10s
            IconButton(
                onClick = { manager.seekRelative(10000L) },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Forward10,
                    contentDescription = "+10 seconds",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Speed cycle button
            IconButton(
                onClick = { manager.cyclePlaybackSpeed() },
                modifier = Modifier.size(38.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${state.playbackSpeed}x",
                        color = if (state.playbackSpeed != 1.0f) accentColor else TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
}

/**
 * Native TextureView surface for rendering hardware-accelerated video frames.
 */
@Composable
private fun VideoTextureSurface(
    manager: MediaPlayerManager
) {
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        manager.attachSurface(Surface(st))
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        manager.detachSurface()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Visualizer animation bars for the audio card in expanded mode.
 */
@Composable
private fun AnimatedAudioWaveVisualizer(
    isPlaying: Boolean,
    color: Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "audio_wave")
    val heights = listOf(12, 24, 38, 18, 42, 28, 14, 32, 20, 36)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.height(48.dp)
    ) {
        heights.forEachIndexed { index, baseHeight ->
            val factor by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = if (isPlaying) 1f else 0.4f,
                animationSpec = infiniteRepeatable(
                    animation = tween(350 + (index * 45), easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$index"
            )

            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height((baseHeight * factor).dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.8f))
            )
        }
    }
}

/**
 * Helper to format timestamps into relative elapsed time strings.
 */
private fun formatTimeAgo(ts: Long): String {
    val diff = (System.currentTimeMillis() - ts).coerceAtLeast(0L)
    val seconds = diff / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        else -> "${hours / 24}d ago"
    }
}

/**
 * Compact spatial glass floating island capsule for video playback sessions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactVideoIslandView(
    session: VlcPlaybackSession,
    accentColor: Color,
    onResume: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val islandShape = RoundedCornerShape(CornerRadiusIsland)
    val fileName = session.meta.title.ifEmpty { session.file.name }
    val resolution = session.meta.resolutionLabel
    val isPlaying = session.isPlayingInVlc

    Box(
        modifier = Modifier
            .widthIn(min = 260.dp, max = 460.dp)
            .fillMaxWidth()
            .height(56.dp)
            .drawBehind {
                val glowRadius = size.maxDimension * 0.75f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.32f),
                            accentColor.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    )
                )
            }
            .clip(islandShape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.45f),
                        accentColor.copy(alpha = 0.40f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = islandShape
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -12f) {
                        onExpand()
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpand
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MiniPlayerBg.copy(alpha = 0.94f), islandShape)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(20.dp)
                .background(accentColor.copy(alpha = 0.24f), islandShape)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Surface2.copy(alpha = 0.84f),
                            MiniPlayerBg.copy(alpha = 0.92f)
                        )
                    ),
                    islandShape
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.92f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.50f),
                            Color.Transparent
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Video Icon + Active Pulsing / Probing Badge
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(CornerRadiusBadgeMedium))
                    .background(accentColor.copy(alpha = 0.18f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusBadgeMedium)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "Video",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                if (session.isProbing) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                } else if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }

            // Center: Marquee Title + Stats (Position / Duration, Resolution Badge)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = fileName,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val statusLabel = if (isPlaying) "Playing" else "Paused"
                    val timeText = if (session.meta.durationMs > 0L) {
                        "$statusLabel • ${session.meta.formattedPosition} / ${session.meta.formattedDuration}"
                    } else {
                        "$statusLabel • ${session.meta.formattedPosition}"
                    }
                    Text(
                        text = timeText,
                        color = if (isPlaying) accentColor else TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (isPlaying) FontWeight.Medium else FontWeight.Normal
                    )

                    if (session.meta.durationMs > 0L) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "(${session.meta.percentWatched}%)",
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (resolution.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(accentColor.copy(alpha = 0.20f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = resolution,
                                color = accentColor,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (session.meta.formattedBitrate.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = session.meta.formattedBitrate,
                            color = TextTertiary,
                            fontSize = 8.5.sp
                        )
                    }
                }
            }

            // Right: Expand/Info Button, Resume Button, Close Button
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onExpand,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Video Stats",
                        tint = TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = onResume,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Resume",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Bottom edge live progress bar indicator
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            if (session.meta.progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(session.meta.progressFraction)
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
        }
    }
}

/**
 * Expanded bottom sheet HUD displaying full video streaming statistics and database cache state.
 */
@Composable
private fun ExpandedVideoStatsHud(
    session: VlcPlaybackSession,
    vlcManager: VlcPlayerManager,
    accentColor: Color,
    onDismiss: () -> Unit,
    onPlayInternal: () -> Unit
) {
    val context = LocalContext.current
    val meta = session.meta

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Drag Pill
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f))
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Header Row: Icon + Title + Close Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(0.8.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(CornerRadiusChip)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = "Video Stats & Metadata",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "VLC Session • SQLite DB Cache",
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(GlassSurfaceLow)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main File Info Card
        InsetGroupedGlassCard(accentHighlight = accentColor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Text(
                    text = meta.title.ifEmpty { session.file.name },
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = meta.rawPath,
                    color = TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Progress Bar with Gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(CornerRadiusBar))
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(meta.progressFraction)
                            .clip(RoundedCornerShape(CornerRadiusBar))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(accentColor, ToastWarmCoral)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val posLabel = if (meta.durationMs > 0L) {
                        "Position: ${meta.formattedPosition} (${meta.percentWatched}%)"
                    } else {
                        "Position: ${meta.formattedPosition} (Live)"
                    }
                    Text(
                        text = posLabel,
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Total: ${meta.formattedDuration.ifEmpty { "Detecting..." }}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2x2 Stats Grid: InsetGroupedGlassCard
        InsetGroupedGlassCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: Resolution & Bitrate
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatMetricColumn(
                        label = "RESOLUTION",
                        value = meta.resolutionLabel.ifEmpty { if (session.isProbing) "Detecting..." else "Standard" },
                        detail = if (meta.dimensionsText.isNotEmpty()) "${meta.dimensionsText} (${meta.aspectRatioText})" else "Pending probe",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricColumn(
                        label = "STREAM BITRATE",
                        value = meta.formattedBitrate.ifEmpty { if (session.isProbing) "Probing..." else "Adaptive" },
                        detail = meta.mimeType.ifEmpty { "video/stream" },
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                InsetGlassDivider(startIndent = 14.dp)

                // Row 2: File Size & Cache / Tracking Status
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatMetricColumn(
                        label = "FILE SIZE",
                        value = if (meta.fileSize > 0L) IntentUtils.formatFileSize(meta.fileSize) else IntentUtils.formatFileSize(session.file.size),
                        detail = "Remote Stream",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricColumn(
                        label = "PLAYBACK STATUS",
                        value = if (session.isPlayingInVlc) "Active in VLC" else "Paused",
                        detail = if (session.isPlayingInVlc) "Live tracking active" else "DB Synced (${formatTimeAgo(meta.lastWatchedTs)})",
                        accentColor = if (session.isPlayingInVlc) accentColor else StreamerGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassButton(
                text = "Resume Video",
                onClick = {
                    onDismiss()
                    vlcManager.launchVlc(
                        context = context,
                        file = session.file,
                        streamUrl = session.streamUrl,
                        resume = true
                    )
                },
                icon = Icons.Default.PlayArrow,
                isPrimary = true,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            )

            GlassButton(
                text = "Internal Player",
                onClick = onPlayInternal,
                icon = Icons.Default.PlayArrow,
                isPrimary = false,
                accentColor = TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Secondary Utility Actions: Clear Progress or Dismiss
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(
                text = "Clear Saved Position",
                onClick = {
                    vlcManager.clearProgress(session.rawPath)
                    onDismiss()
                },
                isPrimary = false,
                accentColor = AaxionDanger,
                cornerRadius = CornerRadiusChip
            )

            GlassButton(
                text = "Dismiss Island",
                onClick = onDismiss,
                isPrimary = false,
                cornerRadius = CornerRadiusChip
            )
        }
    }
}

/**
 * Stat column layout for inspection grid in the video stats HUD.
 */
@Composable
private fun StatMetricColumn(
    label: String,
    value: String,
    detail: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = TextTertiary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = detail,
            color = accentColor.copy(alpha = 0.85f),
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

