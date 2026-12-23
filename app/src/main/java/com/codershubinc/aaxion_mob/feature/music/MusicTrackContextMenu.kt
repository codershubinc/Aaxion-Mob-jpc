package com.codershubinc.aaxion_mob.feature.music

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlaylist
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_mob.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

private object MusicMenuSpacing {
    val HeaderHorizontal = 14.dp
    val HeaderVertical = 8.dp
    val ItemGap = 8.dp
    val SectionGap = 12.dp
    val CompactGap = 6.dp
    val DividerVertical = 2.dp
    val MenuIconSize = 18.dp
    val ListMaxHeight = 200.dp
    val RowHorizontal = 12.dp
    val RowVertical = 10.dp
    val PillHorizontal = 10.dp
    val PillVertical = 7.dp
    val ThumbIconSize = 28.dp
}

/**
 * Context popup menu displayed on long press of a Music Library track card.
 * Reuses [GlassContextMenu] + [GlassMenuDivider] and matches active [accentColor].
 */
@Composable
internal fun MusicTrackOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isOfflineCached: Boolean,
    isDownloading: Boolean,
    accentColor: Color,
    onPlayOrTogglePause: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleOffline: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadFile: () -> Unit,
    onShowDetails: () -> Unit
) {
    GlassContextMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        accentHighlight = accentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MusicMenuSpacing.HeaderHorizontal,
                    vertical = MusicMenuSpacing.HeaderVertical
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.cleanTitle,
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.displayArtist} • ${track.formattedDuration}",
                color = MusicTextMuted,
                fontFamily = JetBrainsMono,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        GlassMenuDivider(modifier = Modifier.padding(vertical = MusicMenuSpacing.DividerVertical))

        DropdownMenuItem(
            text = {
                Text(
                    text = when {
                        isCurrentTrack && isPlaying -> "Pause"
                        isCurrentTrack -> "Resume"
                        else -> "Play Now"
                    },
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isCurrentTrack && isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onPlayOrTogglePause()
            }
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = "Play Next in Queue",
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onPlayNext()
            }
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = "Add to Queue",
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = MusicTextSecondary,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onAddToQueue()
            }
        )

        GlassMenuDivider(modifier = Modifier.padding(vertical = MusicMenuSpacing.DividerVertical))

        DropdownMenuItem(
            text = {
                Text(
                    text = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                    color = if (isFavorite) accentColor else TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) accentColor else MusicTextSecondary,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onToggleFavorite()
            }
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = when {
                        isDownloading -> "Downloading Offline..."
                        isOfflineCached -> "Remove Offline Copy"
                        else -> "Save Offline"
                    },
                    color = if (isOfflineCached) AccentEmerald else TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = if (isOfflineCached) AccentEmerald else MusicTextSecondary,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onToggleOffline()
            }
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = "Add to Playlist...",
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = null,
                    tint = MusicTextSecondary,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onAddToPlaylist()
            }
        )

        GlassMenuDivider(modifier = Modifier.padding(vertical = MusicMenuSpacing.DividerVertical))

        DropdownMenuItem(
            text = {
                Text(
                    text = "Download File",
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    tint = MusicTextSecondary,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onDownloadFile()
            }
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = "Track Info",
                    color = TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MusicTextSecondary,
                    modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                )
            },
            onClick = {
                onDismiss()
                onShowDetails()
            }
        )
    }
}

/**
 * Dialog allowing adding a single [MusicTrack] to an existing playlist or creating a new playlist.
 */
@Composable
internal fun AddTrackToPlaylistDialog(
    track: MusicTrack,
    playlists: List<MusicPlaylist>,
    accentColor: Color,
    onDismiss: () -> Unit,
    onAddToExisting: (MusicPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit
) {
    var newPlaylistName by remember { mutableStateOf("") }
    val fieldShape = RoundedCornerShape(CornerRadiusPill)

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor,
        dismissButton = {
            AaxionButton(
                text = "Cancel",
                onClick = onDismiss,
                variant = AaxionButtonVariant.SECONDARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)) {
            Text(
                text = "Add to Playlist",
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${track.cleanTitle} • ${track.displayArtist}",
                color = TextSecondary,
                fontFamily = ModernSans,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (playlists.isNotEmpty()) {
                InsetGroupedGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = MusicMenuSpacing.ListMaxHeight)
                            .verticalScroll(rememberScrollState())
                    ) {
                        playlists.forEachIndexed { idx, playlist ->
                            val alreadyPresent = playlist.items.any { it.rawPath == track.filePath }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !alreadyPresent) { onAddToExisting(playlist) }
                                    .padding(
                                        horizontal = MusicMenuSpacing.RowHorizontal,
                                        vertical = MusicMenuSpacing.RowVertical
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(MusicMenuSpacing.ThumbIconSize)
                                        .clip(RoundedCornerShape(CornerRadiusSmall))
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        color = if (alreadyPresent) TextTertiary else TextPrimary,
                                        fontFamily = ModernSans,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${playlist.items.size} tracks",
                                        color = TextTertiary,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.5.sp
                                    )
                                }
                                if (alreadyPresent) {
                                    Text(
                                        text = "Added",
                                        color = AccentEmerald,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (idx < playlists.lastIndex) {
                                InsetGlassDivider(startIndent = MusicMenuSpacing.RowHorizontal)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(MusicMenuSpacing.CompactGap / 2))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)
            ) {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("New playlist name", fontSize = 12.sp, color = TextTertiary) },
                    singleLine = true,
                    shape = fieldShape,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = ModernSans),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = accentColor
                    ),
                    modifier = Modifier.weight(1f)
                )
                AaxionButton(
                    text = "Create",
                    icon = Icons.Default.Add,
                    onClick = { onCreatePlaylist(newPlaylistName) },
                    variant = AaxionButtonVariant.PRIMARY,
                    size = AaxionButtonSize.SM,
                    enabled = newPlaylistName.trim().isNotEmpty(),
                    accentColor = accentColor
                )
            }
        }
    }
}

/**
 * Compact glass modal showing detailed metadata and copyable identifiers for a [MusicTrack].
 */
@Composable
internal fun MusicTrackDetailsDialog(
    track: MusicTrack,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    fun copyText(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        AaxionToast.show(context, "Copied $label")
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        accentHighlight = accentColor,
        confirmButton = {
            AaxionButton(
                text = "Done",
                onClick = onDismiss,
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                accentColor = accentColor
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)) {
            Text(
                text = "Track Info",
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            val infoRows = buildList {
                add("TITLE" to track.cleanTitle)
                add("ARTIST" to track.displayArtist)
                if (track.album.isNotBlank()) add("ALBUM" to track.album)
                add("DURATION" to track.formattedDuration)
                add("CODEC • SIZE" to "${track.codecLabel} • ${IntentUtils.formatFileSize(track.size)}")
                if (track.releaseYear > 0) add("YEAR" to track.releaseYear.toString())
                add("FILE PATH" to track.filePath)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CornerRadiusPill))
                    .background(Surface2.copy(alpha = 0.65f))
                    .padding(horizontal = MusicMenuSpacing.PillHorizontal, vertical = MusicMenuSpacing.PillVertical),
                verticalArrangement = Arrangement.spacedBy(MusicMenuSpacing.CompactGap)
            ) {
                infoRows.forEach { (label, value) ->
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = label,
                            color = TextTertiary,
                            fontFamily = ModernSans,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                        Text(
                            text = value,
                            color = TextPrimary,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)
            ) {
                AaxionButton(
                    text = "Copy Title",
                    icon = Icons.Default.ContentCopy,
                    onClick = { copyText("track title", "${track.cleanTitle} - ${track.displayArtist}") },
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                )
                if (track.ytUri.isNotBlank()) {
                    AaxionButton(
                        text = "Copy YT Link",
                        icon = Icons.Default.ContentCopy,
                        onClick = { copyText("YouTube link", track.ytUri) },
                        variant = AaxionButtonVariant.TONAL,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
