# Cold War — CIA vs KGB (Android)

Native offline Android adaptation of the two-player card game. Kotlin, Jetpack Compose (Material 3, custom theme),
MVVM + Clean Architecture, Hilt, Coroutines/Flow, Room, DataStore, kotlinx.serialization, Navigation Compose.

| | |
|---|---|
| Launcher label | **Cold War** (subtitle "CIA vs KGB" only inside the app) |
| applicationId / namespace | `com.arpk.cwacg` |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 |
| Languages | Русский (default), English, Українська — switchable in-app without restart |
| Modes | Solo vs AI (Easy / Normal / Hard), Hotseat with privacy screen |
| Network | none — no `INTERNET` permission |

> **Status:** the rules engine is complete and tested; all Android modules are written but have **not yet been
> compiled**, and the APK/AAB were **not built** in the hand-off environment (no Android SDK, Maven/Google
> repositories blocked). See `docs/TEST_REPORT.md` and `docs/IMPLEMENTATION_STATUS.md`.

## Build

Requirements: JDK 17 or newer (tested toolchain target 17), Android SDK with platform 36 and build-tools,
internet access to Google Maven, Maven Central and the Gradle Plugin Portal for the first sync.

```bash
# point Gradle at the SDK (or set ANDROID_HOME)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# everything: unit tests, lint, debug + release APK, release AAB, packaging check, copies to dist/
./scripts/build_all.sh
# with an emulator/device attached, also instrumented tests:
WITH_DEVICE=1 ./scripts/build_all.sh
```

Individual tasks:

| Task | Command | Output |
|---|---|---|
| Unit tests | `./gradlew test` | `*/build/reports/tests/` |
| Lint | `./gradlew lint` | `app/build/reports/lint-results-debug.html` |
| Debug APK | `./gradlew assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK (signed with the dev key) | `./gradlew assembleRelease` | `app/build/outputs/apk/release/app-release.apk` |
| Release AAB | `./gradlew bundleRelease` | `app/build/outputs/bundle/release/app-release.aab` |
| No card graphics packaged | `./gradlew :app:verifyNoCardImages` | `app/build/reports/verifyNoCardImages.txt` |
| Instrumented tests | `./gradlew connectedDebugAndroidTest` | Room, card rendering (PNG captures), UI flow |
| Engine without Android SDK | `tools/offline_engine_check.sh` | 64 JUnit tests using the compiler bundled in Gradle |

Tool versions (`gradle/libs.versions.toml`): Gradle 8.14.3 (wrapper), AGP 8.12.0, Kotlin 2.1.21, KSP 2.1.21-2.0.2,
Compose BOM 2025.06.01, Hilt 2.56.2, Room 2.7.2, Navigation 2.9.0, Lifecycle 2.9.1, DataStore 1.1.7,
kotlinx.serialization 1.8.1, Coroutines 1.10.2. If the first sync reports an incompatibility, bump AGP/Kotlin/KSP
together; do **not** lower `targetSdk`.

Signing: `keystore/keystore.properties` + `keystore/cwacg-dev-release.jks` (development key generated for this
private prototype; gitignored). Without them release builds are unsigned. Generate your own key before publishing.

## Project layout

```
app/                    Hilt application, MainActivity, navigation, locale switching, manifest, icons, splash
core/model/             catalogue types + JSON import (pure Kotlin)
engine/                 deterministic rules engine, projections, AI (pure Kotlin) + tests
core/domain/            repository interfaces, use cases (pure Kotlin)
core/data/              Room (matches, actions, summaries), DataStore settings, asset catalogue, Hilt modules
core/designsystem/      theme, components, code-drawn cards & backs, generated artwork, RU/EN/UK strings
feature/menu|game|archive  screens + ViewModels
design-sources/         v7 SVG scenes and original JSON (developer kit only; never packaged)
tools/                  svg_to_kotlin.py, artwork QA, strings generator, offline engine check
docs/                   RULES_MATRIX, IMPLEMENTATION_STATUS, TEST_REPORT, SCREENS, ARTWORK_RENDERERS, CORRECTIONS
store/                  512×512 store icon (from branding/)
```

## Key design points
- **Engine**: `GameEngine.newGame / legalActions / reduce / project`. Illegal commands are rejected without changing
  state. SplitMix64 RNG state lives in `GameState`; a match is reproducible from seed + command log. Every pending
  decision is part of the persisted state.
- **Hidden information**: the UI and the AI only receive `PlayerView`; Agent X, deck order, Media/Analyst/Space Race
  peeks and private log lines are visible only to their owner. Hotseat uses a neutral hand-over screen, hides the
  board when the app goes to background and sets `FLAG_SECURE`.
- **Cards**: 57 faces + 4 backs drawn entirely in code (Compose Canvas paths compiled from the v7 SVGs by
  `tools/svg_to_kotlin.py`, Compose `Text` for all labels), fixed 5:7 grid 7/32/10/32/12/7 %. No scans, SVG, HTML or
  card bitmaps are packaged.
- **AI**: Easy (weighted random), Normal/Hard (Monte-Carlo over determinised hidden information sampled from the
  player view; no access to the real hidden state).

## Tests
Engine: `FlowTest`, `GroupPowersTest`, `CeaseFireTest`, `AgentTest`, `EventTest`, `EdgeCaseTest`, `PropertyTest`,
`AiTest`; model: `CatalogTest`; domain: `StatisticsTest`; design system: `CardArtworkRegistryTest`,
`CardRenderingTest` (instrumented); data: `MatchRepositoryTest` (instrumented); app: `MainFlowTest` (instrumented).
What has actually been executed is listed in `docs/TEST_REPORT.md`.

## Known limitations
See `docs/IMPLEMENTATION_STATUS.md` (rules open items, partial animations, no audio, development signing key,
Korea/Congo flag review).
# cold-war-card-game-android
