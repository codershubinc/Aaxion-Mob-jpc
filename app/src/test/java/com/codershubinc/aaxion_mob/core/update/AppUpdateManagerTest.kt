package com.codershubinc.aaxion_mob.core.update

import com.codershubinc.aaxion_mob.core.AppConstants
import com.codershubinc.aaxion_mob.core.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun testRepoConstantsConfigured() {
        assertEquals("https://github.com/codershubinc/Aaxion-Mob-jpc", AppConstants.REPO_URL)
        assertEquals(
            "https://api.github.com/repos/codershubinc/Aaxion-Mob-jpc/releases/latest",
            AppConstants.GITHUB_LATEST_RELEASE_API
        )
    }

    @Test
    fun testVersionComparison() {
        assertTrue(AppUpdateManager.isNewerVersion("v0.2.0", "0.1.0"))
        assertTrue(AppUpdateManager.isNewerVersion("0.1.1", "0.1.0"))
        assertTrue(AppUpdateManager.isNewerVersion("1.0.0", "0.9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v0.2.0-beta", "0.1.9"))

        assertFalse(AppUpdateManager.isNewerVersion("0.1.0", "0.1.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v0.1.0", "0.1.0"))
        assertFalse(AppUpdateManager.isNewerVersion("0.0.9", "0.1.0"))
    }

    @Test
    fun testParseLatestReleaseJson() {
        val sampleJson = """
            {
              "tag_name": "v0.2.0",
              "name": "Photon Release",
              "body": "- Added Auto-Play Next\n- Added Media Hub",
              "html_url": "https://github.com/codershubinc/Aaxion-Mob-jpc/releases/tag/v0.2.0",
              "published_at": "2026-11-30T10:00:00Z",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt",
                  "size": 128
                },
                {
                  "name": "AaxionMob-v0.2.0-release.apk",
                  "browser_download_url": "https://example.com/AaxionMob-v0.2.0-release.apk",
                  "size": 45000000
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateManager.parseLatestReleaseJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("v0.2.0", parsed!!.tagName)
        assertEquals("0.2.0", parsed.versionName)
        assertEquals("Photon Release", parsed.releaseName)
        assertEquals("2026-11-30", parsed.publishedAt)
        assertEquals("https://example.com/AaxionMob-v0.2.0-release.apk", parsed.apkDownloadUrl)
        assertEquals(45000000L, parsed.apkSizeBytes)
    }
}
