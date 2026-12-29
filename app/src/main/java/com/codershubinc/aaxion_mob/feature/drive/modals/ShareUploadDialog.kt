package com.codershubinc.aaxion_mob.feature.drive.modals

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.core.upload.UploadManager
import com.codershubinc.aaxion_mob.core.upload.UploadTask
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGroupedGlassCard
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusCompact
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusMedium
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.GlassSurfaceTint
import com.codershubinc.aaxion_mob.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.StreamerGreen
import com.codershubinc.aaxion_mob.ui.theme.StreamerOrange
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

private object ShareUploadSpacing {
    val ModalMaxWidth = 440.dp
    val OuterPadding = 20.dp
    val ContentPadding = 18.dp
    val SectionGap = 12.dp
    val BadgeSize = 28.dp
    val BadgeIcon = 15.dp
    val CloseSize = 28.dp
    val ListMaxHeight = 170.dp
}

/**
 * Obsidian Flagship modal for uploading files shared from other apps to Aaxion server.
 */
@Composable
fun ShareUploadDialog(
    sharedUris: List<Uri>,
    serverUri: String,
    token: String,
    initialTargetDir: String = "/",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    var targetDir by remember { mutableStateOf(initialTargetDir.ifBlank { "/" }) }
    val uploadManager = remember { UploadManager.getInstance(context) }
    val isLocal = remember(serverUri) { uploadManager.isLocalServerUri(serverUri) }

    val fileItems = remember(sharedUris) {
        sharedUris.map { uri ->
            var name = uri.lastPathSegment ?: "file"
            var size = 0L
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx != -1) cursor.getString(nameIdx)?.let { name = it }
                        if (sizeIdx != -1) size = cursor.getLong(sizeIdx)
                    }
                }
            } catch (_: Exception) {}
            Pair(name, size)
        }
    }

    val dialogShape = RoundedCornerShape(CornerRadiusModal)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        SyncDialogWindow(clearDimBehind = true)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ScrimDark)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(ShareUploadSpacing.OuterPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = ShareUploadSpacing.ModalMaxWidth)
                    .fillMaxWidth()
                    .clip(dialogShape)
                    .background(SurfaceModalOled)
                    .border(1.dp, GlassBrushes.modalTopLitBorder(), dialogShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(ShareUploadSpacing.ContentPadding),
                verticalArrangement = Arrangement.spacedBy(ShareUploadSpacing.SectionGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val badgeShape = RoundedCornerShape(CornerRadiusSmall)
                    Box(
                        modifier = Modifier
                            .size(ShareUploadSpacing.BadgeSize)
                            .clip(badgeShape)
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.35f), badgeShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(ShareUploadSpacing.BadgeIcon)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Upload Shared ${if (sharedUris.size > 1) "${sharedUris.size} Files" else "File"}",
                            color = TextPrimary,
                            fontFamily = ModernSans,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val modeText = if (isLocal) "DIRECT LOCAL UPLOAD" else "TUNNEL CHUNKED UPLOAD"
                        val modeColor = if (isLocal) StreamerGreen else StreamerOrange
                        Text(
                            text = modeText,
                            color = modeColor,
                            fontFamily = JetBrainsMono,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusCompact))
                                .background(modeColor.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = ShareUploadSpacing.CloseSize,
                        iconSize = 14.dp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "DESTINATION DIRECTORY",
                        color = TextTertiary,
                        fontFamily = ModernSans,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    OutlinedTextField(
                        value = targetDir,
                        onValueChange = { targetDir = it },
                        singleLine = true,
                        placeholder = { Text("/home/user/...", color = TextTertiary, fontSize = 12.5.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = GlassHairline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = accentColor
                        ),
                        shape = RoundedCornerShape(CornerRadiusPill),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ITEMS (${sharedUris.size})",
                        color = TextTertiary,
                        fontFamily = ModernSans,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    InsetGroupedGlassCard(
                        cornerRadius = CornerRadiusMedium,
                        backgroundColor = GlassSurfaceTint
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = ShareUploadSpacing.ListMaxHeight)
                        ) {
                            itemsIndexed(fileItems) { idx, (name, size) ->
                                if (idx > 0) {
                                    InsetGlassDivider(startIndent = 12.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = name,
                                        color = TextPrimary,
                                        fontFamily = ModernSans,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = UploadTask.formatBytes(size),
                                        color = TextTertiary,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AaxionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                    AaxionButton(
                        text = "Upload Now",
                        onClick = {
                            if (serverUri.isNotBlank()) {
                                uploadManager.enqueueUploads(
                                    context = context,
                                    serverUri = serverUri,
                                    token = token,
                                    targetDir = targetDir.ifBlank { "/" },
                                    uris = sharedUris
                                )
                                AaxionToast.show(context, "Upload queued in background")
                            } else {
                                AaxionToast.show(context, "No server connected")
                            }
                            onDismiss()
                        },
                        icon = Icons.Default.CloudUpload,
                        variant = AaxionButtonVariant.PRIMARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
            }
        }
    }
}
