# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [v1.4.0] - 2026-12-28

### Added
- Real on-device media library: MediaStore scanning of the device's videos and music with runtime storage permission prompt (Android 13+ granular video/audio permissions) and a rescan action.
- Full English and Arabic localization with RTL layout support and an in-app language selector (System default, English, العربية) applied instantly by recreating the activity.
- Saved network streams: every stream you open is stored and listed in the Streams tab, with validation and removal.

### Changed
- Complete visual overhaul: six neon themes collapsed into three calm neutral themes (Dark, AMOLED Black, Light) with a single soft accent, refreshed icons, calmer typography and consistent cards.
- New clean app icon matching the calm palette.
- Screen structure and navigation cleaned up: consistent top bar with search/sort/overflow, folder detail uses the shared video list, updated Settings layout with grouped cards.
- Equalizer sheet now controls the real audio session (enable/bypass, 5 bands and presets) and no longer shows simulated bass boost or 3D sliders.
- System Back now navigates inside the app (player -> vault -> search -> folder -> home tab) before exiting.
- File info dialog shows only real metadata from the stored item.

### Removed
- All built-in demo/sample media, sample network streams, banner image and the non-functional video trimmer dialog.
- Fake subtitle/audio track entries injected for local media.

## [v1.3.0] - 2026-12-27

### Added
- Foreground `PlaybackService` built on Media3 `MediaSessionService` with a single shared ExoPlayer: background audio/video playback, system media notification (play/pause/seek), lockscreen/headset keys and runtime notification permission request on Android 13+.
- DLNA / UPnP casting: SSDP discovery of renderers and media servers, ContentDirectory browsing and AVTransport playback in the new "Cast to TV (DLNA)" sheet.
- Robolectric unit tests for UPnP device description and DIDL-Lite parsing.

### Changed
- Video player, mini player and Now Playing screen are now driven by the shared `MediaController` (removed the old in-app `AudioPlaybackHost`), so playback state and volume boost stay consistent across screens and the notification.
- Audio keeps playing through the background service when switching tabs or leaving the app.

## [v1.2.0] - 2026-12-27

### Added
- Real Media3 ExoPlayer video engine with buffering indicator, playback error state, end-of-stream handling and audio-session loudness boost (up to 200%).
- Picture-in-Picture: manifest support, in-player PiP button and automatic PiP when leaving the app during video playback.
- Real audio playback engine (`AudioPlaybackHost`) for the Music tab, so music keeps playing while browsing other tabs and seeking works in both mini and full Now Playing views.
- Full-screen Now Playing with shuffle, repeat (off / all / one), previous/next and seek.
- All Videos screen: search-driven list, All / Favorites / Continue filters, progress bars, resolution badges and per-item menu (favorite, vault, trim, info, delete).
- Private Vault screen wired into navigation: unlock with PIN, view hidden media and lock again.
- Search mode, sort menu (newest, name, size, duration) and overflow actions in the top bar.
- Six complete Material 3 themes (including true AMOLED, Cyber Cyan, Sunset Gold and Light).
- Persisted player preferences: theme, decoder and equalizer preset are restored on launch.

### Changed
- Redesigned player overlay: glass panels, gradient play button, decoder/speed badges, auto-hide controls and lock mode.
- Redesigned folder grid, video cards, music list and settings screen with consistent cards, spacing and typography.
- Choosing the decoder now persists; back button saves playback position and closes only the video player (music continues in background).
- Removed leftover demo strings ("PIN: 1234" hints, "MX Classic Dark") and duplicate PiP/background buttons.
- Fixed screenshot and Robolectric tests to match the current app name and theme API.

## [v1.1.0] - 2026-12-27

### Added
- Automatic in-app update checker against GitHub Releases (once every 12 hours and on demand from Settings → Updates).
- In-app APK download with progress, SHA-256 checksum verification, install-permission flow and system installer launch.
- Release workflow now stamps `versionName` from the release tag and a monotonic `versionCode`, then publishes the signed APK and checksum.
- Unit tests for semantic version comparison (`VersionUtilsTest`).

## [v1.0.0] - 2026-12-24

### Added
- GitHub Actions CI workflow and grouped Dependabot configuration.
- Security policy, issue/PR templates, and README status badges.
- Offline-first Android media player built with Kotlin, Jetpack Compose, Media3 and Room, supporting local/network playback, subtitles, gestures, vault and equalizer.

### Security
- Enabled secret scanning, push protection, and private vulnerability reporting.
- Protected the default branch against deletion and force pushes.
