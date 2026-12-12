# AaxionMob

**Latest Release:** `v0.0.3` — **"Grey Matter"** *(Build 3)* · [Changelog](CHANGELOG.md)

Android client for **Aaxion Server** built with **Jetpack Compose**, **Material 3**, and an **AMOLED Glassmorphic** design system for file management, media streaming, Watch Library tracking, and storage administration.

## Features

- **Drive & Storage**: Grid/List views, collapsed external mount breadcrumbs, search & category filters, background uploads, and host/USB storage volume tiles.
- **Media & Watch Library**: Full-bleed `2:3` poster grid & MediaHub, OMDB metadata lookup, LibVLC full-screen player, Floating Island audio/video playback, and Watch Library scrobbling/blocking.
- **Built-in Viewers**: Syntax-highlighted Code, Markdown, PDF, Image (including GIF/SVG), and chunked large-Text viewers.
- **Smart Iconography**: Devicon SVG caching, extensionless developer file recognition (`Makefile`, `Dockerfile`, `Modelfile`, `.env`), and high-contrast file badges.
- **Networking & Adaptive UI**: LAN server discovery, live ping latency, automatic token refresh, and responsive mobile/tablet/desktop layouts.

## Project Structure

```
app/src/main/java/com/codershubinc/aaxion_mob/
├── core/
│   ├── data/            # Repositories, TokenManager, OMDB & poster caches
│   ├── external/        # External integrations (watchlibrary/)
│   ├── fileclassifier/  # DeviconHelper, FileStyleResolver
│   ├── media/           # MediaPlayerManager, VlcPlayerManager, mediasession/
│   ├── model/           # FileItem, AuthModels, SystemModels
│   ├── network/         # Retrofit services, ApiEndpoints, ServerDiscovery
│   ├── upload/          # UploadManager, UploadQueueWorker, FileUploadService
│   └── util/            # Helpers (download/, system/, text/)
├── feature/
│   ├── auth/            # Authentication & Login
│   ├── drive/           # DriveScreen, DriveViewModel, components/, modals/, fileactions/, state/, util/
│   ├── mediahub/        # Watch Library MediaHub
│   ├── settings/        # ConnectionManager, Settings, About
│   ├── storage/         # Storage volumes & sidebar devices
│   ├── streamer/        # Remote media playback
│   └── viewer/          # LibVLC video player, Code, Markdown, PDF, Image, Doc viewers
└── ui/
    ├── designsystem/    # GlassComponents, FileIconBadge
    └── theme/           # Color, Shape, Theme, Type
```

## Build & Test

- **Prerequisites**: JDK 17 or 21, Gradle wrapper included.
- **Debug APK**: `./gradlew assembleDebug`
- **Release APKs**: `./build.sh` (or `./build.sh --clean --install`)
- **Unit Tests**: `./gradlew testDebugUnitTest`
