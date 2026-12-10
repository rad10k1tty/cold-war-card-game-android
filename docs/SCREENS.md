# UI_UX_SPEC §8 — 56 states → implementation

Legend: ✅ implemented · 🟨 implemented in a compact form (see note). Everything is native Compose, no WebView.
"Sheet" = full-width dialog (`GameSheet`); mandatory decisions cannot be dismissed with Back but can be minimised
("Board") to inspect the table, then reopened.

| ID | State | Where | Status |
|---|---|---|---|
| 01 | Splash | Android SplashScreen API (`Theme.ColdWar.Splash`, provided brand mark) → `StartupRoute` (catalog import + validation, DB open, error + retry) | ✅ |
| 02 | Home | `HomeRoute` — continue, new, saves, archive, tutorial, rules, stats, achievements, history, settings, about, exit (button and system Back, both with confirmation); content centred on screen; compact layout fits a ~680 dp screen without scrolling (scrolls instead of clipping on smaller screens or large font scale) | ✅ |
| 03 | First launch | `FirstLaunchRoute` — language + 3 intro pages, skip | ✅ |
| 04–07 | Mode / Difficulty / Faction / Match setup | `NewGameRoute` wizard. With `FeatureFlags.HOTSEAT_ENABLED = false` (current) the mode step (04) is skipped: 3 steps — difficulty, faction (incl. random), summary + confirm. With the flag on: 4 steps, difficulty skipped for hotseat | ✅ |
| 08 | Saved games | `SavedGamesRoute` — continue, delete with confirmation, corrupted saves flagged | ✅ |
| 09 | Briefing | Phase banner + objective strip (VP, stability, population, bias) + both scores; `ChooseFirstSheet` shows the objective card | ✅ |
| 10 | Agent selection | `AgentSelectionSheet` — 2×3 grid of code-drawn agents, status labels, description, secret assign | ✅ |
| 11 | Game board | `GameScreen` — score bar, objective, opponent board, deck/discard, own board, agents, fixed action bar | ✅ |
| 12 | Initiative | `ChooseFirstSheet` | ✅ |
| 13 | Assignment confirm | "Assign secretly" + note; hotseat curtain before the next private choice | ✅ |
| 14 | Recruit | Recruit button; card appears face-up. Back→face flip animation is used for Media inspection; not yet on plain Recruit | 🟨 |
| 15 | Group details | `CardDetailsSheet` (flip, pinch-zoom, full text, stats) + state on board (rotated 90° + "Mobilized" label) | ✅ |
| 16–18 | Military / Political / Economic target | `TargetSheet` — only legal targets, owner shown, influence forecast | ✅ |
| 19 | Media inspection | `MediaSheet` — private, recruit (with blocked reason) / discard / keep | ✅ |
| 20 | Disorder warning | Board warning when influence > stability (self and opponent), text not colour-only | ✅ |
| 21 | Pass | Consecutive-pass counter; confirmation when a pass would end the phase (setting) | ✅ |
| 22 | Cease-fire | `RoundReviewSheet` — influence vs stability, disorder, domination | ✅ |
| 23 | Agent reveal | `RoundReviewSheet` — revealed agents in initiative order | ✅ |
| 24 | Agent resolution | Review lines per effect + `AgentChoiceSheet` decisions | ✅ |
| 25 | Debriefing | Review: recipient / objective returned / Director bonus | ✅ |
| 26 | Détente | Olympic / Space Race sheets, détente log lines; no separate détente summary screen | 🟨 |
| 27 | Match result | `MatchResultScreen` — winner/defeat/draw, reason, scores, history, new game / home | ✅ |
| 28 | Pause | `PauseDialog` — continue, rules, settings, exit (autosaved) | ✅ |
| 29 | Log | `LogSheet` — public + own private entries (🔒), grouped by round | ✅ |
| 30 | HQ | `HeadquartersSheet` — own statuses, opponent's public statuses only, pending Analyst/DA intel | ✅ |
| 31 | Archive | `ArchiveRoute` — 57 cards, 9 filters, search, LazyVerticalGrid | ✅ |
| 32 | Card details | `CardDetailsSheet` | ✅ |
| 33 | World situation | `CapturedSheet` — nations and events separately, spent events | ✅ |
| 34 | Statistics | `StatisticsRoute` | ✅ |
| 35 | Rulebook | `RulebookRoute` — 13 sections incl. example and verification status, search | ✅ |
| 36 | Tutorial | `TutorialRoute` → real engine match vs Easy AI (fixed seed) with contextual hints per decision | ✅ |
| 37 | Settings | `SettingsRoute` — language, reduced motion, pass confirmation, tips. Hidden by feature flags: Sound/Music (`AUDIO_ENABLED`), hotseat privacy (`HOTSEAT_ENABLED`) | ✅ |
| 38 | Achievements | `AchievementsRoute` (local, no balance impact) | ✅ |
| 39 | History | `SavedGamesRoute(finishedOnly)` → opens the result report | ✅ |
| 40 | About | `AboutRoute` — version, package, credits, licences, rules status | ✅ |
| 41 | Strategic assets | `StrategicAssetsSheet` — captured events, availability now, forecast | ✅ |
| 42 | Event activation | Assets sheet / Nobel option sheet | ✅ |
| 43 | Event cost | Confirmation dialog with VP loss | ✅ |
| 44 | Analyst intelligence | `ReorderSheet` (private) | ✅ |
| 45 | Deck reorder | `ReorderSheet` with up/down buttons (accessible). Drag-and-drop not implemented | 🟨 |
| 46 | Double Agent decision | `AgentChoiceSheet` | ✅ |
| 47 | Enemy agent intelligence | Intel banner in agent selection, revealed card in agent row, private log | ✅ |
| 48 | Forced leave | Double Agent sheet → status update | ✅ |
| 49 | Termination | Review card label "Eliminated" + log line with cause | ✅ |
| 50 | Immunity | Log/review line "immune, returns to HQ" (no separate explanation screen) | 🟨 |
| 51 | Bias resolution | Review shows the deciding category (no full side-by-side comparison table) | 🟨 |
| 52 | Additional objective | Review line (Director) | ✅ |
| 53 | Objective return | Review line "returns to the bottom" | ✅ |
| 54 | Captured objectives | `CapturedSheet` with VP totals | ✅ |
| 55 | Hotseat privacy (mode currently hidden by `FeatureFlags.HOTSEAT_ENABLED`) | `HotseatCurtain` on every change of acting side, on resume and on ON_STOP; `FLAG_SECURE` | ✅ |
| 56 | Extended match | Banner + log entry | ✅ |

Not yet implemented from §7: animations for card movement to discard, agent reveal and score change (flip 300 ms and
mobilize 90° are implemented and honour reduced motion); a dedicated two-pane tablet layout (tablets get larger
cards and wider sheets only).
