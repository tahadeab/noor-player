# AGENTS.md — Noor Player

Guidance for coding agents working on this repository.

## Repository
- Upstream: `tahadeab/noor-player` (never transfer or replace it; preserve Git history).
- Local folder name `mx-player` and legacy `MX*` identifiers are being migrated incrementally; the Kotlin namespace is now `com.tahadeab.noorplayer`. Do **not** rename the Room database file (`mx_player_db`) or `applicationId` (`com.tahadeab.noorplayer`).
- Git author for automated commits: `Taha Dhiab <tahadeab60@gmail.com>` (`git -c user.name=... -c user.email=...`).
- Push identity: use a token from the `tahadeab` account; the default `gh` account may be `tahadeab-ai` and gets 403.

## Product Rules
- Offline-first, privacy-first, no ads, no accounts, no tracking, no paid APIs by default.
- Never silently upload or delete user media. Preserve user media, preferences, favourites, playlists and playback positions across upgrades.
- Room migrations must be tested and non-destructive. Never use `fallbackToDestructiveMigration`.
- Never commit keys, keystores, tokens or `.env` values.
- Never publish a debug build as a production release. Every release APK must be signed and shipped with a `.sha256` file. In-app updates must verify SHA-256, package name, newer version, non-debuggable and signing certificate before installing.
- Arabic and English are first-class languages: every user-visible string must exist in both `values/strings.xml` and `values-ar/strings.xml` with identical keys, and layouts must support RTL.
- Do not replace working features with placeholders or fabricate test results.

## Build & Verification
- No local JDK/Android SDK is assumed. Builds and tests run on GitHub Actions.
- CI (`Android CI`) runs `gradle assembleDebug` and the **full** `gradle testDebugUnitTest` suite (`gradle-version: current`). Do not add test allowlists or retry loops.
- Inspect failures: `gh run view <id> -R tahadeab/noor-player --log-failed`.
- Unit tests: JUnit4, Robolectric (`@Config(sdk = [34])`), Roborazzi screenshot tests, coroutines-test.
- Physical-device verification (Samsung SM-N970U API 31, Galaxy Tab S8) is tracked as pending whenever no device is available.

## Architecture Map
- `app/src/main/java/com/tahadeab/noorplayer/MainActivity.kt` — single-activity Compose host, navigation state, dialogs, permissions, update check.
- `ui/viewmodel/MXPlayerViewModel.kt` — app state, MediaController connection, tracks/subtitles/decoder/vault/delete flows.
- `playback/PlaybackService.kt` — Media3 `MediaSessionService` owning the single ExoPlayer, audio effects, decoder selector and diagnostics.
- `playback/subtitles/SubtitleParser.kt` — SRT/VTT/ASS/SSA parser with encoding detection.
- `security/` — encrypted vault (Keystore AES-GCM chunked store, PBKDF2 PIN, content provider, safe MediaStore deletion).
- `data/db/` — Room v2 (`mx_player_db`), entities, DAO, `MIGRATION_1_2`.
- `data/repository/MediaRepository.kt` — MediaStore scan + merge preserving user state.
- `data/update/UpdateManager.kt` — GitHub latest-release API, download and APK verification.
- `res/values*/strings.xml` — EN/AR resources.

## State
See `docs/EXECUTION_STATE.md` for current milestone state and blockers.
