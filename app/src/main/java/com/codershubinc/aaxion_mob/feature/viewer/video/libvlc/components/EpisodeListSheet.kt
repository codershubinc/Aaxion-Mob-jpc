package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.EpisodeItem
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Modern glassmorphic slide-in episode list overlay for series navigation.
 * Adapts seamlessly between landscape (right slide drawer) and portrait (bottom slide sheet).
 */
@Composable
fun EpisodeListSheet(
    episodes: List<EpisodeItem>,
    directoryName: String,
    isLoading: Boolean,
    onSelectEpisode: (FileItem) -> Unit,
    onDismiss: () -> Unit,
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
                    (ep.parsed.episodeTitle?.contains(searchQuery, ignoreCase = true) == true) ||
                    (ep.parsed.seasonEpisodeBadge?.contains(searchQuery, ignoreCase = true) == true)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(onClick = onDismiss)
    ) {
        val containerShape = if (isLandscape) {
            RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
        } else {
            RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        }

        Box(
            modifier = Modifier
                .align(if (isLandscape) Alignment.CenterEnd else Alignment.BottomCenter)
                .then(
                    if (isLandscape) {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(min = 340.dp, max = 420.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.72f)
                    }
                )
                .clip(containerShape)
                .background(Color(0xFF0F0F14).copy(alpha = 0.96f))
                .border(0.8.dp, GlassHairline, containerShape)
                .clickable(enabled = false) {} // Prevent dismiss click inside panel
                .padding(horizontal = 18.dp, vertical = 14.dp)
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
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(StreamerOrange.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = StreamerOrange,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column {
                            Text(
                                text = directoryName.ifBlank { "Series Episodes" },
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = "${episodes.size} Episodes available",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close episodes list",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Search Filter for large directories
                if (episodes.size > 8) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search episode number or name...",
                                color = TextTertiary,
                                fontSize = 12.sp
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
                            focusedBorderColor = StreamerOrange,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                            focusedContainerColor = Color.White.copy(alpha = 0.05f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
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
                                    color = StreamerOrange,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Scanning directory for episodes...",
                                    color = TextSecondary,
                                    fontSize = 12.sp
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
                                text = if (searchQuery.isNotBlank()) "No matching episodes found" else "No video episodes found in this folder",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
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

@Composable
private fun EpisodeRowItem(
    index: Int,
    episode: EpisodeItem,
    onClick: () -> Unit
) {
    val isCurrent = episode.isCurrent
    val rowShape = RoundedCornerShape(12.dp)

    val background = if (isCurrent) {
        Brush.horizontalGradient(
            colors = listOf(
                StreamerOrange.copy(alpha = 0.22f),
                StreamerOrange.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.03f)
            )
        )
    }

    val borderModifier = if (isCurrent) {
        Modifier.border(1.dp, StreamerOrange.copy(alpha = 0.65f), rowShape)
    } else {
        Modifier.border(0.5.dp, Color.White.copy(alpha = 0.08f), rowShape)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(background)
            .then(borderModifier)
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
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isCurrent) StreamerOrange else Color.White.copy(alpha = 0.12f)
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        color = if (isCurrent) Color.Black else Color.White,
                        fontSize = 10.5.sp,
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
                        color = if (isCurrent) StreamerOrange else Color.White,
                        fontSize = 13.sp,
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
                                color = StreamerOrange,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "•", color = TextTertiary, fontSize = 9.sp)
                        }

                        if (episode.durationMs > 0) {
                            Text(
                                text = TimeFormatHelper.formatDuration(episode.durationMs),
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                            Text(text = "•", color = TextTertiary, fontSize = 9.sp)
                        }

                        Text(
                            text = IntentUtils.formatFileSize(episode.file.size),
                            color = TextTertiary,
                            fontSize = 11.sp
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
                        tint = StreamerOrange,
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
                color = StreamerOrange,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}
