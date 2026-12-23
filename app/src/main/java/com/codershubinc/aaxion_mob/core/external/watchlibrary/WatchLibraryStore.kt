package com.codershubinc.aaxion_mob.core.external.watchlibrary

import android.content.Context
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.ui.designsystem.AaxionToast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Immutable in-memory snapshot of Watch Library configuration and ignored-title state.
 */
data class WatchLibraryConfigState(
    val baseUrl: String = ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL,
    val explicitBaseUrl: String = "",
    val apiKey: String = "",
    val isAutoScrobbleEnabled: Boolean = true,
    val ignoredTitles: Set<String> = emptySet()
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() || explicitBaseUrl.isNotBlank()

    val ignoredCount: Int
        get() = ignoredTitles.size
}

/**
 * Immutable in-memory snapshot of the Watch Library / MediaHub catalog, pagination, and filter state.
 */
data class MediaHubState(
    val entries: List<WatchLibraryMediaEntry> = emptyList(),
    val totalCount: Int = 0,
    val currentPage: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val reachedEnd: Boolean = false,
    val errorMessage: String? = null,
    val selectedFilter: MediaHubFilter = MediaHubFilter.ALL,
    val selectedStatus: String? = null,
    val selectedGenre: String? = null,
    val selectedSort: MediaHubSort = MediaHubSort.MODIFIED,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val hasLoadedOnce: Boolean = false
) {
    val hasMore: Boolean
        get() = !reachedEnd && entries.size < totalCount
}

/**
 * App-wide singleton store for Watch Library configuration and MediaHub catalog pagination.
 * Hydrates preferences once into memory and shares reactive [StateFlow]s across
 * Sidebar, Settings, WatchLibrarySubmenu, PlayerWatchLibraryHelper, and MediaHubScreen.
 */
object WatchLibraryStore {

    private const val PREFS_NAME = "aaxion_watch_library_settings"
    private const val KEY_BASE_URL = "watch_library_base_url"
    private const val KEY_API_KEY = "watch_library_api_key"
    private const val KEY_AUTO_SCROBBLE = "watch_library_auto_scrobble"
    private const val KEY_IGNORED_TITLES = "watch_library_ignored_titles"

    private val scope: CoroutineScope by lazy {
        CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    }
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null

    @Volatile
    private var initialized = false

    private val _configState = MutableStateFlow(WatchLibraryConfigState())
    val configState: StateFlow<WatchLibraryConfigState> = _configState.asStateFlow()

    private val _hubState = MutableStateFlow(MediaHubState())
    val hubState: StateFlow<MediaHubState> = _hubState.asStateFlow()

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _configState.value = readConfigFromPrefs(prefs)
            initialized = true
        }
    }

    private fun readConfigFromPrefs(prefs: android.content.SharedPreferences): WatchLibraryConfigState {
        val rawUrl = prefs.getString(KEY_BASE_URL, null)?.trim().orEmpty()
        val apiKey = prefs.getString(KEY_API_KEY, "")?.trim().orEmpty()
        val autoScrobble = prefs.getBoolean(KEY_AUTO_SCROBBLE, true)
        val ignored = prefs.getStringSet(KEY_IGNORED_TITLES, null)?.toSet().orEmpty()
        return WatchLibraryConfigState(
            baseUrl = rawUrl.ifBlank { ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL },
            explicitBaseUrl = rawUrl,
            apiKey = apiKey,
            isAutoScrobbleEnabled = autoScrobble,
            ignoredTitles = ignored
        )
    }

    fun getConfig(context: Context): WatchLibraryConfigState {
        ensureInitialized(context)
        return _configState.value
    }

    fun setBaseUrl(context: Context, url: String) {
        ensureInitialized(context)
        val clean = url.trim().removeSuffix("/")
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BASE_URL, clean)
            .apply()
        _configState.update { cur ->
            cur.copy(
                explicitBaseUrl = clean,
                baseUrl = clean.ifBlank { ApiEndpoints.WATCH_LIBRARY.DEFAULT_BASE_URL }
            )
        }
        invalidateLoadedCatalog()
    }

    fun setApiKey(context: Context, key: String) {
        ensureInitialized(context)
        val clean = key.trim()
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API_KEY, clean)
            .apply()
        _configState.update { cur -> cur.copy(apiKey = clean) }
        invalidateLoadedCatalog()
    }

    fun setAutoScrobbleEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        val appCtx = context.applicationContext
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_SCROBBLE, enabled)
            .apply()
        _configState.update { cur -> cur.copy(isAutoScrobbleEnabled = enabled) }
    }

    fun setNeverAddToWatchLibrary(
        context: Context,
        imdbId: String?,
        title: String?,
        neverAdd: Boolean
    ) {
        ensureInitialized(context)
        val keys = mutableListOf<String>()
        if (!imdbId.isNullOrBlank() && imdbId != "NOT_FOUND") {
            keys.add(imdbId.trim().lowercase())
        }
        if (!title.isNullOrBlank()) {
            keys.add(title.trim().lowercase())
        }
        if (keys.isEmpty()) return

        val current = _configState.value.ignoredTitles
        val updated = if (neverAdd) current + keys else current - keys.toSet()
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_IGNORED_TITLES, HashSet(updated))
            .apply()
        _configState.update { it.copy(ignoredTitles = updated) }
    }

    fun clearAllIgnored(context: Context) {
        ensureInitialized(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_IGNORED_TITLES)
            .apply()
        _configState.update { it.copy(ignoredTitles = emptySet()) }
    }

    fun isNeverAdd(context: Context, imdbId: String?, title: String?): Boolean {
        val ignored = getConfig(context).ignoredTitles
        if (ignored.isEmpty()) return false
        if (!imdbId.isNullOrBlank() && imdbId != "NOT_FOUND" && ignored.contains(imdbId.trim().lowercase())) {
            return true
        }
        if (!title.isNullOrBlank() && ignored.contains(title.trim().lowercase())) {
            return true
        }
        return false
    }

    private fun invalidateLoadedCatalog() {
        _hubState.update { it.copy(hasLoadedOnce = false) }
    }

    fun ensureLoaded(context: Context) {
        ensureInitialized(context)
        val snap = _hubState.value
        if (!snap.hasLoadedOnce && !snap.isLoading) {
            refresh(context)
        }
    }

    fun refresh(context: Context) {
        ensureInitialized(context)
        loadJob?.cancel()
        loadMoreJob?.cancel()
        val sort = _hubState.value.selectedSort
        _hubState.update {
            it.copy(
                isLoading = true,
                isLoadingMore = false,
                reachedEnd = false,
                errorMessage = null,
                currentPage = 1
            )
        }
        loadJob = scope.launch {
            try {
                when (val result = WatchLibraryApi.fetchLibraryPage(
                    context = context.applicationContext,
                    page = 1,
                    limit = WatchLibraryApi.DEFAULT_PAGE_SIZE,
                    sort = sort
                )) {
                    is WatchLibraryResult.Success -> {
                        val items = result.data.items
                        val total = result.data.total
                        _hubState.update { cur ->
                            cur.copy(
                                entries = items,
                                totalCount = total,
                                currentPage = 1,
                                isLoading = false,
                                reachedEnd = items.isEmpty() || items.size >= total,
                                errorMessage = null,
                                hasLoadedOnce = true
                            )
                        }
                    }
                    is WatchLibraryResult.Error -> {
                        val hadEntries = _hubState.value.entries.isNotEmpty()
                        _hubState.update { cur ->
                            cur.copy(
                                isLoading = false,
                                errorMessage = result.message,
                                hasLoadedOnce = true
                            )
                        }
                        if (hadEntries) {
                            AaxionToast.error(result.message)
                        }
                    }
                }
            } catch (e: Exception) {
                _hubState.update { cur ->
                    cur.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Failed to load Watch Library"
                    )
                }
            }
        }
    }

    fun loadNextPage(context: Context) {
        val snap = _hubState.value
        if (snap.isLoading || snap.isLoadingMore || snap.reachedEnd || snap.entries.size >= snap.totalCount) return
        val nextPage = snap.currentPage + 1
        _hubState.update { it.copy(isLoadingMore = true) }

        loadMoreJob = scope.launch {
            try {
                when (val result = WatchLibraryApi.fetchLibraryPage(
                    context = context.applicationContext,
                    page = nextPage,
                    limit = WatchLibraryApi.DEFAULT_PAGE_SIZE,
                    sort = _hubState.value.selectedSort
                )) {
                    is WatchLibraryResult.Success -> {
                        _hubState.update { cur ->
                            val existingIds = cur.entries.map { it.id }.toHashSet()
                            val newItems = result.data.items.filter { existingIds.add(it.id) }
                            if (result.data.items.isEmpty() || newItems.isEmpty()) {
                                cur.copy(isLoadingMore = false, reachedEnd = true)
                            } else {
                                cur.copy(
                                    entries = cur.entries + newItems,
                                    totalCount = result.data.total,
                                    currentPage = nextPage,
                                    isLoadingMore = false
                                )
                            }
                        }
                    }
                    is WatchLibraryResult.Error -> {
                        _hubState.update { it.copy(isLoadingMore = false) }
                        AaxionToast.error(result.message)
                    }
                }
            } catch (_: Exception) {
                _hubState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun setFilter(filter: MediaHubFilter) {
        _hubState.update { it.copy(selectedFilter = filter) }
    }

    fun setStatus(status: String?) {
        _hubState.update { cur ->
            cur.copy(selectedStatus = if (cur.selectedStatus == status) null else status)
        }
    }

    fun setGenre(genre: String?) {
        _hubState.update { cur ->
            cur.copy(selectedGenre = if (cur.selectedGenre == genre) null else genre)
        }
    }

    fun clearFacetFilters() {
        _hubState.update { it.copy(selectedStatus = null, selectedGenre = null) }
    }

    fun clearAllFilters() {
        _hubState.update {
            it.copy(
                selectedFilter = MediaHubFilter.ALL,
                selectedStatus = null,
                selectedGenre = null,
                searchQuery = ""
            )
        }
    }

    fun setSort(context: Context, sort: MediaHubSort) {
        if (_hubState.value.selectedSort == sort) return
        _hubState.update { it.copy(selectedSort = sort) }
        refresh(context)
    }

    fun setSearchQuery(query: String) {
        _hubState.update { it.copy(searchQuery = query) }
    }

    fun setSearchExpanded(expanded: Boolean) {
        _hubState.update {
            if (!expanded) it.copy(isSearchExpanded = false, searchQuery = "")
            else it.copy(isSearchExpanded = true)
        }
    }
}
