package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryManager
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryResult
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Expandable Watch Library tab/submenu inside FileActionModal.
 * Allows checking Watch Library status, scrobbling (Watching/Completed/Plan to Watch/On Hold),
 * and blocking/unblocking titles from being added to Watch Library ("Never add to Watch Library").
 */
@Composable
fun WatchLibrarySubmenu(
    file: FileItem,
    cachedOmdb: OmdbMediaItem?,
    parsedMedia: ParsedMediaInfo?,
    isSeriesDefault: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val parsed = remember(file.name, parsedMedia, isSeriesDefault) {
        parsedMedia ?: MediaTitleParser.parse(file.name, isSeriesHint = isSeriesDefault)
    }
    val isSeries = isSeriesDefault || parsed.isSeries || parsed.seasonNumber != null || parsed.episodeNumber != null
    val title = cachedOmdb?.title?.takeIf { it.isNotBlank() } ?: parsed.cleanTitle
    val imdbId = cachedOmdb?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
    val identifier = imdbId ?: title

    val watchLibraryConfig by WatchLibraryStore.configState.collectAsState()
    var isExpanded by remember { mutableStateOf(false) }
    val isNeverAdd = remember(watchLibraryConfig.ignoredTitles, imdbId, title) {
        WatchLibraryManager.isNeverAddToWatchLibrary(context, imdbId, title)
    }
    var wlStatus by remember(identifier) {
        mutableStateOf<WatchLibraryMediaStatus>(WatchLibraryMediaStatus.Idle)
    }
    var isScrobbling by remember { mutableStateOf(false) }

    fun refreshStatus() {
        if (!watchLibraryConfig.isConfigured) {
            wlStatus = WatchLibraryMediaStatus.Unconfigured
            return
        }
        scope.launch {
            wlStatus = WatchLibraryMediaStatus.Checking
            val res = withContext(Dispatchers.IO) {
                WatchLibraryManager.checkMediaExists(context, identifier)
            }
            wlStatus = when (res) {
                is WatchLibraryResult.Success -> {
                    if (res.data != null) WatchLibraryMediaStatus.InLibrary(res.data)
                    else WatchLibraryMediaStatus.NotInLibrary
                }
                is WatchLibraryResult.Error -> WatchLibraryMediaStatus.Error(res.message)
            }
        }
    }

    LaunchedEffect(isExpanded, isNeverAdd, identifier) {
        if (isExpanded && !isNeverAdd && wlStatus is WatchLibraryMediaStatus.Idle) {
            refreshStatus()
        }
    }

    fun scrobbleStatus(targetStatus: String) {
        if (isScrobbling) return
        if (WatchLibraryManager.getApiKey(context).isBlank()) {
            AaxionToast.warning("Watch Library API key is not configured in Settings")
            return
        }
        isScrobbling = true
        scope.launch {
            var resolvedImdb = imdbId
            if (resolvedImdb == null) {
                val fetched = withContext(Dispatchers.IO) {
                    OmdbClient.fetchMetadata(context, parsed, file.rawPath)
                }
                resolvedImdb = fetched?.imdbId?.takeIf { it.isNotBlank() && it != "NOT_FOUND" }
            }
            val finalId = resolvedImdb ?: ("tt" + Math.abs((parsed.cleanTitle + (parsed.year ?: "")).hashCode()))
            val season = parsed.seasonNumber ?: 1
            val episode = parsed.episodeNumber ?: 1
            val ratingDouble = cachedOmdb?.rating?.toDoubleOrNull()

            val res = withContext(Dispatchers.IO) {
                WatchLibraryManager.scrobble(
                    context = context,
                    imdbId = finalId,
                    type = if (isSeries) "series" else "movie",
                    title = title,
                    season = if (isSeries) season else null,
                    episode = if (isSeries) episode else null,
                    rating = ratingDouble,
                    status = targetStatus
                )
            }
            isScrobbling = false
            when (res) {
                is WatchLibraryResult.Success -> {
                    wlStatus = WatchLibraryMediaStatus.InLibrary(res.data)
                    AaxionToast.show(context, "Watch Library ($targetStatus): $title")
                }
                is WatchLibraryResult.Error -> {
                    AaxionToast.show(context, "Scrobble failed: ${res.message}")
                }
            }
        }
    }

    val headerIcon = when {
        isNeverAdd -> Icons.Default.Block
        wlStatus is WatchLibraryMediaStatus.InLibrary -> Icons.Default.BookmarkAdded
        else -> Icons.Default.BookmarkBorder
    }
    val headerAccent = when {
        isNeverAdd -> AaxionDanger
        wlStatus is WatchLibraryMediaStatus.InLibrary -> AccentEmerald
        else -> AccentPrimary
    }
    val headerSubtitle = when {
        isNeverAdd -> "Blocked • Never add to Watch Library"
        wlStatus is WatchLibraryMediaStatus.InLibrary -> {
            val st = (wlStatus as WatchLibraryMediaStatus.InLibrary).item.status
                .replace("_", " ").replaceFirstChar { it.uppercase() }.ifBlank { "Logged" }
            "In Watch Library ($st) • Tap to manage"
        }
        wlStatus is WatchLibraryMediaStatus.Checking -> "Checking Watch Library..."
        else -> "Scrobble status or block title • Tap to expand"
    }

    ModalActionItem(
        icon = headerIcon,
        title = "Watch Library",
        subtitle = headerSubtitle,
        accentColor = headerAccent,
        onClick = { isExpanded = !isExpanded },
        trailingContent = {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    )

    AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface2.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isNeverAdd) {
                // Blocked state card + Allow button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusChip))
                        .background(Surface1)
                        .border(0.8.dp, AaxionDanger.copy(alpha = 0.55f), RoundedCornerShape(CornerRadiusChip))
                        .padding(11.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = AaxionDanger,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "EXCLUDED FROM WATCH LIBRARY",
                                color = AaxionDanger,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono
                            )
                        }
                        Text(
                            text = title,
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Saved locally. This title will never be automatically or manually scrobbled.",
                            color = TextTertiary,
                            fontSize = 10.5.sp
                        )
                    }
                }

                AaxionButton(
                    text = "Allow Adding to Watch Library",
                    variant = AaxionButtonVariant.SUCCESS,
                    size = AaxionButtonSize.SM,
                    accentColor = AccentEmerald,
                    onClick = {
                        WatchLibraryManager.setNeverAddToWatchLibrary(context, imdbId, title, false)
                        AaxionToast.show(context, "Title unblocked for Watch Library")
                        refreshStatus()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Status banner
                when (val status = wlStatus) {
                    is WatchLibraryMediaStatus.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = AccentPrimary,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Checking Watch Library...",
                                color = TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                    is WatchLibraryMediaStatus.InLibrary -> {
                        val item = status.item
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AccentEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "In Library: ${item.title.ifBlank { title }} (${item.status.ifBlank { "logged" }})",
                                color = AccentEmerald,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    is WatchLibraryMediaStatus.Unconfigured -> {
                        Text(
                            text = "Watch Library server/API key not configured in Settings.",
                            color = TextTertiary,
                            fontSize = 11.sp
                        )
                    }
                    is WatchLibraryMediaStatus.Error -> {
                        Text(
                            text = status.message,
                            color = AaxionDanger,
                            fontSize = 11.sp
                        )
                    }
                    else -> {}
                }

                // Scrobble Action Grid (when configured)
                if (WatchLibraryManager.isConfigured(context)) {
                    val activeStatus = (wlStatus as? WatchLibraryMediaStatus.InLibrary)?.item?.status
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            ModalScrobblePill(
                                label = "Watching",
                                color = AccentPrimary,
                                isActive = activeStatus.equals("watching", ignoreCase = true),
                                enabled = !isScrobbling,
                                modifier = Modifier.weight(1f),
                                onClick = { scrobbleStatus("watching") }
                            )
                            ModalScrobblePill(
                                label = "Completed",
                                color = AccentEmerald,
                                isActive = activeStatus.equals("completed", ignoreCase = true),
                                enabled = !isScrobbling,
                                modifier = Modifier.weight(1f),
                                onClick = { scrobbleStatus("completed") }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModalScrobblePill(
                                label = "Plan to Watch",
                                color = AccentViolet,
                                isActive = activeStatus.equals("plan_to_watch", ignoreCase = true),
                                enabled = !isScrobbling,
                                modifier = Modifier.weight(1f),
                                onClick = { scrobbleStatus("plan_to_watch") }
                            )
                            ModalScrobblePill(
                                label = "On Hold",
                                color = AccentAmber,
                                isActive = activeStatus.equals("on_hold", ignoreCase = true),
                                enabled = !isScrobbling,
                                modifier = Modifier.weight(1f),
                                onClick = { scrobbleStatus("on_hold") }
                            )
                        }
                    }
                }

                // Block / "Never add to Watch Library" option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CornerRadiusBadgeMedium))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(0.7.dp, AaxionDanger.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusBadgeMedium))
                        .clickable {
                            WatchLibraryManager.setNeverAddToWatchLibrary(context, imdbId, title, true)
                            AaxionToast.show(context, "Title excluded from Watch Library")
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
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
                        Column {
                            Text(
                                text = "Never add to Watch Library",
                                color = TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Block this title from auto & manual scrobbling",
                                color = TextTertiary,
                                fontSize = 9.5.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusBadge))
                            .background(AaxionDanger.copy(alpha = 0.16f))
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

@Composable
private fun ModalScrobblePill(
    label: String,
    color: Color,
    isActive: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusBadgeMedium)
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(shape)
            .background(if (isActive) color.copy(alpha = 0.24f) else color.copy(alpha = 0.12f))
            .border(
                width = if (isActive) 1.dp else 0.75.dp,
                color = if (isActive) color else color.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) color else TextTertiary,
            fontSize = 11.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
