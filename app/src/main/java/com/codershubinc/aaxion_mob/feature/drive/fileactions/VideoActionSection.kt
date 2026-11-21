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

    // 1. Primary Playback Row
    InsetGlassDivider(startIndent = 14.dp)
    if (hasResume) {
        ModalActionItem(
            icon = Icons.Default.PlayArrow,
            title = "Resume in VLC (${videoProgress.formattedPosition})",
            subtitle = "Continue watching from saved position",
            accentColor = AccentAmber,
            onClick = {
                onDismiss()
                vlcManager.launchVlc(
                    context = context,
                    file = file,
                    streamUrl = streamUrl,
                    resume = true,
                    token = token,
                    customTitle = vlcTitle,
                    posterUrl = vlcPoster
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
                            posterUrl = vlcPoster
                        )
                    }
                )
            }
        )
    } else {
        ModalActionItem(
            icon = Icons.Default.PlayArrow,
            title = "Play in VLC",
            subtitle = "Stream with hardware acceleration & progress sync",
            accentColor = AccentAmber,
            onClick = {
                onDismiss()
                vlcManager.launchVlc(
                    context = context,
                    file = file,
                    streamUrl = streamUrl,
                    resume = false,
                    token = token,
                    customTitle = vlcTitle,
                    posterUrl = vlcPoster
                )
            }
        )
    }

    // 2. Alternate Players Row: Compact 2-Button Row (Internal Island Player vs System Chooser)
    InsetGlassDivider(startIndent = 56.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModalCompactPillButton(
            text = "Internal Player",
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
            text = "External App",
            icon = Icons.AutoMirrored.Filled.Launch,
            accentColor = TextSecondary,
            modifier = Modifier.weight(1f),
            onClick = {
                onDismiss()
                IntentUtils.launchStreamIntent(
                    context = context,
                    streamUrl = streamUrl,
                    isVideo = true,
                    title = vlcTitle,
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
