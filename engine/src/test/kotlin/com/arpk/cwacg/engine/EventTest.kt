package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.GamePhase
import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** All six events, VP cost, timing and permanent discard. */
class EventTest {
    private val e = TestSupport.engine

    private fun withEvent(s: GameState, side: Side, eventId: String): GameState =
        s.copy(objectiveDeck = s.objectiveDeck - eventId).updateSide(side) { it.copy(captured = it.captured + eventId) }

    @Test
    fun liveBenefitRecruitsTopDiscardInsteadOfActionAndCostsVp() {
        var s = influenceState("obj_angola", cia = listOf("economic_1"), kgb = listOf("economic_2"))
        s = withEvent(s, Side.CIA, "event_live_benefit").copy(groupDiscard = listOf("media_4"), groupDeck = s.groupDeck - "media_4")
        assertEquals(5, e.score(s, Side.CIA))
        s = e.act(s, GameAction.UseLiveBenefit(Side.CIA))
        assertTrue(s.side(Side.CIA).board.any { it.id == "media_4" })
        assertEquals(0, e.score(s, Side.CIA))
        assertTrue("event_live_benefit" in s.objectiveDiscard)
        assertEquals(Side.KGB, s.activePlayer)
    }

    @Test
    fun liveBenefitRespectsPopulation() {
        var s = influenceState("obj_czechoslovakia", cia = listOf("economic_1", "economic_3", "media_1"), kgb = listOf("economic_2"))
        s = withEvent(s, Side.CIA, "event_live_benefit").copy(groupDiscard = listOf("media_4"), groupDeck = s.groupDeck - "media_4")
        assertFalse(e.legalActions(s, Side.CIA).any { it is GameAction.UseLiveBenefit })
    }

    @Test
    fun nuclearEscalationDiscardsAllMilitaryInChosenOrder() {
        var s = influenceState("obj_angola", cia = listOf("military_2", "economic_1"), kgb = listOf("military_5", "media_1"))
        s = withEvent(s, Side.KGB, "event_nuclear_escalation").copy(activePlayer = Side.KGB, pending = listOf(PendingDecision.InfluenceTurn(Side.KGB)))
        e.rejects(s, GameAction.UseNuclearEscalation(Side.KGB, listOf("military_5")))
        s = e.act(s, GameAction.UseNuclearEscalation(Side.KGB, listOf("military_5", "military_2")))
        assertEquals(listOf("military_5", "military_2"), s.groupDiscard.takeLast(2))
        assertTrue(s.side(Side.CIA).board.none { it.id.startsWith("military") })
        assertEquals(0, e.score(s, Side.KGB))
    }

    @Test
    fun summitMeetingRevealsOpponentAgentPrivatelyAndKeepsTurn() {
        var s = influenceState("obj_angola", cia = listOf("economic_1"), kgb = listOf("economic_2"), agentKgb = "kgb_6")
        s = withEvent(s, Side.CIA, "event_summit_meeting")
        assertEquals(null, e.project(s, Side.CIA).opponentAgentX)
        s = e.act(s, GameAction.UseSummitMeeting(Side.CIA))
        assertEquals("kgb_6", e.project(s, Side.CIA).opponentAgentX)
        assertEquals(null, e.project(s, Side.KGB).log.firstOrNull { it.type == LogType.SUMMIT_REVEALED }?.cards?.firstOrNull())
        assertEquals(Side.CIA, s.current!!.owner)
        assertFalse(e.legalActions(s, Side.CIA).any { it is GameAction.UseSummitMeeting })
    }

    @Test
    fun nobelSavesAgentFromTerminationAtCeaseFire() {
        var s = influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("economic_1"), agentCia = "cia_6", agentKgb = "kgb_2")
        s = withEvent(s, Side.CIA, "event_nobel_peace_prize")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        assertEquals(GamePhase.CEASE_FIRE, s.phase)
        assertTrue(s.current is PendingDecision.NobelOption)
        s = e.act(s, GameAction.NobelDecision(Side.CIA, true))
        assertEquals(AgentStatus.LEAVE, s.side(Side.CIA).agents["cia_6"])
        assertEquals(0, e.score(s, Side.CIA))
        assertEquals(listOf("obj_angola"), s.side(Side.KGB).captured)
    }

    @Test
    fun nobelDeclinedAgentTerminated() {
        var s = influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("economic_1"), agentCia = "cia_6", agentKgb = "kgb_2")
        s = withEvent(s, Side.CIA, "event_nobel_peace_prize")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.NobelDecision(Side.CIA, false))
        assertEquals(AgentStatus.TERMINATED, s.side(Side.CIA).agents["cia_6"])
        assertEquals(5, e.score(s, Side.CIA))
    }

    @Test
    fun olympicGamesRestoresTerminatedAgentOnLeaveAtDetente() {
        var s = influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("economic_3"), agentCia = "cia_2", agentKgb = "kgb_2")
        s = withEvent(s, Side.KGB, "event_olympic_games").updateSide(Side.KGB) { it.copy(agents = it.agents + ("kgb_5" to AgentStatus.TERMINATED)) }
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(GamePhase.DETENTE, s.phase)
        val p = s.current as PendingDecision.OlympicOption
        assertEquals(listOf("kgb_5"), p.choices)
        s = e.act(s, GameAction.OlympicDecision(Side.KGB, "kgb_5"))
        assertEquals(AgentStatus.LEAVE, s.side(Side.KGB).agents["kgb_5"])
        assertTrue("event_olympic_games" in s.objectiveDiscard)
    }

    @Test
    fun spaceRaceReordersTopThreeObjectivesAtDetente() {
        var s = influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("economic_3"), agentCia = "cia_2", agentKgb = "kgb_2")
        s = withEvent(s, Side.CIA, "event_space_race")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Continue(Side.CIA))
        val p = s.current as PendingDecision.SpaceRaceOption
        val order = p.cards.reversed()
        assertTrue(e.project(s, Side.KGB).current!!.cards.isEmpty())
        s = e.act(s, GameAction.SpaceRaceDecision(Side.CIA, order))
        // next round reveals the new top
        assertEquals(order.first(), s.objectiveId)
        assertEquals(10, e.score(s, Side.CIA)) // angola 10, event spent
    }

    @Test
    fun eventsOnlyUsableInTheirPhase() {
        val s = e.newGame("m", 5L, firstBalanceHolder = Side.CIA).let { withEvent(it, Side.CIA, "event_live_benefit") }
        assertFalse(e.legalActions(s, Side.CIA).any { it is GameAction.UseLiveBenefit })
    }
}
