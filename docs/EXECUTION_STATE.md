# Execution State

Last updated: 2027-01-02

## v3.0.0 release candidate (Phase 5)
- Version `3.0.0` (`versionCode` 13); Room DB version 4 (`mx_player_db`) with tested non-destructive `MIGRATION_3_4` (adds `artist`/`album` to `media_items`). applicationId/namespace unchanged.
- Phase 5 features implemented: home media widget (`NoorMediaWidgetProvider`), `MediaLibraryService` + Android Auto metadata (`MediaTreeBuilder`), offline audio→PCM→SRT/VTT pipeline with honest unavailable speech runtime, Settings on-device AI model manager (SAF import/size/SHA-256/delete), crossfade setters Off/2–12 s, Study Mode Pomodoro timer, audio tag editor with MediaStore sync.
- New tests: `MediaTreeBuilderTest`, `SrtGeneratorTest`, `PomodoroTimerTest`, `CrossfadeTest`, `MediaTagSyncTest`, `NoorMediaWidgetProviderTest`, v3→v4 in `DatabaseMigrationTest`; existing suites unchanged.
- API compatibility: no STT Maven artifact added (keeps APK under 25 MB and R8-safe); recognition reports unavailable rather than fabricating output. Physical-device verification (widget host, Android Auto head unit, MediaStore confirmation dialog) still pending.
- EN/AR string parity verified: 533 keys in both `values/strings.xml` and `values-ar/strings.xml`, missing keys `[]`, no duplicates.
- CI (Android CI on `1f1685a`, run 53257859167): **green** — debug APK, 99 unit tests (0 failed, 0 skipped), releaseCheck R8 build and mapping all succeeded.
- CI artifact APK sizes: `app-debug.apk` 34,950,233 bytes (~33.33 MB), `app-releaseCheck.apk` 13,760,640 bytes (~13.12 MB) — well under the 25 MB release budget. No model weights bundled, no new dependencies.
- Release candidate ready for `v3.0.0` tag (`versionName 3.0.0`, `versionCode 13`); physical-device checks remain pending.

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
| Phase 2 UI/UX redesign, RTL/BiDi fixes, music & video player UI | v2.1.0+ | Implemented on `9da9842` + `566c34e`; Android CI green on `566c34e` (run `52967935349`, assembleDebug + full testDebugUnitTest including new `FormattersTest`) |
| Phase 3 DSP, Skip Silence, A-B Loop, Sleep Timer, FFmpeg support | v2.1.0+ | Implemented on `52cf003`; Android CI green (run `53092546317`, assembleDebug + full testDebugUnitTest including `TenBandEqualizerTest`, `AbLoopTest`, `FfmpegDecoderSupportTest`) |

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

## Phase 2 delivered (commits `9da9842`, `566c34e`)
- **RTL/BiDi/formatting**: new pure-Kotlin `util/Formatters.kt` + `FormattersTest.kt` (88 lines of tests covering LRI/PDI isolation, binary file sizes, quality labels `4K`/`2K`/`FHD`/`HD`/`SD`, dimensions, and Western-digit durations under `Locale.US` and `Locale("ar")`). Media timelines and transport clusters are wrapped in LTR `CompositionLocalProvider`; center transport uses `Icons.Rounded.Replay10` (left) / `Icons.Rounded.Forward10` (right); `LocalFoldersScreen` chevron moved to `Icons.AutoMirrored.Filled.KeyboardArrowRight`; technical metadata (sizes, dimensions, durations, stats) is LRI/PDI-isolated and uses Western digits. Compact quality labels in video lists/meta (`Folder · 764.9 MB · FHD`) with exact `quality · W×H` in `VideoInfoDialog`. Ellipsis/maxLines fixes in `NoorHomeScreen`, `AudioPlayerScreen`, `VideoPlayerOverlay`.
- **Navigation chrome**: `MXTopBar`/`MXBottomNav` renamed to `NoorTopBar`/`NoorBottomBar`; Back arrow shown only on nested routes (`FolderDetail`, `Settings`, `Vault`, `Streams`); top bar decluttered (Search, Settings, overflow with Vault/Cast/Streams/Equalizer/Sort); Settings hides Search/Settings/Vault actions; bottom bar hidden on `Settings`/`Vault`/`Streams`/`FolderDetail`/`Player`; Settings update card unified on `SettingsViewModel.updateManager` state; theme selector balanced (System full-width + Dark/AMOLED, Light/Dynamic 2-column grid); Arabic decoder string fixed to `عتادي+ (موصى به)`; gold resolution badge removed from video thumbnails; duplicate gold count badge removed from folder cards; Home hero scrim runs full-height top/bottom with ellipsized metadata.
- **Music**: `AudioPlayerScreen` restructured with `Tracks | Artists | Albums | Folders | Playlists` tabs (track-count label removed); track rows with rounded art, title, `Artist · Album` fallback, LTR duration and `⋮` menu (Play next, Add to playlist, Toggle favorite, Track info); new `NoorMiniPlayerBar` floats above the bottom bar across Home/Videos/Music/Library/FolderDetail with LTR progress line, Play/Pause, Next and tap-to-expand; new `NowPlayingScreen` overlay with artwork-tinted gradient, large rounded cover, LTR seek bar, shuffle/repeat/prev/play-pause/next, quick pills for Equalizer, synced LRC lyrics, Up Next queue and Favorite, plus queue panel; `PlayerViewModel` gained `queue`, `playNext`, `playQueued`, `skipNext`, `clearQueue`, `backgroundAudioPlay`/`toggleBackgroundAudioPlay` and auto-advance to the queue on `STATE_ENDED`.
- **Video overlay**: replaced boxed bottom panels with translucent vertical gradient scrims; top bar (Back, ellipsized title `weight(1f)`, decoder badge, CC, Equalizer, Study Notes shortcut, overflow); LTR center transport with 3.5 s auto-hide while playing; LTR seek bar with thumbnail preview bubble and compact quick controls (Lock, Speed pill `1.0x`, Aspect/Fit pill, Rotate, Background audio toggle, PiP) with ≥48 dp touch targets; wired rotate and background-audio toggle into `VideoPlayerActivityScreen`.
- **Strings**: new EN/AR keys added in lockstep (`music_tab_*`, `music_unknown_*`, `music_play_next`, `music_toggle_favorite`, `music_track_info`, `music_queue*`, `music_manage_playlists`, `player_rotate`, `player_background_audio`); parity check reports `missing keys: []`; existing test tags preserved.
- Preserved non-negotiables: `applicationId`/namespace `com.tahadeab.noorplayer`, Room DB filename `mx_player_db`, existing test suites, Vault, Media3 service, Dual Subtitles, Transcript, Study Notes, Equalizer, DLNA, Backup/Restore, GitHub Updater.
- Verification: GitHub Actions Android CI run `52967935349` on `566c34e` = success (`assembleDebug` + full `testDebugUnitTest`, zero regressions).

## Phase 3 delivered (commit `52cf003`, CI run `53092546317` green)
- **10-band DSP equalizer**: new pure-Kotlin `playback/dsp/TenBandEqualizer.kt` (`Biquad` RBJ peaking-EQ coefficients + `TenBandEqualizerProcessor : BaseAudioProcessor`) with ISO bands 31/62/125/250/500/1k/2k/4k/8k/16k Hz, ±12 dB gain, 16-bit PCM mono/stereo with passthrough/fallback for unsupported formats, lock-free gain snapshots. Installed once via a custom `DefaultRenderersFactory.buildAudioSink` (`DefaultAudioSink.Builder.setAudioProcessors`); `SET_EQ` session command now pushes 10 floats and never rebuilds the player. `EqualizerSheet` upgraded to 10 bands/presets with updated curve graph and band labels. Unit tests in `TenBandEqualizerTest` (coefficients, boost/cut response, bypass, clamping, unsupported encoding).
- **Skip Silence**: `SET_SKIP_SILENCE` custom session command → `PlaybackService.setSkipSilence` calls `ExoPlayer.setSkipSilenceEnabled`; persisted in `noor_playback_prefs` SharedPreferences (no Room schema change); toggle in video overlay overflow and Now Playing quick pills.
- **A-B Loop**: pure state machine `playback/AbLoop.kt` (`AbLoopState`, `AbLoopLogic` OFF → A_SET → ACTIVE → OFF, minimum 500 ms segment, `jumpTarget`); `PlayerViewModel` tracks state and enforces the loop via a 50 ms position poll; cycle control in video overlay overflow and Now Playing pills. Unit tests in `AbLoopTest`.
- **Sleep Timer**: `PlayerViewModel` countdown (`sleepTimerRemainingMs`), end-of-track mode intercepted in `onPlaybackStateChanged(STATE_ENDED)`, 5/10/15/30/45/60 min options; new `ui/components/SleepTimerSheet.kt` (test tags `sleep_timer_option_*`) wired in `NoorNavGraph`, accessible from Now Playing and video overlay overflow.
- **FFmpeg decoder**: `DecoderType.FFMPEG` + `playback/decoder/FfmpegDecoderSupport.kt` reflectively detects an optionally bundled `androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer`; `PlaybackService` enables `EXTENSION_RENDERER_MODE_PREFER` and SW MediaCodec filtering for FFMPEG mode; Settings shows the FFmpeg option disabled with an honest "not bundled; falls back to software MediaCodec" description when the extension is absent (no GPL/LGPL native binaries added). Unit tests in `FfmpegDecoderSupportTest`.
- **Strings**: 20 new EN/AR keys added in lockstep (`decoder_ffmpeg_*`, `player_skip_silence*`, `player_ab_loop`, `ab_loop_*`, `sleep_timer*`); parity check reports `missing keys: []`. All existing test tags and Phase 1/2 features preserved; `applicationId`/namespace and `mx_player_db` unchanged, no Room migration required.
- Verification: GitHub Actions Android CI run `53092546317` on `52cf003` = success (`assembleDebug` + full `testDebugUnitTest`, zero regressions).

## Phase 4 delivered
- **Real prebuilt FFmpeg decoder**: Media3 upgraded to 1.5.0 and `org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1` bundled; `PlaybackService` maps FFMPEG -> `EXTENSION_RENDERER_MODE_PREFER`, HW+ -> `EXTENSION_RENDERER_MODE_ON`; `FfmpegDecoderSupportTest` now asserts `isAvailable()` is true; ProGuard keep rules added for the FFmpeg extension, smbj, mbassy, slf4j and BouncyCastle.
- **Pro video tools**: pinch-to-zoom + pan (1.0-4.0x with clamped pan, single-finger pan while zoomed, zoom reset pill and menu item) in `VideoPlayerActivityScreen`/`VideoPlayerOverlay`; frame capture (PixelCopy API 26+ with MediaMetadataRetriever fallback, PNG via MediaStore into `Pictures/NoorPlayer`, toast feedback); audio delay +/-5000 ms in 50 ms steps via `AudioDelayProcessor` in the Media3 audio sink and tracks sheet controls; Auto Frame Rate Matching toggle in Settings (default on, persisted in `noor_playback_prefs`, `ExoPlayer.setVideoChangeFrameRateStrategy`).
- **Pro audio tools**: preamp +/-12 dB plus tanh soft-clip limiter in `TenBandEqualizer`/`TenBandEqualizerProcessor` and `EqualizerSheet`; `BassBoost` and `Virtualizer` AudioEffects attached to the player audio session with sheet sliders; pitch 0.5-2.0x via `PlaybackParameters(speed, pitch)` custom session command and speed sheet slider; queue move up/down, remove item and save queue as named Room playlist in Now Playing.
- **LAN/NAS streaming**: `data/network/*` with `WebDavClient` (OkHttp PROPFIND + XXE-hardened parser), `SmbClient` (smbj 0.14.0), seekable `SmbDataSource` + `NoorDataSourceFactory` wired into `PlaybackService`, Keystore-encrypted server bookmarks (`NetworkServerStore`, excluded from JSON backups), and a LAN/NAS section in Streams to add/edit/delete servers and browse WebDAV/SMB folders with playback.
- **CI R8 verification**: `releaseCheck` build type in `app/build.gradle.kts` and an `assembleReleaseCheck` step in Android CI uploading mapping and APK artifacts.
- **Strings**: all new EN/AR keys added in lockstep; parity check `missing keys: []`; no Room schema change and no existing test tags changed.
- **Tests**: `AudioDelayProcessorTest`, `WebDavClientTest`, extended `TenBandEqualizerTest` and `BackupCodecTest`.
- **Docs**: `SUPPORTED_FORMATS.md`, `FEATURE_MATRIX.md`, `ARCHITECTURE.md`, `EXECUTION_STATE.md` updated.

## Blocked / pending manual verification
- No local JDK/Android SDK/emulator: all compile/test verification is via GitHub Actions only.
- Physical device tests pending: Samsung SM-N970U (API 31) and Galaxy Tab S8 — hardware/software decoder switching, HDR, Keystore vault streaming, biometrics (not yet implemented), DLNA cast, PIP, background playback.
- Open Dependabot PRs #10/#11 in `noor-player` not yet reviewed.
- `tahadeab/noor-player-signing` must remain private and untouched.
- Social preview images uploaded manually (outside repo).

## Next
1. Physical-device verification pass on Samsung SM-N970U (API 31) and Galaxy Tab S8 (10-band EQ audio output, skip silence, A-B loop tightness, sleep timer, RTL Arabic layouts, player controls, PiP, background audio).
2. Phase 5: on-device AI Whisper/transcripts runtime, Android Auto/TV surfaces, home screen widget.
3. Review open Dependabot PRs #10/#11 and prepare the next signed release.
