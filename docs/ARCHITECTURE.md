# Architecture

## Overview
Noor Player is a single-activity Android app (Kotlin, Jetpack Compose, Material 3, Media3 1.4.1, Room 2.7.0) with an offline-first data layer and an on-device-only privacy model.

```
MainActivity (Compose host, navigation, dialogs, permissions, updates)
 ├─ MXPlayerViewModel (state, MediaController, tracks, subtitles, vault, deletion)
 │   ├─ MediaRepository ── Room AppDatabase ("mx_player_db", v2) ── MediaStoreScanner
 │   ├─ VaultRepository ── VaultStore / VaultCrypto / VaultAuth ── Keystore
 │   └─ UpdateManager ── GitHub Releases API + APK verification
 ├─ PlaybackService (MediaSessionService, owns single ExoPlayer)
 │   ├─ ModeCodecSelector (HW / HW+ / SW)
 │   ├─ AnalyticsListener → PlaybackDiagnostics StateFlow
 │   └─ LoudnessEnhancer + Equalizer on audio session
 ├─ VaultContentProvider (non-exported, read-only decrypted stream)
 └─ SubtitleParser (SRT/VTT/ASS/SSA + encoding detection)
```

## Data layer
- Room database `mx_player_db`, version 2. Entities: `MediaItemEntity`, `PlaylistEntity`, `PlaylistItemEntity`, `AppSettingsEntity`, `VaultEntryEntity`.
- `MIGRATION_1_2` adds settings columns (`vaultPinSalt`, `vaultPinHash`, `vaultAutoLockMinutes`, `vaultBiometricEnabled`, `homeSections`) and `vault_entries`.
- `MediaRepository.refreshLibrary` merges MediaStore scan results preserving position/favorite/vault-hidden flags and removes stale rows only after a successful scan.
- Demo media rows from old versions are deleted on startup by id/known hosts; user data is never wiped.

## Playback
- `PlaybackService` is the only owner of ExoPlayer. UI talks through a Media3 `MediaController` using custom session commands: `SET_BOOST`, `SET_EQ`, `SET_DECODER`.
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

## Planned M2 restructuring
- Kotlin namespace/package renamed from `com.example` to `com.tahadeab.noorplayer` (M2, done) while keeping `applicationId` and database name `mx_player_db` (no data loss).
- Introduce `Noor*` design system components and theme tokens, 4 primary destinations (Home, Videos, Music, Library), Home sections driven by `homeSections`, tablet navigation rail/two-pane layout, categorized searchable settings.
