package com.codershubinc.aaxion_mob.feature.drive.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.media.MediaPlayerManager
import com.codershubinc.aaxion_mob.core.media.MediaTitleParser
import com.codershubinc.aaxion_mob.core.media.VlcPlayerManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.network.ServerImdbResult
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerHandler
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * Spatial glass floating action menu for file items.
 */
@Composable
fun FileActionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    file: FileItem,
    baseUrl: String,
    token: String,
    modifier: Modifier = Modifier,
    onShareFile: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current

    val streamUrl = remember(baseUrl, file.rawPath, token) {
        file.buildStreamUrl(baseUrl, token)
    }
    val downloadUrl = remember(baseUrl, file.rawPath, token) {
        file.buildDownloadUrl(baseUrl, token)
    }

    GlassContextMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        accentHighlight = accentColor,
        modifier = modifier
    ) {
        if (file.isAudio) {
            DropdownMenuItem(
                text = { Text("Play in Audio Island", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    MusicPlayerHandler.getInstance(context).playAudioFile(file, streamUrl, token = token, baseUrl = baseUrl)
                }
            )

            DropdownMenuItem(
                text = { Text("Open in External Player", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    IntentUtils.launchStreamIntent(context, streamUrl, isVideo = false, title = file.name)
                }
            )

            GlassMenuDivider()
        } else if (file.isVideo) {
            val vlcManager = remember(context) { VlcPlayerManager.getInstance(context) }
            val videoProgress = remember(file.rawPath) { vlcManager.getProgress(file.rawPath) }
            val hasResume = videoProgress != null && videoProgress.positionMs >= 5000L

            val omdb = remember(file.rawPath) { OmdbMetadataCacheDb.getInstance(context).get(file.rawPath) }
            val parsedMedia = remember(file.name) { MediaTitleParser.parse(file.name) }
            val cleanTitle = remember(omdb, parsedMedia, file.name) {
                parsedMedia.getFormattedTitle(omdb?.title) ?: omdb?.title ?: file.displayName(40)
            }
            val posterUrl = omdb?.posterUrl

            if (hasResume) {
                DropdownMenuItem(
                    text = { Text("Resume Video (${videoProgress.formattedPosition})", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        onDismissRequest()
                        vlcManager.launchVlc(context, file, streamUrl, resume = true, token = token, customTitle = cleanTitle, posterUrl = posterUrl, serverUri = baseUrl)
                    }
                )

                DropdownMenuItem(
                    text = { Text("Play from Beginning", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        onDismissRequest()
                        vlcManager.launchVlc(context, file, streamUrl, resume = false, token = token, customTitle = cleanTitle, posterUrl = posterUrl, serverUri = baseUrl)
                    }
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Play Video", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        onDismissRequest()
                        vlcManager.launchVlc(context, file, streamUrl, resume = false, token = token, customTitle = cleanTitle, posterUrl = posterUrl, serverUri = baseUrl)
                    }
                )
            }

            DropdownMenuItem(
                text = { Text("Play in Picture Island", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    MediaPlayerManager.getInstance(context).play(file, streamUrl, token = token, baseUrl = baseUrl)
                }
            )

            DropdownMenuItem(
                text = { Text("Stream & Codec Info", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    vlcManager.inspectVideo(file, streamUrl, token = token)
                }
            )

            DropdownMenuItem(
                text = { Text("Refresh IMDb Cache", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    scope.launch {
                        val res = OmdbClient.fetchMovieMetadataResult(
                            context = context,
                            fileName = file.name,
                            rawPath = file.rawPath,
                            isSeries = parsedMedia.isSeries,
                            forceRefresh = true
                        )
                        val msg = when (res) {
                            is ServerImdbResult.Success -> "IMDb matched: ${res.item.title}"
                            else -> res.errorMessageOrNull ?: "IMDb match failed"
                        }
                        AaxionToast.show(context, msg)
                    }
                }
            )

            DropdownMenuItem(
                text = { Text("Open in External Player", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    IntentUtils.launchStreamIntent(context, streamUrl, isVideo = true, title = cleanTitle, posterUrl = posterUrl)
                }
            )

            GlassMenuDivider()
        }

        if (file.isDir) {
            val dirManager = remember(context) { MediaDirectoryManager.getInstance(context) }
            val currentExplicitType = remember(file.rawPath) { dirManager.getExplicitType(file.rawPath) }

            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("TV Series Folder", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (currentExplicitType == DirectoryMediaType.SERIES) {
                            Icon(Icons.Default.Check, contentDescription = "Active", tint = AccentViolet, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                leadingIcon = {
                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = AccentViolet, modifier = Modifier.size(16.dp))
                },
                onClick = {
                    onDismissRequest()
                    dirManager.setDirectoryType(file.rawPath, DirectoryMediaType.SERIES)
                    AaxionToast.show(context, "Marked as TV Series")
                }
            )

            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Movies Folder", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (currentExplicitType == DirectoryMediaType.MOVIES) {
                            Icon(Icons.Default.Check, contentDescription = "Active", tint = AccentAmber, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                leadingIcon = {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                },
                onClick = {
                    onDismissRequest()
                    dirManager.setDirectoryType(file.rawPath, DirectoryMediaType.MOVIES)
                    AaxionToast.show(context, "Marked as Movies")
                }
            )

            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Standard Folder (None)", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (currentExplicitType == DirectoryMediaType.NONE) {
                            Icon(Icons.Default.Check, contentDescription = "Active", tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                leadingIcon = {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                },
                onClick = {
                    onDismissRequest()
                    dirManager.setDirectoryType(file.rawPath, DirectoryMediaType.NONE)
                    AaxionToast.show(context, "Media designation cleared")
                }
            )

            GlassMenuDivider()
        }

        if (!file.isDir) {
            if (onShareFile != null) {
                DropdownMenuItem(
                    text = { Text("Share File (QR & Link)", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        onDismissRequest()
                        onShareFile()
                    }
                )
            }

            DropdownMenuItem(
                text = { Text("Download", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    IntentUtils.launchDownloadIntent(context, downloadUrl, fileName = file.name, token = token)
                }
            )

            GlassMenuDivider()

            DropdownMenuItem(
                text = { Text("Copy Stream URL", color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    onDismissRequest()
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("Stream URL", streamUrl)
                    clipboard.setPrimaryClip(clip)
                    AaxionToast.show(context, "Stream link copied")
                }
            )
        }
    }
}
