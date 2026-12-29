package com.codershubinc.aaxion_mob.feature.music

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.UpdateTrackRequest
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
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.HairlineBorder
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.MusicTextMuted
import com.codershubinc.aaxion_mob.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_mob.ui.theme.Surface2
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextSlateLight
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
    val HeaderCloseSize = 28.dp
    val HeaderIconSize = 15.dp
    val SpecLabelWidth = 84.dp
}

/** Standard Obsidian Flagship dialog header (`28.dp` tinted badge + title + secondary close button). */
@Composable
internal fun ObsidianDialogHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)
    ) {
        Box(
            modifier = Modifier
                .size(MusicMenuSpacing.ThumbIconSize)
                .clip(RoundedCornerShape(CornerRadiusSmall))
                .background(accentColor.copy(alpha = 0.14f))
                .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(CornerRadiusSmall)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(MusicMenuSpacing.HeaderIconSize)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontFamily = ModernSans,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontFamily = ModernSans,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        AaxionIconButton(
            icon = Icons.Default.Close,
            contentDescription = "Close",
            onClick = onClose,
            variant = AaxionButtonVariant.SECONDARY,
            size = MusicMenuSpacing.HeaderCloseSize,
            iconSize = 14.dp
        )
    }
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
    onEditMetadata: (() -> Unit)? = null,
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
                    color = if (isOfflineCached) accentColor else TextPrimary,
                    fontFamily = ModernSans,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = if (isOfflineCached) accentColor else MusicTextSecondary,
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

        if (onEditMetadata != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Edit Metadata",
                        color = TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = MusicTextSecondary,
                        modifier = Modifier.size(MusicMenuSpacing.MenuIconSize)
                    )
                },
                onClick = {
                    onDismiss()
                    onEditMetadata()
                }
            )
        }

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
                                        color = accentColor,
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
 * Obsidian Flagship modal showing track metadata tags and spec rows grouped in [InsetGroupedGlassCard].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MusicTrackDetailsDialog(
    track: MusicTrack,
    accentColor: Color,
    isOfflineCached: Boolean = false,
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
            ObsidianDialogHeader(
                title = "Track Info",
                subtitle = track.cleanTitle,
                icon = Icons.Rounded.Info,
                accentColor = accentColor,
                onClose = onDismiss
            )

            val tags = buildList {
                add(track.codecLabel)
                add(track.formattedDuration)
                if (track.size > 0L) add(IntentUtils.formatFileSize(track.size))
                if (track.releaseYear > 0) add(track.releaseYear.toString())
                add(if (isOfflineCached) "OFFLINE CACHED" else "STREAM")
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MusicMenuSpacing.CompactGap),
                verticalArrangement = Arrangement.spacedBy(MusicMenuSpacing.CompactGap)
            ) {
                val pillShape = RoundedCornerShape(CornerRadiusPill)
                tags.forEach { badge ->
                    Text(
                        text = badge,
                        color = if (badge == "OFFLINE CACHED") accentColor else TextSlateLight,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(pillShape)
                            .background(Surface2)
                            .border(0.75.dp, GlassHairline, pillShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            val infoRows = buildList {
                add("Artist" to track.displayArtist)
                add("Album" to track.album.ifBlank { "Single" })
                add("Path" to track.filePath)
                if (track.ytUri.isNotBlank()) add("Source URL" to track.ytUri)
            }

            InsetGroupedGlassCard(
                cornerRadius = CornerRadiusMedium,
                backgroundColor = GlassSurfaceTint
            ) {
                infoRows.forEachIndexed { idx, (label, value) ->
                    if (idx > 0) {
                        InsetGlassDivider(startIndent = MusicMenuSpacing.RowHorizontal)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = MusicMenuSpacing.RowHorizontal,
                                vertical = MusicMenuSpacing.RowVertical
                            ),
                        horizontalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = label,
                            color = TextSecondary,
                            fontFamily = ModernSans,
                            fontSize = 11.5.sp,
                            modifier = Modifier.width(MusicMenuSpacing.SpecLabelWidth)
                        )
                        Text(
                            text = value,
                            color = TextPrimary,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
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

/**
 * Obsidian Flagship modal matching AaxionDesk for editing track title, artist, album, and year.
 */
@Composable
internal fun EditTrackMetadataDialog(
    track: MusicTrack,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (UpdateTrackRequest) -> Unit
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var yearText by remember(track.id) {
        mutableStateOf(if (track.releaseYear > 0) track.releaseYear.toString() else "")
    }
    val fieldShape = RoundedCornerShape(CornerRadiusPill)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        unfocusedBorderColor = HairlineBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = accentColor
    )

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
        },
        confirmButton = {
            AaxionButton(
                text = "Save",
                onClick = {
                    onSave(
                        UpdateTrackRequest(
                            id = track.id,
                            title = title.trim(),
                            artist = artist.trim(),
                            album = album.trim(),
                            releaseYear = yearText.toIntOrNull() ?: track.releaseYear
                        )
                    )
                },
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                enabled = title.trim().isNotEmpty(),
                accentColor = accentColor
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)) {
            ObsidianDialogHeader(
                title = "Edit Metadata",
                subtitle = track.cleanTitle,
                icon = Icons.Default.Edit,
                accentColor = accentColor,
                onClose = onDismiss
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title", fontFamily = ModernSans, fontSize = 11.5.sp) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text("Artist", fontFamily = ModernSans, fontSize = 11.5.sp) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text("Album", fontFamily = ModernSans, fontSize = 11.5.sp) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = yearText,
                onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                label = { Text("Release Year", fontFamily = ModernSans, fontSize = 11.5.sp) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun RenamePlaylistDialog(
    playlist: MusicPlaylist,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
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
        },
        confirmButton = {
            AaxionButton(
                text = "Rename",
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                variant = AaxionButtonVariant.PRIMARY,
                size = AaxionButtonSize.SM,
                enabled = name.trim().isNotEmpty(),
                accentColor = accentColor
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MusicMenuSpacing.ItemGap)) {
            ObsidianDialogHeader(
                title = "Rename Playlist",
                subtitle = "${playlist.items.size} track(s)",
                icon = Icons.Rounded.LibraryMusic,
                accentColor = accentColor,
                onClose = onDismiss
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                shape = fieldShape,
                placeholder = { Text("Playlist name", color = TextTertiary, fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = accentColor
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
