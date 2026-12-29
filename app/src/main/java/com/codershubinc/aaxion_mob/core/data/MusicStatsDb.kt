package com.codershubinc.aaxion_mob.core.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.codershubinc.aaxion_mob.core.media.stats.LocalPlaySession
import com.codershubinc.aaxion_mob.core.media.stats.SongKeyHelper
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class LocalSongStatRow(
    val songKey: String,
    val trackId: Long = 0L,
    val title: String,
    val artists: List<String> = emptyList(),
    val album: String = "",
    val playCount: Long = 0L,
    val totalListenMs: Long = 0L,
    val firstPlayedMs: Long = 0L,
    val lastPlayedMs: Long = 0L,
    val rawPath: String = "",
    val imagePath: String = ""
)

data class LocalDailyStatRow(
    val dateLocal: String,
    val playCount: Long = 0L,
    val totalListenMs: Long = 0L
)

data class ArtistStatSummary(
    val artist: String,
    val playCount: Long,
    val totalListenMs: Long,
    val trackCount: Int,
    val artistKey: String = "",
    val imageUrl: String = ""
)

data class SourceDeviceStatSummary(
    val sourceApp: String,
    val playCount: Long,
    val totalListenMs: Long
)

data class PlaybackTombstone(
    val rawPath: String,
    val deletedAtMs: Long
)

data class LegacyDailyWatermarkInput(
    val watermarkKey: String,
    val dateLocal: String,
    val importedPlays: Long,
    val importedMs: Long
)

data class LegacyImportDbResult(
    val importedPlaysCount: Int,
    val skippedDuplicatePlays: Int,
    val upsertedSeedsCount: Int,
    val updatedDailyCount: Int
)

data class MusicStatsOverview(
    val todayListenMs: Long = 0L,
    val todayPlayCount: Long = 0L,
    val todayUniqueSongsCount: Int = 0,
    val weekListenMs: Long = 0L,
    val weekPlayCount: Long = 0L,
    val weekUniqueSongsCount: Int = 0,
    val weekActiveDaysCount: Int = 0,
    val totalListenMs: Long = 0L,
    val totalPlayCount: Long = 0L,
    val uniqueSongsCount: Int = 0,
    val activeDaysCount: Int = 0,
    val streakDays: Int = 0,
    val pendingDirtyCount: Int = 0,
    val topSongs: List<LocalSongStatRow> = emptyList(),
    val todayTopSongs: List<LocalSongStatRow> = emptyList(),
    val weekTopSongs: List<LocalSongStatRow> = emptyList(),
    val topArtists: List<ArtistStatSummary> = emptyList(),
    val dailyHistory: List<LocalDailyStatRow> = emptyList(),
    val recentSessions: List<LocalPlaySession> = emptyList(),
    val sourceBreakdown: List<SourceDeviceStatSummary> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Pure helper computing daily streak ending today or yesterday from YYYY-MM-DD active dates.
 */
internal fun computeListeningStreakDays(
    activeDates: Set<String>,
    today: LocalDate = LocalDate.now()
): Int {
    if (activeDates.isEmpty()) return 0
    val fmt = DateTimeFormatter.ISO_LOCAL_DATE
    var cursor = if (today.format(fmt) in activeDates) {
        today
    } else if (today.minusDays(1).format(fmt) in activeDates) {
        today.minusDays(1)
    } else {
        return 0
    }
    var streak = 0
    while (cursor.format(fmt) in activeDates) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}

/**
 * Pure snapshot matcher verifying whether a synced session still matches what was sent over HTTP/WS.
 */
internal fun shouldClearDirtyAfterAck(
    currentListenedMs: Long,
    currentCountedPlay: Boolean,
    ackedListenedMs: Long,
    ackedCountedPlay: Boolean
): Boolean = currentListenedMs <= ackedListenedMs && currentCountedPlay == ackedCountedPlay

/**
 * Persistent SQLite store for Aaxion local-first playback telemetry, daily rollups, sync watermarks,
 * and Continue Playing tombstones. Uses WAL mode for concurrent UI reads and player ticks.
 */
class MusicStatsDb private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val lock = Any()
    private val _overview = MutableStateFlow(MusicStatsOverview())
    val overview: StateFlow<MusicStatsOverview> = _overview.asStateFlow()

    init {
        refreshOverview()
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
        runCatching { db.rawQuery("PRAGMA busy_timeout=5000;", null).use { it.moveToFirst() } }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_SESSIONS (
                session_id TEXT PRIMARY KEY,
                song_key TEXT NOT NULL,
                track_id INTEGER DEFAULT 0,
                raw_path TEXT DEFAULT '',
                title TEXT NOT NULL,
                artists_json TEXT NOT NULL,
                album TEXT DEFAULT '',
                source_app TEXT NOT NULL,
                started_at_ms INTEGER NOT NULL,
                date_local TEXT NOT NULL,
                tz_offset_min INTEGER NOT NULL,
                listened_ms INTEGER NOT NULL DEFAULT 0,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                counted_play INTEGER NOT NULL DEFAULT 0,
                play_count_weight INTEGER NOT NULL DEFAULT 1,
                completed INTEGER NOT NULL DEFAULT 0,
                dirty INTEGER NOT NULL DEFAULT 1,
                synced_listened_ms INTEGER NOT NULL DEFAULT 0,
                synced_counted INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_dirty ON $TBL_SESSIONS(dirty)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_date ON $TBL_SESSIONS(date_local)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_started ON $TBL_SESSIONS(started_at_ms DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_song ON $TBL_SESSIONS(song_key)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_SONG_STATS (
                song_key TEXT PRIMARY KEY,
                track_id INTEGER DEFAULT 0,
                title TEXT NOT NULL,
                artists_json TEXT NOT NULL,
                album TEXT DEFAULT '',
                play_count INTEGER NOT NULL DEFAULT 0,
                total_listen_ms INTEGER NOT NULL DEFAULT 0,
                first_played_ms INTEGER NOT NULL DEFAULT 0,
                last_played_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_DAILY_STATS (
                date_local TEXT PRIMARY KEY,
                play_count INTEGER NOT NULL DEFAULT 0,
                total_listen_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_SYNC_META (
                meta_key TEXT PRIMARY KEY,
                meta_value TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_TOMBSTONES (
                raw_path TEXT PRIMARY KEY,
                deleted_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TBL_LEGACY_DAILY_WATERMARKS (
                watermark_key TEXT PRIMARY KEY,
                date_local TEXT NOT NULL,
                imported_plays INTEGER NOT NULL DEFAULT 0,
                imported_ms INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
        if (oldVersion < 2) {
            runCatching {
                db.execSQL("ALTER TABLE $TBL_SESSIONS ADD COLUMN play_count_weight INTEGER NOT NULL DEFAULT 1")
            }
        }
    }

    /**
     * Atomically upserts [session] and updates `local_song_stats` + `local_daily_stats` via `(new - old)` deltas
     * in one SQLite transaction so offline stats always remain exact.
     */
    fun upsertPlaySession(session: LocalPlaySession) {
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                upsertSessionInTransaction(db, session, markDirtyWhenUpdated = session.dirty)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshOverviewLocked(db)
        }
    }

    /**
     * Merges imported or server-pulled [sessions] without destroying newer local listening progress,
     * marking sessions with [markImportedDirty] (`dirty = 1` for local backup restore, `0` for server pull).
     *
     * @return number of sessions inserted or advancing local listened duration.
     */
    fun mergePlaySessions(
        sessions: List<LocalPlaySession>,
        markImportedDirty: Boolean
    ): Int {
        if (sessions.isEmpty()) return 0
        var mergedCount = 0
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                sessions.forEach { incoming ->
                    val existing = querySessionByIdLocked(db, incoming.sessionId)
                    if (existing == null) {
                        val candidate = incoming.copy(
                            dirty = markImportedDirty,
                            syncedListenedMs = if (markImportedDirty) 0L else incoming.listenedMs,
                            syncedCounted = if (markImportedDirty) false else incoming.countedPlay
                        )
                        val isLegacySeed = candidate.sessionId.startsWith(PREFIX_KLIENT_SEED) ||
                            candidate.sessionId.startsWith(PREFIX_SYNKERD_SEED)
                        upsertSessionInTransaction(
                            db = db,
                            session = candidate,
                            markDirtyWhenUpdated = markImportedDirty,
                            applyToDailyStats = !isLegacySeed
                        )
                        mergedCount++
                    } else {
                        val mergedListened = maxOf(existing.listenedMs, incoming.listenedMs)
                        val mergedCounted = existing.countedPlay || incoming.countedPlay
                        val mergedWeight = maxOf(existing.playCountWeight, incoming.playCountWeight)
                        val mergedCompleted = existing.completed || incoming.completed
                        val advanced = mergedListened > existing.listenedMs ||
                            (mergedCounted && !existing.countedPlay) ||
                            (mergedWeight > existing.playCountWeight) ||
                            (mergedCompleted && !existing.completed)
                        if (advanced) {
                            val updated = existing.copy(
                                listenedMs = mergedListened,
                                durationMs = maxOf(existing.durationMs, incoming.durationMs),
                                countedPlay = mergedCounted,
                                playCountWeight = mergedWeight,
                                completed = mergedCompleted,
                                dirty = if (markImportedDirty) true else existing.dirty,
                                syncedListenedMs = if (!markImportedDirty) maxOf(existing.syncedListenedMs, incoming.listenedMs) else existing.syncedListenedMs,
                                syncedCounted = if (!markImportedDirty) (existing.syncedCounted || incoming.countedPlay) else existing.syncedCounted,
                                updatedAtMs = maxOf(existing.updatedAtMs, incoming.updatedAtMs)
                            )
                            val isLegacySeed = updated.sessionId.startsWith(PREFIX_KLIENT_SEED) ||
                                updated.sessionId.startsWith(PREFIX_SYNKERD_SEED)
                            upsertSessionInTransaction(
                                db = db,
                                session = updated,
                                markDirtyWhenUpdated = updated.dirty,
                                applyToDailyStats = !isLegacySeed
                            )
                            mergedCount++
                        } else if (!markImportedDirty && existing.dirty) {
                            // Server pull confirms same or newer remote state
                            val synced = existing.copy(
                                dirty = !shouldClearDirtyAfterAck(
                                    existing.listenedMs,
                                    existing.countedPlay,
                                    incoming.listenedMs,
                                    incoming.countedPlay
                                ),
                                syncedListenedMs = maxOf(existing.syncedListenedMs, incoming.listenedMs),
                                syncedCounted = existing.syncedCounted || incoming.countedPlay
                            )
                            upsertSessionInTransaction(db, synced, markDirtyWhenUpdated = synced.dirty)
                        }
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshOverviewLocked(db)
        }
        return mergedCount
    }

    /**
     * Non-destructive transaction for legacy Synker (`klient` / `synkerd`) imports:
     * - Takes a `VACUUM INTO` snapshot before writing if existing stats exist.
     * - Zero DELETE statements.
     * - Deduplicates timestamped plays by `session_id` and `±15s` proximity on `(song_key, started_at_ms)`.
     * - Updates `local_song_stats` monotonically from plays + residual seeds.
     * - Applies `dailyStats` via `local_legacy_daily_watermarks` positive-only deltas so same-day
     *   Aaxion plays are never overwritten or shrunk, and backfills play counts for older non-watermarked dates.
     */
    fun importLegacySynkerBatch(
        timestampedPlays: List<LocalPlaySession>,
        residualSeeds: List<LocalPlaySession>,
        dailyWatermarks: List<LegacyDailyWatermarkInput>,
        preImportBackupDir: java.io.File? = null
    ): LegacyImportDbResult {
        synchronized(lock) {
            val db = writableDatabase
            if (preImportBackupDir != null && hasAnyStatsLocked(db)) {
                runCatching {
                    preImportBackupDir.mkdirs()
                    val snap = java.io.File(preImportBackupDir, "pre_import_${System.currentTimeMillis()}.db")
                    if (!snap.exists()) {
                        db.execSQL("VACUUM INTO ?", arrayOf(snap.absolutePath))
                    }
                }
            }

            val watermarkedDates = dailyWatermarks.map { it.dateLocal }.toHashSet()
            var importedPlays = 0
            var skippedDuplicates = 0
            var upsertedSeeds = 0
            var updatedDaily = 0

            db.beginTransaction()
            try {
                // 1. Insert timestamped plays with exact-id and ±15s proximity dedup
                timestampedPlays.forEach { play ->
                    val existingById = querySessionByIdLocked(db, play.sessionId)
                    if (existingById != null) {
                        skippedDuplicates++
                        return@forEach
                    }
                    if (hasProximityPlayLocked(db, play.songKey, play.startedAtMs, PROXIMITY_DEDUP_MS)) {
                        skippedDuplicates++
                        return@forEach
                    }
                    val updateDailyForPlay = play.dateLocal !in watermarkedDates
                    upsertSessionInTransaction(
                        db = db,
                        session = play,
                        markDirtyWhenUpdated = true,
                        applyToDailyStats = updateDailyForPlay
                    )
                    importedPlays++
                }

                // 2. Apply monotonic residual track seeds (never pollute local_daily_stats with lifetime ms)
                residualSeeds.forEach { seed ->
                    val existing = querySessionByIdLocked(db, seed.sessionId)
                    if (existing == null) {
                        upsertSessionInTransaction(
                            db = db,
                            session = seed,
                            markDirtyWhenUpdated = true,
                            applyToDailyStats = false
                        )
                        upsertedSeeds++
                    } else {
                        val mergedListen = maxOf(existing.listenedMs, seed.listenedMs)
                        val mergedCounted = existing.countedPlay || seed.countedPlay
                        val mergedWeight = maxOf(existing.playCountWeight, seed.playCountWeight)
                        if (mergedListen > existing.listenedMs ||
                            (mergedCounted && !existing.countedPlay) ||
                            mergedWeight > existing.playCountWeight
                        ) {
                            val updated = existing.copy(
                                listenedMs = mergedListen,
                                countedPlay = mergedCounted,
                                playCountWeight = mergedWeight,
                                dirty = true,
                                updatedAtMs = maxOf(existing.updatedAtMs, seed.updatedAtMs)
                            )
                            upsertSessionInTransaction(
                                db = db,
                                session = updated,
                                markDirtyWhenUpdated = true,
                                applyToDailyStats = false
                            )
                            upsertedSeeds++
                        }
                    }
                }

                // 3. Apply positive-only daily watermark deltas onto local_daily_stats
                dailyWatermarks.forEach { entry ->
                    var prevPlays = 0L
                    var prevMs = 0L
                    db.query(
                        TBL_LEGACY_DAILY_WATERMARKS,
                        arrayOf("imported_plays", "imported_ms"),
                        "watermark_key = ?",
                        arrayOf(entry.watermarkKey),
                        null,
                        null,
                        null
                    ).use { c ->
                        if (c.moveToFirst()) {
                            prevPlays = c.getLong(0)
                            prevMs = c.getLong(1)
                        }
                    }

                    val nextPlays = maxOf(prevPlays, entry.importedPlays)
                    val nextMs = maxOf(prevMs, entry.importedMs)
                    val deltaPlays = (nextPlays - prevPlays).coerceAtLeast(0L)
                    val deltaMs = (nextMs - prevMs).coerceAtLeast(0L)
                    if (deltaPlays > 0L || deltaMs > 0L) {
                        applyDailyStatDelta(db, entry.dateLocal, deltaPlays, deltaMs)
                        val cv = ContentValues().apply {
                            put("watermark_key", entry.watermarkKey)
                            put("date_local", entry.dateLocal)
                            put("imported_plays", nextPlays)
                            put("imported_ms", nextMs)
                        }
                        db.insertWithOnConflict(
                            TBL_LEGACY_DAILY_WATERMARKS,
                            null,
                            cv,
                            SQLiteDatabase.CONFLICT_REPLACE
                        )
                        updatedDaily++
                    }
                }

                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshOverviewLocked(db)
            return LegacyImportDbResult(
                importedPlaysCount = importedPlays,
                skippedDuplicatePlays = skippedDuplicates,
                upsertedSeedsCount = upsertedSeeds,
                updatedDailyCount = updatedDaily
            )
        }
    }

    private fun hasAnyStatsLocked(db: SQLiteDatabase): Boolean {
        db.rawQuery("SELECT COUNT(*) FROM $TBL_SESSIONS", null).use { c ->
            if (c.moveToFirst() && c.getLong(0) > 0L) return true
        }
        db.rawQuery("SELECT COUNT(*) FROM $TBL_SONG_STATS", null).use { c ->
            if (c.moveToFirst() && c.getLong(0) > 0L) return true
        }
        return false
    }

    private fun hasProximityPlayLocked(
        db: SQLiteDatabase,
        songKey: String,
        startedAtMs: Long,
        windowMs: Long
    ): Boolean {
        val minTs = startedAtMs - windowMs
        val maxTs = startedAtMs + windowMs
        db.rawQuery(
            "SELECT 1 FROM $TBL_SESSIONS WHERE song_key = ? AND started_at_ms BETWEEN ? AND ? AND session_id NOT LIKE ? AND session_id NOT LIKE ? LIMIT 1",
            arrayOf(songKey, minTs.toString(), maxTs.toString(), "$PREFIX_KLIENT_SEED%", "$PREFIX_SYNKERD_SEED%")
        ).use { c ->
            return c.moveToFirst()
        }
    }

    private fun upsertSessionInTransaction(
        db: SQLiteDatabase,
        session: LocalPlaySession,
        markDirtyWhenUpdated: Boolean,
        applyToDailyStats: Boolean = true
    ) {
        val existing = querySessionByIdLocked(db, session.sessionId)
        val oldListened = existing?.listenedMs ?: 0L
        val oldCounted = if (existing?.countedPlay == true) existing.playCountWeight.coerceAtLeast(1).toLong() else 0L
        val newListened = maxOf(oldListened, session.listenedMs)
        val newCountedBool = (existing?.countedPlay == true) || session.countedPlay
        val effectiveWeight = maxOf(existing?.playCountWeight ?: 0, session.playCountWeight).coerceAtLeast(0)
        val newCounted = if (newCountedBool) effectiveWeight.toLong() else 0L

        val deltaListen = newListened - oldListened
        val deltaPlays = newCounted - oldCounted

        val values = ContentValues().apply {
            put("session_id", session.sessionId)
            put("song_key", session.songKey)
            put("track_id", session.trackId)
            put("raw_path", session.rawPath)
            put("title", session.title)
            put("artists_json", session.artistsJson)
            put("album", session.album)
            put("source_app", session.sourceApp)
            put("started_at_ms", session.startedAtMs)
            put("date_local", session.dateLocal)
            put("tz_offset_min", session.tzOffsetMin)
            put("listened_ms", newListened)
            put("duration_ms", maxOf(existing?.durationMs ?: 0L, session.durationMs))
            put("counted_play", if (newCountedBool) 1 else 0)
            put("play_count_weight", effectiveWeight.coerceAtLeast(1))
            put("completed", if ((existing?.completed == true) || session.completed) 1 else 0)
            put("dirty", if (markDirtyWhenUpdated) 1 else 0)
            put("synced_listened_ms", session.syncedListenedMs)
            put("synced_counted", if (session.syncedCounted) 1 else 0)
            put("updated_at_ms", maxOf(existing?.updatedAtMs ?: 0L, session.updatedAtMs))
        }
        db.insertWithOnConflict(TBL_SESSIONS, null, values, SQLiteDatabase.CONFLICT_REPLACE)

        if (deltaListen != 0L || deltaPlays != 0L || existing == null) {
            applySongStatDelta(db, session, deltaPlays, deltaListen)
            if (applyToDailyStats) {
                applyDailyStatDelta(db, session.dateLocal, deltaPlays, deltaListen)
            }
        }
    }

    private fun applySongStatDelta(
        db: SQLiteDatabase,
        session: LocalPlaySession,
        deltaPlays: Long,
        deltaListen: Long
    ) {
        val cursor = db.query(
            TBL_SONG_STATS,
            null,
            "song_key = ?",
            arrayOf(session.songKey),
            null,
            null,
            null
        )
        cursor.use { c ->
            if (c.moveToFirst()) {
                val curPlays = c.getLong(c.getColumnIndexOrThrow("play_count"))
                val curListen = c.getLong(c.getColumnIndexOrThrow("total_listen_ms"))
                val curFirst = c.getLong(c.getColumnIndexOrThrow("first_played_ms"))
                val curLast = c.getLong(c.getColumnIndexOrThrow("last_played_ms"))
                val curTrackId = c.getLong(c.getColumnIndexOrThrow("track_id"))
                val curAlbum = c.getString(c.getColumnIndexOrThrow("album")).orEmpty()

                val upd = ContentValues().apply {
                    put("track_id", if (session.trackId > 0L) session.trackId else curTrackId)
                    put("title", session.title)
                    if (session.artists.isNotEmpty()) put("artists_json", session.artistsJson)
                    if (session.album.isNotBlank() && curAlbum.isBlank()) put("album", session.album)
                    put("play_count", (curPlays + deltaPlays).coerceAtLeast(0L))
                    put("total_listen_ms", (curListen + deltaListen).coerceAtLeast(0L))
                    put("first_played_ms", minOf(curFirst.takeIf { it > 0L } ?: session.startedAtMs, session.startedAtMs))
                    put("last_played_ms", maxOf(curLast, session.startedAtMs))
                }
                db.update(TBL_SONG_STATS, upd, "song_key = ?", arrayOf(session.songKey))
            } else {
                val ins = ContentValues().apply {
                    put("song_key", session.songKey)
                    put("track_id", session.trackId)
                    put("title", session.title)
                    put("artists_json", session.artistsJson)
                    put("album", session.album)
                    put("play_count", deltaPlays.coerceAtLeast(0L))
                    put("total_listen_ms", deltaListen.coerceAtLeast(0L))
                    put("first_played_ms", session.startedAtMs)
                    put("last_played_ms", session.startedAtMs)
                }
                db.insertWithOnConflict(TBL_SONG_STATS, null, ins, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }
    }

    private fun applyDailyStatDelta(
        db: SQLiteDatabase,
        dateLocal: String,
        deltaPlays: Long,
        deltaListen: Long
    ) {
        val cursor = db.query(
            TBL_DAILY_STATS,
            null,
            "date_local = ?",
            arrayOf(dateLocal),
            null,
            null,
            null
        )
        cursor.use { c ->
            if (c.moveToFirst()) {
                val curPlays = c.getLong(c.getColumnIndexOrThrow("play_count"))
                val curListen = c.getLong(c.getColumnIndexOrThrow("total_listen_ms"))
                val upd = ContentValues().apply {
                    put("play_count", (curPlays + deltaPlays).coerceAtLeast(0L))
                    put("total_listen_ms", (curListen + deltaListen).coerceAtLeast(0L))
                }
                db.update(TBL_DAILY_STATS, upd, "date_local = ?", arrayOf(dateLocal))
            } else {
                val ins = ContentValues().apply {
                    put("date_local", dateLocal)
                    put("play_count", deltaPlays.coerceAtLeast(0L))
                    put("total_listen_ms", deltaListen.coerceAtLeast(0L))
                }
                db.insertWithOnConflict(TBL_DAILY_STATS, null, ins, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }
    }

    fun getDirtySessions(limit: Int = 200): List<LocalPlaySession> {
        synchronized(lock) {
            val db = readableDatabase
            val list = mutableListOf<LocalPlaySession>()
            val cursor = db.query(
                TBL_SESSIONS,
                null,
                "dirty = 1",
                null,
                null,
                null,
                "started_at_ms ASC",
                limit.coerceAtLeast(1).toString()
            )
            cursor.use { c ->
                while (c.moveToNext()) {
                    list.add(cursorToSession(c))
                }
            }
            return list
        }
    }

    fun getAllSessions(limit: Int = 5000): List<LocalPlaySession> {
        synchronized(lock) {
            val db = readableDatabase
            val list = mutableListOf<LocalPlaySession>()
            val cursor = db.query(
                TBL_SESSIONS,
                null,
                null,
                null,
                null,
                null,
                "started_at_ms DESC",
                limit.coerceAtLeast(1).toString()
            )
            cursor.use { c ->
                while (c.moveToNext()) {
                    list.add(cursorToSession(c))
                }
            }
            return list
        }
    }

    /**
     * Clears `dirty = 0` ONLY for [ackedIds] whose local `listened_ms` and `counted_play` still match
     * the synced snapshot. If playback continued while in-flight, keeps `dirty = 1`.
     */
    fun markSessionsAcked(
        ackedIds: List<String>,
        syncedSnapshots: Map<String, Pair<Long, Boolean>>
    ) {
        if (ackedIds.isEmpty()) return
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                ackedIds.forEach { sessionId ->
                    val current = querySessionByIdLocked(db, sessionId) ?: return@forEach
                    val sent = syncedSnapshots[sessionId]
                        ?: Pair(current.listenedMs, current.countedPlay)
                    val stillMatches = shouldClearDirtyAfterAck(
                        currentListenedMs = current.listenedMs,
                        currentCountedPlay = current.countedPlay,
                        ackedListenedMs = sent.first,
                        ackedCountedPlay = sent.second
                    )
                    val values = ContentValues().apply {
                        put("synced_listened_ms", maxOf(current.syncedListenedMs, sent.first))
                        put("synced_counted", if (current.syncedCounted || sent.second) 1 else 0)
                        put("dirty", if (stillMatches) 0 else 1)
                    }
                    db.update(TBL_SESSIONS, values, "session_id = ?", arrayOf(sessionId))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshOverviewLocked(db)
        }
    }

    /**
     * Recomputes `local_song_stats` and `local_daily_stats` directly from `local_play_sessions`.
     */
    fun rebuildDerivedCaches() {
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete(TBL_SONG_STATS, null, null)
                db.delete(TBL_DAILY_STATS, null, null)
                val watermarkedDates = HashSet<String>()
                db.query(
                    TBL_LEGACY_DAILY_WATERMARKS,
                    arrayOf("date_local", "imported_plays", "imported_ms"),
                    null,
                    null,
                    null,
                    null,
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        val date = c.getString(0)
                        val plays = c.getLong(1)
                        val ms = c.getLong(2)
                        watermarkedDates.add(date)
                        applyDailyStatDelta(db, date, plays, ms)
                    }
                }
                val all = mutableListOf<LocalPlaySession>()
                db.query(TBL_SESSIONS, null, null, null, null, null, "started_at_ms ASC").use { c ->
                    while (c.moveToNext()) all.add(cursorToSession(c))
                }
                all.forEach { s ->
                    val weight = if (s.countedPlay) s.playCountWeight.coerceAtLeast(1).toLong() else 0L
                    applySongStatDelta(
                        db = db,
                        session = s,
                        deltaPlays = weight,
                        deltaListen = s.listenedMs
                    )
                    val isSeed = s.sessionId.startsWith(PREFIX_KLIENT_SEED) ||
                        s.sessionId.startsWith(PREFIX_SYNKERD_SEED)
                    val isLegacyPlay = s.sessionId.startsWith(PREFIX_KLIENT_PLAY) ||
                        s.sessionId.startsWith(PREFIX_SYNKERD_PLAY)
                    if (!isSeed && !(isLegacyPlay && s.dateLocal in watermarkedDates)) {
                        applyDailyStatDelta(
                            db = db,
                            dateLocal = s.dateLocal,
                            deltaPlays = weight,
                            deltaListen = s.listenedMs
                        )
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshOverviewLocked(db)
        }
    }

    fun getMeta(key: String): String? {
        synchronized(lock) {
            val cursor = readableDatabase.query(
                TBL_SYNC_META,
                arrayOf("meta_value"),
                "meta_key = ?",
                arrayOf(key),
                null,
                null,
                null
            )
            return cursor.use { if (it.moveToFirst()) it.getString(0) else null }
        }
    }

    fun setMeta(key: String, value: String) {
        synchronized(lock) {
            val cv = ContentValues().apply {
                put("meta_key", key)
                put("meta_value", value)
            }
            writableDatabase.insertWithOnConflict(TBL_SYNC_META, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun addPlaybackTombstone(rawPath: String, deletedAtMs: Long = System.currentTimeMillis()) {
        if (rawPath.isBlank()) return
        synchronized(lock) {
            val cv = ContentValues().apply {
                put("raw_path", rawPath)
                put("deleted_at_ms", deletedAtMs)
            }
            writableDatabase.insertWithOnConflict(TBL_TOMBSTONES, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun getPlaybackTombstones(): List<PlaybackTombstone> {
        synchronized(lock) {
            val list = mutableListOf<PlaybackTombstone>()
            readableDatabase.query(TBL_TOMBSTONES, null, null, null, null, null, "deleted_at_ms ASC").use { c ->
                while (c.moveToNext()) {
                    list.add(
                        PlaybackTombstone(
                            rawPath = c.getString(c.getColumnIndexOrThrow("raw_path")),
                            deletedAtMs = c.getLong(c.getColumnIndexOrThrow("deleted_at_ms"))
                        )
                    )
                }
            }
            return list
        }
    }

    fun removePlaybackTombstone(rawPath: String) {
        synchronized(lock) {
            writableDatabase.delete(TBL_TOMBSTONES, "raw_path = ?", arrayOf(rawPath))
        }
    }

    fun findSampleSessionForSongKey(songKey: String): LocalPlaySession? {
        synchronized(lock) {
            readableDatabase.query(
                TBL_SESSIONS,
                null,
                "song_key = ?",
                arrayOf(songKey),
                null,
                null,
                "updated_at_ms DESC",
                "1"
            ).use { c ->
                return if (c.moveToFirst()) cursorToSession(c) else null
            }
        }
    }

    fun refreshOverview() {
        synchronized(lock) {
            refreshOverviewLocked(readableDatabase)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete(TBL_SESSIONS, null, null)
                db.delete(TBL_SONG_STATS, null, null)
                db.delete(TBL_DAILY_STATS, null, null)
                db.delete(TBL_TOMBSTONES, null, null)
                db.delete(TBL_SYNC_META, null, null)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshOverviewLocked(db)
        }
    }

    private fun refreshOverviewLocked(db: SQLiteDatabase) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayKey = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val weekStartKey = today.minusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE)

        val dailyRows = mutableListOf<LocalDailyStatRow>()
        val activeDates = HashSet<String>()
        var totalListen = 0L
        var totalPlays = 0L
        var todayListen = 0L
        var todayPlays = 0L
        var weekListen = 0L
        var weekPlays = 0L

        db.query(TBL_DAILY_STATS, null, null, null, null, null, "date_local DESC").use { c ->
            while (c.moveToNext()) {
                val date = c.getString(c.getColumnIndexOrThrow("date_local"))
                val plays = c.getLong(c.getColumnIndexOrThrow("play_count"))
                val listen = c.getLong(c.getColumnIndexOrThrow("total_listen_ms"))
                val row = LocalDailyStatRow(dateLocal = date, playCount = plays, totalListenMs = listen)
                dailyRows += row
                if (listen > 0L || plays > 0L) activeDates += date
                totalListen += listen
                totalPlays += plays
                if (date == todayKey) {
                    todayListen += listen
                    todayPlays += plays
                }
                if (date >= weekStartKey) {
                    weekListen += listen
                    weekPlays += plays
                }
            }
        }

        // Latest rawPath per song_key so offline UI can map artwork / play on tap
        val songRawPathMap = HashMap<String, String>()
        db.rawQuery(
            "SELECT song_key, raw_path FROM $TBL_SESSIONS WHERE raw_path != '' ORDER BY started_at_ms DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val k = c.getString(0) ?: continue
                val p = c.getString(1).orEmpty()
                if (p.isNotBlank() && !songRawPathMap.containsKey(k)) {
                    songRawPathMap[k] = p
                }
            }
        }

        val songStats = mutableListOf<LocalSongStatRow>()
        db.query(
            TBL_SONG_STATS,
            null,
            null,
            null,
            null,
            null,
            "total_listen_ms DESC, play_count DESC"
        ).use { c ->
            while (c.moveToNext()) {
                val songKey = c.getString(c.getColumnIndexOrThrow("song_key"))
                val trackId = c.getLong(c.getColumnIndexOrThrow("track_id"))
                val title = c.getString(c.getColumnIndexOrThrow("title"))
                val artistsJson = c.getString(c.getColumnIndexOrThrow("artists_json")).orEmpty()
                val album = c.getString(c.getColumnIndexOrThrow("album")).orEmpty()
                val plays = c.getLong(c.getColumnIndexOrThrow("play_count"))
                val listen = c.getLong(c.getColumnIndexOrThrow("total_listen_ms"))
                val firstMs = c.getLong(c.getColumnIndexOrThrow("first_played_ms"))
                val lastMs = c.getLong(c.getColumnIndexOrThrow("last_played_ms"))
                songStats += LocalSongStatRow(
                    songKey = songKey,
                    trackId = trackId,
                    title = title,
                    artists = LocalPlaySession.parseArtistsJson(artistsJson),
                    album = album,
                    playCount = plays,
                    totalListenMs = listen,
                    firstPlayedMs = firstMs,
                    lastPlayedMs = lastMs,
                    rawPath = songRawPathMap[songKey].orEmpty()
                )
            }
        }

        // Artist rollup derived from songStats
        val artistAgg = LinkedHashMap<String, Triple<Long, Long, MutableSet<String>>>()
        songStats.forEach { song ->
            val artistList = song.artists.ifEmpty { listOf("Unknown Artist") }
            artistList.forEach { rawArtist ->
                val clean = rawArtist.trim().ifBlank { "Unknown Artist" }
                val existing = artistAgg[clean]
                if (existing == null) {
                    artistAgg[clean] = Triple(song.playCount, song.totalListenMs, hashSetOf(song.songKey))
                } else {
                    existing.third.add(song.songKey)
                    artistAgg[clean] = Triple(
                        existing.first + song.playCount,
                        existing.second + song.totalListenMs,
                        existing.third
                    )
                }
            }
        }
        val topArtists = artistAgg.entries
            .map { (name, triple) ->
                ArtistStatSummary(
                    artist = name,
                    playCount = triple.first,
                    totalListenMs = triple.second,
                    trackCount = triple.third.size,
                    artistKey = SongKeyHelper.canonicalArtistKey(name)
                )
            }
            .sortedWith(compareByDescending<ArtistStatSummary> { it.totalListenMs }.thenByDescending { it.playCount })
            .take(15)

        val songTotalListen = songStats.sumOf { it.totalListenMs }
        val songTotalPlays = songStats.sumOf { it.playCount }
        val effectiveTotalListen = maxOf(totalListen, songTotalListen)
        val effectiveTotalPlays = maxOf(totalPlays, songTotalPlays)

        val recentSessions = mutableListOf<LocalPlaySession>()
        db.query(
            TBL_SESSIONS,
            null,
            "session_id NOT LIKE ? AND session_id NOT LIKE ?",
            arrayOf("$PREFIX_KLIENT_SEED%", "$PREFIX_SYNKERD_SEED%"),
            null,
            null,
            "started_at_ms DESC",
            "30"
        ).use { c ->
            while (c.moveToNext()) {
                recentSessions += cursorToSession(c)
            }
        }

        var pendingDirty = 0
        db.rawQuery("SELECT COUNT(*) FROM $TBL_SESSIONS WHERE dirty = 1", null).use { c ->
            if (c.moveToFirst()) pendingDirty = c.getInt(0)
        }

        val sourceBreakdown = mutableListOf<SourceDeviceStatSummary>()
        db.rawQuery(
            "SELECT source_app, COALESCE(SUM(CASE WHEN counted_play=1 THEN play_count_weight ELSE 0 END),0), COALESCE(SUM(listened_ms),0) FROM $TBL_SESSIONS GROUP BY source_app ORDER BY SUM(listened_ms) DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                sourceBreakdown += SourceDeviceStatSummary(
                    sourceApp = c.getString(0).orEmpty().ifBlank { LocalPlaySession.DEFAULT_SOURCE_APP },
                    playCount = c.getLong(1),
                    totalListenMs = c.getLong(2)
                )
            }
        }

        val dailyByDate = dailyRows.associateBy { it.dateLocal }
        val chartDays = (13 downTo 0).map { daysAgo ->
            val key = today.minusDays(daysAgo.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
            dailyByDate[key] ?: LocalDailyStatRow(dateLocal = key, playCount = 0L, totalListenMs = 0L)
        }
        val weekActiveDays = (6 downTo 0).count { daysAgo ->
            val key = today.minusDays(daysAgo.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
            val row = dailyByDate[key]
            row != null && (row.playCount > 0L || row.totalListenMs > 0L)
        }

        // Compute range-specific unique song counts & top song rankings for Today and Last 7 Days
        val todaySongMap = LinkedHashMap<String, LocalSongStatRow>()
        val weekSongMap = LinkedHashMap<String, LocalSongStatRow>()
        db.query(
            TBL_SESSIONS,
            null,
            "date_local >= ? AND session_id NOT LIKE ? AND session_id NOT LIKE ?",
            arrayOf(weekStartKey, "$PREFIX_KLIENT_SEED%", "$PREFIX_SYNKERD_SEED%"),
            null,
            null,
            "started_at_ms DESC"
        ).use { c ->
            while (c.moveToNext()) {
                val s = cursorToSession(c)
                if (s.listenedMs <= 0L && !s.countedPlay) continue
                val playInc = if (s.countedPlay) s.playCountWeight.coerceAtLeast(1).toLong() else 0L
                val existingWeek = weekSongMap[s.songKey]
                weekSongMap[s.songKey] = if (existingWeek == null) {
                    LocalSongStatRow(
                        songKey = s.songKey,
                        trackId = s.trackId,
                        title = s.title,
                        artists = s.artists,
                        album = s.album,
                        playCount = playInc,
                        totalListenMs = s.listenedMs,
                        firstPlayedMs = s.startedAtMs,
                        lastPlayedMs = s.startedAtMs,
                        rawPath = s.rawPath.ifBlank { songRawPathMap[s.songKey].orEmpty() }
                    )
                } else {
                    existingWeek.copy(
                        playCount = existingWeek.playCount + playInc,
                        totalListenMs = existingWeek.totalListenMs + s.listenedMs,
                        firstPlayedMs = minOf(existingWeek.firstPlayedMs, s.startedAtMs),
                        lastPlayedMs = maxOf(existingWeek.lastPlayedMs, s.startedAtMs),
                        rawPath = existingWeek.rawPath.ifBlank { s.rawPath }
                    )
                }

                if (s.dateLocal == todayKey) {
                    val existingToday = todaySongMap[s.songKey]
                    todaySongMap[s.songKey] = if (existingToday == null) {
                        LocalSongStatRow(
                            songKey = s.songKey,
                            trackId = s.trackId,
                            title = s.title,
                            artists = s.artists,
                            album = s.album,
                            playCount = playInc,
                            totalListenMs = s.listenedMs,
                            firstPlayedMs = s.startedAtMs,
                            lastPlayedMs = s.startedAtMs,
                            rawPath = s.rawPath.ifBlank { songRawPathMap[s.songKey].orEmpty() }
                        )
                    } else {
                        existingToday.copy(
                            playCount = existingToday.playCount + playInc,
                            totalListenMs = existingToday.totalListenMs + s.listenedMs,
                            firstPlayedMs = minOf(existingToday.firstPlayedMs, s.startedAtMs),
                            lastPlayedMs = maxOf(existingToday.lastPlayedMs, s.startedAtMs),
                            rawPath = existingToday.rawPath.ifBlank { s.rawPath }
                        )
                    }
                }
            }
        }
        val todayTop = todaySongMap.values
            .sortedWith(compareByDescending<LocalSongStatRow> { it.totalListenMs }.thenByDescending { it.playCount })
        val weekTop = weekSongMap.values
            .sortedWith(compareByDescending<LocalSongStatRow> { it.totalListenMs }.thenByDescending { it.playCount })

        _overview.value = MusicStatsOverview(
            todayListenMs = todayListen,
            todayPlayCount = todayPlays,
            todayUniqueSongsCount = todayTop.size,
            weekListenMs = weekListen,
            weekPlayCount = weekPlays,
            weekUniqueSongsCount = weekTop.size,
            weekActiveDaysCount = weekActiveDays,
            totalListenMs = effectiveTotalListen,
            totalPlayCount = effectiveTotalPlays,
            uniqueSongsCount = songStats.size,
            activeDaysCount = activeDates.size,
            streakDays = computeListeningStreakDays(activeDates, today),
            pendingDirtyCount = pendingDirty,
            topSongs = songStats.take(25),
            todayTopSongs = todayTop.take(25),
            weekTopSongs = weekTop.take(25),
            topArtists = topArtists,
            dailyHistory = chartDays,
            recentSessions = recentSessions,
            sourceBreakdown = sourceBreakdown,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private fun querySessionByIdLocked(db: SQLiteDatabase, sessionId: String): LocalPlaySession? {
        db.query(
            TBL_SESSIONS,
            null,
            "session_id = ?",
            arrayOf(sessionId),
            null,
            null,
            null
        ).use { c ->
            return if (c.moveToFirst()) cursorToSession(c) else null
        }
    }

    private fun cursorToSession(c: android.database.Cursor): LocalPlaySession {
        return LocalPlaySession(
            sessionId = c.getString(c.getColumnIndexOrThrow("session_id")),
            songKey = c.getString(c.getColumnIndexOrThrow("song_key")),
            trackId = c.getLong(c.getColumnIndexOrThrow("track_id")),
            rawPath = c.getString(c.getColumnIndexOrThrow("raw_path")).orEmpty(),
            title = c.getString(c.getColumnIndexOrThrow("title")),
            artists = LocalPlaySession.parseArtistsJson(
                c.getString(c.getColumnIndexOrThrow("artists_json")).orEmpty()
            ),
            album = c.getString(c.getColumnIndexOrThrow("album")).orEmpty(),
            sourceApp = c.getString(c.getColumnIndexOrThrow("source_app")),
            startedAtMs = c.getLong(c.getColumnIndexOrThrow("started_at_ms")),
            dateLocal = c.getString(c.getColumnIndexOrThrow("date_local")),
            tzOffsetMin = c.getInt(c.getColumnIndexOrThrow("tz_offset_min")),
            listenedMs = c.getLong(c.getColumnIndexOrThrow("listened_ms")),
            durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms")),
            countedPlay = c.getInt(c.getColumnIndexOrThrow("counted_play")) == 1,
            playCountWeight = c.getColumnIndex("play_count_weight").let { idx ->
                if (idx >= 0 && !c.isNull(idx)) c.getInt(idx) else 1
            },
            completed = c.getInt(c.getColumnIndexOrThrow("completed")) == 1,
            dirty = c.getInt(c.getColumnIndexOrThrow("dirty")) == 1,
            syncedListenedMs = c.getLong(c.getColumnIndexOrThrow("synced_listened_ms")),
            syncedCounted = c.getInt(c.getColumnIndexOrThrow("synced_counted")) == 1,
            updatedAtMs = c.getLong(c.getColumnIndexOrThrow("updated_at_ms"))
        )
    }

    companion object {
        private const val DB_NAME = "aaxion_music_stats.db"
        private const val DB_VERSION = 2

        private const val TBL_SESSIONS = "local_play_sessions"
        private const val TBL_SONG_STATS = "local_song_stats"
        private const val TBL_DAILY_STATS = "local_daily_stats"
        private const val TBL_SYNC_META = "local_sync_meta"
        private const val TBL_TOMBSTONES = "local_playback_tombstones"
        private const val TBL_LEGACY_DAILY_WATERMARKS = "local_legacy_daily_watermarks"

        const val PREFIX_KLIENT_PLAY = "klient_play:"
        const val PREFIX_KLIENT_SEED = "klient_seed:"
        const val PREFIX_SYNKERD_PLAY = "synkerd_play:"
        const val PREFIX_SYNKERD_SEED = "synkerd_seed:"
        private const val PROXIMITY_DEDUP_MS = 15_000L

        const val META_LAST_MUSIC_PULL_MS = "last_music_pull_ms"
        const val META_PULL_CURSOR_V2_DONE = "pull_cursor_v2_done"
        const val META_LAST_PLAYBACK_PULL_MS = "last_playback_pull_ms"
        const val META_LAST_BACKUP_MS = "last_backup_ms"
        const val META_SERVER_SYNC_SUPPORTED = "server_sync_supported"
        const val META_SERVER_SYNC_CHECKED_MS = "server_sync_checked_ms"
        const val META_UPLOADED_ARTWORK_KEYS = "uploaded_artwork_keys"
        const val META_PREFS_DIRTY = "playback_prefs_dirty"
        const val META_QUEUE_REVISION = "synced_queue_revision"

        @Volatile
        private var instance: MusicStatsDb? = null

        fun getInstance(context: Context): MusicStatsDb {
            return instance ?: synchronized(this) {
                instance ?: MusicStatsDb(context.applicationContext).also { instance = it }
            }
        }
    }
}
