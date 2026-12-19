package com.codershubinc.aaxion_mob.feature.drive.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.RecentMediaItem
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact floating island pill anchored at the top-right of a Series directory
 * showing the last played episode with one-tap resume.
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
        parsed.getFormattedTitle(cachedOmdb?.title).ifBlank { episode.title }
    }
    val compactTitle = remember(cachedOmdb, parsed, episode.title) {
        cachedOmdb?.title?.takeIf { it.isNotBlank() }
            ?: parsed.cleanTitle.takeIf { it.isNotBlank() }
            ?: episode.title
    }
    val posterUrl = remember(cachedOmdb, episode.artworkUrl) {
        cachedOmdb?.posterUrl?.takeIf { cachedOmdb.hasPoster } ?: episode.artworkUrl
    }

    val vlcProgress = remember(episode.rawPath, episode.progressMs) {
        VlcPlayerManager.getInstance(context).getProgress(episode.rawPath)
    }
    val effectivePosMs = maxOf(episode.progressMs, vlcProgress?.positionMs ?: 0L)
    val effectiveDurMs = maxOf(episode.durationMs, vlcProgress?.durationMs ?: 0L)
    val shouldResume = effectivePosMs >= 5000L
    val progressFraction = if (effectiveDurMs > 0L && effectivePosMs > 0L) {
        (effectivePosMs.toFloat() / effectiveDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val pillShape = RoundedCornerShape(CornerRadiusSearchPill)

    Surface(
        modifier = modifier
            .widthIn(min = 120.dp, max = 210.dp)
            .clip(pillShape)
            .border(0.8.dp, AccentViolet.copy(alpha = 0.55f), pillShape)
            .clickable {
                onResumeClick(formattedTitle, posterUrl, shouldResume)
            },
        color = SurfaceSheetSolid.copy(alpha = 0.92f),
        shadowElevation = 10.dp,
        shape = pillShape
    ) {
        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 7.dp, end = 11.dp, top = 6.dp, bottom = 6.dp)
            ) {
                // Compact Play Circle
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AccentViolet.copy(alpha = 0.22f))
                        .border(0.8.dp, AccentViolet.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Continue Episode",
                        tint = AccentViolet,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(7.dp))

                Column {
                    val topLabel = buildString {
                        append(parsed.seasonEpisodeBadge ?: "Continue")
                        if (effectivePosMs > 0L) {
                            append(" • ")
                            append(formatTimeMs(effectivePosMs))
                        }
                    }
                    Text(
                        text = topLabel,
                        color = AccentViolet,
                        fontSize = 9.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = compactTitle,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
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
