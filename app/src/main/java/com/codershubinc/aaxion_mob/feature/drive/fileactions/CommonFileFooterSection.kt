package com.codershubinc.aaxion_mob.feature.drive.fileactions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.system.IntentUtils
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.theme.AccentPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import com.codershubinc.aaxion_mob.ui.theme.TextTertiary

@Composable
fun CommonFileFooterSection(
    file: FileItem,
    streamUrl: String,
    downloadUrl: String,
    token: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    if (!file.isDir) {
        // 1. Download File Action
        InsetGlassDivider(startIndent = 56.dp)
        ModalActionItem(
            icon = Icons.Default.Download,
            title = "Download File",
            subtitle = "Save a copy directly to your device",
            accentColor = AccentPrimary,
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

        // 2. Copy Stream URL Action
        InsetGlassDivider(startIndent = 56.dp)
        ModalActionItem(
            icon = Icons.Default.ContentCopy,
            title = "Copy Stream URL",
            subtitle = "Copy active authenticated stream link to clipboard",
            accentColor = TextSecondary,
            onClick = {
                onDismiss()
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Stream URL", streamUrl)
                clipboard.setPrimaryClip(clip)
                AaxionToast.show(context, "Stream link copied to clipboard")
            }
        )
    }

    // 3. Copy Server Path Action (For all files and directories)
    InsetGlassDivider(startIndent = 56.dp)
    ModalActionItem(
        icon = Icons.Default.Folder,
        title = "Copy Server Path",
        subtitle = file.rawPath,
        isMonospace = true,
        accentColor = TextTertiary,
        onClick = {
            onDismiss()
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("File Path", file.rawPath)
            clipboard.setPrimaryClip(clip)
            AaxionToast.show(context, "File path copied to clipboard")
        }
    )
}
