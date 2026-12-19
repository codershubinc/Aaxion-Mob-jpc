package com.codershubinc.aaxion_mob.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.codershubinc.aaxion_mob.core.fileclassifier.DeviconHelper
import com.codershubinc.aaxion_mob.core.fileclassifier.FileVisualStyle
import com.codershubinc.aaxion_mob.core.fileclassifier.computeFileStyle
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.IconPackTheme
import com.codershubinc.aaxion_mob.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_mob.ui.theme.LocalIconPack
import com.codershubinc.aaxion_mob.ui.theme.MusicCardContainerBg

/**
 * Resolves visual representation (icon glyph, tint, container brush, and badge)
 * based on file type, extension, active accent color, and chosen IconPackTheme.
 * Memoized across recompositions to eliminate allocations during fast scrolling.
 */
@Composable
fun resolveFileStyle(
    file: FileItem,
    accentColor: Color = LocalAccentColor.current,
    iconPack: IconPackTheme = LocalIconPack.current
): FileVisualStyle {
    return remember(file.rawPath, file.isDir, accentColor, iconPack) {
        computeFileStyle(file, accentColor, iconPack)
    }
}

/**
 * Renders the file or directory iconography.
 * For directories with emblems (e.g. Downloads, Series, Pictures, Videos), it renders an authentic
 * folder icon silhouette with the specific category emblem centered on its front flap.
 */
@Composable
fun FileVisualIcon(
    fileStyle: FileVisualStyle,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    if (fileStyle.isFolder && fileStyle.folderEmblem != null) {
        val currentIconPack = LocalIconPack.current
        val emblemSize = if (currentIconPack == IconPackTheme.OUTLINE) iconSize * 0.38f else iconSize * 0.44f
        val emblemOffsetY = iconSize * 0.08f
        val emblemColor = when (currentIconPack) {
            IconPackTheme.OUTLINE -> fileStyle.tint
            else -> MusicCardContainerBg.copy(alpha = 0.88f)
        }

        Box(
            modifier = modifier.size(iconSize),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = fileStyle.icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = fileStyle.tint
            )
            Icon(
                imageVector = fileStyle.folderEmblem,
                contentDescription = null,
                modifier = Modifier
                    .size(emblemSize)
                    .offset(y = emblemOffsetY),
                tint = emblemColor
            )
        }
    } else if (fileStyle.deviconUrl != null) {
        val context = LocalContext.current
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(fileStyle.deviconUrl)
                .crossfade(true)
                .build(),
            imageLoader = DeviconHelper.getImageLoader(context),
            contentDescription = null,
            modifier = modifier.size(iconSize),
            loading = {
                Icon(
                    imageVector = fileStyle.icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = fileStyle.tint
                )
            },
            error = {
                Icon(
                    imageVector = fileStyle.icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = fileStyle.tint
                )
            }
        )
    } else {
        Icon(
            imageVector = fileStyle.icon,
            contentDescription = null,
            modifier = modifier.size(iconSize),
            tint = fileStyle.tint
        )
    }
}

/**
 * Renders a complete file icon badge with its styled background container and border.
 */
@Composable
fun FileIconBadge(
    fileStyle: FileVisualStyle,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp = 10.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(fileStyle.containerBrush)
            .border(0.8.dp, fileStyle.tint.copy(alpha = 0.35f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        FileVisualIcon(fileStyle = fileStyle, iconSize = iconSize)
    }
}
