# AaxionMob Project Rules & Engineering Guardrails (`.agents/RULE.md`)

All AI agents and contributors working in **AaxionMob** must follow these rules strictly across UI, architecture, state management, networking, playback telemetry, and Git commits.

---

## 1. Visual Design & Theming (`ui/theme/` & `ui/designsystem/`)

AaxionMob follows the **Aaxion Obsidian Flagship Design System**. Also see [theming.md](file:///home/swap/Github/AaxionMob/.agent/rules/theming.md).

### 1.1 Mandatory Color, Shape & Typography Tokens
- **Canvas & Surfaces:**
  - Always use `AaxionBg` (`#000000` AMOLED true black) for app/screen/dialog backgrounds — zero white flashes on navigation transitions or back presses.
  - Use `Surface1`, `Surface2`, `Surface3`, `SurfaceSheetSolid`, `SurfaceModalOled`, and `GlassBrushes.glassSurface(...)` / `GlassBrushes.elevatedPopupSurface(...)`.
  - Borders & Dividers: use `GlassBrushes.specularBorder(...)` and `GlassHairline` (`GlassDividerSubtle`).
- **Active Theme Accent:**
  - Always read **`LocalAccentColor.current`** (or `AaxionTheme.accent`) for buttons, toggles, active pills, queue highlights, progress/scrubber active bars, sliders, switches, and menu active items so the entire app respects the user's selected Accent Theme in Settings.
  - **Artwork Palette Rule:** `ArtworkColorExtractor` palettes are strictly for decorative ambient background auras, orbital vinyl glow rings, and optional track metadata accents — **never** override interactive UI buttons, top bar toggles, popup menus, or transport controls away from `LocalAccentColor.current`.
- **Zero Hardcoded Literals Outside `ui/theme/`:**
  - **NEVER** hardcode `Color(0x...)` inside `feature/` or `ui/designsystem/` (add semantic tokens in `ui/theme/Color.kt` if needed).
  - **NEVER** hardcode `RoundedCornerShape(<n>.dp)` literals outside `ui/theme/` (except `CircleShape` / `50`); always use `CornerRadius*` constants from `ui/theme/Shape.kt` (`CornerRadiusMicro`, `CornerRadiusBar`, `CornerRadiusTiny`, `CornerRadiusBadge`, `CornerRadiusCompact`, `CornerRadiusSmall`, `CornerRadiusBadgeMedium`, `CornerRadiusChip`, `CornerRadiusPill`, `CornerRadiusCardCompact`, `CornerRadiusMedium`, `CornerRadiusHero`, `CornerRadiusCard`, `CornerRadiusSearchPill`, `CornerRadiusModal`, `CornerRadiusIsland`, `CornerRadiusSheetLarge`).
- **Typography:**
  - Primary UI text & labels: `ModernSans` (`TextPrimary`, `TextSlateLight`, `TextSecondary`, `TextTertiary`, `MusicTextMuted`, `MusicTextSecondary`).
  - Technical telemetry, timestamps, counters, queue badges: `JetBrainsMono` with `fontFeatureSettings = "tnum"`.

### 1.2 Mandatory Reusable UI Components (`ui/designsystem/`)
Never invent off-theme buttons, dirty round back buttons, or raw Material3 controls when an Aaxion component exists:
- **Buttons:** Always reuse `AaxionButton(variant = PRIMARY/SECONDARY/TONAL/GHOST/DANGER/SUCCESS, size = SM/MD/LG)` / `AaxionIconButton(...)` or `GlassButton` / `GlassPillIconButton` — consistently across all screens (Music, Settings, Network Manager, Navigation back buttons, Dialogs).
- **Menus:** Always use `GlassContextMenu(...)` + `GlassMenuDivider()` — **never** raw `DropdownMenu(containerColor = ...)`.
- **Cards, Dialogs & Sheets:** Always use `GlassCard` / `InsetGroupedGlassCard` + `InsetGlassDivider`, `GlassDialog`, and `GlassModalBottomSheet`.

### 1.3 Custom Branding & Artwork Cropping
- **No Stock / Fallback Icons:** Use Aaxion's custom dynamic `A` icon with cuts everywhere instead of stock/fallback icons; keep sidebar/header branding text dynamic per active page/tab (e.g., `Aaxion`, `Aaxion Drive`, `Aaxion Music` with custom font styling on the section name and bottom-right music note badge on the music icon).
- **Uniform Artwork Crop Ratio:** Use the shared artwork aspect/crop constant (`ContentScale.Crop` / shared ratio var) consistently across immersive player views, music track cards, and offline artwork caches.

---

## 2. Responsive Layout, Animations & Immersive Player UX

### 2.1 Responsive Adaptation (Tablet Landscape vs Mobile Portrait)
Every major screen and immersive overlay (both **local `ImmersiveAudioScreen`** and **`RemoteImmersiveViewerDialog`**) must adapt cleanly:
- **Tablet Landscape (`maxWidth >= 600.dp && maxWidth > maxHeight`):**
  - Split stage `Row`: left/center player stage (`weight(1f)`) + right-side expandable **`PlayingQueuePanel`** (`width = 300.dp`, `expandHorizontally` + `slideInHorizontally` + `fadeIn` / `shrinkHorizontally` + `slideOutHorizontally` + `fadeOut`).
  - Smoothly scale down `OrbitalVinylArtwork` slightly and shift ambient aura horizontally when the side queue is open.
- **Mobile Portrait (`!isTabletLandscape`):**
  - Scrollable vertical editorial stack (`.verticalScroll(...)` + pull-down swipe-to-dismiss nested scroll) so small phones never clip transport or volume controls.
  - Compact top bar pills (`NOW PLAYING` / device pill, compact `LyricsTopBarButton`, compact queue pill with item count + `LocalAccentColor` active highlight).
  - Queue opens as a bottom modal scrim (`ScrimDark`) + slide-up `PlayingQueuePanel` sheet (`slideInVertically` + `fadeIn`), with an enabled `BackHandler` to close the queue sheet before dismissing the screen.

### 2.2 Lyrics, Scrubber, Controls & Motion Rules
- **Apple Music-Style Pure Text Lyrics:**
  - Display synced lyrics directly **below artwork and track metadata** as pure typography (smaller muted previous line, slightly larger bold bright active line, muted next line; tap-to-seek when backed by a local player; long-press on Lyrics button for auto-captions/force-refresh/visibility options).
  - **NEVER** wrap lyrics in a colored box/card/container div, **NEVER** shrink the artwork when lyrics open, and **NEVER** push or shift surrounding controls (place in a fixed-height/positioned slot with fade transitions).
- **Minimal Top/Lower Controls:** Keep collapse arrow, offline download button, lyrics button, and queue toggle clean; house secondary actions (playback speed, save playlist, open externally, close player) in the gear menu next to device-synced volume slider and active audio output device badge (with Bluetooth device icon & battery %).
- **Scrubber Timestamps:** Render elapsed and total timestamps above both ends of the symmetric waveform scrubber in readable tabular monospace (`JetBrainsMono`).
- **Smooth UI Transitions:** Always animate container appearance/removal (`AnimatedVisibility`, `animateDpAsState`, `animateFloatAsState`) to prevent jittery layout snaps; show skeleton loading or smooth themed spinners on initial loads AND explicit refreshes.
- **Synchronous Pre-Open State:** Pass persisted toggles (like `isQueueVisible`) synchronously into modal/screen `collectAsState(initial = ...)` before opening so frame 1 never flickers or replays an unintended hide animation.

---

## 3. Architecture, Global State & Modularity

- **Strict Package Separation:**
  - `core/server/` (`ServerHandler`): Single global source of truth for resolving the active server URI (`getServerUri`), continuously syncing across LAN discovery IPs (ranked by priority: `0` Ethernet -> `1` Wi-Fi 6GHz -> `2` 5GHz -> `3` 2.4GHz; excluding `-1` Docker/virtual and `-2` loopback) and configured fallback `tunnelUri`. Store server `device_id` cleanly; show re-authenticate prompt if legacy session info is missing.
  - `core/network/`: Network discovery (`ServerDiscovery`), connection management (`NetworkManager`), HTTP `Fetcher`, `ApiEndpoints`, `AaxionUrlBuilder`. Keep network/discovery infrastructure in `core/`, completely separate from `feature/` UI screens.
  - `core/media/globalmedia/` & `core/media/stats/`: App-wide in-memory `StateFlow` singletons (`MusicLibraryRepository`, `MusicSubtitlesRepository`, `StatsSyncManager`, `LiveStatsWsClient`, `MusicStatsDb`) shared across Home, Music, Floating Island, and Remote Viewer.
- **In-Memory Runtime State vs DB Persistence:**
  - Keep active transient UI/network/player/remote state in fast **in-memory `StateFlow`s** — never hit SQLite on every frame or UI state read.
  - Persist durable preferences (`tunnelUri`, `stats_device_id`, offline index, play telemetry) in SQLite / `DataStoreManager` and hydrate into memory on startup.
- **Modular Large Files:** Keep screens concise and modular (e.g., `HomeScreen.kt < 150 lines`, `SettingsScreen` split into focused section modules).

---

## 4. Networking, URL Safety, Telemetry & Offline Rules

- **Zero Persisted `?tkn=` or Host URLs:** NEVER persist tokenized (`?tkn=`) URLs or hardcoded server base URLs in SQLite, backups, or sync requests. Store `rawPath` / `songKey` / `trackId` and build playable/artwork URLs dynamically via `AaxionUrlBuilder` + `ServerHandler` + `TokenManager`.
- **Offline Music Cache:** Store downloaded tracks and cached artwork under the dedicated `/music` cache directory, track cache storage usage for Settings -> Storage, provide one-tap Download All, and fall back gracefully to offline tracks when disconnected.
- **Playback Telemetry & Sync:**
  - Preserve `stats_device_id` and local stats DB across accidental/normal logouts unless the user explicitly chooses to wipe local history.
  - Measure music listen time via elapsed active `Playing` stopwatch (never position subtraction across seeks, never paused intervals; mint a fresh UUID `session_id` per track start and Repeat-1 loop).
  - Keep sync HTTP/WS frames lightweight: chunked events (`<= 75`), chunked playback progress (`<= 50`), no base64 artwork in JSON/WS (lazy 512×512 JPEG upload only on server request), incremental `sinceMs` watermarks, live WebSocket hydration (`HELLO_SNAPSHOT`, `NOW_PLAYING`, `STATS_UPDATED`, `QUEUE_UPDATED`), `prefsDirty` tracking, and graceful `404`/`501` pre-upgrade server fallback without losing `dirty = 1` rows.
  - Never auto-hijack an actively playing local device queue from remote updates — surface a `"Resume queue from <device>"` prompt card instead, and show remote playback in the Floating Island / Continue cards only when local playback is idle.

---

## 5. Git Commits & Verification

- **Commit Only When Requested:** Never run `git commit` or `git push` unless explicitly asked by the user.
- **Date-First, Feature-Second Splitting:**
  - Group working-tree changes primarily by file modification date (`mtime`, chronological oldest -> newest), then split within each date by logical feature/scope using Conventional Commits (`<type>(<scope>): <imperative summary>`).
  - Exclude pure local IDE/config churn (e.g., `.idea/`) unless explicitly requested.
- **Verification Discipline:**
  - Run `./gradlew testDebugUnitTest assembleDebug` after final edits, run theme guardrail grep checks (`Color(0x|RoundedCornerShape([0-9]` outside `ui/theme/`), and report only directly observed build, test XML counts, and device results.
