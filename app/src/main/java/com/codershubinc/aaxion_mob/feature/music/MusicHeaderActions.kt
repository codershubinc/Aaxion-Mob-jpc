package com.codershubinc.aaxion_mob.feature.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.buildArtworkUrl
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlaylist
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.theme.AaxionDanger
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCardCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSearchPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.MiniPlayerBorder
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicBorderSubtle
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicQuickCardBg
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary

/**
 * Full-width 44dp rounded search pill for filtering tracks, artists, and albums.
 */
@Composable
fun MusicSearchBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val accentColor = LocalAccentColor.current
    val pillShape = RoundedCornerShape(CornerRadiusSearchPill)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(pillShape)
            .background(MusicSearchFill)
            .border(1.dp, MusicBorderSubtle, pillShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search tracks",
            tint = MusicTextMuted,
            modifier = Modifier.size(18.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (searchQuery.isEmpty()) {
                Text(
                    text = "Search tracks, artists, albums...",
                    color = MusicTextMuted,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(accentColor),
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedVisibility(
            visible = searchQuery.isNotEmpty(),
            enter = fadeIn(animationSpec = tween(150)) + scaleIn(initialScale = 0.8f, animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(120)) + scaleOut(targetScale = 0.8f, animationSpec = tween(120))
        ) {
            IconButton(
                onClick = { onSearchQueryChange("") },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = MusicTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Data holder describing the 3 cards shown inside the horizontal Spotlight & Quick Mix strip.
 */
data class MusicSpotlightData(
    val activeTitle: String,
    val activeSubtitle: String,
    val activeArtworkUrl: String?,
    val isActivePlaying: Boolean,
    val recentCount: Int,
    val recentArtworkUrls: List<String>,
    val ambientCount: Int,
    val ambientArtworkUrl: String?
)

/**
 * Responsive 3-card Spotlight & Quick Mix strip (`LazyRow` on compact phones,
 * equal-weight `Row` on tablets >= 600dp).
 */
@Composable
fun SpotlightQuickMixStrip(
    data: MusicSpotlightData,
    isCompactLayout: Boolean,
    onSpotlightClick: () -> Unit,
    onRecentlyPlayedClick: () -> Unit,
    onAmbientMixClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryAccent = LocalAccentColor.current

    if (isCompactLayout) {
        LazyRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            item(key = "spotlight_active") {
                SpotlightActiveCard(
                    title = data.activeTitle,
                    subtitle = data.activeSubtitle,
                    artworkUrl = data.activeArtworkUrl,
                    isActivePlaying = data.isActivePlaying,
                    primaryAccent = primaryAccent,
                    onClick = onSpotlightClick,
                    modifier = Modifier.width(250.dp)
                )
            }
            item(key = "spotlight_recent") {
                RecentlyPlayedQuickCard(
                    recentCount = data.recentCount,
                    artworkUrls = data.recentArtworkUrls,
                    onClick = onRecentlyPlayedClick,
                    modifier = Modifier.width(250.dp)
                )
            }
            item(key = "spotlight_ambient") {
                AmbientMixQuickCard(
                    trackCount = data.ambientCount,
                    artworkUrl = data.ambientArtworkUrl,
                    onClick = onAmbientMixClick,
                    modifier = Modifier.width(250.dp)
                )
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SpotlightActiveCard(
                title = data.activeTitle,
                subtitle = data.activeSubtitle,
                artworkUrl = data.activeArtworkUrl,
                isActivePlaying = data.isActivePlaying,
                primaryAccent = primaryAccent,
                onClick = onSpotlightClick,
                modifier = Modifier.weight(1f)
            )
            RecentlyPlayedQuickCard(
                recentCount = data.recentCount,
                artworkUrls = data.recentArtworkUrls,
                onClick = onRecentlyPlayedClick,
                modifier = Modifier.weight(1f)
            )
            AmbientMixQuickCard(
                trackCount = data.ambientCount,
                artworkUrl = data.ambientArtworkUrl,
                onClick = onAmbientMixClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SpotlightActiveCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isActivePlaying: Boolean,
    primaryAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(CornerRadiusCardCompact)
    Row(
        modifier = modifier
            .height(76.dp)
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.22f),
                        MusicSpotlightDark
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (isActivePlaying) primaryAccent.copy(alpha = 0.45f) else MusicBorderSubtle,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoundedSquareThumb(
            artworkUrl = artworkUrl,
            size = 48.dp,
            cornerRadius = CornerRadiusChip,
            accentTint = primaryAccent
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (isActivePlaying) primaryAccent else MusicTextMuted,
                fontSize = 11.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        StaticEmeraldWaveform(
            active = isActivePlaying,
            accentColor = primaryAccent,
            modifier = Modifier
                .width(24.dp)
                .height(22.dp)
        )
    }
}

@Composable
private fun RecentlyPlayedQuickCard(
    recentCount: Int,
    artworkUrls: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(CornerRadiusCardCompact)
    val trackWord = if (recentCount == 1) "track" else "tracks"

    Row(
        modifier = modifier
            .height(76.dp)
            .clip(cardShape)
            .background(MusicQuickCardBg)
            .border(1.dp, MusicCardBorder, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiniCollageThumb(
            artworkUrls = artworkUrls,
            modifier = Modifier
                .width(48.dp)
                .aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Recently Played",
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$recentCount $trackWord • Quick Resume",
                color = MusicTextMuted,
                fontSize = 11.sp,
                fontFamily = ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AmbientMixQuickCard(
    trackCount: Int,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(CornerRadiusCardCompact)
    val trackWord = if (trackCount == 1) "track" else "tracks"

    Row(
        modifier = modifier
            .height(76.dp)
            .clip(cardShape)
            .background(MusicQuickCardBg)
            .border(1.dp, MusicCardBorder, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoundedSquareThumb(
            artworkUrl = artworkUrl,
            size = 48.dp,
            cornerRadius = CornerRadiusChip,
            accentTint = LocalAccentColor.current,
            fallbackIcon = Icons.Rounded.AutoAwesome
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ambient Chill Mix",
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$trackCount $trackWord",
                color = MusicTextMuted,
                fontSize = 11.sp,
                fontFamily = ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Draws a crisp static emerald equalizer graphic (zero animations for zero idle frame cost).
 */
@Composable
private fun StaticEmeraldWaveform(
    active: Boolean,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    val barColor = if (active) accentColor else accentColor.copy(alpha = 0.55f)
    Canvas(modifier = modifier) {
        val ratios = floatArrayOf(0.38f, 0.72f, 0.52f, 1.0f, 0.65f)
        val count = ratios.size
        val gap = size.width * 0.10f
        val barWidth = (size.width - gap * (count - 1)) / count
        ratios.forEachIndexed { index, ratio ->
            val barHeight = (size.height * ratio).coerceAtLeast(4f)
            val left = index * (barWidth + gap)
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * 2x2 collage thumbnail for the Recently Played card with bounded per-tile image decoding.
 */
@Composable
private fun MiniCollageThumb(
    artworkUrls: List<String>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusChip)
    if (artworkUrls.isEmpty()) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(Surface2)
                .border(1.dp, MiniPlayerBorder, shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = LocalAccentColor.current,
                modifier = Modifier.size(22.dp)
            )
        }
        return
    }

    val slots = remember(artworkUrls) {
        List(4) { idx -> artworkUrls.getOrNull(idx % artworkUrls.size) }
    }
    val collageAccent = LocalAccentColor.current

    Column(
        modifier = modifier
            .clip(shape)
            .background(Surface2)
            .border(1.dp, MiniPlayerBorder, shape)
    ) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            BoundedSquareThumb(
                artworkUrl = slots[0],
                size = 24.dp,
                cornerRadius = 0.dp,
                accentTint = collageAccent,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            BoundedSquareThumb(
                artworkUrl = slots[1],
                size = 24.dp,
                cornerRadius = 0.dp,
                accentTint = collageAccent,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            BoundedSquareThumb(
                artworkUrl = slots[2],
                size = 24.dp,
                cornerRadius = 0.dp,
                accentTint = collageAccent,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            BoundedSquareThumb(
                artworkUrl = slots[3],
                size = 24.dp,
                cornerRadius = 0.dp,
                accentTint = collageAccent,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

/**
 * Square bounded-bitmap artwork box used in Spotlight and Quick Mix tiles.
 */
@Composable
internal fun BoundedSquareThumb(
    artworkUrl: String?,
    size: Dp,
    cornerRadius: Dp,
    accentTint: Color,
    modifier: Modifier = Modifier,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pxSize = remember(size, density) { with(density) { size.roundToPx().coerceIn(48, 256) } }
    var failed by remember(artworkUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .then(
                if (cornerRadius > 0.dp) {
                    Modifier.width(size).aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
                } else Modifier
            )
            .clip(shape)
            .background(Surface2)
            .then(
                if (cornerRadius > 0.dp) Modifier.border(1.dp, MiniPlayerBorder, shape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!artworkUrl.isNullOrBlank() && !failed) {
            val request = remember(artworkUrl, pxSize) {
                MusicArtworkCache.buildImageRequest(
                    context = context,
                    artworkUrl = artworkUrl,
                    sizePx = pxSize
                )
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(artworkUrl) },
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else if (fallbackIcon != null) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = accentTint,
                modifier = Modifier.size((size * 0.44f).coerceAtLeast(12.dp))
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * "ALL TRACKS" section header + pill badge + filter chips (`All`, `FLAC`, `MP3`,
 * `Recently Added`, `Favorites`).
 */
enum class MusicLibraryViewMode {
    GRID,
    LIST
}

@Composable
fun MusicFilterChipRow(
    selectedFilter: MusicFilterTab,
    totalTrackCount: Int,
    filteredTrackCount: Int,
    isCompactLayout: Boolean,
    viewMode: MusicLibraryViewMode = MusicLibraryViewMode.GRID,
    onViewModeChange: ((MusicLibraryViewMode) -> Unit)? = null,
    onSelectFilter: (MusicFilterTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val chipShape = RoundedCornerShape(CornerRadiusSmall)
    val accentColor = LocalAccentColor.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ALL TRACKS",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusCompact))
                        .background(MusicSpotlightDark)
                        .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusCompact))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = filteredTrackCount.toString(),
                        color = MusicTextSecondary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (onViewModeChange != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(MusicSpotlightDark)
                        .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusChip))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        MusicLibraryViewMode.GRID to Icons.Default.GridView,
                        MusicLibraryViewMode.LIST to Icons.AutoMirrored.Filled.FormatListBulleted
                    ).forEach { (mode, icon) ->
                        val active = viewMode == mode
                        Box(
                            modifier = Modifier
                                .size(width = 28.dp, height = 24.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(if (active) accentColor.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { onViewModeChange(mode) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.name,
                                tint = if (active) accentColor else MusicTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (!isCompactLayout) {
                MusicFilterChipsLazyRow(
                    selectedFilter = selectedFilter,
                    totalTrackCount = totalTrackCount,
                    chipShape = chipShape,
                    onSelectFilter = onSelectFilter
                )
            }
        }

        if (isCompactLayout) {
            MusicFilterChipsLazyRow(
                selectedFilter = selectedFilter,
                totalTrackCount = totalTrackCount,
                chipShape = chipShape,
                onSelectFilter = onSelectFilter,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MusicFilterChipsLazyRow(
    selectedFilter: MusicFilterTab,
    totalTrackCount: Int,
    chipShape: RoundedCornerShape,
    onSelectFilter: (MusicFilterTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(
            items = MusicFilterTab.entries,
            key = { it.name }
        ) { filter ->
            val isSelected = selectedFilter == filter
            val label = when (filter) {
                MusicFilterTab.ALL -> "All ($totalTrackCount)"
                else -> filter.label
            }

            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(chipShape)
                    .background(if (isSelected) accentColor else MusicSpotlightDark)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) accentColor else MusicCardBorder,
                        shape = chipShape
                    )
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (filter == MusicFilterTab.FAVORITES) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = if (isSelected) onAccentColor else accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                } else if (filter == MusicFilterTab.OFFLINE) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = if (isSelected) onAccentColor else accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = label,
                    color = if (isSelected) onAccentColor else MusicTextSecondary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Compact horizontal shelf for user-created playlists saved from the live queue.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavedPlaylistsStrip(
    playlists: List<MusicPlaylist>,
    serverUri: String,
    token: String,
    onPlayPlaylist: (MusicPlaylist) -> Unit,
    onShufflePlaylist: ((MusicPlaylist) -> Unit)? = null,
    onSavePlaylistOffline: ((MusicPlaylist) -> Unit)? = null,
    onRenamePlaylist: ((MusicPlaylist) -> Unit)? = null,
    onDeletePlaylist: (MusicPlaylist) -> Unit,
    modifier: Modifier = Modifier
) {
    if (playlists.isEmpty()) return
    var menuPlaylistId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "SAVED PLAYLISTS",
            color = MusicTextSecondary,
            fontSize = 11.5.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(
                items = playlists,
                key = { it.id }
            ) { playlist ->
                val cardShape = RoundedCornerShape(CornerRadiusChip)
                val coverPath = playlist.items.firstOrNull { it.imagePath.isNotBlank() }?.imagePath
                val artworkUrl = remember(coverPath, serverUri, token) {
                    if (!coverPath.isNullOrBlank()) {
                        AaxionUrlBuilder.buildMusicArtworkUrl(serverUri, coverPath, token)
                    } else null
                }
                val playlistAccent = LocalAccentColor.current

                Box {
                    Row(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(140),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .clip(cardShape)
                            .background(MusicQuickCardBg)
                            .border(1.dp, MusicCardBorder, cardShape)
                            .combinedClickable(
                                onClick = { onPlayPlaylist(playlist) },
                                onLongClick = { menuPlaylistId = playlist.id }
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        BoundedSquareThumb(
                            artworkUrl = artworkUrl,
                            size = 36.dp,
                            cornerRadius = CornerRadiusSmall,
                            accentTint = playlistAccent
                        )

                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = playlist.name,
                                color = TextPrimary,
                                fontSize = 12.5.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val metaLabel = if (playlist.totalMinutes > 0) {
                                "${playlist.items.size} tracks • ${playlist.totalMinutes}m"
                            } else {
                                "${playlist.items.size} tracks"
                            }
                            Text(
                                text = metaLabel,
                                color = MusicTextMuted,
                                fontSize = 10.5.sp,
                                fontFamily = JetBrainsMono,
                                maxLines = 1
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${playlist.name}",
                            tint = playlistAccent,
                            modifier = Modifier.size(18.dp)
                        )

                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete ${playlist.name}",
                            tint = MusicTextMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDeletePlaylist(playlist) }
                        )
                    }

                    GlassContextMenu(
                        expanded = menuPlaylistId == playlist.id,
                        onDismissRequest = { if (menuPlaylistId == playlist.id) menuPlaylistId = null },
                        accentHighlight = playlistAccent
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = playlistAccent, modifier = Modifier.size(18.dp)) },
                            text = { Text("Play Playlist", color = TextPrimary, fontFamily = ModernSans, fontSize = 13.sp) },
                            onClick = { menuPlaylistId = null; onPlayPlaylist(playlist) }
                        )
                        if (onShufflePlaylist != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Shuffle, null, tint = playlistAccent, modifier = Modifier.size(18.dp)) },
                                text = { Text("Shuffle Playlist", color = TextPrimary, fontFamily = ModernSans, fontSize = 13.sp) },
                                onClick = { menuPlaylistId = null; onShufflePlaylist(playlist) }
                            )
                        }
                        if (onSavePlaylistOffline != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Download, null, tint = MusicTextSecondary, modifier = Modifier.size(18.dp)) },
                                text = { Text("Save Playlist Offline", color = TextPrimary, fontFamily = ModernSans, fontSize = 13.sp) },
                                onClick = { menuPlaylistId = null; onSavePlaylistOffline(playlist) }
                            )
                        }
                        if (onRenamePlaylist != null) {
                            GlassMenuDivider()
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Edit, null, tint = MusicTextSecondary, modifier = Modifier.size(18.dp)) },
                                text = { Text("Rename Playlist", color = TextPrimary, fontFamily = ModernSans, fontSize = 13.sp) },
                                onClick = { menuPlaylistId = null; onRenamePlaylist(playlist) }
                            )
                        }
                        GlassMenuDivider()
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = AaxionDanger, modifier = Modifier.size(18.dp)) },
                            text = { Text("Delete Playlist", color = AaxionDanger, fontFamily = ModernSans, fontSize = 13.sp) },
                            onClick = { menuPlaylistId = null; onDeletePlaylist(playlist) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Helper to derive Spotlight artwork & track metadata from playback identity + loaded tracks.
 */
internal fun resolveSpotlightData(
    tracks: List<MusicTrack>,
    recentArtworkUrls: List<String>,
    recentCount: Int,
    ambientTracks: List<MusicTrack>,
    activeTrackId: Long?,
    activeRawPath: String?,
    activeTitle: String?,
    activeArtworkUrl: String?,
    isPlaying: Boolean,
    serverUri: String,
    token: String
): MusicSpotlightData {
    val activeTrack = tracks.firstOrNull { track ->
        (activeTrackId != null && track.id == activeTrackId) ||
            (!activeRawPath.isNullOrBlank() && track.filePath == activeRawPath)
    } ?: tracks.firstOrNull()

    val resolvedTitle = when {
        activeTrack != null && (activeTrackId != null || !activeRawPath.isNullOrBlank()) -> activeTrack.cleanTitle
        !activeTitle.isNullOrBlank() -> activeTitle
        activeTrack != null -> activeTrack.cleanTitle
        else -> "Music Spotlight"
    }

    val resolvedSubtitle = when {
        activeTrackId != null || !activeRawPath.isNullOrBlank() -> {
            if (isPlaying) "Currently Playing" else "Paused • Tap to Resume"
        }
        tracks.isNotEmpty() -> "Tap to Start Queue"
        else -> "No tracks queued"
    }

    val resolvedActiveArtwork = when {
        !activeArtworkUrl.isNullOrBlank() && (activeTrackId != null || !activeRawPath.isNullOrBlank()) -> activeArtworkUrl
        activeTrack != null && activeTrack.imagePath.isNotBlank() -> activeTrack.buildArtworkUrl(serverUri, token)
        else -> null
    }

    val collageUrls = if (recentArtworkUrls.size >= 4) {
        recentArtworkUrls.take(4)
    } else {
        val libraryArtwork = tracks
            .filter { it.imagePath.isNotBlank() }
            .take(4)
            .map { it.buildArtworkUrl(serverUri, token) }
        (recentArtworkUrls + libraryArtwork).distinct().take(4)
    }

    val effectiveRecentCount = if (recentCount > 0) recentCount else tracks.take(10).size
    val ambientArtwork = ambientTracks.firstOrNull { it.imagePath.isNotBlank() }?.buildArtworkUrl(serverUri, token)

    return MusicSpotlightData(
        activeTitle = resolvedTitle,
        activeSubtitle = resolvedSubtitle,
        activeArtworkUrl = resolvedActiveArtwork,
        isActivePlaying = isPlaying && (activeTrackId != null || !activeRawPath.isNullOrBlank()),
        recentCount = effectiveRecentCount,
        recentArtworkUrls = collageUrls,
        ambientCount = ambientTracks.size,
        ambientArtworkUrl = ambientArtwork
    )
}
