---
description: AaxionMob LAN priority routing, URL/token safety, offline cache, playback telemetry, and Git/build verification rules.
---

# Networking, Telemetry, Offline Cache & Verification Rules

---

## 1. LAN Discovery, Routing Priority & Server Info

- **Global Resolution (`ServerHandler`):** Resolve all API/stream/artwork URLs through `ServerHandler` + `AaxionUrlBuilder` rather than storing or hardcoding host URLs in features.
- **Interface Priority Ranking:** Prefer fastest verified interface ascending (`0` Ethernet -> `1` Wi-Fi 6GHz -> `2` Wi-Fi 5GHz -> `3` Wi-Fi 2.4GHz) while excluding negative-priority Docker/VPN/loopback interfaces (`-1`, `-2`) and failing over cleanly to configured `tunnelUri`.
- **Server Identity Verification:** Store authenticated `device_id` and `username` on sign-in so `ConnectionManager` can compare session ID vs mDNS `device_id`; surface actionable `Re-authenticate` prompts when cached credentials are incomplete.

---

## 2. Token Security & Offline Resilience

- **Zero Persisted `?tkn=` or Host URLs:** **NEVER** persist `?tkn=` query tokens or full server base URLs in SQLite, backups, or `/sync` payloads. Persist `rawPath` / `songKey` / `trackId` and reconstruct URLs dynamically per request.
- **Offline Music Cache:** Store downloaded tracks and artworks in the dedicated `/music` cache directory, report cache storage size under Settings -> Storage, support one-tap Download All, and fall back seamlessly to cached tracks when offline.

---

## 3. Playback Telemetry & Live WebSocket Sync

- **Preserve Identity Across Logout:** Normal logout clears session/auth tokens while keeping `stats_device_id` and `MusicStatsDb` intact unless explicitly wiped by the user.
- **Elapsed Active Stopwatch:** Measure `listened_ms` strictly from active `Playing` elapsed wall time (ignore seek jumps and paused time; mint a fresh UUID `session_id` per track start and Repeat-1 loop).
- **Lightweight Chunked Sync & WS:**
  - Chunk `/music/stats/sync` (`<= 75` events) and `/playback/sync` (`<= 50` items, tracking `prefsDirty` separately so language/subtitle changes still sync when video items are clean).
  - Never embed base64 cover art in sync JSON or WS `LIVE_TICK`; lazily upload `512x512` JPEG art only when requested via `missingArtworkSongIds` / `ARTWORK_NEEDED`.
  - Treat `404`/`501` sync responses gracefully as pre-upgrade servers without losing `dirty = 1` rows.
  - **Conflict Rule:** Never hijack an actively playing device's local queue from remote `QUEUE_UPDATED` events — surface a prompt (`"Resume queue from <device>"`), and display remote playback in the Floating Island / continue card only when local playback is idle.

---

## 4. Build Verification & Git Commits

- **Verify Before Reporting:** After edits, run theme guardrail scans (`rg` for hardcoded `Color(0x` or `RoundedCornerShape([0-9]` outside `ui/theme/` and raw `DropdownMenu`/`AlertDialog`) and run `./gradlew testDebugUnitTest assembleDebug` (`TOTAL`, `FAILED`, `SKIPPED` XML counts), reporting only directly observed results.
- **Git Commits Only When Requested:** Never run `git commit` or `git push` unprompted. When requested, exclude `.idea/` IDE churn and split changes chronologically by `mtime` first and feature/scope second using Conventional Commits (`<type>(<scope>): <summary>`).
