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

    @Test
    fun `legacy synker klient json discards 180000 play duration and preserves residual seed totals plus base64 artwork`() {
        val sampleJpgBase64 = java.util.Base64.getEncoder().encodeToString(byteArrayOf(-1, -40, -1, -32, 0, 16, 74, 70))
        val klientJson = """
            {
              "device_id": "9f8e7d6c",
              "device_name": "Xiaomi Pad",
              "override_server_stats": true,
              "total_seconds": 2700,
              "total_plays": 15,
              "tracks": [
                {
                  "song_id": "a1b2c3d4e5f60708",
                  "title": "Awari",
                  "artists": ["Adnan Dhool", "Momina Mustehsin"],
                  "album": "Ek Villain",
                  "play_count": 15,
                  "first_played": 1760000000000,
                  "last_played": 1766000000000,
                  "total_seconds": 2700,
                  "artwork_data": "$sampleJpgBase64"
                }
              ],
              "daily_stats": [
                { "date": "2026-12-18", "total_seconds": 1820, "play_count": 9 }
              ],
              "plays": [
                { "song_id": "a1b2c3d4e5f60708", "title": "Awari", "artists": ["Adnan Dhool", "Momina Mustehsin"], "timestamp": 1766000001000, "duration_ms": 180000 },
                { "song_id": "a1b2c3d4e5f60708", "title": "Awari", "artists": ["Adnan Dhool", "Momina Mustehsin"], "timestamp": 1766000501000, "duration_ms": 180000 },
                { "song_id": "a1b2c3d4e5f60708", "title": "Awari", "artists": ["Adnan Dhool", "Momina Mustehsin"], "timestamp": 1766000901000, "duration_ms": 180000 }
              ]
            }
        """.trimIndent()

        val detected = LegacySynkerParser.parseAuto(
            klientJson.toByteArray(Charsets.UTF_8),
            java.time.ZoneOffset.UTC
        )
        assertTrue(detected is DetectedBackupPayload.LegacySynker)
        val parsed = (detected as DetectedBackupPayload.LegacySynker).parsed
        assertEquals("klient", parsed.formatLabel)
        assertEquals("9f8e7d6c", parsed.deviceId)
        assertEquals(3, parsed.timestampedPlays.size)
        assertEquals(3, parsed.totalDiscardedPlayDurations)
        // Must discard hardcoded 180000 ms so real duration isn't inflated
        assertTrue(parsed.timestampedPlays.all { it.listenedMs == 0L && it.playCountWeight == 1 && it.countedPlay })
        assertEquals(1, parsed.residualSeeds.size)
        val seed = parsed.residualSeeds.first()
        assertEquals("klient_seed:9f8e7d6c:a1b2c3d4e5f60708", seed.sessionId)
        assertEquals(2_700_000L, seed.listenedMs)
        assertEquals(12, seed.playCountWeight) // 15 total - 3 timestamped plays
        assertEquals(1, parsed.dailyWatermarks.size)
        assertEquals(1_820_000L, parsed.dailyWatermarks.first().importedMs)
        assertEquals(9L, parsed.dailyWatermarks.first().importedPlays)
        assertTrue(parsed.artworkJpegsBySongKey.containsKey(seed.songKey))
    }

    @Test
    fun `legacy synkerd daemon json parses tracks object map and rfc3339 timestamps cleanly`() {
        val synkerdJson = """
            {
              "version": "0.0.1",
              "devices": [{ "device_id": "desk-1", "device_name": "Linux Desktop" }],
              "last_device": "desk-1",
              "tracks": {
                "deadbeef12345678": {
                  "song_id": "deadbeef12345678",
                  "title": "Starboy",
                  "artists": ["The Weeknd", "Daft Punk"],
                  "album": "Starboy",
                  "play_count": 4,
                  "first_played": "2026-12-10T10:15:30Z",
                  "last_played": "2026-12-18T21:00:00Z",
                  "total_seconds": 880
                }
              },
              "recent_plays": [
                { "event_id": "ev-1", "song_id": "deadbeef12345678", "device_id": "desk-1", "unix_timestamp": 1766091600, "duration_ms": 0 }
              ],
              "daily_stats": [
                { "date": "2026-12-18", "total_seconds": 440, "play_count": 2 }
              ]
            }
        """.trimIndent()

        val detected = LegacySynkerParser.parseAuto(
            synkerdJson.toByteArray(Charsets.UTF_8),
            java.time.ZoneOffset.UTC
        )
        assertTrue(detected is DetectedBackupPayload.LegacySynker)
        val parsed = (detected as DetectedBackupPayload.LegacySynker).parsed
        assertEquals("synkerd", parsed.formatLabel)
        assertEquals("desk-1", parsed.deviceId)
        assertEquals(1, parsed.timestampedPlays.size)
        assertEquals("ev-1", parsed.timestampedPlays.first().sessionId)
        // unix_timestamp 1766091600 (seconds) normalized cleanly to ms
        assertEquals(1_766_091_600_000L, parsed.timestampedPlays.first().startedAtMs)
        assertEquals(1, parsed.residualSeeds.size)
        assertEquals(880_000L, parsed.residualSeeds.first().listenedMs)
        assertEquals(3, parsed.residualSeeds.first().playCountWeight)
        assertTrue(parsed.residualSeeds.first().startedAtMs > 1_700_000_000_000L)
    }

    @Test
    fun `auto format detector distinguishes gzipped aaxion v1 backup cleanly`() {
        val env = StatsBackupEnvelope(
            version = 1,
            device = BackupDeviceDto(deviceId = "d-aax", deviceName = "Phone", platform = "android"),
            musicSessions = listOf(
                BackupMusicSessionDto(
                    sessionId = "s-v1",
                    songKey = "k-v1",
                    title = "Nights",
                    startedAtMs = 5000L,
                    dateLocal = "2026-12-19",
                    listenedMs = 60_000L,
                    countedPlay = true,
                    playCountWeight = 1
                )
            )
        )
        val gz = StatsBackupCodec.encodeGzipJson(env)
        val detected = LegacySynkerParser.parseAuto(gz)
        assertTrue(detected is DetectedBackupPayload.AaxionV1)
        assertEquals("s-v1", (detected as DetectedBackupPayload.AaxionV1).envelope.musicSessions.first().sessionId)
    }

    @Test
    fun `sync chunking enforces max batch size of 75 for large backlogs`() {
        val items = (1..220).toList()
        val chunks = chunkForSync(items)
        assertEquals(listOf(75, 75, 70), chunks.map { it.size })
        assertTrue(chunkForSync(emptyList<Int>()).isEmpty())
    }

    @Test
    fun `playback prefs dirty triggers sync even when zero dirty videos exist`() {
        assertTrue(shouldSyncPlaybackPayload(dirtyItemsCount = 0, prefsDirty = true))
        assertTrue(shouldSyncPlaybackPayload(dirtyItemsCount = 2, prefsDirty = false))
        assertFalse(shouldSyncPlaybackPayload(dirtyItemsCount = 0, prefsDirty = false))
    }

    @Test
    fun `hello snapshot with inline summary skips redundant rest summary fetch`() {
        assertFalse(shouldFetchSummaryAfterHello(hasInlineSummary = true))
        assertTrue(shouldFetchSummaryAfterHello(hasInlineSummary = false))
    }

    @Test
    fun `http logging interceptor skips binary and large import bodies`() {
        val skip = { p: String, ct: String ->
            com.codershubinc.aaxion_mob.core.network.shouldSkipHttpBodyLogging(p, ct)
        }
        assertTrue(skip("/api/v1/music/stats/import/synker", "multipart/form-data; boundary=xyz"))
        assertTrue(skip("/api/v1/music/stats/backup", ""))
        assertTrue(skip("/api/v1/music/stats/restore", "application/json"))
        assertTrue(skip("/api/v1/music/stats/artwork/abc123", "image/jpeg"))
        assertFalse(skip("/api/v1/music/stats/summary", "application/json"))
        assertFalse(skip("/api/v1/music/stats/sync", "application/json"))
    }

    @Test
    fun `remote resume update skips currently playing local video without interrupting playback`() {
        assertFalse(shouldApplyRemoteResumeItem("/movies/dune.mkv", "/movies/dune.mkv"))
        assertTrue(shouldApplyRemoteResumeItem("/movies/dune.mkv", "/movies/oppenheimer.mkv"))
        assertTrue(shouldApplyRemoteResumeItem("/movies/dune.mkv", null))
        assertFalse(shouldApplyRemoteResumeItem("", null))
    }

    @Test
    fun `remote now playing selector excludes local device and prefers playing device`() {
        val local = NowPlayingStateDto(deviceId = "local-dev", title = "Local Song", playbackStatus = "Playing", updatedAtMs = 5000L)
        val pausedRemote = NowPlayingStateDto(deviceId = "desk-1", deviceName = "Desktop", title = "Paused Song", playbackStatus = "Paused", updatedAtMs = 9000L)
        val playingRemote = NowPlayingStateDto(deviceId = "phone-2", deviceName = "Phone", title = "Live Song", playbackStatus = "Playing", updatedAtMs = 7000L)
        val stoppedRemote = NowPlayingStateDto(deviceId = "tab-3", title = "Old Song", playbackStatus = "Stopped", updatedAtMs = 9999L)

        val pick = com.codershubinc.aaxion_mob.feature.home.components.selectRemoteNowPlaying(
            activeNowPlaying = local,
            deviceStates = listOf(local, pausedRemote, playingRemote, stoppedRemote),
            localDeviceId = "local-dev"
        )
        assertEquals("phone-2", pick?.deviceId)

        val none = com.codershubinc.aaxion_mob.feature.home.components.selectRemoteNowPlaying(
            activeNowPlaying = local,
            deviceStates = listOf(local, stoppedRemote),
            localDeviceId = "local-dev"
        )
        assertEquals(null, none)
    }

    @Test
    fun `remote queue prompt triggers only for newer cross-device revision`() {
        val remoteMeta = SyncedQueueMetaDto(
            revision = 12L,
            queueLabel = "Chill Mix",
            itemCount = 24,
            lastDeviceId = "desk-1",
            lastDeviceName = "AaxionDesk"
        )
        assertTrue(shouldPromptRemoteQueueResume(remoteMeta, localRevision = 10L, localDeviceId = "mob-1"))
        assertFalse(shouldPromptRemoteQueueResume(remoteMeta, localRevision = 12L, localDeviceId = "mob-1"))
        assertFalse(shouldPromptRemoteQueueResume(remoteMeta, localRevision = 10L, localDeviceId = "desk-1"))
        assertFalse(shouldPromptRemoteQueueResume(remoteMeta.copy(itemCount = 0), localRevision = 10L, localDeviceId = "mob-1"))
    }
}
