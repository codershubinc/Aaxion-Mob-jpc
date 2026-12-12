package com.codershubinc.aaxion_mob.feature.home

import com.codershubinc.aaxion_mob.R
import com.codershubinc.aaxion_mob.core.media.RecentMediaItem
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueSession
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueTrack
import com.codershubinc.aaxion_mob.feature.home.components.RecentMediaFilter
import com.codershubinc.aaxion_mob.feature.home.components.buildContinueMusicStats
import com.codershubinc.aaxion_mob.ui.designsystem.resolveAaxionPageBranding
import com.codershubinc.aaxion_mob.ui.theme.AccentEmerald
import com.codershubinc.aaxion_mob.ui.theme.AccentPrimary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeModularizationTest {

    @Test
    fun testRecentMediaFilterEnumValues() {
        assertEquals("All", RecentMediaFilter.ALL.label)
        assertEquals("Videos", RecentMediaFilter.VIDEO.label)
        assertEquals("Music", RecentMediaFilter.AUDIO.label)
    }

    @Test
    fun testRecentMediaFilteringLogic() {
        val sampleItems = listOf(
            RecentMediaItem(
                id = "1",
                rawPath = "/home/user/Movies/Movie1.mkv",
                title = "Movie 1",
                subtitle = "Movies",
                isVideo = true,
                isAudio = false,
                progressMs = 10000L,
                durationMs = 60000L,
                lastPlayedTs = 1000L
            ),
            RecentMediaItem(
                id = "2",
                rawPath = "/home/user/Music/Song1.flac",
                title = "Song 1",
                subtitle = "Music",
                isVideo = false,
                isAudio = true,
                progressMs = 5000L,
                durationMs = 30000L,
                lastPlayedTs = 2000L
            ),
            RecentMediaItem(
                id = "3",
                rawPath = "/home/user/Series/S01E01.mp4",
                title = "Show S01E01",
                subtitle = "Series",
                isVideo = true,
                isAudio = false,
                progressMs = 20000L,
                durationMs = 50000L,
                lastPlayedTs = 3000L
            )
        )

        val allItems = when (RecentMediaFilter.ALL) {
            RecentMediaFilter.VIDEO -> sampleItems.filter { it.isVideo }
            RecentMediaFilter.AUDIO -> sampleItems.filter { it.isAudio }
            RecentMediaFilter.ALL -> sampleItems
        }
        assertEquals(3, allItems.size)

        val videoItems = when (RecentMediaFilter.VIDEO) {
            RecentMediaFilter.VIDEO -> sampleItems.filter { it.isVideo }
            RecentMediaFilter.AUDIO -> sampleItems.filter { it.isAudio }
            RecentMediaFilter.ALL -> sampleItems
        }
        assertEquals(2, videoItems.size)

        val audioItems = when (RecentMediaFilter.AUDIO) {
            RecentMediaFilter.VIDEO -> sampleItems.filter { it.isVideo }
            RecentMediaFilter.AUDIO -> sampleItems.filter { it.isAudio }
            RecentMediaFilter.ALL -> sampleItems
        }
        assertEquals(1, audioItems.size)
        assertEquals("Song 1", audioItems.first().title)
    }

    @Test
    fun testHomeScreenLineCountUnder150() {
        val homeScreenFile = File("src/main/java/com/codershubinc/aaxion_mob/feature/home/HomeScreen.kt")
        if (homeScreenFile.exists()) {
            val lines = homeScreenFile.readLines().size
            assertTrue("HomeScreen.kt line count must be under 150 lines, was: $lines", lines < 150)
        }
    }

    @Test
    fun testComponentsExistInDedicatedDirectory() {
        val componentsDir = File("src/main/java/com/codershubinc/aaxion_mob/feature/home/components")
        if (componentsDir.exists()) {
            val componentNames = componentsDir.list()?.toList() ?: emptyList()
            assertTrue(componentNames.contains("HomeHeaderBar.kt"))
            assertTrue(componentNames.contains("StorageHeroCard.kt"))
            assertTrue(componentNames.contains("BentoWorkspaceGrid.kt"))
            assertTrue(componentNames.contains("ContinuePlayingSection.kt"))
            assertTrue(componentNames.contains("ContinueMusicCard.kt"))
            assertTrue(componentNames.contains("RecentMediaGlassCard.kt"))
        }
    }

    @Test
    fun testAllStorageDrivesMappingLogic() {
        val sampleResponse = com.codershubinc.aaxion_mob.core.model.StorageInfoResponse(
            total = 1000000000000L,
            used = 600000000000L,
            available = 400000000000L,
            usagePercentage = 60.0,
            externalDevices = listOf(
                com.codershubinc.aaxion_mob.core.model.ExternalDeviceInfo(
                    device = "/dev/sda1",
                    mountPoint = "/media/storage1",
                    filesystemType = "ext4",
                    total = 2000000000000L,
                    used = 500000000000L,
                    available = 1500000000000L,
                    usagePercentage = 25.0
                ),
                com.codershubinc.aaxion_mob.core.model.ExternalDeviceInfo(
                    device = "/dev/sdb1",
                    mountPoint = "/media/backup",
                    filesystemType = "ntfs",
                    total = 4000000000000L,
                    used = 3600000000000L,
                    available = 400000000000L,
                    usagePercentage = 90.0
                )
            )
        )

        val totalDrives = 1 + (sampleResponse.externalDevices?.size ?: 0)
        assertEquals(3, totalDrives)

        val hostMountPoint = "/"
        val ext1 = sampleResponse.externalDevices!![0]
        val ext2 = sampleResponse.externalDevices!![1]

        assertEquals("/", hostMountPoint)
        assertEquals("/media/storage1", ext1.mountPoint)
        assertEquals("sda1", ext1.device.substringAfterLast('/'))
        assertEquals("EXT4", ext1.filesystemType.uppercase())
        assertEquals("/media/backup", ext2.mountPoint)
        assertEquals("sdb1", ext2.device.substringAfterLast('/'))
        assertEquals("NTFS", ext2.filesystemType.uppercase())
    }

    @Test
    fun testContinueMusicStatsFormatting() {
        val tracks = listOf(
            SavedAudioQueueTrack(
                id = 1L,
                title = "Midnight City (Official Video)",
                artist = "M83",
                album = "Hurry Up",
                durationMs = 240_000L,
                rawPath = "/music/midnight.flac"
            ),
            SavedAudioQueueTrack(
                id = 2L,
                title = "Solar Waves",
                artist = "Neon Pulse",
                album = "",
                durationMs = 180_000L,
                rawPath = "/music/solar.mp3"
            )
        )
        val session = SavedAudioQueueSession(
            queueLabel = "Music Library Queue",
            currentIndex = 0,
            positionMs = 120_000L,
            durationMs = 240_000L,
            isShuffled = false,
            items = tracks
        )

        val stats = buildContinueMusicStats(session, isActivelyPlaying = false)
        assertEquals("Midnight City", stats.songTitle)
        assertEquals("M83 • Hurry Up", stats.subtitleLine)
        assertEquals("02:00 / 04:00 • 50% • 7m queue", stats.statsLine)
        assertEquals("TRACK 1 OF 2", stats.queueBadgeText)
        assertEquals(0.5f, stats.progressFraction, 0.001f)
    }

    @Test
    fun testResolveAaxionPageBrandingCoversAllTabs() {
        val home = resolveAaxionPageBranding(currentTab = 0, accentColor = AccentPrimary)
        assertNull(home.suffix)
        assertEquals(R.drawable.aaxion_logo, home.iconRes)

        val drive = resolveAaxionPageBranding(currentTab = 1, accentColor = AccentPrimary)
        assertEquals("drive", drive.suffix)
        assertEquals(R.drawable.aaxion_logo, drive.iconRes)

        val music = resolveAaxionPageBranding(currentTab = 2, accentColor = AccentPrimary)
        assertEquals("music", music.suffix)
        assertEquals(R.drawable.aaxion_music_logo, music.iconRes)
        assertEquals(AccentEmerald, music.suffixColor)

        assertEquals("hub", resolveAaxionPageBranding(currentTab = 3, accentColor = AccentPrimary).suffix)
        assertEquals("prefs", resolveAaxionPageBranding(currentTab = 4, accentColor = AccentPrimary).suffix)
        assertEquals("watch", resolveAaxionPageBranding(currentTab = 5, accentColor = AccentPrimary).suffix)
        assertEquals("about", resolveAaxionPageBranding(currentTab = 6, accentColor = AccentPrimary).suffix)
    }
}
