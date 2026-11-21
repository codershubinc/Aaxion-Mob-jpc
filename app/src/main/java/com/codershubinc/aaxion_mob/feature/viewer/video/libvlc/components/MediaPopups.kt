package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact, anchored popup card displaying curated media details (poster, IMDb rating,
 * synopsis, and resolution specs) positioned directly beneath the title bar pill.
 */
@Composable
fun MediaTitlePopupContent(
    state: VlcPlayerState,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val popupShape = RoundedCornerShape(16.dp)
    val omdb = state.omdbItem
    val poster = state.curatedPosterUrl ?: omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }

    Box(
        modifier = modifier
            .widthIn(min = 280.dp, max = 340.dp)
            .clip(popupShape)
            .background(GlassBrushes.elevatedPopupSurface(accentColor))
            .border(1.dp, GlassBrushes.specularBorder(accentColor.copy(alpha = 0.35f)), popupShape)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Header: Icon + "Media Details" + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Media Details",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                GlassPillIconButton(
                    onClick = onDismiss,
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    size = 26.dp,
                    iconSize = 13.dp,
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Poster thumbnail + Title & Overview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!poster.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(width = 58.dp, height = 84.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Surface2)
                            .border(0.8.dp, GlassHairline, RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(poster)
                                .crossfade(true)
                                .build(),
                            contentDescription = state.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Badges Row: Rating, Year, Runtime
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (!state.curatedRating.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFF5C518).copy(alpha = 0.20f))
                                    .border(0.5.dp, Color(0xFFF5C518).copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = state.curatedRating,
                                    color = Color(0xFFF5C518),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!omdb?.year.isNullOrBlank()) {
                            Text(
                                text = omdb!!.year,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }

                        if (!omdb?.runtime.isNullOrBlank() && omdb!!.runtime != "N/A") {
                            Text(
                                text = "•",
                                color = TextSecondary.copy(alpha = 0.5f),
                                fontSize = 10.sp
                            )
                            Text(
                                text = omdb!!.runtime,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (!omdb?.genre.isNullOrBlank() && omdb!!.genre != "N/A") {
                        Text(
                            text = omdb!!.genre,
                            color = TextSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (state.videoWidth > 0 && state.videoHeight > 0) {
                        val resLabel = when {
                            state.videoWidth >= 3840 -> "4K UHD"
                            state.videoWidth >= 1920 -> "1080p FHD"
                            state.videoWidth >= 1280 -> "720p HD"
                            else -> "${state.videoWidth}x${state.videoHeight}"
                        }
                        Text(
                            text = "Resolution: $resLabel",
                            color = TextTertiary,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // 3. Synopsis / Plot if available
            if (!omdb?.plot.isNullOrBlank() && omdb!!.plot != "N/A") {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = GlassHairline, thickness = 0.6.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "SYNOPSIS",
                    color = TextTertiary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMono
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = omdb!!.plot,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact, anchored popup card displaying Watch Library status, sync progress,
 * and one-tap scrobble/update actions positioned directly beneath the Watch Library pill.
 */
@Composable
fun WatchLibraryPopupContent(
    state: VlcPlayerState,
    onScrobble: () -> Unit,
    onToggleNeverAdd: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    val popupShape = RoundedCornerShape(16.dp)
    val status = state.watchLibraryStatus
    val parsed = MediaTitleParser.parse(state.title)

    Box(
        modifier = modifier
            .widthIn(min = 280.dp, max = 340.dp)
            .clip(popupShape)
            .background(GlassBrushes.elevatedPopupSurface(accentColor))
            .border(1.dp, GlassBrushes.specularBorder(accentColor.copy(alpha = 0.35f)), popupShape)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header: Icon + "Watch Library" + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (state.isNeverAddToWatchLibrary) Icons.Default.Block else Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = if (state.isNeverAddToWatchLibrary) Color(0xFFEF5350) else accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Watch Library",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                GlassPillIconButton(
                    onClick = onDismiss,
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    size = 26.dp,
                    iconSize = 13.dp,
                    tint = Color.White
                )
            }

            // 2. Status details card
            if (state.isNeverAddToWatchLibrary) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF261919).copy(alpha = 0.95f))
                        .border(0.8.dp, Color(0xFFEF5350).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(11.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = Color(0xFFEF5350),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "EXCLUDED FROM WATCH LIBRARY",
                                color = Color(0xFFEF5350),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono
                            )
                        }

                        Text(
                            text = state.title,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = "Saved in local preferences. This title will never be automatically or manually scrobbled.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                GlassButton(
                    text = "Allow Adding to Watch Library",
                    onClick = { onToggleNeverAdd(false) },
                    cornerRadius = 8.dp,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                )
            } else {
                when (status) {
                    is WatchLibraryMediaStatus.InLibrary -> {
                        val item = status.item
                        val isSeries = item.type == "series"
                        val currentSeason = parsed.seasonNumber ?: 1
                        val currentEpisode = parsed.episodeNumber ?: 1

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF142E1F).copy(alpha = 0.9f))
                                .border(0.8.dp, Color(0xFF2E7D32).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(11.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF4CAF50),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "LOGGED IN WATCH LIBRARY",
                                        color = Color(0xFF81C784),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono
                                    )
                                }

                                Text(
                                    text = item.title.ifBlank { state.title },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (isSeries) {
                                    val loggedEp = if (item.season != null && item.episode != null) {
                                        "Season ${item.season}, Episode ${item.episode}"
                                    } else "Watching"
                                    Text(
                                        text = "Library status: $loggedEp",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    if (item.season != currentSeason || item.episode != currentEpisode) {
                                        Text(
                                            text = "Current playback: S%02dE%02d".format(currentSeason, currentEpisode),
                                            color = AccentEmerald,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Status: Completed (Watched)",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                if (!item.imdbId.isNullOrBlank()) {
                                    Text(
                                        text = "IMDb: ${item.imdbId}",
                                        color = TextTertiary,
                                        fontSize = 10.sp,
                                        fontFamily = JetBrainsMono
                                    )
                                }
                            }
                        }

                        GlassButton(
                            text = if (state.isScrobbling) "Updating..." else "Update Watch Library",
                            onClick = onScrobble,
                            isLoading = state.isScrobbling,
                            enabled = !state.isScrobbling,
                            cornerRadius = 8.dp,
                            accentColor = Color(0xFF388E3C),
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        )
                    }

                    is WatchLibraryMediaStatus.Checking -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Surface2.copy(alpha = 0.7f))
                                .border(0.8.dp, GlassHairline, RoundedCornerShape(10.dp))
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = accentColor,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Checking Watch Library...",
                                    color = TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontFamily = ModernSans
                                )
                            }
                        }
                    }

                    is WatchLibraryMediaStatus.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF331616).copy(alpha = 0.9f))
                                .border(0.8.dp, AaxionDanger.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(11.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = AaxionDanger,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "WATCH LIBRARY OFFLINE",
                                        color = AaxionDanger,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono
                                    )
                                }
                                Text(
                                    text = status.message,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        GlassButton(
                            text = "Retry Scrobble",
                            onClick = onScrobble,
                            isLoading = state.isScrobbling,
                            enabled = !state.isScrobbling,
                            cornerRadius = 8.dp,
                            accentColor = accentColor,
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        )
                    }

                    else -> {
                        // Not in library or idle
                        val isSeries = parsed.isSeries || parsed.seasonNumber != null || parsed.episodeNumber != null
                        val currentSeason = parsed.seasonNumber ?: 1
                        val currentEpisode = parsed.episodeNumber ?: 1

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .border(0.8.dp, AccentAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(11.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BookmarkAdd,
                                        contentDescription = null,
                                        tint = AccentAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "NOT IN WATCH LIBRARY",
                                        color = AccentAmber,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono
                                    )
                                }

                                Text(
                                    text = state.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                val logPlan = if (isSeries) {
                                    "Will log as: Watching (S%02dE%02d)".format(currentSeason, currentEpisode)
                                } else {
                                    "Will log as: Completed (Watched)"
                                }
                                Text(
                                    text = logPlan,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )

                                if (!state.isInCustomMediaDir) {
                                    Text(
                                        text = "Folder is not designated as Movies/Series. Auto-scrobble is disabled.",
                                        color = Color(0xFF90CAF9),
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }

                        GlassButton(
                            text = if (state.isScrobbling) "Adding..." else if (!state.isInCustomMediaDir) "+ Add Manually to Watch Library" else "+ Add to Watch Library",
                            onClick = onScrobble,
                            isLoading = state.isScrobbling,
                            enabled = !state.isScrobbling,
                            cornerRadius = 8.dp,
                            accentColor = if (state.isInCustomMediaDir) AccentAmber else Color(0xFF1976D2),
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        )
                    }
                }

                // Option: "Never add to Watch Library" (stored locally)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleNeverAdd(true) }
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(0.5.dp, GlassHairline, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Column {
                            Text(
                                text = "Never add to Watch Library",
                                color = TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Save preference locally to exclude title",
                                color = TextTertiary,
                                fontSize = 9.5.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "NEVER",
                            color = TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
            }
        }
    }
}
