package com.codershubinc.aaxion_mob.feature.music

import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import com.codershubinc.aaxion_mob.core.media.ArtworkResolver
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.buildArtworkUrl
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
fun MusicTrackCard(
    track: FileItem,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    siblingFiles: List<FileItem>,
    serverUri: String,
    token: String,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val artworkUrl = remember(track.rawPath, siblingFiles) {
        ArtworkResolver.findArtworkUrl(track, siblingFiles, serverUri, token)
    }

    val cachedAccent = remember(artworkUrl) {
        ArtworkColorExtractor.getCachedColor(artworkUrl)
    }
    var dynamicAccent by remember(artworkUrl) {
        mutableStateOf(cachedAccent ?: AccentEmerald)
    }

    val animatedAccent by animateColorAsState(
        targetValue = dynamicAccent,
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "card_artwork_dynamic_accent"
    )

    val cleanTitle = track.nameWithoutExtension.ifBlank { track.name }
    val formatBadge = track.extension.uppercase().ifBlank { "MP3" }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadiusPill))
            .background(
                if (isCurrentTrack) Surface2.copy(alpha = 0.85f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 48x48px Squircle Album Artwork container
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Surface2)
                    .border(
                        1.dp,
                        if (isCurrentTrack) animatedAccent.copy(alpha = 0.6f) else HairlineBorder,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!artworkUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(artworkUrl)
                            .allowHardware(false)
                            .crossfade(true)
                            .build(),
                        contentDescription = cleanTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onSuccess = { state ->
                            val drawable = state.result.drawable
                            if (drawable is BitmapDrawable) {
                                val extracted = ArtworkColorExtractor.extractAccent(
                                    bitmap = drawable.bitmap,
                                    cacheKey = artworkUrl,
                                    fallback = AccentEmerald
                                )
                                dynamicAccent = extracted
                            }
                        }
                    )
                } else {
                    Icon(
                        imageVector = if (isCurrentTrack && isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (isCurrentTrack) animatedAccent else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (isCurrentTrack && isPlaying) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(animatedAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Track metadata
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = cleanTitle,
                    color = if (isCurrentTrack) animatedAccent else TextPrimary,
                    fontSize = 14.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = track.path.substringBeforeLast('/', "Audio").substringAfterLast('/').ifBlank { "Audio" },
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Inline metadata format badge pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Surface2)
                            .border(0.5.dp, HairlineBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = formatBadge,
                            color = if (isCurrentTrack) animatedAccent else TextSecondary,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = IntentUtils.formatFileSize(track.size),
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono
                    )
                }
            }

            // Circular Play / Pause Button
            IconButton(
                onClick = onPlayPauseToggle,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrentTrack && isPlaying) animatedAccent.copy(alpha = 0.20f)
                        else Surface2
                    )
                    .border(
                        0.5.dp,
                        if (isCurrentTrack && isPlaying) animatedAccent.copy(alpha = 0.40f) else HairlineBorder,
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (isCurrentTrack && isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isCurrentTrack && isPlaying) "Pause" else "Play",
                    tint = if (isCurrentTrack && isPlaying) animatedAccent else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (!isCurrentTrack) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 72.dp, end = 12.dp),
                thickness = 0.5.dp,
                color = HairlineBorder.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
fun MusicTrackCard(
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    serverUri: String,
    token: String,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val artworkUrl = remember(track.imagePath, serverUri, token) {
        if (track.imagePath.isNotBlank()) track.buildArtworkUrl(serverUri, token) else null
    }

    val cachedAccent = remember(artworkUrl) {
        ArtworkColorExtractor.getCachedColor(artworkUrl)
    }
    var dynamicAccent by remember(artworkUrl) {
        mutableStateOf(cachedAccent ?: AccentEmerald)
    }

    val animatedAccent by animateColorAsState(
        targetValue = dynamicAccent,
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "track_artwork_dynamic_accent"
    )

    val formatBadge = track.filePath.substringAfterLast('.', "MP3").uppercase()
    val durSec = track.duration.toInt()
    val durationText = if (durSec > 0) {
        String.format(java.util.Locale.US, "%d:%02d", durSec / 60, durSec % 60)
    } else ""

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadiusPill))
            .background(
                if (isCurrentTrack) Surface2.copy(alpha = 0.85f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 48x48px Squircle Album Artwork container
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Surface2)
                    .border(
                        1.dp,
                        if (isCurrentTrack) animatedAccent.copy(alpha = 0.6f) else HairlineBorder,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!artworkUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(artworkUrl)
                            .allowHardware(false)
                            .crossfade(true)
                            .build(),
                        contentDescription = track.displayTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onSuccess = { state ->
                            val drawable = state.result.drawable
                            if (drawable is BitmapDrawable) {
                                val extracted = ArtworkColorExtractor.extractAccent(
                                    bitmap = drawable.bitmap,
                                    cacheKey = artworkUrl,
                                    fallback = AccentEmerald
                                )
                                dynamicAccent = extracted
                            }
                        }
                    )
                } else {
                    Icon(
                        imageVector = if (isCurrentTrack && isPlaying) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (isCurrentTrack) animatedAccent else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (isCurrentTrack && isPlaying) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(animatedAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Track metadata: Title, 1-line Artist & Album subtitle, Format & Duration
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = track.displayTitle,
                    color = if (isCurrentTrack) animatedAccent else TextPrimary,
                    fontSize = 14.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = buildString {
                        append(track.displayArtist)
                        if (track.album.isNotBlank() && track.album != track.title) {
                            append(" • ")
                            append(track.album)
                        }
                    },
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Inline metadata format badge pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Surface2)
                            .border(0.5.dp, HairlineBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = formatBadge,
                            color = if (isCurrentTrack) animatedAccent else TextSecondary,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (durationText.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = durationText,
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono
                        )
                    }

                    if (track.releaseYear > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = track.releaseYear.toString(),
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
            }

            // Circular Play / Pause Action Button
            IconButton(
                onClick = onPlayPauseToggle,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrentTrack && isPlaying) animatedAccent.copy(alpha = 0.20f)
                        else Surface2
                    )
                    .border(
                        0.5.dp,
                        if (isCurrentTrack && isPlaying) animatedAccent.copy(alpha = 0.40f) else HairlineBorder,
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (isCurrentTrack && isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isCurrentTrack && isPlaying) "Pause" else "Play",
                    tint = if (isCurrentTrack && isPlaying) animatedAccent else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (!isCurrentTrack) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 72.dp, end = 12.dp),
                thickness = 0.5.dp,
                color = HairlineBorder.copy(alpha = 0.4f)
            )
        }
    }
}
