# Third-Party Licenses

Noor Player is distributed under the license in `LICENSE` (repository root). It uses open-source libraries; the authoritative license texts ship with each artifact via Gradle metadata.

## Runtime libraries (major)
| Library | License |
|---|---|
| AndroidX / Jetpack Compose / Material 3 | Apache-2.0 |
| AndroidX Media3 (ExoPlayer, Session, UI) | Apache-2.0 |
| AndroidX Room, Lifecycle, Navigation, Activity, Core | Apache-2.0 |
| AndroidX Biometric | Apache-2.0 |
| Kotlin, kotlinx.coroutines | Apache-2.0 |
| OkHttp, Retrofit, Moshi, Okio | Apache-2.0 / BSD-3-Clause (Okio) |
| Coil | Apache-2.0 |
| Firebase SDK components (legacy scaffold, not used for tracking) | Apache-2.0 / Firebase Terms |
| Guava (via Media3) | Apache-2.0 |

## Test libraries
JUnit 4 (EPL-1.0), Robolectric (MIT), Roborazzi (Apache-2.0), AndroidX Test (Apache-2.0), kotlinx-coroutines-test (Apache-2.0).

## Fonts (planned, M2)
IBM Plex Sans Arabic and Inter — SIL Open Font License 1.1. Exact files and license texts will be added with the fonts in M2.

## AI models (planned, M6)
None bundled. Any future downloaded model will list its source, license and checksum in `docs/AI_MODELS.md`.
