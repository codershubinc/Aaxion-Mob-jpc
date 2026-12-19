package com.codershubinc.aaxion_mob.feature.music

import com.codershubinc.aaxion_mob.core.media.MusicSubtitleParser
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueSession
import com.codershubinc.aaxion_mob.core.media.globalmedia.MusicLibraryRepository
import com.codershubinc.aaxion_mob.core.media.mediasession.computeCenterCropRect
import com.codershubinc.aaxion_mob.core.media.mediasession.computeCenterSquareCropRect
import com.codershubinc.aaxion_mob.feature.music.player.OfflineMusicRecord
import com.codershubinc.aaxion_mob.core.model.AddTrackResponse
import com.codershubinc.aaxion_mob.core.model.MusicSubsResponse
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.PingResponse
import com.codershubinc.aaxion_mob.core.model.buildSymmetricWaveformProfile
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.model.formatAudioSpecLabel
import com.codershubinc.aaxion_mob.core.model.formatMusicDuration
import com.codershubinc.aaxion_mob.core.model.parseEditorialMusicTitle
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder
import com.codershubinc.aaxion_mob.core.network.ApiEndpoints
import com.codershubinc.aaxion_mob.core.network.buildArtworkUrl
import com.codershubinc.aaxion_mob.core.network.buildStreamUrl
import com.codershubinc.aaxion_mob.feature.music.player.AudioOutputCandidate
import com.codershubinc.aaxion_mob.feature.music.player.AudioOutputFormFactor
import com.codershubinc.aaxion_mob.feature.music.player.AudioOutputKind
import com.codershubinc.aaxion_mob.feature.music.player.GlobalAudioEngine
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlayerState
import com.codershubinc.aaxion_mob.feature.music.player.MusicPlaylist
import com.codershubinc.aaxion_mob.feature.music.player.MusicQueueController
import com.codershubinc.aaxion_mob.feature.music.player.computeMusicCacheBytes
import com.codershubinc.aaxion_mob.feature.music.player.musicTracksToSavedItems
import com.codershubinc.aaxion_mob.feature.music.player.resolveActiveAudioOutputFromCandidates
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicIntegrationTest {

    private val baseUrl = "http://192.168.1.50:8080"
    private val token = "secure_aaxion_token_xyz"

    private fun sampleTrack(id: Long = 42L): MusicTrack = MusicTrack(
        id = id,
        title = "Never Gonna Give You Up",
        artist = "Rick Astley",
        album = "Whenever You Need Somebody",
        duration = 213.5,
        releaseYear = 1987,
        filePath = "/home/user/.aaxion/music/dQw4w9WgXcQ.mp3",
        ytUri = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        imagePath = "/home/user/.aaxion/music/dQw4w9WgXcQ.png",
        size = 5123984L,
        createdAt = "2026-10-17T17:20:00Z"
    )

    @Test
    fun testMusicTrackToFileItemConversion() {
        val track = sampleTrack()
        val fileItem = track.toFileItem()

        assertFalse(fileItem.isDir)
        assertEquals(track.size, fileItem.size)
        assertEquals(track.filePath, fileItem.path)
        assertEquals(track.filePath, fileItem.rawPath)
        assertTrue(fileItem.isAudio)
        assertEquals("mp3", fileItem.extension)
        assertEquals("Rick Astley - Never Gonna Give You Up.mp3", fileItem.name)
    }

    @Test
    fun testMusicTrackDisplayFallbacks() {
        val track = MusicTrack(
            id = 7L,
            title = "",
            artist = "",
            album = "",
            duration = 180.0,
            releaseYear = 0,
            filePath = "/music/UnknownSong.flac",
            ytUri = "",
            imagePath = "",
            size = 1000L,
            createdAt = ""
        )

        assertEquals("UnknownSong", track.displayTitle)
        assertEquals("Unknown Artist", track.displayArtist)
    }

    @Test
    fun testMusicStreamUrlBuilder() {
        val track = sampleTrack(15L)
        val streamUrl = track.buildStreamUrl(baseUrl, token)

        assertEquals(
            "http://192.168.1.50:8080/api/v1/music/stream?id=15&tkn=secure_aaxion_token_xyz",
            streamUrl
        )
    }

    @Test
    fun testMusicArtworkUrlBuilder() {
        val track = sampleTrack()
        val artworkUrl = track.buildArtworkUrl(baseUrl, token)

        assertTrue(artworkUrl.startsWith("http://192.168.1.50:8080/api/v1/images/view?path="))
        assertTrue(artworkUrl.contains("tkn=secure_aaxion_token_xyz"))
    }

    @Test
    fun testApiEndpointsMatchServerSpecification() {
        assertEquals("/api/v1/music", ApiEndpoints.MUSIC.LIST)
        assertEquals("/api/v1/music/get", ApiEndpoints.MUSIC.GET)
        assertEquals("/api/v1/music/search", ApiEndpoints.MUSIC.SEARCH)
        assertEquals("/api/v1/music/add", ApiEndpoints.MUSIC.ADD)
        assertEquals("/api/v1/music/update", ApiEndpoints.MUSIC.UPDATE)
        assertEquals("/api/v1/music/stream", ApiEndpoints.MUSIC.STREAM)
        assertEquals("/api/v1/system/storage", ApiEndpoints.SYSTEM.STORAGE)
    }

    @Test
    fun testAddTrackResponseDeserialization() {
        val json = """
            {
              "status": "success",
              "message": "Downloaded 1 of 1 tracks",
              "total": 1,
              "downloaded": 1,
              "failed": 0,
              "tracks": [
                {
                  "id": 1,
                  "title": "Never Gonna Give You Up",
                  "artist": "Rick Astley",
                  "album": "Whenever You Need Somebody",
                  "duration": 213,
                  "releaseYear": 1987,
                  "filePath": "/home/swap/.aaxion/music/dQw4w9WgXcQ.mp3",
                  "ytUri": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                  "imagePath": "/home/swap/.aaxion/music/dQw4w9WgXcQ.png",
                  "size": 5123984,
                  "createdAt": "2026-10-17T17:20:00Z"
                }
              ]
            }
        """.trimIndent()

        val response = Gson().fromJson(json, AddTrackResponse::class.java)
        assertEquals("success", response.status)
        assertEquals(1, response.total)
        assertEquals(1, response.downloaded)
        assertEquals(0, response.failed)
        assertEquals(1, response.tracks.size)
        assertEquals("Never Gonna Give You Up", response.tracks[0].title)
        assertEquals(1987, response.tracks[0].releaseYear)
    }

    @Test
    fun testPingResponseDeserialization() {
        val json = """
            {
              "status": "ok",
              "message": "pong",
              "timestamp": 1729237148
            }
        """.trimIndent()

        val response = Gson().fromJson(json, PingResponse::class.java)
        assertEquals("ok", response.status)
        assertEquals("pong", response.message)
        assertEquals(1729237148L, response.timestamp)
    }

    @Test
    fun testPingApiEndpointsAndUrlHelpers() {
        assertEquals("/api/v1/ping", ApiEndpoints.PING)
        assertEquals("/api/v1/ping", ApiEndpoints.SYSTEM.PING)
        assertEquals("http://192.168.1.50:8080/api/v1/ping", ApiEndpoints.pingUrl(baseUrl))
        assertEquals("http://192.168.1.50:8080/api/v1/ping", ApiEndpoints.pingUrl("$baseUrl/"))
        assertEquals("http://192.168.1.50:8080/api/v1/files/stream", ApiEndpoints.url(baseUrl, ApiEndpoints.FILES.STREAM))
    }

    @Test
    fun testCleanMusicTitleStripsNoiseAndPreservesSongName() {
        assertEquals("Midnight City", cleanMusicTitle("Midnight City (Official Video) [dQw4w9WgXcQ]"))
        assertEquals("Sunset Drive", cleanMusicTitle("Sunset Drive [Lyrics] (HD)"))
        assertEquals("Ambient Rain", cleanMusicTitle("Ambient Rain"))
    }

    @Test
    fun testFormatMusicDurationFormatsMinutesAndHours() {
        assertEquals("04:51", formatMusicDuration(291.0))
        assertEquals("00:00", formatMusicDuration(0.0))
        assertEquals("1:05:09", formatMusicDuration(3909.0))
    }

    @Test
    fun testMusicStatsFiltersAndCuratedMix() {
        val flacTrack = sampleTrack(1L).copy(
            title = "Midnight Chill (Official Audio)",
            filePath = "/music/chill.flac",
            duration = 240.0,
            createdAt = "2026-10-18T10:00:00Z"
        )
        val mp3Track = sampleTrack(2L).copy(
            title = "Solar Waves",
            artist = "Neon Pulse",
            filePath = "/music/solar.mp3",
            duration = 180.0,
            createdAt = "2026-10-19T12:00:00Z"
        )
        val library = listOf(flacTrack, mp3Track)

        val stats = computeMusicStatsSummary(library)
        assertEquals(2, stats.totalTracks)
        assertEquals(7, stats.totalMinutes)
        assertTrue(stats.hasLosslessFlac)
        assertEquals("2 tracks • 7 min • Lossless FLAC", stats.formattedSummary)

        assertEquals(listOf(flacTrack), filterMusicTracks(library, "", MusicFilterTab.FLAC, emptySet()))
        assertEquals(listOf(mp3Track), filterMusicTracks(library, "", MusicFilterTab.MP3, emptySet()))
        assertEquals(listOf(mp3Track, flacTrack), filterMusicTracks(library, "", MusicFilterTab.RECENTLY_ADDED, emptySet()))
        assertEquals(listOf(flacTrack), filterMusicTracks(library, "", MusicFilterTab.FAVORITES, setOf(1L)))
        assertEquals(listOf(mp3Track), filterMusicTracks(library, "neon", MusicFilterTab.ALL, emptySet()))

        val vm = MusicViewModel()
        vm.setTracksForTest(library)
        vm.toggleFavoriteId(2L)
        vm.selectedFilter = MusicFilterTab.FAVORITES
        assertEquals(listOf(mp3Track), vm.filteredTracks)

        val mix = selectCuratedMixTracks(library, limit = 12)
        assertEquals(flacTrack.id, mix.first().id)
        assertEquals(2, mix.size)
    }

    @Test
    fun testParseEditorialMusicTitleAndAudioSpecAndWaveform() {
        val parsed = parseEditorialMusicTitle(
            rawTitle = "Lana Del Rey — Blue Jeans (Cover) (Acoustic) [dQw4w9WgXcQ]",
            artist = "",
            album = "Born to Die"
        )
        assertEquals("Blue Jeans", parsed.headline)
        assertEquals("Lana Del Rey • Cover • Acoustic", parsed.subtitle)
        assertEquals("Born to Die", parsed.secondaryLine)

        val fallbackParsed = parseEditorialMusicTitle(
            rawTitle = "Blue Jeans (Official Video)",
            artist = "Lana Del Rey",
            album = ""
        )
        assertEquals("Blue Jeans", fallbackParsed.headline)
        assertEquals("Lana Del Rey", fallbackParsed.subtitle)
        assertEquals("Aaxion Library", fallbackParsed.secondaryLine)

        assertEquals(
            "FLAC 24-BIT / 48KHZ • STEREO",
            formatAudioSpecLabel(codec = "flac", sampleRateHz = 48000, channelCount = 2)
        )
        assertEquals(
            "MP3 320 KBPS / 44.1KHZ • STEREO",
            formatAudioSpecLabel(codec = "mp3", sampleRateHz = 44100, channelCount = 2, bitrateKbps = 320)
        )

        val wfA = buildSymmetricWaveformProfile("track_1", barCount = 48)
        val wfB = buildSymmetricWaveformProfile("track_1", barCount = 48)
        assertEquals(48, wfA.size)
        assertEquals(wfA, wfB)
        assertTrue(wfA.all { it in 0.18f..1.0f })
    }

    @Test
    fun testMusicQueueControllerMaintainsSingleActiveIndexAcrossShuffleAndNavigation() {
        val controller = MusicQueueController()
        val tracks = listOf(
            sampleTrack(1L).copy(title = "Track One", filePath = "/music/one.flac"),
            sampleTrack(2L).copy(title = "Track Two", filePath = "/music/two.mp3"),
            sampleTrack(3L).copy(title = "Track Three", filePath = "/music/three.mp3")
        )

        val idx = controller.setMusicQueue(tracks, startIndex = 1, shuffle = false)
        assertEquals(1, idx)
        assertEquals(2L, controller.currentMusicTrack()?.id)
        assertTrue(controller.hasNext(isLooping = false))
        assertTrue(controller.hasPrevious())

        val shuffled = controller.toggleShuffle()
        assertTrue(shuffled)
        // Current active track stays preserved at index 0 after shuffling
        assertEquals(2L, controller.currentMusicTrack()?.id)
        assertEquals(0, controller.currentIndex)

        val unshuffled = controller.toggleShuffle()
        assertFalse(unshuffled)
        assertEquals(2L, controller.currentMusicTrack()?.id)
        assertEquals(1, controller.currentIndex)

        assertEquals(2, controller.advanceNext(isLooping = false))
        assertEquals(null, controller.advanceNext(isLooping = false))
        assertEquals(0, controller.advanceNext(isLooping = true))
        assertEquals(0, controller.stepPrevious())

        val entries = controller.snapshotEntries(baseUrl, token, siblingFiles = null)
        assertEquals(3, entries.size)
        assertEquals("Track One", entries[0].title)
        assertEquals("FLAC", entries[0].codec)
    }

    @Test
    fun testCenterSquareCropRectSlicesPillarboxBarsFromWideThumbnails() {
        val landscape16x9 = computeCenterSquareCropRect(width = 1280, height = 720)
        assertEquals(280, landscape16x9.left)
        assertEquals(0, landscape16x9.top)
        assertEquals(720, landscape16x9.size)

        val portrait = computeCenterSquareCropRect(width = 720, height = 1080)
        assertEquals(0, portrait.left)
        assertEquals(180, portrait.top)
        assertEquals(720, portrait.size)

        val square = computeCenterSquareCropRect(width = 512, height = 512)
        assertEquals(0, square.left)
        assertEquals(0, square.top)
        assertEquals(512, square.size)
    }

    @Test
    fun testQueueControllerToSavedQueueTracksAndActiveTrackResumeSelection() {
        val controller = MusicQueueController()
        val tracks = listOf(
            sampleTrack(10L).copy(title = "Song A (Official Audio)", artist = "Artist A", imagePath = "/music/a.jpg", duration = 200.0),
            sampleTrack(20L).copy(title = "Song B", artist = "Artist B", imagePath = "/music/b.jpg", duration = 150.0)
        )
        controller.setMusicQueue(tracks, startIndex = 1, shuffle = false)

        val savedTracks = controller.toSavedQueueTracks(baseUrl, token, siblingFiles = null)
        assertEquals(2, savedTracks.size)
        assertEquals(10L, savedTracks[0].id)
        assertEquals("Song A", savedTracks[0].title)
        assertEquals("/music/a.jpg", savedTracks[0].imagePath)
        assertTrue(savedTracks[0].isLibraryTrack)

        val session = SavedAudioQueueSession(
            queueLabel = "Music Library Queue",
            currentIndex = 1,
            positionMs = 45_000L,
            durationMs = 150_000L,
            isShuffled = false,
            items = savedTracks
        )
        assertEquals(20L, session.activeTrack?.id)
        assertEquals("Song B", session.activeTrack?.title)
        assertEquals(45_000L, session.positionMs)
    }

    @Test
    fun testOfflineFilterMatchesCachedFilePathsAndFallbackTracks() {
        val flacTrack = sampleTrack(1L).copy(title = "Offline FLAC", filePath = "/music/offline.flac")
        val remoteOnly = sampleTrack(2L).copy(title = "Remote MP3", filePath = "/music/remote.mp3")
        val library = listOf(flacTrack, remoteOnly)

        val offlineFiltered = filterMusicTracks(
            tracks = library,
            query = "",
            filter = MusicFilterTab.OFFLINE,
            favoriteIds = emptySet(),
            offlinePaths = setOf("/music/offline.flac")
        )
        assertEquals(listOf(flacTrack), offlineFiltered)

        val vm = MusicViewModel()
        vm.updateOfflinePaths(
            paths = setOf("/music/offline.flac"),
            cachedTracksFallback = listOf(flacTrack)
        )
        vm.selectedFilter = MusicFilterTab.OFFLINE
        assertEquals(listOf(flacTrack), vm.filteredTracks)
    }

    @Test
    fun testLiveQueueEditingMoveRemovePlayNextAndAddToEnd() {
        val controller = MusicQueueController()
        val t1 = sampleTrack(1L).copy(title = "One", filePath = "/music/1.flac")
        val t2 = sampleTrack(2L).copy(title = "Two", filePath = "/music/2.flac")
        val t3 = sampleTrack(3L).copy(title = "Three", filePath = "/music/3.flac")
        val t4 = sampleTrack(4L).copy(title = "Four", filePath = "/music/4.flac")
        val t5 = sampleTrack(5L).copy(title = "Five", filePath = "/music/5.flac")

        controller.setMusicQueue(listOf(t1, t2, t3), startIndex = 1, shuffle = false)
        assertEquals(1, controller.currentIndex)

        // Move active item (index 1 -> index 0) and confirm currentIndex follows
        assertTrue(controller.moveItem(fromIndex = 1, toIndex = 0))
        assertEquals(0, controller.currentIndex)
        assertEquals(2L, controller.currentMusicTrack()?.id)

        // Enqueue play next puts t4 immediately after active index 0
        assertFalse(controller.enqueuePlayNext(t4))
        assertEquals(4L, controller.snapshotEntries(baseUrl, token, null)[1].id)

        // Enqueue add to end appends t5 at the tail
        assertFalse(controller.enqueueAddToEnd(t5))
        val afterAdd = controller.snapshotEntries(baseUrl, token, null)
        assertEquals(5, afterAdd.size)
        assertEquals(5L, afterAdd.last().id)

        // Remove inactive track after current preserves active track index
        assertEquals(
            MusicQueueController.QueueRemoveOutcome.UPDATED_INACTIVE,
            controller.removeItemAt(1)
        )
        assertEquals(0, controller.currentIndex)
        assertEquals(2L, controller.currentMusicTrack()?.id)

        // Removing active item switches active cleanly
        assertEquals(
            MusicQueueController.QueueRemoveOutcome.SWITCHED_ACTIVE,
            controller.removeItemAt(0)
        )
        assertEquals(0, controller.currentIndex)
        assertEquals(1L, controller.currentMusicTrack()?.id)
    }

    @Test
    fun testMusicPlaylistConversionPreservesMetadataAndDuration() {
        val t1 = sampleTrack(101L).copy(
            title = "Night Drive (Official Video)",
            artist = "Synth Kid",
            album = "Neon Dreams",
            duration = 185.0,
            filePath = "/music/night_drive.flac"
        )
        val savedItems = musicTracksToSavedItems(listOf(t1))
        val playlist = MusicPlaylist(
            id = "pl_1",
            name = "Late Night",
            items = savedItems
        )

        assertEquals(3, playlist.totalMinutes)
        val restored = playlist.toMusicTracks()
        assertEquals(1, restored.size)
        assertEquals(101L, restored[0].id)
        assertEquals("Night Drive", restored[0].title)
        assertEquals("Synth Kid", restored[0].artist)
        assertEquals("Neon Dreams", restored[0].album)
        assertEquals(185.0, restored[0].duration, 0.01)
        assertEquals("/music/night_drive.flac", restored[0].filePath)
    }

    @Test
    fun testQueueMoveToNextHandlesBeforeAfterAndBoundaryIndices() {
        val controller = MusicQueueController()
        val t1 = sampleTrack(1L).copy(title = "Track 1", filePath = "/music/1.flac")
        val t2 = sampleTrack(2L).copy(title = "Track 2", filePath = "/music/2.flac")
        val t3 = sampleTrack(3L).copy(title = "Track 3", filePath = "/music/3.flac")
        val t4 = sampleTrack(4L).copy(title = "Track 4", filePath = "/music/4.flac")

        controller.setMusicQueue(listOf(t1, t2, t3, t4), startIndex = 1, shuffle = false)

        // Active (1) or already next (2) is a no-op
        assertFalse(controller.moveToNext(1))
        assertFalse(controller.moveToNext(2))

        // Move later item (index 3 -> right after current index 1)
        assertTrue(controller.moveToNext(3))
        assertEquals(listOf(1L, 2L, 4L, 3L), controller.snapshotEntries(baseUrl, token, null).map { it.id })
        assertEquals(1, controller.currentIndex)

        // Move earlier item (index 0 -> right after current Track 2 without changing active track)
        assertTrue(controller.moveToNext(0))
        assertEquals(listOf(2L, 1L, 4L, 3L), controller.snapshotEntries(baseUrl, token, null).map { it.id })
        assertEquals(0, controller.currentIndex)
        assertEquals(2L, controller.currentMusicTrack()?.id)
    }

    @Test
    fun testMusicLibraryRepositoryCacheFreshnessAndServerSwitching() {
        val repo = MusicLibraryRepository(staleTtlMs = 60_000L)
        val t1 = sampleTrack(1L)
        assertFalse(repo.isCacheFreshFor("http://192.168.1.150:8080", nowMs = 1_000L))

        repo.setTracksForTest(
            newTracks = listOf(t1),
            serverUri = "http://192.168.1.150:8080",
            fetchedAtMs = 10_000L
        )
        assertTrue(repo.isCacheFreshFor("http://192.168.1.150:8080", nowMs = 30_000L))
        // Different server IP invalidates freshness immediately
        assertFalse(repo.isCacheFreshFor("http://192.168.1.109:8080", nowMs = 30_000L))
        // Exceeding TTL invalidates freshness
        assertFalse(repo.isCacheFreshFor("http://192.168.1.150:8080", nowMs = 70_000L))

        repo.clear()
        assertTrue(repo.currentSnapshot.tracks.isEmpty())
    }

    @Test
    fun testSubtitleEndpointsModelParsingAndUrlBuilder() {
        assertEquals("/api/v1/music/subs", ApiEndpoints.MUSIC.SUBS)
        assertEquals("/api/v1/music/subs/stream", ApiEndpoints.MUSIC.SUBS_STREAM)
        assertEquals("/api/v1/music/subs/download", ApiEndpoints.MUSIC.SUBS_DOWNLOAD)

        assertEquals(
            "http://192.168.1.50:8080/api/v1/music/subs/stream?id=7&tkn=abc",
            AaxionUrlBuilder.buildMusicSubsStreamUrl(baseUrl, trackId = 7L, token = "abc")
        )
        assertEquals(
            "http://192.168.1.50:8080/api/v1/music/subs/stream?videoId=PFUF5mygi1s&tkn=abc",
            AaxionUrlBuilder.buildMusicSubsStreamUrl(baseUrl, videoId = "PFUF5mygi1s", token = "abc")
        )

        val trackJson = """
            {
              "id": 1,
              "title": "Sample Song",
              "artist": "Artist Name",
              "album": "Album Name",
              "duration": 214.5,
              "releaseYear": 2024,
              "filePath": "/home/swap/.aaxion/music/PFUF5mygi1s.mp3",
              "ytUri": "https://www.youtube.com/watch?v=PFUF5mygi1s",
              "imagePath": "/home/swap/.aaxion/music/PFUF5mygi1s.png",
              "subsPath": "/home/swap/.aaxion/music/subs/PFUF5mygi1s.en.vtt",
              "size": 8543210,
              "createdAt": "2026-12-15T16:00:00Z"
            }
        """.trimIndent()
        val parsedTrack = Gson().fromJson(trackJson, MusicTrack::class.java)
        assertEquals("/home/swap/.aaxion/music/subs/PFUF5mygi1s.en.vtt", parsedTrack.subsPath)

        val subsRespJson = """
            {
              "trackId": 1,
              "videoId": "PFUF5mygi1s",
              "language": "en",
              "format": "vtt",
              "subsPath": "/home/swap/.aaxion/music/subs/PFUF5mygi1s.en.vtt",
              "streamUrl": "/api/v1/music/subs/stream?id=1",
              "downloadUrl": "/api/v1/music/subs/download?id=1",
              "cached": true
            }
        """.trimIndent()
        val parsedSubs = Gson().fromJson(subsRespJson, MusicSubsResponse::class.java)
        assertEquals(1L, parsedSubs.trackId)
        assertEquals("PFUF5mygi1s", parsedSubs.videoId)
        assertEquals("en", parsedSubs.language)
        assertEquals("vtt", parsedSubs.format)
        assertTrue(parsedSubs.cached)
    }

    @Test
    fun testSubtitleParserSupportsVttSrtLrcAndAssFormats() {
        val vtt = """
            WEBVTT
            Kind: captions
            Language: en

            00:00:00.500 --> 00:00:03.200
            <c>First</c><00:00:01.000> line &amp; more

            00:00:03.200 --> 00:00:06.800
            First line &amp; more
            Second line of lyrics
        """.trimIndent()
        val vttCues = MusicSubtitleParser.parse(vtt, "vtt")
        assertEquals(2, vttCues.size)
        assertEquals(500L, vttCues[0].startMs)
        assertEquals(3200L, vttCues[0].endMs)
        assertEquals("First line & more", vttCues[0].text)
        // Rolling duplicate first line stripped cleanly
        assertEquals("Second line of lyrics", vttCues[1].text)
        assertEquals(0, MusicSubtitleParser.findActiveSubtitleCueIndex(vttCues, 1500L))
        assertEquals(1, MusicSubtitleParser.findActiveSubtitleCueIndex(vttCues, 4500L))
        assertEquals(-1, MusicSubtitleParser.findActiveSubtitleCueIndex(vttCues, 100L))

        val srt = """
            1
            00:01:02,250 --> 00:01:05,500
            <i>Hello SRT</i>
        """.trimIndent()
        val srtCues = MusicSubtitleParser.parse(srt, "srt")
        assertEquals(1, srtCues.size)
        assertEquals(62250L, srtCues[0].startMs)
        assertEquals(65500L, srtCues[0].endMs)
        assertEquals("Hello SRT", srtCues[0].text)

        val lrc = """
            [ti:Sample]
            [offset:500]
            [00:10.50][00:30.00]Chorus line
            [00:20.00]Verse two
        """.trimIndent()
        val lrcCues = MusicSubtitleParser.parse(lrc, "lrc")
        assertEquals(3, lrcCues.size)
        assertEquals(10_000L, lrcCues[0].startMs)
        assertEquals("Chorus line", lrcCues[0].text)
        assertEquals(19_500L, lrcCues[1].startMs)
        assertEquals("Verse two", lrcCues[1].text)
        assertEquals(29_500L, lrcCues[2].startMs)

        val ass = """
            [Script Info]
            Title: Test
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:05.50,0:00:09.00,Default,,0,0,0,,{\fad(200,200)}Line A\NLine B
        """.trimIndent()
        val assCues = MusicSubtitleParser.parse(ass, "ass")
        assertEquals(1, assCues.size)
        assertEquals(5500L, assCues[0].startMs)
        assertEquals(9000L, assCues[0].endMs)
        assertEquals("Line A\nLine B", assCues[0].text)

        assertEquals(
            "PFUF5mygi1s",
            MusicSubtitleParser.extractYouTubeVideoId("https://www.youtube.com/watch?v=PFUF5mygi1s")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            MusicSubtitleParser.extractYouTubeVideoId("", "/music/Song [dQw4w9WgXcQ].mp3")
        )
    }

    @Test
    fun testMusicLibraryRepositoryUpdatesTrackSubsPathInPlace() {
        val repo = MusicLibraryRepository()
        val track = sampleTrack(99L).copy(subsPath = "")
        repo.setTracksForTest(listOf(track), serverUri = baseUrl)
        assertEquals("", repo.findTrackById(99L)?.subsPath)

        repo.updateTrackSubsPath(99L, "/home/swap/.aaxion/music/subs/99.en.vtt")
        assertEquals("/home/swap/.aaxion/music/subs/99.en.vtt", repo.findTrackById(99L)?.subsPath)
        repo.clear()
    }

    @Test
    fun testComputeLyricsWindowReturnsPrevCurrentAndNextCues() {
        val cues = MusicSubtitleParser.parse(
            """
                WEBVTT

                00:00:05.000 --> 00:00:08.000
                Line one

                00:00:08.500 --> 00:00:11.000
                Line two

                00:00:15.000 --> 00:00:18.000
                Line three
            """.trimIndent(),
            "vtt"
        )
        assertEquals(3, cues.size)

        // Intro before line 1 -> current is null/instrumental break, next is line 1
        val intro = MusicSubtitleParser.computeLyricsWindow(cues, 1_000L)
        assertEquals(null, intro.previousCue)
        assertEquals(null, intro.currentCue)
        assertEquals("Line one", intro.nextCue?.text)
        assertTrue(intro.isInstrumentalBreak)

        // During short 500ms gap between line 1 and line 2 -> holds line 1 without flickering
        val shortGap = MusicSubtitleParser.computeLyricsWindow(cues, 8_200L)
        assertEquals("Line one", shortGap.currentCue?.text)
        assertEquals("Line two", shortGap.nextCue?.text)
        assertFalse(shortGap.isInstrumentalBreak)

        // During active line 2 -> prev = Line one, current = Line two, next = Line three
        val mid = MusicSubtitleParser.computeLyricsWindow(cues, 9_500L)
        assertEquals("Line one", mid.previousCue?.text)
        assertEquals("Line two", mid.currentCue?.text)
        assertEquals("Line three", mid.nextCue?.text)
        assertFalse(mid.isInstrumentalBreak)

        // Long 4s instrumental gap after line 2 -> prev = Line two, current = null, next = Line three
        val longGap = MusicSubtitleParser.computeLyricsWindow(cues, 13_000L)
        assertEquals("Line two", longGap.previousCue?.text)
        assertEquals(null, longGap.currentCue)
        assertEquals("Line three", longGap.nextCue?.text)
        assertTrue(longGap.isInstrumentalBreak)
    }

    @Test
    fun testAudioOutputDevicePrioritizationAndUrlRedaction() {
        val speakerOnly = listOf(AudioOutputCandidate(type = 2 /* TYPE_BUILTIN_SPEAKER */, productName = "TB132FU"))
        val resolvedSpeaker = resolveActiveAudioOutputFromCandidates(speakerOnly, fallbackSpeakerLabel = "Tablet Speaker", deviceModelName = "TB132FU")
        assertEquals("Tablet Speaker", resolvedSpeaker.name)
        assertEquals(AudioOutputKind.SPEAKER, resolvedSpeaker.kind)
        assertFalse(resolvedSpeaker.isExternal)

        val withBluetoothAndWired = listOf(
            AudioOutputCandidate(type = 2 /* SPEAKER */, productName = "TB132FU"),
            AudioOutputCandidate(type = 3 /* WIRED_HEADSET */, productName = "TB132FU"),
            AudioOutputCandidate(type = 8 /* TYPE_BLUETOOTH_A2DP */, productName = "Galaxy Buds FE", address = "AA:BB:CC:DD:EE:FF")
        )
        val resolvedBt = resolveActiveAudioOutputFromCandidates(
            candidates = withBluetoothAndWired,
            fallbackSpeakerLabel = "Tablet Speaker",
            isTablet = true,
            deviceModelName = "TB132FU",
            batteryLookup = { addr, _ -> if (addr == "AA:BB:CC:DD:EE:FF") 85 else null }
        )
        assertEquals("Galaxy Buds FE", resolvedBt.name)
        assertEquals(AudioOutputKind.BLUETOOTH, resolvedBt.kind)
        assertEquals(AudioOutputFormFactor.EARBUDS, resolvedBt.formFactor)
        assertEquals(85, resolvedBt.batteryPercent)
        assertTrue(resolvedBt.isExternal)

        val wiredFallbackName = listOf(
            AudioOutputCandidate(type = 2, productName = "TB132FU"),
            AudioOutputCandidate(type = 4 /* TYPE_WIRED_HEADPHONES */, productName = "TB132FU")
        )
        val resolvedWired = resolveActiveAudioOutputFromCandidates(wiredFallbackName, fallbackSpeakerLabel = "Phone Speaker", deviceModelName = "TB132FU")
        assertEquals("Wired Headphones", resolvedWired.name)
        assertEquals(AudioOutputKind.WIRED_HEADSET, resolvedWired.kind)
        assertTrue(resolvedWired.isExternal)

        assertEquals(
            "http://192.168.1.50:8080/api/v1/music/stream?id=42&tkn=***&fmt=flac",
            GlobalAudioEngine.redactUrlForLog("http://192.168.1.50:8080/api/v1/music/stream?id=42&tkn=supersecret123&fmt=flac")
        )
        assertEquals("MEDIA_ERROR_UNKNOWN", GlobalAudioEngine.decodeMediaErrorWhat(1))
        assertEquals("UNKNOWN_ERROR", GlobalAudioEngine.decodeMediaErrorExtra(Int.MIN_VALUE))
    }

    @Test
    fun testMusicCacheDirectoryConstantAndByteCalculation() {
        assertEquals("music", MusicOfflineCacheManager.MUSIC_CACHE_DIR_NAME)

        val tempRoot = java.nio.file.Files.createTempDirectory("aaxion_music_cache_test").toFile()
        try {
            val song1 = java.io.File(tempRoot, "track_1.flac").apply { writeBytes(ByteArray(1024)) }
            val song2 = java.io.File(tempRoot, "track_2.mp3").apply { writeBytes(ByteArray(2048)) }
            // Staging .tmp files must not be counted as committed cache storage
            java.io.File(tempRoot, "track_3.mp3.tmp").apply { writeBytes(ByteArray(4096)) }

            assertTrue(song1.exists() && song2.exists())
            assertEquals(3072L, computeMusicCacheBytes(tempRoot))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun testMusicPlayerStateQueueVisibilityDefaultAndPreservation() {
        val defaultState = MusicPlayerState()
        assertTrue(defaultState.isQueueVisible)

        val hiddenState = defaultState.copy(isQueueVisible = false)
        assertFalse(hiddenState.isQueueVisible)

        val nextTrackState = hiddenState.copy(displayTitle = "Another Track", queueIndex = 3)
        assertFalse(nextTrackState.isQueueVisible)
    }

    @Test
    fun testMusicArtworkCanonicalIdentifierAcrossHostsTokensAndStorage() {
        val rawPath = "/home/swap/.aaxion/music/PFUF5mygi1s.png"
        val lanUrl = AaxionUrlBuilder.buildMusicArtworkUrl("http://192.168.1.150:8080", rawPath, "token_old_111")
        val tunnelUrl = AaxionUrlBuilder.buildMusicArtworkUrl("https://my-tunnel.trycloudflare.com", rawPath, "token_new_999")

        assertEquals("path:$rawPath", MusicArtworkCache.canonicalIdentifier(rawPath))
        assertEquals("path:$rawPath", MusicArtworkCache.canonicalIdentifier(lanUrl))
        assertEquals("path:$rawPath", MusicArtworkCache.canonicalIdentifier(tunnelUrl))

        assertEquals(MusicArtworkCache.diskCacheKey(lanUrl), MusicArtworkCache.diskCacheKey(tunnelUrl))
        assertEquals(MusicArtworkCache.diskCacheKey(rawPath), MusicArtworkCache.diskCacheKey(lanUrl))
        assertEquals(MusicArtworkCache.fileNameFor(lanUrl), MusicArtworkCache.fileNameFor(tunnelUrl))
        assertTrue(MusicArtworkCache.fileNameFor(lanUrl).endsWith(".img"))

        assertEquals(
            "${MusicArtworkCache.diskCacheKey(lanUrl)}_256",
            MusicArtworkCache.memoryCacheKey(tunnelUrl, 256)
        )

        val tempRoot = java.nio.file.Files.createTempDirectory("aaxion_music_artwork_bytes").toFile()
        try {
            val artworkSubdir = java.io.File(tempRoot, MusicArtworkCache.ARTWORK_SUBDIR).apply { mkdirs() }
            java.io.File(tempRoot, "track_42.flac").writeBytes(ByteArray(1000))
            java.io.File(artworkSubdir, MusicArtworkCache.fileNameFor(lanUrl)).writeBytes(ByteArray(500))
            java.io.File(artworkSubdir, "pending.img.tmp").writeBytes(ByteArray(2000))
            assertEquals(1500L, computeMusicCacheBytes(tempRoot))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun testCanonicalArtworkCropRatioAndOfflineArtworkKeyParity() {
        assertEquals(1.0f, MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO, 0.0001f)

        // 16:9 YouTube thumbnail (1280x720) cropped to Immersive ratio -> centered 720x720
        val wideCrop = computeCenterCropRect(1280, 720)
        assertEquals(720, wideCrop.width)
        assertEquals(720, wideCrop.height)
        assertEquals(280, wideCrop.left)
        assertEquals(0, wideCrop.top)

        // Offline track URL built with blank serverUri still hashes identically to LAN/Tunnel URLs
        val rawPath = "/home/swap/.aaxion/music/PFUF5mygi1s.png"
        val onlineUrl = AaxionUrlBuilder.buildMusicArtworkUrl("http://192.168.1.150:8080", rawPath, "tok_live")
        val offlineUrl = AaxionUrlBuilder.buildMusicArtworkUrl("", rawPath, "")
        assertEquals(MusicArtworkCache.fileNameFor(onlineUrl), MusicArtworkCache.fileNameFor(offlineUrl))
        assertEquals(MusicArtworkCache.diskCacheKey(onlineUrl), MusicArtworkCache.diskCacheKey(offlineUrl))
    }

    @Test
    fun testOfflineMusicRecordRoundTripPreservesFullTrackAndArtwork() {
        val original = sampleTrack(id = 99L).copy(subsPath = "/home/user/.aaxion/music/subs/dQw4w9WgXcQ.en.vtt")
        val record = OfflineMusicRecord.fromMusicTrack(
            track = original,
            localFilePath = "/data/user/0/pkg/files/music/track_99.mp3",
            size = 4444L,
            localArtworkPath = "/data/user/0/pkg/files/music/artwork/abc.img",
            downloadedAtTs = 1700000000000L
        )
        val parsed = OfflineMusicRecord.fromJsonString(record.toJsonString())
        assertTrue(parsed != null)
        assertEquals(record, parsed)

        val restoredTrack = parsed!!.toMusicTrack()
        assertEquals(original.id, restoredTrack.id)
        assertEquals(original.title, restoredTrack.title)
        assertEquals(original.artist, restoredTrack.artist)
        assertEquals(original.album, restoredTrack.album)
        assertEquals(original.duration, restoredTrack.duration, 0.001)
        assertEquals(original.releaseYear, restoredTrack.releaseYear)
        assertEquals(original.filePath, restoredTrack.filePath)
        assertEquals(original.ytUri, restoredTrack.ytUri)
        assertEquals(original.imagePath, restoredTrack.imagePath)
        assertEquals(original.subsPath, restoredTrack.subsPath)
        assertEquals(4444L, restoredTrack.size)
        assertEquals(original.createdAt, restoredTrack.createdAt)

        // Queue snapshot still provides canonical artwork URL offline when baseUrl is empty
        val controller = MusicQueueController()
        controller.setMusicQueue(listOf(restoredTrack), startIndex = 0, shuffle = false)
        val entries = controller.snapshotEntries(baseUrl = "", token = "", siblingFiles = null)
        assertEquals(1, entries.size)
        assertTrue(!entries.first().artworkUrl.isNullOrBlank())
        assertEquals(
            MusicArtworkCache.fileNameFor(original.imagePath),
            MusicArtworkCache.fileNameFor(entries.first().artworkUrl!!)
        )
    }
}
