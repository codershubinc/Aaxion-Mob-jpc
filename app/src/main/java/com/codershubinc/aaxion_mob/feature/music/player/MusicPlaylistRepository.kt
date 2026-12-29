package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import android.content.SharedPreferences
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueTrack
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * User-created persistent music playlist.
 */
data class MusicPlaylist(
    val id: String,
    val name: String,
    val items: List<SavedAudioQueueTrack>,
    val createdAtTs: Long = System.currentTimeMillis()
) {
    val totalMinutes: Int
        get() = ((items.sumOf { it.durationMs }.coerceAtLeast(0L)) / 60_000L).toInt()

    fun toMusicTracks(): List<MusicTrack> {
        return items.map { item ->
            MusicTrack(
                id = item.id ?: item.rawPath.hashCode().toLong(),
                title = item.title,
                artist = item.artist,
                album = item.album,
                duration = item.durationMs / 1000.0,
                releaseYear = 0,
                filePath = item.rawPath,
                ytUri = "",
                imagePath = item.imagePath,
                size = item.size,
                createdAt = ""
            )
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdAtTs", createdAtTs)
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        put("items", arr)
    }

    companion object {
        fun fromJson(json: JSONObject): MusicPlaylist? {
            val id = json.optString("id")
            val name = json.optString("name")
            val arr = json.optJSONArray("items") ?: return null
            if (id.isBlank() || name.isBlank()) return null
            val list = mutableListOf<SavedAudioQueueTrack>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                SavedAudioQueueTrack.fromJson(obj)?.let { list.add(it) }
            }
            return MusicPlaylist(
                id = id,
                name = name,
                items = list,
                createdAtTs = json.optLong("createdAtTs", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Converts a [MusicTrack] list into lightweight [SavedAudioQueueTrack] entries for playlists.
 */
fun musicTracksToSavedItems(tracks: List<MusicTrack>): List<SavedAudioQueueTrack> {
    return tracks.map { track ->
        SavedAudioQueueTrack(
            id = track.id,
            title = track.cleanTitle,
            artist = track.displayArtist,
            album = track.album,
            durationMs = (track.duration * 1000.0).toLong().coerceAtLeast(0L),
            imagePath = track.imagePath,
            artworkUrl = null,
            rawPath = track.filePath,
            size = track.size,
            isLibraryTrack = true
        )
    }
}

/**
 * Manages persisted custom user playlists in `SharedPreferences`.
 */
class MusicPlaylistRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("aaxion_music_playlists", Context.MODE_PRIVATE)

    private val _playlists = MutableStateFlow<List<MusicPlaylist>>(emptyList())
    val playlists: StateFlow<List<MusicPlaylist>> = _playlists.asStateFlow()

    init {
        loadPlaylists()
    }

    private fun loadPlaylists() {
        val raw = prefs.getString("playlists_json", null) ?: return
        try {
            val arr = JSONArray(raw)
            val parsed = mutableListOf<MusicPlaylist>()
            for (i in 0 until arr.length()) {
                MusicPlaylist.fromJson(arr.optJSONObject(i) ?: continue)?.let { parsed.add(it) }
            }
            _playlists.value = parsed
        } catch (_: Exception) {
            // ignore corrupted storage
        }
    }

    private fun persist(list: List<MusicPlaylist>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("playlists_json", arr.toString()).apply()
    }

    fun createPlaylist(
        name: String,
        initialItems: List<SavedAudioQueueTrack>
    ): MusicPlaylist? {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || initialItems.isEmpty()) return null
        val playlist = MusicPlaylist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            items = initialItems.take(250)
        )
        _playlists.update { current ->
            val updated = listOf(playlist) + current
            persist(updated)
            updated
        }
        return playlist
    }

    fun addTrackToPlaylist(playlistId: String, item: SavedAudioQueueTrack) {
        _playlists.update { current ->
            val updated = current.map { playlist ->
                if (playlist.id != playlistId) playlist
                else if (playlist.items.any { it.rawPath == item.rawPath }) playlist
                else playlist.copy(items = (playlist.items + item).take(250))
            }
            persist(updated)
            updated
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, rawPath: String) {
        _playlists.update { current ->
            val updated = current.map { playlist ->
                if (playlist.id != playlistId) playlist
                else playlist.copy(items = playlist.items.filterNot { it.rawPath == rawPath })
            }
            persist(updated)
            updated
        }
    }

    fun deletePlaylist(playlistId: String) {
        _playlists.update { current ->
            val updated = current.filterNot { it.id == playlistId }
            persist(updated)
            updated
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _playlists.update { current ->
            val updated = current.map { pl ->
                if (pl.id == playlistId) pl.copy(name = clean) else pl
            }
            persist(updated)
            updated
        }
    }

    companion object {
        @Volatile
        private var instance: MusicPlaylistRepository? = null

        fun getInstance(context: Context): MusicPlaylistRepository {
            return instance ?: synchronized(this) {
                instance ?: MusicPlaylistRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
