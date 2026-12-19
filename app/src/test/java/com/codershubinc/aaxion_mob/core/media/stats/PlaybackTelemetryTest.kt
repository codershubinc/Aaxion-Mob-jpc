package com.codershubinc.aaxion_mob.core.media.stats

import com.codershubinc.aaxion_mob.core.data.VideoPlaybackMeta
import com.codershubinc.aaxion_mob.core.data.computeListeningStreakDays
import com.codershubinc.aaxion_mob.core.data.shouldClearDirtyAfterAck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class PlaybackTelemetryTest {

    @Test
    fun `song key normalizes punctuation and splits featured artists consistently`() {
        val artists = SongKeyHelper.splitArtists("Daft Punk ft. Pharrell Williams & Nile Rodgers")
        assertEquals(listOf("Daft Punk", "Pharrell Williams", "Nile Rodgers"), artists)

        val keyA = SongKeyHelper.buildSongKey("Get Lucky (Radio Edit)", artists)
        val keyB = SongKeyHelper.buildSongKey("  get   lucky (radio edit)  ", listOf("Nile Rodgers", "daft punk", "Pharrell Williams"))
        assertEquals(32, keyA.length)
        assertEquals(keyA, keyB)
    }

    @Test
    fun `stopwatch measures only active playing wall time and excludes pauses`() {
        var fakeClockMs = 1_000_000L
        var seq = 0
        val sw = ActivePlaySessionStopwatch(
            elapsedRealtimeClock = { fakeClockMs },
            utcClock = { fakeClockMs },
            zoneProvider = { ZoneOffset.UTC },
            uuidProvider = { "sess-${++seq}" }
        )

        val started = sw.startNewSession(
            meta = TrackedMusicMetadata(
                trackId = 7L,
                rawPath = "/music/song.mp3",
                title = "Midnight City",
                rawArtist = "M83",
                durationMs = 240_000L
            ),
            startPlaying = false
        )
        assertEquals("sess-1", started.sessionId)

        // Buffering for 20s must NOT accumulate listening time
        fakeClockMs += 20_000L
        sw.tick(isPlaying = false, durationMs = 240_000L)
        assertEquals(0L, sw.currentSession()?.listenedMs)

        // Playing ticks accumulate in <= 2s steps until threshold crossed (30s)
        sw.tick(isPlaying = true, durationMs = 240_000L)
        repeat(20) {
            fakeClockMs += 1_500L
            sw.tick(isPlaying = true, durationMs = 240_000L)
        }
        val activeAfter30s = sw.currentSession()
        assertNotNull(activeAfter30s)
        assertEquals(30_000L, activeAfter30s!!.listenedMs)
        assertTrue(activeAfter30s.countedPlay)

        // Pause for 45s: listenedMs must NOT advance
        sw.flushOrFinish(markCompleted = false, closeSession = false)
        fakeClockMs += 45_000L
        val afterPause = sw.flushOrFinish(markCompleted = false, closeSession = false)
        assertEquals(30_000L, afterPause?.listenedMs)
    }

    @Test
    fun `repeat 1 loop mints new distinct sessionId and marks previous completed`() {
        var fakeClockMs = 2_000_000L
        var seq = 0
        val sw = ActivePlaySessionStopwatch(
            elapsedRealtimeClock = { fakeClockMs },
            utcClock = { fakeClockMs },
            zoneProvider = { ZoneOffset.UTC },
            uuidProvider = { "loop-${++seq}" }
        )

        sw.startNewSession(
            meta = TrackedMusicMetadata(title = "Loop Song", rawArtist = "Artist", durationMs = 45_000L),
            startPlaying = true
        )
        repeat(15) {
            fakeClockMs += 1_800L
            sw.tick(isPlaying = true, durationMs = 45_000L)
        }

        val (oldCompleted, newLoop) = sw.restartForLoop(durationMs = 45_000L)
        assertNotNull(oldCompleted)
        assertNotNull(newLoop)
        assertNotEquals(oldCompleted!!.sessionId, newLoop!!.sessionId)
        assertTrue(oldCompleted.completed)
        assertTrue(oldCompleted.countedPlay)
        assertEquals(0L, newLoop.listenedMs)
        assertFalse(newLoop.countedPlay)
    }

    @Test
    fun `midnight boundary splits listened time across UTC dates cleanly`() {
        val beforeMidnight = ZonedDateTime.of(2026, 12, 18, 23, 59, 59, 500_000_000, ZoneOffset.UTC)
            .toInstant().toEpochMilli()
        var clockMs = beforeMidnight
        var seq = 0
        val sw = ActivePlaySessionStopwatch(
            elapsedRealtimeClock = { clockMs },
            utcClock = { clockMs },
            zoneProvider = { ZoneOffset.UTC },
            uuidProvider = { "mid-${++seq}" }
        )

        val s1 = sw.startNewSession(
            meta = TrackedMusicMetadata(title = "Night Track", durationMs = 120_000L),
            startPlaying = true
        )
        assertEquals("2026-12-18", s1.dateLocal)

        // Advance 1_500ms: crosses from 23:59:59.500 to 00:00:01.000
        clockMs += 1_500L
        val (preMidnight, continued) = sw.tick(isPlaying = true, durationMs = 120_000L)
        assertNotNull(preMidnight)
        assertNotNull(continued)
        assertEquals("2026-12-18", preMidnight!!.dateLocal)
        assertEquals(500L, preMidnight.listenedMs)
        assertEquals("2026-12-19", continued!!.dateLocal)
        assertEquals(1_000L, continued.listenedMs)
        assertNotEquals(preMidnight.sessionId, continued.sessionId)
    }

    @Test
    fun `sync classifier pauses gracefully on 404 or 501 without dropping dirty check`() {
        assertEquals(ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE, classifySyncHttpResponse(404))
        assertEquals(ServerSyncSupportState.UNAVAILABLE_PRE_UPGRADE, classifySyncHttpResponse(501))
        assertEquals(ServerSyncSupportState.SUPPORTED, classifySyncHttpResponse(200))
        assertEquals(ServerSyncSupportState.UNKNOWN, classifySyncHttpResponse(503))

        // Ack protection: only clear dirty if no newer listen progress accumulated in flight
        assertTrue(shouldClearDirtyAfterAck(15_000L, true, 15_000L, true))
        assertFalse(shouldClearDirtyAfterAck(22_000L, true, 15_000L, false))
    }

    @Test
    fun `backup codec round trips gzipped envelope and prunes old snapshots`() {
        val envelope = StatsBackupEnvelope(
            version = 1,
            exportedAtMs = 123456789L,
            device = BackupDeviceDto(deviceId = "dev-1", deviceName = "Pixel Tablet", platform = "android"),
            musicSessions = listOf(
                BackupMusicSessionDto(
                    sessionId = "s-1",
                    songKey = "k-1",
                    trackId = 9L,
                    rawPath = "/music/a.flac",
                    title = "Track A",
                    artists = listOf("Artist A"),
                    startedAtMs = 1000L,
                    dateLocal = "2026-12-19",
                    listenedMs = 45_000L,
                    durationMs = 180_000L,
                    countedPlay = true,
                    completed = false
                )
            ),
            playbackProgress = listOf(
                PlaybackSyncItemDto(
                    rawPath = "/movies/dune.mkv",
                    mediaType = "movie",
                    title = "Dune Part Two",
                    positionMs = 120_000L,
                    durationMs = 900_000L,
                    fileSize = 4_000_000_000L
                )
            ),
            playbackPrefs = PlaybackPrefsDto(preferredAudioLang = "eng", subtitlesEnabled = true)
        )

        val gz = StatsBackupCodec.encodeGzipJson(envelope)
        val decoded = StatsBackupCodec.decodeGzipOrPlain(gz)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.musicSessions.size)
        assertEquals("s-1", decoded.musicSessions.first().sessionId)
        assertEquals("/movies/dune.mkv", decoded.playbackProgress.first().rawPath)
        assertEquals("eng", decoded.playbackPrefs?.preferredAudioLang)

        val tmpDir = Files.createTempDirectory("aaxion_backup_prune").toFile()
        try {
            (10..19).forEach { day ->
                File(tmpDir, "music_stats_2026-12-$day.json.gz").writeText("test")
            }
            StatsBackupCodec.pruneOldBackups(tmpDir, retainCount = 7)
            val remaining = tmpDir.listFiles()?.map { it.name }?.sorted().orEmpty()
            assertEquals(7, remaining.size)
            assertFalse(remaining.contains("music_stats_2026-12-10.json.gz"))
            assertTrue(remaining.contains("music_stats_2026-12-19.json.gz"))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `video resume strips tokens and applies LWW plus 90pct watched protection`() {
        val cleaned = VideoPlaybackMeta.stripTokenQueryParams(
            "http://192.168.1.50:8080/api/v1/stream?path=/m/x.mkv&tkn=secret_token_123"
        )
        assertFalse(cleaned.contains("secret_token_123"))
        assertEquals("http://192.168.1.50:8080/api/v1/stream?path=/m/x.mkv", cleaned)

        assertEquals("", VideoPlaybackMeta.sanitizeArtworkHint("http://192.168.1.50/api/v1/artwork?tkn=abc"))
        assertEquals(
            "https://m.media-amazon.com/images/poster.jpg",
            VideoPlaybackMeta.sanitizeArtworkHint("https://m.media-amazon.com/images/poster.jpg")
        )

        // Newer zero position without watched=true must NOT clobber active local resume
        assertFalse(
            VideoPlaybackMeta.shouldAcceptRemoteProgress(
                localPositionMs = 45_000L,
                localUpdatedAtMs = 1_000L,
                remotePositionMs = 0L,
                remoteUpdatedAtMs = 5_000L,
                remoteIsWatched = false
            )
        )
        // Newer watched=true CAN overwrite cleanly
        assertTrue(
            VideoPlaybackMeta.shouldAcceptRemoteProgress(
                localPositionMs = 45_000L,
                localUpdatedAtMs = 1_000L,
                remotePositionMs = 0L,
                remoteUpdatedAtMs = 5_000L,
                remoteIsWatched = true
            )
        )

        val streak = computeListeningStreakDays(
            activeDates = setOf("2026-12-19", "2026-12-18", "2026-12-17", "2026-12-15"),
            today = LocalDate.of(2026, 12, 19)
        )
        assertEquals(3, streak)
    }
}
