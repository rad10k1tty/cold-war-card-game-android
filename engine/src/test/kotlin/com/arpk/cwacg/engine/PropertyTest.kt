package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Side
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Thousands of random legal moves: card conservation, no negatives, no deadlocks, determinism, replay. */
class PropertyTest {
    private val e = TestSupport.engine
    private val catalog = TestSupport.catalog
    private val json = Json { encodeDefaults = true }

    private fun randomGame(seed: Long, maxActions: Int = 4000, check: (GameState) -> Unit = {}): Pair<GameState, List<GameAction>> {
        val rng = Rng(seed * 31 + 7)
        var s = e.newGame("p$seed", seed)
        val actions = mutableListOf<GameAction>()
        while (s.step != Step.GAME_OVER && actions.size < maxActions) {
            val p = s.current
            assertNotNull("No pending decision in ${s.step}", p)
            val actor = p!!.owner ?: Side.entries[rng.nextInt(2)]
            val legal = e.legalActions(s, actor)
            assertTrue("Deadlock: no legal action for $actor at ${s.step} $p", legal.isNotEmpty())
            val a = when {
                // bias random play towards finishing influence phases
                legal.any { it is GameAction.Pass } && rng.nextDouble() < 0.35 -> legal.first { it is GameAction.Pass }
                else -> rng.pick(legal)
            }
            val t = e.reduce(s, a)
            assertTrue("Legal action rejected: $a -> $t", t is Transition.Accepted)
            s = (t as Transition.Accepted).state
            actions += a
            check(s)
        }
        return s to actions
    }

    @Test
    fun randomGamesConserveCardsAndTerminate() {
        var finished = 0
        for (seed in 1L..120L) {
            val (end, actions) = randomGame(seed) { s ->
                assertZonesConsistent(s, catalog)
                for (side in Side.entries) {
                    assertTrue(e.score(s, side) >= 0)
                    assertTrue(e.influence(s, side) >= 0)
                    val st = s.side(side)
                    assertEquals(6, st.agents.size)
                    assertTrue(st.agents.values.count { it == AgentStatus.ASSIGNED } <= 1)
                    if (s.objectiveId != null && s.step == Step.INFLUENCE_TURNS) {
                        assertTrue(st.board.size <= catalog.objective(s.objectiveId!!).population)
                    }
                }
                assertTrue(s.consecutivePasses in 0..2)
            }
            if (end.step == Step.GAME_OVER) finished++
            assertTrue(actions.isNotEmpty())
        }
        println("Random games finished: $finished / 120")
        assertTrue(finished >= 100)
    }

    @Test
    fun sameSeedAndCommandsReplayToIdenticalState() {
        for (seed in listOf(11L, 22L, 33L)) {
            val (end, actions) = randomGame(seed)
            var r = e.newGame("p$seed", seed)
            for (a in actions) r = (e.reduce(r, a) as Transition.Accepted).state
            assertEquals(end, r)
        }
    }

    @Test
    fun stateSurvivesJsonRoundTripAtEveryDecision() {
        randomGame(5L, maxActions = 600) { s ->
            val text = json.encodeToString(GameState.serializer(), s)
            val back = json.decodeFromString(GameState.serializer(), text)
            assertEquals(s, back)
        }
    }

    @Test
    fun actionsSurviveJsonRoundTrip() {
        val (_, actions) = randomGame(9L, maxActions = 400)
        for (a in actions) {
            val text = json.encodeToString(GameAction.serializer(), a)
            assertEquals(a, json.decodeFromString(GameAction.serializer(), text))
        }
    }

    @Test
    fun projectionNeverLeaksHiddenData() {
        randomGame(77L, maxActions = 1500) { s ->
            for (viewer in Side.entries) {
                val v = e.project(s, viewer)
                val opp = s.side(viewer.opponent)
                // opponent Agent X visible only when legitimately known
                if (v.opponentAgentX != null) {
                    assertTrue(opp.agentXRevealed || s.side(viewer).summitIntel || (s.step == Step.PLANNING_CHOICES && s.side(viewer).doubleAgentIntel))
                }
                // private card lists of the opponent's decision are never exposed
                val cur = s.current
                if (cur != null && cur.owner == viewer.opponent &&
                    (cur is PendingDecision.MediaInspect || cur is PendingDecision.AnalystReorder || cur is PendingDecision.SpaceRaceOption)
                ) {
                    assertTrue(v.current!!.cards.isEmpty())
                }
                assertTrue(v.log.all { it.visibleTo == null || it.visibleTo == viewer })
                // the serialised view contains no deck order
                val text = Json.encodeToString(PlayerView.serializer(), v)
                assertTrue(!text.contains("\"groupDeck\"") && !text.contains("\"rng\""))
            }
        }
    }
}
