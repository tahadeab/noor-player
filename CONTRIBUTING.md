# Contributing

## Workflow
1. Read `AGENTS.md` and `docs/EXECUTION_STATE.md`.
2. Work on `main` or a feature branch; never force-push protected branches.
3. Keep changes small and commit meaningful checkpoints with message describing the milestone.
4. Push and verify `Android CI` is green before tagging.

## Code rules
- Kotlin + Jetpack Compose + Material 3; Media3 for playback; Room for persistence.
- Any Room schema change needs a version bump, a non-destructive `Migration`, and a migration test.
- All user-visible strings go to both `app/src/main/res/values/strings.xml` and `values-ar/strings.xml` with identical keys.
- Prefer `Dispatchers.IO` for files/network and `Dispatchers.Default` for parsing; never block the main thread.
- Do not add trackers, ads, accounts, or paid API dependencies to core features.
- Do not commit secrets.

## Tests
- Unit tests: `app/src/test/java/...` (JUnit4/Robolectric).
- CI runs the full `gradle testDebugUnitTest`; tests must pass without allowlists or retries.
- Hardware-dependent behaviour must be listed in `docs/TEST_MATRIX.md` as requiring physical device verification if not testable in CI.

## Reporting security issues
Follow `SECURITY.md`; do not open public issues for vulnerabilities.
