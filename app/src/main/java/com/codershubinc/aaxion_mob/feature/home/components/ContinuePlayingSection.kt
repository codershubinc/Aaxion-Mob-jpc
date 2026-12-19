package com.codershubinc.aaxion_mob.feature.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

enum class RecentMediaFilter(val label: String) {
    ALL("All"),
    VIDEO("Videos"),
    AUDIO("Music")
}

@Composable
fun ContinuePlayingSection(
    serverUri: String,
    token: String,
    accentColor: Color,
    onNavigateToDrive: (path: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val recentManager = remember { RecentPlaybackManager.getInstance(context) }
    val recentItems by recentManager.recentItems.collectAsState()
    val playerManager = remember { MediaPlayerManager.getInstance(context) }
    val playerState by playerManager.state.collectAsState()
    val vlcManager = remember { VlcPlayerManager.getInstance(context) }
    val vlcSession by vlcManager.activeSession.collectAsState()
    val omdbDb = remember { OmdbMetadataCacheDb.getInstance(context) }
    val omdbCache by omdbDb.cachedItems.collectAsState()
    val videoMetaDb = remember { VideoMetadataCacheDb.getInstance(context) }

    // Sync playback state from cache on active session updates
    LaunchedEffect(Unit, vlcSession?.meta?.positionMs, vlcSession?.isPlayingInVlc, omdbCache.size) {
        withContext(Dispatchers.IO) {
            recentManager.refreshFromCache(context)
        }
    }

    // Background prefetch for top video metadata and artwork
    LaunchedEffect(recentItems.size, serverUri) {
        if (serverUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                var anyUpdated = false
                val videoItems = recentItems.filter { it.isVideo }.take(8)
                for (item in videoItems) {
                    val parsed = MediaTitleParser.parse(item.rawPath.substringAfterLast('/'))
                    if (omdbDb.getForMedia(parsed, item.rawPath) == null) {
                        val fetched = OmdbClient.fetchMetadata(context, parsed, item.rawPath)
                        if (fetched != null) {
                            anyUpdated = true
                        }
                    }
                }
                if (anyUpdated) {
                    recentManager.refreshFromCache(context)
                }
            }
        }
    }

    // Periodic refresh loop to ensure positions update
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(15_000L)
            withContext(Dispatchers.IO) {
                recentManager.refreshFromCache(context)
            }
        }
    }

    val videoItems = remember(recentItems) { recentItems.filter { it.isVideo } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            title = "CONTINUE PLAYING",
            actionText = if (videoItems.isNotEmpty()) "Clear" else null,
            accentColor = accentColor,
            onActionClick = { recentManager.clearAll() }
        )

        AnimatedContent(
            targetState = videoItems.isEmpty(),
            transitionSpec = {
                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
            },
            label = "continue_playing_state"
        ) { isEmpty ->
        if (isEmpty) {
            InsetGroupedGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(0.5.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircleOutline,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No Recent Videos",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Movies and series you watch will appear here for instant resume.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(videoItems.take(12), key = { it.rawPath }) { item ->
                    val fileItem = item.toFileItem()
                    val streamUrl = AaxionUrlBuilder.buildStreamUrl(serverUri, item.rawPath, token)

                    val isPlayingInVlc = vlcSession?.rawPath == item.rawPath && vlcSession?.isPlayingInVlc == true
                    val isPlayingInternal = playerState.isPlaying && playerState.currentFile?.rawPath == item.rawPath

                    val livePositionMs = when {
                        isPlayingInVlc -> vlcSession?.meta?.positionMs
                        isPlayingInternal -> playerState.currentPositionMs
                        else -> null
                    }
                    val liveDurationMs = when {
                        isPlayingInVlc -> vlcSession?.meta?.durationMs?.takeIf { it > 0L }
                        isPlayingInternal -> playerState.durationMs.takeIf { it > 0L }
                        else -> null
                    }

                    val parsedInfo = remember(item.rawPath) {
                        MediaTitleParser.parse(item.rawPath.substringAfterLast('/'))
                    }
                    val omdbItem = remember(omdbCache, item.rawPath, parsedInfo) {
                        omdbDb.getForMedia(parsedInfo, item.rawPath)
                    }
                    val videoMeta = remember(item.rawPath, vlcSession, playerState.currentPositionMs) {
                        if (item.isVideo) videoMetaDb.get(item.rawPath) else null
                    }

                    RecentMediaGlassCard(
                        item = item,
                        serverUri = serverUri,
                        token = token,
                        omdbItem = omdbItem,
                        videoMeta = videoMeta,
                        isPlayingInternal = isPlayingInternal,
                        isPlayingInVlc = isPlayingInVlc,
                        livePositionMs = livePositionMs,
                        liveDurationMs = liveDurationMs,
                        onPlayClick = {
                            if (playerState.isPlaying && playerState.currentFile?.rawPath == item.rawPath) {
                                playerManager.togglePlayPause()
                            } else {
                                val resolvedTitle = omdbItem?.title?.takeIf { it.isNotBlank() } ?: parsedInfo.cleanTitle.ifBlank { item.title }
                                val posterCandidate = omdbItem?.posterUrl?.takeIf { omdbItem.hasPoster } ?: item.artworkUrl
                                vlcManager.launchVlc(
                                    context = context,
                                    file = fileItem,
                                    streamUrl = streamUrl,
                                    resume = (livePositionMs ?: item.progressMs) >= 5000L,
                                    token = token,
                                    customTitle = resolvedTitle,
                                    posterUrl = posterCandidate,
                                    serverUri = serverUri
                                )
                            }
                        },
                        onInspectOrActionClick = {
                            vlcManager.inspectVideo(
                                file = fileItem,
                                streamUrl = streamUrl,
                                token = token
                            )
                        },
                        onOpenFolder = { folderPath ->
                            onNavigateToDrive(folderPath)
                        },
                        onRemove = {
                            recentManager.removeItem(item.rawPath)
                        },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(200),
                            fadeOutSpec = tween(150),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    )
                }
            }
        }
        }
    }
}
