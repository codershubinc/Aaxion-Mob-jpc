package com.codershubinc.aaxion_mob.core.fileclassifier

import androidx.compose.ui.graphics.Color
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.IconPackTheme
import com.codershubinc.aaxion_mob.core.fileclassifier.computeFileStyle
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileStyleResolverTest {

    private val accentColor = Color(0xFF6366F1)
    private val iconPack = IconPackTheme.MINIMAL_ROUNDED

    private fun createDir(name: String): FileItem = FileItem(
        name = name,
        isDir = true,
        size = 4096L,
        path = "/media/$name",
        rawPath = "/media/$name"
    )

    @Test
    fun testMediaReleaseFoldersDoNotGetSpecialEmblem() {
        val releases = listOf(
            "Black.Clover.S01.1080p.CR.HYBRiD.WEB-DL.MULTi.AAC2.0.H.264-4kHdHub.Com",
            "Breaking.Bad.S05.1080p.10Bit.BluRay.Hindi.ORG.2.0-English.5.1.HEVC.x265-HDHub4u.Tv",
            "Rick.and.Morty.S09.1080p.AMZN.WEB-DL.English.DDP5.1.H.265-4kHdHub.Com",
            "Game.of.Thrones.S08.2160p.UHD.HDR.BluRay.x265",
            "Stranger.Things.Season.4.720p.WEBRip.x264"
        )

        for (rel in releases) {
            val style = computeFileStyle(createDir(rel), accentColor, iconPack)
            assertTrue("Expected isFolder to be true for $rel", style.isFolder)
            assertNull("Media release folder '$rel' should NOT have an emblem", style.folderEmblem)
        }
    }

    @Test
    fun testStandardFoldersGetSpecialEmblem() {
        val standardDirs = listOf(
            "Downloads",
            "downloads",
            "My Downloads",
            "Videos",
            "Movies",
            "TV Series",
            "Music",
            "Pictures",
            "DCIM",
            "Documents",
            "Desktop",
            "docker"
        )

        for (dir in standardDirs) {
            val style = computeFileStyle(createDir(dir), accentColor, iconPack)
            assertTrue("Expected isFolder to be true for $dir", style.isFolder)
            assertNotNull("Standard folder '$dir' should have a special emblem or custom icon", style.folderEmblem ?: style.icon)
        }
    }

    @Test
    fun testHtmlAndHtmFilesGetSameIconAndDevicon() {
        fun createFile(name: String) = FileItem(
            name = name,
            isDir = false,
            size = 2048L,
            path = "/var/www/$name",
            rawPath = "/var/www/$name"
        )

        val htmlStyle = computeFileStyle(createFile("index.html"), accentColor, iconPack)
        val htmStyle = computeFileStyle(createFile("about.htm"), accentColor, iconPack)

        assertNotNull("HTML file should have a devicon", htmlStyle.deviconUrl)
        assertNotNull("HTM file should have a devicon", htmStyle.deviconUrl)
        org.junit.Assert.assertEquals("Both should use the HTML5 devicon", htmlStyle.deviconUrl, htmStyle.deviconUrl)
        assertTrue(htmStyle.deviconUrl!!.contains("html5/html5-original.svg"))
        org.junit.Assert.assertEquals("HTML", htmlStyle.badgeText)
        org.junit.Assert.assertEquals("HTML", htmStyle.badgeText)
        org.junit.Assert.assertEquals(htmlStyle.icon, htmStyle.icon)
        org.junit.Assert.assertEquals(htmlStyle.tint, htmStyle.tint)
    }

    @Test
    fun testShellScriptsUseHighContrastTerminalTint() {
        for (ext in listOf("sh", "bash", "zsh", "fish")) {
            val file = FileItem(
                name = "deploy.$ext",
                isDir = false,
                size = 512L,
                path = "/scripts/deploy.$ext",
                rawPath = "/scripts/deploy.$ext"
            )
            val style = computeFileStyle(file, accentColor, iconPack)
            org.junit.Assert.assertEquals(Color(0xFF34D399), style.tint)
            assertNull("Shell script should use high-contrast vector icon instead of dark bash SVG", style.deviconUrl)
            org.junit.Assert.assertEquals(ext.uppercase().take(4), style.badgeText)
        }
    }

    @Test
    fun testLogAndTxtHaveDistinctStyles() {
        val logFile = FileItem(
            name = "java_error_in_studio.log",
            isDir = false,
            size = 4096L,
            path = "/logs/java_error_in_studio.log",
            rawPath = "/logs/java_error_in_studio.log"
        )
        val txtFile = FileItem(
            name = "notes.txt",
            isDir = false,
            size = 1024L,
            path = "/docs/notes.txt",
            rawPath = "/docs/notes.txt"
        )

        val logStyle = computeFileStyle(logFile, accentColor, iconPack)
        val txtStyle = computeFileStyle(txtFile, accentColor, iconPack)

        org.junit.Assert.assertNotEquals("LOG and TXT should use distinct tints", txtStyle.tint, logStyle.tint)
        org.junit.Assert.assertNotEquals("LOG and TXT should use distinct icons", txtStyle.icon, logStyle.icon)
        org.junit.Assert.assertEquals("LOG", logStyle.badgeText)
        org.junit.Assert.assertEquals("TXT", txtStyle.badgeText)
    }

    @Test
    fun testExtensionlessDeveloperFilesGetNonGenericStyle() {
        for (name in listOf("Modelfile", "Dockerfile", "Makefile", "Vagrantfile")) {
            val file = FileItem(
                name = name,
                isDir = false,
                size = 1024L,
                path = "/project/$name",
                rawPath = "/project/$name"
            )
            val style = computeFileStyle(file, accentColor, iconPack)
            org.junit.Assert.assertNotEquals("$name should not fall back to generic FILE badge", "FILE", style.badgeText)
        }
    }
}
