# AI Models

## Status
Optional on-device AI (e.g. Arabic subtitle translation, summaries, study assistance) is planned for M6. No AI feature is active in v1.5.0 and the core app works fully offline without any model.

## Constraints for M6
- On-device inference only by default; no paid API dependencies, no silent upload of media/subtitles.
- No model is bundled or downloaded automatically. Users explicitly choose and manage models in a Model Manager; downloads show size, source, license and checksum, and are verified before use.
- The runtime must be a real, tested on-device runtime; if a runtime or model is unavailable, AI features stay visibly disabled rather than showing fake results.
- Model licenses must be recorded in `THIRD_PARTY_LICENSES.md`; model files are not committed to git.
- The existing `firebase.ai` dependency in the build is legacy scaffolding and is not used for user data; it will be removed or explicitly isolated in M6.
