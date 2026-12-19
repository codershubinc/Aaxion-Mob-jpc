package com.codershubinc.aaxion_mob.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact Obsidian Glass entry card on HomeScreen for opening the Watch Library Movies & Series Hub.
 */
@Composable
fun MediaHubBannerCard(
    onOpenMediaHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(CornerRadiusHero)
    val bgBrush = Brush.horizontalGradient(
        colors = listOf(
            AccentAmber.copy(alpha = 0.14f),
            AccentViolet.copy(alpha = 0.12f),
            Surface1.copy(alpha = 0.96f)
        )
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = 0.12f), cardShape)
            .clickable(onClick = onOpenMediaHub)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(CornerRadiusPill))
                .background(AccentAmber.copy(alpha = 0.18f))
                .border(0.8.dp, AccentAmber.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusPill)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MovieFilter,
                contentDescription = "Movies & Series Hub",
                tint = AccentAmber,
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Movies & Series Hub",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "by Watch Library",
                    color = AccentAmber,
                    fontSize = 10.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Browse movies, series, ratings & details",
                color = TextSecondary,
                fontSize = 11.5.sp,
                fontFamily = ModernSans
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(CornerRadiusPill))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = "Browse",
                color = TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
