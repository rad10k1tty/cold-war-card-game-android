package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupPowersTest {
    private val e = TestSupport.engine

    @Test
    fun recruitTakesTopGroupReadyAndRespectsPopulation() {
        var s = influenceState("obj_czechoslovakia", cia = listOf("economic_1", "economic_2"))
        val top = s.groupDeck.first()
        s = e.act(s, GameAction.Recruit(Side.CIA))
        assertEquals(BoardGroup(top, mobilized = false), s.side(Side.CIA).board.last())
        // population 3 reached -> recruit illegal for CIA
        s = e.act(s, GameAction.Recruit(Side.KGB))
        assertFalse(e.legalActions(s, Side.CIA).any { it is GameAction.Recruit })
    }

    @Test
    fun playerWithoutGroupsMustRecruit() {
        val s = influenceState("obj_angola")
        val legal = e.legalActions(s, Side.CIA)
        assertEquals(listOf<GameAction>(GameAction.Recruit(Side.CIA)), legal)
        e.rejects(s, GameAction.Pass(Side.CIA))
    }

    @Test
    fun withoutGroupsAndEmptyDeckPassIsAllowed() {
        val s = influenceState("obj_angola").copy(groupDeck = emptyList())
        assertEquals(listOf<GameAction>(GameAction.Pass(Side.CIA)), e.legalActions(s, Side.CIA))
    }

    @Test
    fun militaryDestroysAnyOtherGroupNeverItself() {
        var s = influenceState("obj_angola", cia = listOf("military_3", "political_2"), kgb = listOf("media_6"))
        val targets = e.activationTargets(s, Side.CIA, "military_3")
        assertEquals(setOf("political_2", "media_6"), targets.toSet())
        s = e.act(s, GameAction.Activate(Side.CIA, "military_3", "media_6"))
        assertTrue(s.side(Side.KGB).board.isEmpty())
        assertEquals("media_6", s.groupDiscard.last())
        assertTrue(s.side(Side.CIA).board.first { it.id == "military_3" }.mobilized)
        assertEquals(3 + 2, e.influence(s, Side.CIA)) // mobilized keeps influence
    }

    @Test
    fun mobilizedGroupCannotBeActivatedAgain() {
        var s = influenceState("obj_angola", cia = listOf("military_3", "political_2"), kgb = listOf("media_6", "media_1"))
        s = e.act(s, GameAction.Activate(Side.CIA, "military_3", "media_6"))
        s = e.act(s, GameAction.Pass(Side.KGB))
        assertFalse(e.legalActions(s, Side.CIA).any { it is GameAction.Activate && it.groupId == "military_3" })
    }

    @Test
    fun politicalMovesGroupKeepingStateAndChecksLimits() {
        // Angola: stability 9, population 5
        var s = influenceState("obj_angola", cia = listOf("political_1", "military_6"), kgb = listOf("economic_4"))
        s = s.updateSide(Side.CIA) { st -> st.copy(board = st.board.map { if (it.id == "military_6") it.copy(mobilized = true) else it }) }
        // giving military_6 (6) to KGB: 4+6 = 10 > 9 -> illegal
        assertFalse("military_6" in e.activationTargets(s, Side.CIA, "political_1"))
        // taking economic_4 from KGB is legal
        assertTrue("economic_4" in e.activationTargets(s, Side.CIA, "political_1"))
        s = e.act(s, GameAction.Activate(Side.CIA, "political_1", "economic_4"))
        assertTrue(s.side(Side.CIA).board.any { it.id == "economic_4" })
        assertTrue(s.side(Side.CIA).board.first { it.id == "military_6" }.mobilized)
    }

    @Test
    fun politicalCannotGiveToOpponentAlreadyOverStability() {
        val s = influenceState("obj_angola", cia = listOf("political_1", "economic_1"), kgb = listOf("military_6", "economic_5"))
        // KGB at 11 > 9
        assertFalse("economic_1" in e.activationTargets(s, Side.CIA, "political_1"))
    }

    @Test
    fun politicalRespectsReceiverPopulation() {
        // Czechoslovakia population 3
        val s = influenceState("obj_czechoslovakia", cia = listOf("political_1", "economic_1", "media_1"), kgb = listOf("economic_2"))
        // CIA board full (3): cannot take KGB group
        assertFalse("economic_2" in e.activationTargets(s, Side.CIA, "political_1"))
    }

    @Test
    fun economicTogglesNonEconomicOnlyWithoutTriggeringPower() {
        var s = influenceState("obj_angola", cia = listOf("economic_2", "economic_3"), kgb = listOf("military_5"))
        val targets = e.activationTargets(s, Side.CIA, "economic_2")
        assertEquals(listOf("military_5"), targets)
        s = e.act(s, GameAction.Activate(Side.CIA, "economic_2", "military_5"))
        assertTrue(s.side(Side.KGB).board.first().mobilized)
        assertEquals(1, s.side(Side.KGB).board.size) // nothing destroyed: power not triggered
        s = e.act(s, GameAction.Pass(Side.KGB))
        s = e.act(s, GameAction.Activate(Side.CIA, "economic_3", "military_5"))
        assertFalse(s.side(Side.KGB).board.first().mobilized) // readied again
    }

    @Test
    fun mediaInspectsTopPrivatelyAndChoosesRecruitDiscardOrKeep() {
        for (choice in MediaChoice.entries) {
            var s = influenceState("obj_angola", cia = listOf("media_2"), kgb = listOf("economic_1"))
            val top = s.groupDeck.first()
            s = e.act(s, GameAction.Activate(Side.CIA, "media_2", null))
            val p = s.current as PendingDecision.MediaInspect
            assertEquals(top, p.cardId)
            assertTrue(e.project(s, Side.KGB).current!!.cards.isEmpty())
            assertEquals(listOf(top), e.project(s, Side.CIA).current!!.cards)
            s = e.act(s, GameAction.MediaDecision(Side.CIA, choice))
            when (choice) {
                MediaChoice.RECRUIT -> assertTrue(s.side(Side.CIA).board.any { it.id == top })
                MediaChoice.DISCARD -> assertEquals(top, s.groupDiscard.last())
                MediaChoice.KEEP -> assertEquals(top, s.groupDeck.first())
            }
            assertEquals(Side.KGB, s.activePlayer)
        }
    }

    @Test
    fun mediaRecruitNotOfferedWhenPopulationFull() {
        var s = influenceState("obj_czechoslovakia", cia = listOf("media_2", "economic_1", "economic_3"), kgb = listOf("economic_2"))
        s = e.act(s, GameAction.Activate(Side.CIA, "media_2", null))
        assertFalse(e.legalActions(s, Side.CIA).any { it is GameAction.MediaDecision && it.choice == MediaChoice.RECRUIT })
    }

    @Test
    fun mayKeepActingWhileOverStability() {
        val s = influenceState("obj_angola", cia = listOf("military_6", "economic_5"), kgb = listOf("economic_1"))
        assertTrue(e.influence(s, Side.CIA) > 9)
        assertTrue(e.legalActions(s, Side.CIA).any { it is GameAction.Recruit })
    }
}
