package com.codershubinc.aaxion_mob.core.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.codershubinc.aaxion_mob.ui.designsystem.formatTimeMs
import java.util.Locale

/**
 * Model representing video playback metadata, cross-device resume position, and streaming statistics.
 */
data class VideoPlaybackMeta(
    val rawPath: String,
    val title: String,
    val streamUrl: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Long = 0L,
    val mimeType: String = "",
    val fileSize: Long = 0L,
    val lastWatchedTs: Long = System.currentTimeMillis(),
    val source: String = "VLC",
    val dirty: Boolean = true,
    val mediaType: String = "video",
    val isWatched: Boolean = false,
    val artworkHint: String = "",
    val audioDelayUs: Long = 0L,
    val subtitleDelayUs: Long = 0L,
    val subtitle: String = "",
    val musicTrackId: Long = 0L
) {
    companion object {
        private val TOKEN_PARAM_REGEX = Regex("([?&](?:tkn|token)=)[^&]*", RegexOption.IGNORE_CASE)

        /**
         * Removes ephemeral auth query parameters (`?tkn=` / `&token=`) and internal Aaxion API URLs
         * so persisted resume payloads never store expiring access credentials or stale LAN IPs.
         */
        fun sanitizeArtworkHint(url: String?): String {
            val trimmed = url?.trim().orEmpty()
            if (trimmed.isBlank()) return ""
            if (trimmed.contains("/api/", ignoreCase = true) ||
                trimmed.contains("tkn=", ignoreCase = true) ||
                trimmed.contains("token=", ignoreCase = true)
            ) {
                return ""
            }
            return trimmed
        }

        /**
         * Strips `?tkn=` / `&token=` parameters from a URL string safely.
         */
        fun stripTokenQueryParams(url: String?): String {
            val raw = url?.trim().orEmpty()
            if (raw.isEmpty()) return ""
            return raw.replace(TOKEN_PARAM_REGEX, "").trimEnd('?', '&')
        }

        /**
         * Determines whether a synced remote resume item should overwrite the local copy using LWW,
         * enforcing the 0ms guard so an unplayed remote stub never overwrites active progress.
         */
        fun shouldAcceptRemoteProgress(
            localPositionMs: Long,
            localUpdatedAtMs: Long,
            remotePositionMs: Long,
            remoteUpdatedAtMs: Long,
            remoteIsWatched: Boolean
        ): Boolean {
            if (remoteUpdatedAtMs <= localUpdatedAtMs) return false
            if (remotePositionMs <= 0L && localPositionMs > 0L && !remoteIsWatched) return false
            return true
        }

        private fun gcd(a: Int, b: Int): Int {
            var x = a
            var y = b
            while (y != 0) {
                val temp = y
                y = x % y
                x = temp
            }
            return if (x == 0) 1 else kotlin.math.abs(x)
        }
    }
    val resolutionLabel: String
        get() = when {
            width >= 3840 || height >= 2160 -> "4K UHD"
            width >= 2560 || height >= 1440 -> "1440p QHD"
            width >= 1920 || height >= 1080 -> "1080p FHD"
            width >= 1280 || height >= 720 -> "720p HD"
            height >= 480 -> "480p SD"
            height > 0 -> "${height}p"
            else -> ""
        }

    val dimensionsText: String
        get() = if (width > 0 && height > 0) "${width} × $height" else ""

    val aspectRatioText: String
        get() = if (width > 0 && height > 0) {
            val gcdVal = gcd(width, height)
            val wRatio = width / gcdVal
            val hRatio = height / gcdVal
            if (wRatio in 1..32 && hRatio in 1..32) "$wRatio:$hRatio" else String.format(Locale.US, "%.2f:1", width.toFloat() / height.toFloat())
        } else ""

    val formattedBitrate: String
        get() = when {
            bitrate >= 1_000_000L -> String.format(Locale.US, "%.1f Mbps", bitrate / 1_000_000f)
            bitrate >= 1_000L -> "${bitrate / 1000} kbps"
            else -> ""
        }

    val formattedPosition: String
        get() = formatTimeMs(positionMs)

    val formattedDuration: String
        get() = if (durationMs > 0L) formatTimeMs(durationMs) else ""

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val percentWatched: Int
        get() = if (durationMs > 0L) ((positionMs * 100) / durationMs).toInt().coerceIn(0, 100) else 0
}

/**
 * SQLite helper for caching video metadata, resolution parameters, and playback positions.
 */
class VideoMetadataCacheDb private constructor(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                raw_path TEXT PRIMARY KEY,
                title TEXT,
                stream_url TEXT,
                duration_ms INTEGER,
                position_ms INTEGER,
                width INTEGER,
                height INTEGER,
                bitrate INTEGER,
                mime_type TEXT,
                file_size INTEGER,
                last_watched_ts INTEGER,
                source TEXT,
                dirty INTEGER NOT NULL DEFAULT 1,
                media_type TEXT DEFAULT 'video',
                is_watched INTEGER NOT NULL DEFAULT 0,
                artwork_hint TEXT DEFAULT '',
                audio_delay_us INTEGER NOT NULL DEFAULT 0,
                subtitle_delay_us INTEGER NOT NULL DEFAULT 0,
                subtitle TEXT DEFAULT '',
                music_track_id INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            val alterCols = listOf(
                "ALTER TABLE $TABLE_NAME ADD COLUMN dirty INTEGER NOT NULL DEFAULT 1",
                "ALTER TABLE $TABLE_NAME ADD COLUMN media_type TEXT DEFAULT 'video'",
                "ALTER TABLE $TABLE_NAME ADD COLUMN is_watched INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE $TABLE_NAME ADD COLUMN artwork_hint TEXT DEFAULT ''",
                "ALTER TABLE $TABLE_NAME ADD COLUMN audio_delay_us INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE $TABLE_NAME ADD COLUMN subtitle_delay_us INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE $TABLE_NAME ADD COLUMN subtitle TEXT DEFAULT ''",
                "ALTER TABLE $TABLE_NAME ADD COLUMN music_track_id INTEGER NOT NULL DEFAULT 0"
            )
            alterCols.forEach { sql -> runCatching { db.execSQL(sql) } }
        }
    }

    fun upsert(meta: VideoPlaybackMeta, allowZeroOverwrite: Boolean = false) {
        val existing = get(meta.rawPath)
        val preservedPos = if (!allowZeroOverwrite && meta.positionMs <= 0L && (existing?.positionMs ?: 0L) > 0L && !meta.isWatched) {
            existing!!.positionMs
        } else {
            meta.positionMs
        }
        val safeDuration = if (meta.durationMs > 0L) meta.durationMs else (existing?.durationMs ?: 0L)
        val safeWatched = meta.isWatched ||
            (existing?.isWatched == true) ||
            (safeDuration > 0L && preservedPos >= (safeDuration * 0.90).toLong())
        val safeArtHint = VideoPlaybackMeta.sanitizeArtworkHint(meta.artworkHint)
            .ifBlank { existing?.artworkHint.orEmpty() }
        val safeFileSize = if (meta.fileSize > 0L) meta.fileSize else (existing?.fileSize ?: 0L)
        val sanitizedStreamUrl = VideoPlaybackMeta.stripTokenQueryParams(meta.streamUrl)

        val db = writableDatabase
        val values = ContentValues().apply {
            put("raw_path", meta.rawPath)
            put("title", meta.title)
            put("stream_url", sanitizedStreamUrl)
            put("duration_ms", safeDuration)
            put("position_ms", preservedPos)
            put("width", if (meta.width > 0) meta.width else (existing?.width ?: 0))
            put("height", if (meta.height > 0) meta.height else (existing?.height ?: 0))
            put("bitrate", if (meta.bitrate > 0L) meta.bitrate else (existing?.bitrate ?: 0L))
            put("mime_type", meta.mimeType.ifBlank { existing?.mimeType.orEmpty() })
            put("file_size", safeFileSize)
            put("last_watched_ts", meta.lastWatchedTs)
            put("source", meta.source)
            put("dirty", if (meta.dirty) 1 else 0)
            put("media_type", meta.mediaType.ifBlank { existing?.mediaType ?: "video" })
            put("is_watched", if (safeWatched) 1 else 0)
            put("artwork_hint", safeArtHint)
            put("audio_delay_us", meta.audioDelayUs)
            put("subtitle_delay_us", meta.subtitleDelayUs)
            put("subtitle", meta.subtitle.ifBlank { existing?.subtitle.orEmpty() })
            put("music_track_id", if (meta.musicTrackId > 0L) meta.musicTrackId else (existing?.musicTrackId ?: 0L))
        }
        db.insertWithOnConflict(TABLE_NAME, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun get(rawPath: String): VideoPlaybackMeta? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            "raw_path = ?",
            arrayOf(rawPath),
            null,
            null,
            null
        )
        return cursor.use {
            if (it.moveToFirst()) {
                cursorToMeta(it)
            } else {
                null
            }
        }
    }

    fun getAll(): List<VideoPlaybackMeta> {
        val list = mutableListOf<VideoPlaybackMeta>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            null,
            null,
            null,
            null,
            "last_watched_ts DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToMeta(it))
            }
        }
        return list
    }

    fun getDirty(): List<VideoPlaybackMeta> {
        val list = mutableListOf<VideoPlaybackMeta>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            "dirty = 1",
            null,
            null,
            null,
            "last_watched_ts DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToMeta(it))
            }
        }
        return list
    }

    fun markClean(rawPaths: List<String>) {
        if (rawPaths.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply { put("dirty", 0) }
            rawPaths.forEach { path ->
                db.update(TABLE_NAME, cv, "raw_path = ?", arrayOf(path))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Fallback lookup by `(fileSize > 0 && filename)` when a media file has been moved across directories.
     */
    fun findBySizeAndFilename(fileName: String, fileSize: Long): VideoPlaybackMeta? {
        if (fileSize <= 0L || fileName.isBlank()) return null
        val cursor = readableDatabase.query(
            TABLE_NAME,
            null,
            "file_size = ? AND raw_path LIKE ?",
            arrayOf(fileSize.toString(), "%/$fileName"),
            null,
            null,
            "last_watched_ts DESC",
            "1"
        )
        return cursor.use { if (it.moveToFirst()) cursorToMeta(it) else null }
    }

    fun updatePosition(rawPath: String, positionMs: Long, durationMs: Long = 0L) {
        val existing = get(rawPath)
        val now = System.currentTimeMillis()
        if (existing != null) {
            val safeDur = if (durationMs > 0L) durationMs else existing.durationMs
            val isWatchedNow = existing.isWatched || (safeDur > 0L && positionMs >= (safeDur * 0.90).toLong())
            upsert(
                existing.copy(
                    positionMs = positionMs,
                    durationMs = safeDur,
                    isWatched = isWatchedNow,
                    dirty = true,
                    lastWatchedTs = now
                )
            )
        } else {
            val filename = rawPath.substringAfterLast('/')
            val isWatchedNow = durationMs > 0L && positionMs >= (durationMs * 0.90).toLong()
            upsert(
                VideoPlaybackMeta(
                    rawPath = rawPath,
                    title = filename,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isWatched = isWatchedNow,
                    dirty = true,
                    lastWatchedTs = now
                )
            )
        }
    }

    fun delete(rawPath: String) {
        val db = writableDatabase
        db.delete(TABLE_NAME, "raw_path = ?", arrayOf(rawPath))
    }

    fun clear() {
        val db = writableDatabase
        db.delete(TABLE_NAME, null, null)
    }

    private fun cursorToMeta(cursor: android.database.Cursor): VideoPlaybackMeta {
        fun optIntCol(name: String, default: Int = 0): Int {
            val idx = cursor.getColumnIndex(name)
            return if (idx >= 0 && !cursor.isNull(idx)) cursor.getInt(idx) else default
        }
        fun optLongCol(name: String, default: Long = 0L): Long {
            val idx = cursor.getColumnIndex(name)
            return if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else default
        }
        fun optStrCol(name: String, default: String = ""): String {
            val idx = cursor.getColumnIndex(name)
            return if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) ?: default else default
        }
        return VideoPlaybackMeta(
            rawPath = optStrCol("raw_path"),
            title = optStrCol("title"),
            streamUrl = optStrCol("stream_url"),
            durationMs = optLongCol("duration_ms"),
            positionMs = optLongCol("position_ms"),
            width = optIntCol("width"),
            height = optIntCol("height"),
            bitrate = optLongCol("bitrate"),
            mimeType = optStrCol("mime_type"),
            fileSize = optLongCol("file_size"),
            lastWatchedTs = optLongCol("last_watched_ts"),
            source = optStrCol("source", "VLC"),
            dirty = optIntCol("dirty", 1) == 1,
            mediaType = optStrCol("media_type", "video"),
            isWatched = optIntCol("is_watched", 0) == 1,
            artworkHint = optStrCol("artwork_hint"),
            audioDelayUs = optLongCol("audio_delay_us"),
            subtitleDelayUs = optLongCol("subtitle_delay_us"),
            subtitle = optStrCol("subtitle"),
            musicTrackId = optLongCol("music_track_id")
        )
    }

    companion object {
        private const val DB_NAME = "aaxion_video_metadata_cache.db"
        private const val DB_VERSION = 2
        private const val TABLE_NAME = "video_metadata"

        @Volatile
        private var instance: VideoMetadataCacheDb? = null

        fun getInstance(context: Context): VideoMetadataCacheDb {
            return instance ?: synchronized(this) {
                instance ?: VideoMetadataCacheDb(context.applicationContext).also { instance = it }
            }
        }
    }
}
