package com.codershubinc.aaxion_mob.core.media

import android.content.Context
import android.content.SharedPreferences
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Metadata representation of a recently played audio or video item.
 */
data class RecentMediaItem(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val rawPath: String,
    val isVideo: Boolean,
    val isAudio: Boolean,
    val durationMs: Long = 0L,
    val progressMs: Long = 0L,
    val artworkUrl: String? = null,
    val size: Long = 0L,
    val lastPlayedTs: Long = System.currentTimeMillis()
) {
    val formattedProgress: String
        get() = if (progressMs > 0) formatTimeMs(progressMs) else ""

    val formattedDuration: String
        get() = if (durationMs > 0) formatTimeMs(durationMs) else ""

    fun toFileItem(): FileItem {
        return FileItem(
            name = title,
            isDir = false,
            size = size,
            path = rawPath,
            rawPath = rawPath
        )
    }

    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("title", title)
            put("subtitle", subtitle)
            put("rawPath", rawPath)
            put("isVideo", isVideo)
            put("isAudio", isAudio)
            put("durationMs", durationMs)
            put("progressMs", progressMs)
            if (artworkUrl != null) put("artworkUrl", artworkUrl)
            put("size", size)
            put("lastPlayedTs", lastPlayedTs)
        }
    }

    companion object {
        fun fromJson(json: JSONObject): RecentMediaItem? {
            val rawPath = json.optString("rawPath")
            if (rawPath.isBlank()) return null
            return RecentMediaItem(
                id = json.optString("id", rawPath),
                title = json.optString("title", rawPath.substringAfterLast('/')),
                subtitle = json.optString("subtitle", ""),
                rawPath = rawPath,
                isVideo = json.optBoolean("isVideo", false),
                isAudio = json.optBoolean("isAudio", true),
                durationMs = json.optLong("durationMs", 0L),
                progressMs = json.optLong("progressMs", 0L),
                artworkUrl = if (json.has("artworkUrl")) json.optString("artworkUrl") else null,
                size = json.optLong("size", 0L),
                lastPlayedTs = json.optLong("lastPlayedTs", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Lightweight persisted snapshot of a track inside a saved audio playback queue.
 */
data class SavedAudioQueueTrack(
    val id: Long? = null,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val imagePath: String = "",
    val artworkUrl: String? = null,
    val rawPath: String,
    val size: Long = 0L,
    val isLibraryTrack: Boolean = true
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            if (id != null) put("id", id)
            put("title", title)
            put("artist", artist)
            put("album", album)
            put("durationMs", durationMs)
            put("imagePath", imagePath)
            if (artworkUrl != null) put("artworkUrl", artworkUrl)
            put("rawPath", rawPath)
            put("size", size)
            put("isLibraryTrack", isLibraryTrack)
        }
    }

    companion object {
        fun fromJson(json: JSONObject): SavedAudioQueueTrack? {
            val rawPath = json.optString("rawPath")
            if (rawPath.isBlank()) return null
            val idVal = if (json.has("id") && !json.isNull("id")) json.optLong("id") else null
            return SavedAudioQueueTrack(
                id = idVal,
                title = json.optString("title", rawPath.substringAfterLast('/')),
                artist = json.optString("artist", ""),
                album = json.optString("album", ""),
                durationMs = json.optLong("durationMs", 0L),
                imagePath = json.optString("imagePath", ""),
                artworkUrl = if (json.has("artworkUrl") && !json.isNull("artworkUrl")) {
                    json.optString("artworkUrl").takeIf { it.isNotBlank() }
                } else null,
                rawPath = rawPath,
                size = json.optLong("size", 0L),
                isLibraryTrack = json.optBoolean("isLibraryTrack", idVal != null)
            )
        }
    }
}

/**
 * Persistent snapshot of the user's active audio queue, active track index, and timestamp
 * so Continue Playing restores the queue right where playback left off.
 */
data class SavedAudioQueueSession(
    val queueLabel: String = "Music Queue",
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffled: Boolean = false,
    val items: List<SavedAudioQueueTrack> = emptyList(),
    val updatedAtTs: Long = System.currentTimeMillis()
) {
    val activeTrack: SavedAudioQueueTrack?
        get() = items.getOrNull(currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))

    fun toJson(): JSONObject {
        val arr = JSONArray()
        items.take(250).forEach { arr.put(it.toJson()) }
        return JSONObject().apply {
            put("queueLabel", queueLabel)
            put("currentIndex", currentIndex)
            put("positionMs", positionMs)
            put("durationMs", durationMs)
            put("isShuffled", isShuffled)
            put("updatedAtTs", updatedAtTs)
            put("items", arr)
        }
    }

    companion object {
        fun fromJson(json: JSONObject): SavedAudioQueueSession? {
            val arr = json.optJSONArray("items") ?: return null
            val list = mutableListOf<SavedAudioQueueTrack>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                SavedAudioQueueTrack.fromJson(obj)?.let { list.add(it) }
            }
            if (list.isEmpty()) return null
            val idx = json.optInt("currentIndex", 0).coerceIn(0, list.size - 1)
            return SavedAudioQueueSession(
                queueLabel = json.optString("queueLabel", "Music Queue"),
                currentIndex = idx,
                positionMs = json.optLong("positionMs", 0L).coerceAtLeast(0L),
                durationMs = json.optLong("durationMs", 0L).coerceAtLeast(0L),
                isShuffled = json.optBoolean("isShuffled", false),
                items = list,
                updatedAtTs = json.optLong("updatedAtTs", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Manages persistent storage and reactive updates for recently played media items
 * and the active resumable audio queue session.
 */
class RecentPlaybackManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("aaxion_recent_media_history", Context.MODE_PRIVATE)

    private val _recentItems = MutableStateFlow<List<RecentMediaItem>>(emptyList())
    val recentItems: StateFlow<List<RecentMediaItem>> = _recentItems.asStateFlow()

    private val _savedAudioQueue = MutableStateFlow<SavedAudioQueueSession?>(null)
    val savedAudioQueue: StateFlow<SavedAudioQueueSession?> = _savedAudioQueue.asStateFlow()

    init {
        loadItems()
        loadSavedAudioQueue()
    }

    private fun loadItems() {
        val raw = prefs.getString("recent_list", null) ?: return
        try {
            val array = JSONArray(raw)
            val list = mutableListOf<RecentMediaItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                RecentMediaItem.fromJson(obj)?.takeIf { it.isVideo }?.let { list.add(it) }
            }
            _recentItems.value = list
        } catch (e: Exception) {
            // ignore malformed data
        }
    }

    private fun loadSavedAudioQueue() {
        val raw = prefs.getString("saved_audio_queue_session", null) ?: return
        try {
            _savedAudioQueue.value = SavedAudioQueueSession.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            // ignore malformed data
        }
    }

    private fun persistItems(items: List<RecentMediaItem>) {
        val safeItems = items.take(30).map { item ->
            val sanitizedArt = VideoPlaybackMeta.sanitizeArtworkHint(item.artworkUrl).ifBlank { null }
            item.copy(artworkUrl = sanitizedArt)
        }
        val array = JSONArray()
        safeItems.forEach { array.put(it.toJson()) }
        prefs.edit().putString("recent_list", array.toString()).apply()
        _recentItems.value = safeItems
    }

    fun saveAudioQueueSession(session: SavedAudioQueueSession) {
        if (session.items.isEmpty()) return
        val normalized = session.copy(
            currentIndex = session.currentIndex.coerceIn(0, session.items.size - 1),
            items = session.items.take(250),
            updatedAtTs = System.currentTimeMillis()
        )
        prefs.edit().putString("saved_audio_queue_session", normalized.toJson().toString()).apply()
        _savedAudioQueue.value = normalized
    }

    fun updateAudioQueueProgress(index: Int, positionMs: Long, durationMs: Long = 0L) {
        val existing = _savedAudioQueue.value ?: return
        if (existing.items.isEmpty()) return
        val safeIdx = index.coerceIn(0, existing.items.size - 1)
        val resolvedDur = if (durationMs > 0L) durationMs else existing.durationMs
        val updated = existing.copy(
            currentIndex = safeIdx,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = resolvedDur,
            updatedAtTs = System.currentTimeMillis()
        )
        prefs.edit().putString("saved_audio_queue_session", updated.toJson().toString()).apply()
        _savedAudioQueue.value = updated
    }

    fun clearAudioQueueSession() {
        prefs.edit().remove("saved_audio_queue_session").apply()
        _savedAudioQueue.value = null
    }

    fun recordPlayback(item: RecentMediaItem) {
        if (!item.isVideo) return
        val current = _recentItems.value.toMutableList()
        current.removeAll { it.rawPath == item.rawPath }
        current.add(0, item.copy(lastPlayedTs = System.currentTimeMillis()))
        persistItems(current)
    }

    fun updateProgress(rawPath: String, positionMs: Long, durationMs: Long = 0L) {
        val current = _recentItems.value.toMutableList()
        val index = current.indexOfFirst { it.rawPath == rawPath }
        if (index != -1) {
            val old = current[index]
            val updated = old.copy(
                progressMs = positionMs,
                durationMs = if (durationMs > 0) durationMs else old.durationMs,
                lastPlayedTs = System.currentTimeMillis()
            )
            current[index] = updated
            persistItems(current)
        }
    }

    fun removeItem(rawPath: String) {
        val current = _recentItems.value.toMutableList()
        current.removeAll { it.rawPath == rawPath }
        persistItems(current)
        runCatching { MusicStatsDb.getInstance(appContext).addPlaybackTombstone(rawPath) }
    }

    /**
     * Applies a server-synced [VideoPlaybackMeta] snapshot using LWW (`updatedAtMs > local`)
     * without overwriting active playback positions with 0ms stubs.
     */
    fun applyRemotePlaybackItem(remote: VideoPlaybackMeta) {
        if (remote.rawPath.isBlank()) return
        val db = VideoMetadataCacheDb.getInstance(appContext)
        val localDb = db.get(remote.rawPath)
        val localTs = localDb?.lastWatchedTs ?: 0L
        val localPos = localDb?.positionMs ?: 0L
        if (!VideoPlaybackMeta.shouldAcceptRemoteProgress(
                localPositionMs = localPos,
                localUpdatedAtMs = localTs,
                remotePositionMs = remote.positionMs,
                remoteUpdatedAtMs = remote.lastWatchedTs,
                remoteIsWatched = remote.isWatched
            )
        ) {
            return
        }

        db.upsert(remote.copy(dirty = false), allowZeroOverwrite = remote.isWatched)

        if (!remote.mediaType.equals("audio", ignoreCase = true)) {
            val current = _recentItems.value.toMutableList()
            val idx = current.indexOfFirst { it.rawPath == remote.rawPath }
            val updatedItem = RecentMediaItem(
                id = remote.rawPath,
                title = remote.title.ifBlank { remote.rawPath.substringAfterLast('/') },
                subtitle = remote.subtitle,
                rawPath = remote.rawPath,
                isVideo = true,
                isAudio = false,
                durationMs = remote.durationMs,
                progressMs = remote.positionMs,
                artworkUrl = VideoPlaybackMeta.sanitizeArtworkHint(remote.artworkHint).ifBlank { null },
                size = remote.fileSize,
                lastPlayedTs = remote.lastWatchedTs
            )
            if (idx >= 0) {
                current[idx] = updatedItem
            } else {
                current.add(0, updatedItem)
            }
            persistItems(current.sortedByDescending { it.lastPlayedTs })
        }
    }

    fun clearAll() {
        prefs.edit()
            .remove("recent_list")
            .remove("saved_audio_queue_session")
            .apply()
        _recentItems.value = emptyList()
        _savedAudioQueue.value = null
    }

    /**
     * Refreshes all recent items against SQLite caches (VideoMetadataCacheDb and OmdbMetadataCacheDb)
     * to keep progress, duration, and poster artwork completely updated.
     */
    fun refreshFromCache(context: Context) {
        val videoDb = com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb.getInstance(context)
        val omdbDb = com.codershubinc.aaxion_mob.core.data.OmdbMetadataCacheDb.getInstance(context)
        val current = _recentItems.value.toMutableList()
        var changed = false
        for (i in current.indices) {
            val item = current[i]
            var updated = item
            if (item.isVideo) {
                val cached = videoDb.get(item.rawPath)
                if (cached != null) {
                    val newPos = if (cached.positionMs > 0L) cached.positionMs else item.progressMs
                    val newDur = if (cached.durationMs > 0L) cached.durationMs else item.durationMs
                    if (newPos != item.progressMs || newDur != item.durationMs) {
                        updated = updated.copy(progressMs = newPos, durationMs = newDur)
                        changed = true
                    }
                }
                if (updated.artworkUrl.isNullOrBlank()) {
                    val info = com.codershubinc.aaxion_mob.core.media.MediaTitleParser.parse(item.title)
                    val omdb = omdbDb.getForMedia(info, item.rawPath)
                    if (omdb != null && omdb.posterUrl.isNotBlank()) {
                        updated = updated.copy(artworkUrl = omdb.posterUrl)
                        changed = true
                    }
                }
            }
            if (updated != item) {
                current[i] = updated
            }
        }
        if (changed) {
            persistItems(current)
        }
    }

    companion object {
        @Volatile
        private var instance: RecentPlaybackManager? = null

        fun getInstance(context: Context): RecentPlaybackManager {
            return instance ?: synchronized(this) {
                instance ?: RecentPlaybackManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
