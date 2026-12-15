# Planned Features (To Be Implemented)

## Media & Streaming Upgrades
### Android Picture-in-Picture (PiP)
- Allow `FullScreenVideoPlayer` to shrink into a system Picture-in-Picture (PiP) window when navigating out of the app (pressing Home or switching apps).
- Wire `onUserLeaveHint` / `PictureInPictureParams` in `MainActivity` when the in-app LibVLC video player is active, with play/pause remote actions and aspect ratio matching.

---

## Storage & Background Sync
- **Wi-Fi Auto-Backup**: Optional WorkManager background sync for phone folders (e.g. `DCIM/Camera` or `Downloads`) when connected to your local LAN server.
- **Batch Actions in Selection Island**: Expand the `>1` multi-select island in `DriveFilesView` with **Delete** and **Move to...** alongside **Download**.

---

## Global State & Architecture Upgrades (Audit)
- **Watch Library Global Store (`WatchLibraryStore` / `WatchLibraryManager`)**:
  - Hoist loaded `/api/library` pages, total count, sort/filter state, configuration (`baseUrl`, `apiKey`, `isAutoScrobble`), and ignored-titles set into a global in-memory `StateFlow` hydrated once on startup instead of local `remember` inside `MediaHubScreen` and repeated `SharedPreferences` reads across `Sidebar`, `SettingsScreen`, `WatchLibrarySubmenu`, and `PlayerWatchLibraryHelper`.
- **Unified `DriveViewModel` `StateFlow<DriveUiState>`**:
  - Consolidate split `MutableStateFlow`s (`_files`, `_searchQuery`, `_selectedCategory`, `_sortField`, `_sortAscending`, `_selectedItem`, `_isGridView`), property wrappers, and separate `mutableStateOf` fields (`currentPath`, `isLoading`, `errorMessage`) into one atomic `StateFlow<DriveUiState>`.
- **Global `AppPreferencesStore` (In-Memory `DataStoreManager` Cache)**:
  - Hydrate accent theme, icon pack, status-bar/navigation-bar visibility flags once into an app-wide eager `StateFlow<AppPreferences>` instead of creating separate `DataStoreManager(context)` instances inside `DialogWindowHelper`, `SettingsScreen`, and `MainActivity`.
- **Reactive `AppUpdateManager` State (`StateFlow<UpdateCheckResult?>`)**:
  - Expose global update check/download state so Sidebar, Settings, and About screens share live release availability badges and avoid redundant `SharedPreferences` reads.
- **Global Auth Context (`LocalAuthState` / `TokenManager`)**:
  - Expose `TokenManager`'s `StateFlow` snapshot via CompositionLocal / shared provider instead of threading `token: String` manually through screen and modal parameters (preventing stale captured tokens across background refreshes).

