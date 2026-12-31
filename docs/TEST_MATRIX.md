# Test Matrix

All automated tests run in GitHub Actions `Android CI` via the full `gradle testDebugUnitTest` suite (no allowlist, no retry loop). `Release APK` also runs the full unit suite before assembling a signed release.

## Unit / Robolectric tests
| Test | Type | Covers | State |
|---|---|---|---|
| `data/update/VersionUtilsTest` | JUnit | semver normalize/compare/isNewer | ✅ existing |
| `DlnaParsingTest` | JUnit | SSDP/ContentDirectory/AVTransport XML parsing | ✅ existing |
| `playback/subtitles/SubtitleParserTest` | JUnit | SRT BOM/CRLF, malformed skip, VTT tags/amp, ASS override tags, Windows-1256 Arabic, SRT/VTT export | ✅ M1 |
| `security/VaultAuthTest` | JUnit | PBKDF2 salted derive/verify, distinct salt, PIN validation | ✅ M1 |
| `data/db/DatabaseMigrationTest` | Robolectric (API 34) | raw v1 SQLite DB → `MIGRATION_1_2` → data preserved, new settings defaults, `vault_entries` schema | ✅ M1 |
| `playback/TimelinePreviewCacheTest` | JUnit | seek-preview time quantisation | ✅ M2 |
| `playback/lyrics/LrcParserTest` | JUnit | 3 tests: LRC timestamps, multiple timestamps, metadata/offset, active line boundaries, empty input | ✅ M4 |
| `data/local/StreamPlaylistParserTest` | JUnit | M3U parsing, EXTINF/tvg-name titles, dedupe, scheme allowlist, BOM | ✅ M5 |
| `data/backup/BackupCodecTest` | Robolectric | JSON round-trip, secrets excluded, invalid/unsupported rejection | ✅ M5 |
| `study/StudyNotesExporterTest` | JUnit | timestamp formatting, Markdown sorting/multiline/bookmark, empty notes | ✅ M6 |
| `ai/AiModelManagerTest` | JUnit | unavailable runtime honest, model import/list/delete/traversal, reject type/size | ✅ M6 |
| `data/db/DatabaseMigrationTest` | Robolectric | v1→v2 and v2→v3 non-destructive migrations with preserved data | ✅ M5/M6 |
| `ExampleRobolectricTest` | Robolectric | app name resolves to Noor Player | ✅ existing |
| `ExampleUnitTest` | JUnit | basic arithmetic | ✅ existing |
| `GreetingScreenshotTest` | Roborazzi | theme screenshot | ✅ existing |
| `androidTest` instrumented | Espresso/Compose | basic app launch | not run in CI |

## Not covered by automated tests (physical device required)
- Hardware/software decoder switching and playback on real codecs (SM-N970U API 31, Galaxy Tab S8).
- Android Keystore key generation/encryption/decryption and vault streaming playback.
- `MediaStore.createDeleteRequest` system dialog and result.
- `FLAG_SECURE` screenshot blocking and vault auto-lock.
- Biometric prompt (planned M5).
- DLNA casting against real renderers.
- PIP, notification controls, lockscreen/headset controls.
- In-app APK update download/verification/install flow.

## CI verification log
- v1.4.0: Android CI run `52229805435` success; Release run `52230218555` success.
- v1.5.0 M1 (commit `05ed761`): Android CI run `52749593051` success (debug build + full unit tests). v1.5.0 release run `52750129723` success.
- v1.6.0 M2 (commit `8034d71`): Android CI run `52752247811` success (Robolectric offline runtime).
- v1.8.0 M3/M4 (commit `d013210`): Android CI run `52754560937` success, 24 unit tests (incl. LrcParserTest and SRT/VTT export round-trip).
- v1.9.0 M5 (commit `57f4a64`): Android CI run `52942812627` success (full unit tests incl. backup codec + M3U parser).
- v2.0.0 M6 (commit `bfa222c`): Android CI run `52943591245` success (full unit test suite incl. Room v3 migration, study exporter, AI model manager).
