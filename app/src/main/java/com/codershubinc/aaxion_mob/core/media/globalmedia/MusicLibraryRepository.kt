package com.codershubinc.aaxion_mob.core.media.globalmedia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.UpdateTrackRequest
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Immutable global snapshot of the Aaxion Music Library catalog, favorites, offline tracks, and sync state.
 */
data class MusicLibrarySnapshot(
    val tracks: List<MusicTrack> = emptyList(),
    val favoriteTrackIds: Set<Long> = emptySet(),
    val offlinePaths: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isAddingTrack: Boolean = false,
    val addStatusMessage: String? = null,
    val errorMessage: String? = null,
    val isOfflineFallbackMode: Boolean = false,
    val lastFetchedAtMs: Long = 0L,
    val lastServerUri: String = ""
)

/**
 * Global in-memory repository for the Aaxion Music Library so track catalogs, favorites,
 * and offline state survive tab switches and screen recreations without redundant `/api/v1/music` fetches.
 */
class MusicLibraryRepository(
    private val staleTtlMs: Long = DEFAULT_STALE_TTL_MS
) {
    private val lock = Any()
    private val fetchMutex = Mutex()
    private val repoScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _snapshot = MutableStateFlow(MusicLibrarySnapshot())
    val snapshot: StateFlow<MusicLibrarySnapshot> = _snapshot.asStateFlow()

    var currentSnapshot by mutableStateOf(MusicLibrarySnapshot())
        private set

    @Volatile
    private var favoritesLoaded = false

    @Volatile
    private var diskCacheHydrated = false

    private val libraryGson = Gson()

    companion object {
        private const val PREFS_NAME = "aaxion_music_favorites"
        private const val KEY_FAVORITES = "favorite_track_ids"
        private const val DISK_CACHE_FILENAME = "aaxion_music_library_cache.json"
        const val DEFAULT_STALE_TTL_MS = 2 * 60 * 1000L

        @Volatile
        private var instance: MusicLibraryRepository? = null

        fun getInstance(): MusicLibraryRepository {
            return instance ?: synchronized(this) {
                instance ?: MusicLibraryRepository().also { instance = it }
            }
        }
    }

    private inline fun updateSnapshot(transform: (MusicLibrarySnapshot) -> MusicLibrarySnapshot) {
        synchronized(lock) {
            val next = transform(currentSnapshot)
            currentSnapshot = next
            _snapshot.value = next
        }
    }

    /**
     * Returns true when cached [tracks] are populated for [serverUri] and newer than [staleTtlMs].
     */
    fun isCacheFreshFor(serverUri: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val snap = currentSnapshot
        if (snap.tracks.isEmpty() || snap.lastServerUri.isBlank()) return false
        if (!snap.lastServerUri.equals(serverUri, ignoreCase = true)) return false
        return (nowMs - snap.lastFetchedAtMs) in 0 until staleTtlMs
    }

    fun loadFavoritesOnce(context: Context) {
        if (favoritesLoaded) return
        favoritesLoaded = true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        val ids = stored.mapNotNull { it.toLongOrNull() }.toSet()
        updateSnapshot { it.copy(favoriteTrackIds = ids) }
    }

    fun toggleFavoriteId(trackId: Long): Set<Long> {
        var nextIds: Set<Long> = emptySet()
        updateSnapshot { cur ->
            nextIds = if (trackId in cur.favoriteTrackIds) {
                cur.favoriteTrackIds - trackId
            } else {
                cur.favoriteTrackIds + trackId
            }
            cur.copy(favoriteTrackIds = nextIds)
        }
        return nextIds
    }

    fun toggleFavorite(context: Context, trackId: Long) {
        val nextIds = toggleFavoriteId(trackId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet(KEY_FAVORITES, nextIds.map { it.toString() }.toSet())
            .apply()
    }

    fun updateOfflinePaths(paths: Set<String>, cachedTracksFallback: List<MusicTrack> = emptyList()) {
        updateSnapshot { cur ->
            val nextTracks = when {
                cur.isOfflineFallbackMode -> cachedTracksFallback
                cur.tracks.isEmpty() && cachedTracksFallback.isNotEmpty() -> cachedTracksFallback
                else -> cur.tracks
            }
            cur.copy(offlinePaths = paths, tracks = nextTracks)
        }
    }

    /**
     * Surfaces locally persisted offline tracks immediately when no server connection is active.
     */
    fun activateOfflineFallback(context: Context) {
        val cacheManager = MusicOfflineCacheManager.getInstance(context)
        val cached = cacheManager.getOfflineMusicTracks()
        val offlinePathKeys = cacheManager.offlineRecords.value.keys
        updateSnapshot { cur ->
            if (cached.isNotEmpty()) {
                cur.copy(
                    tracks = cached,
                    offlinePaths = offlinePathKeys,
                    isLoading = false,
                    errorMessage = null,
                    isOfflineFallbackMode = true,
                    lastFetchedAtMs = 0L
                )
            } else {
                cur.copy(
                    offlinePaths = offlinePathKeys,
                    isLoading = false,
                    isOfflineFallbackMode = cur.tracks.isEmpty()
                )
            }
        }
    }

    fun setTracksForTest(newTracks: List<MusicTrack>, serverUri: String = "", fetchedAtMs: Long = System.currentTimeMillis()) {
        updateSnapshot {
            it.copy(
                tracks = newTracks,
                lastServerUri = serverUri,
                lastFetchedAtMs = fetchedAtMs
            )
        }
    }

    /**
     * Ensures tracks are available in memory: returns cached data immediately if fresh unless
     * [forceRefresh] is true, and avoids showing full loading indicators when cached tracks exist.
     */
    suspend fun ensureTracksLoaded(
        baseUrl: String = "",
        token: String,
        tokenManager: TokenManager? = null,
        context: Context? = null,
        forceRefresh: Boolean = false,
        isServerOnline: Boolean? = null
    ) {
        val effectiveBase = if (context != null) {
            ServerHandler.getServerUri(context, fallback = baseUrl)
        } else {
            ServerHandler.resolveForRequest(baseUrl)
        }
        val offlineManager = context?.let { MusicOfflineCacheManager.getInstance(it) }

        if (effectiveBase.isBlank() || (isServerOnline == false && !forceRefresh)) {
            if (offlineManager != null) {
                val cached = offlineManager.getOfflineMusicTracks()
                if (cached.isNotEmpty() || currentSnapshot.tracks.isEmpty()) {
                    updateSnapshot { cur ->
                        cur.copy(
                            tracks = cached.ifEmpty { cur.tracks },
                            offlinePaths = offlineManager.offlineRecords.value.keys,
                            isLoading = false,
                            errorMessage = null,
                            isOfflineFallbackMode = cached.isNotEmpty(),
                            lastFetchedAtMs = 0L
                        )
                    }
                }
            }
            return
        }

        if (!forceRefresh && isCacheFreshFor(effectiveBase)) {
            return
        }

        fetchMutex.withLock {
            if (!forceRefresh && isCacheFreshFor(effectiveBase)) {
                return
            }
            if (currentSnapshot.tracks.isEmpty()) {
                val diskTracks = context?.let { readTracksDiskCache(it) }.orEmpty()
                val immediateFallback = if (diskTracks.isNotEmpty()) {
                    diskTracks
                } else {
                    offlineManager?.getOfflineMusicTracks().orEmpty()
                }
                if (immediateFallback.isNotEmpty()) {
                    updateSnapshot { cur ->
                        cur.copy(
                            tracks = immediateFallback,
                            offlinePaths = offlineManager?.offlineRecords?.value?.keys ?: cur.offlinePaths,
                            isOfflineFallbackMode = diskTracks.isEmpty() && offlineManager != null
                        )
                    }
                }
            }

            val showSpinner = currentSnapshot.tracks.isEmpty() || forceRefresh
            updateSnapshot {
                it.copy(
                    isLoading = if (showSpinner) true else it.isLoading,
                    errorMessage = null
                )
            }
            try {
                val apiService = Fetcher.getInstance().getService(effectiveBase)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(effectiveBase, token) { auth ->
                        apiService.getMusicTracks("Bearer $auth")
                    }
                } else {
                    apiService.getMusicTracks("Bearer $token")
                }

                if (response.isSuccessful) {
                    val fetched = response.body() ?: emptyList()
                    offlineManager?.syncTrackMetadataIfCached(fetched)
                    context?.let { persistTracksDiskCache(it, fetched) }
                    updateSnapshot {
                        it.copy(
                            tracks = fetched,
                            errorMessage = null,
                            isOfflineFallbackMode = false,
                            lastServerUri = effectiveBase,
                            lastFetchedAtMs = System.currentTimeMillis()
                        )
                    }
                } else {
                    val err = com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatRetrofitError(
                        response = response,
                        fallbackAction = "load_music",
                        fallbackMessage = "Failed to load music tracks"
                    )
                    val offlineFallback = offlineManager?.getOfflineMusicTracks().orEmpty()
                    updateSnapshot { cur ->
                        val useOffline = offlineFallback.isNotEmpty()
                        cur.copy(
                            errorMessage = if (useOffline) null else err,
                            tracks = if (useOffline && (cur.tracks.isEmpty() || forceRefresh || cur.isOfflineFallbackMode)) offlineFallback else cur.tracks,
                            isOfflineFallbackMode = useOffline && (cur.tracks.isEmpty() || forceRefresh || cur.isOfflineFallbackMode),
                            lastFetchedAtMs = if (useOffline) 0L else cur.lastFetchedAtMs
                        )
                    }
                }
            } catch (e: Exception) {
                val err = e.message ?: "Connection error loading music"
                val offlineFallback = offlineManager?.getOfflineMusicTracks().orEmpty()
                updateSnapshot { cur ->
                    val useOffline = offlineFallback.isNotEmpty()
                    cur.copy(
                        errorMessage = if (useOffline) null else err,
                        tracks = if (useOffline && (cur.tracks.isEmpty() || forceRefresh || cur.isOfflineFallbackMode)) offlineFallback else cur.tracks,
                        isOfflineFallbackMode = useOffline && (cur.tracks.isEmpty() || forceRefresh || cur.isOfflineFallbackMode),
                        lastFetchedAtMs = if (useOffline) 0L else cur.lastFetchedAtMs
                    )
                }
            } finally {
                updateSnapshot { it.copy(isLoading = false) }
            }
        }
    }

    private fun readTracksDiskCache(context: Context): List<MusicTrack> {
        if (diskCacheHydrated) return emptyList()
        diskCacheHydrated = true
        return runCatching {
            val file = File(context.cacheDir, DISK_CACHE_FILENAME)
            if (!file.exists() || file.length() == 0L) return emptyList()
            val listType = object : TypeToken<List<MusicTrack>>() {}.type
            libraryGson.fromJson<List<MusicTrack>>(file.readText(), listType).orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun persistTracksDiskCache(context: Context, tracks: List<MusicTrack>) {
        runCatching {
            val file = File(context.cacheDir, DISK_CACHE_FILENAME)
            val tmp = File(context.cacheDir, "$DISK_CACHE_FILENAME.tmp")
            tmp.writeText(libraryGson.toJson(tracks))
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    suspend fun searchTracks(
        baseUrl: String = "",
        token: String,
        query: String,
        tokenManager: TokenManager? = null
    ) {
        val effectiveBase = ServerHandler.resolveForRequest(baseUrl)
        if (effectiveBase.isBlank() || query.isBlank()) return
        try {
            val apiService = Fetcher.getInstance().getService(effectiveBase)
            val response = if (tokenManager != null) {
                tokenManager.withAuthRetry(effectiveBase, token) { auth ->
                    apiService.searchMusicTracks(query, "Bearer $auth")
                }
            } else {
                apiService.searchMusicTracks(query, "Bearer $token")
            }

            if (response.isSuccessful) {
                val searchResults = response.body() ?: emptyList()
                if (searchResults.isNotEmpty()) {
                    updateSnapshot { cur ->
                        val existingIds = cur.tracks.mapTo(HashSet()) { it.id }
                        val newItems = searchResults.filter { it.id !in existingIds }
                        if (newItems.isEmpty()) cur else cur.copy(tracks = cur.tracks + newItems)
                    }
                }
            }
        } catch (_: Exception) {
            // Keep local filtering fallback intact
        }
    }

    fun addTrackFromUriAsync(
        baseUrl: String = "",
        token: String,
        uri: String,
        tokenManager: TokenManager? = null,
        context: Context? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val effectiveBase = ServerHandler.resolveForRequest(baseUrl)
        if (effectiveBase.isBlank() || uri.isBlank()) return
        repoScope.launch {
            updateSnapshot {
                it.copy(isAddingTrack = true, addStatusMessage = "Downloading audio from YouTube...")
            }
            try {
                val apiService = Fetcher.getInstance().getService(effectiveBase)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(effectiveBase, token) { auth ->
                        apiService.addMusicTrack(uri, "Bearer $auth")
                    }
                } else {
                    apiService.addMusicTrack(uri, "Bearer $token")
                }

                if (response.isSuccessful) {
                    val body = response.body()
                    val downloaded = body?.downloaded ?: 0
                    val msg = body?.message ?: "Downloaded $downloaded track(s)"
                    updateSnapshot { it.copy(addStatusMessage = msg) }
                    ensureTracksLoaded(effectiveBase, token, tokenManager, context, forceRefresh = true)
                    onComplete(true, msg)
                } else {
                    val err = com.codershubinc.aaxion_mob.core.network.ApiErrorFormatter.formatRetrofitError(
                        response = response,
                        fallbackAction = "add_music",
                        fallbackMessage = "Download failed"
                    )
                    updateSnapshot { it.copy(addStatusMessage = err) }
                    onComplete(false, err)
                }
            } catch (e: Exception) {
                val err = e.message ?: "Failed to add music track"
                updateSnapshot { it.copy(addStatusMessage = err) }
                onComplete(false, err)
            } finally {
                updateSnapshot { it.copy(isAddingTrack = false) }
            }
        }
    }

    suspend fun updateTrack(
        baseUrl: String = "",
        token: String,
        request: UpdateTrackRequest,
        tokenManager: TokenManager? = null
    ): Boolean {
        val effectiveBase = ServerHandler.resolveForRequest(baseUrl)
        if (effectiveBase.isBlank()) return false
        return try {
            val apiService = Fetcher.getInstance().getService(effectiveBase)
            val response = if (tokenManager != null) {
                tokenManager.withAuthRetry(effectiveBase, token) { auth ->
                    apiService.updateMusicTrack(request, "Bearer $auth")
                }
            } else {
                apiService.updateMusicTrack(request, "Bearer $token")
            }

            if (response.isSuccessful && response.body() != null) {
                val updated = response.body()!!
                updateSnapshot { cur ->
                    cur.copy(tracks = cur.tracks.map { if (it.id == updated.id) updated else it })
                }
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun clear() {
        synchronized(lock) {
            val fresh = MusicLibrarySnapshot()
            currentSnapshot = fresh
            _snapshot.value = fresh
        }
    }

    /**
     * Looks up a track in the active in-memory library snapshot by its database [trackId].
     */
    fun findTrackById(trackId: Long): MusicTrack? =
        currentSnapshot.tracks.firstOrNull { it.id == trackId }

    /**
     * Updates the cached [subsPath] for a specific track in memory after on-demand subtitle fetching.
     */
    fun updateTrackSubsPath(trackId: Long, subsPath: String) {
        if (subsPath.isBlank()) return
        updateSnapshot { cur ->
            val hasChange = cur.tracks.any { it.id == trackId && it.subsPath != subsPath }
            if (!hasChange) cur
            else cur.copy(
                tracks = cur.tracks.map { track ->
                    if (track.id == trackId) track.copy(subsPath = subsPath) else track
                }
            )
        }
    }
}
