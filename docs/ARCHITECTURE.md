# Architecture

## Overview
Noor Player is a single-activity Android app (Kotlin, Jetpack Compose, Material 3, Media3 1.5.0, Room 2.7.0) with an offline-first data layer and an on-device-only privacy model.

```
NoorApplication (Application, ImageLoaderFactory, owns AppContainer)
 ├─ AppContainer (manual DI: AppDatabase, MediaRepository, VaultRepository,
 │                 UpdateManager, AiModelManager, VaultSession, CacheManager)
 ├─ Coil ImageLoader (VideoFrameDecoder + AudioArtworkFetcher, 18% heap memory cache,
 │                    50 MB disk cache at cacheDir/image_cache)
 └─ MainActivity (FragmentActivity, Compose host, PiP, permissions, theme)
     └─ ui/navigation/NoorNavGraph.kt (NavHost routes + dialogs/sheets)
         ├─ LibraryViewModel (scan, videos/audio/folders/playlists, safe deletion)
         ├─ PlayerViewModel (MediaController, tracks, subtitles, EQ, diagnostics, notes)
         ├─ VaultViewModel (PIN/biometric, vault entries, import/export/delete)
         ├─ SettingsViewModel (theme/accent/language, backup/restore, updates, cache)
         │   ├─ MediaRepository ── Room AppDatabase ("mx_player_db", v3) ── MediaStoreScanner
         │   ├─ VaultRepository ── VaultStore / VaultCrypto / VaultAuth ── Keystore
         │   └─ UpdateManager ── GitHub Releases API + APK verification
         ├─ PlaybackService (MediaSessionService, owns single ExoPlayer)
         │   ├─ ModeCodecSelector (HW / HW+ / SW)
         │   ├─ AnalyticsListener → PlaybackDiagnostics StateFlow
         │   └─ LoudnessEnhancer + TenBandEqualizerProcessor (10-band DSP in audio sink)
         ├─ VaultContentProvider (non-exported, read-only decrypted stream)
         └─ SubtitleParser (SRT/VTT/ASS/SSA + encoding detection)
```

## Phase 1 architecture (implemented)
- **Manual DI**: `AppContainer` is created once in `NoorApplication.onCreate`; `AppViewModelFactory` wires the four focused ViewModels (`LibraryViewModel`, `PlayerViewModel`, `VaultViewModel`, `SettingsViewModel`) to the shared repositories/update manager/vault session. The former monolithic `MXPlayerViewModel` is removed.
- **Navigation**: `ui/navigation/NoorNavGraph.kt` owns the `androidx.navigation.compose.NavHost` with routes `home`, `videos`, `music`, `library?section={section}`, `folder/{folder}`, `streams`, `vault`, `settings`, `player`. State is collected with `collectAsStateWithLifecycle()` everywhere; back handling, `FLAG_SECURE` for the unlocked vault, vault auto-lock on `ON_STOP`, media rescan on `ON_RESUME`, auto-PiP and permission callbacks remain in the nav shell.
- **Thumbnails**: `NoorThumbnail` uses Coil `SubcomposeAsyncImage` with size downsampling and tonal icon fallback. Video frames come from `VideoFrameDecoder`; embedded audio art is read by `AudioArtworkFetcher` (`MediaMetadataRetriever.embeddedPicture`, `inSampleSize`, `Dispatchers.IO.limitedParallelism(4)`). "Clear Cache" clears Coil memory cache, Coil disk cache and the legacy in-memory thumbnail cache via `CacheManager`.
- **Lazy lists**: every `LazyColumn`/`LazyRow`/`LazyVerticalGrid` item provider has a stable key and `contentType`.
- **R8/APK**: release builds enable `isMinifyEnabled` + `isShrinkResources`; `proguard-rules.pro` keeps Room, Media3/PlaybackService, biometric, backup models, vault provider, coroutines, Coil and BuildConfig. Unused Retrofit/Moshi/logging-interceptor dependencies and the Moshi KSP processor were removed; OkHttp remains for updates/DLNA. Coil video support (`io.coil-kt:coil-video:2.7.0`) was added.
- **Tests**: `AppContainerTest` covers container singletons and ViewModel factory wiring; `CacheManagerTest` covers cache-clear behavior including failure isolation and directory cleanup.

## Data layer
- Room database `mx_player_db`, version 2. Entities: `MediaItemEntity`, `PlaylistEntity`, `PlaylistItemEntity`, `AppSettingsEntity`, `VaultEntryEntity`.
- `MIGRATION_1_2` adds settings columns (`vaultPinSalt`, `vaultPinHash`, `vaultAutoLockMinutes`, `vaultBiometricEnabled`, `homeSections`) and `vault_entries`.
- `MediaRepository.refreshLibrary` merges MediaStore scan results preserving position/favorite/vault-hidden flags and removes stale rows only after a successful scan.
- Demo media rows from old versions are deleted on startup by id/known hosts; user data is never wiped.

## Playback
- `PlaybackService` is the only owner of ExoPlayer. UI talks through a Media3 `MediaController` using custom session commands: `SET_BOOST`, `SET_EQ`, `SET_DECODER`, `SET_SKIP_SILENCE`.
- 10-band DSP equalizer (`playback/dsp/TenBandEqualizer.kt`): `TenBandEqualizerProcessor` extends `BaseAudioProcessor` and is installed once through a custom `DefaultRenderersFactory.buildAudioSink` (`DefaultAudioSink.Builder.setAudioProcessors`). `SET_EQ` sends 10 gain values (-12..+12 dB) applied lock-free on the next audio buffer; no player rebuild. Non-16-bit or >2-channel formats pass through.
- Skip Silence, A-B loop and sleep timer live in `PlayerViewModel` (`SET_SKIP_SILENCE` → `ExoPlayer.setSkipSilenceEnabled`; A-B state machine `playback/AbLoop.kt` enforced by a 50 ms poll; sleep timer countdown plus end-of-track interception).
- FFmpeg: `DecoderType.FFMPEG` enables `DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER` so Media3 picks up `androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer` if the optional extension is bundled; `playback/decoder/FfmpegDecoderSupport.kt` detects its presence at runtime and Settings disables the option with an honest fallback note when absent (the extension is not published as a prebuilt Maven artifact and is not bundled).
- Decoder preference is enforced through a `MediaCodecSelector` (`SW` software-only, `HW` hardware-only, `HW+` full framework priority list). Changing it rebuilds the player and swaps it into the MediaSession via `MediaSession.setPlayer`, preserving item, position, speed and play state.
- Decoder diagnostics (`PlaybackDiagnostics`) are populated from real `AnalyticsListener` callbacks (video decoder name, hardware flag, mime, size, fps, bitrate, dropped frames, errors).
- Embedded subtitle cues come from `Player.Listener.onCues`; external subtitles are parsed by `SubtitleParser` and rendered by `SubtitleViewOverlay` with delay support.

## Security layer
- Vault bytes: `NVLT1` header + fixed-size plaintext chunks, each encrypted as AES-256-GCM with a random 12-byte IV; 64 KiB chunks allow random access and streaming.
- Key: AES-256 key generated in Android Keystore (`noor_vault_master_key_v1`), never exported.
- PIN: 4–8 digits, stored as random 16-byte salt + PBKDF2-HMAC-SHA256 (120k iterations, 256 bits). Legacy plaintext `app_settings.vaultPin` is migrated to a salted hash on startup and cleared. No default PIN is created.
- Lockout: 5 failed attempts triggers 30 s lockout with exponential backoff (max ~8 min) in private SharedPreferences.
- `VaultContentProvider` authority `${applicationId}.vault` is not exported; only read mode is allowed; it streams decrypted chunks through a pipe to the in-app player.
- While the vault screen is open the window uses `FLAG_SECURE`; vault locks on `ON_STOP`.
- Deletion on Android 11+ uses `MediaStore.createDeleteRequest` and updates Room only after `RESULT_OK`.
- Release updates: mandatory `.sha256`, package name, newer version code/name, non-debuggable, certificate digest match.

## Phase 4 architecture (implemented)
- **FFmpeg**: `org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1` is bundled with Media3 1.5.0; `PlaybackService` maps `FFMPEG` to `EXTENSION_RENDERER_MODE_PREFER`, `HW+` to `EXTENSION_RENDERER_MODE_ON`, `HW`/`SW` keep default selection. ProGuard keeps `androidx.media3.decoder.ffmpeg.**`, `com.hierynomus.**`, `net.engio.mbassy.**`, `org.slf4j.**` and BouncyCastle.
- **Audio pipeline**: `DefaultAudioSink` receives `arrayOf<AudioProcessor>(dspProcessor, delayProcessor)`. `TenBandEqualizerProcessor` now includes a +/-12 dB preamp and tanh soft limiter; `AudioDelayProcessor` adds +/-5000 ms sync offset (positive primes with silence, negative drops leading bytes). `BassBoost`/`Virtualizer` AudioEffects attach to the ExoPlayer audio session. Pitch/speed travel together via `SET_PLAYBACK_PARAMS` -> `PlaybackParameters(speed, pitch)`.
- **Video controls**: `VideoPlayerActivityScreen` adds a multi-touch transform gesture (1.0-4.0x zoom, clamped pan, single-finger pan only while zoomed) with a tappable zoom pill; frame capture tries `PixelCopy` on API 26+ and falls back to `MediaMetadataRetriever`, writing PNG through MediaStore into `Pictures/NoorPlayer`. Auto frame rate matching uses `ExoPlayer.setVideoChangeFrameRateStrategy` (`ONLY_IF_SEAMLESS` by default) persisted in `noor_playback_prefs`.
- **LAN/NAS**: `data/network/NetworkModels.kt` (URL validation/normalisation + SMB URL parsing), `NetworkServerStore.kt` (SharedPreferences `noor_network_servers`, passwords AES-GCM encrypted via `VaultCrypto`, excluded from Room and JSON backups), `WebDavClient.kt` (OkHttp PROPFIND + XXE-hardened DOM parser), `SmbClient.kt` (smbj 0.14.0 listing/URL builder), `SmbDataSource.kt` (seekable Media3 `BaseDataSource` + `NoorDataSourceFactory` routing smb:// to SMB, http(s):// to OkHttp with registry-based Basic auth, everything else to `DefaultDataSource`). `PlaybackService` sets `DefaultMediaSourceFactory(NoorDataSourceFactory(this))` and loads bookmarks into the in-memory credential registry on start.
- **Queue**: `PlayerViewModel` adds `moveQueueItem`, `removeFromQueue` and `saveQueueAsPlaylist` (Room playlist via `MediaRepository.createPlaylist`/`addToPlaylist`); `NowPlayingScreen` queue panel exposes move up/down, remove and a save-playlist dialog.
- **R8 CI gate**: `app/build.gradle.kts` defines a CI-only `releaseCheck` build type (`initWith(release)`, `isDebuggable = false`, debug signing) assembled by `.github/workflows/android-ci.yml` (`assembleReleaseCheck`) with mapping/APK artifacts uploaded.
- **Tests**: `AudioDelayProcessorTest`, `WebDavClientTest` (PROPFIND parsing, href resolution, URL/SMB validation, Basic auth, credential registry), extended `TenBandEqualizerTest` (preamp/softClip/bypass) and `BackupCodecTest` (LAN/NAS credentials excluded from export/import).
- **Non-negotiables preserved**: `applicationId`/namespace `com.tahadeab.noorplayer`, Room DB `mx_player_db`, no Room schema change in Phase 4, existing test tags and EN/AR string parity.

## Phase 5 architecture (v3.0.0)
- **Home widget**: `widget/NoorMediaWidgetProvider.kt` renders `res/layout/widget_noor_media.xml` (resizable 4×1/4×2, `xml/noor_media_widget_info.xml`). `PlaybackService` writes a `WidgetState` snapshot (title, artist, isPlaying, cached 128 px artwork JPEG) into `noor_widget_prefs` on metadata, play-state and artwork changes. Buttons send `Intent.ACTION_MEDIA_BUTTON` with `KeyEvent` to Media3's declared `MediaButtonReceiver`, so the foreground session stays authoritative.
- **Android Auto / MediaLibraryService**: `PlaybackService` is now a `MediaLibraryService` hosting a `MediaLibrarySession`. `playback/MediaTreeBuilder.kt` is a pure tree builder (`Root → Recent / Tracks / Playlists / Albums / Artists`, plus search) over Room `MediaRepository` snapshots; library futures run on the service coroutine scope. Manifest declares MediaLibraryService + MediaBrowserService intents, `MediaButtonReceiver` and `automotive_app_desc.xml`.
- **Offline audio → SRT**: `ai/AudioPcmExtractor.kt` decodes the first audio track via MediaExtractor + MediaCodec into 16 kHz mono 16-bit PCM off the main thread with progress and cancellation; `ai/SrtGenerator.kt` formats SRT/VTT and saves to `Documents/NoorTranscripts`; `TranscriptionPipeline` calls an `OnDeviceSpeechRecognizer` and auto-loads the SRT as an external subtitle. `UnavailableOnDeviceSpeechRecognizer` is the honest default — no speech runtime is bundled and no text is fabricated.
- **Crossfade**: `playback/Crossfade.kt` holds allowed durations (0/2/4/6/8/12 s) and pure gain logic; `PlaybackService` applies it every 50 ms via `ExoPlayer.volume`, and 0 keeps full volume for gapless transitions. Setting persisted in `noor_playback_prefs`, synced through custom session command `SET_CROSSFADE`.
- **Pomodoro**: `study/PomodoroTimer.kt` is a pure state machine (25/5, 50/10, focus/break, tick result); `PlayerViewModel` drives it and optionally pauses playback on focus completion; `StudyNotesSheet` renders the controls.
- **Audio tags**: Room v4 (`MIGRATION_3_4`) adds `artist`/`album` columns to `media_items` (non-destructive, tested); `MediaStoreScanner` reads `ARTIST`/`ALBUM`; `AudioTagEditorDialog` + `MediaRepository.updateAudioTags` update Room; `security/MediaTagSync.kt` best-effort updates MediaStore and uses `MediaStore.createWriteRequest` confirmation on Android 11+.
- **Tests**: `MediaTreeBuilderTest`, `SrtGeneratorTest` (formats, save, pipeline with injectable fake recognizer, honest unavailable failure, PCM downmix), `PomodoroTimerTest`, `CrossfadeTest`, `MediaTagSyncTest`, `NoorMediaWidgetProviderTest`, plus v3→v4 in `DatabaseMigrationTest`.

## Phase 2 notes
- `SettingsScreen` still instantiates a local `UpdateManager`; switch its update card to `SettingsViewModel` state/methods for full single-source updates.
- Remaining `MX*` legacy identifiers can be renamed incrementally once stable (keep `applicationId`, `mx_player_db`, and test tags intact until Phase 2 UI tests are updated).
