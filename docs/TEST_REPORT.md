# Test report (facts only)

Build environment of this hand-off: Linux, OpenJDK 21.0.13, Gradle 8.14.3 (local), **no Android SDK** and
**no access** to dl.google.com / maven.google.com / Maven Central / Gradle Plugin Portal (HTTP 403 from the
session proxy). Therefore the Gradle build, Android unit/lint tasks, APK/AAB assembly and instrumented tests
could **not** be executed here.

## Executed

| What | How | Result |
|---|---|---|
| Engine rules + property + AI + domain tests (65 tests) | `tools/offline_engine_check.sh` — Kotlin 2.0.21 compiler + JUnit 4.13.2 bundled in Gradle 8.14.3 | **OK (65 tests: 64 engine + 1 domain)** — log: `test-logs/engine_junit_offline.txt` |
| ↳ Random legal-move property test | 120 seeded games, card conservation in every state, no negative counters, no deadlocks, population respected | 120/120 finished |
| ↳ Replay determinism | seed + command log → identical `GameState` (3 seeds) | OK |
| ↳ Hidden information | projection never exposes opponent Agent X / private peeks / private log entries | OK |
| ↳ AI vs AI | 100 Easy-vs-Easy games, different seeds | 100/100 completed (CIA 53, KGB 47) |
| ↳ AI strength | 20 Normal-vs-Easy games (40 ms budget) | Normal won 20/20 |
| ↳ AI timing (JVM on the 2-core build VM, not a phone) | max decision time over 60 decisions | Normal 37 ms, Hard 273 ms (budgets 350 / 1800 ms; spec < 1 s / < 3 s) |
| Domain use-case test (`StatisticsTest`) | same offline compiler | OK (1 test) |
| Artwork converter fidelity | `tools/qa_replay_artwork.py` + `rsvg-convert`: generated commands vs original SVG, 57 scenes | worst mean diff 0.0012/255, 0 % pixels > 32 — `test-logs/artwork_pixel_diff.txt` |
| Source integrity | `sha256sum -c` against `CARD_SOURCE_SHA256.txt` | 61/61 non-scan entries OK |
| Strings | generator check: 350 keys × RU/EN/UK, identical placeholders, every `R.string` used in code exists | OK |

Not covered offline: the two kotlinx.serialization round-trip tests in `PropertyTest` (need the serialization
compiler plugin) — they run in `./gradlew :app:testDebugUnitTest`.

## Not executed (requires Android SDK / emulator)

| Task | Command |
|---|---|
| JVM unit tests incl. JSON round-trips, `CatalogTest`, `CardArtworkRegistryTest`, `ArchitectureTest` | `./gradlew :app:testDebugUnitTest` |
| Android Lint | `./gradlew lint` |
| Debug / release APK, release AAB | `./gradlew assembleDebug assembleRelease bundleRelease` |
| Packaging check (no scans/SVG/HTML in APK/AAB) | `./gradlew :app:verifyNoCardImages` |
| Manifest identity (applicationId, namespace, min/target SDK, label) | `aapt2 dump badging` (in `scripts/build_all.sh`) |
| Room repository test, card rendering capture (57 faces + 4 backs × 3 languages), main UI flow | `./gradlew connectedDebugAndroidTest` |
| 320/360/600 dp, font scale 1.3/2.0, TalkBack, landscape, process death, API 26 & 36 | manual QA on emulator |
| Frame time / memory profiling of card rendering | Android Studio profiler |

The Android/Compose code of `:app` (packages `core.data`, `core.designsystem`, `feature.*`, `navigation`) has
**not been compiled yet**; compilation errors are possible and must be fixed on the first Gradle build.
