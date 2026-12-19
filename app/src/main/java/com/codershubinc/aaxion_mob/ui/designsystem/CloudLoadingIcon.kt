package com.codershubinc.aaxion_mob.ui.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium

@Composable
fun CloudLoadingIcon(
    @Suppress("UNUSED_PARAMETER") color: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "aaxion_loading_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aaxion_loading_alpha"
    )

    Image(
        painter = painterResource(id = R.drawable.aaxion_logo),
        contentDescription = "Loading...",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(64.dp)
            .clip(RoundedCornerShape(CornerRadiusMedium))
            .alpha(pulseAlpha)
    )
}
