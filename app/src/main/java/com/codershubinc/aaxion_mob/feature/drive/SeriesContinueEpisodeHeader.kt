package com.codershubinc.aaxion_mob.feature.drive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.RecentMediaItem
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact Obsidian Glass header card displayed at the top of a Series directory
 * showing the last played episode with playback progress and one-tap resume.
 */
@Composable
fun SeriesContinueEpisodeHeader(
    episode: RecentMediaItem,
    omdbMap: Map<String, OmdbMediaItem>,
    onResumeClick: (formattedTitle: String, posterUrl: String?, resume: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val actualFileName = remember(episode.rawPath, episode.title) {
        episode.rawPath.substringAfterLast('/').ifBlank { episode.title }
    }
    val parsed = remember(actualFileName) {
        MediaTitleParser.parse(actualFileName, isSeriesHint = true)
    }

    val omdbDb = remember(context) { OmdbMetadataCacheDb.getInstance(context) }
    val cachedOmdb = remember(omdbMap, episode.rawPath, parsed) {
        omdbDb.getForMedia(parsed, episode.rawPath) ?: omdbDb.getByPath(episode.rawPath)
    }

    val formattedTitle = remember(parsed, cachedOmdb, episode.title) {
        parsed.getFormattedTitle(cachedOmdb?.title)
            .ifBlank { episode.title }
    }
    val posterUrl = remember(cachedOmdb, episode.artworkUrl) {
        cachedOmdb?.posterUrl?.takeIf { cachedOmdb.hasPoster } ?: episode.artworkUrl
    }
    val posterSource = remember(posterUrl) {
        PosterCacheManager.getInstance(context).resolvePosterSource(posterUrl)
    }

    // Check VlcPlayerManager for freshest saved position
    val vlcProgress = remember(episode.rawPath, episode.progressMs) {
        VlcPlayerManager.getInstance(context).getProgress(episode.rawPath)
    }
    val effectivePosMs = maxOf(episode.progressMs, vlcProgress?.positionMs ?: 0L)
    val effectiveDurMs = maxOf(episode.durationMs, vlcProgress?.durationMs ?: 0L)
    val shouldResume = effectivePosMs >= 5000L
    val progressFraction = if (effectiveDurMs > 0L && effectivePosMs > 0L) {
        (effectivePosMs.toFloat() / effectiveDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val cardShape = RoundedCornerShape(16.dp)
    val headerBrush = Brush.horizontalGradient(
        colors = listOf(
            AccentViolet.copy(alpha = 0.16f),
            Surface2.copy(alpha = 0.92f),
            Surface1.copy(alpha = 0.96f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(headerBrush)
            .border(0.9.dp, AccentViolet.copy(alpha = 0.42f), cardShape)
            .clickable {
                onResumeClick(formattedTitle, posterUrl, shouldResume)
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Poster / Series Badge
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Surface2)
                        .border(0.75.dp, GlassHairline, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (posterSource != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(posterSource)
                                .crossfade(true)
                                .size(180)
                                .build(),
                            contentDescription = formattedTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = AccentViolet,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    parsed.seasonEpisodeBadge?.let { badge ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.Black.copy(alpha = 0.88f))
                                .border(0.5.dp, AccentViolet.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 3.dp, vertical = 0.5.dp)
                        ) {
                            Text(
                                text = badge,
                                color = AccentViolet,
                                fontSize = 7.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = AccentViolet,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "CONTINUE EPISODE",
                            color = AccentViolet,
                            fontSize = 9.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = formattedTitle,
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    val progressText = when {
                        effectivePosMs > 0L && effectiveDurMs > 0L -> {
                            val pct = ((effectivePosMs * 100) / effectiveDurMs).toInt().coerceIn(0, 100)
                            "${formatTimeMs(effectivePosMs)} / ${formatTimeMs(effectiveDurMs)} • $pct%"
                        }
                        effectivePosMs > 0L -> "Resume from ${formatTimeMs(effectivePosMs)}"
                        else -> "Last played episode"
                    }
                    Text(
                        text = progressText,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Play / Resume Action Button
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AccentViolet)
                        .clickable {
                            onResumeClick(formattedTitle, posterUrl, shouldResume)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Continue Episode",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Sleek bottom progress bar when duration is known
            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .fillMaxHeight()
                            .background(AccentViolet)
                    )
                }
            }
        }
    }
}
