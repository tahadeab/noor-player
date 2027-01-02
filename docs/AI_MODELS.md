# AI Models

## Status (v3.0.0)
- Settings now exposes an **On-device AI models** section backed by `AiModelManager`: import a local model through SAF (`OpenDocument`), see each model's file name, size and full SHA-256, and delete it. Files stay in app-private storage; nothing is downloaded automatically and no model weights are bundled.
- `ai/AudioPcmExtractor.kt` + `ai/SrtGenerator.kt` + `TranscriptionPipeline` provide a real offline pipeline (16 kHz mono PCM → timed segments → SRT/VTT in `Documents/NoorTranscripts`, auto-loaded as external subtitle). No speech recognition runtime is bundled in this build, so `UnavailableOnDeviceSpeechRecognizer` fails explicitly (`ON_DEVICE_SPEECH_UNAVAILABLE`) rather than fabricating transcript text. A future runtime plugs into the `OnDeviceSpeechRecognizer` interface.

## Earlier status (v2.0.0)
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
