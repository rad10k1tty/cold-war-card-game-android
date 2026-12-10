# Cold War — CIA vs KGB (Android)

Native offline Android adaptation of the two-player card game. Kotlin, Jetpack Compose (Material 3, custom theme),
MVVM + Clean Architecture, Hilt, Coroutines/Flow, Room, DataStore, kotlinx.serialization, Navigation Compose.

| | |
|---|---|
| App name (launcher label) | **Cold War: CIA vs KGB** (owner decision 2026-12-10; replaces "Cold War" from ANDROID_REQUIREMENTS) |
| applicationId / namespace | `com.arpk.cwacg` |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 |
| Gradle modules | one: `:app` (layers separated by packages) |
| Languages | Русский (default), English, Українська, Français, Deutsch — switchable in-app without restart |
| Modes | Solo vs AI (Easy / Normal / Hard). Hotseat is implemented but switched off (`FeatureFlags.HOTSEAT_ENABLED`) |
| Network | none — no `INTERNET` permission |

> **Status:** the rules engine is complete and tested (65 tests, run offline). The Android code has **not yet been
> compiled**, and APK/AAB were **not built** in the hand-off environment (no Android SDK; Google Maven, Maven
> Central and the Gradle Plugin Portal were blocked). Expect possible compilation fixes on the first build.
> Details: `docs/TEST_REPORT.md`, `docs/IMPLEMENTATION_STATUS.md`.

## Build

Requirements: JDK 17 or newer, Android SDK with platform 36 and build-tools, internet access to Google Maven,
Maven Central and the Gradle Plugin Portal for the first sync.

```bash
chmod +x gradlew scripts/build_all.sh tools/offline_engine_check.sh
echo "sdk.dir=$HOME/Android/Sdk" > local.properties     # or set ANDROID_HOME

./scripts/build_all.sh                  # unit tests, lint, debug + release APK, release AAB, packaging check → dist/
WITH_DEVICE=1 ./scripts/build_all.sh    # + instrumented tests on an attached emulator/device
```

| Task | Command | Output |
|---|---|---|
| Unit tests (engine, rules, AI, catalogue, architecture) | `./gradlew :app:testDebugUnitTest` | `app/build/reports/tests/` |
| Lint | `./gradlew lint` | `app/build/reports/lint-results-debug.html` |
| Debug APK | `./gradlew assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK (dev key) | `./gradlew assembleRelease` | `app/build/outputs/apk/release/app-release.apk` |
| Release AAB | `./gradlew bundleRelease` | `app/build/outputs/bundle/release/app-release.aab` |
| No card graphics packaged | `./gradlew :app:verifyNoCardImages` | `app/build/reports/verifyNoCardImages.txt` |
| Instrumented tests | `./gradlew connectedDebugAndroidTest` | Room, card rendering (PNG captures), UI flow |
| Engine without Android SDK | `tools/offline_engine_check.sh` | 65 JUnit tests with the compiler bundled in Gradle |

Tool versions (`gradle/libs.versions.toml`): Gradle 8.14.3 (wrapper), AGP 8.12.0, Kotlin 2.1.21, KSP 2.1.21-2.0.2,
Compose BOM 2025.06.01, Hilt 2.56.2, Room 2.7.2, Navigation 2.9.0, Lifecycle 2.9.1, DataStore 1.1.7,
kotlinx.serialization 1.8.1, Coroutines 1.10.2. If the first sync reports an incompatibility, bump AGP/Kotlin/KSP
together; do **not** lower `targetSdk`.

## CI/CD (GitHub Actions)

Workflow: `.github/workflows/android.yml`.

| Trigger | What runs |
|---|---|
| push to `main`/`master`, pull request | unit tests, lint, debug APK, release APK + AAB, `verifyNoCardImages` |
| Actions → **Android CI** → *Run workflow* | the same; tick *instrumented* to also run `connectedDebugAndroidTest` on an API 34 emulator |
| tag `v*` (e.g. `git tag v1.0.0 && git push origin v1.0.0`) | the same + a **draft** GitHub Release with the APK/AAB attached (you publish it manually) |

Results: *Actions → run → Artifacts* — `coldwar-build-<sha>` (APKs, AAB, `SHA256SUMS.txt`) and `reports-<sha>`
(unit test and lint reports).

Release signing in CI comes from repository secrets (*Settings → Secrets and variables → Actions*):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 keystore/cwacg-dev-release.jks` (macOS: `base64 -i keystore/cwacg-dev-release.jks`) |
| `KEYSTORE_PASSWORD` | `storePassword` from `keystore/keystore.properties` |
| `KEY_ALIAS` | `keyAlias` (`cwacg`) |
| `KEY_PASSWORD` | `keyPassword` |

Without the secrets the workflow still succeeds, but the release APK/AAB are unsigned. The keystore itself is
gitignored and never committed. `gradlew` is made executable by the workflow; locally you can also run
`git update-index --chmod=+x gradlew` once.

Signing: `keystore/keystore.properties` + `keystore/cwacg-dev-release.jks` — development key for this private
prototype (gitignored). Without them release builds are unsigned. Generate your own key before publishing.

## Project layout

```
app/
  build.gradle.kts            the only module
  src/main/kotlin/com/arpk/cwacg/
    ColdWarApplication.kt     Hilt application
    MainActivity.kt           splash, edge-to-edge, Compose host
    navigation/               NavHost, routes, in-app language switching
    core/model/               catalogue types, JSON import                 ┐ pure Kotlin:
    core/domain/              repository interfaces, use cases, models     │ no Android imports,
    engine/                   rules engine, state, actions, projection      │ enforced by
    engine/ai/                AI player, determinizer                      ┘ ArchitectureTest
    core/data/                Room (db/), repositories (repo/), Hilt modules (di/)
    core/designsystem/        theme/, component/, card/ (code-drawn cards), card/art/generated/ (57 scenes)
    feature/menu/             startup, home (with exit confirmation), setup, saves, settings, stats, rules, tutorial, about
    feature/game/             game board, decisions, round review, result, log
    feature/archive/          card archive
  src/main/res/               strings (RU default, values-en, -uk, -fr, -de), adaptive icon, splash, brand mark
  src/main/assets/catalog/    cards.json, card_artwork.json, card_localizations.json (data only)
  src/test/                   engine/rules/AI/property tests, catalogue, domain, artwork registry, architecture
  src/androidTest/            Room repository, card rendering capture, main UI flow
design-sources/               v7 SVG scenes + original JSON (developer kit, never packaged)
tools/                        svg_to_kotlin.py, qa_replay_artwork.py, gen_strings.py + strings_source.py,
                              offline_engine_check.sh
scripts/build_all.sh          full build/verification pipeline (local)
.github/workflows/android.yml CI/CD (GitHub Actions)
docs/                         RULES_MATRIX, IMPLEMENTATION_STATUS, TEST_REPORT, SCREENS, ARTWORK_RENDERERS, CORRECTIONS
keystore/                     development signing key (private)
store/                        512×512 store icon
```

Regenerating sources:
- card artwork: `python3 tools/svg_to_kotlin.py design-sources/artwork app/src/main/kotlin/com/arpk/cwacg/core/designsystem/card/art/generated`
- UI strings: edit `tools/strings_source.py` (RU/EN/UK) and `tools/strings_fr_de.py` (FR/DE), then
  `python3 tools/gen_strings.py` (fails on a missing key or mismatched placeholder)
- FR/DE card texts: edit `tools/card_texts_fr_de.py`, then `python3 tools/add_card_languages.py`

## Feature flags
`app/src/main/kotlin/com/arpk/cwacg/feature/menu/FeatureFlags.kt` — switching a flag hides only the UI entry points;
the code stays and is still tested.

| Flag | Value | Effect when `false` |
|---|---|---|
| `HOTSEAT_ENABLED` | `false` | "New game" starts with the AI difficulty (mode fixed to Solo vs AI); hotseat privacy setting and hotseat achievement hidden. Already saved hotseat matches can still be continued. |
| `AUDIO_ENABLED` | `false` | Settings "Sound" section hidden (no audio assets yet). |

## Key design points
- **Engine**: `GameEngine.newGame / legalActions / reduce / project`. Illegal commands are rejected without changing
  state. The SplitMix64 RNG state lives in `GameState`; a match is reproducible from seed + command log. Every
  pending decision is part of the persisted state (Room, one transaction per accepted command).
- **Hidden information**: UI and AI only receive `PlayerView`; Agent X, deck order, Media/Analyst/Space Race peeks
  and private log lines are visible only to their owner. Hotseat uses a neutral hand-over screen, hides the board
  when the app goes to background and sets `FLAG_SECURE`.
- **Cards**: 57 faces + 4 backs drawn entirely in code (Compose paths compiled from the v7 SVGs, Compose `Text` for
  all labels), fixed 5:7 grid 7/32/10/32/12/7 %. No scans, SVG, HTML or card bitmaps are packaged.
- **AI**: Easy (weighted random), Normal/Hard (Monte-Carlo over hidden information sampled from the player view;
  no access to the real hidden state).

## Tests
Unit (`app/src/test`): `FlowTest`, `GroupPowersTest`, `CeaseFireTest`, `AgentTest`, `EventTest`, `EdgeCaseTest`,
`PropertyTest`, `AiTest`, `CatalogTest`, `StatisticsTest`, `CardArtworkRegistryTest`, `ArchitectureTest`.
Instrumented (`app/src/androidTest`): `MatchRepositoryTest`, `CardRenderingTest`, `MainFlowTest`.
What has actually been executed is listed in `docs/TEST_REPORT.md`.

## Known limitations
- Android code not yet compiled; no APK/AAB produced yet.
- Rules: FAQ not reviewed, per-card numeric audit pending, some interpretations and engine fallbacks
  (`docs/RULES_MATRIX.md`).
- Not implemented: animations for discard / agent reveal / score change, drag-and-drop reorder, two-pane tablet
  layout. No audio yet: the Sound/Music settings are hidden (`FeatureFlags.AUDIO_ENABLED`).
  Oswald font not bundled.
- French and German texts (UI and cards) are draft translations: native-speaker review recommended.
- Korea/Congo flag variants need review; release signing uses a development key.
