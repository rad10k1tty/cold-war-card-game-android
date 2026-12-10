package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.GamePhase
import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowTest {
    private val e = TestSupport.engine

    @Test
    fun newGameStartsInBriefingWithBalanceHolderChoosingFirst() {
        val s = e.newGame("m", 42L)
        assertEquals(1, s.round)
        assertEquals(GamePhase.BRIEFING, s.phase)
        assertNotNull(s.objectiveId)
        assertEquals(20, s.objectiveDeck.size)
        assertEquals(24, s.groupDeck.size)
        val p = s.current as PendingDecision.ChooseFirstPlayer
        assertEquals(s.balanceHolder, p.owner)
        assertZonesConsistent(s, TestSupport.catalog)
    }

    @Test
    fun onlyBalanceHolderMayChooseFirstPlayer() {
        val s = e.newGame("m", 42L, firstBalanceHolder = Side.KGB)
        e.rejects(s, GameAction.ChooseFirst(Side.CIA, Side.CIA))
        val t = e.act(s, GameAction.ChooseFirst(Side.KGB, Side.CIA))
        assertEquals(Side.CIA, t.firstPlayer)
        assertEquals(GamePhase.PLANNING, t.phase)
    }

    @Test
    fun planningThenInfluenceStartsWithChosenFirstPlayer() {
        var s = e.newGame("m", 7L, firstBalanceHolder = Side.CIA)
        s = e.act(s, GameAction.ChooseFirst(Side.CIA, Side.KGB))
        val first = s.current!!.owner!!
        s = e.act(s, GameAction.AssignAgent(first, if (first == Side.CIA) "cia_6" else "kgb_6"))
        val second = s.current!!.owner!!
        assertEquals(first.opponent, second)
        s = e.act(s, GameAction.AssignAgent(second, if (second == Side.CIA) "cia_5" else "kgb_5"))
        assertEquals(GamePhase.INFLUENCE, s.phase)
        assertEquals(Side.KGB, s.activePlayer)
        assertEquals(AgentStatus.ASSIGNED, s.side(Side.CIA).agents[s.side(Side.CIA).agentX])
    }

    @Test
    fun illegalActionLeavesStateUnchanged() {
        val s = e.newGame("m", 1L, firstBalanceHolder = Side.CIA)
        val t = e.reduce(s, GameAction.Recruit(Side.CIA))
        assertTrue(t is Transition.Rejected)
    }

    @Test
    fun twoConsecutivePassesEndInfluenceAndNonPassResetsCounter() {
        var s = influenceState("obj_angola", cia = listOf("economic_2"), kgb = listOf("economic_3"))
        s = e.act(s, GameAction.Pass(Side.CIA))
        assertEquals(1, s.consecutivePasses)
        s = e.act(s, GameAction.Recruit(Side.KGB))
        assertEquals(0, s.consecutivePasses)
        s = e.act(s, GameAction.Pass(Side.CIA))
        assertEquals(GamePhase.INFLUENCE, s.phase)
        s = e.act(s, GameAction.Pass(Side.KGB))
        assertTrue(s.phase != GamePhase.INFLUENCE)
    }

    @Test
    fun passingIsNotPermanent() {
        var s = influenceState("obj_angola", cia = listOf("economic_2"), kgb = listOf("economic_3"))
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Recruit(Side.KGB))
        // CIA passed before but may act again
        assertTrue(e.legalActions(s, Side.CIA).any { it is GameAction.Recruit })
    }

    @Test
    fun fullRoundReachesRoundReviewThenNextBriefing() {
        var s = influenceState("obj_angola", cia = listOf("economic_5"), kgb = listOf("economic_3"), agentCia = "cia_2", agentKgb = "kgb_2")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        assertTrue(s.current is PendingDecision.RoundReview)
        assertEquals(listOf("obj_angola"), s.side(Side.CIA).captured)
        val report = s.lastReport!!
        assertEquals(Side.CIA, report.dominant)
        s = e.act(s, GameAction.Continue(Side.KGB))
        assertEquals(2, s.round)
        assertEquals(GamePhase.BRIEFING, s.phase)
        // detente: boards cleared, deputy returns to HQ
        assertTrue(s.side(Side.CIA).board.isEmpty())
        assertEquals(AgentStatus.AVAILABLE, s.side(Side.CIA).agents["cia_2"])
        // balance: lowest score (KGB)
        assertEquals(Side.KGB, s.balanceHolder)
        // groups returned and shuffled
        assertEquals(24, s.groupDeck.size)
        assertTrue(s.groupDiscard.isEmpty())
    }

    @Test
    fun agentsOnLeaveSkipNextPlanningThenReturn() {
        var s = influenceState("obj_angola", cia = listOf("economic_5"), kgb = listOf("economic_3"), agentCia = "cia_6", agentKgb = "kgb_4")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(AgentStatus.LEAVE, s.side(Side.CIA).agents["cia_6"])
        // finish briefing (KGB has analyst reorder first)
        while (s.phase == GamePhase.BRIEFING) {
            val p = s.current!!
            s = e.act(s, e.legalActions(s, p.owner!!).first())
        }
        val cia = s.pending.first { it.owner == Side.CIA }
        val legal = e.legalActions(s.copy(pending = listOf(cia)), Side.CIA)
        assertTrue(legal.none { (it as GameAction.AssignAgent).agentId == "cia_6" })
        while (s.phase == GamePhase.PLANNING) {
            val p = s.current!!
            s = e.act(s, e.legalActions(s, p.owner!!).first())
        }
        assertEquals(AgentStatus.AVAILABLE, s.side(Side.CIA).agents["cia_6"])
    }

    @Test
    fun noAgentXWhenAllUnavailableDoesNotDeadlock() {
        var s = e.newGame("m", 3L, firstBalanceHolder = Side.CIA)
        s = s.updateSide(Side.CIA) { st -> st.copy(agents = st.agents.mapValues { AgentStatus.TERMINATED }) }
        s = e.act(s, GameAction.ChooseFirst(Side.CIA, Side.CIA))
        assertEquals(Side.KGB, s.current!!.owner)
        s = e.act(s, GameAction.AssignAgent(Side.KGB, "kgb_3"))
        assertEquals(GamePhase.INFLUENCE, s.phase)
        assertNull(s.side(Side.CIA).agentX)
    }
}
