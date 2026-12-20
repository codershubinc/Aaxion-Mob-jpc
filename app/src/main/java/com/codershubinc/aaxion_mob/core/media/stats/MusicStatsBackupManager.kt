package com.codershubinc.aaxion_mob.core.media.stats

import android.content.Context
import android.net.Uri
import com.codershubinc.aaxion_mob.core.data.DataStoreManager
import com.codershubinc.aaxion_mob.core.data.MusicStatsDb
import com.codershubinc.aaxion_mob.core.data.StatsDeviceIdentity
import com.codershubinc.aaxion_mob.core.data.VideoMetadataCacheDb
import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.media.RecentPlaybackManager
import com.codershubinc.aaxion_mob.feature.viewer.video.libvlc.util.TrackPreferenceManager
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class BackupDeviceDto(
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("platform") val platform: String = "android"
)

data class BackupMusicSessionDto(
    @SerializedName("sessionId") val sessionId: String,
    @SerializedName("songKey") val songKey: String,
    @SerializedName("trackId") val trackId: Long = 0L,
    @SerializedName("rawPath") val rawPath: String = "",
    @SerializedName("title") val title: String,
    @SerializedName("artists") val artists: List<String> = emptyList(),
    @SerializedName("album") val album: String = "",
    @SerializedName("sourceApp") val sourceApp: String = LocalPlaySession.DEFAULT_SOURCE_APP,
    @SerializedName("startedAtMs") val startedAtMs: Long,
    @SerializedName("dateLocal") val dateLocal: String,
    @SerializedName("tzOffsetMin") val tzOffsetMin: Int = 0,
    @SerializedName("listenedMs") val listenedMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("countedPlay") val countedPlay: Boolean = false,
    @SerializedName("playCountWeight") val playCountWeight: Int = 1,
    @SerializedName("completed") val completed: Boolean = false,
    @SerializedName("updatedAtMs") val updatedAtMs: Long = startedAtMs
)

data class StatsBackupEnvelope(
    @SerializedName("version") val version: Int = 1,
    @SerializedName("exportedAtMs") val exportedAtMs: Long = System.currentTimeMillis(),
    @SerializedName("device") val device: BackupDeviceDto = BackupDeviceDto(),
    @SerializedName("musicSessions") val musicSessions: List<BackupMusicSessionDto> = emptyList(),
    @SerializedName("playbackProgress") val playbackProgress: List<PlaybackSyncItemDto> = emptyList(),
    @SerializedName("playbackPrefs") val playbackPrefs: PlaybackPrefsDto? = null
)

data class BackupRestoreResult(
    val mergedMusicSessions: Int,
    val mergedPlaybackItems: Int,
    val appliedPrefs: Boolean,
    val importedFormat: String = "aaxion_v1",
    val savedArtworkCount: Int = 0,
    val legacyRawBytes: ByteArray? = null
)

/**
 * Pure JSON + gzip serialization helpers for automated daily `.json.gz` backups and manual export/import,
 * callable directly in JVM unit tests without Android Context.
 */
object StatsBackupCodec {
    private val GSON: Gson = GsonBuilder().create()

    fun encodeJson(envelope: StatsBackupEnvelope): String = GSON.toJson(envelope)

    fun decodeJson(rawJson: String): StatsBackupEnvelope? {
        return runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return null
            GSON.fromJson(trimmed, StatsBackupEnvelope::class.java)
        }.getOrNull()
    }

    fun encodeGzipJson(envelope: StatsBackupEnvelope): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(encodeJson(envelope).toByteArray(StandardCharsets.UTF_8))
        }
        return bos.toByteArray()
    }

    fun decodeGzipOrPlain(bytes: ByteArray): StatsBackupEnvelope? {
        val rawStr = if (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) {
            runCatching {
                GZIPInputStream(bytes.inputStream()).use { it.readBytes().toString(StandardCharsets.UTF_8) }
            }.getOrNull()
        } else {
            bytes.toString(StandardCharsets.UTF_8)
        } ?: return null
        return decodeJson(rawStr)
    }

    fun pruneOldBackups(backupDir: File, retainCount: Int = 7) {
        if (!backupDir.exists()) return
        val backups = backupDir.listFiles { f ->
            f.isFile && isBackupFilename(f.name)
        }?.sortedByDescending { it.name }.orEmpty()
        if (backups.size > retainCount) {
            backups.drop(retainCount).forEach { runCatching { it.delete() } }
        }
    }

    internal fun isBackupFilename(name: String): Boolean {
        return name.endsWith(".json.gz") &&
            (name.startsWith("aaxion_playback_") || name.startsWith("music_stats_"))
    }
}

/**
 * Manages automated rolling 7-day `.json.gz` local telemetry backups inside `filesDir/backups/`
 * and manual non-destructive JSON export/import restore.
 */
class MusicStatsBackupManager private constructor(private val appContext: Context) {

    private val backupsDir = File(appContext.filesDir, "backups").apply { mkdirs() }
    private val statsArtworkDir = File(appContext.filesDir, "music_stats_artwork").apply { mkdirs() }

    fun getArtworkFileForSongKey(songKey: String): File {
        return File(statsArtworkDir, "$songKey.jpg")
    }

    fun listDailyBackups(): List<File> {
        return backupsDir.listFiles { f ->
            f.isFile && StatsBackupCodec.isBackupFilename(f.name)
        }?.sortedByDescending { it.name }.orEmpty()
    }

    fun buildCurrentEnvelope(): StatsBackupEnvelope {
        val identity: StatsDeviceIdentity = DataStoreManager.getOrCreateStatsIdentity(appContext)
        val statsDb = MusicStatsDb.getInstance(appContext)
        val videoDb = VideoMetadataCacheDb.getInstance(appContext)

        val sessions = statsDb.getAllSessions().map { s ->
            BackupMusicSessionDto(
                sessionId = s.sessionId,
                songKey = s.songKey,
                trackId = s.trackId,
                rawPath = s.rawPath,
                title = s.title,
                artists = s.artists,
                album = s.album,
                sourceApp = s.sourceApp,
                startedAtMs = s.startedAtMs,
                dateLocal = s.dateLocal,
                tzOffsetMin = s.tzOffsetMin,
                listenedMs = s.listenedMs,
                durationMs = s.durationMs,
                countedPlay = s.countedPlay,
                playCountWeight = s.playCountWeight,
                completed = s.completed,
                updatedAtMs = s.updatedAtMs
            )
        }

        val playback = videoDb.getAll().map { m ->
            PlaybackSyncItemDto(
                rawPath = m.rawPath,
                mediaType = m.mediaType,
                title = m.title,
                subtitle = m.subtitle,
                artworkHint = VideoPlaybackMeta.sanitizeArtworkHint(m.artworkHint),
                musicTrackId = m.musicTrackId,
                positionMs = m.positionMs,
                durationMs = m.durationMs,
                isWatched = m.isWatched,
                audioDelayUs = m.audioDelayUs,
                subtitleDelayUs = m.subtitleDelayUs,
                fileSize = m.fileSize,
                updatedAtMs = m.lastWatchedTs
            )
        }

        val prefs = PlaybackPrefsDto(
            preferredAudioLang = TrackPreferenceManager.getPreferredAudioLanguage(appContext).orEmpty(),
            preferredSubtitleLang = TrackPreferenceManager.getPreferredSubtitleLanguage(appContext).orEmpty(),
            subtitlesEnabled = TrackPreferenceManager.areSubtitlesEnabled(appContext),
            updatedAtMs = System.currentTimeMillis()
        )

        return StatsBackupEnvelope(
            version = 1,
            exportedAtMs = System.currentTimeMillis(),
            device = BackupDeviceDto(
                deviceId = identity.deviceId,
                deviceName = identity.deviceName,
                platform = identity.platform
            ),
            musicSessions = sessions,
            playbackProgress = playback,
            playbackPrefs = prefs
        )
    }

    /**
     * Writes today's `aaxion_playback_YYYY-MM-DD.json.gz` snapshot if missing or if [forceOverwrite] is true,
     * keeping only the latest 7 rolling daily archives.
     */
    suspend fun ensureDailyBackup(forceOverwrite: Boolean = false): File? = withContext(Dispatchers.IO) {
        runCatching {
            backupsDir.mkdirs()
            val todayName = "aaxion_playback_${LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)}.json.gz"
            val destFile = File(backupsDir, todayName)
            if (destFile.exists() && !forceOverwrite) {
                StatsBackupCodec.pruneOldBackups(backupsDir, 7)
                return@runCatching destFile
            }
            val envelope = buildCurrentEnvelope()
            val gzBytes = StatsBackupCodec.encodeGzipJson(envelope)
            val tmp = File(backupsDir, "$todayName.tmp")
            FileOutputStream(tmp).use { it.write(gzBytes) }
            if (destFile.exists()) destFile.delete()
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
                tmp.delete()
            }
            StatsBackupCodec.pruneOldBackups(backupsDir, 7)
            MusicStatsDb.getInstance(appContext).setMeta(
                MusicStatsDb.META_LAST_BACKUP_MS,
                System.currentTimeMillis().toString()
            )
            destFile
        }.getOrNull()
    }

    suspend fun exportBackupToStream(output: OutputStream): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val json = StatsBackupCodec.encodeJson(buildCurrentEnvelope())
            output.write(json.toByteArray(StandardCharsets.UTF_8))
            output.flush()
            true
        }.getOrDefault(false)
    }

    suspend fun exportBackupToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            appContext.contentResolver.openOutputStream(uri)?.use { out ->
                val json = StatsBackupCodec.encodeJson(buildCurrentEnvelope())
                out.write(json.toByteArray(StandardCharsets.UTF_8))
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun exportBackupToFile(destFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            FileOutputStream(destFile).use { out ->
                out.write(StatsBackupCodec.encodeJson(buildCurrentEnvelope()).toByteArray(StandardCharsets.UTF_8))
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importBackupFromUri(uri: Uri): BackupRestoreResult? = withContext(Dispatchers.IO) {
        runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                importBackupFromStream(stream)
            }
        }.getOrNull()
    }

    suspend fun importBackupFromFile(srcFile: File): BackupRestoreResult? = withContext(Dispatchers.IO) {
        if (!srcFile.exists()) return@withContext null
        runCatching {
            FileInputStream(srcFile).use { importBackupFromStream(it) }
        }.getOrNull()
    }

    fun importBackupFromStream(input: InputStream): BackupRestoreResult? {
        val bytes = input.readBytes()
        return when (val detected = LegacySynkerParser.parseAuto(bytes)) {
            is DetectedBackupPayload.AaxionV1 -> mergeBackupEnvelope(detected.envelope)
            is DetectedBackupPayload.LegacySynker -> mergeLegacySynkerBackup(detected.parsed, detected.rawJsonBytes)
            null -> null
        }
    }

    private fun mergeLegacySynkerBackup(
        parsed: ParsedLegacySynkerBackup,
        rawJsonBytes: ByteArray
    ): BackupRestoreResult {
        statsArtworkDir.mkdirs()
        var savedArtCount = 0
        parsed.artworkJpegsBySongKey.forEach { (songKey, jpegBytes) ->
            val dest = getArtworkFileForSongKey(songKey)
            // Never overwrite an existing cover file on disk
            if (!dest.exists() && jpegBytes.isNotEmpty()) {
                runCatching {
                    FileOutputStream(dest).use { it.write(jpegBytes) }
                    savedArtCount++
                }
            }
        }
        val dbResult = MusicStatsDb.getInstance(appContext).importLegacySynkerBatch(
            timestampedPlays = parsed.timestampedPlays,
            residualSeeds = parsed.residualSeeds,
            dailyWatermarks = parsed.dailyWatermarks,
            preImportBackupDir = backupsDir
        )
        return BackupRestoreResult(
            mergedMusicSessions = dbResult.importedPlaysCount + dbResult.upsertedSeedsCount,
            mergedPlaybackItems = 0,
            appliedPrefs = false,
            importedFormat = parsed.formatLabel,
            savedArtworkCount = savedArtCount,
            legacyRawBytes = rawJsonBytes
        )
    }

    /**
     * Non-destructively merges [envelope] into SQLite caches, marking imported sessions `dirty = 1`
     * so offline history catches up to server sync cleanly.
     */
    fun mergeBackupEnvelope(envelope: StatsBackupEnvelope): BackupRestoreResult {
        val statsDb = MusicStatsDb.getInstance(appContext)
        val recentMgr = RecentPlaybackManager.getInstance(appContext)
        val videoDb = VideoMetadataCacheDb.getInstance(appContext)

        val sessions = envelope.musicSessions.map { dto ->
            LocalPlaySession(
                sessionId = dto.sessionId,
                songKey = dto.songKey.ifBlank { SongKeyHelper.buildSongKey(dto.title, dto.artists) },
                trackId = dto.trackId,
                rawPath = dto.rawPath,
                title = dto.title,
                artists = dto.artists,
                album = dto.album,
                sourceApp = dto.sourceApp.ifBlank { LocalPlaySession.DEFAULT_SOURCE_APP },
                startedAtMs = dto.startedAtMs,
                dateLocal = dto.dateLocal,
                tzOffsetMin = dto.tzOffsetMin,
                listenedMs = dto.listenedMs.coerceAtLeast(0L),
                durationMs = dto.durationMs.coerceAtLeast(0L),
                countedPlay = dto.countedPlay,
                playCountWeight = dto.playCountWeight.coerceAtLeast(1),
                completed = dto.completed,
                dirty = true,
                syncedListenedMs = 0L,
                syncedCounted = false,
                updatedAtMs = dto.updatedAtMs
            )
        }
        val mergedSessions = statsDb.mergePlaySessions(sessions, markImportedDirty = true)

        var mergedPlayback = 0
        envelope.playbackProgress.forEach { item ->
            val existing = videoDb.get(item.rawPath)
            val localTs = existing?.lastWatchedTs ?: 0L
            if (VideoPlaybackMeta.shouldAcceptRemoteProgress(
                    localPositionMs = existing?.positionMs ?: 0L,
                    localUpdatedAtMs = localTs,
                    remotePositionMs = item.positionMs,
                    remoteUpdatedAtMs = item.updatedAtMs,
                    remoteIsWatched = item.isWatched
                )
            ) {
                recentMgr.applyRemotePlaybackItem(
                    VideoPlaybackMeta(
                        rawPath = item.rawPath,
                        title = item.title,
                        streamUrl = "",
                        durationMs = item.durationMs,
                        positionMs = item.positionMs,
                        fileSize = item.fileSize,
                        lastWatchedTs = item.updatedAtMs,
                        mediaType = item.mediaType,
                        isWatched = item.isWatched,
                        artworkHint = VideoPlaybackMeta.sanitizeArtworkHint(item.artworkHint),
                        audioDelayUs = item.audioDelayUs,
                        subtitleDelayUs = item.subtitleDelayUs,
                        subtitle = item.subtitle,
                        musicTrackId = item.musicTrackId,
                        dirty = true
                    )
                )
                mergedPlayback++
            }
        }

        var appliedPrefs = false
        envelope.playbackPrefs?.let { prefs ->
            if (prefs.preferredAudioLang.isNotBlank() &&
                TrackPreferenceManager.getPreferredAudioLanguage(appContext).isNullOrBlank()
            ) {
                TrackPreferenceManager.setPreferredAudio(appContext, prefs.preferredAudioLang)
                appliedPrefs = true
            }
            if (prefs.preferredSubtitleLang.isNotBlank() &&
                TrackPreferenceManager.getPreferredSubtitleLanguage(appContext).isNullOrBlank()
            ) {
                TrackPreferenceManager.setPreferredSubtitle(appContext, prefs.preferredSubtitleLang)
                appliedPrefs = true
            }
        }

        return BackupRestoreResult(
            mergedMusicSessions = mergedSessions,
            mergedPlaybackItems = mergedPlayback,
            appliedPrefs = appliedPrefs
        )
    }

    companion object {
        @Volatile
        private var instance: MusicStatsBackupManager? = null

        fun getInstance(context: Context): MusicStatsBackupManager {
            return instance ?: synchronized(this) {
                instance ?: MusicStatsBackupManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
