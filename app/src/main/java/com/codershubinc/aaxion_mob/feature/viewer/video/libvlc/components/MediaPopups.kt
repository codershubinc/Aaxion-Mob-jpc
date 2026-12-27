package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TimeFormatHelper
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Compact, anchored popup card displaying curated media details (poster, IMDb rating,
 * synopsis, and resolution specs) positioned directly beneath the title bar pill.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaTitlePopupContent(
    state: VlcPlayerState,
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val popupShape = RoundedCornerShape(CornerRadiusModal)
    val omdb = state.omdbItem
    val poster = state.curatedPosterUrl ?: omdb?.posterUrl?.takeIf { omdb.hasPoster && it.isNotBlank() && it != "N/A" }
    val tech = state.technicalDetails

    Box(
        modifier = modifier
            .widthIn(min = 310.dp, max = 390.dp)
            .clip(popupShape)
            .background(SurfaceModalOled)
            .border(1.dp, GlassBrushes.modalTopLitBorder(), popupShape)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header: Tinted Icon Badge + "Media Details" + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Media Details",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                AaxionIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = 28.dp,
                    iconSize = 14.dp
                )
            }

            // 2. Poster thumbnail + Title, Badges & Wrapping Technical Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (!poster.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 94.dp)
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .background(MediaPosterBg)
                            .border(1.dp, GlassHairline, RoundedCornerShape(CornerRadiusSmall))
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
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = state.title,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val hasMetaRow = !state.curatedRating.isNullOrBlank() ||
                        !omdb?.year.isNullOrBlank() ||
                        (!omdb?.runtime.isNullOrBlank() && omdb?.runtime != "N/A")
                    if (hasMetaRow) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!state.curatedRating.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CornerRadiusTiny))
                                        .background(ImdbGold.copy(alpha = 0.16f))
                                        .border(0.6.dp, ImdbGold.copy(alpha = 0.45f), RoundedCornerShape(CornerRadiusTiny))
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                ) {
                                    Text(
                                        text = state.curatedRating,
                                        color = ImdbGold,
                                        fontSize = 9.5.sp,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!omdb?.year.isNullOrBlank()) {
                                Text(
                                    text = omdb!!.year,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono
                                )
                            }

                            if (!omdb?.runtime.isNullOrBlank() && omdb!!.runtime != "N/A") {
                                Text(
                                    text = "•",
                                    color = TextTertiary,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = omdb!!.runtime,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = ModernSans
                                )
                            }
                        }
                    }

                    if (!omdb?.genre.isNullOrBlank() && omdb!!.genre != "N/A") {
                        Text(
                            text = omdb!!.genre,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val qualityBadge = tech.qualityLabel.ifBlank {
                        when {
                            state.videoWidth >= 3840 -> "4K UHD"
                            state.videoWidth >= 1920 -> "1080p FHD"
                            state.videoWidth >= 1280 -> "720p HD"
                            state.videoWidth > 0 && state.videoHeight > 0 -> "${state.videoWidth}x${state.videoHeight}"
                            else -> ""
                        }
                    }
                    val specChips = listOfNotNull(
                        qualityBadge.takeIf { it.isNotBlank() },
                        tech.videoCodec.takeIf { it.isNotBlank() },
                        tech.fpsText.takeIf { it.isNotBlank() },
                        tech.container.takeIf { it.isNotBlank() }
                    )
                    if (specChips.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            specChips.forEachIndexed { idx, chip ->
                                val isPrimary = idx == 0 && qualityBadge.isNotBlank()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CornerRadiusTiny))
                                        .background(if (isPrimary) accentColor.copy(alpha = 0.16f) else GlassTonalFill)
                                        .border(
                                            0.6.dp,
                                            if (isPrimary) accentColor.copy(alpha = 0.42f) else GlassTonalBorder,
                                            RoundedCornerShape(CornerRadiusTiny)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = chip,
                                        color = if (isPrimary) accentColor else TextSlateLight,
                                        fontSize = 9.5.sp,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Synopsis / Plot inside Obsidian InsetGroupedGlassCard
            if (!omdb?.plot.isNullOrBlank() && omdb!!.plot != "N/A") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "SYNOPSIS",
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMono,
                        letterSpacing = 0.9.sp,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    InsetGroupedGlassCard(
                        cornerRadius = CornerRadiusMedium,
                        backgroundColor = GlassSurfaceTint
                    ) {
                        Text(
                            text = omdb!!.plot,
                            color = TextSlateLight,
                            fontSize = 11.5.sp,
                            fontFamily = ModernSans,
                            lineHeight = 16.5.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // 4. Stream & File Specs inside Obsidian InsetGroupedGlassCard
            val videoDetail = listOfNotNull(
                tech.resolutionText.takeIf { it.isNotBlank() },
                tech.videoCodec.takeIf { it.isNotBlank() },
                tech.fpsText.takeIf { it.isNotBlank() }
            ).joinToString(" · ").ifBlank { "—" }

            val bitrateValue = listOfNotNull(
                tech.avgBitrateText.takeIf { it.isNotBlank() }?.let { "Avg $it" },
                tech.videoBitrateText.takeIf { it.isNotBlank() }?.let { "Video $it" }
            ).joinToString(" · ").ifBlank { "—" }

            val sizeAndFormat = listOfNotNull(
                tech.fileSizeText.takeIf { it.isNotBlank() },
                tech.container.takeIf { it.isNotBlank() }
            ).joinToString(" · ").ifBlank { "—" }

            val audioDetail = listOfNotNull(
                tech.audioCodec.takeIf { it.isNotBlank() },
                tech.audioChannelsText.takeIf { it.isNotBlank() },
                tech.audioSampleRateText.takeIf { it.isNotBlank() },
                tech.audioBitrateText.takeIf { it.isNotBlank() }
            ).joinToString(" · ").ifBlank { "—" }

            val durationText = if (state.durationMs > 0L) TimeFormatHelper.formatDuration(state.durationMs) else "—"
            val tracksSummary = "${state.audioTracks.size} Audio · ${state.subtitleTracks.size} Sub"
            val playbackSummary = buildString {
                append(durationText)
                if (state.playbackSpeed != 1.0f) {
                    append(" · ${state.playbackSpeed}x")
                }
                if (tech.droppedFrames > 0) {
                    append(" · ${tech.droppedFrames} dropped")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "STREAM & FILE SPECS",
                    color = TextTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMono,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusMedium,
                    backgroundColor = GlassSurfaceTint
                ) {
                    MediaSpecRow(label = "Video", value = videoDetail, valueColor = TextPrimary)
                    InsetGlassDivider(startIndent = 12.dp)
                    MediaSpecRow(label = "Bitrate", value = bitrateValue, valueColor = accentColor)
                    InsetGlassDivider(startIndent = 12.dp)
                    MediaSpecRow(label = "Audio", value = audioDetail)
                    InsetGlassDivider(startIndent = 12.dp)
                    MediaSpecRow(label = "Size & Format", value = sizeAndFormat)
                    InsetGlassDivider(startIndent = 12.dp)
                    MediaSpecRow(label = "Playback", value = "$playbackSummary · $tracksSummary")
                    if (tech.filename.isNotBlank()) {
                        InsetGlassDivider(startIndent = 12.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "SOURCE FILE",
                                color = TextTertiary,
                                fontSize = 9.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = tech.filename,
                                color = TextSlateLight,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaSpecRow(
    label: String,
    value: String,
    valueColor: Color = TextSlateLight
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Compact, anchored popup card displaying Watch Library status, sync progress,
 * and one-tap scrobble/update actions positioned directly beneath the Watch Library pill.
 */
@Composable
fun WatchLibraryPopupContent(
    state: VlcPlayerState,
    onScrobble: (status: String?) -> Unit,
    onToggleNeverAdd: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    val popupShape = RoundedCornerShape(CornerRadiusModal)
    val status = state.watchLibraryStatus
    val parsed = MediaTitleParser.parse(state.title)
    val headerAccent = if (state.isNeverAddToWatchLibrary) AaxionDanger else accentColor

    Box(
        modifier = modifier
            .widthIn(min = 295.dp, max = 355.dp)
            .clip(popupShape)
            .background(SurfaceModalOled)
            .border(1.dp, GlassBrushes.modalTopLitBorder(), popupShape)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header: Accented Icon Badge + "Watch Library" + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(CornerRadiusSmall))
                            .background(headerAccent.copy(alpha = 0.14f))
                            .border(0.8.dp, headerAccent.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isNeverAddToWatchLibrary) Icons.Default.Block else Icons.Default.VideoLibrary,
                            contentDescription = null,
                            tint = headerAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Watch Library",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                AaxionIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = 28.dp,
                    iconSize = 14.dp
                )
            }

            // 2. Status details card
            if (state.isNeverAddToWatchLibrary) {
                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusMedium,
                    accentHighlight = AaxionDanger,
                    backgroundColor = GlassSurfaceTint
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = AaxionDanger,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "EXCLUDED FROM WATCH LIBRARY",
                                color = AaxionDanger,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono,
                                letterSpacing = 0.6.sp
                            )
                        }

                        Text(
                            text = state.title,
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = "Saved in local preferences. This title will never be automatically or manually scrobbled.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans,
                            lineHeight = 15.5.sp
                        )
                    }
                }

                AaxionButton(
                    text = "Allow Adding to Watch Library",
                    onClick = { onToggleNeverAdd(false) },
                    variant = AaxionButtonVariant.TONAL,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor,
                    fullWidth = true
                )
            } else {
                when (status) {
                    is WatchLibraryMediaStatus.InLibrary -> {
                        val item = status.item
                        val isSeries = item.type == "series"
                        val currentSeason = parsed.seasonNumber ?: 1
                        val currentEpisode = parsed.episodeNumber ?: 1

                        InsetGroupedGlassCard(
                            cornerRadius = CornerRadiusMedium,
                            accentHighlight = AaxionSuccess,
                            backgroundColor = GlassSurfaceTint
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = AaxionSuccess,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "LOGGED IN WATCH LIBRARY",
                                        color = SuccessGreenSoft,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono,
                                        letterSpacing = 0.6.sp
                                    )
                                }

                                Text(
                                    text = item.title.ifBlank { state.title },
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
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
                                        fontSize = 11.sp,
                                        fontFamily = ModernSans
                                    )
                                    if (item.season != currentSeason || item.episode != currentEpisode) {
                                        Text(
                                            text = "Current playback: S%02dE%02d".format(currentSeason, currentEpisode),
                                            color = AccentEmerald,
                                            fontSize = 11.sp,
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                } else {
                                    val statusLabel = item.status.replace("_", " ")
                                        .trim()
                                        .replaceFirstChar { it.uppercase() }
                                        .ifBlank { "Completed" }
                                    Text(
                                        text = "Status: $statusLabel",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = ModernSans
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

                        WatchLibraryStatusActionGrid(
                            isScrobbling = state.isScrobbling,
                            activeStatus = item.status,
                            accentColor = accentColor,
                            onScrobbleStatus = { targetStatus -> onScrobble(targetStatus) }
                        )
                    }

                    is WatchLibraryMediaStatus.Checking -> {
                        InsetGroupedGlassCard(
                            cornerRadius = CornerRadiusMedium,
                            backgroundColor = GlassSurfaceTint
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = accentColor,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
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
                        InsetGroupedGlassCard(
                            cornerRadius = CornerRadiusMedium,
                            accentHighlight = AaxionDanger,
                            backgroundColor = GlassSurfaceTint
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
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
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono,
                                        letterSpacing = 0.6.sp
                                    )
                                }
                                Text(
                                    text = status.message,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = ModernSans
                                )
                            }
                        }

                        WatchLibraryStatusActionGrid(
                            isScrobbling = state.isScrobbling,
                            activeStatus = null,
                            accentColor = accentColor,
                            onScrobbleStatus = { targetStatus -> onScrobble(targetStatus) }
                        )
                    }

                    else -> {
                        val isSeries = parsed.isSeries || parsed.seasonNumber != null || parsed.episodeNumber != null
                        val currentSeason = parsed.seasonNumber ?: 1
                        val currentEpisode = parsed.episodeNumber ?: 1

                        InsetGroupedGlassCard(
                            cornerRadius = CornerRadiusMedium,
                            accentHighlight = AccentAmber,
                            backgroundColor = GlassSurfaceTint
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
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
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono,
                                        letterSpacing = 0.6.sp
                                    )
                                }

                                Text(
                                    text = state.title,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontFamily = ModernSans,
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
                                    fontSize = 11.sp,
                                    fontFamily = ModernSans
                                )

                                if (!state.isInCustomMediaDir) {
                                    Text(
                                        text = "Folder is not designated as Movies/Series. Auto-scrobble is disabled.",
                                        color = InfoBlueSoft,
                                        fontSize = 10.5.sp,
                                        fontFamily = ModernSans
                                    )
                                }
                            }
                        }

                        WatchLibraryStatusActionGrid(
                            isScrobbling = state.isScrobbling,
                            activeStatus = null,
                            accentColor = accentColor,
                            onScrobbleStatus = { targetStatus -> onScrobble(targetStatus) }
                        )
                    }
                }

                // Option: "Never add to Watch Library" (stored locally)
                InsetGroupedGlassCard(
                    cornerRadius = CornerRadiusMedium,
                    backgroundColor = GlassSurfaceTint
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleNeverAdd(true) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = AaxionDanger,
                                modifier = Modifier.size(15.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Never add to Watch Library",
                                    color = TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontFamily = ModernSans,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Save preference locally to exclude title",
                                    color = TextTertiary,
                                    fontSize = 9.5.sp,
                                    fontFamily = ModernSans
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusBadge))
                                .background(AaxionDanger.copy(alpha = 0.14f))
                                .border(0.6.dp, AaxionDanger.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusBadge))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "BLOCK",
                                color = AaxionDanger,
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
}

@Composable
private fun WatchLibraryStatusActionGrid(
    isScrobbling: Boolean,
    activeStatus: String?,
    accentColor: Color,
    onScrobbleStatus: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (isScrobbling) "SCROBBLING..." else "SCROBBLE AS",
            color = TextTertiary,
            fontSize = 9.5.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AaxionButton(
                text = "Watching",
                onClick = { onScrobbleStatus("watching") },
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                active = activeStatus.equals("watching", ignoreCase = true),
                enabled = !isScrobbling,
                accentColor = accentColor,
                fullWidth = true,
                modifier = Modifier.weight(1f)
            )
            AaxionButton(
                text = "Completed",
                onClick = { onScrobbleStatus("completed") },
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                active = activeStatus.equals("completed", ignoreCase = true),
                enabled = !isScrobbling,
                accentColor = accentColor,
                fullWidth = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AaxionButton(
                text = "Plan to Watch",
                onClick = { onScrobbleStatus("plan_to_watch") },
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                active = activeStatus.equals("plan_to_watch", ignoreCase = true),
                enabled = !isScrobbling,
                accentColor = accentColor,
                fullWidth = true,
                modifier = Modifier.weight(1f)
            )
            AaxionButton(
                text = "On Hold",
                onClick = { onScrobbleStatus("on_hold") },
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                active = activeStatus.equals("on_hold", ignoreCase = true),
                enabled = !isScrobbling,
                accentColor = accentColor,
                fullWidth = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
