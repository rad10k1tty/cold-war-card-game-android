package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CeaseFireTest {
    private val e = TestSupport.engine

    private fun endInfluence(s0: GameState): GameState {
        var s = s0
        s = e.act(s, GameAction.Pass(s.activePlayer!!))
        return e.act(s, GameAction.Pass(s.activePlayer!!))
    }

    @Test
    fun higherValidInfluenceWins() {
        val s = endInfluence(influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("economic_5", "media_3"), agentCia = "cia_2", agentKgb = "kgb_2"))
        assertEquals(Side.KGB, s.lastReport!!.dominant)
        assertEquals(listOf("obj_angola"), s.side(Side.KGB).captured)
    }

    @Test
    fun equalToStabilityIsValid() {
        val s = endInfluence(influenceState("obj_angola", cia = listOf("economic_6", "media_3"), kgb = listOf("economic_5"), agentCia = "cia_2", agentKgb = "kgb_2"))
        assertEquals(Side.CIA, s.lastReport!!.dominant)
        assertTrue(s.lastReport!!.disorder.isEmpty())
    }

    @Test
    fun tieUsesStrongestSingleGroupOfBiasCategoryInOrder() {
        // Angola bias M P E $. Both 6: CIA military_2 + economic_4 ; KGB political_6. Military: CIA 2 vs KGB 0 -> CIA
        val s = endInfluence(influenceState("obj_angola", cia = listOf("military_2", "economic_4"), kgb = listOf("political_6"), agentCia = "cia_2", agentKgb = "kgb_2"))
        assertEquals(Side.CIA, s.lastReport!!.dominant)
        assertEquals(Category.MILITARY, s.lastReport!!.biasCategory)
    }

    @Test
    fun tieSkipsCategoryNeitherHas() {
        // Angola M P E $ ; CIA political_4 + economic_1 = 5 ; KGB political_5 = 5 -> P: 4 vs 5 -> KGB
        val s = endInfluence(influenceState("obj_angola", cia = listOf("political_4", "economic_1"), kgb = listOf("political_5"), agentCia = "cia_2", agentKgb = "kgb_2"))
        assertEquals(Side.KGB, s.lastReport!!.dominant)
        assertEquals(Category.POLITICAL, s.lastReport!!.biasCategory)
    }

    @Test
    fun singleDisorderTerminatesAgentAndOpponentClaimsImmediately() {
        val s = endInfluence(influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("economic_1"), agentCia = "cia_6", agentKgb = "kgb_1"))
        assertEquals(listOf(Side.CIA), s.lastReport!!.disorder)
        assertEquals(AgentStatus.TERMINATED, s.side(Side.CIA).agents["cia_6"])
        assertEquals(listOf("obj_angola"), s.side(Side.KGB).captured)
        // KGB Master Spy has no effect: already claimed through disorder
        assertEquals(Side.KGB, s.lastReport!!.objectiveRecipient)
    }

    @Test
    fun deputyDirectorSurvivesDisorderAndReturnsToHq() {
        val s = endInfluence(influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("economic_1"), agentCia = "cia_2", agentKgb = "kgb_3"))
        assertEquals(AgentStatus.AVAILABLE, s.side(Side.CIA).agents["cia_2"])
    }

    @Test
    fun bothDisorderSendsObjectiveToBottomUnclaimed() {
        val s = endInfluence(influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("political_6", "media_5"), agentCia = "cia_6", agentKgb = "kgb_5"))
        assertEquals(2, s.lastReport!!.disorder.size)
        assertNull(s.lastReport!!.dominant)
        assertEquals("obj_angola", s.objectiveDeck.last())
        assertTrue(s.side(Side.CIA).captured.isEmpty() && s.side(Side.KGB).captured.isEmpty())
        assertEquals(AgentStatus.TERMINATED, s.side(Side.CIA).agents["cia_6"])
        assertEquals(AgentStatus.TERMINATED, s.side(Side.KGB).agents["kgb_5"])
        assertTrue(s.lastBothDisorder)
    }

    @Test
    fun bothDisorderKeepsBalanceTokenOnScoreTie() {
        var s = endInfluence(influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("political_6", "media_5"), agentCia = "cia_2", agentKgb = "kgb_2"))
        val holder = s.balanceHolder
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(holder, s.balanceHolder)
    }

    @Test
    fun scoreTieGivesBalanceToPreviousCeaseFireLoser() {
        // CIA wins round -> CIA leads; then emulate tie by giving KGB equal captured
        var s = endInfluence(influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("economic_2"), agentCia = "cia_2", agentKgb = "kgb_2"))
        s = s.updateSide(Side.KGB) { it.copy(captured = it.captured + "obj_honduras") }.copy(objectiveDeck = s.objectiveDeck - "obj_honduras")
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(Side.KGB, s.balanceHolder) // loser of last cease-fire
    }

    @Test
    fun disorderIsCheckedOnlyAtCeaseFire() {
        var s = influenceState("obj_angola", cia = listOf("military_6", "economic_5", "military_1"), kgb = listOf("economic_1"))
        // CIA is at 12 > 9 during influence but can fix it before cease-fire
        s = e.act(s, GameAction.Activate(Side.CIA, "military_1", "military_6"))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Pass(Side.CIA))
        assertFalse(Side.CIA in s.lastReport!!.disorder)
    }
}
