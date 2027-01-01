# Feature Matrix

Legend: ✅ implemented & CI-verified baseline, ✅ implemented in working/CI-pending state, ⏳ planned, 📱 requires physical device verification.

| Area | Feature | v1.4.0 | v1.5.0 (M1) | Target |
|---|---|---|---|---|
| Library | MediaStore video/audio scan | ✅ | ✅ | ✅ |
| Library | Search / folder filter / sort | ✅ | ✅ | Enhanced M2 |
| Library | Favorites | ✅ | ✅ (vault hidden excluded) | ✅ |
| Playback | Media3 MediaSession background playback + notification | ✅📱 | ✅📱 | ✅ |
| Playback | Real 10-band DSP Equalizer + volume boost (Phase 3, CI run 53092546317) | ✅📱 | ✅📱 | ✅ |
| Playback | Skip Silence (Phase 3) | no | no | Yes: ExoPlayer skip-silence session command + persisted toggle (CI run 53092546317) |
| Playback | A-B Loop (Phase 3) | no | no | Yes: AbLoop state machine + 50 ms enforcement, overlay/Now Playing controls (CI run 53092546317) |
| Playback | Sleep Timer (Phase 3) | no | no | Yes: 5-60 min countdown + end-of-track, SleepTimerSheet (CI run 53092546317) |
| Playback | FFmpeg decoder option (Phase 3) | no | no | Yes: runtime detection + extension mode; not bundled (honest fallback to SW MediaCodec) (CI run 53092546317) |
| Playback | HW / HW+ / SW decoder selection | partial (exo default) | ✅ real MediaCodecSelector + rebuild 📱 | Done M3: in-player stats panel |
| Playback | Decoder diagnostics (name, hw, format, fps, bitrate, dropped frames) | ❌ | ✅ real analytics + info dialog 📱 | ✅ M3 |
| Playback | Embedded audio track listing/selection | ❌ | ✅ TrackSelectionOverride 📱 | ✅ |
| Playback | Embedded subtitle tracks + cues | ❌ | ✅ real tracks + onCues 📱 | Done M4: secondary track stacked rendering |
| Playback | External subtitles (file/paste) | plain text read | ✅ encoding-aware parser, off-main-thread | Done M4: ASS parsing + dual subs; ASS styling not applied |
| Playback | Subtitle delay | ✅ | ✅ | ✅ |
| Playback | Aspect ratio, speed, screen lock, PIP | ✅ | ✅ | ✅ |
| Playback | Timeline previews, advanced gestures | ❌ | ❌ | M3 |
| Streaming | HTTP/HTTPS, HLS, DASH, RTSP, RTMP | HTTP + HLS partial | ✅ added Media3 modules + MIME hints 📱 | M5 hardening |
| Streaming | Saved streams list | ✅ | ✅ | ✅ |
| Cast | DLNA discovery/browse/play | ✅📱 | ✅📱 | ✅ |
| Vault | Encrypted file storage (AES-256-GCM Keystore) | ❌ (hide flag only) | ✅ chunked store + in-app stream 📱 | ✅ |
| Vault | Salted PBKDF2 PIN, no default, lockout | ❌ (plaintext "1234") | ✅ | Biometric/export M5 |
| Vault | Legacy plaintext PIN migration | ❌ | ✅ hash + clear | ✅ |
| Vault | Legacy hidden items explicit migration | ❌ | ✅ | ✅ |
| Vault | FLAG_SECURE + auto-lock on stop | ❌ | ✅ | ✅ |
| Deletion | System-confirmed MediaStore deletion | ❌ (direct delete) | ✅ createDeleteRequest + ActivityResult 📱 | ✅ |
| Updates | GitHub latest release check | ✅ | ✅ | ✅ |
| Updates | Mandatory SHA-256 + APK identity verification | partial | ✅ full verification | ✅ |
| Localization | EN + AR, RTL | ✅ | ✅ (+M1 keys) | Full parity each milestone |
| Architecture | Room migrations | v1 only | ✅ v2 migration + test | ✅ |
| Architecture | Namespace rename to com.tahadeab.noorplayer | ❌ | ❌ | M2 |
| Music | Playlists, LRC lyrics, audio processing | playlists table only | same | Done M4: playlist CRUD, synced LRC lyrics; audio processing pending M5+ |
| Study | Study Mode (notes, timestamps, focus) | ❌ | ❌ | Done M6: timestamped notes/bookmarks, seek, Markdown export (focus timer pending) |
| AI | On-device optional AI (translation/summary) | ❌ | ❌ | M6: interfaces + model manager only; runtime not bundled (honestly disabled) |
| Backup | Settings/vault backup & restore | ❌ | ❌ | Done M5: non-secret settings/streams/playlists/favorites JSON export/import; vault intentionally excluded |
