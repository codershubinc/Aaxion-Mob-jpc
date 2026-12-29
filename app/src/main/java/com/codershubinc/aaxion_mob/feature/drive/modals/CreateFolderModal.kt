package com.codershubinc.aaxion_mob.feature.drive.modals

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codershubinc.aaxion_mob.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionIconButton
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusModal
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusPill
import com.codershubinc.aaxion_mob.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_mob.ui.theme.GlassBrushes
import com.codershubinc.aaxion_mob.ui.theme.GlassHairline
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.ScrimDark
import com.codershubinc.aaxion_mob.ui.theme.SurfaceModalOled
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

private object FolderModalSpacing {
    val MaxWidth = 400.dp
    val OuterPadding = 20.dp
    val ContentPadding = 18.dp
    val Gap = 12.dp
    val BadgeSize = 28.dp
    val BadgeIcon = 15.dp
    val CloseSize = 28.dp
}

/**
 * Obsidian Flagship modal dialog for creating a new server directory.
 */
@Composable
fun CreateFolderModal(
    parentPath: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    val accentColor = LocalAccentColor.current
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
                .padding(FolderModalSpacing.OuterPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = FolderModalSpacing.MaxWidth)
                    .fillMaxWidth()
                    .clip(dialogShape)
                    .background(SurfaceModalOled)
                    .border(1.dp, GlassBrushes.modalTopLitBorder(), dialogShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(FolderModalSpacing.ContentPadding),
                verticalArrangement = Arrangement.spacedBy(FolderModalSpacing.Gap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val badgeShape = RoundedCornerShape(CornerRadiusSmall)
                    Box(
                        modifier = Modifier
                            .size(FolderModalSpacing.BadgeSize)
                            .clip(badgeShape)
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(0.8.dp, accentColor.copy(alpha = 0.35f), badgeShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(FolderModalSpacing.BadgeIcon)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New Folder",
                            color = TextPrimary,
                            fontFamily = ModernSans,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "In: $parentPath",
                            color = TextSecondary,
                            fontFamily = ModernSans,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AaxionIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = FolderModalSpacing.CloseSize,
                        iconSize = 14.dp
                    )
                }

                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text("Folder name", color = TextTertiary, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = GlassHairline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = accentColor
                    ),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        val trimmed = folderName.trim()
                        if (trimmed.isNotBlank()) onConfirm(trimmed)
                    }),
                    modifier = Modifier.fillMaxWidth()
                )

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
                        text = "Create",
                        onClick = {
                            val trimmed = folderName.trim()
                            if (trimmed.isNotBlank()) onConfirm(trimmed)
                        },
                        enabled = folderName.trim().isNotBlank(),
                        variant = AaxionButtonVariant.PRIMARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor
                    )
                }
            }
        }
    }
}
