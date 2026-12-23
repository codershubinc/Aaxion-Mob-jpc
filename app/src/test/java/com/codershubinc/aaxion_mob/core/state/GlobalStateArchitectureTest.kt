package com.codershubinc.aaxion_mob.core.state

import com.codershubinc.aaxion_mob.core.data.AppPreferencesSnapshot
import com.codershubinc.aaxion_mob.core.data.AuthSnapshot
import com.codershubinc.aaxion_mob.core.external.watchlibrary.MediaHubFilter
import com.codershubinc.aaxion_mob.core.external.watchlibrary.MediaHubState
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryConfigState
import com.codershubinc.aaxion_mob.core.external.watchlibrary.WatchLibraryStore
import com.codershubinc.aaxion_mob.core.model.AccentTheme
import com.codershubinc.aaxion_mob.core.model.IconPackTheme
import com.codershubinc.aaxion_mob.feature.drive.DriveViewModel
import com.codershubinc.aaxion_mob.feature.drive.FileCategory
import com.codershubinc.aaxion_mob.feature.drive.SortField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalStateArchitectureTest {

    @Test
    fun `DriveViewModel exposes single atomic DriveUiState updates`() {
        val vm = DriveViewModel()
        assertEquals("/", vm.uiState.value.currentPath)
        assertTrue(vm.uiState.value.isGridView)
        assertFalse(vm.uiState.value.canNavigateUp)

        vm.searchQuery = "dune"
        vm.selectedCategory = FileCategory.VIDEOS
        vm.sortField = SortField.SIZE
        vm.sortAscending = false
        vm.toggleViewMode()

        val snap = vm.uiState.value
        assertEquals("dune", snap.searchQuery)
        assertEquals(FileCategory.VIDEOS, snap.selectedCategory)
        assertEquals(SortField.SIZE, snap.sortField)
        assertFalse(snap.sortAscending)
        assertFalse(snap.isGridView)
    }

    @Test
    fun `WatchLibraryStore hub filter and search actions update StateFlow`() {
        WatchLibraryStore.clearAllFilters()
        WatchLibraryStore.setFilter(MediaHubFilter.SERIES)
        WatchLibraryStore.setStatus("Watching")
        WatchLibraryStore.setGenre("Sci-Fi")
        WatchLibraryStore.setSearchExpanded(true)
        WatchLibraryStore.setSearchQuery("Severance")

        val snap = WatchLibraryStore.hubState.value
        assertEquals(MediaHubFilter.SERIES, snap.selectedFilter)
        assertEquals("Watching", snap.selectedStatus)
        assertEquals("Sci-Fi", snap.selectedGenre)
        assertTrue(snap.isSearchExpanded)
        assertEquals("Severance", snap.searchQuery)

        // Toggling same status clears it
        WatchLibraryStore.setStatus("Watching")
        assertNull(WatchLibraryStore.hubState.value.selectedStatus)

        WatchLibraryStore.clearAllFilters()
        WatchLibraryStore.setSearchExpanded(false)
        assertEquals(MediaHubFilter.ALL, WatchLibraryStore.hubState.value.selectedFilter)
        assertEquals("", WatchLibraryStore.hubState.value.searchQuery)
    }

    @Test
    fun `WatchLibraryConfigState and MediaHubState computed properties work cleanly`() {
        val unconfigured = WatchLibraryConfigState()
        assertFalse(unconfigured.isConfigured)
        assertEquals(0, unconfigured.ignoredCount)

        val configuredWithKey = WatchLibraryConfigState(
            apiKey = "wl_123",
            ignoredTitles = setOf("tt01", "sample")
        )
        assertTrue(configuredWithKey.isConfigured)
        assertEquals(2, configuredWithKey.ignoredCount)

        val hub = MediaHubState(totalCount = 40, reachedEnd = false)
        assertTrue(hub.hasMore)
        val hubEnded = MediaHubState(totalCount = 40, reachedEnd = true)
        assertFalse(hubEnded.hasMore)
    }

    @Test
    fun `AuthSnapshot and AppPreferencesSnapshot defaults and login state`() {
        val signedOut = AuthSnapshot()
        assertFalse(signedOut.isLoggedIn)

        val partial = AuthSnapshot(isInitialized = true, accessToken = "acc", masterToken = null)
        assertFalse(partial.isLoggedIn)

        val signedIn = AuthSnapshot(isInitialized = true, accessToken = "acc", masterToken = "mst")
        assertTrue(signedIn.isLoggedIn)

        val prefs = AppPreferencesSnapshot()
        assertEquals(AccentTheme.SAPPHIRE_BLUE, prefs.accentTheme)
        assertEquals(IconPackTheme.MINIMAL_ROUNDED, prefs.iconPackTheme)
        assertFalse(prefs.hideStatusBar)
        assertFalse(prefs.hideNavigationBar)
        assertFalse(prefs.isLoaded)
    }
}
