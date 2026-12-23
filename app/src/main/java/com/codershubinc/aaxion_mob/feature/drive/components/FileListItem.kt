package com.codershubinc.aaxion_mob.feature.drive.components

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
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
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.core.network.buildThumbUrl
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.drive.modals.FileActionModal
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.designsystem.components.resolveFileStyle
import com.codershubinc.aaxion_mob.ui.theme.*

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FileListItem(
    file: FileItem,
    baseUrl: String,
    token: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    dirTypesMap: Map<String, com.codershubinc.aaxion_mob.core.media.DirectoryMediaType>? = null,
    omdbMap: Map<String, com.codershubinc.aaxion_mob.core.data.OmdbMediaItem>? = null
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val haptic = LocalHapticFeedback.current
    var showActionModal by remember { mutableStateOf(false) }

    val isVideo = file.isVideo
    val isAudio = file.isAudio
    val isImage = file.isImage

    val streamUrl = remember(baseUrl, file.rawPath, token) {
        file.buildStreamUrl(baseUrl, token)
    }
    val thumbUrl = remember(baseUrl, file.rawPath, token) {
        file.buildThumbUrl(baseUrl, token)
    }

    val imageRequest = remember(thumbUrl) {
        coil.request.ImageRequest.Builder(context)
            .data(thumbUrl)
            .crossfade(true)
            .size(96)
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

    val cardBg = if (isSelected) accentColor.copy(alpha = 0.16f) else AaxionSurfaceVariant
    val cardBorder = if (isSelected) accentColor.copy(alpha = 0.65f) else if (isVideo) StreamerOrange.copy(alpha = 0.25f) else AaxionBorder

    AaxionCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = cardBg,
        borderColor = cardBorder,
        onClick = onClick,
        onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (onLongClick != null) {
                onLongClick()
            } else {
                showActionModal = true
            }
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) accentColor else Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, if (isSelected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.4f), CircleShape),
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
            // Icon or Poster Thumbnail
            if (hasOmdbPoster) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(60.dp)
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                        .background(MusicSplitTrayBg)
                        .border(0.75.dp, GlassHairline, RoundedCornerShape(CornerRadiusSmall)),
                    contentAlignment = Alignment.Center
                ) {
                    val posterSource = remember(omdbItem?.posterUrl) {
                        com.codershubinc.aaxion_mob.core.data.PosterCacheManager.getInstance(context)
                            .resolvePosterSource(omdbItem?.posterUrl)
                    }
                    AsyncImage(
                        model = coil.request.ImageRequest.Builder(context)
                            .data(posterSource)
                            .crossfade(true)
                            .size(160)
                            .build(),
                        contentDescription = omdbItem!!.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    if (seasonBadge != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(CornerRadiusBar))
                                .background(Color.Black.copy(alpha = 0.88f))
                                .border(0.5.dp, StreamerPurple.copy(alpha = 0.75f), RoundedCornerShape(CornerRadiusBar))
                                .padding(horizontal = 3.dp, vertical = 0.5.dp)
                        ) {
                            Text(
                                text = seasonBadge,
                                color = BadgePurpleText,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                        .background(fileStyle.containerBrush),
                    contentAlignment = Alignment.Center
                ) {
                    if (isImage) {
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        FileVisualIcon(
                            fileStyle = fileStyle,
                            iconSize = 22.dp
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
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(14.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(badgeColor)
                                .border(1.dp, Color.Black, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(8.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                val displayTitle = if (hasOmdbPoster) {
                    parsedMedia?.getFormattedTitle(omdbItem?.title) ?: omdbItem!!.title
                } else {
                    file.displayName(40)
                }
                Text(
                    text = displayTitle,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasOmdbPoster && omdbItem!!.rating.isNotBlank() && omdbItem.rating != "N/A") {
                        Text(
                            text = "★ ${omdbItem.rating}",
                            color = ImdbGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }

                    if (seasonBadge != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(StreamerPurple.copy(alpha = 0.16f))
                                .border(0.5.dp, StreamerPurple.copy(alpha = 0.5f), RoundedCornerShape(CornerRadiusTiny))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = seasonBadge,
                                color = StreamerPurple,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = "•", color = TextTertiary, fontSize = 10.sp)
                        Spacer(modifier = Modifier.width(5.dp))
                    }

                    if (hasOmdbPoster && omdbItem!!.year.isNotBlank()) {
                        Text(
                            text = omdbItem.year,
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = "•", color = TextTertiary, fontSize = 10.sp)
                        Spacer(modifier = Modifier.width(5.dp))
                    }

                    if (file.isDir) {
                        Text(text = "Directory", color = TextTertiary, fontSize = 11.sp)
                        if (designatedType != com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.NONE) {
                            Spacer(modifier = Modifier.width(6.dp))
                            val isMovie = designatedType == com.codershubinc.aaxion_mob.core.media.DirectoryMediaType.MOVIES
                            val badgeColor = if (isMovie) StreamerOrange else StreamerPurple
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusTiny))
                                    .background(badgeColor.copy(alpha = 0.16f))
                                    .border(0.5.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(CornerRadiusTiny))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (isMovie) "MOVIES" else "SERIES",
                                    color = badgeColor,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp
                                )
                            }
                        }
                    } else {
                        Text(text = IntentUtils.formatFileSize(file.size), color = TextTertiary, fontSize = 11.sp)
                    }

                    if (isVideo) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• VIDEO",
                            color = StreamerOrange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else if (isAudio) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• AUDIO",
                            color = StreamerGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isSelectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isAudio) {
                        AaxionIconButton(
                            icon = Icons.Default.PlayArrow,
                            contentDescription = "Play in Floating Island",
                            variant = AaxionButtonVariant.GHOST,
                            size = 32.dp,
                            iconSize = 18.dp,
                            accentColor = accentColor,
                            tintOverride = accentColor,
                            onClick = {
                                MusicPlayerHandler.getInstance(context).playAudioFile(
                                    file,
                                    streamUrl,
                                    token = token,
                                    baseUrl = baseUrl
                                )
                            }
                        )
                    } else if (isVideo) {
                        AaxionIconButton(
                            icon = Icons.Default.PlayArrow,
                            contentDescription = "Play in VLC",
                            variant = AaxionButtonVariant.GHOST,
                            size = 32.dp,
                            iconSize = 18.dp,
                            accentColor = accentColor,
                            tintOverride = accentColor,
                            onClick = onClick
                        )
                    }

                    AaxionIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "Options for ${file.name}",
                        variant = AaxionButtonVariant.GHOST,
                        size = 32.dp,
                        iconSize = 17.dp,
                        accentColor = accentColor,
                        tintOverride = TextTertiary,
                        onClick = { showActionModal = true }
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

