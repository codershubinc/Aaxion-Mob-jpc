package com.codershubinc.aaxion_mob.feature.drive

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.DirectoryMediaType
import com.codershubinc.aaxion_mob.core.media.MediaDirectoryManager
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.network.OmdbClient
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.codershubinc.aaxion_mob.feature.drive.state.DriveUiState
import com.codershubinc.aaxion_mob.feature.drive.util.DrivePathHelper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class FileCategory {
    ALL, VIDEOS, AUDIO, IMAGES, DOCUMENTS
}

enum class SortField(val displayName: String) {
    NAME("Name"),
    SIZE("Size"),
    TYPE("Type")
}

class DriveViewModel : ViewModel() {

    // Single atomic source of truth for all Drive UI state
    private val _uiState = MutableStateFlow(DriveUiState())
    val uiState: StateFlow<DriveUiState> = _uiState.asStateFlow()

    val filesFlow: StateFlow<List<FileItem>> = uiState.map { it.files }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val searchQueryFlow: StateFlow<String> = uiState.map { it.searchQuery }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), "")

    val selectedCategoryFlow: StateFlow<FileCategory> = uiState.map { it.selectedCategory }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), FileCategory.ALL)

    val sortFieldFlow: StateFlow<SortField> = uiState.map { it.sortField }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), SortField.NAME)

    val sortAscendingFlow: StateFlow<Boolean> = uiState.map { it.sortAscending }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), true)

    val currentDirectoryMediaType: StateFlow<DirectoryMediaType> = uiState.map { it.currentDirectoryMediaType }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DirectoryMediaType.NONE)

    val selectedItemFlow: StateFlow<FileItem?> = uiState.map { it.selectedItem }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val isGridViewFlow: StateFlow<Boolean> = uiState.map { it.isGridView }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), true)

    val showHiddenFlow: StateFlow<Boolean> = uiState.map { it.showHidden }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), false)

    val filteredFilesFlow: StateFlow<List<FileItem>> = uiState.map { it.filteredFiles }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val streamableMediaFlow: StateFlow<List<FileItem>> = uiState.map { state ->
        state.files.filter { it.isVideo || it.isAudio }
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val streamableVideosFlow: StateFlow<List<FileItem>> = uiState.map { state ->
        state.files.filter { it.isVideo }
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val streamableAudioFlow: StateFlow<List<FileItem>> = uiState.map { state ->
        state.files.filter { it.isAudio }
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    var files: List<FileItem>
        get() = _uiState.value.files
        private set(value) = updateState { it.copy(files = value) }

    var searchQuery: String
        get() = _uiState.value.searchQuery
        set(value) = updateState { it.copy(searchQuery = value) }

    var selectedCategory: FileCategory
        get() = _uiState.value.selectedCategory
        set(value) = updateState { it.copy(selectedCategory = value) }

    var sortField: SortField
        get() = _uiState.value.sortField
        set(value) = updateState { it.copy(sortField = value) }

    var sortAscending: Boolean
        get() = _uiState.value.sortAscending
        set(value) = updateState { it.copy(sortAscending = value) }

    var selectedItem: FileItem?
        get() = _uiState.value.selectedItem
        set(value) = updateState { it.copy(selectedItem = value) }

    var isGridView: Boolean
        get() = _uiState.value.isGridView
        set(value) = updateState { it.copy(isGridView = value) }

    var showHidden: Boolean
        get() = _uiState.value.showHidden
        set(value) = updateState { it.copy(showHidden = value) }

    val currentPath: String
        get() = _uiState.value.currentPath

    val isLoading: Boolean
        get() = _uiState.value.isLoading

    val errorMessage: String?
        get() = _uiState.value.errorMessage

    val filteredFiles: List<FileItem>
        get() = _uiState.value.filteredFiles

    val streamableMedia: List<FileItem>
        get() = streamableMediaFlow.value

    val streamableVideos: List<FileItem>
        get() = streamableVideosFlow.value

    val streamableAudio: List<FileItem>
        get() = streamableAudioFlow.value

    val pathHistory = mutableStateListOf<String>()

    val canNavigateUp: Boolean
        get() = _uiState.value.canNavigateUp

    private var lastBaseUrl: String = ""
    private var lastToken: String = ""

    private inline fun updateState(transform: (DriveUiState) -> DriveUiState) {
        _uiState.update { current ->
            val next = transform(current)
            val needsFilterRecompute = next.files !== current.files ||
                next.searchQuery != current.searchQuery ||
                next.selectedCategory != current.selectedCategory ||
                next.sortField != current.sortField ||
                next.sortAscending != current.sortAscending ||
                next.showHidden != current.showHidden
            val resolvedFiltered = if (needsFilterRecompute) {
                filterAndSortFiles(
                    filesList = next.files,
                    query = next.searchQuery,
                    category = next.selectedCategory,
                    field = next.sortField,
                    ascending = next.sortAscending,
                    showHidden = next.showHidden
                )
            } else {
                next.filteredFiles
            }
            next.copy(
                filteredFiles = resolvedFiltered,
                canNavigateUp = DrivePathHelper.canNavigateUp(next.currentPath)
            )
        }
    }

    fun selectItem(item: FileItem?) {
        updateState { it.copy(selectedItem = item) }
    }

    fun toggleViewMode() {
        updateState { it.copy(isGridView = !it.isGridView) }
    }

    fun toggleShowHidden() {
        updateState { it.copy(showHidden = !it.showHidden) }
    }

    fun fetchFiles(
        baseUrl: String,
        token: String,
        path: String = "/",
        tokenManager: TokenManager? = null,
        context: Context? = null
    ) {
        val resolvedIncoming = ServerHandler.resolveForRequest(baseUrl)
        if (resolvedIncoming.isNotBlank()) lastBaseUrl = resolvedIncoming
        if (token.isNotBlank()) lastToken = token

        val effectiveBase = resolvedIncoming.ifBlank { lastBaseUrl }
        val effectiveTok = token.ifBlank { lastToken }

        updateState { it.copy(currentPath = path, isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val apiService = Fetcher.getInstance().getService(effectiveBase)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(effectiveBase, effectiveTok) { auth ->
                        apiService.listFiles(path, "Bearer $auth")
                    }
                } else {
                    apiService.listFiles(path, "Bearer $effectiveTok")
                }

                if (response.isSuccessful) {
                    val loadedFiles = response.body() ?: emptyList()
                    val resolvedType = if (context != null) {
                        MediaDirectoryManager.getInstance(context).resolveDirectoryType(path)
                    } else {
                        _uiState.value.currentDirectoryMediaType
                    }
                    updateState {
                        it.copy(
                            files = loadedFiles,
                            currentPath = path,
                            currentDirectoryMediaType = resolvedType,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                    if (context != null && resolvedType != DirectoryMediaType.NONE && loadedFiles.isNotEmpty()) {
                        triggerOmdbSync(context)
                    }
                } else {
                    updateState {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Error ${response.code()}: ${response.message()}"
                        )
                    }
                }
            } catch (e: Exception) {
                updateState {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Failed to connect to server"
                    )
                }
            }
        }
    }

    fun updateCurrentDirectoryType(context: Context) {
        val resolved = MediaDirectoryManager.getInstance(context).resolveDirectoryType(currentPath)
        updateState { it.copy(currentDirectoryMediaType = resolved) }
        if (resolved != DirectoryMediaType.NONE && files.isNotEmpty()) {
            triggerOmdbSync(context)
        }
    }

    fun setDirectoryMediaType(context: Context, path: String, type: DirectoryMediaType) {
        MediaDirectoryManager.getInstance(context).setDirectoryType(path, type)
        val resolved = MediaDirectoryManager.getInstance(context).resolveDirectoryType(currentPath)
        updateState { it.copy(currentDirectoryMediaType = resolved) }
        if (resolved != DirectoryMediaType.NONE) {
            triggerOmdbSync(context)
        }
    }

    fun markCurrentDirectoryAs(context: Context, type: DirectoryMediaType) {
        setDirectoryMediaType(context, currentPath, type)
    }

    fun triggerOmdbSync(context: Context) {
        val dirType = _uiState.value.currentDirectoryMediaType
        val currentFiles = _uiState.value.files
        if (dirType != DirectoryMediaType.NONE && currentFiles.isNotEmpty()) {
            viewModelScope.launch {
                OmdbClient.syncDirectory(context, currentFiles, dirType)
            }
        }
    }

    suspend fun createDirectory(
        baseUrl: String,
        token: String,
        folderName: String,
        tokenManager: TokenManager? = null,
        context: Context? = null
    ): String? {
        val cleanName = folderName.trim().trim('/')
        if (cleanName.isBlank()) return "Folder name cannot be empty."
        val targetPath = if (currentPath.endsWith("/")) "$currentPath$cleanName" else "$currentPath/$cleanName"

        val effectiveBase = ServerHandler.resolveForRequest(baseUrl).ifBlank { lastBaseUrl }
        var effectiveTok = token.ifBlank { lastToken }
        if (tokenManager != null) {
            val activeAccess = tokenManager.accessTokenState.value
            if (!activeAccess.isNullOrBlank()) effectiveTok = activeAccess
        }

        return try {
            val service = Fetcher.getInstance().getService(effectiveBase)
            var response = service.createDirectory(targetPath, "Bearer $effectiveTok")
            if (response.code() == 401 && tokenManager != null) {
                val refreshed = tokenManager.refreshAccessToken(effectiveBase)
                if (refreshed) {
                    val newTok = tokenManager.accessTokenState.value ?: effectiveTok
                    response = service.createDirectory(targetPath, "Bearer $newTok")
                }
            }
            if (response.isSuccessful || response.code() == 201 || response.code() == 200) {
                fetchFiles(effectiveBase, effectiveTok, currentPath, tokenManager, context)
                null
            } else {
                ApiErrorFormatter.formatRetrofitError(
                    response = response,
                    fallbackAction = "create_dir",
                    fallbackMessage = "Failed to create directory."
                )
            }
        } catch (e: Exception) {
            e.localizedMessage ?: "Failed to create directory."
        }
    }

    fun navigateTo(
        baseUrl: String,
        token: String,
        path: String,
        tokenManager: TokenManager? = null
    ) {
        val targetPath = DrivePathHelper.normalizePath(path)
        val normalizedCurrent = DrivePathHelper.normalizePath(currentPath)
        if (normalizedCurrent != targetPath) {
            val existingIndex = pathHistory.lastIndexOf(targetPath)
            if (existingIndex != -1) {
                while (pathHistory.size > existingIndex) {
                    pathHistory.removeAt(pathHistory.size - 1)
                }
            } else if (targetPath == "/") {
                pathHistory.clear()
            } else {
                pathHistory.add(normalizedCurrent)
            }
            fetchFiles(baseUrl, token, targetPath, tokenManager)
        }
    }

    fun navigateUp(
        baseUrl: String,
        token: String,
        tokenManager: TokenManager? = null
    ): Boolean {
        val effectiveBase = baseUrl.ifBlank { lastBaseUrl }
        val effectiveTok = token.ifBlank { lastToken }

        val normalizedCurrent = DrivePathHelper.normalizePath(currentPath)

        while (pathHistory.isNotEmpty() && DrivePathHelper.normalizePath(pathHistory.last()) == normalizedCurrent) {
            pathHistory.removeAt(pathHistory.size - 1)
        }

        if (pathHistory.isNotEmpty()) {
            val last = pathHistory.last()
            if (DrivePathHelper.isAncestor(last, normalizedCurrent)) {
                val previous = pathHistory.removeAt(pathHistory.size - 1)
                fetchFiles(effectiveBase, effectiveTok, previous, tokenManager)
                return true
            }
        }

        if (DrivePathHelper.canNavigateUp(normalizedCurrent)) {
            val parent = DrivePathHelper.getParentPath(normalizedCurrent)
            pathHistory.removeAll { it.length >= normalizedCurrent.length }
            fetchFiles(effectiveBase, effectiveTok, parent, tokenManager)
            return true
        }

        return false
    }

    private fun filterAndSortFiles(
        filesList: List<FileItem>,
        query: String,
        category: FileCategory,
        field: SortField,
        ascending: Boolean,
        showHidden: Boolean
    ): List<FileItem> {
        var result = if (showHidden) filesList else filesList.filterNot { it.name.startsWith(".") }
        if (query.isNotBlank()) {
            result = result.filter { it.name.contains(query, ignoreCase = true) }
        }

        val categorized = when (category) {
            FileCategory.ALL -> result
            FileCategory.VIDEOS -> result.filter { it.isDir || it.isVideo }
            FileCategory.AUDIO -> result.filter { it.isDir || it.isAudio }
            FileCategory.IMAGES -> result.filter { it.isDir || it.isImage }
            FileCategory.DOCUMENTS -> result.filter { it.isDir || it.isDoc }
        }

        val comparator = compareByDescending<FileItem> { it.isDir }

        val sorted = when (field) {
            SortField.NAME -> {
                if (ascending) {
                    comparator.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                } else {
                    comparator.thenByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
                }
            }
            SortField.SIZE -> {
                if (ascending) {
                    comparator.thenBy { it.size }
                } else {
                    comparator.thenByDescending { it.size }
                }
            }
            SortField.TYPE -> {
                if (ascending) {
                    comparator.thenBy { it.extension }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                } else {
                    comparator.thenByDescending { it.extension }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                }
            }
        }

        return categorized.sortedWith(sorted)
    }

    companion object {
        fun isVideoFile(name: String): Boolean = FileItem.isVideoFile(name)
        fun isAudioFile(name: String): Boolean = FileItem.isAudioFile(name)
        fun isImageFile(name: String): Boolean = FileItem.isImageFile(name)
        fun isDocFile(name: String): Boolean = FileItem.isDocFile(name)
    }
}
