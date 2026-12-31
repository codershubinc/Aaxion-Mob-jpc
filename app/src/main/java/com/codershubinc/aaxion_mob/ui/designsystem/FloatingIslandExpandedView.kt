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


@Composable
internal fun ExpandedIslandView(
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

