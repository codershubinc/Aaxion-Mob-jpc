package com.codershubinc.aaxion_mob.feature.drive.fileactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import com.codershubinc.aaxion_mob.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_mob.ui.theme.*

@Composable
fun DirectoryActionSection(
    file: FileItem,
    cachedOmdb: com.codershubinc.aaxion_mob.core.data.OmdbMediaItem? = null,
    parsedMedia: com.codershubinc.aaxion_mob.core.media.ParsedMediaInfo? = null,
    onOmdbUpdated: ((com.codershubinc.aaxion_mob.core.data.OmdbMediaItem?) -> Unit)? = null,
    onOpen: () -> Unit
) {
    val context = LocalContext.current
    val accentColor = LocalAccentColor.current
    val dirManager = remember(context) { MediaDirectoryManager.getInstance(context) }
    val directoryTypesMap by dirManager.directoryTypes.collectAsState()

    var isMarkSubmenuOpen by remember { mutableStateOf(false) }

    val currentExplicitType = remember(directoryTypesMap, file.rawPath) {
        dirManager.getExplicitType(file.rawPath)
    }

    val currentTypeLabel = when (currentExplicitType) {
        DirectoryMediaType.SERIES -> "TV Series"
        DirectoryMediaType.MOVIES -> "Movies"
        DirectoryMediaType.NONE -> "None / Standard"
    }
    val currentTypeAccent = when (currentExplicitType) {
        DirectoryMediaType.SERIES -> AccentViolet
        DirectoryMediaType.MOVIES -> AccentAmber
        DirectoryMediaType.NONE -> TextSecondary
    }
    val currentTypeIcon = when (currentExplicitType) {
        DirectoryMediaType.SERIES -> Icons.Default.LiveTv
        DirectoryMediaType.MOVIES -> Icons.Default.Movie
        DirectoryMediaType.NONE -> Icons.Default.FolderOpen
    }

    // Card 1: Open Directory & Folder Media Designation
    ActionSectionCard {
        ModalActionItem(
            icon = Icons.Default.FolderOpen,
            title = "Open Directory",
            subtitle = "Browse contents of this folder",
            accentColor = accentColor,
            isPrimaryHighlight = true,
            onClick = onOpen
        )

        ActionCardDivider(startIndent = 56.dp)
        ModalActionItem(
            icon = currentTypeIcon,
            title = "Mark Current Folder as",
            subtitle = "Currently: $currentTypeLabel • Tap to choose",
            accentColor = if (currentExplicitType == DirectoryMediaType.NONE) ActionNeutralIconTint else currentTypeAccent,
            onClick = {
                isMarkSubmenuOpen = !isMarkSubmenuOpen
            },
            trailingContent = {
                Icon(
                    imageVector = if (isMarkSubmenuOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isMarkSubmenuOpen) "Collapse Submenu" else "Expand Submenu",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        )

        AnimatedVisibility(
            visible = isMarkSubmenuOpen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Surface2.copy(alpha = 0.5f))
            ) {
                ActionCardDivider(startIndent = 28.dp)
                ModalSubmenuChoiceItem(
                    icon = Icons.Default.LiveTv,
                    title = "TV Series",
                    subtitle = "Auto-fetch posters & metadata for series & seasons",
                    isSelected = currentExplicitType == DirectoryMediaType.SERIES,
                    accentColor = AccentViolet,
                    onClick = {
                        dirManager.setDirectoryType(file.rawPath, DirectoryMediaType.SERIES)
                        AaxionToast.show(context, "Marked as TV Series")
                    }
                )

                ActionCardDivider(startIndent = 28.dp)
                ModalSubmenuChoiceItem(
                    icon = Icons.Default.Movie,
                    title = "Movies",
                    subtitle = "Auto-fetch posters & ratings for movie files",
                    isSelected = currentExplicitType == DirectoryMediaType.MOVIES,
                    accentColor = AccentAmber,
                    onClick = {
                        dirManager.setDirectoryType(file.rawPath, DirectoryMediaType.MOVIES)
                        AaxionToast.show(context, "Marked as Movies")
                    }
                )

                ActionCardDivider(startIndent = 28.dp)
                ModalSubmenuChoiceItem(
                    icon = Icons.Default.FolderOpen,
                    title = "None (Standard Folder)",
                    subtitle = "Revert to standard folder browsing",
                    isSelected = currentExplicitType == DirectoryMediaType.NONE,
                    accentColor = TextPrimary,
                    onClick = {
                        dirManager.setDirectoryType(file.rawPath, DirectoryMediaType.NONE)
                        AaxionToast.show(context, "Media designation cleared")
                    }
                )
            }
        }
    }

    if (onOmdbUpdated != null) {
        // Card 2: Metadata & Watch Library
        ActionSectionCard {
            ImdbMetadataSubmenu(
                file = file,
                cachedOmdb = cachedOmdb,
                parsedMedia = parsedMedia,
                isSeriesDefault = currentExplicitType == DirectoryMediaType.SERIES,
                onOmdbUpdated = { onOmdbUpdated(it) }
            )

            ActionCardDivider(startIndent = 56.dp)
            WatchLibrarySubmenu(
                file = file,
                cachedOmdb = cachedOmdb,
                parsedMedia = parsedMedia,
                isSeriesDefault = currentExplicitType == DirectoryMediaType.SERIES
            )
        }
    }
}
