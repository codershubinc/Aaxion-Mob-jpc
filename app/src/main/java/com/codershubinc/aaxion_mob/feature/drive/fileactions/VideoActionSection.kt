package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.data.OmdbMediaItem
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor

@Composable
fun VideoActionSection(
    file: FileItem,
    streamUrl: String,
    token: String,
    baseUrl: String,
    cachedOmdb: OmdbMediaItem?,
    parsedMedia: ParsedMediaInfo?,
    resolvedDirType: DirectoryMediaType,
    onOmdbUpdated: (OmdbMediaItem?) -> Unit,
    onOpen: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val vlcManager = remember(context) { VlcPlayerManager.getInstance(context) }
    val videoProgress = remember(file.rawPath) { vlcManager.getProgress(file.rawPath) }
    val hasResume = videoProgress != null && videoProgress.positionMs >= 5000L

    val vlcTitle = parsedMedia?.getFormattedTitle(cachedOmdb?.title)
        ?: cachedOmdb?.title
        ?: file.displayName(40)
    val vlcPoster = cachedOmdb?.posterUrl

    // Card 1: Primary Playback & Alternate Players
    ActionSectionCard {
        if (hasResume) {
            ModalActionItem(
                icon = Icons.Default.PlayArrow,
                title = "Resume Video (${videoProgress.formattedPosition})",
                subtitle = "Continue watching in in-app VLC player",
                accentColor = accentColor,
                isPrimaryHighlight = true,
                onClick = {
                    onDismiss()
                    vlcManager.launchVlc(
                        context = context,
                        file = file,
                        streamUrl = streamUrl,
                        resume = true,
                        token = token,
                        customTitle = vlcTitle,
                        posterUrl = vlcPoster,
                        serverUri = baseUrl
                    )
                },
                trailingContent = {
                    AaxionButton(
                        text = "Restart",
                        icon = Icons.Default.Replay,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor,
                        onClick = {
                            onDismiss()
                            vlcManager.launchVlc(
                                context = context,
                                file = file,
                                streamUrl = streamUrl,
                                resume = false,
                                token = token,
                                customTitle = vlcTitle,
                                posterUrl = vlcPoster,
                                serverUri = baseUrl
                            )
                        }
                    )
                }
            )
        } else {
            ModalActionItem(
                icon = Icons.Default.PlayCircle,
                title = "Play Video",
                subtitle = "Full-screen in-app player with gestures & tracks",
                accentColor = accentColor,
                isPrimaryHighlight = true,
                onClick = {
                    onDismiss()
                    vlcManager.launchVlc(
                        context = context,
                        file = file,
                        streamUrl = streamUrl,
                        resume = false,
                        token = token,
                        customTitle = vlcTitle,
                        posterUrl = vlcPoster,
                        serverUri = baseUrl
                    )
                }
            )
        }

        ActionCardDivider(startIndent = FileActionSpacing.DividerIndent)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FileActionSpacing.HorizontalPadding, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AaxionButton(
                text = "Picture Island",
                icon = Icons.Default.Headphones,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor,
                modifier = Modifier.weight(1f),
                onClick = {
                    onDismiss()
                    MediaPlayerManager.getInstance(context).play(
                        file = file,
                        streamUrl = streamUrl,
                        token = token,
                        baseUrl = baseUrl
                    )
                }
            )

            AaxionButton(
                text = "External Player",
                icon = Icons.AutoMirrored.Filled.Launch,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor,
                modifier = Modifier.weight(1f),
                onClick = {
                    onDismiss()
                    vlcManager.launchExternalVlc(
                        context = context,
                        file = file,
                        streamUrl = streamUrl,
                        resume = hasResume,
                        token = token,
                        customTitle = vlcTitle,
                        posterUrl = vlcPoster
                    )
                }
            )
        }
    }

    // Card 2: IMDb Metadata, Watch Library & Stream Diagnostics
    ActionSectionCard {
        val isSeries = resolvedDirType == DirectoryMediaType.SERIES || parsedMedia?.isSeries == true
        ImdbMetadataSubmenu(
            file = file,
            cachedOmdb = cachedOmdb,
            parsedMedia = parsedMedia,
            isSeriesDefault = isSeries,
            onOmdbUpdated = onOmdbUpdated
        )

        ActionCardDivider(startIndent = FileActionSpacing.DividerIndent)
        WatchLibrarySubmenu(
            file = file,
            cachedOmdb = cachedOmdb,
            parsedMedia = parsedMedia,
            isSeriesDefault = isSeries
        )

        ActionCardDivider(startIndent = FileActionSpacing.DividerIndent)
        ModalActionItem(
            icon = Icons.Default.Info,
            title = "Stream & Codec Info",
            subtitle = "Inspect video resolution, audio tracks & streams",
            accentColor = ActionNeutralIconTint,
            onClick = {
                onDismiss()
                vlcManager.inspectVideo(file, streamUrl, token = token)
            }
        )
    }
}
