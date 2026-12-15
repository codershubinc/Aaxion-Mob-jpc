package com.codershubinc.aaxion_mob.feature.music.immersive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codershubinc.aaxion_mob.core.model.buildSymmetricWaveformProfile
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.MiniPlayerBg
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

/**
 * Interactive symmetric waveform bar scrubber with tap/drag seeking,
 * leaf-only position reads, larger elapsed/total timestamps aligned at both ends of the bar,
 * and a floating timestamp preview tooltip above the thumb while dragging.
 */
@Composable
internal fun DragSafeWaveformScrubber(
    seedKey: String,
    durationMs: Long,
    manager: MusicPlayerHandler,
    primaryAccent: Color,
    modifier: Modifier = Modifier
) {
    val profile = remember(seedKey) { buildSymmetricWaveformProfile(seedKey, barCount = 54) }
    val playbackPositionMs by remember(manager) {
        manager.state.map { it.currentPositionMs }.distinctUntilChanged()
    }.collectAsState(initial = 0L)
    val playbackFraction = if (durationMs > 0L) {
        (playbackPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableIntStateOf(1) }

    val activeFraction = if (isDragging) dragFraction else playbackFraction
    val displayElapsedMs = if (isDragging && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else {
        playbackPositionMs
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (isDragging && durationMs > 0L) {
                val previewMs = (dragFraction * durationMs).toLong()
                val density = LocalDensity.current
                val pillHalfPx = with(density) { 28.dp.roundToPx() }
                val thumbXPx = (dragFraction * widthPx).roundToInt()
                    .coerceIn(pillHalfPx, (widthPx - pillHalfPx).coerceAtLeast(pillHalfPx))

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(thumbXPx - pillHalfPx, 0) }
                        .clip(RoundedCornerShape(8.dp))
                        .background(MiniPlayerBg)
                        .border(1.dp, primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = formatTimeMs(previewMs),
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .onSizeChanged { size -> widthPx = size.width.coerceAtLeast(1) }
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
                                        currentFrac = (change.position.x / size.width.coerceAtLeast(1))
                                            .coerceIn(0f, 1f)
                                        dragFraction = currentFrac
                                        change.consume()
                                    }
                                }
                                manager.seekTo((currentFrac * durationMs).toLong())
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
                        color = if (isPlayed) primaryAccent else Color.White.copy(alpha = 0.16f),
                        topLeft = Offset(x, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }

                // Crisp thumb hairline
                drawLine(
                    color = TextPrimary,
                    start = Offset(thumbX, 0f),
                    end = Offset(thumbX, size.height),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimeMs(displayElapsedMs),
                color = if (isDragging) primaryAccent else TextPrimary.copy(alpha = 0.90f),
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
    }
}

/**
 * Centered playback transport controls (Shuffle, Prev, -10s, Play/Pause FAB, +10s, Next, Repeat).
 */
@Composable
internal fun ImmersiveTransportCluster(
    isPlaying: Boolean,
    isShuffle: Boolean,
    isLooping: Boolean,
    primaryAccent: Color,
    fabSize: Dp,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onReplay10: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onForward10: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = "Shuffle",
                tint = if (isShuffle) primaryAccent else MusicTextMuted,
                modifier = Modifier.size(19.dp)
            )
        }

        IconButton(onClick = onPrevious, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                tint = TextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        IconButton(onClick = onReplay10, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.Replay10,
                contentDescription = "Rewind 10 seconds",
                tint = MusicTextSecondary,
                modifier = Modifier.size(21.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(fabSize)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = primaryAccent.copy(alpha = 0.55f),
                    spotColor = primaryAccent.copy(alpha = 0.65f)
                )
                .clip(CircleShape)
                .background(primaryAccent)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.Black,
                modifier = Modifier.size(30.dp)
            )
        }

        IconButton(onClick = onForward10, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.Forward10,
                contentDescription = "Forward 10 seconds",
                tint = MusicTextSecondary,
                modifier = Modifier.size(21.dp)
            )
        }

        IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = TextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        IconButton(onClick = onToggleRepeat, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                contentDescription = "Repeat",
                tint = if (isLooping) primaryAccent else MusicTextMuted,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Hardware media stream volume mute button and slider bidirectionally synced
 * with device `STREAM_MUSIC` hardware volume changes, mute state, and lifecycle resume.
 */
@Composable
internal fun DeviceVolumeControl(
    primaryAccent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }

    fun readDeviceVolumeFraction(): Float {
        val mgr = audioManager ?: return 0.75f
        val isStreamMuted = runCatching { mgr.isStreamMute(AudioManager.STREAM_MUSIC) }.getOrDefault(false)
        if (isStreamMuted) return 0f
        val current = mgr.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    }

    var volumeFraction by remember(audioManager) {
        mutableFloatStateOf(readDeviceVolumeFraction())
    }
    var preMuteFraction by remember {
        mutableFloatStateOf(readDeviceVolumeFraction().takeIf { it > 0.05f } ?: 0.75f)
    }
    var isDraggingSlider by remember { mutableStateOf(false) }

    val syncFromDevice: () -> Unit = {
        if (!isDraggingSlider) {
            val latest = readDeviceVolumeFraction()
            volumeFraction = latest
            if (latest > 0.05f) {
                preMuteFraction = latest
            }
        }
    }

    DisposableEffect(context, audioManager, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                if (action == "android.media.VOLUME_CHANGED_ACTION") {
                    val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    if (streamType == -1 || streamType == AudioManager.STREAM_MUSIC) {
                        syncFromDevice()
                    }
                } else if (action == "android.media.STREAM_MUTE_CHANGED_ACTION") {
                    val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    if (streamType == -1 || streamType == AudioManager.STREAM_MUSIC) {
                        syncFromDevice()
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
        }
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }

        val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                syncFromDevice()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver
            )
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncFromDevice()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        syncFromDevice()

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    val isMuted = volumeFraction <= 0.01f

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = {
                val target = if (isMuted) {
                    preMuteFraction.coerceAtLeast(0.25f)
                } else {
                    preMuteFraction = volumeFraction.coerceAtLeast(0.25f)
                    0f
                }
                volumeFraction = target
                val streamVol = (target * maxVolume).roundToInt().coerceIn(0, maxVolume)
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, streamVol, 0)
            },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (isMuted) "Unmute" else "Mute",
                tint = if (isMuted) MusicTextMuted else primaryAccent,
                modifier = Modifier.size(18.dp)
            )
        }

        Slider(
            value = volumeFraction,
            onValueChange = { frac ->
                isDraggingSlider = true
                volumeFraction = frac
                if (frac > 0.05f) {
                    preMuteFraction = frac
                }
                val streamVol = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                val currentVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1
                if (streamVol != currentVol) {
                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, streamVol, 0)
                }
            },
            onValueChangeFinished = {
                isDraggingSlider = false
                volumeFraction = readDeviceVolumeFraction()
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = primaryAccent,
                activeTrackColor = primaryAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
        )
    }
}
