package com.codershubinc.aaxion_mob.feature.music.stats

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.codershubinc.aaxion_mob.core.data.ArtistStatSummary
import com.codershubinc.aaxion_mob.core.data.LocalSongStatRow
import com.codershubinc.aaxion_mob.core.data.SourceDeviceStatSummary
import com.codershubinc.aaxion_mob.core.media.stats.LocalPlaySession
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.music.BoundedSquareThumb
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AaxionSuccess
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMicro
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
internal fun TopSongsSectionCard(
    songs: List<LocalSongStatRow>,
    accentColor: Color,
    resolveArtwork: (LocalSongStatRow) -> String?,
    onPlaySong: (LocalSongStatRow) -> Unit
) {
    StatsSectionTitle(title = "TOP TRACKS", badge = songs.size.toString(), accentColor = accentColor)
    Spacer(modifier = Modifier.height(StatsSpacing.ItemGap))

    if (songs.isEmpty()) {
        EmptyStatsPlaceholder(
            title = "No tracked songs yet",
            subtitle = "Play music in AaxionMob to build your listening rankings and time-of-day stats."
        )
        return
    }

    InsetGroupedGlassCard(accentHighlight = accentColor.copy(alpha = 0.22f)) {
        songs.forEachIndexed { idx, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlaySong(row) }
                    .padding(horizontal = StatsSpacing.RowHorizontal, vertical = StatsSpacing.RowVertical),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
            ) {
                Text(
                    text = "${idx + 1}",
                    color = if (idx < 3) accentColor else TextTertiary,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(20.dp)
                )

                BoundedSquareThumb(
                    artworkUrl = resolveArtwork(row),
                    size = StatsSpacing.ThumbSize,
                    cornerRadius = CornerRadiusSmall,
                    accentTint = accentColor,
                    fallbackIcon = Icons.Rounded.MusicNote
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = row.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = row.artists.joinToString(", ").ifBlank { row.album.ifBlank { "Aaxion Library" } },
                        color = MusicTextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${row.playCount} plays",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatStatsDuration(row.totalListenMs),
                        color = TextTertiary,
                        fontSize = 10.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono
                    )
                }
            }
            if (idx < songs.lastIndex) {
                InsetGlassDivider(startIndent = StatsSpacing.DividerThumbIndent)
            }
        }
    }
}

@Composable
internal fun TopArtistsCard(
    artists: List<ArtistStatSummary>,
    serverUri: String = "",
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedServerUri = remember(serverUri) {
        serverUri.ifBlank { ServerHandler.getServerUri() }
    }
    Column(modifier = modifier) {
        StatsSectionTitle(title = "TOP ARTISTS", badge = artists.size.toString(), accentColor = accentColor)
        Spacer(modifier = Modifier.height(StatsSpacing.ItemGap))
        InsetGroupedGlassCard {
            artists.forEachIndexed { idx, artist ->
                val artistImageUrl = remember(resolvedServerUri, artist.artist, artist.artistKey, artist.imageUrl) {
                    AaxionUrlBuilder.buildArtistImageUrl(
                        baseUrl = resolvedServerUri,
                        artistName = artist.artist,
                        artistKey = artist.artistKey,
                        imageUrl = artist.imageUrl
                    ).takeIf { it.isNotBlank() }
                }
                var imageFailed by remember(artistImageUrl) { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StatsSpacing.RowHorizontal, vertical = StatsSpacing.RowVertical),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Surface2)
                            .border(StatsSpacing.BadgeBorder, MusicCardBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artistImageUrl != null && !imageFailed) {
                            val req = remember(artistImageUrl) {
                                MusicArtworkCache.buildImageRequest(
                                    context = context,
                                    artworkUrl = artistImageUrl,
                                    sizePx = 128,
                                    allowHardware = true
                                )
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = artist.artist,
                                contentScale = ContentScale.Crop,
                                onError = { imageFailed = true },
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = if (idx < 3) accentColor else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.artist,
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${artist.trackCount} track(s) • ${artist.playCount} plays",
                            color = TextTertiary,
                            fontSize = 11.sp,
                            fontFamily = ModernSans
                        )
                    }
                    Text(
                        text = formatStatsDuration(artist.totalListenMs),
                        color = MusicTextSecondary,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (idx < artists.lastIndex) {
                    InsetGlassDivider(startIndent = StatsSpacing.DividerArtistIndent)
                }
            }
        }
    }
}

@Composable
internal fun SourceBreakdownCard(
    sources: List<SourceDeviceStatSummary>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        StatsSectionTitle(title = "SOURCE BREAKDOWN", badge = sources.size.toString(), accentColor = AccentEmerald)
        Spacer(modifier = Modifier.height(StatsSpacing.ItemGap))
        InsetGroupedGlassCard {
            val maxListen = (sources.maxOfOrNull { it.totalListenMs } ?: 1L).coerceAtLeast(1L)
            sources.forEachIndexed { idx, src ->
                val ratio = (src.totalListenMs.toFloat() / maxListen.toFloat()).coerceIn(0.06f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StatsSpacing.RowHorizontal, vertical = StatsSpacing.RowVertical),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatSourceAppName(src.sourceApp),
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${src.playCount} plays • ${formatStatsDuration(src.totalListenMs)}",
                            color = MusicTextSecondary,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontFamily = JetBrainsMono
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(CornerRadiusMicro))
                            .background(Surface2)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(CornerRadiusMicro))
                                .background(Brush.horizontalGradient(listOf(accentColor, AccentEmerald)))
                        )
                    }
                }
                if (idx < sources.lastIndex) {
                    InsetGlassDivider(startIndent = StatsSpacing.RowHorizontal)
                }
            }
        }
    }
}

@Composable
internal fun RecentSessionsCard(
    sessions: List<LocalPlaySession>,
    accentColor: Color
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visibleSessions = if (showAll) sessions else sessions.take(5)

    StatsSectionTitle(
        title = "RECENT SESSIONS",
        badge = sessions.size.toString(),
        accentColor = accentColor,
        trailing = if (sessions.size > 5) {
            {
                AaxionButton(
                    text = if (showAll) "Show Less" else "Show All (${sessions.size})",
                    trailingIcon = if (showAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    onClick = { showAll = !showAll },
                    variant = AaxionButtonVariant.GHOST,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor
                )
            }
        } else null
    )
    Spacer(modifier = Modifier.height(StatsSpacing.ItemGap))

    if (sessions.isEmpty()) {
        EmptyStatsPlaceholder(
            title = "No recent listening sessions",
            subtitle = "Elapsed active playback is logged locally and stays safe across restarts and normal sign-outs."
        )
        return
    }

    InsetGroupedGlassCard(
        modifier = Modifier.animateContentSize(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    ) {
        visibleSessions.forEachIndexed { idx, s ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StatsSpacing.RowHorizontal, vertical = StatsSpacing.RowVertical),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                        .background(if (s.countedPlay) accentColor.copy(alpha = 0.16f) else Surface2),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (s.countedPlay) Icons.Rounded.MusicNote else Icons.Rounded.History,
                        contentDescription = null,
                        tint = if (s.countedPlay) accentColor else TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.title,
                        color = TextPrimary,
                        fontSize = 12.5.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val artistsStr = s.artists.joinToString(", ").ifBlank { formatSourceAppName(s.sourceApp) }
                    Text(
                        text = "${formatSessionClock(s.startedAtMs)} • $artistsStr",
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = formatStatsDuration(s.listenedMs),
                        color = if (s.countedPlay) TextPrimary else MusicTextMuted,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            !s.dirty -> "Synced"
                            s.countedPlay -> "Counted • Queued"
                            else -> "Partial • Queued"
                        },
                        color = if (!s.dirty) AaxionSuccess else TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = ModernSans
                    )
                }
            }
            if (idx < visibleSessions.lastIndex) {
                InsetGlassDivider(startIndent = StatsSpacing.DividerSessionIndent)
            }
        }
    }
}
