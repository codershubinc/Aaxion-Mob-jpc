package com.codershubinc.aaxion_mob.feature.mediahub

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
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
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusTiny
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.MediaScrimBase
import com.codershubinc.aaxion_mob.ui.theme.Surface1
import com.codershubinc.aaxion_mob.ui.theme.Surface2

/**
 * Responsive 2:3 poster skeleton grid shown while Watch Library loads initial titles.
 */
@Composable
fun MediaHubSkeletonGrid(
    isTablet: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val gridSpacing = if (isTablet) 16.dp else 14.dp
    val placeholderCount = if (isTablet) 15 else 8
    val transition = rememberInfiniteTransition(label = "watch_library_skeleton_shimmer")
    val shimmerProgress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep"
    )

    LazyVerticalGrid(
        columns = if (isTablet) GridCells.Adaptive(minSize = 168.dp) else GridCells.Fixed(2),
        userScrollEnabled = false,
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
        verticalArrangement = Arrangement.spacedBy(gridSpacing)
    ) {
        items(placeholderCount) { index ->
            MediaHubSkeletonCard(
                accentColor = accentColor,
                shimmerProgress = { shimmerProgress },
                titleWidthFraction = if (index % 2 == 0) 0.84f else 0.72f
            )
        }
    }
}

@Composable
private fun MediaHubSkeletonCard(
    accentColor: Color,
    shimmerProgress: () -> Float,
    titleWidthFraction: Float
) {
    val cardShape = RoundedCornerShape(CornerRadiusMedium)
    val badgeShape = RoundedCornerShape(CornerRadiusCompact)
    val lineShape = RoundedCornerShape(CornerRadiusTiny)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(cardShape)
            .background(Surface1)
            .border(1.dp, GlassHairline, cardShape)
            .drawBehind {
                val p = shimmerProgress()
                val startX = size.width * p
                val startY = size.height * p * 0.45f
                val band = size.width * 0.75f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = 0.04f),
                            Color.White.copy(alpha = 0.055f),
                            Color.Transparent
                        ),
                        start = Offset(startX - band, startY - band * 0.4f),
                        end = Offset(startX + band, startY + band * 0.4f)
                    )
                )
            }
    ) {
        // Top-left watched status badge placeholder
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(Surface2.copy(alpha = 0.75f))
                .border(0.75.dp, GlassHairline, CircleShape)
        )

        // Top-right type pill placeholder (MOVIE / SERIES)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .width(48.dp)
                .height(18.dp)
                .clip(badgeShape)
                .background(Surface2.copy(alpha = 0.85f))
                .border(0.75.dp, GlassHairline, badgeShape)
        )

        // Bottom dark scrim matching MediaHubPosterCard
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

        // Bottom metadata + 2-line title skeleton placeholders
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.52f)
                        .height(10.dp)
                        .clip(lineShape)
                        .background(Surface2.copy(alpha = 0.9f))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(titleWidthFraction)
                    .height(13.dp)
                    .clip(lineShape)
                    .background(Color.White.copy(alpha = 0.12f))
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.48f)
                    .height(13.dp)
                    .clip(lineShape)
                    .background(Color.White.copy(alpha = 0.08f))
            )
        }
    }
}
