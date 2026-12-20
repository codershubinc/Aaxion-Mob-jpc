package com.codershubinc.aaxion_mob.feature.home.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.stats.MusicStatsBackupManager
import com.codershubinc.aaxion_mob.core.media.stats.NowPlayingStateDto
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncManager
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.feature.music.BoundedSquareThumb
import com.codershubinc.aaxion_mob.feature.music.immersive.RemoteImmersiveViewerDialog
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary

/**
 * Shared artwork resolver for remote device playback states:
 * library artwork -> local stats JPEG -> server `/api/v1/music/stats/artwork/{songKey}?tkn=...`.
 */
fun resolveRemoteArtworkUrl(
    state: NowPlayingStateDto,
    backupManager: MusicStatsBackupManager,
    serverUri: String,
    token: String
): String? {
    val libArt = state.trackId.takeIf { it > 0L }
        ?.let { MusicLibraryRepository.getInstance().findTrackById(it) }
        ?.imagePath
        ?.takeIf { it.isNotBlank() }
    return when {
        libArt != null && serverUri.isNotBlank() ->
            AaxionUrlBuilder.buildMusicArtworkUrl(serverUri, libArt, token)
        state.songKey.isNotBlank() && backupManager.getArtworkFileForSongKey(state.songKey).exists() ->
            Uri.fromFile(backupManager.getArtworkFileForSongKey(state.songKey)).toString()
        state.songKey.isNotBlank() && serverUri.isNotBlank() && token.isNotBlank() -> {
            val base = ApiEndpoints.url(serverUri, "${ApiEndpoints.MUSIC_STATS.ARTWORK}/${state.songKey}")
            "$base?tkn=${Uri.encode(token)}"
        }
        else -> null
    }
}

/**
 * Pure selector returning the best active remote device playback state (excluding this device).
 * Prefers `"Playing"` devices over `"Paused"` ones; ignores `"Stopped"` or blank titles.
 */
internal fun selectRemoteNowPlaying(
    activeNowPlaying: NowPlayingStateDto?,
    deviceStates: List<NowPlayingStateDto>,
    localDeviceId: String
): NowPlayingStateDto? {
    val candidates = buildList {
        if (activeNowPlaying != null) add(activeNowPlaying)
        addAll(deviceStates)
    }.filter { state ->
        state.deviceId.isNotBlank() &&
            state.deviceId != localDeviceId &&
            state.title.isNotBlank() &&
            !state.playbackStatus.equals("Stopped", ignoreCase = true)
    }
    if (candidates.isEmpty()) return null
    return candidates.firstOrNull { it.playbackStatus.equals("Playing", ignoreCase = true) }
        ?: candidates.maxByOrNull { it.updatedAtMs }
}

/**
 * Responsive slot rendering [ContinueMusicCard] and [RemoteNowPlayingCard] side-by-side
 * on wide/tablet layouts when both are present, or stacked cleanly on compact screens.
 */
@Composable
fun MusicContinueAndRemoteSlot(
    serverUri: String,
    token: String,
    isWideLayout: Boolean,
    showLocalContinue: Boolean,
    onOpenMusicLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val syncManager = remember(context) { StatsSyncManager.getInstance(context) }
    val syncStatus by syncManager.syncStatus.collectAsState()
    val localDeviceId = remember(context) {
        DataStoreManager.getOrCreateStatsIdentity(context).deviceId
    }
    val hasRemote = remember(syncStatus.activeNowPlaying, syncStatus.deviceStates, localDeviceId) {
        selectRemoteNowPlaying(syncStatus.activeNowPlaying, syncStatus.deviceStates, localDeviceId) != null
    }
    val remoteQueueMeta = syncStatus.remoteQueuePrompt

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isWideLayout && showLocalContinue && hasRemote) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ContinueMusicCard(
                    serverUri = serverUri,
                    token = token,
                    onOpenMusicLibrary = onOpenMusicLibrary,
                    modifier = Modifier.weight(1f)
                )
                RemoteNowPlayingCard(
                    serverUri = serverUri,
                    token = token,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            if (showLocalContinue) {
                ContinueMusicCard(
                    serverUri = serverUri,
                    token = token,
                    onOpenMusicLibrary = onOpenMusicLibrary
                )
            }
            RemoteNowPlayingCard(
                serverUri = serverUri,
                token = token
            )
        }

        if (remoteQueueMeta != null) {
            val accentColor = LocalAccentColor.current
            val cardShape = RoundedCornerShape(CornerRadiusCard)
            val fromDevice = remoteQueueMeta.lastDeviceName.ifBlank { "another device" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(MusicSpotlightDark)
                    .border(1.dp, accentColor.copy(alpha = 0.35f), cardShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Resume queue from $fromDevice",
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${remoteQueueMeta.queueLabel} • ${remoteQueueMeta.itemCount} tracks",
                        color = MusicTextMuted,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AaxionButton(
                    text = "Resume",
                    variant = AaxionButtonVariant.TONAL,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor,
                    onClick = { syncManager.resumeRemoteQueuePrompt() }
                )
                AaxionButton(
                    text = "Dismiss",
                    variant = AaxionButtonVariant.GHOST,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor,
                    onClick = { syncManager.dismissRemoteQueuePrompt() }
                )
            }
        }
    }
}

/**
 * Compact Remote Player Card placed next to [ContinueMusicCard] when another Aaxion device
 * is actively playing or paused. Tapping opens [RemoteImmersiveViewerDialog].
 */
@Composable
fun RemoteNowPlayingCard(
    serverUri: String,
    token: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val syncManager = remember(context) { StatsSyncManager.getInstance(context) }
    val backupManager = remember(context) { MusicStatsBackupManager.getInstance(context) }
    val localDeviceId = remember(context) { DataStoreManager.getOrCreateStatsIdentity(context).deviceId }
    val syncStatus by syncManager.syncStatus.collectAsState()

    val remoteState = remember(syncStatus.activeNowPlaying, syncStatus.deviceStates, localDeviceId) {
        selectRemoteNowPlaying(
            activeNowPlaying = syncStatus.activeNowPlaying,
            deviceStates = syncStatus.deviceStates,
            localDeviceId = localDeviceId
        )
    }

    var viewerOpen by remember { mutableStateOf(false) }

    val resolveArtworkUrl: (NowPlayingStateDto) -> String? = remember(serverUri, token) {
        { state -> resolveRemoteArtworkUrl(state, backupManager, serverUri, token) }
    }

    AnimatedVisibility(
        visible = remoteState != null,
        enter = expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(animationSpec = tween(220)),
        exit = shrinkVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
        ) + fadeOut(animationSpec = tween(180)),
        modifier = modifier
    ) {
        val active = remoteState ?: return@AnimatedVisibility
        val isPlaying = active.playbackStatus.equals("Playing", ignoreCase = true)
        val deviceName = active.deviceName.ifBlank { active.platform.ifBlank { "Other Device" } }
        val artworkUrl = remember(active.songKey, active.trackId, active.title) { resolveArtworkUrl(active) }
        val progress = if (active.durationMs > 0L) {
            (active.positionMs.toFloat() / active.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val cardShape = RoundedCornerShape(CornerRadiusCard)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.14f), MusicSpotlightDark, Surface1)
                    )
                )
                .border(1.dp, accentColor.copy(alpha = 0.35f), cardShape)
                .clickable { viewerOpen = true }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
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
                        tint = if (isPlaying) AccentEmerald else accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Playing on $deviceName",
                        color = if (isPlaying) AccentEmerald else accentColor,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusChip))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "View Remote",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BoundedSquareThumb(
                    artworkUrl = artworkUrl,
                    size = 54.dp,
                    cornerRadius = CornerRadiusChip,
                    accentTint = accentColor,
                    fallbackIcon = Icons.Rounded.MusicNote
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = cleanMusicTitle(active.title),
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = active.artists.joinToString(", ").ifBlank { active.album.ifBlank { deviceName } },
                        color = MusicTextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (active.durationMs > 0L) {
                            "${formatTimeMs(active.positionMs)} / ${formatTimeMs(active.durationMs)}"
                        } else {
                            active.playbackStatus
                        },
                        color = MusicTextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = JetBrainsMono,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AaxionIconButton(
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause remote" else "Play remote",
                        variant = AaxionButtonVariant.PRIMARY,
                        size = 38.dp,
                        iconSize = 20.dp,
                        accentColor = accentColor,
                        onClick = {
                            syncManager.wsClient.sendRemoteCommand(active.deviceId, "playpause")
                        }
                    )
                    AaxionIconButton(
                        icon = Icons.Default.SkipNext,
                        contentDescription = "Next track on $deviceName",
                        variant = AaxionButtonVariant.SECONDARY,
                        size = 38.dp,
                        iconSize = 18.dp,
                        accentColor = accentColor,
                        onClick = {
                            syncManager.wsClient.sendRemoteCommand(active.deviceId, "next")
                        }
                    )
                }
            }

            if (active.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(CornerRadiusMicro))
                        .background(Surface2)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(CornerRadiusMicro))
                            .background(accentColor)
                    )
                }
            }
        }
    }

    if (viewerOpen && remoteState != null) {
        RemoteImmersiveViewerDialog(
            initialState = remoteState,
            resolveArtworkUrl = resolveArtworkUrl,
            onDismiss = { viewerOpen = false }
        )
    }
}
