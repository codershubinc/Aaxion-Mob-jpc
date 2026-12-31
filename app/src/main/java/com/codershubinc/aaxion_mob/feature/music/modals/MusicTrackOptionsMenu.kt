package com.codershubinc.aaxion_mob.feature.music.modals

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
