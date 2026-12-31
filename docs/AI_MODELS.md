# AI Models

## Status (v2.0.0)
Optional on-device AI is intentionally **disabled** in this release: no AI runtime or model is bundled, and no model is downloaded automatically. The core player, subtitles, transcript, lyrics, playlists, vault and Study Mode work fully offline without any model. The legacy unused `firebase.ai` / `firebase.appcheck` dependencies were removed from the app build.

## Shipped interfaces
- `ai/AiRuntime.kt`: `OnDeviceAiRuntime` contract (`availability()`, `loadedModels()`, `translate()`, `summarize()`) and capability enum (`TRANSLATE_SUBTITLES`, `SUMMARIZE_TRANSCRIPT`, `EXPLAIN_SELECTION`).
- `UnavailableAiRuntime`: honest default reporting "No on-device AI runtime is bundled in this build." Every request fails with a clear error instead of returning fabricated output.
- `AiModelManager`: user-controlled app-private model storage. `importModel()` validates extension (`gguf`, `ggml`, `bin`, `tflite`, `onnx`), non-empty file, size limit (4 GiB default), copies into app storage and computes SHA-256; `listModels()` reports stored models; `deleteModel()` rejects path traversal. It never downloads or uploads anything.

## Constraints for any future runtime
- On-device inference only by default; no paid API dependencies, no silent upload of media/subtitles.
- No model is bundled or downloaded automatically. Users explicitly choose and manage models in a Model Manager; downloads (if ever added) must show size, source, license and checksum, and be verified before use.
- The runtime must be a real, tested on-device runtime; if a runtime or model is unavailable, AI features stay visibly disabled rather than showing fake results.
- Model licenses must be recorded in `THIRD_PARTY_LICENSES.md`; model files are not committed to git.
