---
description: AaxionMob package boundaries, global in-memory state, responsive layouts, and immersive UX rules.
---

# Architecture, Global State & Responsive UX Rules

---

## 1. Package Separation & Global State Singletons

- **Core vs Feature Separation:**
  - Keep discovery (`ServerDiscovery`), connection management (`NetworkManager`), global endpoint routing (`core/server/ServerHandler`), `Fetcher`, `ApiEndpoints`, and `AaxionUrlBuilder` inside `core/`. Never place discovery or HTTP infrastructure inside `feature/` UI packages.
  - Keep cross-screen media state in `core/media/globalmedia/` (`MusicLibraryRepository`, `MusicSubtitlesRepository`) and telemetry/sync in `core/media/stats/` (`StatsSyncManager`, `LiveStatsWsClient`, `MusicStatsDb`) exposed as app-wide `StateFlow` singletons.
- **In-Memory Runtime State vs DB Persistence:**
  - Hold active runtime connectivity, discovery candidates, active queue/player state, and UI state in fast **in-memory `StateFlow`s** — never query SQLite on every recomposition/frame.
  - Persist durable configuration and history (`tunnelUri`, `stats_device_id`, offline index, play sessions) in `DataStoreManager` / SQLite and hydrate into memory at startup.
- **Modular Screen Files:** Keep screens focused and scannable; split oversized UI modules (such as `SettingsScreen` or multi-card screens like `ConnectionManager`) into cohesive section files.

---

## 2. Responsive Layout & Motion Rules

- **Tablet Landscape vs Mobile Portrait Adaptation:**
  - Support both **Tablet Landscape** (`maxWidth >= 600.dp`/`720.dp`, split two-column layouts or player + right-side animated `300.dp` queue drawer) and **Mobile Portrait** (`.verticalScroll(...)` single-column stacks, compact top bars, bottom scrim `ScrimDark` + slide-up queue modal with `BackHandler` priority).
- **Smooth Transitions & Loading Feedback:**
  - Always animate appearing/disappearing blocks (`AnimatedVisibility`, `animateContentSize`, `animateDpAsState`, `animateColorAsState`) to prevent jittery snaps.
  - Trigger visible skeleton loading or themed spinners both on initial load **and** explicit user refreshes (not only initial empty load).
- **Synchronous Modal State Pre-Seeding:**
  - Pass persisted toggles (such as `isQueueVisible`) synchronously into dialogs/overlays via `collectAsState(initial = ...)` before opening so frame 1 never flickers or replays a hide animation.

---

## 3. Immersive Audio Player & Lyrics Constraints

- **Apple Music-Style Pure-Text Lyrics:**
  - Render synced lyrics below artwork and metadata as **pure typography** (muted prev/next lines, slightly larger bright active line, tap-to-seek for local tracks, long-press lyrics button for options).
  - **NEVER** wrap lyrics in a colored box/card/container, shrink artwork size, or shift surrounding transport controls — use a fixed-height positioned slot with fade transitions.
- **Minimal Focused Controls:** Keep collapse arrow, offline download button, lyrics button, and queue toggle clean; place secondary controls (playback speed, save playlist, external open, stop) in a `GlassContextMenu` gear menu beside device-synced volume controls and active output device badge (with Bluetooth device icon & battery %).
- **Scrubber Timestamps:** Show elapsed and total time in tabular `JetBrainsMono` above both ends of the symmetric waveform scrubber.
