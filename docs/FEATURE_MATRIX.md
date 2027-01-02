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

| Playback | Bundled FFmpeg audio decoder (Phase 4) | no | no | Done: org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1, FFMPEG mode prefers extension renderers, HW+ fallback, R8 keep rules |
| Video tools | Pinch-to-zoom / pan (1.0-4.0x) + reset pill (Phase 4) | no | no | Done: multi-touch transform gesture, single-finger drag pans when zoomed, zoom pill and menu reset |
| Video tools | Frame capture to gallery (Phase 4) | no | no | Done: PixelCopy (API 26+) with MediaMetadataRetriever fallback, PNG saved via MediaStore to Pictures/NoorPlayer |
| Audio tools | Audio delay +/-5000 ms in 50 ms steps (Phase 4) | no | no | Done: AudioDelayProcessor in Media3 audio sink + tracks sheet controls |
| Video tools | Auto frame rate matching toggle (Phase 4) | no | no | Done: default on, persisted in noor_playback_prefs, ExoPlayer.setVideoChangeFrameRateStrategy |
| Audio tools | Preamp +/-12 dB + tanh soft limiter (Phase 4) | no | no | Done: Biquad.preampLinear/softClip in TenBandEqualizerProcessor + EqualizerSheet slider |
| Audio tools | BassBoost + Virtualizer audio effects (Phase 4) | no | no | Done: Android AudioEffect attached to ExoPlayer audio session id + EqualizerSheet sliders |
| Audio tools | Pitch 0.5-2.0x independent of speed (Phase 4) | no | no | Done: PlaybackParameters(speed, pitch) via custom session command + PlaybackSpeedSheet slider |
| Queue | Move up/down, remove, save queue as named playlist (Phase 4) | no | no | Done: PlayerViewModel moveQueueItem/removeFromQueue/saveQueueAsPlaylist (Room playlist) + NowPlaying queue controls |
| Streaming | LAN/NAS WebDAV + SMB browser with encrypted bookmarks (Phase 4) | no | no | Done: WebDavClient PROPFIND parser on OkHttp, smbj 0.14.0 SmbClient/SmbDataSource, NetworkServerStore Keystore-encrypted passwords, OnlineStreams LAN/NAS section |
| CI/R8 | Release minification verification (Phase 4) | no | no | Done: releaseCheck buildType (non-debuggable, debug-signed) assembled in Android CI with mapping/APK artifacts |
| Widget | Resizable 4×1/4×2 home media widget with artwork + transport controls (v3.0.0) | no | no | Done: NoorMediaWidgetProvider + widget_noor_media.xml wired to MediaButtonReceiver, state pushed from PlaybackService, Robolectric tests |
| Android Auto | MediaLibraryService browsable tree + search (v3.0.0) | no | no | Done: Root → Recent/Tracks/Playlists/Albums/Artists, MediaLibrarySession callback, automotive_app_desc meta-data, MediaTreeBuilderTest |
| Offline STT | Real audio → PCM → SRT/VTT pipeline + dedicated output folder (v3.0.0) | no | no | Done: AudioPcmExtractor (MediaExtractor/MediaCodec, 16 kHz mono, progress/cancel), SrtGenerator, auto-load external subtitle; no speech runtime bundled (honest unavailable) |
| AI models | On-device AI model manager UI (v3.0.0) | no | no | Done: Settings section with SAF import, size, SHA-256, delete; no weights bundled/downloaded |
| Audio | Crossfade durations Off/2/4/6/8/12 s with gapless Off (v3.0.0) | no | no | Done: CrossfadeOptions + PlaybackService gain loop + SET_CROSSFADE + Settings chips |
| Study | Pomodoro focus timer 25/5 & 50/10 with optional auto-pause (v3.0.0) | no | no | Done: PomodoroLogic state machine + PlayerViewModel timer + StudyNotesSheet UI |
| Music | Audio tag editor Title/Artist/Album with Room v4 + MediaStore sync (v3.0.0) | no | no | Done: AudioTagEditorDialog, Room migration 3→4 tested, scanner reads artist/album, MediaStore.createWriteRequest sync |
