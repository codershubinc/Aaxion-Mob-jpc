package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassTonalBorder
import com.codershubinc.aaxion_mob.ui.theme.GlassTonalFill
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSlateLight

/**
 * Floating Up Next pill displayed in the video player near episode completion
 * or during the post-episode auto-play countdown.
 */
@Composable
fun UpNextOverlay(
    nextEpisode: EpisodeItem,
    countdownSeconds: Int?,
    accentColor: Color,
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(CornerRadiusMedium)
    val badge = nextEpisode.parsed.seasonEpisodeBadge
    val title = nextEpisode.parsed.getFormattedTitle(null)
        .ifBlank { nextEpisode.file.displayName(36) }

    Surface(
        modifier = modifier
            .widthIn(min = 210.dp, max = 300.dp)
            .clip(cardShape)
            .border(1.dp, GlassBrushes.specularBorder(accentColor), cardShape),
        color = SurfaceModalOled,
        shadowElevation = 12.dp,
        shape = cardShape
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val label = when {
                    countdownSeconds != null && badge != null -> "UP NEXT ($badge) • ${countdownSeconds}s"
                    countdownSeconds != null -> "UP NEXT IN ${countdownSeconds}s"
                    badge != null -> "UP NEXT • $badge"
                    else -> "UP NEXT"
                }
                Text(
                    text = label,
                    color = accentColor,
                    fontSize = 9.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Play Now Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable(onClick = onPlayNow)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play Next Episode",
                    tint = Color.Black,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Next",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Dismiss
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(GlassTonalFill)
                    .border(0.6.dp, GlassTonalBorder, CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel Up Next",
                    tint = TextSlateLight,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
