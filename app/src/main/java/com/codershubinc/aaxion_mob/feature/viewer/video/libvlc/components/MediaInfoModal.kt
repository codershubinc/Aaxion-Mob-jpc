package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.designsystem.GlassButton
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact, elegant glass modal presenting cached IMDb/DB metadata, plot synopsis,
 * cast/director info, and video technical specifications upon tapping the title HUD pill.
 */
@Composable
fun MediaInfoModal(
    state: VlcPlayerState,
    onDismiss: () -> Unit,
    onScrobble: () -> Unit = {},
    accentColor: Color = LocalAccentColor.current
) {
    val context = LocalContext.current
    val dialogShape = RoundedCornerShape(20.dp)
    val omdb = state.omdbItem
    val poster = state.curatedPosterUrl ?: omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.90f)
                .clip(dialogShape)
                .background(GlassBrushes.elevatedPopupSurface(accentColor))
                .border(1.dp, GlassBrushes.specularBorder(accentColor.copy(alpha = 0.35f)), dialogShape)
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // 1. Header: Icon + "Details" + Close button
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
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Media Details",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    GlassPillIconButton(
                        onClick = onDismiss,
                        icon = Icons.Default.Close,
                        contentDescription = "Close details",
                        size = 30.dp,
                        iconSize = 15.dp,
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 1.5. Watch Library Status & Manual Scrobble Div
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when (state.watchLibraryStatus) {
                                is WatchLibraryMediaStatus.InLibrary -> Color(0xFF142E1F)
                                is WatchLibraryMediaStatus.Error -> Color(0xFF331616)
                                else -> Surface2.copy(alpha = 0.85f)
                            }
                        )
                        .border(
                            width = 0.8.dp,
                            color = when (state.watchLibraryStatus) {
                                is WatchLibraryMediaStatus.InLibrary -> Color(0xFF2E7D32).copy(alpha = 0.6f)
                                is WatchLibraryMediaStatus.Error -> AaxionDanger.copy(alpha = 0.4f)
                                else -> GlassHairline
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            when (val status = state.watchLibraryStatus) {
                                is WatchLibraryMediaStatus.InLibrary -> {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF2E7D32).copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF4CAF50),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "IN WATCH LIBRARY",
                                            color = Color(0xFF81C784),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMono
                                        )
                                        val epDetail = if (status.item.type == "series") {
                                            if (status.item.season != null && status.item.episode != null) {
                                                "Watching • S%02dE%02d".format(status.item.season, status.item.episode)
                                            } else "Watching"
                                        } else "Watched / Completed"
                                        Text(
                                            text = epDetail,
                                            color = TextSecondary,
                                            fontSize = 10.5.sp,
                                            fontFamily = ModernSans,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                is WatchLibraryMediaStatus.Checking -> {
                                    Box(
                                        modifier = Modifier.size(28.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = accentColor,
                                            strokeWidth = 2.dp
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "CHECKING LIBRARY...",
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = JetBrainsMono
                                        )
                                        Text(
                                            text = "Querying Watch Library",
                                            color = TextTertiary,
                                            fontSize = 10.sp,
                                            fontFamily = ModernSans
                                        )
                                    }
                                }
                                is WatchLibraryMediaStatus.Error -> {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(AaxionDanger.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudOff,
                                            contentDescription = null,
                                            tint = AaxionDanger,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "NOT CONNECTED",
                                            color = AaxionDanger,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMono
                                        )
                                        Text(
                                            text = status.message,
                                            color = TextSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = ModernSans,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(AccentAmber.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BookmarkAdd,
                                            contentDescription = null,
                                            tint = AccentAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "TO ADD (NOT IN LIBRARY)",
                                            color = AccentAmber,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMono
                                        )
                                        Text(
                                            text = "Not logged in Watch Library",
                                            color = TextSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = ModernSans
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val isInLibrary = state.watchLibraryStatus is WatchLibraryMediaStatus.InLibrary
                        GlassButton(
                            text = if (state.isScrobbling) "Adding..." else if (isInLibrary) "Update" else "+ Add",
                            onClick = onScrobble,
                            isLoading = state.isScrobbling,
                            enabled = !state.isScrobbling,
                            cornerRadius = 8.dp,
                            accentColor = if (isInLibrary) Color(0xFF388E3C) else accentColor,
                            modifier = Modifier.height(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Poster thumbnail + Title & Overview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!poster.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .size(width = 65.dp, height = 95.dp)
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = state.title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Badges Row: Rating, Year, Runtime
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!state.curatedRating.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFF5C518).copy(alpha = 0.22f))
                                        .border(0.5.dp, Color(0xFFF5C518).copy(alpha = 0.60f), RoundedCornerShape(4.dp))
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
                                    fontSize = 11.5.sp
                                )
                            }

                            if (!omdb?.runtime.isNullOrBlank() && omdb!!.runtime != "N/A") {
                                Text(
                                    text = "•",
                                    color = TextSecondary.copy(alpha = 0.5f),
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = omdb!!.runtime,
                                    color = TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        if (!omdb?.genre.isNullOrBlank() && omdb!!.genre != "N/A") {
                            Text(
                                text = omdb!!.genre,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3. Synopsis / Plot if available
                if (!omdb?.plot.isNullOrBlank() && omdb!!.plot != "N/A") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Surface2.copy(alpha = 0.65f))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = omdb!!.plot,
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 4. Director & Cast if available
                val director = omdb?.director?.takeIf { it.isNotBlank() && it != "N/A" }
                val cast = omdb?.actors?.takeIf { it.isNotBlank() && it != "N/A" }

                if (director != null || cast != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (director != null) {
                            Text(
                                text = "Director: $director",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (cast != null) {
                            Text(
                                text = "Cast: $cast",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = GlassHairline.copy(alpha = 0.35f))
                Spacer(modifier = Modifier.height(10.dp))

                // 5. Technical Media Specifications
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val resLabel = when {
                        state.videoWidth >= 3840 -> "4K UHD (${state.videoWidth}x${state.videoHeight})"
                        state.videoWidth >= 1920 -> "1080p FHD (${state.videoWidth}x${state.videoHeight})"
                        state.videoWidth >= 1280 -> "720p HD (${state.videoWidth}x${state.videoHeight})"
                        state.videoWidth > 0 -> "${state.videoWidth}x${state.videoHeight}"
                        else -> "Video Stream"
                    }

                    val selectedAudio = state.audioTracks.firstOrNull { it.id == state.selectedAudioTrackId }?.name
                        ?: if (state.audioTracks.isNotEmpty()) "${state.audioTracks.size} Audio Tracks" else "Default Audio"

                    val selectedSub = state.subtitleTracks.firstOrNull { it.id == state.selectedSubtitleTrackId }?.name
                        ?: if (state.selectedSubtitleTrackId == -1) "Off" else "Default Subtitles"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoLabelValue(label = "Resolution", value = resLabel, modifier = Modifier.weight(1f))
                        InfoLabelValue(
                            label = "Duration",
                            value = TimeFormatHelper.formatDuration(state.durationMs),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InfoLabelValue(label = "Audio", value = selectedAudio, modifier = Modifier.weight(1f))
                        InfoLabelValue(label = "Subtitles", value = selectedSub, modifier = Modifier.weight(1f))
                    }

                    if (state.fileSize > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            InfoLabelValue(
                                label = "Size",
                                value = Formatter.formatFileSize(context, state.fileSize),
                                modifier = Modifier.weight(1f)
                            )
                            if (state.directoryName.isNotBlank()) {
                                InfoLabelValue(
                                    label = "Folder",
                                    value = state.directoryName,
                                    modifier = Modifier.weight(1f)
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
private fun InfoLabelValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(vertical = 2.dp, horizontal = 4.dp)) {
        Text(
            text = label,
            color = TextSecondary.copy(alpha = 0.7f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
