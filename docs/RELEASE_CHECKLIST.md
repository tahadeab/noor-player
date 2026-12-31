# Release Checklist

## Before tagging `vX.Y.Z`
- [ ] `docs/EXECUTION_STATE.md` reflects the verified state and blockers.
- [ ] `versionCode`/`versionName` defaults in `app/build.gradle.kts` match the release (release workflow overrides from tag and run number).
- [ ] Full `Android CI` green on `main` (assembleDebug + complete `testDebugUnitTest`).
- [ ] New Room migration present (if schema changed), non-destructive, and covered by a migration test.
- [ ] EN and AR string key sets identical; XML parses; no missing translation keys.
- [ ] No secrets, keystores or `.env` values committed.
- [ ] CHANGELOG.md updated; README/README_AR user-facing notes updated.
- [ ] Physical device checks for new hardware-dependent features recorded or explicitly listed as pending.

## Release workflow
1. Tag `vX.Y.Z` on the verified `main` commit and push the tag.
2. `Release APK` workflow:
   - fails if signing secrets are missing (never publishes debug builds);
   - runs full unit tests;
   - builds `assembleRelease` with signing config;
   - verifies signature (`apksigner`), package id `com.tahadeab.noorplayer` (`aapt2`), generates `.sha256`;
   - publishes `noor-player-release.apk` + `.sha256` to GitHub Release.
3. Verify the workflow is green and the release assets exist (`gh release view vX.Y.Z -R tahadeab/noor-player`).
4. Verify in-app update from the previous release on a physical device (download, checksum, identity checks, installer).

## Rollback / incident
- Never force-push `main` or delete release assets of a published version. Publish a fix release with a higher versionCode.
- If signing secrets are missing or a debug artifact was attempted, stop the release and fix secrets before re-running.

## Verified releases
- v1.5.0 (M1): Release run `52750129723` success, APK 21,026,339 bytes + `.sha256`.
- v1.6.0 (M2): Release run `52752659299` success, APK 21,549,623 bytes + `.sha256`.
- v1.8.0 (M3+M4): Release run `52754959559` success, APK 21,612,019 bytes + `.sha256`.
- v1.9.0 (M5): Release run `52943289531` success, APK 21,653,285 bytes + `.sha256`.
- v2.0.0 (M6): Release run `52944960710` success, APK 18,664,309 bytes + `.sha256`; in-app update verification on a physical device remains pending.
