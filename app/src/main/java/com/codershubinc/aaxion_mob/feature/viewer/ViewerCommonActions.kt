package com.codershubinc.aaxion_mob.feature.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.buildDownloadUrl
import com.codershubinc.aaxion_mob.core.util.FileOpenHelper
import com.codershubinc.aaxion_mob.core.util.download.DownloadHelper
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_mob.ui.theme.ModernSans
import com.codershubinc.aaxion_mob.ui.theme.TextPrimary
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

internal fun copyToViewerClipboard(
    context: Context,
    label: String,
    value: String,
    toastMessage: String = "Copied $label"
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    AaxionToast.show(context, toastMessage)
}

internal fun enqueueViewerDownload(
    context: Context,
    file: FileItem,
    serverUri: String,
    token: String
) {
    val url = file.buildDownloadUrl(serverUri, token)
    DownloadHelper.enqueueDownload(context, url, file.name, token)
    AaxionToast.show(context, "Downloading ${file.name}")
}

internal fun openViewerFileExternally(
    context: Context,
    scope: CoroutineScope,
    file: FileItem,
    cachedFile: File?,
    serverUri: String,
    token: String
) {
    if (cachedFile != null && cachedFile.exists()) {
        FileOpenHelper.openWithDefaultApp(context, cachedFile)
        return
    }
    val url = file.buildDownloadUrl(serverUri, token)
    AaxionToast.show(context, "Preparing ${file.name}...")
    scope.launch {
        FileOpenHelper.cacheAndOpenWithApp(
            context = context,
            file = file,
            downloadUrl = url,
            onError = { msg -> AaxionToast.error(msg) }
        )
    }
}

@Composable
internal fun ViewerOverflowMenuItem(
    text: String,
    icon: ImageVector,
    tint: Color = TextSecondary,
    textColor: Color = TextPrimary,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                color = textColor,
                fontFamily = ModernSans,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        },
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
internal fun ViewerCommonOverflowItems(
    context: Context,
    scope: CoroutineScope,
    file: FileItem,
    cachedFile: File?,
    serverUri: String,
    token: String,
    accentColor: Color,
    canShare: Boolean,
    onDismissMenu: () -> Unit,
    onOpenShare: () -> Unit
) {
    if (canShare) {
        ViewerOverflowMenuItem(
            text = "Share File (QR & Link)",
            icon = Icons.Default.QrCode2,
            tint = accentColor,
            onClick = {
                onDismissMenu()
                onOpenShare()
            }
        )
    }
    if (serverUri.isNotBlank()) {
        ViewerOverflowMenuItem(
            text = "Download File",
            icon = Icons.Default.Download,
            tint = TextSecondary,
            onClick = {
                onDismissMenu()
                enqueueViewerDownload(context, file, serverUri, token)
            }
        )
        ViewerOverflowMenuItem(
            text = "Open in External App",
            icon = Icons.AutoMirrored.Filled.Launch,
            tint = TextSecondary,
            onClick = {
                onDismissMenu()
                openViewerFileExternally(context, scope, file, cachedFile, serverUri, token)
            }
        )
    }
    GlassMenuDivider()
    ViewerOverflowMenuItem(
        text = "Copy Server Path",
        icon = Icons.Default.Folder,
        tint = TextSecondary,
        onClick = {
            onDismissMenu()
            copyToViewerClipboard(context, "File Path", file.rawPath, "File path copied")
        }
    )
}
