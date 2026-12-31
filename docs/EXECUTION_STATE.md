# Execution State

Last updated: 2026-12-31

## Release baseline
- Latest published release: **v2.1.0** (`versionCode` 12, tag `v2.1.0`) — full visual redesign "Warm light on ink"; Release run `52953154931` success (signed APK 18,656,469 bytes + `.sha256`).
- Previous release: **v2.0.0** (`versionCode` 11, tag `v2.0.0`), signed release APK 18,664,309 bytes + `.sha256` published by Release run `52944960710`.
- Earlier releases: v1.9.0 (21,653,285 bytes), v1.8.0 (21,612,019 bytes), v1.6.0 (21,549,623 bytes), v1.5.0 (21,026,339 bytes).
- applicationId and namespace both `com.tahadeab.noorplayer`; Room DB version 3 (`mx_player_db`).

## Milestones

| Milestone | Version | State |
|---|---|---|
| M1 Critical fixes | v1.5.0 | Implemented, Android CI green on `05ed761` (run `52749593051`, full unit tests + debug APK); tagged v1.5.0 |
| M2 Architecture + design system | v1.6.0 | Implemented and Android CI green on `8034d71` (run `52752247811`); tagged v1.6.0 |
| M3 Video engine + diagnostics | v1.7.0 | Implemented in working tree and Android CI green (run `52754560937`); folded into v1.8.0 release |
| M4 Arabic subtitles, dual subs, transcript, music | v1.8.0 | Implemented and Android CI green (run `52754560937`, 24 unit tests); tagged v1.8.0 |
| M5 Network/privacy/vault/file management/backup | v1.9.0 | Implemented and Android CI green on `57f4a64` (run `52942812627`); tagged v1.9.0 |
| M6 Study Mode, AI runtime/model management, performance, release readiness | v2.0.0 | Implemented and Android CI green on `04b4092` (run `52944423668`); tagged v2.0.0; Release APK run `52944960710` success (APK 18,664,309 bytes + `.sha256`) |
| M7 Full visual redesign (all screens, components, icon, colours) | v2.1.0 | Implemented; Android CI green on `79b5cb3` (run `52950467269`); vault/streams follow-up + docs/version on `0c3dd4f` (CI run `52952605807` green); tagged v2.1.0; Release run `52953154931` success |
| Phase 1 Architecture refactor, performance & APK cleanup | v2.1.0+ | Implemented on `085cefc`, follow-up fixes through `b783589`; Android CI green on `b783589` (run `52962567655`, assembleDebug + full testDebugUnitTest including new AppContainer/CacheManager tests) |

## M1 delivered and CI-verified (commit `05ed761`, CI run `52749593051`)
- Encrypted vault: chunked AES-256-GCM via Android Keystore (`VaultStore`/`VaultCrypto`), salted PBKDF2-HMAC-SHA256 PIN with 5-attempt lockout (`VaultAuth`/`VaultRepository`), no default PIN, legacy plaintext PIN migrated then cleared, legacy hidden items kept as explicit migration list, encrypted import verified (size + SHA-256) before commit, read-only non-exported `VaultContentProvider` streams decrypted bytes (no plaintext temp files), export to app external files dir, `FLAG_SECURE` + lock on `ON_STOP`.
- Room v2 with tested `MIGRATION_1_2` (new `vault_entries` table + settings columns; DB filename unchanged).
- Decoder: custom Media3 `MediaCodecSelector` for HW/HW+/SW, player rebuild preserving item/position/speed via `MediaSession.setPlayer`; real analytics-based decoder diagnostics surfaced in info dialog.
- Tracks: real track discovery from `onTracksChanged`, `TrackSelectionOverride` selection for embedded audio/text tracks, embedded cue rendering, external subtitle file parsed off main thread.
- Subtitles: encoding-aware parser (UTF-8/UTF-16/Windows-1256) for SRT/VTT/ASS/SSA.
- Deletion: `MediaStore.createDeleteRequest` on API 30+ with ActivityResult confirmation; DB record removed only after confirmed success; cancel keeps everything.
- Streaming: HLS/DASH/RTSP/RTMP Media3 modules and MIME hints for `.m3u8`, `.mpd`, `rtsp://`, `rtmp://`.
- Updates: mandatory SHA-256 file, package name, newer versionCode/versionName, non-debuggable, signing-certificate match enforced before installer.
- CI: full unit test suite without allowlist/retry; release workflow refuses to publish without signing secrets and verifies signature/package id.

## M2 delivered (commit `8034d71`, CI run `52752247811`)
- Namespace/package renamed to `com.tahadeab.noorplayer`; applicationId and `mx_player_db` unchanged.
- Noor Design System (`ui/theme/Color.kt`, `Type.kt`, `Theme.kt`), bundled IBM Plex Sans Arabic fonts (OFL text in `docs/fonts/`), `Noor*` components in `ui/components/NoorComponents.kt`.
- 4-tab navigation (Home / Videos / Music / Library) with `NoorBottomBar` and `NoorNavigationRail` (wide layout ≥ 840 dp, two-pane shell).
- `NoorHomeScreen` from real data with customizable persisted sections; `NoorLibraryScreen` (Folders/Streams/Favorites/Vault).
- Settings search, accent presets, System/Dynamic themes.
- Timeline previews for seek scrubbing (`TimelinePreviewCache`) with unit test for bucket quantisation.
- Robolectric offline runtime resolved through Gradle (CI stable, no test-time downloads).

## M3/M4 delivered (commit `d013210`, CI run `52754560937`)
- Playback stats panel in the player menu bound to real `PlaybackDiagnostics` (decoder name, hw/sw, format, resolution, fps, bitrate, dropped frames).
- Long-press 2x temporary speed boost with badge, haptic and restore-on-release.
- Dual subtitles: secondary subtitle selection chips in the tracks sheet, stacked rendering in `SubtitleViewOverlay`.
- Transcript sheet (`TranscriptSheet.kt`) with seek-on-tap and on-device SRT/VTT export to `Documents/NoorTranscripts` (no upload).
- LRC parser (`playback/lyrics/LrcParser.kt`) + unit tests; synced lyrics panel in `AudioPlayerScreen`.
- Music playlist CRUD + add/remove/play wired through DAO, repository, view model and `PlaylistsDialog.kt`; fixed mojibake separators in the music screen.
- 24 unit tests green via CI, ROBOLECTRIC offline runtime.

## M5 delivered (commit `57f4a64`, CI run `52942812627`)
- `res/xml/network_security_config.xml`: HTTPS-only base config with cleartext limited to localhost/127.0.0.1/10.0.2.2/`*.local`.
- `backup_rules.xml` and `data_extraction_rules.xml`: database/sharedpref/files excluded from cloud backup and device transfer.
- Optional biometric unlock gate for vault (`BiometricPrompt`, `BIOMETRIC_WEAK`, off by default; toggle in vault dialog; `MainActivity` now extends `FragmentActivity`). PIN remains required when biometrics unavailable/disabled.
- `data/backup/BackupCodec.kt`: versioned JSON export of non-secret settings/streams/playlists/favorites; `MediaRepository.exportBackupJson/importBackupJson` merge semantics; Settings Backup & restore section wired via SAF (CreateDocument/OpenDocument). Vault PIN fields explicitly excluded and preserved on import.
- `data/local/StreamPlaylistParser.kt` + M3U import in the stream dialog.
- Cache clear action in Settings.
- Unit tests: `StreamPlaylistParserTest` (3), `BackupCodecTest` (2 Robolectric).

## M6 delivered (commit `bfa222c`, CI run `52943591245`)
- Room v3: `study_notes` table via `MIGRATION_2_3`, tested (`migration2To3CreatesStudyNotesTableWithoutDataLoss`).
- `StudyNotesSheet` opened from player menu: add timestamped note at current position, jump to timestamp, delete note, export Markdown to `Documents/NoorStudyNotes` (local, no upload).
- `study/StudyNotesExporter.kt` pure Markdown/timestamp formatter with 3 unit tests.
- `ai/AiRuntime.kt`: `OnDeviceAiRuntime`, `UnavailableAiRuntime`, `AiModelManager` + 3 unit tests; AI honestly disabled, no model bundled/downloaded. Removed unused Firebase AI/AppCheck dependencies and BOM.
- Release docs refreshed for v2.0.0.

## Phase 1 delivered (commits `085cefc`..`b783589`, CI run `52962567655` green)
- Removed unused `retrofit`, `converter-moshi`, `moshi-kotlin`, `moshi-kotlin-codegen`, `logging-interceptor` and Moshi KSP; added `coil-video` 2.7.0 (OkHttp kept for updates/DLNA).
- Release R8 enabled (`isMinifyEnabled`, `isShrinkResources`) with keep rules for Room, Media3/PlaybackService, biometric, backup JSON models, VaultContentProvider, coroutines, Coil, OkHttp and BuildConfig.
- `NoorApplication : Application(), ImageLoaderFactory` owns `AppContainer` and configures Coil (`VideoFrameDecoder` + `AudioArtworkFetcher`, 18% heap memory cache, 50 MB disk cache at `cacheDir/image_cache`).
- `NoorThumbnail` now uses Coil `SubcomposeAsyncImage` with Size downsampling, crossfade and tonal icon fallback; embedded audio art uses `MediaMetadataRetriever.embeddedPicture` + `inSampleSize` on `Dispatchers.IO.limitedParallelism(4)`.
- Cache clear now clears Coil memory cache, Coil disk cache and the legacy `ThumbnailCache` via `CacheManager` exposed by `AppContainer`/`SettingsViewModel`.
- All 54 `collectAsState()` calls replaced with `collectAsStateWithLifecycle()`; all lazy list item providers audited with stable keys + `contentType`.
- `MXPlayerViewModel` (1108 LOC) split into `LibraryViewModel`, `PlayerViewModel`, `VaultViewModel`, `SettingsViewModel`; `AppContainer` + `AppViewModelFactory` provide manual DI.
- Navigation extracted to `ui/navigation/NoorNavGraph.kt` using `NavHost` routes (home, videos, music, library, folder, streams, vault, settings, player); `MainActivity.kt` reduced from 971 to ~96 LOC.
- New tests: `AppContainerTest` (singletons + factory wiring) and `CacheManagerTest` (cache layers, failure isolation, directory cleanup). All 14 pre-existing test suites remain unmodified.

## Blocked / pending manual verification
- No local JDK/Android SDK/emulator: all compile/test verification is via GitHub Actions only.
- Physical device tests pending: Samsung SM-N970U (API 31) and Galaxy Tab S8 — hardware/software decoder switching, HDR, Keystore vault streaming, biometrics (not yet implemented), DLNA cast, PIP, background playback.
- Open Dependabot PRs #10/#11 in `noor-player` not yet reviewed.
- `tahadeab/noor-player-signing` must remain private and untouched.
- Social preview images uploaded manually (outside repo).

## Next
1. Fix any CI failures for M1, then tag/release v1.5.0.
2. M2: rename namespace safely (`com.tahadeab.noorplayer`, keep applicationId + DB name), Noor design system and components, 4 primary destinations, Home sections, settings search, tablet layout.
3. Continue M3–M6 with checkpoint commits and state updates.
