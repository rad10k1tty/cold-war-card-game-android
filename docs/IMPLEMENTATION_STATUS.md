# Implementation status

Updated: 2026-12-10.

| Milestone | Scope | Status |
|---|---|---|
| P0 | Environment audit, source integrity (SHA-256), catalogue checks, rulebook review, rules matrix, corrections log | ✅ Done. Blocker recorded: no Android SDK and no Maven/Google repositories reachable from the build VM. FAQ review pending. |
| P1 | Gradle multi-module skeleton, catalogue import, pure deterministic Kotlin engine, phase/card tests | ✅ Engine complete and **tested (64 tests, offline)**. Gradle build not yet executed. |
| P2 | Full hotseat match, Room persistence after every command, migrations/corruption handling, privacy | ✅ Code written (Room entities/DAO with transactions, DataStore, hotseat curtain, FLAG_SECURE, background hiding). ⚠ not compiled/run. |
| P3 | Design system, code-drawn cards (57 faces + 4 backs), all game screens, archive | ✅ Code written; artwork converter verified pixel-exact; 56 states mapped (`SCREENS.md`, 5 compact 🟨). ⚠ not compiled/run. |
| P4 | AI (Easy/Normal/Hard), tutorial, settings, statistics, achievements, RU/EN/UK | ✅ AI tested offline; UI code written; strings generated & checked. ⚠ UI not compiled/run. |
| P5 | Integration tests, visual QA, APK/AAB, report | 🟥 **Blocked**: APK/AAB not built (no SDK / repositories). Tests and scripts are ready (`scripts/build_all.sh`). |

## Architecture
`:core:model` (pure Kotlin) · `:engine` (pure Kotlin: state, actions, reducer, projection, AI) ·
`:core:domain` (pure Kotlin: repositories, use cases) · `:core:data` (Room, DataStore, asset catalogue, Hilt) ·
`:core:designsystem` (theme, components, code-drawn cards, strings) · `:feature:menu` · `:feature:game` ·
`:feature:archive` · `:app` (Hilt application, activity, navigation, locale switching).
Dependencies point inwards; the engine has no Android, Compose, Room or Hilt dependency. UI receives `PlayerView`
projections only; commands are serialised by a `Mutex` in `GameViewModel` and persisted before publication.

## Known limitations
- Android modules not yet compiled (see TEST_REPORT). Library versions in `gradle/libs.versions.toml` were chosen
  for mutual compatibility as of mid-2026 and may need a bump on first sync.
- Rules: see RULES_MATRIX open items (FAQ, numeric audit, 🟨 interpretations, 🟥 fallbacks).
- Animations for discard / agent reveal / score change, drag-and-drop reorder and a two-pane tablet layout are not
  implemented (flip and mobilize are).
- No audio assets (no licensed material); sound/music switches only store the preference.
- Oswald font not bundled (licence not verified) → system condensed font.
- Flags of Korea and Congo are illustrative (HISTORICAL_FLAG_NOTES.md) and must be reviewed before release.
- Release signing uses a development keystore (`keystore/`) — replace before publishing.
