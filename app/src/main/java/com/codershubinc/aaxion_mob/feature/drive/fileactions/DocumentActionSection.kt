package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.feature.viewer.FileViewerType
import com.codershubinc.aaxion_mob.feature.viewer.resolveFileViewerType
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.theme.AccentPrimary
import com.codershubinc.aaxion_mob.ui.theme.StreamerOrange
import com.codershubinc.aaxion_mob.ui.theme.TextSecondary

@Composable
fun DocumentActionSection(
    file: FileItem,
    onOpen: () -> Unit
) {
    val viewerType = resolveFileViewerType(file)

    val (title, subtitle, icon, tint) = when (viewerType) {
        FileViewerType.CODE -> Quadruple(
            "Open in Code Viewer",
            "Syntax-highlighted code inspector",
            Icons.Default.Code,
            AccentPrimary
        )
        FileViewerType.TEXT -> Quadruple(
            "Open Text / Markdown",
            "Read formatted document in app",
            Icons.Default.Description,
            AccentPrimary
        )
        FileViewerType.IMAGE -> Quadruple(
            "Preview Image",
            "View full-resolution image in app",
            Icons.Default.Image,
            AccentPrimary
        )
        FileViewerType.PDF -> Quadruple(
            "Open PDF Reader",
            "Read PDF document in app",
            Icons.Default.PictureAsPdf,
            AccentPrimary
        )
        FileViewerType.DOC -> Quadruple(
            "Open Document Viewer",
            "Read, inspect & extract document in app",
            Icons.Default.Description,
            AccentPrimary
        )
        FileViewerType.VIDEO -> Quadruple(
            "Play Video",
            "Play video in full-screen VLC player",
            Icons.Default.PlayCircle,
            StreamerOrange
        )
        FileViewerType.NONE -> Quadruple(
            "Open with External App",
            "Launch system handler for .${file.extension.ifBlank { "file" }}",
            Icons.AutoMirrored.Filled.Launch,
            TextSecondary
        )
    }

    ActionSectionCard {
        ModalActionItem(
            icon = icon,
            title = title,
            subtitle = subtitle,
            accentColor = tint,
            isPrimaryHighlight = viewerType != FileViewerType.NONE,
            onClick = onOpen
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
