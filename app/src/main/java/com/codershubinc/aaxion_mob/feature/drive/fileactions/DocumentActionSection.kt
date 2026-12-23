package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.FileOpenHelper
import com.codershubinc.aaxion_mob.feature.viewer.FileViewerType
import com.codershubinc.aaxion_mob.feature.viewer.resolveFileViewerType
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButton
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonSize
import com.codershubinc.aaxion_mob.ui.designsystem.components.AaxionButtonVariant
import com.codershubinc.aaxion_mob.ui.theme.AccentAmber
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import kotlinx.coroutines.launch

@Composable
fun DocumentActionSection(
    file: FileItem,
    downloadUrl: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onOpenAsText: (() -> Unit)? = null,
    onOpenAsCode: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = LocalAccentColor.current
    val viewerType = resolveFileViewerType(file)
    var isOpeningExternal by remember { mutableStateOf(false) }

    val (title, subtitle, icon, tint) = when (viewerType) {
        FileViewerType.CODE -> Quadruple(
            "Open in Code Viewer",
            "Syntax-highlighted code inspector",
            Icons.Default.Code,
            accentColor
        )
        FileViewerType.TEXT -> Quadruple(
            "Open Text / Markdown",
            "Read formatted document in app",
            Icons.Default.Description,
            accentColor
        )
        FileViewerType.IMAGE -> Quadruple(
            "Preview Image",
            "View full-resolution image in app",
            Icons.Default.Image,
            accentColor
        )
        FileViewerType.PDF -> Quadruple(
            "Open PDF Reader",
            "Read PDF document in app",
            Icons.Default.PictureAsPdf,
            accentColor
        )
        FileViewerType.DOC -> Quadruple(
            "Open Document Viewer",
            "Read, inspect & extract document in app",
            Icons.Default.Description,
            accentColor
        )
        FileViewerType.VIDEO -> Quadruple(
            "Play Video",
            "Play video in full-screen VLC player",
            Icons.Default.PlayCircle,
            AccentAmber
        )
        FileViewerType.NONE -> Quadruple(
            if (isOpeningExternal) "Preparing External App..." else "Open with External App",
            "Launch system handler for .${file.extension.ifBlank { "file" }}",
            Icons.AutoMirrored.Filled.Launch,
            ActionNeutralIconTint
        )
    }

    ActionSectionCard {
        ModalActionItem(
            icon = icon,
            title = title,
            subtitle = subtitle,
            accentColor = tint,
            isPrimaryHighlight = viewerType != FileViewerType.NONE,
            onClick = {
                if (viewerType != FileViewerType.NONE) {
                    onOpen()
                } else if (!isOpeningExternal) {
                    isOpeningExternal = true
                    scope.launch {
                        val opened = FileOpenHelper.cacheAndOpenWithApp(
                            context = context,
                            file = file,
                            downloadUrl = downloadUrl,
                            onError = { msg -> AaxionToast.show(context, msg) }
                        )
                        isOpeningExternal = false
                        if (opened) onDismiss()
                    }
                }
            }
        )

        val showOpenExternal = viewerType != FileViewerType.NONE
        val showAsText = onOpenAsText != null && viewerType != FileViewerType.TEXT && viewerType != FileViewerType.IMAGE && viewerType != FileViewerType.PDF
        val showAsCode = onOpenAsCode != null && viewerType != FileViewerType.CODE && viewerType != FileViewerType.IMAGE && viewerType != FileViewerType.PDF

        if (showOpenExternal || showAsText || showAsCode) {
            ActionCardDivider(startIndent = FileActionSpacing.DividerIndent)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FileActionSpacing.HorizontalPadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showAsText) {
                    AaxionButton(
                        text = "As Text",
                        icon = Icons.Default.Description,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onOpenAsText?.invoke()
                        }
                    )
                }
                if (showAsCode) {
                    AaxionButton(
                        text = "As Code",
                        icon = Icons.Default.Code,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onOpenAsCode?.invoke()
                        }
                    )
                }
                if (showOpenExternal) {
                    AaxionButton(
                        text = if (isOpeningExternal) "Opening..." else "External App",
                        icon = Icons.AutoMirrored.Filled.Launch,
                        variant = AaxionButtonVariant.SECONDARY,
                        size = AaxionButtonSize.SM,
                        isLoading = isOpeningExternal,
                        enabled = !isOpeningExternal,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            isOpeningExternal = true
                            scope.launch {
                                val opened = FileOpenHelper.cacheAndOpenWithApp(
                                    context = context,
                                    file = file,
                                    downloadUrl = downloadUrl,
                                    onError = { msg -> AaxionToast.show(context, msg) }
                                )
                                isOpeningExternal = false
                                if (opened) onDismiss()
                            }
                        }
                    )
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
