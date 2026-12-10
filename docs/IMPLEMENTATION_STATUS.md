# Implementation status

Updated: 2026-12-10.

| Milestone | Scope | Status |
|---|---|---|
| P0 | Environment audit, source integrity (SHA-256), catalogue checks, rulebook review, rules matrix, corrections log | ✅ Done. Blocker recorded: no Android SDK and no Maven/Google repositories reachable from the build VM. FAQ review pending. |
| P1 | Gradle multi-module skeleton, catalogue import, pure deterministic Kotlin engine, phase/card tests | ✅ Engine complete and **tested (65 tests, offline)**. Gradle build not yet executed. |
| P2 | Full hotseat match, Room persistence after every command, migrations/corruption handling, privacy | ✅ Code written (Room entities/DAO with transactions, DataStore, hotseat curtain, FLAG_SECURE, background hiding). ⚠ not compiled/run. |
| P3 | Design system, code-drawn cards (57 faces + 4 backs), all game screens, archive | ✅ Code written; artwork converter verified pixel-exact; 56 states mapped (`SCREENS.md`, 5 compact 🟨). ⚠ not compiled/run. |
| P4 | AI (Easy/Normal/Hard), tutorial, settings, statistics, achievements, RU/EN/UK | ✅ AI tested offline; UI code written; strings generated & checked. ⚠ UI not compiled/run. |
| P5 | Integration tests, visual QA, APK/AAB, report | 🟥 **Blocked**: APK/AAB not built (no SDK / repositories). Tests and scripts are ready (`scripts/build_all.sh`). |

## Architecture
Single Gradle module `:app` (owner decision 2026-12-10, replacing the eight-module list of ANDROID_REQUIREMENTS §3).
Clean-Architecture layers are packages: pure Kotlin `core.model`, `core.domain`, `engine` (+ `engine.ai`);
Android `core.data`, `core.designsystem`, `feature.menu|game|archive`, `navigation`. `ArchitectureTest` fails the
build if the pure packages import Android, AndroidX, Dagger/Hilt or the UI/data packages. UI receives `PlayerView`
projections only; commands are serialised by a `Mutex` in `GameViewModel` and persisted before publication.

## Known limitations
- Android modules not yet compiled (see TEST_REPORT). Library versions in `gradle/libs.versions.toml` were chosen
  for mutual compatibility as of mid-2026 and may need a bump on first sync.
- Rules: see RULES_MATRIX open items (FAQ, numeric audit, 🟨 interpretations, 🟥 fallbacks).
- Animations for discard / agent reveal / score change, drag-and-drop reorder and a two-pane tablet layout are not
  implemented (flip and mobilize are).
- No audio assets (no licensed material); the Sound/Music settings are hidden (`FeatureFlags.AUDIO_ENABLED = false`),
  the stored preferences and strings are kept for later.
- Languages: RU (default), EN, UK, FR, DE. FR/DE (UI strings and card texts) were added 2026-12-10 as draft
  translations of the EN text; native-speaker review is recommended before release.
- Hotseat mode is implemented but hidden (`FeatureFlags.HOTSEAT_ENABLED = false`, owner decision 2026-12-10):
  only Solo vs AI can be started; "New game" opens directly on the difficulty step.
- Oswald font not bundled (licence not verified) → system condensed font.
- Flags of Korea and Congo are illustrative (HISTORICAL_FLAG_NOTES.md) and must be reviewed before release.
- Release signing uses a development keystore (`keystore/`) — replace before publishing.
