# Performance

## Current baseline (v1.4.0 → v1.5.0 M1)
- App is small and offline-first; no analytics, crash reporting or ad SDKs.
- APK v1.4.0 release: 19,585,461 bytes. M1 adds Media3 HLS/DASH/RTSP/RTMP and biometric artifacts, so APK size will increase; measure after first M1 release.
- Library: MediaStore scan runs on `Dispatchers.IO`; Room flows are observed with `SharingStarted.WhileSubscribed(5000)`.
- Thumbnails: Coil with system video thumbnails; no custom disk cache tuning yet.
- Vault: streaming decrypt uses 64 KiB chunks with random access; no plaintext temp files, so disk usage ≈ encrypted size + tiny header.
- Decoder switch rebuilds ExoPlayer once and swaps it into the session; state restoration avoids restarting playback position.
- Subtitle parsing runs on `Dispatchers.Default`; file bytes read on `Dispatchers.IO`.

## Targets (to validate in M6 on SM-N970U API 31 and Galaxy Tab S8)
| Metric | Target |
|---|---|
| Cold start to interactive Home | ≤ 1.5 s mid-range, ≤ 2.5 s on API 31 test device |
| Library scan of 2,000 items | ≤ 3 s, no main-thread work > 16 ms jank |
| Playback start (local 1080p) | ≤ 1.0 s |
| Vault import / export throughput | ≥ 30 MB/s on internal storage |
| Memory during 4K playback | no leaks across 10 open/close cycles |
| APK size (universal release) | keep under 40 MB; enable R8/resource shrinking with verified rules |

## Measurement plan
- Macrobenchmark/StartupProfile modules are not present yet.
- Use `PlaybackDiagnostics` dropped-frame counter and decoder name for real per-device decoder comparisons.
- Collect frame timing via `adb shell dumpsys gfxinfo` and memory via `dumpsys meminfo` during M6 device pass.
- No numbers in this document are claimed as measured until recorded from a real run.

## v2.0.0 notes
- Timeline previews: extracted on IO dispatcher, quantised to 250 ms buckets, held in a 24-frame in-memory LRU (`TimelinePreviewCache`), released with the player; no disk cache or writes.
- LRC parsing and subtitle parsing run off the main thread; tracks/subtitle selection uses Media3 overrides rather than rebuilding the player.
- Study notes are indexed by Room with a single new table; Markdown export happens on IO.
- Legacy unused Firebase AI/AppCheck dependencies removed from the release APK; app has no analytics/ads/telemetry SDKs.
- No on-device performance benchmarks exist because there is no local emulator/device; numbers must be measured on the SM-N970U / Tab S8 before claiming targets.

## v3.0.0 notes
- No new Maven dependency, AI runtime or model weights are bundled, so APK size growth is limited to a few small screens/classes; measured CI artifacts at v3.0.0: `app-debug.apk` 34,950,233 bytes (~33.33 MB), `app-releaseCheck.apk` 13,760,640 bytes (~13.12 MB) — well under the 25 MB release budget.
- Widget artwork is decoded off the main thread, downsampled to 128 px and cached as one JPEG file; updates are skipped when the snapshot is unchanged.
- Library tree queries (`MediaTreeBuilder`) run on the service coroutine scope and page results; no media is indexed twice (reads existing Room rows).
- PCM extraction runs on `Dispatchers.Default` with a progress callback; decoded PCM is held in memory (16 kHz mono 16-bit ≈ 1.9 MB/minute) and released after transcription.
- Crossfade loop wakes every 50 ms only while the service is alive and writes `ExoPlayer.volume` only when the gain changes by > 0.005.
- Pomodoro timer ticks once per second in the ViewModel while active; pure state machine is unit-tested without Android.
- Audio tag edits update a single Room row and use a single MediaStore update (or one system confirmation prompt) per file.
