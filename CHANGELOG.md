# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [v3.0.0] - 2027-01-02

### Home media widget & Android Auto
- Resizable 4×1 / 4×2 home-screen media widget (`NoorMediaWidgetProvider`) with artwork (or launcher fallback), title, artist and Prev/Play-Pause/Next buttons wired to real Media3 `MediaButtonReceiver` key events; pushed from `PlaybackService` on metadata and play-state changes.
- `PlaybackService` upgraded from `MediaSessionService` to `MediaLibraryService` with a browsable library tree (`Root → Recent / Tracks / Playlists / Albums / Artists`, search and paging) backed by Room; manifest declares the Media3/MediaBrowser service intents and the Android Auto `com.google.android.gms.car.application` metadata.

### Offline audio → SRT & model manager
- Real PCM extraction stage (`ai/AudioPcmExtractor.kt`): MediaExtractor + MediaCodec decode to 16 kHz mono 16-bit PCM off the main thread with progress and cancellation; pure downmix/resample helper unit-tested.
- `ai/SrtGenerator.kt` formats SRT/VTT and writes to `Documents/NoorTranscripts`; `TranscriptionPipeline` auto-loads the generated file as an external subtitle. No speech runtime is bundled in this build, so transcription fails honestly with an explicit message instead of fabricating text.
- Settings "On-device AI models" section: SAF import, list with size and full SHA-256, delete; nothing auto-downloads and no model weights are bundled.

### Audio & Study upgrades
- Crossfade setting (Off / 2 / 4 / 6 / 8 / 12 s) persisted in `noor_playback_prefs`, applied as real fade-out/fade-in gain at audio track transitions; Off keeps gapless playback.
- Study Mode Pomodoro focus timer (25/5 and 50/10) with start/pause/reset, completed-session counter and optional auto-pause of playback when focus ends.
- Audio tag editor dialog from the track ⋮ menu edits local Title/Artist/Album, updates Room and best-effort syncs MediaStore (with system write confirmation on Android 11+).
- Room v4 non-destructive migration adds `artist` and `album` columns to `media_items`; scanner reads MediaStore artist/album; migration covered by `DatabaseMigrationTest`.

### Release
- Version bumped to `3.0.0` (`versionCode` 13); ProGuard keeps widget, MediaLibraryService, AI/Study classes; new EN/AR strings in parity; docs refreshed. No dependency weight added and no bundled model weights.

## [v2.1.0] - 2026-12-31

### Full visual redesign — "Warm light on ink"
- New colour system: deep ink base and warm amber primary (`#E8A94B`) with mint secondary (`#7FD4C1`), warm neutral surfaces and typography; light, dark, AMOLED, system and dynamic schemes updated; Amber is the default accent (Violet/Cyan/Emerald/Rose/Sky remain selectable).
- New launcher icon: ink background with amber rounded "N" monogram and light spark, adaptive vectors plus regenerated legacy `mipmap-*/ic_launcher*.webp` icons.
- New `NoorShapes` token set and restyled shared components: top bar (brand tile, large title, circular tonal actions, capsule search, rounded dropdown), floating bottom bar/navigation rail with pill indicator, section headers, chips, empty states, search field, media cards, badges and play button.
- Real local thumbnails (`NoorThumbnail`): video frames via `MediaMetadataRetriever`/`loadThumbnail` and embedded audio artwork, loaded off the main thread with an in-memory LRU cache and gradient+icon fallback; used across Home, Videos, Library and Music.
- Redesigned Home (hero continue-watching card, poster cards, listening rows, quick actions with section customisation), All Videos (filter chips, thumbnail rows with badges/progress/menu), Library hub, Local Folders grid, Online Streams, Private Vault, Music (rows with artwork, floating mini player, full Now Playing with gradient backdrop, lyrics panel), Settings (theme swatches, accents, grouped cards) and restyled player overlay/menus/sheets.
- No functional regressions: existing screen signatures, test tags, Room schema, preferences, favourites, playlists and playback positions preserved. EN/AR string parity kept.
- Android CI green with the full unit test suite.

## [v2.0.0] - 2026-12-31

### Study Mode (M6)
- Room v3 with non-destructive `MIGRATION_2_3` creating `study_notes` (tested in `DatabaseMigrationTest.migration2To3CreatesStudyNotesTableWithoutDataLoss`).
- In-player Study notes sheet: save timestamped notes/bookmarks at the current playback position, tap a note to seek, delete notes, and export all notes for the media as Markdown to the app documents folder.
- Pure Markdown exporter (`study/StudyNotesExporter.kt`) with unit tests.

### Optional on-device AI
- Added `OnDeviceAiRuntime` contract, capability enum, `UnavailableAiRuntime` (honest disabled default) and `AiModelManager` (validated local import, listing, SHA-256, safe delete) with unit tests.
- No AI runtime or model is bundled; no model is downloaded; AI features remain visibly disabled. Removed unused legacy Firebase AI/AppCheck dependencies and Firebase BOM from the app build.

### Release readiness
- Documentation set updated for v2.0.0 (`EXECUTION_STATE`, `AI_MODELS`, `PERFORMANCE`, `RELEASE_CHECKLIST`, `TEST_MATRIX`, `FEATURE_MATRIX`).
- Android CI green with the full unit test suite (no allowlist, no retries).

## [v1.9.0] - 2026-12-31

### Network, privacy & vault (M5)
- Scoped network security config: cleartext HTTP disabled by default, allowed only for loopback/emulator and local-network `*.local` hosts; public hosts require HTTPS.
- Cloud backup and device-transfer rules hardened: database, preferences and app files (vault metadata, PIN hashes, encrypted index) are excluded from Android auto backup; users move preferences explicitly via export.
- Optional biometric unlock gate for the vault (`androidx.biometric` `BiometricPrompt`), off by default, toggled inside the vault dialog on devices with enrolled biometrics; PIN remains the recovery path and encryption keys stay in Android Keystore.
- Backup & restore in Settings: export non-secret preferences, saved streams, favorites and playlists as human-readable JSON to a user-chosen file; import merges without deleting existing data. Vault PIN hashes/salts and vault contents are never included.
- M3U/M3U8 playlist import for streams (encoding-aware, `#EXTINF` titles, de-duplication, scheme allowlist).
- Clear cache action in Settings.

### CI
- Android CI green with unit tests including backup codec round-trip and M3U parser tests.

## [v1.8.0] - 2026-12-30

### Video engine, diagnostics & gestures (M3)
- In-player playback stats panel (decoder name, hardware/software, format and resolution, frame rate, bitrate, dropped frames) sourced from real Media3 analytics, toggled from the player menu.
- Long-press anywhere on the video while playing temporarily boosts speed to 2× and restores the previous speed on release, with a visible badge and haptic feedback.
- Timeline seek previews (from v1.6.0) wired into the player with bucket quantisation test coverage.

### Subtitles, transcript & music (M4)
- Dual subtitles: choose a second external subtitle track rendered under the primary one in the player.
- Transcript sheet for the active external subtitle: timestamped lines, tap a line to seek, export as SRT or WebVTT to the app documents folder (user-shareable, no automatic upload).
- LRC lyrics: encoding-aware LRC parser with timestamps, `[offset]`, `[ti]`/`[ar]` metadata and multiple timestamps per line; synced lyrics panel in the music player with active-line highlight, tap-to-seek and change-file action.
- Music playlists: create/delete playlists, add songs from the audio list, open a playlist, play from it and remove songs; persisted through Room (`playlists`/`playlist_items`).
- Added EN/AR strings for every new feature (full parity maintained).

## [v1.6.0] - 2026-12-30

### Design system & navigation (M2)
- Introduced the Noor Design System: violet/cyan calm palette, bundled IBM Plex Sans Arabic (SIL OFL 1.1, Arabic + Latin), Material 3 typography tuned for bilingual RTL/LTR, reusable `Noor*` components (section header, empty state, chip, search field, media card, switch row, icon button).
- Five appearance modes: System, Dark, AMOLED Black, Light, Dynamic color (Android 12+), plus six accent presets (Violet, Cyan, Emerald, Amber, Rose, Sky) stored locally.
- New four-destination navigation: Home, Videos, Music, Library, with a bottom bar on phones and a navigation rail on tablets/wide screens (≥ 840 dp).
- Home screen built from real library data: Continue watching, Recently added, Continue listening and Quick actions (streams, vault, rescan, cast, settings), with per-section visibility toggles persisted in app settings and reset to default.
- Library hub combining Folders, Streams, Favorites and the Vault entry point.
- Settings reorganised with search filtering, appearance/accent pickers, playback, audio/equalizer, library permissions, updates and about.
- Renamed Kotlin namespace/package from `com.example` to `com.tahadeab.noorplayer`; `applicationId` and Room database name `mx_player_db` unchanged, so upgrades keep data.

### Playback
- Seek bar scrubbing now shows an on-device timeline preview frame (MediaMetadataRetriever, IO dispatcher, in-memory 24-frame LRU, no disk writes) with the target timestamp; unsupported/live sources fall back to the time label.

### CI
- Robolectric SDK 34 runtime is resolved through Gradle and tests run in Robolectric offline mode, removing fragile test-time Maven downloads from CI.

## [v1.5.0] - 2026-12-30

### Security
- Replaced the hidden-flag vault with a real encrypted vault: chunked AES-256-GCM stored in app-private storage using an Android Keystore key; decrypted bytes are streamed to the in-app player through a non-exported read-only content provider with no plaintext temp files.
- Vault PIN is now 4-8 digits stored as salted PBKDF2-HMAC-SHA256; the old hardcoded default PIN was removed, legacy plaintext PINs are migrated to a salted hash and cleared, and 5 failed attempts trigger a 30 s lockout with exponential backoff.
- Vault screen blocks screenshots/recent previews (FLAG_SECURE) and locks when the app goes to the background.
- Importing into the vault verifies the encrypted copy (size + SHA-256) before committing; the original file is deleted only after explicit confirmation using MediaStore.createDeleteRequest on Android 11+ and only after the system confirms.
- Legacy hidden items are listed separately as "not encrypted" with explicit options to encrypt them into the vault or unhide them; nothing is silently moved or deleted.
- In-app updates now require the release `.sha256` file and verify SHA-256, package name, newer version, non-debuggable flag and signing certificate before launching the installer.

### Added
- Real decoder selection (HW / HW+ / SW) via a Media3 MediaCodecSelector, rebuilding the player while preserving media, position, speed and play state.
- Real decoder diagnostics in the file info dialog (active decoder name, hardware/software, format, resolution, fps, bitrate, dropped frames).
- Real audio and subtitle track discovery/selection via TrackSelectionOverride and embedded subtitle cue rendering.
- Encoding-aware offline subtitle parser for SRT, WebVTT, ASS/SSA (UTF-8/UTF-16/Windows-1256).
- HLS, DASH, RTSP and RTMP playback modules and MIME hints for `.m3u8`, `.mpd`, `rtsp://` and `rtmp://`.
- Room database v2 migration adding vault metadata and settings columns without losing existing data, with a migration test.
- Baseline project documentation in `AGENTS.md` and `docs/`.

### Changed
- Deletion uses the Android 11+ system confirmation flow; saved streams are removed without touching the remote source.
- CI runs the complete unit test suite (no allowlist/retry loop); release workflow refuses to publish without signing secrets and verifies signature and package id.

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
