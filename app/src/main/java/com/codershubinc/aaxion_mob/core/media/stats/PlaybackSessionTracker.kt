package com.codershubinc.aaxion_mob.core.media.stats

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Immutable local playback session snapshot persisted in `local_play_sessions`.
 */
data class LocalPlaySession(
    val sessionId: String,
    val songKey: String,
    val trackId: Long = 0L,
    val rawPath: String = "",
    val title: String,
    val artists: List<String> = emptyList(),
    val album: String = "",
    val sourceApp: String = DEFAULT_SOURCE_APP,
    val startedAtMs: Long,
    val dateLocal: String,
    val tzOffsetMin: Int,
    val listenedMs: Long = 0L,
    val durationMs: Long = 0L,
    val countedPlay: Boolean = false,
    val playCountWeight: Int = 1,
    val completed: Boolean = false,
    val dirty: Boolean = true,
    val syncedListenedMs: Long = 0L,
    val syncedCounted: Boolean = false,
    val updatedAtMs: Long = startedAtMs
) {
    val artistsJson: String
        get() = GSON.toJson(artists)

    companion object {
        const val DEFAULT_SOURCE_APP = "aaxion_mob"
        private val GSON = Gson()
        private val LIST_TYPE = TypeToken.getParameterized(List::class.java, String::class.java).type

        fun parseArtistsJson(json: String): List<String> =
            runCatching { GSON.fromJson<List<String>>(json, LIST_TYPE).orEmpty() }.getOrElse { emptyList() }
    }
}

/**
 * Metadata descriptor starting a tracked listening session.
 */
data class TrackedMusicMetadata(
    val trackId: Long = 0L,
    val rawPath: String = "",
    val title: String,
    val rawArtist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val sourceApp: String = LocalPlaySession.DEFAULT_SOURCE_APP
) {
    val artists: List<String> = SongKeyHelper.splitArtists(rawArtist)
    val songKey: String = SongKeyHelper.buildSongKey(title, artists)
}

/**
 * Pure elapsed-`Playing` stopwatch enforcing all playback measurement rules:
 * - Only accumulates time while actively playing & unbuffered (pauses and seeks excluded).
 * - Clamps each elapsed tick to `<= 2_000ms` so thread stalls cannot inflate stats.
 * - Mints distinct UUID `session_id`s on repeat-1 loop restarts and midnight boundaries.
 * - Applies play count thresholds & duration clamping cleanly.
 */
class ActivePlaySessionStopwatch(
    private val elapsedRealtimeClock: () -> Long = { System.currentTimeMillis() },
    private val utcClock: () -> Long = { System.currentTimeMillis() },
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val uuidProvider: () -> String = { UUID.randomUUID().toString() }
) {
    private var activeMeta: TrackedMusicMetadata? = null
    private var activeSession: LocalPlaySession? = null
    private var isPlayingNow: Boolean = false
    private var lastTickElapsedMs: Long = 0L
    private var lastDbFlushElapsedMs: Long = 0L

    fun currentSession(): LocalPlaySession? = activeSession

    /**
     * Begins a fresh session for [meta]. If another session is active, caller should finalize it first.
     */
    fun startNewSession(meta: TrackedMusicMetadata, startPlaying: Boolean = false): LocalPlaySession {
        val nowUtc = utcClock()
        val zone = zoneProvider()
        val created = createSessionAt(meta, nowUtc, zone)
        activeMeta = meta
        activeSession = created
        isPlayingNow = startPlaying
        val nowElapsed = elapsedRealtimeClock()
        lastTickElapsedMs = nowElapsed
        lastDbFlushElapsedMs = nowElapsed
        return created
    }

    /**
     * Updates active duration (for tracks whose duration is learned in `onPrepared`) and playing state,
     * accumulating elapsed wall time while `playing == true` and handling midnight crossings cleanly.
     *
     * @return pair of `(completedPreMidnightSession, currentActiveSession)` when updated,
     * or `(null, null)` if no session is active.
     */
    fun tick(
        isPlaying: Boolean,
        durationMs: Long = 0L
    ): Pair<LocalPlaySession?, LocalPlaySession?> {
        val cur = activeSession ?: return Pair(null, null)
        val meta = activeMeta ?: return Pair(null, null)

        val nowElapsed = elapsedRealtimeClock()
        val nowUtc = utcClock()
        val zone = zoneProvider()

        var closedPreMidnight: LocalPlaySession? = null
        var working = if (durationMs > 0L && cur.durationMs != durationMs) {
            cur.copy(durationMs = durationMs)
        } else {
            cur
        }

        if (isPlayingNow && isPlaying) {
            val rawDelta = (nowElapsed - lastTickElapsedMs).coerceIn(0L, MAX_TICK_DELTA_MS)
            if (rawDelta > 0L) {
                val curDate = working.dateLocal
                val nowDate = formatDateLocal(nowUtc, zone)
                if (nowDate != curDate) {
                    // Split across midnight: finalize pre-midnight session cleanly, mint continuation session
                    val midnightBoundaryUtc = startOfLocalDayUtcMs(nowDate, zone)
                    val preDelta = (rawDelta - (nowUtc - midnightBoundaryUtc).coerceAtLeast(0L))
                        .coerceIn(0L, rawDelta)
                    val postDelta = (rawDelta - preDelta).coerceAtLeast(0L)

                    val finalizedPre = applyDelta(working, preDelta, completed = false, nowUtc = midnightBoundaryUtc - 1L)
                    closedPreMidnight = finalizedPre

                    val nextMeta = if (working.durationMs > 0L) meta.copy(durationMs = working.durationMs) else meta
                    val continued = createSessionAt(nextMeta, nowUtc, zone)
                    working = applyDelta(continued, postDelta, completed = false, nowUtc = nowUtc)
                } else {
                    working = applyDelta(working, rawDelta, completed = false, nowUtc = nowUtc)
                }
            }
        }

        isPlayingNow = isPlaying
        lastTickElapsedMs = nowElapsed
        activeSession = working
        return Pair(closedPreMidnight, working)
    }

    /**
     * Marks whether periodic DB persistence (`>= 15_000 ms` since last flush) is due.
     */
    fun isPeriodicFlushDue(intervalMs: Long = FLUSH_INTERVAL_MS): Boolean {
        val nowElapsed = elapsedRealtimeClock()
        return activeSession != null && (nowElapsed - lastDbFlushElapsedMs) >= intervalMs
    }

    fun markFlushed() {
        lastDbFlushElapsedMs = elapsedRealtimeClock()
    }

    /**
     * Finalizes the current session on pause / switch / completion / stop without closing if [keepActive] is true,
     * or closes it cleanly on switch / loop / stop.
     */
    fun flushOrFinish(markCompleted: Boolean = false, closeSession: Boolean = false): LocalPlaySession? {
        val (_, working) = tick(isPlaying = false, durationMs = activeSession?.durationMs ?: 0L)
        val target = working ?: activeSession ?: return null
        val updated = if (markCompleted && !target.completed) {
            target.copy(
                completed = true,
                dirty = true,
                updatedAtMs = utcClock()
            )
        } else {
            target
        }
        activeSession = if (closeSession) null else updated
        if (closeSession) {
            activeMeta = null
            isPlayingNow = false
        }
        markFlushed()
        return updated
    }

    /**
     * Handles Repeat-1 / loop restart cleanly: finalizes old session as completed and returns both
     * `(finalizedOldSession, newlyStartedLoopSession)` with a distinct `sessionId`.
     */
    fun restartForLoop(durationMs: Long = 0L): Pair<LocalPlaySession?, LocalPlaySession?> {
        val meta = activeMeta ?: return Pair(null, null)
        val oldCompleted = flushOrFinish(markCompleted = true, closeSession = false)
        val effectiveMeta = if (durationMs > 0L) meta.copy(durationMs = durationMs) else meta
        val nextSession = startNewSession(effectiveMeta, startPlaying = true)
        return Pair(oldCompleted, nextSession)
    }

    private fun createSessionAt(
        meta: TrackedMusicMetadata,
        nowUtc: Long,
        zone: ZoneId
    ): LocalPlaySession {
        return LocalPlaySession(
            sessionId = uuidProvider(),
            songKey = meta.songKey,
            trackId = meta.trackId,
            rawPath = meta.rawPath,
            title = meta.title,
            artists = meta.artists,
            album = meta.album,
            sourceApp = meta.sourceApp,
            startedAtMs = nowUtc,
            dateLocal = formatDateLocal(nowUtc, zone),
            tzOffsetMin = tzOffsetMinutes(nowUtc, zone),
            listenedMs = 0L,
            durationMs = meta.durationMs.coerceAtLeast(0L),
            countedPlay = false,
            completed = false,
            dirty = true,
            syncedListenedMs = 0L,
            syncedCounted = false,
            updatedAtMs = nowUtc
        )
    }

    private fun applyDelta(
        session: LocalPlaySession,
        deltaMs: Long,
        completed: Boolean,
        nowUtc: Long
    ): LocalPlaySession {
        if (deltaMs <= 0L && !completed) return session
        val clampedTotal = clampListenedMs(session.listenedMs + deltaMs, session.durationMs)
        val nowCounted = session.countedPlay || shouldCountPlay(clampedTotal, session.durationMs)
        val nowCompleted = session.completed || completed ||
            (session.durationMs > 0L && clampedTotal >= (session.durationMs * 0.90).toLong())
        val isDirty = (clampedTotal > session.syncedListenedMs) ||
            (nowCounted && !session.syncedCounted) ||
            (nowCompleted && !session.completed) ||
            session.dirty
        return session.copy(
            listenedMs = clampedTotal,
            countedPlay = nowCounted,
            completed = nowCompleted,
            dirty = isDirty,
            updatedAtMs = nowUtc
        )
    }

    companion object {
        const val MAX_TICK_DELTA_MS = 2_000L
        const val FLUSH_INTERVAL_MS = 15_000L
        private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE

        fun clampListenedMs(listenedMs: Long, durationMs: Long): Long {
            val ceiling = if (durationMs > 0L) {
                maxOf((durationMs * 1.5).toLong(), 10 * 60 * 1000L)
            } else {
                15 * 60 * 1000L
            }
            return listenedMs.coerceIn(0L, ceiling)
        }

        fun shouldCountPlay(listenedMs: Long, durationMs: Long): Boolean {
            return when {
                durationMs >= 20_000L -> listenedMs >= minOf(durationMs / 2L, 30_000L)
                durationMs in 1L..19_999L -> listenedMs >= maxOf(durationMs / 2L, 5_000L)
                else -> listenedMs >= 30_000L
            }
        }

        fun formatDateLocal(utcMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
            return ZonedDateTime.ofInstant(Instant.ofEpochMilli(utcMs), zoneId).format(DATE_FMT)
        }

        fun tzOffsetMinutes(utcMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int {
            return ZonedDateTime.ofInstant(Instant.ofEpochMilli(utcMs), zoneId).offset.totalSeconds / 60
        }

        fun startOfLocalDayUtcMs(dateLocal: String, zoneId: ZoneId): Long {
            val localDate = java.time.LocalDate.parse(dateLocal, DATE_FMT)
            return localDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
    }
}
