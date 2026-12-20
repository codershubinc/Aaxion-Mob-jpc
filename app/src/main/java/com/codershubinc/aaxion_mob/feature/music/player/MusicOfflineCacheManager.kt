package com.codershubinc.aaxion_mob.feature.music.player

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.AuthInterceptor
import com.codershubinc.aaxion_mob.core.network.Fetcher
import com.codershubinc.aaxion_mob.core.server.ServerHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent record of an audio track downloaded locally for offline playback,
 * retaining full [MusicTrack] metadata and local artwork file path.
 */
data class OfflineMusicRecord(
    val id: Long? = null,
    val rawPath: String,
    val localFilePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val releaseYear: Int = 0,
    val ytUri: String = "",
    val imagePath: String,
    val subsPath: String = "",
    val size: Long,
    val createdAt: String = "",
    val localArtworkPath: String = "",
    val downloadedAtTs: Long = System.currentTimeMillis()
) {
    fun toMusicTrack(): MusicTrack = MusicTrack(
        id = id ?: rawPath.hashCode().toLong(),
        title = title,
        artist = artist,
        album = album,
        duration = durationSec,
        releaseYear = releaseYear,
        filePath = rawPath,
        ytUri = ytUri,
        imagePath = imagePath,
        subsPath = subsPath,
        size = size,
        createdAt = createdAt
    )

    fun toJsonString(): String = OFFLINE_GSON.toJson(this)

    fun toJson(): JSONObject = JSONObject().apply {
        if (id != null) put("id", id)
        put("rawPath", rawPath)
        put("localFilePath", localFilePath)
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("durationSec", durationSec)
        put("releaseYear", releaseYear)
        put("ytUri", ytUri)
        put("imagePath", imagePath)
        put("subsPath", subsPath)
        put("size", size)
        put("createdAt", createdAt)
        put("localArtworkPath", localArtworkPath)
        put("downloadedAtTs", downloadedAtTs)
    }

    companion object {
        private val OFFLINE_GSON = Gson()
        private val RECORD_LIST_TYPE = TypeToken.getParameterized(List::class.java, OfflineMusicRecord::class.java).type

        fun fromMusicTrack(
            track: MusicTrack,
            localFilePath: String,
            size: Long = track.size,
            localArtworkPath: String = "",
            downloadedAtTs: Long = System.currentTimeMillis()
        ): OfflineMusicRecord = OfflineMusicRecord(
            id = track.id,
            rawPath = track.filePath,
            localFilePath = localFilePath,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationSec = track.duration,
            releaseYear = track.releaseYear,
            ytUri = track.ytUri,
            imagePath = track.imagePath,
            subsPath = track.subsPath,
            size = size,
            createdAt = track.createdAt,
            localArtworkPath = localArtworkPath,
            downloadedAtTs = downloadedAtTs
        )

        fun toJsonArrayString(records: Collection<OfflineMusicRecord>): String =
            OFFLINE_GSON.toJson(records.toList())

        fun fromJsonArrayString(raw: String): List<OfflineMusicRecord> {
            return runCatching {
                OFFLINE_GSON.fromJson<List<OfflineMusicRecord>>(raw, RECORD_LIST_TYPE).orEmpty()
            }.getOrElse { emptyList() }
        }

        fun fromJsonString(raw: String): OfflineMusicRecord? {
            return runCatching {
                val parsed = OFFLINE_GSON.fromJson(raw, OfflineMusicRecord::class.java)
                if (parsed == null || parsed.rawPath.isBlank() || parsed.localFilePath.isBlank()) null else parsed
            }.getOrNull()
        }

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
                releaseYear = json.optInt("releaseYear", 0),
                ytUri = json.optString("ytUri", ""),
                imagePath = json.optString("imagePath", ""),
                subsPath = json.optString("subsPath", ""),
                size = json.optLong("size", 0L),
                createdAt = json.optString("createdAt", ""),
                localArtworkPath = json.optString("localArtworkPath", ""),
                downloadedAtTs = json.optLong("downloadedAtTs", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Live progress state for one-tap "Download All Music" batch caching.
 */
data class OfflineBatchDownloadState(
    val isRunning: Boolean = false,
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val failedCount: Int = 0,
    val currentTrackTitle: String? = null
)

/**
 * Computes total bytes consumed by cached media files in [directory], excluding active `.tmp` staging files.
 */
internal fun computeMusicCacheBytes(directory: File): Long {
    if (!directory.exists()) return 0L
    return directory.walkTopDown()
        .filter { it.isFile && !it.name.endsWith(".tmp") }
        .sumOf { it.length().coerceAtLeast(0L) }
}

/**
 * Manages offline audio downloads inside app-private storage (`filesDir/music`)
 * so cached music plays instantaneously offline and serves as fallback when off-network.
 */
class MusicOfflineCacheManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val cacheDir = File(appContext.filesDir, MUSIC_CACHE_DIR_NAME).apply { mkdirs() }
    private val artworkDir = File(cacheDir, MusicArtworkCache.ARTWORK_SUBDIR).apply { mkdirs() }
    private val legacyCacheDir = File(appContext.filesDir, LEGACY_CACHE_DIR_NAME)
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("aaxion_offline_music_cache", Context.MODE_PRIVATE)

    private val activeDownloads = HashMap<String, Job>()
    private var batchDownloadJob: Job? = null
    private val inFlightArtwork = ConcurrentHashMap.newKeySet<String>()
    private val cachedArtworkNames = ConcurrentHashMap.newKeySet<String>()

    private val _offlineRecords = MutableStateFlow<Map<String, OfflineMusicRecord>>(emptyMap())
    val offlineRecords: StateFlow<Map<String, OfflineMusicRecord>> = _offlineRecords.asStateFlow()

    private val _downloadingProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadingProgress: StateFlow<Map<String, Float>> = _downloadingProgress.asStateFlow()

    private val _batchDownloadState = MutableStateFlow(OfflineBatchDownloadState())
    val batchDownloadState: StateFlow<OfflineBatchDownloadState> = _batchDownloadState.asStateFlow()

    private val _cacheStorageBytes = MutableStateFlow(0L)
    val cacheStorageBytes: StateFlow<Long> = _cacheStorageBytes.asStateFlow()

    init {
        loadIndex()
    }

    private fun refreshStorageSize() {
        _cacheStorageBytes.value = computeMusicCacheBytes(cacheDir)
    }

    private fun indexCachedArtworkNames() {
        cachedArtworkNames.clear()
        artworkDir.listFiles()?.forEach { file ->
            if (file.isFile && file.length() > 0L && !file.name.endsWith(".tmp")) {
                cachedArtworkNames.add(file.name)
            }
        }
    }

    fun getCacheRelativePath(): String = "/$MUSIC_CACHE_DIR_NAME"

    private fun loadIndex() {
        val raw = prefs.getString("offline_tracks_json", null)
        if (raw == null) {
            refreshStorageSize()
            return
        }
        try {
            val records = if (raw.trimStart().startsWith("[")) {
                OfflineMusicRecord.fromJsonArrayString(raw).ifEmpty {
                    val arr = JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            OfflineMusicRecord.fromJson(arr.optJSONObject(i) ?: continue)?.let(::add)
                        }
                    }
                }
            } else emptyList()
            val validMap = LinkedHashMap<String, OfflineMusicRecord>()
            var changed = false
            for (parsed in records) {
                var file = File(parsed.localFilePath)
                var effectiveRecord = parsed
                // Migrate any legacy downloads from filesDir/offline_music to filesDir/music
                if (file.exists() && file.parentFile?.absolutePath == legacyCacheDir.absolutePath) {
                    val migratedFile = File(cacheDir, file.name)
                    if (migratedFile.exists() || file.renameTo(migratedFile) || runCatching {
                            file.copyTo(migratedFile, overwrite = true)
                            file.delete()
                            true
                        }.getOrDefault(false)
                    ) {
                        file = migratedFile
                        effectiveRecord = parsed.copy(localFilePath = migratedFile.absolutePath)
                        changed = true
                    }
                }
                if (file.exists() && file.length() > 0L) {
                    if (effectiveRecord.localArtworkPath.isBlank() && effectiveRecord.imagePath.isNotBlank()) {
                        val artName = MusicArtworkCache.fileNameFor(effectiveRecord.imagePath)
                        if (artName.isNotBlank()) {
                            val artFile = File(artworkDir, artName)
                            if (artFile.exists() && artFile.length() > 0L) {
                                effectiveRecord = effectiveRecord.copy(localArtworkPath = artFile.absolutePath)
                                changed = true
                            }
                        }
                    }
                    validMap[effectiveRecord.rawPath] = effectiveRecord
                } else {
                    changed = true
                }
            }
            if (legacyCacheDir.exists() && legacyCacheDir.listFiles().isNullOrEmpty()) {
                runCatching { legacyCacheDir.delete() }
            }
            _offlineRecords.value = validMap
            if (changed) persistIndex(validMap)
        } catch (_: Exception) {
            // ignore corrupted cache metadata
        } finally {
            indexCachedArtworkNames()
            refreshStorageSize()
        }
    }

    private fun persistIndex(map: Map<String, OfflineMusicRecord>) {
        prefs.edit().putString("offline_tracks_json", OfflineMusicRecord.toJsonArrayString(map.values)).apply()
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
                try {
                    downloadTrackToDisk(track, effectiveBase, token)
                } finally {
                    synchronized(activeDownloads) { activeDownloads.remove(key) }
                }
            }
            activeDownloads[key] = job
        }
    }

    /**
     * One-tap batch offline downloader: saves audio files, full [MusicTrack] metadata records,
     * and cover artwork files into `filesDir/music/` with bounded concurrency.
     */
    fun downloadAllOffline(
        tracks: List<MusicTrack>,
        baseUrl: String,
        token: String,
        onComplete: ((completed: Int, failed: Int) -> Unit)? = null
    ) {
        val effectiveBase = ServerHandler.getServerUri(appContext, fallback = baseUrl)
        if (effectiveBase.isBlank() || tracks.isEmpty()) return

        val uniqueTracks = tracks.distinctBy { it.filePath }
        val priorJob = synchronized(activeDownloads) { batchDownloadJob }
        priorJob?.cancel()

        val job = scope.launch {
            val alreadyCachedCount = uniqueTracks.count { isCached(it.filePath) }
            val pending = uniqueTracks.filterNot { isCached(it.filePath) }

            var completed = alreadyCachedCount
            var failed = 0
            _batchDownloadState.value = OfflineBatchDownloadState(
                isRunning = true,
                totalCount = uniqueTracks.size,
                completedCount = completed,
                failedCount = 0,
                currentTrackTitle = pending.firstOrNull()?.cleanTitle
            )

            // Backfill artwork & full metadata for already-cached tracks without duplicating audio
            uniqueTracks.filter { isCached(it.filePath) }.forEach { track ->
                ensureMetadataAndArtworkSaved(track, effectiveBase, token)
            }

            if (pending.isEmpty()) {
                _batchDownloadState.value = OfflineBatchDownloadState()
                onComplete?.invoke(uniqueTracks.size, 0)
                return@launch
            }

            val semaphore = Semaphore(BATCH_DOWNLOAD_CONCURRENCY)
            try {
                coroutineScope {
                    pending.map { track ->
                        async {
                            semaphore.withPermit {
                                if (!isActive) return@withPermit
                                _batchDownloadState.update { cur ->
                                    cur.copy(currentTrackTitle = track.cleanTitle)
                                }
                                val ok = downloadTrackToDisk(track, effectiveBase, token)
                                synchronized(this@MusicOfflineCacheManager) {
                                    if (ok) completed++ else failed++
                                    _batchDownloadState.update { cur ->
                                        cur.copy(
                                            completedCount = completed,
                                            failedCount = failed
                                        )
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                val thisJob = currentCoroutineContext()[Job]
                synchronized(activeDownloads) {
                    if (batchDownloadJob == thisJob) {
                        batchDownloadJob = null
                    }
                }
                _batchDownloadState.value = OfflineBatchDownloadState()
                onComplete?.invoke(completed, failed)
            }
        }

        synchronized(activeDownloads) {
            batchDownloadJob = job
        }
    }

    fun cancelAllDownloads() {
        synchronized(activeDownloads) {
            batchDownloadJob?.cancel()
            batchDownloadJob = null
            activeDownloads.values.forEach { it.cancel() }
            activeDownloads.clear()
        }
        _downloadingProgress.value = emptyMap()
        _batchDownloadState.value = OfflineBatchDownloadState()
    }

    /**
     * Updates stored [OfflineMusicRecord] metadata and backfills artwork for already-cached tracks.
     */
    fun syncTrackMetadataIfCached(tracks: List<MusicTrack>) {
        if (tracks.isEmpty()) return
        val existing = _offlineRecords.value
        if (existing.isEmpty()) return
        var mutated = false
        val updated = LinkedHashMap(existing)
        tracks.forEach { track ->
            val current = updated[track.filePath] ?: return@forEach
            if (current.title != track.title ||
                current.artist != track.artist ||
                current.album != track.album ||
                current.releaseYear != track.releaseYear ||
                current.ytUri != track.ytUri ||
                current.imagePath != track.imagePath ||
                current.subsPath != track.subsPath ||
                current.createdAt != track.createdAt
            ) {
                updated[track.filePath] = OfflineMusicRecord.fromMusicTrack(
                    track = track,
                    localFilePath = current.localFilePath,
                    size = current.size.takeIf { it > 0L } ?: track.size,
                    localArtworkPath = current.localArtworkPath,
                    downloadedAtTs = current.downloadedAtTs
                )
                mutated = true
            }
        }
        if (mutated) {
            _offlineRecords.value = updated
            persistIndex(updated)
        }
    }

    private fun ensureMetadataAndArtworkSaved(track: MusicTrack, effectiveBase: String, token: String) {
        val current = _offlineRecords.value[track.filePath] ?: return
        var savedArtPath = current.localArtworkPath
        if (track.imagePath.isNotBlank() && (savedArtPath.isBlank() || !File(savedArtPath).exists())) {
            val artUrl = AaxionUrlBuilder.buildMusicArtworkUrl(effectiveBase, track.imagePath, token)
            savedArtPath = persistUsedArtworkBlocking(artUrl)?.absolutePath.orEmpty()
        }
        val nextRecord = OfflineMusicRecord.fromMusicTrack(
            track = track,
            localFilePath = current.localFilePath,
            size = current.size.takeIf { it > 0L } ?: track.size,
            localArtworkPath = savedArtPath,
            downloadedAtTs = current.downloadedAtTs
        )
        if (nextRecord != current) {
            _offlineRecords.update { map ->
                val updated = LinkedHashMap(map)
                updated[track.filePath] = nextRecord
                persistIndex(updated)
                updated
            }
        }
    }

    private suspend fun downloadTrackToDisk(
        track: MusicTrack,
        effectiveBase: String,
        token: String
    ): Boolean {
        val key = track.filePath
        if (isCached(key)) return true
        val streamUrl = AaxionUrlBuilder.buildMusicStreamUrl(effectiveBase, track.id, token)
        val ext = track.filePath.substringAfterLast('.', "mp3").ifBlank { "mp3" }
        val destFile = File(cacheDir, "track_${track.id}_${key.hashCode().toUInt()}.$ext")
        val tmpFile = File(cacheDir, "${destFile.name}.tmp")

        _downloadingProgress.update { it + (key to 0.01f) }
        return try {
            val reqBuilder = Request.Builder().url(streamUrl)
            if (token.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            val ctx = currentCoroutineContext()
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
                        while (read != -1 && ctx.isActive) {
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

                if (!ctx.isActive) {
                    tmpFile.delete()
                    return@use false
                }

                if (destFile.exists()) destFile.delete()
                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.copyTo(destFile, overwrite = true)
                    tmpFile.delete()
                }

                val savedArtPath = if (track.imagePath.isNotBlank()) {
                    val artUrl = AaxionUrlBuilder.buildMusicArtworkUrl(effectiveBase, track.imagePath, token)
                    persistUsedArtworkBlocking(artUrl)?.absolutePath.orEmpty()
                } else {
                    ""
                }

                val record = OfflineMusicRecord.fromMusicTrack(
                    track = track,
                    localFilePath = destFile.absolutePath,
                    size = destFile.length(),
                    localArtworkPath = savedArtPath
                )
                _offlineRecords.update { current ->
                    val updated = LinkedHashMap(current)
                    updated[key] = record
                    persistIndex(updated)
                    updated
                }
                refreshStorageSize()
                true
            }
        } catch (_: Exception) {
            tmpFile.delete()
            false
        } finally {
            _downloadingProgress.update { it - key }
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
        refreshStorageSize()
    }

    fun clearAll() {
        synchronized(activeDownloads) {
            batchDownloadJob?.cancel()
            batchDownloadJob = null
            activeDownloads.values.forEach { it.cancel() }
            activeDownloads.clear()
        }
        _downloadingProgress.value = emptyMap()
        _batchDownloadState.value = OfflineBatchDownloadState()
        _offlineRecords.value.values.forEach { runCatching { File(it.localFilePath).delete() } }
        runCatching {
            cacheDir.listFiles()?.forEach { child ->
                child.deleteRecursively()
            }
            artworkDir.mkdirs()
        }
        cachedArtworkNames.clear()
        _offlineRecords.value = emptyMap()
        prefs.edit().remove("offline_tracks_json").apply()
        refreshStorageSize()
    }

    /**
     * Returns the locally cached music artwork [File] inside `filesDir/music/artwork/`
     * when present, ignoring volatile host/token parameters via [MusicArtworkCache].
     */
    fun getCachedArtworkFile(artworkUrlOrPath: String?): File? {
        if (artworkUrlOrPath.isNullOrBlank()) return null
        val fileName = MusicArtworkCache.fileNameFor(artworkUrlOrPath)
        if (fileName.isBlank()) return null
        if (cachedArtworkNames.isNotEmpty() && !cachedArtworkNames.contains(fileName)) {
            val probe = File(artworkDir, fileName)
            if (probe.exists() && probe.length() > 0L) {
                cachedArtworkNames.add(fileName)
                return probe
            }
            return null
        }
        val file = File(artworkDir, fileName)
        return if (file.exists() && file.length() > 0L) {
            cachedArtworkNames.add(fileName)
            file
        } else {
            cachedArtworkNames.remove(fileName)
            null
        }
    }

    /**
     * Loads and downsamples a cached artwork [Bitmap] directly from `filesDir/music/artwork/`.
     */
    fun loadCachedArtworkBitmap(
        artworkUrlOrPath: String?,
        targetWidth: Int = 512,
        targetHeight: Int = 512
    ): Bitmap? {
        val file = getCachedArtworkFile(artworkUrlOrPath) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var inSampleSize = 1
            if (bounds.outHeight > targetHeight || bounds.outWidth > targetWidth) {
                val halfH = bounds.outHeight / 2
                val halfW = bounds.outWidth / 2
                while (halfH / inSampleSize >= targetHeight && halfW / inSampleSize >= targetWidth) {
                    inSampleSize *= 2
                }
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply {
                    this.inSampleSize = inSampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Persists any rendered music artwork into `filesDir/music/artwork/`.
     * Copies from Coil's existing disk snapshot first (zero extra network calls), falling back to HTTP fetch.
     */
    fun persistUsedArtworkAsync(artworkUrl: String?) {
        if (artworkUrl.isNullOrBlank()) return
        val fileName = MusicArtworkCache.fileNameFor(artworkUrl)
        if (fileName.isBlank()) return
        if (cachedArtworkNames.contains(fileName)) return
        if (!inFlightArtwork.add(fileName)) return

        scope.launch {
            try {
                persistUsedArtworkBlocking(artworkUrl, skipInFlightCheck = true)
            } finally {
                inFlightArtwork.remove(fileName)
            }
        }
    }

    /**
     * Synchronously ensures [artworkUrl] is stored under `filesDir/music/artwork/`.
     * Intended to be called from a background dispatcher.
     */
    @OptIn(ExperimentalCoilApi::class)
    fun persistUsedArtworkBlocking(artworkUrl: String?, skipInFlightCheck: Boolean = false): File? {
        if (artworkUrl.isNullOrBlank()) return null
        val fileName = MusicArtworkCache.fileNameFor(artworkUrl)
        if (fileName.isBlank()) return null

        val destFile = File(artworkDir, fileName)
        if (destFile.exists() && destFile.length() > 0L) {
            cachedArtworkNames.add(fileName)
            return destFile
        }

        if (!skipInFlightCheck && !inFlightArtwork.add(fileName)) {
            return null
        }

        return try {
            artworkDir.mkdirs()
            val tmpFile = File(artworkDir, "$fileName.tmp")
            val diskKey = MusicArtworkCache.diskCacheKey(artworkUrl)

            val copiedFromCoil = runCatching {
                val snapshot = Coil.imageLoader(appContext).diskCache?.openSnapshot(diskKey)
                snapshot?.use { snap ->
                    val src = snap.data.toFile()
                    if (src.exists() && src.length() > 0L) {
                        src.copyTo(tmpFile, overwrite = true)
                        promoteTempArtworkFile(tmpFile, destFile, fileName)
                    } else {
                        false
                    }
                } ?: false
            }.getOrDefault(false)

            if (copiedFromCoil) {
                return destFile
            }

            if (artworkUrl.startsWith("http://", ignoreCase = true) ||
                artworkUrl.startsWith("https://", ignoreCase = true)
            ) {
                val reqBuilder = Request.Builder().url(artworkUrl)
                val host = runCatching { java.net.URI(artworkUrl).host.orEmpty().lowercase() }.getOrDefault("")
                if (!AuthInterceptor.isExternalHost(host)) {
                    val token = runCatching { TokenManager.getInstance(appContext).accessTokenState.value }.getOrNull()
                    if (!token.isNullOrBlank()) {
                        val bearer = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                        reqBuilder.header("Authorization", bearer)
                    }
                }
                Fetcher.getInstance().getClient().newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        resp.body?.byteStream()?.use { input ->
                            FileOutputStream(tmpFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        if (promoteTempArtworkFile(tmpFile, destFile, fileName)) {
                            return destFile
                        }
                    }
                }
            }
            tmpFile.delete()
            null
        } catch (_: Exception) {
            runCatching { File(artworkDir, "$fileName.tmp").delete() }
            null
        } finally {
            if (!skipInFlightCheck) {
                inFlightArtwork.remove(fileName)
            }
        }
    }

    private fun promoteTempArtworkFile(tmpFile: File, destFile: File, fileName: String): Boolean {
        if (!tmpFile.exists() || tmpFile.length() <= 0L) {
            tmpFile.delete()
            return false
        }
        if (destFile.exists()) destFile.delete()
        val moved = tmpFile.renameTo(destFile) || runCatching {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
            true
        }.getOrDefault(false)
        if (moved && destFile.exists() && destFile.length() > 0L) {
            cachedArtworkNames.add(fileName)
            refreshStorageSize()
            return true
        }
        tmpFile.delete()
        return false
    }

    companion object {
        const val MUSIC_CACHE_DIR_NAME = "music"
        private const val LEGACY_CACHE_DIR_NAME = "offline_music"
        private const val BATCH_DOWNLOAD_CONCURRENCY = 2

        @Volatile
        private var instance: MusicOfflineCacheManager? = null

        fun getInstance(context: Context): MusicOfflineCacheManager {
            return instance ?: synchronized(this) {
                instance ?: MusicOfflineCacheManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
