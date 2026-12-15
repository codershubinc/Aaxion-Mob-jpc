package com.codershubinc.aaxion_mob.feature.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueSession
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.feature.music.BoundedSquareThumb
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Pure summary metrics derived from a saved/active music queue session for homepage display.
 */
data class ContinueMusicStatsSummary(
    val songTitle: String,
    val subtitleLine: String,
    val statsLine: String,
    val queueBadgeText: String,
    val progressFraction: Float
)

/**
 * Computes formatted last-played song stats from the current queue state and track timestamps.
 */
fun buildContinueMusicStats(
    session: SavedAudioQueueSession,
    livePositionMs: Long? = null,
    liveDurationMs: Long? = null,
    isActivelyPlaying: Boolean = false
): ContinueMusicStatsSummary {
    val activeTrack = session.activeTrack
    val totalCount = session.items.size.coerceAtLeast(1)
    val trackPosNumber = (session.currentIndex + 1).coerceIn(1, totalCount)

    val effPosition = (livePositionMs ?: session.positionMs).coerceAtLeast(0L)
    val effDuration = (liveDurationMs?.takeIf { it > 0L }
        ?: session.durationMs.takeIf { it > 0L }
        ?: activeTrack?.durationMs
        ?: 0L).coerceAtLeast(0L)

    val frac = if (effDuration > 0L) {
        (effPosition.toFloat() / effDuration.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val pct = (frac * 100f).toInt().coerceIn(0, 100)
    val totalQueueMinutes = ((session.items.sumOf { it.durationMs }.coerceAtLeast(0L)) / 60_000L).toInt()

    val cleanTitle = cleanMusicTitle(activeTrack?.title ?: "Music Queue")
    val artist = activeTrack?.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
    val album = activeTrack?.album?.takeIf { it.isNotBlank() && !it.equals(cleanTitle, ignoreCase = true) }
    val subtitle = if (album != null) "$artist • $album" else artist

    val timeSpan = if (effDuration > 0L) {
        "${formatTimeMs(effPosition)} / ${formatTimeMs(effDuration)} • $pct%"
    } else if (effPosition > 0L) {
        "At ${formatTimeMs(effPosition)}"
    } else {
        "Ready to resume"
    }

    val queueSummary = if (totalQueueMinutes > 0) {
        "$timeSpan • ${totalQueueMinutes}m queue"
    } else {
        timeSpan
    }

    val modeTag = when {
        isActivelyPlaying -> "PLAYING • $trackPosNumber/$totalCount"
        session.isShuffled -> "SHUFFLE • $trackPosNumber/$totalCount"
        else -> "TRACK $trackPosNumber OF $totalCount"
    }

    return ContinueMusicStatsSummary(
        songTitle = cleanTitle,
        subtitleLine = subtitle,
        statsLine = queueSummary,
        queueBadgeText = modeTag,
        progressFraction = frac
    )
}

private data class ActiveMusicCardMeta(
    val isVisible: Boolean = false,
    val isPlaying: Boolean = false,
    val currentRawPath: String? = null,
    val durationMs: Long = 0L
)

/**
 * Dedicated HomeScreen card displaying "Continue Your Music" with last-played song telemetry,
 * queue index stats, leaf-isolated progress bar, and instant resume-from-saved-position action.
 */
@Composable
fun ContinueMusicCard(
    serverUri: String,
    token: String,
    onOpenMusicLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White
    val recentManager = remember(context) { RecentPlaybackManager.getInstance(context) }
    val musicHandler = remember(context) { MusicPlayerHandler.getInstance(context) }

    val savedQueue by recentManager.savedAudioQueue.collectAsState()
    val musicMeta by remember(musicHandler) {
        musicHandler.state.map { s ->
            ActiveMusicCardMeta(
                isVisible = s.isVisible,
                isPlaying = s.isPlaying,
                currentRawPath = s.currentFile?.rawPath,
                durationMs = s.durationMs
            )
        }.distinctUntilChanged()
    }.collectAsState(initial = ActiveMusicCardMeta())

    val cardShape = RoundedCornerShape(CornerRadiusCard)
    val queue = savedQueue
    val activeTrack = queue?.activeTrack

    AnimatedContent(
        targetState = (queue != null && activeTrack != null),
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
        },
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        label = "continue_music_card_transition"
    ) { hasSavedQueue ->
    if (!hasSavedQueue || queue == null || activeTrack == null) {
        // Compact entry state before any queue session is recorded
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            MusicSpotlightDark,
                            Surface1.copy(alpha = 0.96f)
                        )
                    )
                )
                .border(0.9.dp, GlassHairline, cardShape)
                .clickable(onClick = onOpenMusicLibrary)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(accentColor.copy(alpha = 0.18f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusPill)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Headphones,
                    contentDescription = "Continue Your Music",
                    tint = accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Continue Your Music",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Open your library to start a queue",
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSans
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Music Library",
                tint = MusicTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    } else {

    val isLoadedInHandler = musicMeta.isVisible && musicMeta.currentRawPath == activeTrack.rawPath
    val isActivelyPlaying = isLoadedInHandler && musicMeta.isPlaying

    val artworkUrl = remember(activeTrack.imagePath, activeTrack.artworkUrl, serverUri, token) {
        if (activeTrack.isLibraryTrack && activeTrack.imagePath.isNotBlank() && serverUri.isNotBlank()) {
            AaxionUrlBuilder.buildMusicArtworkUrl(serverUri, activeTrack.imagePath, token)
        } else {
            activeTrack.artworkUrl
        }
    }

    val livePos by remember(musicHandler, isLoadedInHandler, queue.positionMs) {
        musicHandler.state.map { s ->
            if (isLoadedInHandler) s.currentPositionMs else queue.positionMs
        }.distinctUntilChanged()
    }.collectAsState(initial = queue.positionMs)

    val stats = remember(queue, livePos, musicMeta.durationMs, isActivelyPlaying) {
        buildContinueMusicStats(
            session = queue,
            livePositionMs = livePos,
            liveDurationMs = if (isLoadedInHandler) musicMeta.durationMs else null,
            isActivelyPlaying = isActivelyPlaying
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isActivelyPlaying) 0.22f else 0.14f),
                        MusicSpotlightDark,
                        Surface1
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (isActivelyPlaying) accentColor.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.28f),
                shape = cardShape
            )
            .clickable {
                if (isLoadedInHandler) {
                    musicHandler.setExpanded(true)
                } else {
                    musicHandler.resumeSavedQueue(queue, token, serverUri)
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top eyebrow row: section label + queue position chip + library/dismiss buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "CONTINUE YOUR MUSIC",
                        color = accentColor,
                        fontSize = 10.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusChip))
                            .background(MusicSearchFill)
                            .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusChip))
                            .clickable(onClick = onOpenMusicLibrary)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stats.queueBadgeText,
                            color = if (isActivelyPlaying) accentColor else TextPrimary,
                            fontSize = 9.5.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }

                    IconButton(
                        onClick = { recentManager.clearAudioQueueSession() },
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear Music Session",
                            tint = MusicTextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Main song row: Cover Art + Song Title / Artist / Live Stats + Resume Play/Pause FAB
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BoundedSquareThumb(
                    artworkUrl = artworkUrl,
                    size = 58.dp,
                    cornerRadius = 12.dp,
                    accentTint = accentColor
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stats.songTitle,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stats.subtitleLine,
                        color = MusicTextSecondary,
                        fontSize = 12.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stats.statsLine,
                        color = if (isActivelyPlaying) accentColor else MusicTextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = JetBrainsMono,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .clickable {
                            if (isLoadedInHandler) {
                                musicHandler.togglePlayPause()
                            } else {
                                musicHandler.resumeSavedQueue(queue, token, serverUri)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActivelyPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isActivelyPlaying) "Pause Music" else "Resume Music",
                        tint = onAccentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Bottom edge queue playback progress track
        if (stats.progressFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(stats.progressFraction)
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
        }
    }
    }
    }
}
