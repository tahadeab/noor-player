# Execution State

Last updated: 2026-12-30

## Release baseline
- Latest published release: **v1.4.0** (`versionCode` 5), green CI and signed release APK with `.sha256`.
- Working version: **v1.5.0** (`versionCode` 6), applicationId `com.tahadeab.noorplayer`, namespace still `com.example`.

## Milestones

| Milestone | Version | State |
|---|---|---|
| M1 Critical fixes | v1.5.0 | Implemented, Android CI green on `05ed761` (run `52749593051`, full unit tests + debug APK); tagged v1.5.0 |
| M2 Architecture + design system | v1.6.0 | Not started |
| M3 Video engine + diagnostics | v1.7.0 | Not started (decoder diagnostics baseline exists from M1) |
| M4 Arabic subtitles, dual subs, transcript, music | v1.8.0 | Not started (parser baseline exists from M1) |
| M5 Network/privacy/vault/file management/backup | v1.9.0 | Not started (encrypted vault baseline exists from M1) |
| M6 Study Mode, AI runtime/model management, performance, release readiness | v2.0.0 | Not started |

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
