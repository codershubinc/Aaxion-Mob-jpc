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
 * Expanded bottom sheet HUD displaying full video streaming statistics and database cache state.
 */
@Composable
internal fun ExpandedVideoStatsHud(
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

