package com.codershubinc.aaxion_mob.feature.music

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.UpdateTrackRequest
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
class MusicViewModel(
    internal val repository: MusicLibraryRepository = MusicLibraryRepository()
) : ViewModel() {

    val tracks: List<MusicTrack>
        get() = repository.currentSnapshot.tracks

    val isLoading: Boolean
        get() = repository.currentSnapshot.isLoading

    val isAddingTrack: Boolean
        get() = repository.currentSnapshot.isAddingTrack

    val addStatusMessage: String?
        get() = repository.currentSnapshot.addStatusMessage

    val errorMessage: String?
        get() = repository.currentSnapshot.errorMessage

    val isOfflineFallbackMode: Boolean
        get() = repository.currentSnapshot.isOfflineFallbackMode

    var searchQuery by mutableStateOf("")

    var selectedFilter by mutableStateOf(MusicFilterTab.ALL)

    val favoriteTrackIds: Set<Long>
        get() = repository.currentSnapshot.favoriteTrackIds

    val offlinePaths: Set<String>
        get() = repository.currentSnapshot.offlinePaths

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
        repository.updateOfflinePaths(paths = paths, cachedTracksFallback = cachedTracksFallback)
    }

    /**
     * Loads persisted favorite track IDs once per app session.
     */
    fun loadFavorites(context: Context) {
        repository.loadFavoritesOnce(context)
    }

    /**
     * Toggles favorite membership in-memory (usable directly from unit tests or UI).
     */
    fun toggleFavoriteId(trackId: Long) {
        repository.toggleFavoriteId(trackId)
    }

    /**
     * Toggles favorite state for [trackId] and persists it to SharedPreferences.
     */
    fun toggleFavorite(context: Context, trackId: Long) {
        repository.toggleFavorite(context, trackId)
    }

    internal fun setTracksForTest(newTracks: List<MusicTrack>) {
        repository.setTracksForTest(newTracks)
    }

    companion object {
        /**
         * ViewModel factory backed by the process-wide [MusicLibraryRepository] singleton so
         * tracks, stats, and favorites stay cached cleanly across navigation and tab switches.
         */
        fun sharedFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MusicViewModel(MusicLibraryRepository.getInstance()) as T
            }
        }
    }

    /**
     * Ensures tracks are populated from the global in-memory [MusicLibraryRepository] cache,
     * fetching from `/api/v1/music` only when empty, stale, or [forceRefresh] is requested.
     */
    fun fetchTracks(
        baseUrl: String = "",
        token: String,
        tokenManager: TokenManager? = null,
        context: Context? = null,
        forceRefresh: Boolean = false,
        isServerOnline: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.ensureTracksLoaded(
                baseUrl = baseUrl,
                token = token,
                tokenManager = tokenManager,
                context = context,
                forceRefresh = forceRefresh,
                isServerOnline = isServerOnline
            )
        }
    }

    fun activateOfflineFallback(context: Context) {
        repository.activateOfflineFallback(context)
    }

    /**
     * Search tracks by title using the server endpoint.
     */
    fun searchTracks(
        baseUrl: String = "",
        token: String,
        query: String,
        tokenManager: TokenManager? = null
    ) {
        searchQuery = query
        if (query.isBlank()) return
        viewModelScope.launch {
            repository.searchTracks(
                baseUrl = baseUrl,
                token = token,
                query = query,
                tokenManager = tokenManager
            )
        }
    }

    /**
     * Downloads/adds a track or playlist from a YouTube URL to the server library.
     */
    fun addTrackFromUri(
        baseUrl: String = "",
        token: String,
        uri: String,
        tokenManager: TokenManager? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        repository.addTrackFromUriAsync(
            baseUrl = baseUrl,
            token = token,
            uri = uri,
            tokenManager = tokenManager,
            onComplete = onComplete
        )
    }

    /**
     * Update track metadata.
     */
    fun updateTrack(
        baseUrl: String = "",
        token: String,
        request: UpdateTrackRequest,
        tokenManager: TokenManager? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = repository.updateTrack(
                baseUrl = baseUrl,
                token = token,
                request = request,
                tokenManager = tokenManager
            )
            onComplete(ok)
        }
    }
}
