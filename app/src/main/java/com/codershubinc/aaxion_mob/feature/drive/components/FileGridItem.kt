package com.codershubinc.aaxion_mob.feature.drive.components

import android.content.Intent
import androidx.compose.foundation.background
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildThumbUrl
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.modals.FileActionModal
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.*

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FileGridItem(
    file: FileItem,
    baseUrl: String,
    token: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    isMediaPosterGrid: Boolean = false,
    dirTypesMap: Map<String, com.codershubinc.aaxion_mob.core.media.DirectoryMediaType>? = null,
    omdbMap: Map<String, com.codershubinc.aaxion_mob.core.data.OmdbMediaItem>? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showActionModal by remember { mutableStateOf(false) }

    val thumbUrl = remember(baseUrl, file.rawPath, token) {
        file.buildThumbUrl(baseUrl, token)
    }

    val imageRequest = remember(thumbUrl) {
        coil.request.ImageRequest.Builder(context)
            .data(thumbUrl)
            .crossfade(true)
            .size(128)
            .build()
    }

    val fileStyle = resolveFileStyle(file)

    val dirManager = remember(context) { com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager.getInstance(context) }
    val effectiveDirTypes = dirTypesMap ?: dirManager.directoryTypes.collectAsState().value
    val designatedType = remember(effectiveDirTypes, file.rawPath, file.isDir) {
        if (file.isDir) dirManager.resolveDirectoryType(file.rawPath) else com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE
    }
    val explicitType = remember(effectiveDirTypes, file.rawPath, file.isDir) {
        if (file.isDir) dirManager.getExplicitType(file.rawPath) else com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE
    }

    // Only parse media metadata for video files or TV Series folders (never for movie directories or generic folders)
    val parsedMedia = remember(file.name, file.isDir, file.isVideo, designatedType, explicitType) {
        when {
            file.isVideo -> com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(
                file.name,
                isSeriesHint = designatedType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES
            )
            file.isDir && designatedType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES && explicitType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE ->
                com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(file.name, isSeriesHint = true)
            else -> null
        }
    }

    val omdbDb = remember(context) { com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb.getInstance(context) }
    val effectiveOmdbMap = omdbMap ?: omdbDb.cachedItems.collectAsState().value
    val omdbItem = remember(effectiveOmdbMap, file.rawPath, parsedMedia) {
        if (parsedMedia != null) omdbDb.getForMedia(parsedMedia, file.rawPath) else null
    }

    // A directory marked as Movies, any folder inside a Movies directory, or generic directories NEVER get posters.
    // Posters are ONLY for video files (movies/episodes) and TV series/season folders inside a Series directory.
    val isEligibleForPoster = when {
        file.isVideo -> true
        file.isDir -> {
            explicitType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE &&
            designatedType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.SERIES &&
            parsedMedia != null && parsedMedia.isSeries
        }
        else -> false
    }

    val hasOmdbPoster = isEligibleForPoster && omdbItem != null && omdbItem.hasPoster
    val seasonBadge = if (isEligibleForPoster) parsedMedia?.seasonEpisodeBadge else null
    val ratingText = omdbItem?.rating?.trim().orEmpty()
    val hasValidRating = ratingText.isNotEmpty() && !ratingText.equals("N/A", ignoreCase = true)

    val accentColor = LocalAccentColor.current
    val selectionBg = if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent
    val selectionBorder = if (isSelected) accentColor.copy(alpha = 0.65f) else Color.Transparent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CornerRadiusChip))
            .background(selectionBg)
            .border(if (isSelected) 1.dp else 0.dp, selectionBorder, RoundedCornerShape(CornerRadiusChip))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CornerRadiusChip))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (onLongClick != null) {
                            onLongClick()
                        } else {
                            showActionModal = true
                        }
                    }
                )
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
        if (isEligibleForPoster) {
            // High-resolution OMDB 2:3 Movie / Series Poster Card (with styled fallback cover)
            val posterSource = remember(omdbItem?.posterUrl, hasOmdbPoster) {
                if (hasOmdbPoster) {
                    com.codershubinc.aaxion_mob.core.data.PosterCacheManager.getInstance(context)
                        .resolvePosterSource(omdbItem?.posterUrl)
                } else {
                    null
                }
            }
            var posterLoadFailed by remember(posterSource) { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(MusicSplitTrayBg)
                    .border(0.75.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill)),
                contentAlignment = Alignment.Center
            ) {
                if (hasOmdbPoster && posterSource != null && !posterLoadFailed) {
                    AsyncImage(
                        model = coil.request.ImageRequest.Builder(context)
                            .data(posterSource)
                            .crossfade(true)
                            .size(240)
                            .build(),
                        contentDescription = omdbItem?.title ?: file.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onError = { posterLoadFailed = true },
                        onSuccess = { posterLoadFailed = false }
                    )
                } else {
                    PosterPlaceholderCover(
                        title = parsedMedia?.cleanTitle?.takeIf { it.isNotBlank() } ?: file.displayName(24),
                        isSeries = parsedMedia?.isSeries == true,
                        tint = fileStyle.tint
                    )
                }

                // Rating Badge (Top End) — only when valid non-empty rating is present
                if (hasValidRating) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(CornerRadiusTiny))
                            .background(Color.Black.copy(alpha = 0.75f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "★ $ratingText",
                            color = ImdbGold,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Season / Episode Badge on Bottom Right of Poster
                if (seasonBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(CornerRadiusTiny))
                            .background(Color.Black.copy(alpha = 0.88f))
                            .border(0.6.dp, StreamerPurple.copy(alpha = 0.75f), RoundedCornerShape(CornerRadiusTiny))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = seasonBadge,
                            color = BadgePurpleText,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        )
                    }
                }
            }
        } else {
            val usePosterFolderRatio = file.isDir && isMediaPosterGrid
            val tileModifier = if (usePosterFolderRatio) {
                Modifier
                    .width(68.dp)
                    .aspectRatio(2f / 3f)
            } else {
                Modifier.size(64.dp)
            }
            // Translucent obsidian glass tile with specular border and soft radial glow
            Box(
                modifier = tileModifier
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(GlassSurfaceLow)
                    .border(1.dp, AaxionBorder, RoundedCornerShape(CornerRadiusPill))
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    fileStyle.tint.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension / 1.4f
                            )
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (file.isImage) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(CornerRadiusPill)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    FileVisualIcon(
                        fileStyle = fileStyle,
                        iconSize = 36.dp
                    )
                }

                if (seasonBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(CornerRadiusBar))
                            .background(Color.Black.copy(alpha = 0.88f))
                            .border(0.5.dp, StreamerPurple.copy(alpha = 0.6f), RoundedCornerShape(CornerRadiusBar))
                            .padding(horizontal = 3.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = seasonBadge,
                            color = StreamerPurple,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (file.isDir && designatedType != com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE) {
                    val isMovie = designatedType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES
                    val badgeColor = if (isMovie) StreamerOrange else StreamerPurple
                    if (usePosterFolderRatio) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(badgeColor.copy(alpha = 0.22f))
                                .border(0.5.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(CornerRadiusTiny))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (isMovie) "MOVIES" else "SERIES",
                                color = badgeColor,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(if (usePosterFolderRatio) 4.dp else 2.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                            .border(1.2.dp, Color.Black, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Title and season/episode info — keep non-poster filenames on 1 line with MiddleEllipsis
        val displayTitle = if (isEligibleForPoster) {
            parsedMedia?.getCompactGridTitle(omdbItem?.title) ?: omdbItem?.title?.takeIf { it.isNotBlank() } ?: file.displayName(30)
        } else {
            file.name
        }
        Text(
            text = displayTitle,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = if (isEligibleForPoster) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = if (isEligibleForPoster) 2 else 1,
            softWrap = isEligibleForPoster,
            overflow = if (isEligibleForPoster) TextOverflow.Ellipsis else TextOverflow.MiddleEllipsis,
            modifier = Modifier.fillMaxWidth()
        )

        // Subtitle: Series title for episodes, year for movies
        val subtitleText = when {
            parsedMedia != null && parsedMedia.isSeries && parsedMedia.episodeNumber != null -> {
                omdbItem?.title?.takeIf { it.isNotBlank() } ?: parsedMedia.cleanTitle
            }
            hasOmdbPoster && omdbItem!!.year.isNotBlank() -> omdbItem.year
            parsedMedia != null && parsedMedia.year != null -> parsedMedia.year
            else -> null
        }

        if (subtitleText != null) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitleText,
                color = TextTertiary,
                fontSize = 9.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (file.isDir && !isMediaPosterGrid && designatedType != com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE) {
            val isMovie = designatedType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES
            val badgeColor = if (isMovie) StreamerOrange else StreamerPurple
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusTiny))
                    .background(badgeColor.copy(alpha = 0.18f))
                    .border(0.5.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(CornerRadiusTiny))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = if (isMovie) "MOVIES" else "SERIES",
                    color = badgeColor,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
            }
        }
    }

    if (isSelectionMode) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (isSelected) accentColor else Color.Black.copy(alpha = 0.55f))
                .border(1.dp, if (isSelected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = Color.Black,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

if (showActionModal) {
        FileActionModal(
            file = file,
            baseUrl = baseUrl,
            token = token,
            onDismiss = { showActionModal = false },
            onOpen = {
                showActionModal = false
                onClick()
            }
        )
    }
}

/**
 * Styled 2:3 glass/gradient fallback cover rendered when a media item has no poster URL
 * or when image loading fails.
 */
@Composable
private fun PosterPlaceholderCover(
    title: String,
    isSeries: Boolean,
    tint: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = 0.20f),
                        MediaPosterBg,
                        Surface1
                    )
                )
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isSeries) Icons.Default.Tv else Icons.Default.Movie,
                contentDescription = null,
                tint = tint.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                color = TextSecondary.copy(alpha = 0.85f),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 10.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
