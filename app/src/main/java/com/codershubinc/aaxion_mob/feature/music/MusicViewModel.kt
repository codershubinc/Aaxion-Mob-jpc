package com.codershubinc.aaxion_mob.feature.music

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.UpdateTrackRequest
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Filter chips available on the Music Library screen.
 */
enum class MusicFilterTab(val label: String) {
    ALL("All"),
    FLAC("FLAC"),
    MP3("MP3"),
    RECENTLY_ADDED("Recently Added"),
    FAVORITES("Favorites"),
    OFFLINE("Offline")
}

/**
 * Aggregated library metrics shown under the Music Library heading.
 */
data class MusicLibraryStats(
    val totalTracks: Int = 0,
    val totalMinutes: Int = 0,
    val flacCount: Int = 0,
    val mp3Count: Int = 0
) {
    val hasLosslessFlac: Boolean get() = flacCount > 0

    val formattedSummary: String
        get() {
            val trackWord = if (totalTracks == 1) "track" else "tracks"
            val flacSuffix = if (hasLosslessFlac) " • Lossless FLAC" else ""
            return "$totalTracks $trackWord • $totalMinutes min$flacSuffix"
        }
}

/**
 * Computes summary counts and total listening duration for a track library.
 */
fun computeMusicStatsSummary(tracks: List<MusicTrack>): MusicLibraryStats {
    val totalMinutes = (tracks.sumOf { it.duration.coerceAtLeast(0.0) } / 60.0).roundToInt()
    val flacCount = tracks.count { it.isLosslessFlac }
    val mp3Count = tracks.count { it.codecLabel == "MP3" }
    return MusicLibraryStats(
        totalTracks = tracks.size,
        totalMinutes = totalMinutes,
        flacCount = flacCount,
        mp3Count = mp3Count
    )
}

/**
 * Pure filter pipeline combining search query and selected category chip.
 */
fun filterMusicTracks(
    tracks: List<MusicTrack>,
    query: String,
    filter: MusicFilterTab,
    favoriteIds: Set<Long>,
    offlinePaths: Set<String> = emptySet()
): List<MusicTrack> {
    val q = query.trim()
    val queryMatched = if (q.isEmpty()) {
        tracks
    } else {
        tracks.filter { track ->
            track.cleanTitle.contains(q, ignoreCase = true) ||
                track.title.contains(q, ignoreCase = true) ||
                track.artist.contains(q, ignoreCase = true) ||
                track.album.contains(q, ignoreCase = true) ||
                track.filePath.substringAfterLast('/').contains(q, ignoreCase = true)
        }
    }

    return when (filter) {
        MusicFilterTab.ALL -> queryMatched
        MusicFilterTab.FLAC -> queryMatched.filter { it.isLosslessFlac }
        MusicFilterTab.MP3 -> queryMatched.filter { it.codecLabel == "MP3" }
        MusicFilterTab.RECENTLY_ADDED -> queryMatched.sortedWith(
            compareByDescending<MusicTrack> { it.createdAt }.thenByDescending { it.id }
        )
        MusicFilterTab.FAVORITES -> queryMatched.filter { it.id in favoriteIds }
        MusicFilterTab.OFFLINE -> queryMatched.filter { it.filePath in offlinePaths }
    }
}

private val CHILL_KEYWORDS = listOf(
    "chill", "ambient", "lofi", "lo-fi", "acoustic", "piano", "night",
    "rain", "sleep", "slow", "soft", "instrumental", "dream"
)

/**
 * Builds an Ambient / Chill Mix slice from the library (up to [limit] tracks).
 */
fun selectCuratedMixTracks(tracks: List<MusicTrack>, limit: Int = 12): List<MusicTrack> {
    if (tracks.isEmpty()) return emptyList()
    val chillMatches = tracks.filter { track ->
        val haystack = "${track.title} ${track.artist} ${track.album}".lowercase()
        CHILL_KEYWORDS.any { kw -> haystack.contains(kw) }
    }
    if (chillMatches.size >= limit) return chillMatches.take(limit)
    val chillIds = chillMatches.mapTo(HashSet()) { it.id }
    val remainder = tracks
        .filter { it.id !in chillIds }
        .sortedByDescending { it.duration }
    return (chillMatches + remainder).take(limit)
}

/**
 * ViewModel managing the Aaxion Music library:
 * - Fetching music tracks from GET /api/v1/music
 * - Searching music tracks from GET /api/v1/music/search?title={query}
 * - Downloading / Adding YouTube audio via POST /api/v1/music/add?uri={url}
 * - Updating track metadata via PUT /api/v1/music/update
 * - Local filter chips, summary stats, and persisted favorites
 */
class MusicViewModel : ViewModel() {

    var tracks by mutableStateOf<List<MusicTrack>>(emptyList())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var isAddingTrack by mutableStateOf(false)
        private set

    var addStatusMessage by mutableStateOf<String?>(null)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var searchQuery by mutableStateOf("")

    var selectedFilter by mutableStateOf(MusicFilterTab.ALL)

    var favoriteTrackIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    var offlinePaths by mutableStateOf<Set<String>>(emptySet())
        private set

    private var favoritesLoaded = false

    val libraryStats by derivedStateOf { computeMusicStatsSummary(tracks) }

    val ambientMixTracks by derivedStateOf { selectCuratedMixTracks(tracks, limit = 12) }

    /**
     * Filtered tracks combining instant local filtering, chip filter, and server-fetched tracks.
     */
    val filteredTracks by derivedStateOf {
        filterMusicTracks(
            tracks = tracks,
            query = searchQuery,
            filter = selectedFilter,
            favoriteIds = favoriteTrackIds,
            offlinePaths = offlinePaths
        )
    }

    fun updateOfflinePaths(paths: Set<String>, cachedTracksFallback: List<MusicTrack> = emptyList()) {
        offlinePaths = paths
        if (tracks.isEmpty() && cachedTracksFallback.isNotEmpty()) {
            tracks = cachedTracksFallback
        }
    }

    /**
     * Loads persisted favorite track IDs once per app session.
     */
    fun loadFavorites(context: Context) {
        if (favoritesLoaded) return
        favoritesLoaded = true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        favoriteTrackIds = stored.mapNotNull { it.toLongOrNull() }.toSet()
    }

    /**
     * Toggles favorite membership in-memory (usable directly from unit tests or UI).
     */
    fun toggleFavoriteId(trackId: Long) {
        favoriteTrackIds = if (trackId in favoriteTrackIds) {
            favoriteTrackIds - trackId
        } else {
            favoriteTrackIds + trackId
        }
    }

    /**
     * Toggles favorite state for [trackId] and persists it to SharedPreferences.
     */
    fun toggleFavorite(context: Context, trackId: Long) {
        toggleFavoriteId(trackId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet(KEY_FAVORITES, favoriteTrackIds.map { it.toString() }.toSet())
            .apply()
    }

    internal fun setTracksForTest(newTracks: List<MusicTrack>) {
        tracks = newTracks
    }

    companion object {
        private const val PREFS_NAME = "aaxion_music_favorites"
        private const val KEY_FAVORITES = "favorite_track_ids"
    }

    /**
     * Fetch all music tracks in the user's library.
     */
    fun fetchTracks(
        baseUrl: String,
        token: String,
        tokenManager: TokenManager? = null,
        context: Context? = null
    ) {
        if (baseUrl.isBlank()) {
            if (context != null && tracks.isEmpty()) {
                val cached = MusicOfflineCacheManager.getInstance(context).getOfflineMusicTracks()
                if (cached.isNotEmpty()) tracks = cached
            }
            return
        }
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val apiService = Fetcher.getInstance().getService(baseUrl)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(baseUrl, token) { auth ->
                        apiService.getMusicTracks("Bearer $auth")
                    }
                } else {
                    apiService.getMusicTracks("Bearer $token")
                }

                if (response.isSuccessful) {
                    tracks = response.body() ?: emptyList()
                } else {
                    errorMessage = "Failed to load music tracks (HTTP ${response.code()})"
                    if (context != null && tracks.isEmpty()) {
                        val cached = MusicOfflineCacheManager.getInstance(context).getOfflineMusicTracks()
                        if (cached.isNotEmpty()) tracks = cached
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Connection error loading music"
                if (context != null && tracks.isEmpty()) {
                    val cached = MusicOfflineCacheManager.getInstance(context).getOfflineMusicTracks()
                    if (cached.isNotEmpty()) tracks = cached
                }
            } finally {
                isLoading = false
            }
        }
    }

    /**
     * Search tracks by title using the server endpoint.
     */
    fun searchTracks(
        baseUrl: String,
        token: String,
        query: String,
        tokenManager: TokenManager? = null
    ) {
        searchQuery = query
        if (baseUrl.isBlank() || query.isBlank()) {
            return
        }
        viewModelScope.launch {
            try {
                val apiService = Fetcher.getInstance().getService(baseUrl)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(baseUrl, token) { auth ->
                        apiService.searchMusicTracks(query, "Bearer $auth")
                    }
                } else {
                    apiService.searchMusicTracks(query, "Bearer $token")
                }

                if (response.isSuccessful) {
                    val searchResults = response.body() ?: emptyList()
                    // Merge or update list if results returned
                    if (searchResults.isNotEmpty()) {
                        val existingIds = tracks.map { it.id }.toSet()
                        val newItems = searchResults.filter { it.id !in existingIds }
                        if (newItems.isNotEmpty()) {
                            tracks = (tracks + newItems)
                        }
                    }
                }
            } catch (e: Exception) {
                // Keep local filtering fallback intact
            }
        }
    }

    /**
     * Downloads/adds a track or playlist from a YouTube URL to the server library.
     */
    fun addTrackFromUri(
        baseUrl: String,
        token: String,
        uri: String,
        tokenManager: TokenManager? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (baseUrl.isBlank() || uri.isBlank()) return
        viewModelScope.launch {
            isAddingTrack = true
            addStatusMessage = "Downloading audio from YouTube..."
            try {
                val apiService = Fetcher.getInstance().getService(baseUrl)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(baseUrl, token) { auth ->
                        apiService.addMusicTrack(uri, "Bearer $auth")
                    }
                } else {
                    apiService.addMusicTrack(uri, "Bearer $token")
                }

                if (response.isSuccessful) {
                    val body = response.body()
                    val downloaded = body?.downloaded ?: 0
                    val msg = body?.message ?: "Downloaded $downloaded track(s)"
                    addStatusMessage = msg
                    // Refresh library
                    fetchTracks(baseUrl, token, tokenManager)
                    onComplete(true, msg)
                } else {
                    val err = "Download failed (HTTP ${response.code()})"
                    addStatusMessage = err
                    onComplete(false, err)
                }
            } catch (e: Exception) {
                val err = e.message ?: "Failed to add music track"
                addStatusMessage = err
                onComplete(false, err)
            } finally {
                isAddingTrack = false
            }
        }
    }

    /**
     * Update track metadata.
     */
    fun updateTrack(
        baseUrl: String,
        token: String,
        request: UpdateTrackRequest,
        tokenManager: TokenManager? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (baseUrl.isBlank()) return
        viewModelScope.launch {
            try {
                val apiService = Fetcher.getInstance().getService(baseUrl)
                val response = if (tokenManager != null) {
                    tokenManager.withAuthRetry(baseUrl, token) { auth ->
                        apiService.updateMusicTrack(request, "Bearer $auth")
                    }
                } else {
                    apiService.updateMusicTrack(request, "Bearer $token")
                }

                if (response.isSuccessful && response.body() != null) {
                    val updated = response.body()!!
                    tracks = tracks.map { if (it.id == updated.id) updated else it }
                    onComplete(true)
                } else {
                    onComplete(false)
                }
            } catch (e: Exception) {
                onComplete(false)
            }
        }
    }
}
