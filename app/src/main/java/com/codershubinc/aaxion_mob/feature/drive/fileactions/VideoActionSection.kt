package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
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
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.theme.*
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    val vlcManager = remember(context) { VlcPlayerManager.getInstance(context) }
    val videoProgress = remember(file.rawPath) { vlcManager.getProgress(file.rawPath) }
    val hasResume = videoProgress != null && videoProgress.positionMs >= 5000L

    val vlcTitle = parsedMedia?.getFormattedTitle(cachedOmdb?.title)
        ?: cachedOmdb?.title
        ?: file.displayName(40)
    val vlcPoster = cachedOmdb?.posterUrl

    var isFetchingOmdb by remember { mutableStateOf(false) }

    // 1. Primary In-App VLC Playback
    InsetGlassDivider(startIndent = 14.dp)
    if (hasResume) {
        ModalActionItem(
            icon = Icons.Default.PlayArrow,
            title = "Resume Video (${videoProgress.formattedPosition})",
            subtitle = "Continue watching in in-app VLC player",
            accentColor = StreamerOrange,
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
                ModalCompactPillButton(
                    text = "Restart",
                    icon = Icons.Default.Replay,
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
            subtitle = "Full-screen in-app player with gestures & track selection",
            accentColor = StreamerOrange,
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

    // 2. Alternate Players Row: Floating Island vs External VLC
    InsetGlassDivider(startIndent = 56.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModalCompactPillButton(
            text = "Floating Island",
            icon = Icons.Default.Tv,
            accentColor = AccentPrimary,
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

        ModalCompactPillButton(
            text = "External VLC / App",
            icon = Icons.AutoMirrored.Filled.Launch,
            accentColor = TextSecondary,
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

    // 3. Metadata & Diagnostics Group
    InsetGlassDivider(startIndent = 56.dp)
    ModalActionItem(
        icon = Icons.Default.Info,
        title = "Video Stats & Media Info",
        subtitle = "Inspect resolution, bitrate, and playback metrics",
        accentColor = AccentAmber,
        onClick = {
            onDismiss()
            vlcManager.inspectVideo(file, streamUrl, token = token)
        }
    )

    InsetGlassDivider(startIndent = 56.dp)
    val isSeries = resolvedDirType == DirectoryMediaType.SERIES || parsedMedia?.isSeries == true
    ModalActionItem(
        icon = Icons.Default.Sync,
        title = if (cachedOmdb != null) "Refresh OMDB Metadata" else "Fetch OMDB Metadata",
        subtitle = if (isFetchingOmdb) "Querying OMDB API..." else if (cachedOmdb != null) "Refetch poster, IMDb rating & synopsis" else "Query OMDB using clean title & year",
        accentColor = AccentAmber,
        onClick = {
            if (!isFetchingOmdb) {
                isFetchingOmdb = true
                scope.launch {
                    val res = OmdbClient.fetchMovieMetadata(
                        context = context,
                        fileName = file.name,
                        rawPath = file.rawPath,
                        isSeries = isSeries,
                        forceRefresh = true
                    )
                    isFetchingOmdb = false
                    onOmdbUpdated(res)
                    if (res != null) {
                        AaxionToast.show(context, "OMDB: ${res.title} (${res.year})")
                    } else {
                        AaxionToast.show(context, "No OMDB match found")
                    }
                }
            }
        }
    )
}
