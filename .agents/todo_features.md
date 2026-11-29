# Planned Features (To Be Implemented)

## Media & Streaming Upgrades
### Android Picture-in-Picture (PiP)
- Allow `FullScreenVideoPlayer` to shrink into a system Picture-in-Picture (PiP) window when navigating out of the app (pressing Home or switching apps).
- Wire `onUserLeaveHint` / `PictureInPictureParams` in `MainActivity` when the in-app LibVLC video player is active, with play/pause remote actions and aspect ratio matching.

---

## Storage & Background Sync
- **Wi-Fi Auto-Backup**: Optional WorkManager background sync for phone folders (e.g. `DCIM/Camera` or `Downloads`) when connected to your local LAN server.
- **Batch Actions in Selection Island**: Expand the `>1` multi-select island in `DriveFilesView` with **Delete** and **Move to...** alongside **Download**.
