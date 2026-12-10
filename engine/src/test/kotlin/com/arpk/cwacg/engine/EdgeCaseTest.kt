package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules-matrix fallbacks RM-81, RM-91, RM-93. */
class EdgeCaseTest {
    private val e = TestSupport.engine

    @Test
    fun unresolvableTiePlacesNoTokenAndSendsObjectiveToBottom() { // RM-93
        var s = influenceState("obj_angola", agentCia = "cia_1", agentKgb = "kgb_2").copy(groupDeck = emptyList())
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        val r = s.lastReport!!
        assertNull(r.dominant)
        assertTrue(r.tieUnresolved)
        assertTrue(r.objectiveToBottom)
        assertEquals("obj_angola", s.objectiveDeck.last())
    }

    @Test
    fun exhaustedObjectiveDeckEndsMatchOnScore() { // RM-91
        var s = influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("economic_3"), agentCia = "cia_2", agentKgb = "kgb_2")
        s = s.copy(objectiveDeck = emptyList())
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(Step.GAME_OVER, s.step)
        assertEquals(OutcomeReason.OBJECTIVES_EXHAUSTED, s.outcome!!.reason)
        assertEquals(Side.CIA, s.outcome!!.winner)
    }

    @Test
    fun tiedAtHundredContinuesWithExtraRound() { // RM-81
        val cia = listOf("obj_czechoslovakia", "obj_vietnam", "obj_egypt", "obj_afghanistan", "obj_panama", "obj_angola")
        val kgb = listOf("obj_libya", "obj_turkey", "obj_iran", "obj_congo", "obj_honduras", "obj_cuba", "obj_greece", "obj_korea", "event_live_benefit")
        var s = influenceState("obj_chile", cia = listOf("military_6", "economic_6"), kgb = listOf("political_6", "media_6"), agentCia = "cia_2", agentKgb = "kgb_2")
        s = s.copy(objectiveDeck = s.objectiveDeck - cia.toSet() - kgb.toSet())
            .updateSide(Side.CIA) { it.copy(captured = cia) }
            .updateSide(Side.KGB) { it.copy(captured = kgb) }
        assertEquals(100, e.score(s, Side.CIA)); assertEquals(100, e.score(s, Side.KGB))
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertTrue(s.log.any { it.type == LogType.EXTENDED_MATCH })
        assertEquals(Step.BRIEFING_DECISIONS, s.step)
        assertNull(s.outcome)
        assertZonesConsistent(s, TestSupport.catalog)
    }

    @Test
    fun higherScoreWinsWhenBothPassHundred() { // RM-80
        val cia = listOf("obj_czechoslovakia", "obj_vietnam", "obj_egypt", "obj_afghanistan", "obj_panama")
        val kgb = listOf("obj_libya", "obj_turkey", "obj_iran", "obj_congo", "obj_honduras", "obj_cuba", "obj_greece", "obj_korea", "event_live_benefit")
        var s = influenceState("obj_angola", cia = listOf("economic_6"), kgb = listOf("economic_3"), agentCia = "cia_2", agentKgb = "kgb_2")
        s = s.copy(objectiveDeck = s.objectiveDeck - cia.toSet() - kgb.toSet())
            .updateSide(Side.CIA) { it.copy(captured = cia) }
            .updateSide(Side.KGB) { it.copy(captured = kgb) }
        // CIA 90 + Angola 10 = 100, KGB 100 -> tie -> continue; give CIA Chile too via Director-free setup:
        s = s.updateSide(Side.CIA) { it.copy(captured = it.captured + "obj_chile") }.copy(objectiveDeck = s.objectiveDeck - "obj_chile")
        s = e.act(s, GameAction.Pass(Side.CIA))
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Continue(Side.CIA))
        assertEquals(Step.GAME_OVER, s.step)
        assertEquals(Side.CIA, s.outcome!!.winner)
        assertEquals(OutcomeReason.VICTORY_POINTS, s.outcome!!.reason)
    }
}
