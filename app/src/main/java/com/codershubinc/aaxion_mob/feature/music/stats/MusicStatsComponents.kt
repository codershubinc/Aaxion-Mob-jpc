package com.codershubinc.aaxion_mob.feature.music.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.LocalDailyStatRow
import com.codershubinc.aaxion_mob.core.data.MusicStatsOverview
import com.codershubinc.aaxion_mob.core.media.stats.MusicStatsSummaryResponse
import com.codershubinc.aaxion_mob.core.media.stats.NowPlayingStateDto
import com.codershubinc.aaxion_mob.core.media.stats.ServerSyncSupportState
import com.codershubinc.aaxion_mob.core.media.stats.StatsSyncUiStatus
import com.codershubinc.aaxion_mob.ui.designsystem.GlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.AaxionSuccess
import com.codershubinc.aaxion_mob.ui.theme.AaxionWarning
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusBar
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCardCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusChip
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_mob.ui.theme.MusicSpotlightDark
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal object StatsSpacing {
    val SectionGap = 12.dp
    val CardGap = 10.dp
    val ItemGap = 8.dp
    val CompactGap = 6.dp
    val MicroGap = 4.dp
    val CardPadding = 14.dp
    val RowHorizontal = 14.dp
    val RowVertical = 10.dp
    val KpiHorizontal = 13.dp
    val KpiVertical = 12.dp
    val ListBottomPadding = 140.dp
    val TopBarPaddingTop = 8.dp
    val TopBarPaddingBottom = 6.dp
    val HeaderButtonSize = 36.dp
    val ChartHeight = 96.dp
    val ChartBarGap = 5.dp
    val ChipHeight = 32.dp
    val ChipPaddingHorizontal = 12.dp
    val ThumbSize = 42.dp
    val BadgeBorder = 1.dp
    val DividerThumbIndent = 84.dp
    val DividerSessionIndent = 54.dp
    val DividerArtistIndent = 56.dp
    val SheetHorizontal = 18.dp
    val SheetBottom = 26.dp
}

internal enum class StatsTimeRange(val label: String) {
    TODAY("Today"),
    WEEK("7 Days"),
    ALL("All Time")
}

internal enum class StatsDeviceScope(val label: String) {
    LOCAL("This Device"),
    ALL_DEVICES("All Devices")
}

@Composable
internal fun LiveNowPlayingBanner(
    nowPlaying: NowPlayingStateDto,
    accentColor: Color
) {
    GlassCard(
        cornerRadius = CornerRadiusCardCompact,
        accentHighlight = AccentEmerald.copy(alpha = 0.45f),
        isHighlighted = true,
        contentPadding = PaddingValues(horizontal = StatsSpacing.RowHorizontal, vertical = StatsSpacing.ItemGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(AccentEmerald.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                val artistLabel = nowPlaying.artists.joinToString(", ")
                val deviceLabel = nowPlaying.deviceName.ifBlank { nowPlaying.platform.ifBlank { "Remote" } }
                Text(
                    text = if (artistLabel.isNotBlank()) "LIVE • $deviceLabel • $artistLabel" else "LIVE • $deviceLabel",
                    color = AccentEmerald,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = nowPlaying.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatStatsDuration(nowPlaying.positionMs),
                color = accentColor,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
internal fun StatsTopBar(
    syncStatus: StatsSyncUiStatus,
    pendingDirtyCount: Int,
    accentColor: Color,
    isCompactLayout: Boolean,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenBackups: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = StatsSpacing.TopBarPaddingTop,
                bottom = StatsSpacing.TopBarPaddingBottom
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap),
            modifier = Modifier.weight(1f)
        ) {
            GlassPillIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Music Library",
                tint = TextPrimary,
                accentHighlight = accentColor
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Listening Stats",
                    color = TextPrimary,
                    fontSize = if (isCompactLayout) 20.sp else 23.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SyncStatusLine(
                    syncStatus = syncStatus,
                    pendingDirtyCount = pendingDirtyCount
                )
            }
        }

        Spacer(modifier = Modifier.width(StatsSpacing.ItemGap))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CompactGap)
        ) {
            AaxionIconButton(
                icon = Icons.Rounded.Backup,
                contentDescription = "Backup & Restore Stats",
                onClick = onOpenBackups,
                variant = AaxionButtonVariant.SECONDARY,
                size = StatsSpacing.HeaderButtonSize,
                accentColor = accentColor,
                tintOverride = TextPrimary
            )

            if (isCompactLayout) {
                AaxionIconButton(
                    icon = Icons.Rounded.Sync,
                    contentDescription = "Sync Stats",
                    onClick = onSyncNow,
                    variant = AaxionButtonVariant.TONAL,
                    size = StatsSpacing.HeaderButtonSize,
                    isLoading = syncStatus.isSyncing,
                    enabled = !syncStatus.isSyncing,
                    accentColor = accentColor,
                    tintOverride = accentColor
                )
            } else {
                AaxionButton(
                    text = if (syncStatus.isSyncing) "Syncing" else "Sync",
                    icon = Icons.Rounded.Sync,
                    onClick = onSyncNow,
                    variant = AaxionButtonVariant.TONAL,
                    size = AaxionButtonSize.SM,
                    isLoading = syncStatus.isSyncing,
                    enabled = !syncStatus.isSyncing,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun SyncStatusLine(
    syncStatus: StatsSyncUiStatus,
    pendingDirtyCount: Int
) {
    val (label, tint, icon) = when {
        syncStatus.wsConnected -> Triple("Live WS Sync Active", AaxionSuccess, Icons.Rounded.CloudDone)
        syncStatus.serverSyncState == ServerSyncSupportState.SUPPORTED -> Triple(
            "Server Sync Ready",
            AaxionSuccess,
            Icons.Rounded.CloudDone
        )
        syncStatus.serverSyncState == ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE -> Triple(
            "Local Tracking • Server Pending",
            AaxionWarning,
            Icons.Rounded.CloudQueue
        )
        syncStatus.serverSyncState == ServerSyncSupportState.OFFLINE -> Triple(
            "Offline • Saved Locally",
            MusicTextMuted,
            Icons.Rounded.CloudOff
        )
        else -> Triple("Local-First Tracking", MusicTextMuted, Icons.Rounded.CloudQueue)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        val suffix = if (pendingDirtyCount > 0) " • $pendingDirtyCount queued" else ""
        Text(
            text = "$label$suffix",
            color = MusicTextMuted,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun StatsFilterRow(
    selectedRange: StatsTimeRange,
    selectedScope: StatsDeviceScope,
    hasServerSummary: Boolean,
    accentColor: Color,
    onSelectRange: (StatsTimeRange) -> Unit,
    onSelectScope: (StatsDeviceScope) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(StatsSpacing.ItemGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatsTimeRange.entries.forEach { range ->
            StatsFilterChip(
                label = range.label,
                selected = range == selectedRange,
                accentColor = accentColor,
                onClick = { onSelectRange(range) }
            )
        }

        if (hasServerSummary) {
            Box(
                modifier = Modifier
                    .width(StatsSpacing.BadgeBorder)
                    .height(18.dp)
                    .background(MusicCardBorder)
            )
            StatsDeviceScope.entries.forEach { scope ->
                StatsFilterChip(
                    label = scope.label,
                    selected = scope == selectedScope,
                    accentColor = AccentEmerald,
                    onClick = { onSelectScope(scope) }
                )
            }
        }
    }
}

@Composable
private fun StatsFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusChip)
    Box(
        modifier = Modifier
            .height(StatsSpacing.ChipHeight)
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.20f) else MusicSpotlightDark)
            .border(
                width = StatsSpacing.BadgeBorder,
                color = if (selected) accentColor.copy(alpha = 0.65f) else MusicCardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = StatsSpacing.ChipPaddingHorizontal),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accentColor else MusicTextSecondary,
            fontSize = 12.sp,
            fontFamily = ModernSans,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
internal fun StatsKpiSection(
    range: StatsTimeRange,
    scope: StatsDeviceScope,
    localOverview: MusicStatsOverview,
    serverSummary: MusicStatsSummaryResponse?,
    accentColor: Color,
    isCompactLayout: Boolean
) {
    val useServer = scope == StatsDeviceScope.ALL_DEVICES && serverSummary != null
    val todayListenDisplay = if (useServer) {
        serverSummary!!.today?.totalListenMs ?: localOverview.todayListenMs
    } else {
        localOverview.todayListenMs
    }
    val todayPlaysDisplay = if (useServer) {
        serverSummary!!.today?.playCount ?: localOverview.todayPlayCount
    } else {
        localOverview.todayPlayCount
    }
    val allTimeListenDisplay = if (useServer) serverSummary!!.totalListenMs else localOverview.totalListenMs
    val allTimePlayDisplay = if (useServer) serverSummary!!.totalPlayCount else localOverview.totalPlayCount
    val allTimeUniqueSongs = if (useServer) serverSummary!!.uniqueSongsCount else localOverview.uniqueSongsCount
    val streakDisplay = if (useServer) serverSummary!!.currentStreakDays else localOverview.streakDays

    val listenMs: Long
    val playCount: Long
    val listenSubtitle: String
    val playSubtitle: String
    val streakTitle: String
    val streakValue: String
    val streakSubtitle: String
    val tracksTitle: String
    val uniqueSongs: Int
    val tracksSubtitle: String

    when (range) {
        StatsTimeRange.TODAY -> {
            listenMs = todayListenDisplay
            playCount = todayPlaysDisplay
            listenSubtitle = "${formatStatsDuration(allTimeListenDisplay)} all time"
            playSubtitle = "$allTimePlayDisplay total logged"
            streakTitle = "Active Streak"
            streakValue = "${streakDisplay}d"
            streakSubtitle = if (todayPlaysDisplay > 0L || todayListenDisplay > 0L) {
                "Active today"
            } else {
                "No plays today"
            }
            tracksTitle = "Tracks (Today)"
            uniqueSongs = localOverview.todayUniqueSongsCount
            tracksSubtitle = "$allTimeUniqueSongs all time"
        }
        StatsTimeRange.WEEK -> {
            val weekCutoff = LocalDate.now().minusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE)
            val weekRows = if (useServer && serverSummary!!.recentDaily.isNotEmpty()) {
                serverSummary.recentDaily.filter { it.dateLocal >= weekCutoff }
            } else {
                emptyList()
            }
            listenMs = if (weekRows.isNotEmpty()) weekRows.sumOf { it.totalListenMs } else localOverview.weekListenMs
            playCount = if (weekRows.isNotEmpty()) weekRows.sumOf { it.playCount } else localOverview.weekPlayCount
            val weekActiveDays = if (weekRows.isNotEmpty()) {
                weekRows.count { it.playCount > 0L || it.totalListenMs > 0L }
            } else {
                localOverview.weekActiveDaysCount
            }
            listenSubtitle = "${formatStatsDuration(todayListenDisplay)} today"
            playSubtitle = "$todayPlaysDisplay plays today"
            streakTitle = "7D Active"
            streakValue = "$weekActiveDays/7d"
            streakSubtitle = "${streakDisplay}d current streak"
            tracksTitle = "Tracks (7D)"
            uniqueSongs = localOverview.weekUniqueSongsCount
            tracksSubtitle = "$allTimeUniqueSongs all time"
        }
        StatsTimeRange.ALL -> {
            listenMs = allTimeListenDisplay
            playCount = allTimePlayDisplay
            listenSubtitle = "${formatStatsDuration(todayListenDisplay)} today"
            playSubtitle = "$todayPlaysDisplay plays today"
            streakTitle = "Active Streak"
            streakValue = "${streakDisplay}d"
            streakSubtitle = if (useServer && serverSummary!!.longestStreakDays > 0) {
                "Best ${serverSummary.longestStreakDays}d • ${serverSummary.activeDaysCount} days"
            } else {
                "${localOverview.activeDaysCount} active days"
            }
            tracksTitle = "Unique Tracks"
            uniqueSongs = allTimeUniqueSongs
            tracksSubtitle = if (localOverview.pendingDirtyCount > 0) {
                "${localOverview.pendingDirtyCount} queued"
            } else {
                "All sessions saved"
            }
        }
    }

    val cards = listOf(
        StatsKpiData(
            title = "Listen (${range.label})",
            value = formatStatsDuration(listenMs),
            subtitle = listenSubtitle,
            accent = accentColor,
            icon = Icons.Rounded.MusicNote
        ),
        StatsKpiData(
            title = "Plays (${range.label})",
            value = playCount.toString(),
            subtitle = playSubtitle,
            accent = AccentEmerald,
            icon = Icons.Rounded.PlayArrow
        ),
        StatsKpiData(
            title = streakTitle,
            value = streakValue,
            subtitle = streakSubtitle,
            accent = AccentAmber,
            icon = Icons.Rounded.LocalFireDepartment
        ),
        StatsKpiData(
            title = tracksTitle,
            value = uniqueSongs.toString(),
            subtitle = tracksSubtitle,
            accent = accentColor,
            icon = Icons.Rounded.Devices
        )
    )

    if (isCompactLayout) {
        Column(verticalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
            ) {
                StatsKpiCard(cards[0], modifier = Modifier.weight(1f))
                StatsKpiCard(cards[1], modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
            ) {
                StatsKpiCard(cards[2], modifier = Modifier.weight(1f))
                StatsKpiCard(cards[3], modifier = Modifier.weight(1f))
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
        ) {
            cards.forEach { card -> StatsKpiCard(card, modifier = Modifier.weight(1f)) }
        }
    }
}

private data class StatsKpiData(
    val title: String,
    val value: String,
    val subtitle: String,
    val accent: Color,
    val icon: ImageVector
)

@Composable
private fun StatsKpiCard(
    data: StatsKpiData,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = CornerRadiusCardCompact,
        accentHighlight = data.accent.copy(alpha = 0.35f),
        contentPadding = PaddingValues(horizontal = StatsSpacing.KpiHorizontal, vertical = StatsSpacing.KpiVertical)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = data.title,
                    color = MusicTextMuted,
                    fontSize = 11.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = data.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = data.value,
                color = TextPrimary,
                fontSize = 20.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = data.subtitle,
                color = TextTertiary,
                fontSize = 10.5.sp,
                fontFamily = ModernSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DailyActivityChartCard(
    days: List<LocalDailyStatRow>,
    accentColor: Color
) {
    var selectedIdx by remember(days) { mutableStateOf(days.lastIndex.coerceAtLeast(0)) }
    val maxMs = remember(days) { (days.maxOfOrNull { it.totalListenMs } ?: 0L).coerceAtLeast(1L) }
    val selectedDay = days.getOrNull(selectedIdx)

    GlassCard(
        cornerRadius = CornerRadiusCard,
        accentHighlight = accentColor.copy(alpha = 0.28f),
        contentPadding = PaddingValues(StatsSpacing.CardPadding)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(StatsSpacing.CardGap)
        ) {
            Column {
                Text(
                    text = "14-DAY LISTENING ACTIVITY",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                if (selectedDay != null) {
                    Text(
                        text = "${formatShortDateLabel(selectedDay.dateLocal)} • ${formatStatsDuration(selectedDay.totalListenMs)} • ${selectedDay.playCount} plays",
                        color = accentColor,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(StatsSpacing.ChartHeight),
                horizontalArrangement = Arrangement.spacedBy(StatsSpacing.ChartBarGap),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { index, day ->
                    val frac = if (day.totalListenMs > 0L) {
                        (day.totalListenMs.toFloat() / maxMs.toFloat()).coerceIn(0.10f, 1f)
                    } else {
                        0.06f
                    }
                    val isSelected = index == selectedIdx
                    val hasActivity = day.totalListenMs > 0L
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(CornerRadiusBar))
                            .clickable { selectedIdx = index },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac)
                                .clip(RoundedCornerShape(CornerRadiusBar))
                                .background(
                                    when {
                                        isSelected -> accentColor
                                        hasActivity -> accentColor.copy(alpha = 0.45f)
                                        else -> Surface2
                                    }
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = StatsSpacing.BadgeBorder,
                                            color = TextPrimary.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(CornerRadiusBar)
                                        )
                                    } else Modifier
                                )
                        )
                    }
                }
            }

            if (days.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatShortDateLabel(days.first().dateLocal),
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono
                    )
                    Text(
                        text = formatShortDateLabel(days[days.size / 2].dateLocal),
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono
                    )
                    Text(
                        text = "Today",
                        color = TextTertiary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono
                    )
                }
            }
        }
    }
}

@Composable
internal fun StatsSectionTitle(
    title: String,
    badge: String,
    accentColor: Color,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StatsSpacing.ItemGap)
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 12.5.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(CornerRadiusCompact))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(StatsSpacing.BadgeBorder, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusCompact))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    color = accentColor,
                    fontSize = 10.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun EmptyStatsPlaceholder(
    title: String,
    subtitle: String
) {
    GlassCard(
        cornerRadius = CornerRadiusCardCompact,
        contentPadding = PaddingValues(horizontal = StatsSpacing.CardPadding, vertical = StatsSpacing.CardPadding)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(StatsSpacing.MicroGap)
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 13.5.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = MusicTextMuted,
                fontSize = 12.sp,
                fontFamily = ModernSans
            )
        }
    }
}

internal fun formatStatsDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    if (totalSec < 60L) return "${totalSec}s"
    val totalMin = totalSec / 60L
    val hours = totalMin / 60L
    val remMin = totalMin % 60L
    return if (hours > 0L) "${hours}h ${remMin}m" else "${totalMin}m"
}

private fun formatShortDateLabel(isoDate: String): String {
    return runCatching {
        val parsed = LocalDate.parse(isoDate, DateTimeFormatter.ISO_LOCAL_DATE)
        "${parsed.monthValue}/${parsed.dayOfMonth}"
    }.getOrElse { isoDate }
}

internal fun formatSessionClock(utcMs: Long): String {
    if (utcMs <= 0L) return "--:--"
    return runCatching {
        val zdt = Instant.ofEpochMilli(utcMs).atZone(ZoneId.systemDefault())
        zdt.format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
    }.getOrElse { "--:--" }
}

internal fun formatSourceAppName(sourceApp: String): String = when (sourceApp.lowercase()) {
    "aaxion_mob" -> "Aaxion Mob"
    "aaxion_desk" -> "Aaxion Desk"
    "com.apple.android.music" -> "Apple Music"
    else -> sourceApp.ifBlank { "Aaxion Mob" }
}
