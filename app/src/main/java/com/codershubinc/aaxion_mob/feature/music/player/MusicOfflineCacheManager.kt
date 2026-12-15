package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Persistent record of an audio track downloaded locally for offline playback.
 */
data class OfflineMusicRecord(
    val id: Long? = null,
    val rawPath: String,
    val localFilePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val imagePath: String,
    val size: Long,
    val downloadedAtTs: Long = System.currentTimeMillis()
) {
    fun toMusicTrack(): MusicTrack = MusicTrack(
        id = id ?: rawPath.hashCode().toLong(),
        title = title,
        artist = artist,
        album = album,
        duration = durationSec,
        releaseYear = 0,
        filePath = rawPath,
        ytUri = "",
        imagePath = imagePath,
        size = size,
        createdAt = ""
    )

    fun toJson(): JSONObject = JSONObject().apply {
        if (id != null) put("id", id)
        put("rawPath", rawPath)
        put("localFilePath", localFilePath)
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("durationSec", durationSec)
        put("imagePath", imagePath)
        put("size", size)
        put("downloadedAtTs", downloadedAtTs)
    }

    companion object {
        fun fromJson(json: JSONObject): OfflineMusicRecord? {
            val rawPath = json.optString("rawPath")
            val localPath = json.optString("localFilePath")
            if (rawPath.isBlank() || localPath.isBlank()) return null
            val idVal = if (json.has("id") && !json.isNull("id")) json.optLong("id") else null
            return OfflineMusicRecord(
                id = idVal,
                rawPath = rawPath,
                localFilePath = localPath,
                title = json.optString("title", rawPath.substringAfterLast('/')),
                artist = json.optString("artist", ""),
                album = json.optString("album", ""),
                durationSec = json.optDouble("durationSec", 0.0),
                imagePath = json.optString("imagePath", ""),
                size = json.optLong("size", 0L),
                downloadedAtTs = json.optLong("downloadedAtTs", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Manages offline audio downloads inside app-private storage (`filesDir/offline_music`)
 * so cached music plays instantaneously offline and serves as fallback when off-network.
 */
class MusicOfflineCacheManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val cacheDir = File(appContext.filesDir, "offline_music").apply { mkdirs() }
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("aaxion_offline_music_cache", Context.MODE_PRIVATE)

    private val activeDownloads = HashMap<String, Job>()

    private val _offlineRecords = MutableStateFlow<Map<String, OfflineMusicRecord>>(emptyMap())
    val offlineRecords: StateFlow<Map<String, OfflineMusicRecord>> = _offlineRecords.asStateFlow()

    private val _downloadingProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadingProgress: StateFlow<Map<String, Float>> = _downloadingProgress.asStateFlow()

    init {
        loadIndex()
    }

    private fun loadIndex() {
        val raw = prefs.getString("offline_tracks_json", null) ?: return
        try {
            val arr = JSONArray(raw)
            val validMap = LinkedHashMap<String, OfflineMusicRecord>()
            var changed = false
            for (i in 0 until arr.length()) {
                val rec = OfflineMusicRecord.fromJson(arr.optJSONObject(i) ?: continue) ?: continue
                val file = File(rec.localFilePath)
                if (file.exists() && file.length() > 0L) {
                    validMap[rec.rawPath] = rec
                } else {
                    changed = true
                }
            }
            _offlineRecords.value = validMap
            if (changed) persistIndex(validMap)
        } catch (_: Exception) {
            // ignore corrupted cache metadata
        }
    }

    private fun persistIndex(map: Map<String, OfflineMusicRecord>) {
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("offline_tracks_json", arr.toString()).apply()
    }

    fun isCached(rawPath: String): Boolean {
        val rec = _offlineRecords.value[rawPath] ?: return false
        val file = File(rec.localFilePath)
        return file.exists() && file.length() > 0L
    }

    fun getOfflineMusicTracks(): List<MusicTrack> {
        return _offlineRecords.value.values
            .sortedByDescending { it.downloadedAtTs }
            .map { it.toMusicTrack() }
    }

    /**
     * Returns `file://...` URI when [rawPath] is cached on disk, otherwise returns [remoteStreamUrl].
     */
    fun resolvePlayableUriOrRemote(rawPath: String, remoteStreamUrl: String): String {
        val rec = _offlineRecords.value[rawPath] ?: return remoteStreamUrl
        val file = File(rec.localFilePath)
        return if (file.exists() && file.length() > 0L) {
            Uri.fromFile(file).toString()
        } else {
            remoteStreamUrl
        }
    }

    fun toggleOfflineTrack(track: MusicTrack, baseUrl: String, token: String) {
        val key = track.filePath
        val existingJob = synchronized(activeDownloads) { activeDownloads[key] }
        if (existingJob != null) {
            existingJob.cancel()
            synchronized(activeDownloads) { activeDownloads.remove(key) }
            _downloadingProgress.update { it - key }
            return
        }

        if (isCached(key)) {
            removeOfflineTrack(key)
        } else {
            downloadTrackOffline(track, baseUrl, token)
        }
    }

    fun downloadTrackOffline(track: MusicTrack, baseUrl: String, token: String) {
        val key = track.filePath
        val effectiveBase = ServerHandler.getServerUri(appContext, fallback = baseUrl)
        if (effectiveBase.isBlank() || isCached(key)) return

        synchronized(activeDownloads) {
            if (activeDownloads.containsKey(key)) return
            val job = scope.launch {
                val streamUrl = AaxionUrlBuilder.buildMusicStreamUrl(effectiveBase, track.id, token)
                val ext = track.filePath.substringAfterLast('.', "mp3").ifBlank { "mp3" }
                val destFile = File(cacheDir, "track_${track.id}_${key.hashCode().toUInt()}.$ext")
                val tmpFile = File(cacheDir, "${destFile.name}.tmp")

                _downloadingProgress.update { it + (key to 0.01f) }
                try {
                    val reqBuilder = Request.Builder().url(streamUrl)
                    if (token.isNotBlank()) {
                        reqBuilder.header("Authorization", "Bearer $token")
                    }
                    Fetcher.getInstance().getClient().newCall(reqBuilder.build()).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code}")
                        }
                        val body = resp.body ?: throw IllegalStateException("Empty body")
                        val totalBytes = body.contentLength()
                        var downloadedBytes = 0L

                        body.byteStream().use { input ->
                            FileOutputStream(tmpFile).use { output ->
                                val buf = ByteArray(16 * 1024)
                                var read = input.read(buf)
                                var lastReported = 0f
                                while (read != -1 && isActive) {
                                    output.write(buf, 0, read)
                                    downloadedBytes += read
                                    if (totalBytes > 0L) {
                                        val frac = (downloadedBytes.toFloat() / totalBytes).coerceIn(0.02f, 0.99f)
                                        if (frac - lastReported >= 0.05f) {
                                            lastReported = frac
                                            _downloadingProgress.update { it + (key to frac) }
                                        }
                                    }
                                    read = input.read(buf)
                                }
                            }
                        }

                        if (!isActive) {
                            tmpFile.delete()
                            return@use
                        }

                        if (destFile.exists()) destFile.delete()
                        if (!tmpFile.renameTo(destFile)) {
                            tmpFile.copyTo(destFile, overwrite = true)
                            tmpFile.delete()
                        }

                        val record = OfflineMusicRecord(
                            id = track.id,
                            rawPath = track.filePath,
                            localFilePath = destFile.absolutePath,
                            title = track.title,
                            artist = track.artist,
                            album = track.album,
                            durationSec = track.duration,
                            imagePath = track.imagePath,
                            size = destFile.length()
                        )
                        _offlineRecords.update { current ->
                            val updated = LinkedHashMap(current)
                            updated[key] = record
                            persistIndex(updated)
                            updated
                        }

                        if (track.imagePath.isNotBlank()) {
                            val artUrl = AaxionUrlBuilder.buildMusicArtworkUrl(baseUrl, track.imagePath, token)
                            PosterCacheManager.getInstance(appContext).cachePoster(artUrl)
                        }
                    }
                } catch (_: Exception) {
                    tmpFile.delete()
                } finally {
                    synchronized(activeDownloads) { activeDownloads.remove(key) }
                    _downloadingProgress.update { it - key }
                }
            }
            activeDownloads[key] = job
        }
    }

    fun removeOfflineTrack(rawPath: String) {
        val removed = _offlineRecords.value[rawPath]
        _offlineRecords.update { current ->
            val updated = LinkedHashMap(current)
            updated.remove(rawPath)
            persistIndex(updated)
            updated
        }
        removed?.let {
            runCatching { File(it.localFilePath).delete() }
        }
    }

    fun clearAll() {
        synchronized(activeDownloads) {
            activeDownloads.values.forEach { it.cancel() }
            activeDownloads.clear()
        }
        _downloadingProgress.value = emptyMap()
        _offlineRecords.value.values.forEach { runCatching { File(it.localFilePath).delete() } }
        _offlineRecords.value = emptyMap()
        prefs.edit().remove("offline_tracks_json").apply()
    }

    companion object {
        @Volatile
        private var instance: MusicOfflineCacheManager? = null

        fun getInstance(context: Context): MusicOfflineCacheManager {
            return instance ?: synchronized(this) {
                instance ?: MusicOfflineCacheManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
