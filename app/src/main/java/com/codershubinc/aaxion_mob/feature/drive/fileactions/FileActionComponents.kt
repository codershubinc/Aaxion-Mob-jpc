package com.codershubinc.aaxion_mob.feature.drive.fileactions

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildImageViewUrl
import com.codershubinc.aaxion_mob.core.fileclassifier.FileVisualStyle
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.components.FileVisualIcon
import com.codershubinc.aaxion_mob.ui.theme.*

internal object FileActionSpacing {
    val HorizontalPadding = 14.dp
    val VerticalPadding = 11.dp
    val CardGap = 10.dp
    val ActionCircleSize = 38.dp
    val ActionIconSize = 18.dp
    val DividerIndent = 56.dp
    val PosterWidth = 46.dp
    val PosterHeight = 64.dp
}

/**
 * Neutral slate/silver-indigo tint for utility and metadata action icons.
 */
val ActionNeutralIconTint = TextSlateLight

/**
 * Primary warm amber/gold accent reserved for primary playback CTA and IMDb rating badge.
 */
val ActionPrimaryAmber = AccentAmber

/**
 * Inset glass card container matching the OMDB SYNOPSIS card styling.
 */
@Composable
fun ActionSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(CornerRadiusMedium)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(GlassSurfaceTint)
            .border(1.dp, GlassHairline, cardShape),
        content = content
    )
}

/**
 * Subtle internal divider between action rows inside an [ActionSectionCard].
 */
@Composable
fun ActionCardDivider(startIndent: Dp = 56.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.75.dp)
            .background(GlassDividerSubtle)
    )
}

@Composable
fun ModalActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    isMonospace: Boolean = false,
    isPrimaryHighlight: Boolean = false,
    onClick: () -> Unit,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (isPrimaryHighlight) accentColor.copy(alpha = 0.16f)
                    else GlassTonalFill
                )
                .border(
                    width = 1.dp,
                    color = if (isPrimaryHighlight) accentColor.copy(alpha = 0.35f) else GlassTonalBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (isMonospace) TextSecondary else TextTertiary,
                fontSize = if (isMonospace) 10.5.sp else 11.sp,
                fontFamily = if (isMonospace) JetBrainsMono else ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
    }
}

@Composable
fun ModalCompactPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = AccentPrimary,
    isPrimary: Boolean = false
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(if (isPrimary) accentColor.copy(alpha = 0.20f) else GlassTonalFill)
            .border(
                width = 1.dp,
                color = if (isPrimary) accentColor.copy(alpha = 0.50f) else GlassTonalBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary) accentColor else TextSecondary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = if (isPrimary) accentColor else TextPrimary,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun ModalSubmenuChoiceItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 28.dp, end = 14.dp, top = 9.dp, bottom = 9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(CornerRadiusSmall))
                .background(if (isSelected) accentColor.copy(alpha = 0.16f) else Surface1)
                .border(0.8.dp, if (isSelected) accentColor.copy(alpha = 0.6f) else GlassHairline, RoundedCornerShape(CornerRadiusSmall)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) accentColor else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isSelected) TextPrimary else TextSecondary,
                fontSize = 12.5.sp,
                fontFamily = ModernSans,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = TextTertiary,
                fontSize = 10.5.sp,
                fontFamily = ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isSelected) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f))
                    .border(1.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun FileModalHeader(
    file: FileItem,
    baseUrl: String,
    token: String,
    cachedOmdb: OmdbMediaItem?,
    parsedMedia: ParsedMediaInfo?,
    resolvedDirType: DirectoryMediaType,
    currentExplicitType: DirectoryMediaType,
    fileStyle: FileVisualStyle
) {
    val context = LocalContext.current
    val isEligibleForPoster = when {
        file.isVideo -> true
        file.isDir -> {
            currentExplicitType == DirectoryMediaType.NONE &&
            resolvedDirType == DirectoryMediaType.SERIES &&
            parsedMedia != null && parsedMedia.isSeries
        }
        else -> false
    }

    val hasPoster = isEligibleForPoster && cachedOmdb != null && cachedOmdb.hasPoster
    val seasonBadge = parsedMedia?.seasonEpisodeBadge

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            // Visual Preview: Poster / Thumbnail / Visual Icon
            if (hasPoster) {
                val posterSource = remember(cachedOmdb?.posterUrl) {
                    PosterCacheManager.getInstance(context).resolvePosterSource(cachedOmdb?.posterUrl)
                }
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .height(64.dp)
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(Surface2)
                        .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusChip)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(posterSource)
                            .crossfade(true)
                            .size(200)
                            .build(),
                        contentDescription = cachedOmdb!!.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    if (!seasonBadge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(CornerRadiusBar))
                                .background(Color.Black.copy(alpha = 0.88f))
                                .border(0.5.dp, AccentViolet.copy(alpha = 0.75f), RoundedCornerShape(CornerRadiusBar))
                                .padding(horizontal = 3.dp, vertical = 0.5.dp)
                        ) {
                            Text(
                                text = seasonBadge,
                                color = AccentViolet,
                                fontSize = 7.5.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (file.isImage) {
                val imageUrl = remember(baseUrl, file.rawPath, token) {
                    file.buildImageViewUrl(baseUrl, token)
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(Surface2)
                        .border(0.8.dp, GlassHairline, RoundedCornerShape(CornerRadiusPill)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .crossfade(true)
                            .size(160)
                            .build(),
                        contentDescription = file.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            } else if (file.isDir && resolvedDirType != DirectoryMediaType.NONE) {
                val isMovie = resolvedDirType == DirectoryMediaType.MOVIES
                val badgeColor = if (isMovie) AccentAmber else AccentViolet
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(badgeColor.copy(alpha = 0.15f))
                        .border(0.8.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusPill)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(fileStyle.containerBrush)
                        .border(0.8.dp, fileStyle.tint.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusPill)),
                    contentAlignment = Alignment.Center
                ) {
                    FileVisualIcon(
                        fileStyle = fileStyle,
                        iconSize = 24.dp
                    )

                    if (!seasonBadge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(CornerRadiusBar))
                                .background(Color.Black.copy(alpha = 0.88f))
                                .border(0.5.dp, AccentViolet.copy(alpha = 0.6f), RoundedCornerShape(CornerRadiusBar))
                                .padding(horizontal = 3.dp, vertical = 0.5.dp)
                        ) {
                            Text(
                                text = seasonBadge,
                                color = AccentViolet,
                                fontSize = 7.5.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                val headerTitle = if (hasPoster) {
                    parsedMedia?.getFormattedTitle(cachedOmdb?.title) ?: cachedOmdb!!.title
                } else {
                    file.displayName(36)
                }
                Text(
                    text = headerTitle,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val subtitleText = when {
                        file.isDir && parsedMedia?.seasonNumber != null ->
                            "Season ${parsedMedia.seasonNumber} • Directory"
                        file.isDir -> "Directory"
                        parsedMedia != null && parsedMedia.seasonBadgeLong != null ->
                            "${parsedMedia.seasonBadgeLong} • ${IntentUtils.formatFileSize(file.size)}"
                        cachedOmdb != null && cachedOmdb.year.isNotBlank() ->
                            "${cachedOmdb.year} • ${IntentUtils.formatFileSize(file.size)}"
                        else -> IntentUtils.formatFileSize(file.size)
                    }
                    Text(
                        text = subtitleText,
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans
                    )
                    if (file.isDir && resolvedDirType != DirectoryMediaType.NONE) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val isMovie = resolvedDirType == DirectoryMediaType.MOVIES
                        val badgeColor = if (isMovie) AccentAmber else AccentViolet
                        Text(
                            text = if (isMovie) "• MOVIES" else "• TV SERIES",
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (file.isVideo || file.isAudio) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• " + (if (file.isVideo) "VIDEO" else "AUDIO"),
                            color = if (file.isVideo) AccentAmber else AccentEmerald,
                            fontSize = 10.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Server IMDb Synopsis & Curated Details
        if (hasPoster && (cachedOmdb.plot.isNotBlank() || cachedOmdb.rating.isNotBlank() || cachedOmdb.director.isNotBlank())) {
            val activeAccent = LocalAccentColor.current
            InsetGlassDivider(startIndent = FileActionSpacing.HorizontalPadding)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FileActionSpacing.HorizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "IMDb SYNOPSIS",
                            color = activeAccent,
                            fontSize = 10.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        if (cachedOmdb.isCustom) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusBadge))
                                    .background(AccentEmerald.copy(alpha = 0.16f))
                                    .border(0.6.dp, AccentEmerald.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusBadge))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "CUSTOM",
                                    color = AccentEmerald,
                                    fontSize = 8.5.sp,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (cachedOmdb.rating.isNotBlank() && cachedOmdb.rating != "N/A") {
                        Text(
                            text = "★ ${cachedOmdb.rating}/10 IMDb",
                            color = ImdbGold,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (cachedOmdb.plot.isNotBlank() && cachedOmdb.plot != "N/A") {
                    Text(
                        text = cachedOmdb.plot,
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        lineHeight = 15.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val metaParts = listOfNotNull(
                    cachedOmdb.rated.takeIf { it.isNotBlank() && it != "N/A" },
                    cachedOmdb.runtime.takeIf { it.isNotBlank() && it != "N/A" },
                    cachedOmdb.genre.takeIf { it.isNotBlank() && it != "N/A" }
                )
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        color = TextTertiary,
                        fontSize = 10.5.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (cachedOmdb.director.isNotBlank() && cachedOmdb.director != "N/A") {
                    Text(
                        text = "Director: ${cachedOmdb.director}",
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
