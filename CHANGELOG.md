# Changelog

All notable changes to **AaxionMob** are documented in this file.

---

## [v0.0.3] — "Grey Matter" (Build 3) — 2026-12-07

*Named after Ben 10's sharpest Galvan intellect, **Grey Matter** focuses on smarter metadata, cleaner visual hierarchy, and a deeply refactored architecture.*

### ✨ New Features & Enhancements
- **Watch Library & MediaHub**:
  - Added full-bleed `2:3` glassmorphic poster cards and a matching full-bleed details modal in `MediaHubScreen` and `MediaHubDetailsModal`.
  - Switched MediaHub to the paginated `/api/library` endpoint with Bearer token authentication and total item count.
  - Added Watch Library scrobble actions (`Watching`, `Completed`, `Plan to Watch`, `On Hold`) and title block/allow controls directly inside the File Action Modal (`WatchLibrarySubmenu`) and media popups.
  - Automatically scrobbles the final episode of a series at 50% playback with season and episode metadata.
  - Conditionally shows the Watch Library sidebar tab when an API key or endpoint is configured.
- **LibVLC Video Player**:
  - Show system status and navigation bars whenever player controls and title overlays are visible.
- **File Action Modal Redesign**:
  - Upgraded `FileActionModal` to a deep OLED surface (`SurfaceModalOled`) with `24.dp` rounded corners, a top-lit vertical gradient border, `500.dp` max width, and a `20.dp` bottom scroll fade.
  - Grouped actions into inset glass `ActionSectionCard` containers with subtle dividers, unified neutral slate utility icons, tonal secondary buttons, and warm amber focus reserved for primary video playback and IMDb ratings.
- **Drive Grid, Breadcrumbs & Storage**:
  - Added `2:3` glass/gradient fallback poster covers with centered media icons and wrapped titles for media without posters or failed image loads; guarded IMDb rating badges for empty/`N/A` values.
  - Aligned folder tiles in media poster grids to `2:3` proportions with category badges.
  - Fixed long filenames in grid cards to stay on a single line with clean `MiddleEllipsis` truncation.
  - Collapsed Linux external mount prefixes (`/run/media/<user>/<volume>`, `/media/<user>/<volume>`, `/mnt/<volume>`) in `InteractiveBreadcrumbs` while preserving full navigation paths, and derived external drive display names from their mount point.
  - Improved dark-mode contrast for mount paths and free-space labels in `SidebarStorageDevices`.
- **File Classification & Iconography**:
  - Gave `.sh`, `.bash`, `.zsh`, and `.fish` scripts a high-contrast terminal emerald (`#34D399`) icon instead of the dark bash SVG.
  - Separated `.log` (warm amber `ReceiptLong` / `LOG`) from `.txt`, added `.hprof` diagnostic (`HEAP`) styling, and added `Modelfile` recognition.

### 🧹 Refactoring & Cleanup
- Consolidated `WatchLibraryModels.kt` and `WatchLibraryApi.kt` into `core/external/watchlibrary/`.
- Moved `UploadRepository.kt` to `core/data/`.
- Removed duplicate MediaSession facades in `core/media/`, unused `res/raw/aaxion_logo.svg`, and template test files.
- Reorganized `feature/drive/` into `components/`, `modals/`, and `util/` subpackages, and mirrored `core/` and `feature/` package structure across all 16 unit test suites.

---

## [v0.0.2] — Build 1
- Initial public preview with Aaxion Drive explorer, built-in Code/Markdown/PDF/Text/Image viewers, LAN server discovery, external storage mounts, and AMOLED Glassmorphism UI.
