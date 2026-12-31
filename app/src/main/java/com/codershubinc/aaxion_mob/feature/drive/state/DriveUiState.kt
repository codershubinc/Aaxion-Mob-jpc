package com.codershubinc.aaxion_mob.feature.drive.state

import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.feature.drive.FileCategory
import com.codershubinc.aaxion_mob.feature.drive.SortField

/**
 * Pure, immutable UI state for Drive file explorer and management screens.
 */
data class DriveUiState(
    val currentPath: String = "/",
    val files: List<FileItem> = emptyList(),
    val filteredFiles: List<FileItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val selectedItem: FileItem? = null,
    val selectedCategory: FileCategory = FileCategory.ALL,
    val sortField: SortField = SortField.NAME,
    val sortAscending: Boolean = true,
    val currentDirectoryMediaType: DirectoryMediaType = DirectoryMediaType.NONE,
    val canNavigateUp: Boolean = false,
    val isGridView: Boolean = true,
    val showHidden: Boolean = false
)
