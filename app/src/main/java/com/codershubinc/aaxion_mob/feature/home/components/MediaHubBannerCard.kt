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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.feature.mediahub.MediaHubAggregator
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact Obsidian Glass entry card on HomeScreen for opening the unified Movies & Series Hub.
 */
@Composable
fun MediaHubBannerCard(
    onOpenMediaHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val omdbDb = remember(context) { OmdbMetadataCacheDb.getInstance(context) }
    val omdbMap by omdbDb.cachedItems.collectAsState()
    val dirManager = remember(context) { MediaDirectoryManager.getInstance(context) }
    val dirTypesMap by dirManager.directoryTypes.collectAsState()

    val (movieCount, seriesCount) = remember(omdbMap, dirTypesMap) {
        val entries = MediaHubAggregator.buildEntries(
            omdbItems = omdbMap.values,
            resolveDirType = { path -> dirManager.resolveDirectoryType(path) }
        )
        val movies = entries.count { it.mediaType == DirectoryMediaType.MOVIES }
        val series = entries.count { it.mediaType == DirectoryMediaType.SERIES }
        movies to series
    }

    val cardShape = RoundedCornerShape(18.dp)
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
                .clip(RoundedCornerShape(12.dp))
                .background(AccentAmber.copy(alpha = 0.18f))
                .border(0.8.dp, AccentAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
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
            Text(
                text = "Movies & Series Hub",
                color = TextPrimary,
                fontSize = 14.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (movieCount + seriesCount > 0) {
                    "$movieCount Movies • $seriesCount Series indexed"
                } else {
                    "Browse posters, IMDb ratings & genres"
                },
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
