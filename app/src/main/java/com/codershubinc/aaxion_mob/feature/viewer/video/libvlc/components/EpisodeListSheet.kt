package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Modern Obsidian Glass slide-in overlay for directory media navigation.
 * Renders a numbered Episode list for TV Series folders and Watch-Library-inspired
 * 2:3 Movie poster cards for Movie folders.
 */
@Composable
fun EpisodeListSheet(
    episodes: List<EpisodeItem>,
    directoryName: String,
    isSeriesContext: Boolean = true,
    isLoading: Boolean,
    onSelectEpisode: (FileItem) -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var searchQuery by remember { mutableStateOf("") }
    val filteredEpisodes = remember(episodes, searchQuery) {
        if (searchQuery.isBlank()) {
            episodes
        } else {
            episodes.filter { ep ->
                ep.file.name.contains(searchQuery, ignoreCase = true) ||
                    (ep.displayTitle?.contains(searchQuery, ignoreCase = true) == true) ||
                    (ep.year?.contains(searchQuery, ignoreCase = true) == true) ||
                    (ep.genre?.contains(searchQuery, ignoreCase = true) == true) ||
                    (ep.parsed.episodeTitle?.contains(searchQuery, ignoreCase = true) == true) ||
                    (ep.parsed.seasonEpisodeBadge?.contains(searchQuery, ignoreCase = true) == true)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScrimDark)
            .clickable(onClick = onDismiss)
    ) {
        val containerShape = if (isLandscape) {
            RoundedCornerShape(topStart = CornerRadiusModal, bottomStart = CornerRadiusModal)
        } else {
            RoundedCornerShape(topStart = CornerRadiusModal, topEnd = CornerRadiusModal)
        }

        Box(
            modifier = Modifier
                .align(if (isLandscape) Alignment.CenterEnd else Alignment.BottomCenter)
                .then(
                    if (isLandscape) {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(min = 340.dp, max = 440.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.76f)
                    }
                )
                .clip(containerShape)
                .background(SurfaceModalOled)
                .border(1.dp, GlassBrushes.specularBorder(accentColor), containerShape)
                .clickable(enabled = false) {} // Prevent dismiss click inside panel
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSeriesContext) Icons.Default.VideoLibrary else Icons.Default.Movie,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column {
                            Text(
                                text = directoryName.ifBlank {
                                    if (isSeriesContext) "Series Episodes" else "Movies"
                                },
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            val subtitleText = if (isSeriesContext) {
                                val unit = if (episodes.size == 1) "Episode" else "Episodes"
                                "${episodes.size} $unit available"
                            } else {
                                val unit = if (episodes.size == 1) "Movie" else "Movies"
                                "${episodes.size} $unit in folder"
                            }
                            Text(
                                text = subtitleText,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                        }
                    }

                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = if (isSeriesContext) "Close episodes list" else "Close movies list",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = 30.dp,
                        iconSize = 15.dp
                    )
                }

                // Search Filter for large directories
                if (episodes.size > 6) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (isSeriesContext) {
                                    "Search episode number or name..."
                                } else {
                                    "Search movies by title or year..."
                                },
                                color = TextTertiary,
                                fontSize = 12.sp,
                                fontFamily = ModernSans
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = GlassTonalBorder,
                            focusedContainerColor = GlassSurfaceTint,
                            unfocusedContainerColor = GlassSurfaceTint,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(CornerRadiusPill),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Content Area
                when {
                    isLoading && episodes.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = if (isSeriesContext) {
                                        "Scanning directory for episodes..."
                                    } else {
                                        "Loading movies in folder..."
                                    },
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = ModernSans
                                )
                            }
                        }
                    }

                    filteredEpisodes.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() && isSeriesContext -> "No matching episodes found"
                                    searchQuery.isNotBlank() -> "No matching movies found"
                                    isSeriesContext -> "No video episodes found in this folder"
                                    else -> "No movies found in this folder"
                                },
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans
                            )
                        }
                    }

                    !isSeriesContext -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 230.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(
                                items = filteredEpisodes,
                                key = { it.file.rawPath }
                            ) { movie ->
                                MovieLibraryPosterCard(
                                    item = movie,
                                    accentColor = accentColor,
                                    onClick = {
                                        if (!movie.isCurrent) {
                                            onSelectEpisode(movie.file)
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            itemsIndexed(
                                items = filteredEpisodes,
                                key = { _, ep -> ep.file.rawPath }
                            ) { index, episode ->
                                EpisodeRowItem(
                                    index = index,
                                    episode = episode,
                                    accentColor = accentColor,
                                    onClick = {
                                        if (!episode.isCurrent) {
                                            onSelectEpisode(episode.file)
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact, responsive Watch-Library-inspired movie card sized for player drawers & sheets.
 * Automatically flows from 1 column on narrow phone drawers to 2 columns on wider screens.
 */
@Composable
private fun MovieLibraryPosterCard(
    item: EpisodeItem,
    accentColor: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val isCurrent = item.isCurrent
    val cardShape = RoundedCornerShape(CornerRadiusMedium)
    val displayTitle = item.displayTitle?.takeIf { it.isNotBlank() }
        ?: item.parsed.getFormattedTitle(null).ifBlank { item.file.nameWithoutExtension }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (isCurrent) accentColor.copy(alpha = 0.14f) else GlassSurfaceTint)
            .border(
                width = 1.dp,
                brush = GlassBrushes.specularBorder(if (isCurrent) accentColor else null),
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Leading compact 2:3 Watch Library mini poster
        Box(
            modifier = Modifier
                .size(width = 46.dp, height = 68.dp)
                .clip(RoundedCornerShape(CornerRadiusSmall))
                .background(MediaPosterBg)
                .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusSmall))
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.posterUrl)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .crossfade(true)
                        .size(180)
                        .build(),
                    contentDescription = displayTitle,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier
                        .size(22.dp)
                        .align(Alignment.Center)
                )
            }

            if (item.isWatched && !isCurrent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(ScrimDark)
                        .border(0.6.dp, GlassTonalBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Watched",
                        tint = AccentEmerald,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }

        // Right metadata & resume progress
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayTitle,
                    color = if (isCurrent) accentColor else TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                val badgeShape = RoundedCornerShape(CornerRadiusCompact)
                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(if (isCurrent) accentColor else GlassTonalFill)
                        .then(
                            if (isCurrent) Modifier
                            else Modifier.border(0.6.dp, GlassTonalBorder, badgeShape)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isCurrent) "PLAYING" else "MOVIE",
                        color = if (isCurrent) Color.Black else TextSlateLight,
                        fontSize = 8.5.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }
            }

            val primaryMeta = item.year?.takeIf { it.isNotBlank() }
                ?: IntentUtils.formatFileSize(item.file.size)
            val secondaryMeta = buildString {
                if (!item.rating.isNullOrBlank()) {
                    append(" • ${item.rating}")
                }
                if (item.durationMs > 0L) {
                    append(" • ${TimeFormatHelper.formatDuration(item.durationMs)}")
                } else if (item.year != null) {
                    append(" • ${IntentUtils.formatFileSize(item.file.size)}")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(MediaRatingGold)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = primaryMeta,
                    color = MediaRatingGold,
                    fontSize = 10.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (secondaryMeta.isNotEmpty()) {
                    Text(
                        text = secondaryMeta,
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!item.genre.isNullOrBlank()) {
                Text(
                    text = item.genre,
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.progressMs > 0L && !isCurrent) {
                Spacer(modifier = Modifier.height(1.dp))
                LinearProgressIndicator(
                    progress = { item.progressFraction },
                    color = accentColor,
                    trackColor = GlassTonalFill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(CornerRadiusMicro))
                )
            }
        }
    }
}

@Composable
private fun EpisodeRowItem(
    index: Int,
    episode: EpisodeItem,
    accentColor: Color,
    onClick: () -> Unit
) {
    val isCurrent = episode.isCurrent
    val rowShape = RoundedCornerShape(CornerRadiusMedium)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (isCurrent) accentColor.copy(alpha = 0.14f) else GlassSurfaceTint)
            .border(
                width = 1.dp,
                brush = GlassBrushes.specularBorder(if (isCurrent) accentColor else null),
                shape = rowShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Episode Badge & Title Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Badge Pill (e.g. S01E03 or EP 03)
                val badgeText = episode.parsed.seasonEpisodeBadge
                    ?: String.format("EP %02d", index + 1)

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(
                            if (isCurrent) accentColor else GlassTonalFill
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        color = if (isCurrent) Color.Black else TextPrimary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    val title = episode.parsed.episodeTitle?.takeIf { it.isNotBlank() }
                        ?: episode.file.nameWithoutExtension

                    Text(
                        text = title,
                        color = if (isCurrent) accentColor else TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (isCurrent) {
                            Text(
                                text = "NOW PLAYING",
                                color = accentColor,
                                fontSize = 9.5.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "•", color = TextTertiary, fontSize = 9.sp)
                        }

                        if (episode.durationMs > 0) {
                            Text(
                                text = TimeFormatHelper.formatDuration(episode.durationMs),
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                            Text(text = "•", color = TextTertiary, fontSize = 9.sp)
                        }

                        Text(
                            text = IntentUtils.formatFileSize(episode.file.size),
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right Status Icon
            when {
                isCurrent -> {
                    Icon(
                        imageVector = Icons.Default.PlayCircle,
                        contentDescription = "Currently playing",
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                episode.isWatched -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Watched",
                        tint = StreamerGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play episode",
                        tint = TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Watched Progress Bar
        if (episode.progressMs > 0 && !isCurrent) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { episode.progressFraction },
                color = accentColor,
                trackColor = GlassTonalFill,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(CornerRadiusMicro))
            )
        }
    }
}
