package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.GamePhase
import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers all six agents for both sides, mirrored pairs, immunity and delayed effects. */
class AgentTest {
    private val e = TestSupport.engine

    /** CIA dominant (6 vs 3) unless [kgbWins]. */
    private fun resolve(agentCia: String, agentKgb: String, kgbWins: Boolean = false): GameState {
        val cia = if (kgbWins) listOf("economic_3") else listOf("economic_6")
        val kgb = if (kgbWins) listOf("economic_6") else listOf("economic_3")
        var s = influenceState("obj_angola", cia = cia, kgb = kgb, agentCia = agentCia, agentKgb = agentKgb)
        s = e.act(s, GameAction.Pass(Side.CIA))
        return e.act(s, GameAction.Pass(Side.KGB))
    }

    private fun mirror(id: String) = if (id.startsWith("cia")) id.replace("cia", "kgb") else id.replace("kgb", "cia")

    @Test
    fun masterSpyGivesObjectiveToNonDominantSideForBothFactions() {
        var s = resolve("cia_1", "kgb_2")
        assertEquals(listOf("obj_angola"), s.side(Side.KGB).captured)
        s = resolve("cia_2", "kgb_1", kgbWins = true)
        assertEquals(listOf("obj_angola"), s.side(Side.CIA).captured)
    }

    @Test
    fun deputyDirectorHasNoEffectAndReturnsToHqAtDetente() {
        var s = resolve("cia_2", "kgb_2")
        assertEquals(listOf("obj_angola"), s.side(Side.CIA).captured)
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(AgentStatus.AVAILABLE, s.side(Side.CIA).agents["cia_2"])
        assertEquals(AgentStatus.AVAILABLE, s.side(Side.KGB).agents["kgb_2"])
    }

    @Test
    fun dominantDoubleAgentSendsEnemyHqAgentOnLeave() {
        for ((mine, theirs, kgbWins) in listOf(Triple("cia_3", "kgb_2", false), Triple("cia_2", "kgb_3", true))) {
            var s = resolve(mine, theirs, kgbWins)
            val owner = if (kgbWins) Side.KGB else Side.CIA
            val p = s.current as PendingDecision.DoubleAgentLeave
            assertEquals(owner, p.owner)
            val victim = p.choices.first()
            assertFalse(victim == s.side(owner.opponent).agentX)
            s = e.act(s, GameAction.DoubleAgentLeave(owner, victim))
            assertEquals(AgentStatus.LEAVE, s.side(owner.opponent).agents[victim])
        }
    }

    @Test
    fun nonDominantDoubleAgentGrantsIntelNextPlanningSurvivingAssassination() {
        var s = resolve("cia_5", "kgb_3") // CIA dominant assassin terminates KGB double agent after it resolved
        assertTrue(s.side(Side.KGB).doubleAgentIntel)
        assertEquals(AgentStatus.TERMINATED, s.side(Side.KGB).agents["kgb_3"])
        s = e.act(s, GameAction.Continue(Side.CIA))
        while (s.phase == GamePhase.BRIEFING) s = e.act(s, e.legalActions(s, s.current!!.owner!!).first())
        // intel holder (KGB) chooses after CIA
        assertEquals(Side.CIA, s.current!!.owner)
        s = e.act(s, GameAction.AssignAgent(Side.CIA, "cia_6"))
        assertEquals(Side.KGB, s.current!!.owner)
        assertEquals("cia_6", e.project(s, Side.KGB).opponentAgentX)
    }

    @Test
    fun mirroredDoubleAgentsOnlyDominantActs() {
        val s = resolve("cia_3", "kgb_3")
        assertTrue(s.current is PendingDecision.DoubleAgentLeave)
        assertFalse(s.side(Side.KGB).doubleAgentIntel)
    }

    @Test
    fun analystReordersTopThreeGroupsAtNextBriefing() {
        var s = resolve("cia_4", "kgb_2")
        assertTrue(s.side(Side.CIA).analystPending)
        s = e.act(s, GameAction.Continue(Side.CIA))
        val p = s.pending.first { it is PendingDecision.AnalystReorder } as PendingDecision.AnalystReorder
        assertEquals(Side.CIA, p.owner)
        assertEquals(s.groupDeck.take(3), p.cards)
        // run until analyst decision is current
        while (s.current !is PendingDecision.AnalystReorder) s = e.act(s, e.legalActions(s, s.current!!.owner!!).first())
        val newOrder = p.cards.reversed()
        s = e.act(s, GameAction.ReorderGroups(Side.CIA, newOrder))
        assertEquals(newOrder, s.groupDeck.take(3))
        e.rejects(s, GameAction.ReorderGroups(Side.CIA, newOrder))
    }

    @Test
    fun mirroredAnalystsOnlyNonDominantActs() {
        val s = resolve("cia_4", "kgb_4")
        assertFalse(s.side(Side.CIA).analystPending)
        assertTrue(s.side(Side.KGB).analystPending)
    }

    @Test
    fun dominantAssassinTerminatesEnemyAgentAndSendsObjectiveToBottom() {
        for (kgbWins in listOf(false, true)) {
            val s = if (kgbWins) resolve("cia_6", "kgb_5", true) else resolve("cia_5", "kgb_6")
            val victimSide = if (kgbWins) Side.CIA else Side.KGB
            assertEquals(AgentStatus.TERMINATED, s.side(victimSide).agents[s.side(victimSide).agentX])
            assertEquals("obj_angola", s.objectiveDeck.last())
            assertTrue(s.side(Side.CIA).captured.isEmpty() && s.side(Side.KGB).captured.isEmpty())
        }
    }

    @Test
    fun assassinCannotTerminateDeputyDirector() {
        val s = resolve("cia_5", "kgb_2")
        assertEquals(AgentStatus.ASSIGNED, s.side(Side.KGB).agents["kgb_2"])
        assertEquals("obj_angola", s.objectiveDeck.last())
    }

    @Test
    fun assassinCannotRedirectObjectiveAlreadyClaimedByMasterSpy() {
        val s = resolve("cia_5", "kgb_1") // KGB master spy resolves first, claims for KGB (non-dominant)
        assertEquals(listOf("obj_angola"), s.side(Side.KGB).captured)
        assertEquals(AgentStatus.TERMINATED, s.side(Side.KGB).agents["kgb_1"])
        assertFalse(s.objectiveDeck.contains("obj_angola"))
    }

    @Test
    fun assassinHasNoEffectAfterCivilDisorderClaim() {
        var s = influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("military_6", "economic_5"), agentCia = "cia_5", agentKgb = "kgb_2")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        assertEquals(listOf("obj_angola"), s.side(Side.CIA).captured)
        assertEquals(AgentStatus.AVAILABLE, s.side(Side.KGB).agents["kgb_2"])
    }

    @Test
    fun nonDominantAssassinHasNoEffect() {
        val s = resolve("cia_6", "kgb_5")
        assertEquals(AgentStatus.ASSIGNED, s.side(Side.CIA).agents["cia_6"])
    }

    @Test
    fun dominantDirectorClaimsBottomObjectiveAdditionally() {
        for (kgbWins in listOf(false, true)) {
            val s0 = influenceState("obj_angola", cia = listOf(if (kgbWins) "economic_3" else "economic_6"), kgb = listOf(if (kgbWins) "economic_6" else "economic_3"),
                agentCia = if (kgbWins) "cia_2" else "cia_6", agentKgb = if (kgbWins) "kgb_6" else "kgb_2")
            val bottom = s0.objectiveDeck.last()
            var s = e.act(s0, GameAction.Pass(Side.CIA))
            s = e.act(s, GameAction.Pass(Side.KGB))
            val side = if (kgbWins) Side.KGB else Side.CIA
            assertEquals(setOf("obj_angola", bottom), s.side(side).captured.toSet())
        }
    }

    @Test
    fun noEffectsWhenNoAgent() {
        val s = resolve("cia_2", "kgb_2").let { it }
        assertNull(s.lastReport!!.directorClaims[Side.CIA])
    }
}
