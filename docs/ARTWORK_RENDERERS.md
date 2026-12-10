# Card artwork: ID → Kotlin renderer table and visual QA (v8 contract)

All 57 card faces are drawn by Kotlin code; the four shared backs are drawn by `CardBackFace` in
`app/src/main/kotlin/com/arpk/cwacg/core/designsystem/card/GameCard.kt` (emblem paths transcribed by hand from the v7 HTML reference).
Text on cards is Compose `Text`, never part of the drawing.

## Pipeline
1. `tools/svg_to_kotlin.py` (deterministic, run at development time) reads `design-sources/artwork/<id>.svg`.
2. It validates the supported subset (rect, circle, path M/L/H/V/Q/T/A/Z, `g transform="translate() scale()"`,
   the vertical `sky` gradient and the `grain` hatch pattern) and **aborts on anything else**.
3. Group transforms are pre-applied, H/V/T are expanded, arcs become cubic Béziers.
4. Output: `generated/Scenes*.kt` — one function per ID with `SceneBuilder` calls (absolute `MLQCZ` command strings
   + float arrays), and `SceneTable.kt` — the exhaustive 57-entry map. No SVG text, no path-string parsing.
5. Runtime: `CardArtworkRegistry.scene(id)` builds Compose `Path` objects once (bounded LRU cache, 24 scenes) and
   `Modifier.cardArtwork(id)` draws them with `drawWithCache` (object-fit: cover, like the HTML reference).
   An unknown ID throws — there is no generic fallback (unit test `CardArtworkRegistryTest`).

## Fidelity check (actually executed)
`tools/qa_replay_artwork.py`: the generated commands were re-emitted as SVG and rasterised with `rsvg-convert` at 640×340, then
compared pixel by pixel with the original SVG rasterised the same way.

| Result | Value |
|---|---|
| Scenes compared | 57 / 57 |
| Worst mean absolute difference (0–255) | 0.0012 (arc → cubic approximation in `obj_korea`, `obj_greece`) |
| Pixels differing by more than 32 in any channel | 0.000 % for every scene |

This verifies the converter; on-device screenshots of the Compose rendering at 320/360/600 dp in EN/RU/UK are
produced by `CardRenderingTest` (instrumented) and have **not** been run yet (no emulator in the build environment).

## Table
| ID | Kotlin renderer | Source file | Vector ops |
|---|---|---|---|
| cia_1 | `scene_cia_1()` | ScenesCia.kt | 65 |
| cia_2 | `scene_cia_2()` | ScenesCia.kt | 17 |
| cia_3 | `scene_cia_3()` | ScenesCia.kt | 27 |
| cia_4 | `scene_cia_4()` | ScenesCia.kt | 19 |
| cia_5 | `scene_cia_5()` | ScenesCia.kt | 16 |
| cia_6 | `scene_cia_6()` | ScenesCia.kt | 16 |
| economic_1 | `scene_economic_1()` | ScenesEconomic.kt | 17 |
| economic_2 | `scene_economic_2()` | ScenesEconomic.kt | 28 |
| economic_3 | `scene_economic_3()` | ScenesEconomic.kt | 27 |
| economic_4 | `scene_economic_4()` | ScenesEconomic.kt | 132 |
| economic_5 | `scene_economic_5()` | ScenesEconomic.kt | 22 |
| economic_6 | `scene_economic_6()` | ScenesEconomic.kt | 20 |
| event_live_benefit | `scene_event_live_benefit()` | ScenesEvent.kt | 29 |
| event_nobel_peace_prize | `scene_event_nobel_peace_prize()` | ScenesEvent.kt | 16 |
| event_nuclear_escalation | `scene_event_nuclear_escalation()` | ScenesEvent.kt | 7 |
| event_olympic_games | `scene_event_olympic_games()` | ScenesEvent.kt | 10 |
| event_space_race | `scene_event_space_race()` | ScenesEvent.kt | 9 |
| event_summit_meeting | `scene_event_summit_meeting()` | ScenesEvent.kt | 25 |
| kgb_1 | `scene_kgb_1()` | ScenesKgb.kt | 17 |
| kgb_2 | `scene_kgb_2()` | ScenesKgb.kt | 20 |
| kgb_3 | `scene_kgb_3()` | ScenesKgb.kt | 18 |
| kgb_4 | `scene_kgb_4()` | ScenesKgb.kt | 20 |
| kgb_5 | `scene_kgb_5()` | ScenesKgb.kt | 18 |
| kgb_6 | `scene_kgb_6()` | ScenesKgb.kt | 18 |
| media_1 | `scene_media_1()` | ScenesMedia.kt | 17 |
| media_2 | `scene_media_2()` | ScenesMedia.kt | 34 |
| media_3 | `scene_media_3()` | ScenesMedia.kt | 18 |
| media_4 | `scene_media_4()` | ScenesMedia.kt | 21 |
| media_5 | `scene_media_5()` | ScenesMedia.kt | 19 |
| media_6 | `scene_media_6()` | ScenesMedia.kt | 19 |
| military_1 | `scene_military_1()` | ScenesMilitary.kt | 20 |
| military_2 | `scene_military_2()` | ScenesMilitary.kt | 37 |
| military_3 | `scene_military_3()` | ScenesMilitary.kt | 16 |
| military_4 | `scene_military_4()` | ScenesMilitary.kt | 17 |
| military_5 | `scene_military_5()` | ScenesMilitary.kt | 37 |
| military_6 | `scene_military_6()` | ScenesMilitary.kt | 21 |
| obj_afghanistan | `scene_obj_afghanistan()` | ScenesObj.kt | 32 |
| obj_angola | `scene_obj_angola()` | ScenesObj.kt | 17 |
| obj_chile | `scene_obj_chile()` | ScenesObj.kt | 13 |
| obj_congo | `scene_obj_congo()` | ScenesObj.kt | 22 |
| obj_cuba | `scene_obj_cuba()` | ScenesObj.kt | 147 |
| obj_czechoslovakia | `scene_obj_czechoslovakia()` | ScenesObj.kt | 95 |
| obj_egypt | `scene_obj_egypt()` | ScenesObj.kt | 15 |
| obj_greece | `scene_obj_greece()` | ScenesObj.kt | 26 |
| obj_honduras | `scene_obj_honduras()` | ScenesObj.kt | 16 |
| obj_iran | `scene_obj_iran()` | ScenesObj.kt | 18 |
| obj_korea | `scene_obj_korea()` | ScenesObj.kt | 24 |
| obj_libya | `scene_obj_libya()` | ScenesObj.kt | 14 |
| obj_panama | `scene_obj_panama()` | ScenesObj.kt | 14 |
| obj_turkey | `scene_obj_turkey()` | ScenesObj.kt | 14 |
| obj_vietnam | `scene_obj_vietnam()` | ScenesObj.kt | 22 |
| political_1 | `scene_political_1()` | ScenesPolitical.kt | 27 |
| political_2 | `scene_political_2()` | ScenesPolitical.kt | 37 |
| political_3 | `scene_political_3()` | ScenesPolitical.kt | 17 |
| political_4 | `scene_political_4()` | ScenesPolitical.kt | 16 |
| political_5 | `scene_political_5()` | ScenesPolitical.kt | 28 |
| political_6 | `scene_political_6()` | ScenesPolitical.kt | 17 |

## Backs
| Back | Colour | Emblem (from card_preview.html v7) |
|---|---|---|
| CIA | #365E85 | eight-point compass star |
| KGB | #873E38 | shield |
| GROUP | #53634D | three arched silhouettes |
| OBJECTIVE | #66543A | globe meridians |

Backs receive only the deck kind (never a card ID), so all backs of one deck are pixel-identical and cannot leak
hidden information; their semantics read only "Classified <deck>".
