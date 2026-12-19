package com.codershubinc.aaxion_mob.feature.mediahub

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaEntry
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Full-bleed 2:3 glassmorphic poster card for the Watch Library grid.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaHubPosterCard(
    entry: WatchLibraryMediaEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit = onClick,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val posterSource = remember(entry.posterUrl) {
        if (entry.hasPoster) {
            PosterCacheManager.getInstance(context).resolvePosterSource(entry.posterUrl)
        } else null
    }
    val isSeries = entry.mediaType == DirectoryMediaType.SERIES
    val isWatched = entry.status.equals("completed", ignoreCase = true)
    val cardShape = RoundedCornerShape(CornerRadiusMedium)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(cardShape)
            .background(MediaPosterBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        if (posterSource != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(posterSource)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .crossfade(true)
                    .size(360)
                    .build(),
                contentDescription = entry.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = if (isSeries) Icons.Default.LiveTv else Icons.Default.Movie,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.25f),
                modifier = Modifier
                    .size(36.dp)
                    .align(Alignment.Center)
            )
        }

        if (isWatched) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Watched",
                    tint = AccentEmerald,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        val badgeShape = RoundedCornerShape(CornerRadiusCompact)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(badgeShape)
                .then(
                    if (isSeries) {
                        Modifier.background(AccentAmber)
                    } else {
                        Modifier
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), badgeShape)
                    }
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = if (isSeries) "SERIES" else "MOVIE",
                color = if (isSeries) Color.Black else Color.White,
                fontSize = 10.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MediaScrimBase.copy(alpha = 0.6f),
                            MediaScrimBase
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val metaText = buildString {
                if (isSeries) {
                    if (entry.season != null) append("S${entry.season}")
                    if (entry.episode != null) {
                        if (isNotEmpty()) append(" • ")
                        val epStr = "E%02d".format(entry.episode)
                        if (entry.totalEpisodes != null) append("$epStr/${entry.totalEpisodes}") else append(epStr)
                    }
                    if (isEmpty()) {
                        if (entry.year.isNotBlank()) append(entry.year) else append("Series")
                    }
                } else {
                    append(entry.year.ifBlank { "Movie" })
                }
            }
            val hasRating = entry.rating != null && entry.rating > 0.0

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MediaRatingGold)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = metaText,
                    color = MediaRatingGold,
                    fontSize = 11.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (hasRating) {
                    Text(
                        text = " • ★ %.1f".format(entry.rating),
                        color = TextSlateLight,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = entry.title,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 14.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 17.sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.8f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 4f
                    )
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
