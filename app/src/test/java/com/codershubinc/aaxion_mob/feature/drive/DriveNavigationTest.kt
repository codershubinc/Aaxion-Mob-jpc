package com.codershubinc.aaxion_mob.feature.drive

import com.codershubinc.aaxion_mob.feature.drive.util.DrivePathHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveNavigationTest {

    @Test
    fun testNormalizePath() {
        assertEquals("/", DrivePathHelper.normalizePath("/"))
        assertEquals("/", DrivePathHelper.normalizePath(""))
        assertEquals("/", DrivePathHelper.normalizePath("  "))
        assertEquals("/Movies", DrivePathHelper.normalizePath("/Movies"))
        assertEquals("/Movies", DrivePathHelper.normalizePath("/Movies/"))
        assertEquals("/Movies/Action", DrivePathHelper.normalizePath("/Movies/Action///"))
    }

    @Test
    fun testCanNavigateUp() {
        assertFalse(DrivePathHelper.canNavigateUp("/"))
        assertFalse(DrivePathHelper.canNavigateUp(""))
        assertTrue(DrivePathHelper.canNavigateUp("/Movies"))
        assertTrue(DrivePathHelper.canNavigateUp("/Movies/Action"))
        assertTrue(DrivePathHelper.canNavigateUp("/storage/emulated/0"))
    }

    @Test
    fun testGetParentPath() {
        assertEquals("/", DrivePathHelper.getParentPath("/"))
        assertEquals("/", DrivePathHelper.getParentPath("/Movies"))
        assertEquals("/Movies", DrivePathHelper.getParentPath("/Movies/Action"))
        assertEquals("/Movies/Action", DrivePathHelper.getParentPath("/Movies/Action/2024"))
        assertEquals("/storage/emulated/0", DrivePathHelper.getParentPath("/storage/emulated/0/Download"))
        assertEquals("/storage/emulated", DrivePathHelper.getParentPath("/storage/emulated/0"))
        assertEquals("/storage", DrivePathHelper.getParentPath("/storage/emulated"))
        assertEquals("/", DrivePathHelper.getParentPath("/storage"))
    }

    @Test
    fun testIsAncestor() {
        assertTrue(DrivePathHelper.isAncestor("/", "/Movies"))
        assertTrue(DrivePathHelper.isAncestor("/", "/Movies/Action"))
        assertTrue(DrivePathHelper.isAncestor("/Movies", "/Movies/Action"))
        assertTrue(DrivePathHelper.isAncestor("/Movies", "/Movies/Action/2024"))

        assertFalse(DrivePathHelper.isAncestor("/Movies", "/Movies")) // Same path
        assertFalse(DrivePathHelper.isAncestor("/Movies", "/Series")) // Sibling
        assertFalse(DrivePathHelper.isAncestor("/Movies", "/")) // Parent is not ancestor of root
        assertFalse(DrivePathHelper.isAncestor("/Movies/Action", "/Movies")) // Child is not ancestor of parent
    }

    @Test
    fun testSimulatedNavigationStack() {
        val history = mutableListOf<String>()
        var currentPath = "/"

        fun navigateTo(path: String) {
            val target = DrivePathHelper.normalizePath(path)
            val curr = DrivePathHelper.normalizePath(currentPath)
            if (curr != target) {
                val idx = history.lastIndexOf(target)
                if (idx != -1) {
                    while (history.size > idx) history.removeAt(history.size - 1)
                } else if (target == "/") {
                    history.clear()
                } else {
                    history.add(curr)
                }
                currentPath = target
            }
        }

        fun navigateUp(): Boolean {
            val curr = DrivePathHelper.normalizePath(currentPath)
            while (history.isNotEmpty() && DrivePathHelper.normalizePath(history.last()) == curr) {
                history.removeAt(history.size - 1)
            }
            if (history.isNotEmpty()) {
                val last = history.last()
                if (DrivePathHelper.isAncestor(last, curr)) {
                    currentPath = history.removeAt(history.size - 1)
                    return true
                }
            }
            if (DrivePathHelper.canNavigateUp(curr)) {
                currentPath = DrivePathHelper.getParentPath(curr)
                history.removeAll { it.length >= curr.length }
                return true
            }
            return false
        }

        // 1. Initial state
        assertEquals("/", currentPath)
        assertFalse(DrivePathHelper.canNavigateUp(currentPath))

        // 2. Drill down
        navigateTo("/Movies")
        assertEquals("/Movies", currentPath)
        assertTrue(DrivePathHelper.canNavigateUp(currentPath))

        navigateTo("/Movies/Action")
        assertEquals("/Movies/Action", currentPath)
        assertTrue(DrivePathHelper.canNavigateUp(currentPath))

        // 3. Navigate back
        assertTrue(navigateUp())
        assertEquals("/Movies", currentPath)
        assertTrue(DrivePathHelper.canNavigateUp(currentPath))

        assertTrue(navigateUp())
        assertEquals("/", currentPath)
        assertFalse(DrivePathHelper.canNavigateUp(currentPath))

        // Cannot go up further
        assertFalse(navigateUp())
        assertEquals("/", currentPath)

        // 4. Test breadcrumbs jump
        navigateTo("/Movies")
        navigateTo("/Movies/SciFi")
        navigateTo("/Movies/SciFi/2024")
        assertEquals("/Movies/SciFi/2024", currentPath)

        // Jump directly to /Movies
        navigateTo("/Movies")
        assertEquals("/Movies", currentPath)

        // Next back should go to /
        assertTrue(navigateUp())
        assertEquals("/", currentPath)
        assertFalse(DrivePathHelper.canNavigateUp(currentPath))
    }

    @Test
    fun testBuildBreadcrumbSegmentsCollapsesExternalMountPrefixes() {
        val runMediaSegments = DrivePathHelper.buildBreadcrumbSegments("/run/media/swap/HDD/Movies/Action")
        assertEquals(3, runMediaSegments.size)
        assertEquals("HDD", runMediaSegments[0].name)
        assertEquals("/run/media/swap/HDD", runMediaSegments[0].fullPath)
        assertTrue(runMediaSegments[0].isRoot)
        assertTrue(runMediaSegments[0].isExternal)
        assertEquals("Movies", runMediaSegments[1].name)
        assertEquals("/run/media/swap/HDD/Movies", runMediaSegments[1].fullPath)
        assertFalse(runMediaSegments[1].isRoot)
        assertEquals("Action", runMediaSegments[2].name)
        assertEquals("/run/media/swap/HDD/Movies/Action", runMediaSegments[2].fullPath)

        val mediaSegments = DrivePathHelper.buildBreadcrumbSegments("/media/swap/USB_DRIVE/Series")
        assertEquals(2, mediaSegments.size)
        assertEquals("USB_DRIVE", mediaSegments[0].name)
        assertEquals("/media/swap/USB_DRIVE", mediaSegments[0].fullPath)
        assertTrue(mediaSegments[0].isRoot)
        assertTrue(mediaSegments[0].isExternal)
        assertEquals("Series", mediaSegments[1].name)
        assertEquals("/media/swap/USB_DRIVE/Series", mediaSegments[1].fullPath)

        val mntSegments = DrivePathHelper.buildBreadcrumbSegments("/mnt/Backup")
        assertEquals(1, mntSegments.size)
        assertEquals("Backup", mntSegments[0].name)
        assertEquals("/mnt/Backup", mntSegments[0].fullPath)
        assertTrue(mntSegments[0].isRoot)
        assertTrue(mntSegments[0].isExternal)

        val standardSegments = DrivePathHelper.buildBreadcrumbSegments("/Movies/2024")
        assertEquals(3, standardSegments.size)
        assertEquals("Root", standardSegments[0].name)
        assertEquals("/", standardSegments[0].fullPath)
        assertFalse(standardSegments[0].isExternal)
        assertEquals("Movies", standardSegments[1].name)
        assertEquals("/Movies", standardSegments[1].fullPath)
    }
}
