package com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryMediaStatus
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.AspectRatio
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.VlcPlayerState
import com.codershubinc.aaxion_mob.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_mob.ui.theme.*

/**
 * Top control bar displaying video metadata, quick aspect ratio switcher,
 * audio/subtitle track toggles, and speed control.
 */
@Composable
fun VideoTopBar(
    state: VlcPlayerState,
    onBackClick: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenTracksClick: () -> Unit = {},
    onOpenSpeedClick: () -> Unit,
    onOpenEpisodesClick: () -> Unit = {},
    onTitleClick: () -> Unit = {},
    onScrobbleClick: (status: String?) -> Unit = {},
    onToggleNeverAdd: (Boolean) -> Unit = {},
    onPopupActiveChanged: (Boolean) -> Unit = {},
    onSelectAudio: (Int) -> Unit = {},
    onSelectSubtitle: (Int) -> Unit = {},
    onAdjustAudioDelay: (Long) -> Unit = {},
    onAdjustSubtitleDelay: (Long) -> Unit = {},
    onEnterPip: (() -> Unit)? = null,
    accentColor: Color = LocalAccentColor.current,
    modifier: Modifier = Modifier
) {
    var showTitlePopup by remember { mutableStateOf(false) }
    var showWlPopup by remember { mutableStateOf(false) }
    var showTracksPopup by remember { mutableStateOf(false) }

    LaunchedEffect(showTitlePopup, showWlPopup, showTracksPopup) {
        onPopupActiveChanged(showTitlePopup || showWlPopup || showTracksPopup)
    }

    LaunchedEffect(state.areControlsVisible) {
        if (!state.areControlsVisible && !showTitlePopup && !showWlPopup && !showTracksPopup) {
            showTitlePopup = false
            showWlPopup = false
            showTracksPopup = false
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.85f),
                        Color.Black.copy(alpha = 0.40f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Back button + Title & Resolution
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                GlassPillIconButton(
                    onClick = onBackClick,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close player",
                    size = 38.dp,
                    iconSize = 18.dp,
                    tint = Color.White
                )

                Spacer(modifier = Modifier.width(10.dp))

                var titlePillHeightPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .onSizeChanged { titlePillHeightPx = it.height }
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Black.copy(alpha = 0.52f)
                                )
                            )
                        )
                        .border(
                            0.5.dp,
                            GlassBrushes.specularBorder(Color.White.copy(alpha = 0.15f)),
                            RoundedCornerShape(CornerRadiusPill)
                        )
                        .clickable {
                            showTitlePopup = !showTitlePopup
                            showWlPopup = false
                            onTitleClick()
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Column {
                        Text(
                            text = state.title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // IMDb Rating Badge (e.g. ★ 8.3)
                            if (!state.curatedRating.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CornerRadiusTiny))
                                        .background(ImdbGold.copy(alpha = 0.20f))
                                        .border(0.5.dp, ImdbGold.copy(alpha = 0.55f), RoundedCornerShape(CornerRadiusTiny))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = state.curatedRating!!,
                                        color = ImdbGold,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Curated Subtitle (Season / Year / Runtime)
                            if (!state.curatedSubtitle.isNullOrBlank()) {
                                Text(
                                    text = state.curatedSubtitle!!,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Engine Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(CornerRadiusTiny))
                                    .background(accentColor.copy(alpha = 0.18f))
                                    .border(0.5.dp, GlassBrushes.specularBorder(accentColor), RoundedCornerShape(CornerRadiusTiny))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "LIBVLC",
                                    color = accentColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (state.videoWidth > 0 && state.videoHeight > 0) {
                                val resLabel = when {
                                    state.videoWidth >= 3840 -> "4K UHD"
                                    state.videoWidth >= 1920 -> "1080p FHD"
                                    state.videoWidth >= 1280 -> "720p HD"
                                    else -> "${state.videoWidth}x${state.videoHeight}"
                                }
                                Text(
                                    text = resLabel,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        }
                    }

                    // Anchored Title Popup directly below Title Pill with comfortable spacing
                    if (showTitlePopup) {
                        val spacingPx = with(LocalDensity.current) { 10.dp.roundToPx() }
                        Popup(
                            alignment = Alignment.TopStart,
                            offset = IntOffset(x = 0, y = titlePillHeightPx + spacingPx),
                            onDismissRequest = { showTitlePopup = false },
                            properties = PopupProperties(
                                focusable = true,
                                dismissOnClickOutside = true,
                                dismissOnBackPress = true
                            )
                        ) {
                            MediaTitlePopupContent(
                                state = state,
                                onDismiss = { showTitlePopup = false },
                                accentColor = accentColor
                            )
                        }
                    }
                }

                // Watch Library Pill with Anchored Popup directly below it (styled identically to Title Pill)
                if (state.watchLibraryStatus !is WatchLibraryMediaStatus.Unconfigured) {
                    Spacer(modifier = Modifier.width(8.dp))
                    var wlPillHeightPx by remember { mutableIntStateOf(0) }
                    Box(modifier = Modifier.onSizeChanged { wlPillHeightPx = it.height }) {
                        WatchLibraryStatusPill(
                            state = state,
                            onClick = {
                                showWlPopup = !showWlPopup
                                showTitlePopup = false
                            },
                            accentColor = accentColor
                        )

                        // Anchored Watch Library Popup directly below WL Pill with comfortable spacing
                        if (showWlPopup) {
                            val spacingPx = with(LocalDensity.current) { 10.dp.roundToPx() }
                            Popup(
                                alignment = Alignment.TopStart,
                                offset = IntOffset(x = 0, y = wlPillHeightPx + spacingPx),
                                onDismissRequest = { showWlPopup = false },
                                properties = PopupProperties(
                                    focusable = true,
                                    dismissOnClickOutside = true,
                                    dismissOnBackPress = true
                                )
                            ) {
                                WatchLibraryPopupContent(
                                    state = state,
                                    onScrobble = { status ->
                                        onScrobbleClick(status)
                                    },
                                    onToggleNeverAdd = onToggleNeverAdd,
                                    onDismiss = { showWlPopup = false },
                                    accentColor = accentColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: Control actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Episodes List Button
                GlassPillIconButton(
                    onClick = onOpenEpisodesClick,
                    icon = Icons.Default.VideoLibrary,
                    contentDescription = "Episode list (${state.episodes.size})",
                    size = 36.dp,
                    iconSize = 18.dp,
                    tint = if (state.episodes.isNotEmpty()) accentColor else Color.White,
                    accentHighlight = if (state.episodes.isNotEmpty()) accentColor else null
                )

                // Picture-in-Picture Button
                if (onEnterPip != null) {
                    GlassPillIconButton(
                        onClick = onEnterPip,
                        icon = Icons.Default.PictureInPictureAlt,
                        contentDescription = "Picture-in-Picture",
                        size = 36.dp,
                        iconSize = 18.dp,
                        tint = Color.White
                    )
                }

                // Aspect Ratio Button
                GlassPillIconButton(
                    onClick = onCycleAspectRatio,
                    icon = Icons.Default.AspectRatio,
                    contentDescription = "Aspect ratio: ${state.aspectRatio.label}",
                    size = 36.dp,
                    iconSize = 18.dp,
                    tint = Color.White
                )

                // Audio & Subtitle Tracks Button with Anchored Popup
                var tracksBtnHeightPx by remember { mutableIntStateOf(0) }
                Box(modifier = Modifier.onSizeChanged { tracksBtnHeightPx = it.height }) {
                    val hasSubActive = state.selectedSubtitleTrackId != -1
                    GlassPillIconButton(
                        onClick = {
                            showTracksPopup = !showTracksPopup
                            showTitlePopup = false
                            showWlPopup = false
                            onOpenTracksClick()
                        },
                        icon = Icons.Default.Subtitles,
                        contentDescription = "Audio and subtitle tracks",
                        size = 36.dp,
                        iconSize = 18.dp,
                        tint = if (hasSubActive) accentColor else Color.White,
                        accentHighlight = if (hasSubActive) accentColor else null
                    )

                    // Anchored Audio/Subtitles Popup directly below button with comfortable spacing
                    if (showTracksPopup) {
                        val spacingPx = with(LocalDensity.current) { 10.dp.roundToPx() }
                        Popup(
                            alignment = Alignment.TopEnd,
                            offset = IntOffset(x = 0, y = tracksBtnHeightPx + spacingPx),
                            onDismissRequest = { showTracksPopup = false },
                            properties = PopupProperties(
                                focusable = true,
                                dismissOnClickOutside = true,
                                dismissOnBackPress = true
                            )
                        ) {
                            TrackSelectionPopupContent(
                                audioTracks = state.audioTracks,
                                selectedAudioId = state.selectedAudioTrackId,
                                subtitleTracks = state.subtitleTracks,
                                selectedSubtitleId = state.selectedSubtitleTrackId,
                                audioDelayUs = state.audioDelayUs,
                                subtitleDelayUs = state.subtitleDelayUs,
                                onSelectAudio = onSelectAudio,
                                onSelectSubtitle = onSelectSubtitle,
                                onAdjustAudioDelay = onAdjustAudioDelay,
                                onAdjustSubtitleDelay = onAdjustSubtitleDelay,
                                onDismiss = { showTracksPopup = false },
                                accentColor = accentColor
                            )
                        }
                    }
                }

                // Playback Speed Button Chip
                val hasSpeedOverride = Math.abs(state.playbackSpeed - 1.0f) > 0.05f
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusPill))
                        .background(if (hasSpeedOverride) accentColor.copy(alpha = 0.20f) else Surface2)
                        .border(
                            1.dp,
                            GlassBrushes.specularBorder(if (hasSpeedOverride) accentColor else null),
                            RoundedCornerShape(CornerRadiusPill)
                        )
                        .clickable(onClick = onOpenSpeedClick)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "${state.playbackSpeed}x",
                        color = if (hasSpeedOverride) accentColor else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Watch Library status badge pill positioned next to the video title div,
 * sharing the exact same frosted glass gradient, specular hairline border, and height.
 */
@Composable
private fun WatchLibraryStatusPill(
    state: VlcPlayerState,
    onClick: () -> Unit,
    accentColor: Color
) {
    val status = state.watchLibraryStatus
    if (status is WatchLibraryMediaStatus.Unconfigured) return

    val isNeverAdd = state.isNeverAddToWatchLibrary
    val isAdded = status is WatchLibraryMediaStatus.InLibrary
    val isChecking = status is WatchLibraryMediaStatus.Checking
    val isScrobbling = state.isScrobbling
    val isError = status is WatchLibraryMediaStatus.Error

    val pillShape = RoundedCornerShape(CornerRadiusPill)

    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Black.copy(alpha = 0.52f)
                    )
                )
            )
            .border(
                0.5.dp,
                GlassBrushes.specularBorder(Color.White.copy(alpha = 0.15f)),
                pillShape
            )
            .clickable(
                enabled = !isScrobbling && !isChecking,
                onClick = onClick
            )
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Column {
            when {
                isScrobbling -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = accentColor,
                            strokeWidth = 1.8.dp
                        )
                        Text(
                            text = "Scrobbling...",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Updating Watch Library",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                isNeverAdd -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Never Add to Watch Library",
                            tint = AaxionDanger,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Watch Library",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(AaxionDanger.copy(alpha = 0.20f))
                                .border(0.5.dp, AaxionDanger.copy(alpha = 0.55f), RoundedCornerShape(CornerRadiusTiny))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "NEVER ADD",
                                color = AaxionDanger,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono
                            )
                        }
                        Text(
                            text = "Excluded",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                isAdded -> {
                    val item = (status as WatchLibraryMediaStatus.InLibrary).item
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "In Watch Library",
                            tint = AaxionSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                        val titleText = if (item.type == "series") {
                            if (item.season != null && item.episode != null) {
                                "S%02dE%02d".format(item.season, item.episode)
                            } else "Watching"
                        } else "Watched"
                        Text(
                            text = titleText,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMono
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(AaxionSuccess.copy(alpha = 0.25f))
                                .border(0.5.dp, AaxionSuccess.copy(alpha = 0.6f), RoundedCornerShape(CornerRadiusTiny))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "IN LIBRARY",
                                color = SuccessGreenSoft,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono
                            )
                        }
                        Text(
                            text = "Watch Library",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                isChecking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = accentColor,
                            strokeWidth = 1.8.dp
                        )
                        Text(
                            text = "Watch Library",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Checking status...",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                isError -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Watch Library Offline",
                            tint = AaxionDanger,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Watch Library",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Offline",
                        color = AaxionDanger,
                        fontSize = 11.sp
                    )
                }
                else -> {
                    // NotInLibrary or Idle
                    val isInCustomDir = state.isInCustomMediaDir
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = "Add to Watch Library",
                            tint = if (isInCustomDir) AccentAmber else InfoBlueSoft,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "+ Watch Library",
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusTiny))
                                .background(if (isInCustomDir) AccentAmber.copy(alpha = 0.20f) else InfoBlueSoft.copy(alpha = 0.16f))
                                .border(
                                    0.5.dp,
                                    if (isInCustomDir) AccentAmber.copy(alpha = 0.55f) else InfoBlueSoft.copy(alpha = 0.55f),
                                    RoundedCornerShape(CornerRadiusTiny)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (isInCustomDir) "TO ADD" else "MANUAL",
                                color = if (isInCustomDir) AccentAmber else InfoBlueSoft,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMono
                            )
                        }
                        Text(
                            text = if (isInCustomDir) "Tap for info" else "Add manually",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
