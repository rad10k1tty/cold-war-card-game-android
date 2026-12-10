# Rules matrix — Cold War: CIA vs KGB (package `com.arpk.cwacg.engine`)

**Sources.**
- [R] Official rulebook, https://board-game-rules.com/wp-content/uploads/2025/01/cold-war-cia-vs-kgb_Official-Rules.pdf
  (fetched 2026-12-10; page numbers are the printed pages as extracted from the text, ±1 page).
- [V6] `card_localizations.json` V6 paraphrased card texts + README "Rules implementation contract" / FAQ notes
  supplied with the hand-off.
- The FFG revised rulebook / FAQ PDF (`images-cdn.fantasyflightgames.com/...cw02_coldwar_rulebook_low_res.pdf`) was
  **not** reviewed in this pass; the README FAQ notes were used where cited. **This is not a certified rules
  implementation.** Full FAQ verification and per-card numeric/bias audit against the scans remain open (see end).

Status legend: ✅ implemented per source · 🟨 implemented, source ambiguous → documented interpretation ·
🟥 not covered by the source → engine fallback (never presented as an official rule).

| ID | Rule | Source | Conditions / effect / exceptions | Status | Test |
|---|---|---|---|---|---|
| RM-01 | Objective deck shuffled facedown; 15 nations + 6 events | R p.3 | 21 cards; seeded RNG (`Rng`, SplitMix64) | ✅ | `FlowTest.newGameStartsInBriefing…`, `CatalogTest` |
| RM-02 | Group deck shuffled | R p.3 | 24 groups | ✅ | `FlowTest` |
| RM-03 | Each side: 6 agents in HQ | R p.3 | statuses AVAILABLE/ASSIGNED/LEAVE/TERMINATED centralised in engine | ✅ | `PropertyTest` (6 agents, ≤1 assigned) |
| RM-10 | Six phases per round, both players finish a phase before the next | R p.4 | `Step` state machine; `advance()` runs automatic steps | ✅ | `FlowTest.fullRound…` |
| RM-11 | Balance token: lowest VP; tie → loser of previous cease-fire; both disorder last turn → token stays; turn one random | R pp.4–5 | "loser" = side that did not place the domination token; if no token was placed for another reason the token stays (🟥 RM-93) | ✅ | `CeaseFireTest.scoreTieGivesBalance…`, `…bothDisorderKeepsBalance…`, `FlowTest.fullRound…` |
| RM-12 | Discard returned and group deck shuffled; skipped on turn one | R p.5 | | ✅ | `FlowTest.fullRound…` |
| RM-13 | Successful Analyst: owner inspects top 3 groups after the shuffle and reorders | R p.5, p.12 | fewer than 3 cards → all remaining; empty deck → effect lapses | ✅ | `AgentTest.analystReorders…` |
| RM-14 | Balance holder chooses who acts first in the influence struggle | R p.5 | | ✅ | `FlowTest.onlyBalanceHolderMayChooseFirst…` |
| RM-40 | Planning: secret Agent X from HQ; on-leave and terminated unavailable | R pp.5–6 | `ChooseAgent` per side; projection hides choice | ✅ | `FlowTest.agentsOnLeaveSkip…`, `PropertyTest.projectionNeverLeaks…` |
| RM-41 | Double-Agent intel: owner may see opponent's Agent X before choosing | R p.6, p.12 | engine orders planning so the opponent chooses first; intel holder's view reveals it | ✅ | `AgentTest.nonDominantDoubleAgentGrantsIntel…` |
| RM-42 | After both choose, agents on leave return to HQ | R p.6 | includes agents sent on leave by a Double Agent | ✅ | `FlowTest.agentsOnLeaveSkip…` |
| RM-20 | Recruit top group, ready state; never exceed objective population | R p.6–7 | also applies to Media and Live Benefit recruiting | ✅ | `GroupPowersTest.recruitTakesTop…`, `…mediaRecruitNotOffered…`, `EventTest.liveBenefitRespectsPopulation` |
| RM-21 | Ready and mobilized groups both count toward influence | R p.7 | | ✅ | `GroupPowersTest.militaryDestroys…` |
| RM-22 | A player with no groups must recruit (cannot activate or pass) | R p.6 | if the group deck is empty he may pass (🟥 RM-90). Live Benefit / Summit remain available (🟨) | ✅/🟨 | `GroupPowersTest.playerWithoutGroupsMustRecruit`, `…withoutGroupsAndEmptyDeckPass…` |
| RM-23 | Activation mobilizes a ready group; mobilized cannot be activated until readied (only Economic readies) | R p.7 | engine requires at least one legal target to activate (🟨: the rulebook does not say whether a power may be "wasted") | ✅/🟨 | `GroupPowersTest.mobilizedGroupCannotBeActivatedAgain` |
| RM-24 | Groups moved between players keep their state | R p.7 | | ✅ | `GroupPowersTest.politicalMovesGroupKeepingState…` |
| RM-25 | Pass is not permanent; two consecutive passes end the phase; any non-pass action resets the counter | R p.10 | Summit Meeting does not reset the counter (it is not a turn action, see RM-75) | ✅ | `FlowTest.twoConsecutivePasses…`, `…passingIsNotPermanent` |
| RM-26 | Players may keep acting while over stability; disorder checked only at cease-fire | R p.10; FAQ (README) | | ✅ | `GroupPowersTest.mayKeepActingWhileOverStability`, `CeaseFireTest.disorderIsCheckedOnlyAtCeaseFire` |
| RM-30 | Military: destroy any other group in play on either side, never itself; to faceup discard | R p.8 | | ✅ | `GroupPowersTest.militaryDestroys…` |
| RM-31 | Political: move another group to the other side. Illegal if receiver over population, or if it would push the opponent over stability / opponent already over. Taking a group even if that puts the mover over stability is legal | R p.8 | | ✅ | `GroupPowersTest.political*` (3 tests) |
| RM-32 | Economic: switch another non-economic card's state; mobilizing this way does not trigger its power | R p.9 | either side | ✅ | `GroupPowersTest.economicToggles…` |
| RM-33 | Media: look at top group, then discard / recruit / leave on top | R p.9 | private to the owner (projection); requires a non-empty deck | ✅ | `GroupPowersTest.mediaInspects…` |
| RM-50 | Cease-fire: highest influence ≤ stability places domination token (equal to stability is valid) | R p.11 | | ✅ | `CeaseFireTest.higherValidInfluenceWins`, `…equalToStabilityIsValid` |
| RM-51 | Tie: bias order, compare the single strongest group of each category; skip a category neither has | R p.11 | if one side has a category and the other does not, the side having it wins that comparison | ✅ | `CeaseFireTest.tieUses…`, `…tieSkipsCategory…` |
| RM-52 | One side in disorder: its Agent X revealed and terminated (Deputy returns to HQ); opponent claims immediately regardless of own agent | R p.11 | opponent is the token holder for agent effects | ✅ | `CeaseFireTest.singleDisorder…`, `…deputyDirectorSurvives…` |
| RM-53 | Both in disorder: both agents terminated (Deputy excepted), objective to bottom facedown, unclaimed | R p.11 | | ✅ | `CeaseFireTest.bothDisorder…` |
| RM-55 | Debriefing: reveal surviving Agents X; terminated agents do not resolve; the non-disorder side still resolves | R p.11 | the disorder side's agent never resolves (also when saved by Nobel 🟨) | ✅ | `AgentTest.assassinHasNoEffectAfterCivilDisorderClaim` |
| RM-56 | Resolution in initiative order 1→6 | R p.11 | same initiative: pair rules RM-59/61; otherwise order irrelevant (CIA first for determinism) | ✅ | `AgentTest` |
| RM-57 | Master Spy (1): side that did not place the token claims; no effect if claimed through disorder | R p.11; V6 | no token placed (RM-93) → no effect | ✅ | `AgentTest.masterSpyGives…` |
| RM-58 | Deputy Director (2): no effect on claim; never terminated, never on leave | R p.11 | | ✅ | `AgentTest.deputyDirectorHasNoEffect…`, `…assassinCannotTerminateDeputy…` |
| RM-59 | Double Agent (3): dominant → one opponent HQ agent on leave; otherwise intel next planning (survives later termination); two DAs → only dominant acts | R p.12; V6; CLAUDE.md V6 | no HQ agent available → no effect | ✅ | `AgentTest.dominantDoubleAgent…`, `…nonDominant…`, `…mirroredDoubleAgents…` |
| RM-61 | Analyst (4): reorder top 3 at next briefing; two Analysts → only non-dominant acts | R p.12; V6 | no token placed → both act (🟨) | ✅ | `AgentTest.analyst…`, `…mirroredAnalysts…` |
| RM-62 | Assassin (5): if dominant, enemy Agent X terminated (not Deputy) and unclaimed objective to bottom; no effect after disorder claim | R p.12; V6; FAQ (README): already-claimed objective is not redirected | if Master Spy already gave the objective away, the agent is still terminated but the objective stays claimed (🟨 per FAQ note) | ✅/🟨 | `AgentTest.dominantAssassin…`, `…assassinCannotTerminateDeputy`, `…assassinCannotRedirect…`, `…assassinHasNoEffectAfterCivilDisorderClaim`, `…nonDominantAssassin…` |
| RM-63 | Director (6): if dominant, wins an additional objective | R p.13; V6 ("bottom objective card") | takes the bottom card of the objective deck; empty deck → no effect | ✅ | `AgentTest.dominantDirectorClaims…` |
| RM-64 | After agents, unclaimed objective goes to the token holder | R p.13 | | ✅ | `FlowTest.fullRound…` |
| RM-65 | Détente: Agents X on leave, unless terminated or Deputy (to HQ) | R p.14 | | ✅ | `FlowTest.fullRound…`, `AgentTest.deputy…` |
| RM-66 | Détente: all groups to discard; update scores | R p.14 | score is always derived from captured cards | ✅ | `FlowTest.fullRound…` |
| RM-70 | Events: claimed like objectives, optional ability in the printed phase, use discards permanently and deducts VP; multiple discards ordered by user | R pp.14–15; CLAUDE.md V6 | | ✅ | `EventTest` (all) |
| RM-71 | Nobel Peace Prize (cease-fire): when you cause disorder, Agent X goes on leave instead of terminated | V6 + event scan per hand-off | offered only if the agent would actually be terminated (not Deputy) | ✅ | `EventTest.nobel*` |
| RM-72 | Olympic Games (détente): restore a terminated agent on leave | V6 | offered only if a terminated agent exists | ✅ | `EventTest.olympicGames…` |
| RM-73 | Live Benefit (influence, instead of action): recruit top discard within population | V6; R p.7 mentions population exception | | ✅ | `EventTest.liveBenefit*` |
| RM-74 | Space Race (détente): inspect next three objectives and return them in any order | V6 | declining keeps the event | ✅ | `EventTest.spaceRace…` |
| RM-75 | Summit Meeting (influence): reveal opponent's Agent X | V6 | 🟨 the text does not say "instead of your action": implemented as a free announcement during your own turn; reveal is private to the user | 🟨 | `EventTest.summitMeeting…` |
| RM-76 | Nuclear Escalation (influence, instead of action): discard every military group in play in a chosen order | V6; R p.15 | requires ≥1 military group in play; not usable when obliged to recruit (🟨) | ✅/🟨 | `EventTest.nuclearEscalation…` |
| RM-80 | Victory: first with ≥100 VP at détente; both ≥100 → higher wins | R p.14 | | ✅ | `PropertyTest`, `AiTest` |
| RM-81 | Tie ≥100 → extra rounds until a leader at détente | R p.14 | UI shows "extended match" banner | ✅ | `PropertyTest` (random games) |
| RM-90 | Group deck empty | — (R: "not covered") | 🟥 Recruit and Media become illegal; a player without groups may pass; no deadlock | 🟥 | `GroupPowersTest.withoutGroupsAndEmptyDeckPass…`, `PropertyTest` |
| RM-91 | Objective deck exhausted at briefing | — (R: "not covered") | 🟥 match ends; higher score wins, equal = draw; result screen says it is an engine decision | 🟥 | `PropertyTest.randomGames…` |
| RM-92 | A side has no available agent at planning | — | 🟥 that side plays the round without Agent X | 🟥 | `FlowTest.noAgentXWhenAllUnavailable…` |
| RM-93 | Influence tie that bias cannot break (both sides without groups) | — | 🟥 no token placed; objective to bottom; balance token stays | 🟥 | `PropertyTest` |

## Open items (blocking a "certified" claim)
1. FFG FAQ / revised-rulebook PDF not reviewed in this pass.
2. Per-card stability / population / VP / bias values were not re-audited against the scans (`assets/*.webp` were
   not opened; IDs and values are used exactly as supplied in `cards.json`).
3. Interpretations 🟨 (RM-22 events while obliged to recruit, RM-23 activation without target, RM-55 Nobel-saved
   agent, RM-61 analysts without token, RM-62 assassin after Master Spy, RM-75 Summit Meeting timing, RM-76) need
   confirmation from the FAQ.
4. Fallbacks 🟥 RM-90…93 are engine decisions for cases the rulebook does not describe.
