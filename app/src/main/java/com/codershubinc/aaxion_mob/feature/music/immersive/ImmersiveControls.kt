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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codershubinc.aaxion_mob.core.model.buildSymmetricWaveformProfile
import com.codershubinc.aaxion_mob.feature.music.player.AudioOutputKind
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.feature.music.player.audioOutputIcon
import com.codershubinc.aaxion_mob.feature.music.player.openSystemAudioOutputSwitcher
import com.codershubinc.aaxion_mob.feature.music.player.rememberActiveAudioOutputDevice
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

/**
 * Interactive symmetric waveform bar scrubber with tap/drag seeking,
 * leaf-only position reads, and larger elapsed/total timestamps placed above both ends of the bar.
 */
@Composable
internal fun DragSafeWaveformScrubber(
    seedKey: String,
    durationMs: Long,
    manager: MusicPlayerHandler,
    primaryAccent: Color,
    modifier: Modifier = Modifier
) {
    val appAccent = LocalAccentColor.current
    val profile = remember(seedKey) { buildSymmetricWaveformProfile(seedKey, barCount = 54) }
    val playbackPositionMs by remember(manager) {
        manager.state.map { it.currentPositionMs }.distinctUntilChanged()
    }.collectAsState(initial = 0L)
    val bufferedFraction by remember(manager) {
        manager.state.map { it.bufferedFraction }.distinctUntilChanged()
    }.collectAsState(initial = 0f)
    val playbackFraction = if (durationMs > 0L) {
        (playbackPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val activeFraction = if (isDragging) dragFraction else playbackFraction
    val displayElapsedMs = if (isDragging && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else {
        playbackPositionMs
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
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
            val bufferX = (bufferedFraction * size.width).coerceIn(thumbX, size.width)

            profile.forEachIndexed { idx, amp ->
                val x = idx * (barW + gap)
                val barH = (size.height * amp).coerceAtLeast(4f)
                val top = midY - barH / 2f
                val barMidX = x + barW * 0.5f
                val barColor = when {
                    barMidX <= thumbX -> primaryAccent
                    barMidX <= bufferX -> Color.White.copy(alpha = 0.42f)
                    else -> Color.White.copy(alpha = 0.14f)
                }
                drawRoundRect(
                    color = barColor,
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

        val playButtonCorner by animateDpAsState(
            targetValue = if (isPlaying) fabSize / 2 else CornerRadiusMedium,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "immersive_play_corner_radius"
        )
        val playButtonShape = RoundedCornerShape(playButtonCorner)

        Box(
            modifier = Modifier
                .size(fabSize)
                .shadow(
                    elevation = 14.dp,
                    shape = playButtonShape,
                    ambientColor = primaryAccent.copy(alpha = 0.45f),
                    spotColor = primaryAccent.copy(alpha = 0.55f)
                )
                .clip(playButtonShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(primaryAccent, primaryAccent.copy(alpha = 0.85f))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = GlassBrushes.specularBorder(Color.White.copy(alpha = 0.35f)),
                    shape = playButtonShape
                )
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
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

/**
 * Spotify-style active output route badge displaying the hardware icon (Earbuds / Headphones / Speaker)
 * plus Bluetooth battery percentage + battery glyph when connected via Bluetooth (omitting long device names).
 */
@Composable
fun AudioOutputDeviceBadge(
    primaryAccent: Color,
    compact: Boolean = false,
    autoRequestBtPermission: Boolean = !compact,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appAccent = LocalAccentColor.current
    val outputDevice = rememberActiveAudioOutputDevice(autoRequestBtPermission = autoRequestBtPermission)
    val pillShape = RoundedCornerShape(if (compact) CornerRadiusSmall else CornerRadiusPill)
    val accentTint = if (outputDevice.isExternal) appAccent else com.codershubinc.aaxion_mob.ui.theme.TextSecondary
    val bgColor = if (outputDevice.isExternal) appAccent.copy(alpha = 0.14f) else Surface2
    val batteryPct = if (outputDevice.kind == AudioOutputKind.BLUETOOTH) outputDevice.batteryPercent else null

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(bgColor)
            .border(
                width = 1.dp,
                brush = GlassBrushes.specularBorder(if (outputDevice.isExternal) appAccent else null),
                shape = pillShape
            )
            .clickable { openSystemAudioOutputSwitcher(context) }
            .padding(
                horizontal = if (compact) 6.dp else 10.dp,
                vertical = if (compact) 3.dp else 6.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Icon(
            imageVector = audioOutputIcon(outputDevice),
            contentDescription = outputDevice.name,
            tint = accentTint,
            modifier = Modifier.size(if (compact) 13.dp else 16.dp)
        )

        if (batteryPct != null) {
            val batteryColor = when {
                batteryPct <= 15 -> AaxionDanger
                batteryPct <= 30 -> AccentAmber
                else -> AccentEmerald
            }
            CompactBatteryGlyph(
                percent = batteryPct,
                fillColor = batteryColor,
                compact = compact
            )
            Text(
                text = "$batteryPct%",
                color = batteryColor,
                fontSize = if (compact) 10.sp else 11.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun CompactBatteryGlyph(
    percent: Int,
    fillColor: Color,
    compact: Boolean
) {
    val bodyW = if (compact) 13.dp else 16.dp
    val bodyH = if (compact) 8.dp else 9.5.dp
    val frac = (percent / 100f).coerceIn(0f, 1f)

    Canvas(
        modifier = Modifier
            .width(bodyW + 2.dp)
            .height(bodyH)
    ) {
        val nubW = 2.dp.toPx()
        val rectW = size.width - nubW - 0.5.dp.toPx()
        val stroke = 1.dp.toPx()
        val corner = 2.dp.toPx()

        // Outer battery shell
        drawRoundRect(
            color = Color.White.copy(alpha = 0.50f),
            topLeft = Offset.Zero,
            size = Size(rectW, size.height),
            cornerRadius = CornerRadius(corner, corner),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
        )

        // Positive terminal nub
        val nubH = size.height * 0.46f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.50f),
            topLeft = Offset(rectW + 0.5.dp.toPx(), (size.height - nubH) / 2f),
            size = Size(nubW, nubH),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )

        // Charge fill bar
        val inset = stroke + 0.8.dp.toPx()
        val innerMaxW = (rectW - inset * 2f).coerceAtLeast(1f)
        val innerH = (size.height - inset * 2f).coerceAtLeast(1f)
        if (frac > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(inset, inset),
                size = Size((innerMaxW * frac).coerceAtLeast(1.5.dp.toPx()), innerH),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}

/**
 * Compact OLED gear options button placed next to the volume bar containing playback speed,
 * audio output switcher, playlist save, external player launch, and stop/close player.
 */
@Composable
internal fun ImmersiveGearMenuButton(
    playbackSpeed: Float,
    hasQueueItems: Boolean,
    primaryAccent: Color,
    onSelectSpeed: (Float) -> Unit,
    onSavePlaylist: () -> Unit,
    onOpenExternal: () -> Unit,
    onClosePlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appAccent = LocalAccentColor.current
    var expanded by remember { mutableStateOf(false) }
    val hasCustomSpeed = kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f

    Box(modifier = modifier) {
        GlassPillIconButton(
            onClick = { expanded = true },
            icon = Icons.Default.Settings,
            contentDescription = "Player options",
            size = 34.dp,
            iconSize = 17.dp,
            tint = if (hasCustomSpeed) appAccent else com.codershubinc.aaxion_mob.ui.theme.TextSecondary,
            accentHighlight = if (hasCustomSpeed) appAccent else null
        )

        GlassContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            accentHighlight = appAccent
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "PLAYBACK SPEED",
                    color = MusicTextMuted,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        val isSelected = kotlin.math.abs(playbackSpeed - speed) < 0.01f
                        val label = if (speed == 1.0f) "1x" else "${speed}x"
                        val pillShape = RoundedCornerShape(CornerRadiusSmall)
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (isSelected) appAccent.copy(alpha = 0.20f) else Surface1)
                                .border(
                                    1.dp,
                                    GlassBrushes.specularBorder(if (isSelected) appAccent else null),
                                    pillShape
                                )
                                .clickable {
                                    onSelectSpeed(speed)
                                    expanded = false
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) appAccent else MusicTextSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            GlassMenuDivider(modifier = Modifier.padding(vertical = 4.dp))

            if (hasQueueItems) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Save Queue as Playlist",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null,
                            tint = appAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        onSavePlaylist()
                    }
                )
            }

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Switch Audio Output",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = MusicTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    expanded = false
                    openSystemAudioOutputSwitcher(context)
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Open in Another App",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = null,
                        tint = MusicTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onOpenExternal()
                }
            )

            GlassMenuDivider(modifier = Modifier.padding(vertical = 4.dp))

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Stop & Close Player",
                        color = AaxionDanger,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = AaxionDanger,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onClosePlayer()
                }
            )
        }
    }
}
