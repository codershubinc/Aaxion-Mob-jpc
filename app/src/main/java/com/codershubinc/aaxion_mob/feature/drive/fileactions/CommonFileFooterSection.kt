package com.codershubinc.aaxion_mob.feature.drive.fileactions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor

@Composable
fun CommonFileFooterSection(
    file: FileItem,
    streamUrl: String,
    downloadUrl: String,
    token: String,
    onDismiss: () -> Unit,
    onShareFile: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current

    fun copyToClipboard(label: String, value: String, toastMessage: String) {
        onDismiss()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        AaxionToast.show(context, toastMessage)
    }

    ActionSectionCard {
        if (!file.isDir) {
            if (onShareFile != null) {
                ModalActionItem(
                    icon = Icons.Default.QrCode2,
                    title = "Share File (QR & Link)",
                    subtitle = "Local / Tunnel route, one-time link & QR code",
                    accentColor = accent,
                    onClick = onShareFile
                )
                ActionCardDivider(startIndent = FileActionSpacing.DividerIndent)
            }

            ModalActionItem(
                icon = Icons.Default.Download,
                title = "Download File",
                subtitle = "Save a copy directly to your device",
                accentColor = ActionNeutralIconTint,
                onClick = {
                    onDismiss()
                    IntentUtils.launchDownloadIntent(
                        context = context,
                        downloadUrl = downloadUrl,
                        fileName = file.name,
                        token = token
                    )
                }
            )

            ActionCardDivider(startIndent = FileActionSpacing.DividerIndent)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FileActionSpacing.HorizontalPadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AaxionButton(
                    text = "Copy Stream URL",
                    icon = Icons.Default.Link,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accent,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        copyToClipboard("Stream URL", streamUrl, "Stream link copied to clipboard")
                    }
                )
                AaxionButton(
                    text = "Copy Path",
                    icon = Icons.Default.ContentCopy,
                    variant = AaxionButtonVariant.SECONDARY,
                    size = AaxionButtonSize.SM,
                    accentColor = accent,
                    modifier = Modifier.weight(0.85f),
                    onClick = {
                        copyToClipboard("File Path", file.rawPath, "File path copied to clipboard")
                    }
                )
            }
        } else {
            ModalActionItem(
                icon = Icons.Default.Folder,
                title = "Copy Server Path",
                subtitle = file.rawPath,
                isMonospace = true,
                accentColor = ActionNeutralIconTint,
                onClick = {
                    copyToClipboard("File Path", file.rawPath, "File path copied to clipboard")
                }
            )
        }
    }
}
