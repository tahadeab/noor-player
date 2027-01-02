# Noor Player — Android Media Player 🎬

> **In 30 seconds:** an offline-first Android media player (Kotlin · Jetpack Compose · Media3/ExoPlayer · Room) with gesture controls, Picture-in-Picture, a full music player, subtitles, a private vault, an equalizer and automatic in-app updates.
> **Download:** [latest release APK](https://github.com/tahadeab/noor-player/releases/latest)

[![Release](https://img.shields.io/github/v/release/tahadeab/noor-player?style=flat&logo=github)](https://github.com/tahadeab/noor-player/releases/latest)

[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?style=flat&logo=android&logoColor=white)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![CI](https://github.com/tahadeab/noor-player/actions/workflows/android-ci.yml/badge.svg)](https://github.com/tahadeab/noor-player/actions/workflows/android-ci.yml)
[![Release APK](https://github.com/tahadeab/noor-player/actions/workflows/release-apk.yml/badge.svg)](https://github.com/tahadeab/noor-player/actions/workflows/release-apk.yml)

A feature-rich offline-first **Android media player** built with **Kotlin**, **Jetpack Compose**, **Media3 (ExoPlayer)** and **Room**.

It plays local videos and audio, supports network streams, subtitles, gesture controls, a private vault and an audio equalizer — all in a clean Material 3 interface with three themes and full Arabic/English localization.

---

## What's new in v3.0.0
- **Home media widget**: resizable 4x1 / 4x2 widget with artwork, title, artist and working Prev / Play-Pause / Next controls.
- **Android Auto / MediaLibraryService**: browsable on-device library tree (Recent, Tracks, Playlists, Albums, Artists) and search for car, Wear and MediaBrowser clients.
- **Offline audio to SRT**: real MediaExtractor/MediaCodec PCM extraction (16 kHz mono) and SRT/VTT writer to `Documents/NoorTranscripts`; on-device AI model manager in Settings (local import, size, SHA-256, delete). No model is bundled or downloaded; speech recognition is honestly unavailable in this build.
- **Crossfade** (Off / 2-12 s, gapless when Off), **Pomodoro focus timer** (25/5, 50/10, optional auto-pause) and an **audio tag editor** (Title/Artist/Album, Room + MediaStore sync).

## ✨ Features

### Playback
- 🎞️ Real **Media3 ExoPlayer** video engine with hardware/software decoder badge (HW+ / HW / SW)
- 📱 **Picture-in-Picture** (manual button + automatic entry when leaving the app during playback)
- 🎵 Dedicated **Noor Music** player: track list, mini player and full-screen Now Playing with shuffle, repeat and seek
- 🔁 **Background playback** via a Media3 `MediaSessionService` with a system media notification (play/pause/seek, lockscreen and headset controls)
- 📺 **DLNA / UPnP casting**: discover TVs, speakers and media servers on your Wi-Fi, browse server folders and cast directly to a renderer
- ⚡ Playback speed control (0.25×–2×)
- 🌐 Network streaming via a URL dialog (`NetworkStreamDialog`)
- 💬 Multi-audio and subtitle selector, subtitle delay and local `.srt` loading
- ✂️ File info dialog with real file properties
- ⏯️ Resume from last position (persisted to Room every 2 seconds and on exit)

### Library & localization
- Real on-device media scanning through MediaStore (videos and music), with runtime media permission prompt and rescan
- Full Arabic (RTL) and English UI with an in-app language switcher (System / English / العربية)

### Gesture controls
- Swipe left for brightness, swipe right for volume (0–200% with loudness boost), horizontal swipe to seek, double-tap to skip ±10 s — all with a live **Gesture HUD**

### Library & organization
- 📂 Folder grid with per-folder counts and sizes, plus detailed folder view
- 🎬 **All Videos** screen with All / Favorites / Continue watching filters
- 🔎 Instant search and sorting (newest, name, largest file, longest duration)
- 🔐 **Private vault** with PIN, hidden media and one-tap lock
- 💜 Favorites, move to vault, file info and delete actions from the overflow menu
- 🌐 Network streams list that keeps only the links you add

### UI / UX
- 🎨 Three calm themes: Dark, AMOLED Black and Light
- ⌨️ Material 3 typography scale and 10-foot-friendly player overlay
- 🧭 Glass-style player controls with auto-hide, screen lock and aspect-ratio cycling
- 💾 Theme, decoder and equalizer preset are **persisted** across launches

### Updates
- 🔄 **Automatic in-app updates** from GitHub Releases (checked once every 12 hours, and manually via **Settings → Updates**)
- ✅ Downloaded APKs are verified against the release's SHA-256 checksum before the system installer opens

### Persistence
- 🗄️ **Room** database for media items, vault entries, playback progress and app settings
- 🧩 MVVM architecture with `MXPlayerViewModel`, repository layer and coroutines/Flow

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3, Material Icons Extended |
| Media | AndroidX Media3 (ExoPlayer, Session, UI, Common) |
| Local DB | Room (KSP) |
| Images | Coil Compose |
| Networking | OkHttp (update manager) |
| Build | Gradle Kotlin DSL, Version Catalog (`gradle/libs.versions.toml`) |
| Testing | JUnit · Robolectric · Roborazzi · Compose UI Test |

---

## 📁 Project Structure

```
app/src/main/java/com/example/
├── MainActivity.kt
├── data/
│   ├── cast/          # SSDP discovery, DLNA ContentDirectory/AVTransport client
│   ├── db/            # Room database, DAO and entities
│   ├── model/         # MediaModels
│   ├── repository/    # MediaRepository
│   └── update/        # UpdateManager, VersionUtils
├── playback/          # PlaybackService (MediaSessionService + shared ExoPlayer)
└── ui/
    ├── components/    # Player overlay, HUD, sheets, dialogs, cast sheet
    ├── screens/       # Video, audio, folders, streams, vault, settings
    ├── theme/         # Material 3 colors, themes and typography
    └── viewmodel/     # MXPlayerViewModel
```

---

## 🚀 Getting Started

### Prerequisites
- Android Studio (latest stable)
- JDK 17+
- Android SDK **compileSdk 36**, **minSdk 24**

### Build & run

```bash
git clone https://github.com/tahadeab/noor-player.git
cd noor-player
./gradlew assembleDebug
```

Or open the project in Android Studio and press **Run**.

### Release build (maintainer)

Push a tag, and the release workflow stamps `versionName` from the tag, builds and signs the APK, and publishes it with a `.sha256` checksum:

```bash
git tag v1.3.0
git push origin v1.3.0
```

---

## 🔐 Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | Network streaming and update checks |
| `READ_MEDIA_VIDEO` / `READ_MEDIA_AUDIO` | Access local media (Android 13+) |
| `READ_EXTERNAL_STORAGE` (≤ API 32) | Access local media on older versions |
| `REQUEST_INSTALL_PACKAGES` | Install downloaded in-app updates |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Background media playback service |
| `POST_NOTIFICATIONS` | Show the media playback notification (Android 13+) |

---

## 📄 License

This project is licensed under the **MIT License** — see [LICENSE](LICENSE).

**Author:** Taha Dhiab · [github.com/tahadeab-ai](https://github.com/tahadeab-ai)
