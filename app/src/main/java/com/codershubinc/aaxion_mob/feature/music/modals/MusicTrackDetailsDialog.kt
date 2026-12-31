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

