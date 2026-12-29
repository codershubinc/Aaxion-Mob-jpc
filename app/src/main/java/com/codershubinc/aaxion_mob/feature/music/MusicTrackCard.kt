package com.codershubinc.aaxion_mob.feature.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.media.ArtworkResolver
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.network.buildArtworkUrl
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBadge
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCardCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassTonalFill
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.MiniPlayerBorder
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicCardContainerBg
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary

/**
 * Displays an indexed [MusicTrack] as a Full-Bleed / Split-Bleed Hybrid card
 * with upper bounded cover art blending into a dark metadata footer.
 */
@Composable
fun MusicTrackCard(
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    serverUri: String,
    token: String,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    isOfflineCached: Boolean = false,
    downloadProgress: Float? = null,
    onToggleOffline: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    menuContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artworkUrl = remember(track.imagePath, serverUri, token) {
        if (track.imagePath.isNotBlank()) track.buildArtworkUrl(serverUri, token) else null
    }
    MusicTrackHybridCardShell(
        title = track.cleanTitle,
        artist = track.displayArtist,
        codecLabel = track.codecLabel,
        durationText = track.formattedDuration,
        artworkUrl = artworkUrl,
        isCurrentTrack = isCurrentTrack,
        isPlaying = isPlaying,
        isFavorite = isFavorite,
        onToggleFavorite = onToggleFavorite,
        isOfflineCached = isOfflineCached,
        downloadProgress = downloadProgress,
        onToggleOffline = onToggleOffline,
        onLongClick = onLongClick,
        menuContent = menuContent,
        onClick = onClick,
        onPlayPauseToggle = onPlayPauseToggle,
        modifier = modifier
    )
}

/**
 * Fallback overload for unindexed drive audio [FileItem] entries rendered in the same hybrid grid.
 */
@Composable
fun MusicTrackCard(
    track: FileItem,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    siblingFiles: List<FileItem>,
    serverUri: String,
    token: String,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artworkUrl = remember(track.rawPath, siblingFiles, serverUri, token) {
        ArtworkResolver.findArtworkUrl(track, siblingFiles, serverUri, token)
    }
    val rawName = track.nameWithoutExtension.ifBlank { track.name }
    MusicTrackHybridCardShell(
        title = cleanMusicTitle(rawName),
        artist = track.path.substringBeforeLast('/').substringAfterLast('/', "Library"),
        codecLabel = track.extension.uppercase().ifBlank { "AUDIO" },
        durationText = "",
        artworkUrl = artworkUrl,
        isCurrentTrack = isCurrentTrack,
        isPlaying = isPlaying,
        isFavorite = false,
        onToggleFavorite = null,
        isOfflineCached = false,
        downloadProgress = null,
        onToggleOffline = null,
        onLongClick = onLongClick,
        menuContent = null,
        onClick = onClick,
        onPlayPauseToggle = onPlayPauseToggle,
        modifier = modifier
    )
}

/**
 * Full-Bleed / Split-Bleed Hybrid card:
 * upper square/4:3 artwork fading through a bottom scrim into a dark `#0B0D10` footer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicTrackHybridCardShell(
    title: String,
    artist: String,
    codecLabel: String,
    durationText: String,
    artworkUrl: String?,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: (() -> Unit)?,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    menuContent: (@Composable () -> Unit)?,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalAccentColor.current
    val haptic = LocalHapticFeedback.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White
    val cardShape = RoundedCornerShape(CornerRadiusCardCompact)
    val borderColor by animateColorAsState(
        targetValue = if (isCurrentTrack) accentColor else MusicCardBorder,
        animationSpec = tween(durationMillis = 200),
        label = "music_card_border"
    )
    val borderWidth = if (isCurrentTrack) 1.5.dp else 1.dp

    Box(modifier = modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrentTrack) {
                    Modifier.shadow(
                        elevation = 14.dp,
                        shape = cardShape,
                        ambientColor = accentColor.copy(alpha = 0.45f),
                        spotColor = accentColor.copy(alpha = 0.55f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(cardShape)
            .background(MusicCardContainerBg)
            .border(width = borderWidth, color = borderColor, shape = cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
    ) {
        // Upper cover art cropped identically to the Immersive screen ratio
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)
        ) {
            BoundedTrackArtwork(
                artworkUrl = artworkUrl,
                contentDescription = title,
                isCurrentTrack = isCurrentTrack
            )

            // Subtle dark scrim fading artwork into the #0B0D10 metadata footer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.48f to Color.Transparent,
                            0.82f to MusicCardContainerBg.copy(alpha = 0.72f),
                            1.0f to MusicCardContainerBg
                        )
                    )
            )

            // Active state: subtle static emerald equalizer bars flanking the cover art
            androidx.compose.animation.AnimatedVisibility(
                visible = isCurrentTrack,
                enter = fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = tween(180)),
                exit = fadeOut(animationSpec = tween(140)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 10.dp)
            ) {
                FlankingEqualizerBars(isPlaying = isPlaying, accentColor = accentColor)
            }

            // Optional compact offline download + favorite toggles on top-right
            if (onToggleOffline != null || onToggleFavorite != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onToggleOffline != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isOfflineCached) accentColor.copy(alpha = 0.22f)
                                    else Color.Black.copy(alpha = 0.52f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isOfflineCached) accentColor.copy(alpha = 0.72f) else MiniPlayerBorder,
                                    shape = CircleShape
                                )
                                .clickable(onClick = onToggleOffline),
                            contentAlignment = Alignment.Center
                        ) {
                            if (downloadProgress != null) {
                                CircularProgressIndicator(
                                    progress = { downloadProgress.coerceIn(0f, 1f) },
                                    color = accentColor,
                                    trackColor = Color.White.copy(alpha = 0.16f),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                    contentDescription = if (isOfflineCached) "Remove offline copy" else "Save offline",
                                    tint = if (isOfflineCached) accentColor else Color.White.copy(alpha = 0.80f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    if (onToggleFavorite != null) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                                .border(1.dp, MiniPlayerBorder, CircleShape)
                                .clickable(onClick = onToggleFavorite),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                tint = if (isFavorite) accentColor else Color.White.copy(alpha = 0.80f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Touch play/pause floating circle button at bottom-right of artwork
            val isActivePlaying = isCurrentTrack && isPlaying
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActivePlaying) accentColor
                        else Color.Black.copy(alpha = 0.62f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isActivePlaying) accentColor else MiniPlayerBorder,
                        shape = CircleShape
                    )
                    .clickable(onClick = onPlayPauseToggle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isActivePlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isActivePlaying) "Pause" else "Play",
                    tint = if (isActivePlaying) onAccentColor else Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // Metadata Footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MusicCardContainerBg)
                .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp)
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = artist,
                color = MusicTextMuted,
                fontSize = 11.5.sp,
                fontFamily = ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isCurrentTrack) {
                    // NOW PLAYING badge replaces codec tag when active
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusBadge))
                            .background(accentColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = onAccentColor,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "NOW PLAYING",
                            color = onAccentColor,
                            fontSize = 8.5.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.3.sp
                        )
                    }
                } else {
                    val isFlac = codecLabel == "FLAC"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusBadge))
                            .background(
                                if (isFlac) AccentAmber.copy(alpha = 0.16f)
                                else GlassTonalFill
                            )
                            .border(
                                width = 0.5.dp,
                                color = if (isFlac) AccentAmber.copy(alpha = 0.42f) else MusicCardBorder,
                                shape = RoundedCornerShape(CornerRadiusBadge)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = codecLabel,
                            color = if (isFlac) AccentAmber else MusicTextSecondary,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (durationText.isNotEmpty()) {
                    Text(
                        text = durationText,
                        color = if (isCurrentTrack) accentColor else MusicTextMuted,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }
    }
    menuContent?.invoke()
    }
}

/**
 * Compact static equalizer bars shown on active cover art (zero infinite animations).
 */
@Composable
private fun FlankingEqualizerBars(
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val barColor = if (isPlaying) accentColor else accentColor.copy(alpha = 0.65f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(CornerRadiusCompact))
            .background(Color.Black.copy(alpha = 0.58f))
            .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusCompact))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(18.dp)
                .height(12.dp)
        ) {
            val ratios = if (isPlaying) {
                floatArrayOf(0.45f, 0.95f, 0.62f, 0.85f)
            } else {
                floatArrayOf(0.35f, 0.55f, 0.40f, 0.50f)
            }
            val gap = size.width * 0.12f
            val barWidth = (size.width - gap * (ratios.size - 1)) / ratios.size
            ratios.forEachIndexed { idx, ratio ->
                val h = (size.height * ratio).coerceAtLeast(3f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(idx * (barWidth + gap), size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

/**
 * Loads cover art bounded strictly to <= 256px to keep grid memory flat.
 */
@Composable
internal fun BoundedTrackArtwork(
    artworkUrl: String?,
    contentDescription: String,
    isCurrentTrack: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val maxPx = remember(density) { with(density) { 200.dp.roundToPx().coerceIn(128, 256) } }
    var imageFailed by remember(artworkUrl) { mutableStateOf(false) }

    if (!artworkUrl.isNullOrBlank() && !imageFailed) {
        val request = remember(artworkUrl, maxPx) {
            MusicArtworkCache.buildImageRequest(
                context = context,
                artworkUrl = artworkUrl,
                sizePx = maxPx
            )
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onSuccess = { MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(artworkUrl) },
            onError = { imageFailed = true },
            modifier = modifier.fillMaxSize()
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.aaxion_music_logo),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
    }
}

/**
 * Compact dense list row matching AaxionDesk's List/Table track view for Music Library LIST mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicTrackListRow(
    index: Int,
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    serverUri: String,
    token: String,
    isFavorite: Boolean = false,
    isOfflineCached: Boolean = false,
    downloadProgress: Float? = null,
    onLongClick: () -> Unit,
    menuContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalAccentColor.current
    val haptics = LocalHapticFeedback.current
    val artworkUrl = remember(track.imagePath, serverUri, token) {
        if (track.imagePath.isNotBlank()) track.buildArtworkUrl(serverUri, token) else null
    }
    val rowShape = RoundedCornerShape(CornerRadiusSmall)

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(if (isCurrentTrack) accentColor.copy(alpha = 0.12f) else MusicCardContainerBg)
                .border(
                    width = 0.8.dp,
                    color = if (isCurrentTrack) accentColor.copy(alpha = 0.45f) else MusicCardBorder,
                    shape = rowShape
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                style = TextStyle(
                    color = if (isCurrentTrack) accentColor else MusicTextMuted,
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                )
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(CornerRadiusSmall))
                    .background(Surface2)
            ) {
                BoundedTrackArtwork(
                    artworkUrl = artworkUrl,
                    contentDescription = track.cleanTitle,
                    isCurrentTrack = isCurrentTrack
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track.cleanTitle,
                    color = if (isCurrentTrack) accentColor else TextPrimary,
                    fontFamily = ModernSans,
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(track.displayArtist)
                        if (track.album.isNotBlank()) {
                            append(" • ")
                            append(track.album)
                        }
                    },
                    color = MusicTextSecondary,
                    fontFamily = ModernSans,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Favorite",
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (downloadProgress != null) {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        color = accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(13.dp)
                    )
                } else if (isOfflineCached) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = "Offline cached",
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = track.codecLabel,
                    color = MusicTextSecondary,
                    fontFamily = JetBrainsMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusBadge))
                        .background(Surface2)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Text(
                    text = track.formattedDuration,
                    style = TextStyle(
                        color = if (isCurrentTrack) accentColor else MusicTextMuted,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                IconButton(
                    onClick = onLongClick,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Track options",
                        tint = MusicTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        menuContent?.invoke()
    }
}
