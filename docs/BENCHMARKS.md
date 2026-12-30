# Benchmarks

No measured benchmark numbers are recorded yet; physical devices are not available in this environment. This file must only contain real measurements.

## Available measurement sources
- `PlaybackDiagnostics` (in-app): active video decoder name, hardware-accelerated flag, video MIME, width/height, frame rate, bitrate, dropped frame count, last error.
- Release APK size and SHA-256 from the GitHub Release assets.
- CI build/test durations from GitHub Actions run logs.
- On device: `adb shell dumpsys gfxinfo com.tahadeab.noorplayer`, `adb shell dumpsys meminfo com.tahadeab.noorplayer`, app startup via logcat.

## Device test matrix (pending hardware)
| Device | Android | Status |
|---|---|---|
| Samsung SM-N970U | API 31 | Pending |
| Galaxy Tab S8 | Current | Pending |

## Targets
See `docs/PERFORMANCE.md`.
