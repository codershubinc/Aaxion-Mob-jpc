package com.codershubinc.aaxion_mob.feature.music

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBadge
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCardCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSearchPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusTiny
import com.codershubinc.aaxion_mob.ui.theme.MusicBorderSubtle
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicCardContainerBg
import com.codershubinc.aaxion_mob.ui.theme.MusicQuickCardBg
import com.codershubinc.aaxion_mob.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.Surface2

/**
 * Responsive AMOLED skeleton loading layout matching Music Library's spotlight strip,
 * filter chips, and hybrid 2-column / adaptive track card grid.
 */
@Composable
fun MusicLibrarySkeletonGrid(
    isCompactLayout: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val gridColumns = if (isCompactLayout) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 180.dp)
    val placeholderCount = if (isCompactLayout) 6 else 10
    val transition = rememberInfiniteTransition(label = "music_library_skeleton_shimmer")
    val shimmerProgress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "music_shimmer_sweep"
    )

    LazyVerticalGrid(
        columns = gridColumns,
        userScrollEnabled = false,
        modifier = modifier,
        contentPadding = PaddingValues(top = 6.dp, bottom = 148.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(
            key = "music_skeleton_header",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(6.dp))

                // Search bar pill skeleton
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(CornerRadiusSearchPill))
                        .background(MusicSearchFill)
                        .border(1.dp, MusicBorderSubtle, RoundedCornerShape(CornerRadiusSearchPill))
                        .shimmerOverlay(accentColor) { shimmerProgress }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 3-card Spotlight & Quick Mix skeleton strip
                if (isCompactLayout) {
                    LazyRow(
                        userScrollEnabled = false,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        items(3) { idx ->
                            SpotlightSkeletonCard(
                                isPrimary = idx == 0,
                                accentColor = accentColor,
                                shimmerProgress = { shimmerProgress },
                                modifier = Modifier.width(250.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(3) { idx ->
                            SpotlightSkeletonCard(
                                isPrimary = idx == 0,
                                accentColor = accentColor,
                                shimmerProgress = { shimmerProgress },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // "ALL TRACKS" + Filter Chips skeleton strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(92.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(CornerRadiusTiny))
                            .background(Surface2.copy(alpha = 0.75f))
                    )
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(CornerRadiusCompact))
                            .background(MusicSpotlightDark)
                            .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusCompact))
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(64.dp, 54.dp, 52.dp, 108.dp, 76.dp).forEachIndexed { idx, w ->
                        Box(
                            modifier = Modifier
                                .width(w)
                                .height(32.dp)
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(
                                    if (idx == 0) accentColor.copy(alpha = 0.22f)
                                    else MusicSpotlightDark
                                )
                                .border(
                                    1.dp,
                                    if (idx == 0) accentColor.copy(alpha = 0.45f) else MusicCardBorder,
                                    RoundedCornerShape(CornerRadiusSmall)
                                )
                                .shimmerOverlay(accentColor) { shimmerProgress }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        items(placeholderCount) { idx ->
            MusicTrackSkeletonCard(
                accentColor = accentColor,
                shimmerProgress = { shimmerProgress },
                titleWidthFraction = if (idx % 2 == 0) 0.82f else 0.68f
            )
        }
    }
}

@Composable
private fun SpotlightSkeletonCard(
    isPrimary: Boolean,
    accentColor: Color,
    shimmerProgress: () -> Float,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusCardCompact)
    Row(
        modifier = modifier
            .height(76.dp)
            .clip(shape)
            .background(
                if (isPrimary) accentColor.copy(alpha = 0.12f)
                else MusicQuickCardBg
            )
            .border(
                1.dp,
                if (isPrimary) accentColor.copy(alpha = 0.28f) else MusicCardBorder,
                shape
            )
            .shimmerOverlay(accentColor, shimmerProgress)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(CornerRadiusChip))
                .background(Surface2.copy(alpha = 0.85f))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(CornerRadiusTiny))
                    .background(Color.White.copy(alpha = 0.12f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(CornerRadiusTiny))
                    .background(Color.White.copy(alpha = 0.07f))
            )
        }
    }
}

@Composable
private fun MusicTrackSkeletonCard(
    accentColor: Color,
    shimmerProgress: () -> Float,
    titleWidthFraction: Float
) {
    val cardShape = RoundedCornerShape(CornerRadiusCardCompact)
    val lineShape = RoundedCornerShape(CornerRadiusTiny)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(MusicCardContainerBg)
            .border(1.dp, MusicCardBorder, cardShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
                .background(Surface2.copy(alpha = 0.65f))
                .shimmerOverlay(accentColor, shimmerProgress)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, MusicBorderSubtle, CircleShape)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MusicCardContainerBg)
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(titleWidthFraction)
                    .height(12.dp)
                    .clip(lineShape)
                    .background(Color.White.copy(alpha = 0.12f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.46f)
                    .height(10.dp)
                    .clip(lineShape)
                    .background(Color.White.copy(alpha = 0.07f))
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(15.dp)
                        .clip(RoundedCornerShape(CornerRadiusBadge))
                        .background(Surface2.copy(alpha = 0.85f))
                )
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(11.dp)
                        .clip(lineShape)
                        .background(Color.White.copy(alpha = 0.07f))
                )
            }
        }
    }
}

private fun Modifier.shimmerOverlay(
    accentColor: Color,
    progressProvider: () -> Float
): Modifier = drawBehind {
    val p = progressProvider()
    val startX = size.width * p
    val startY = size.height * p * 0.45f
    val band = (size.width * 0.65f).coerceAtLeast(120f)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                accentColor.copy(alpha = 0.045f),
                Color.White.copy(alpha = 0.06f),
                Color.Transparent
            ),
            start = Offset(startX - band, startY - band * 0.35f),
            end = Offset(startX + band, startY + band * 0.35f)
        )
    )
}
