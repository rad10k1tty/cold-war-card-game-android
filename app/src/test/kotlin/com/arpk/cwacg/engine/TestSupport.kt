package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Catalog
import com.arpk.cwacg.core.model.CatalogJson
import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import java.io.File

object TestSupport {
    val catalog: Catalog by lazy {
        val dir = File(System.getProperty("cwacg.catalogDir"))
        CatalogJson.parseCatalog(File(dir, "cards.json").readText(), File(dir, "card_artwork.json").readText())
    }
    val engine by lazy { GameEngine(catalog) }
}

fun GameEngine.act(s: GameState, a: GameAction): GameState = when (val t = reduce(s, a)) {
    is Transition.Accepted -> t.state
    is Transition.Rejected -> { fail("Rejected ${a}: ${t.reason}"); error("unreachable") }
}

fun GameEngine.rejects(s: GameState, a: GameAction) {
    assertTrue("Expected rejection of $a", reduce(s, a) is Transition.Rejected)
}

/** Builds a state at the start of the influence struggle with the given objective and boards. */
fun influenceState(
    objective: String,
    cia: List<String> = emptyList(),
    kgb: List<String> = emptyList(),
    active: Side = Side.CIA,
    agentCia: String? = "cia_1",
    agentKgb: String? = "kgb_1",
    seed: Long = 1L,
): GameState {
    val e = TestSupport.engine
    var s = e.newGame("t", seed, firstBalanceHolder = Side.CIA)
    val used = cia + kgb + listOf(objective)
    s = s.copy(
        objectiveId = objective,
        objectiveDeck = (s.objectiveDeck + listOfNotNull(s.objectiveId)).filter { it != objective },
        groupDeck = (s.groupDeck).filter { it !in used },
        step = Step.INFLUENCE_TURNS,
        activePlayer = active,
        firstPlayer = active,
        pending = listOf(PendingDecision.InfluenceTurn(active)),
    )
    s = s.updateSide(Side.CIA) { st ->
        st.copy(
            board = cia.map { BoardGroup(it) },
            agentX = agentCia,
            agents = if (agentCia != null) st.agents + (agentCia to AgentStatus.ASSIGNED) else st.agents,
        )
    }
    s = s.updateSide(Side.KGB) { st ->
        st.copy(
            board = kgb.map { BoardGroup(it) },
            agentX = agentKgb,
            agents = if (agentKgb != null) st.agents + (agentKgb to AgentStatus.ASSIGNED) else st.agents,
        )
    }
    return s
}

/** Every one of the 57 cards sits in exactly one zone; no duplicates. */
fun assertZonesConsistent(s: GameState, catalog: Catalog) {
    val zones = mutableListOf<String>()
    zones += s.objectiveDeck; zones += s.objectiveDiscard; zones += listOfNotNull(s.objectiveId)
    zones += s.groupDeck; zones += s.groupDiscard
    for (side in Side.entries) {
        val st = s.side(side)
        zones += st.board.map { it.id }
        zones += st.agents.keys
        zones += st.captured
    }
    // The current objective is also in captured / deck once resolved; count it only once.
    val objectiveCounted = s.objectiveId
    val counts = zones.groupingBy { it }.eachCount()
    for (card in catalog.all) {
        val c = counts[card.id] ?: 0
        val expected = if (card.id == objectiveCounted && c == 2) 2 else 1
        if (c != expected) fail("Card ${card.id} appears $c times in step ${s.step}")
    }
    assertTrue(counts.keys.all { it in catalog.byId })
}
