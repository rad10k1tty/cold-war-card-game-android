package com.arpk.cwacg.engine.ai

import com.arpk.cwacg.core.model.Catalog
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.AgentStatus
import com.arpk.cwacg.engine.GameState
import com.arpk.cwacg.engine.PendingDecision
import com.arpk.cwacg.engine.PendingKind
import com.arpk.cwacg.engine.PendingView
import com.arpk.cwacg.engine.PlayerView
import com.arpk.cwacg.engine.PublicAgentStatus
import com.arpk.cwacg.engine.Rng
import com.arpk.cwacg.engine.SideState

/**
 * Builds a complete, rules-consistent [GameState] from a [PlayerView] by sampling every piece of
 * hidden information uniformly among the hypotheses compatible with what the viewer knows.
 * The AI never receives the real hidden state (TECHNICAL_SPEC §9).
 */
class Determinizer(private val catalog: Catalog) {

    fun sample(view: PlayerView, rng: Rng): GameState {
        val me = view.viewer
        val opp = me.opponent

        // ---- groups: everything not visible is split between the deck and the hidden part of the discard pile
        val visibleGroups = view.boards.values.flatten().map { it.id }.toSet() +
            setOfNotNull(view.groupDiscardTop) + peekedGroups(view)
        val unknownGroups = rng.shuffled(catalog.groups.map { it.id }.filter { it !in visibleGroups })
        val peekTop = peekedGroups(view) // cards whose position (deck top) the viewer knows
        val deckHidden = view.groupDeckCount - peekTop.size
        val deck = peekTop + unknownGroups.take(deckHidden.coerceAtLeast(0))
        val discardHidden = unknownGroups.drop(deckHidden.coerceAtLeast(0)).take((view.groupDiscardCount - 1).coerceAtLeast(0))
        val discard = discardHidden + listOfNotNull(view.groupDiscardTop)

        // ---- objectives
        val knownObjectives = view.captured.values.flatten().toSet() + view.objectiveDiscard + setOfNotNull(view.objectiveId) +
            spaceRacePeek(view)
        val unknownObjectives = rng.shuffled(catalog.objectives.map { it.id }.filter { it !in knownObjectives })
        val objectiveDeck = (spaceRacePeek(view) + unknownObjectives).take(view.objectiveDeckCount)

        // ---- agents
        val myState = SideState(
            board = view.boards.getValue(me),
            agents = view.myAgents,
            agentX = view.myAgentX,
            agentXRevealed = false,
            captured = view.captured.getValue(me),
            analystPending = view.myAnalystPending,
            doubleAgentIntel = view.myDoubleAgentIntel,
        )
        val oppAgents = view.opponentAgents.mapValues { (_, st) ->
            when (st) {
                PublicAgentStatus.LEAVE -> AgentStatus.LEAVE
                PublicAgentStatus.TERMINATED -> AgentStatus.TERMINATED
                PublicAgentStatus.ASSIGNED_REVEALED -> AgentStatus.ASSIGNED
                PublicAgentStatus.IN_HQ_UNKNOWN -> AgentStatus.AVAILABLE
            }
        }.toMutableMap()
        var oppX: String? = view.opponentAgentX
        if (view.opponentHasAgentX && oppX == null) {
            val candidates = oppAgents.filterValues { it == AgentStatus.AVAILABLE }.keys.sorted()
            if (candidates.isNotEmpty()) {
                oppX = rng.pick(candidates)
                oppAgents[oppX] = AgentStatus.ASSIGNED
            }
        }
        val oppState = SideState(
            board = view.boards.getValue(opp),
            agents = oppAgents,
            agentX = oppX,
            agentXRevealed = view.opponentAgentX != null && view.phase.ordinal >= com.arpk.cwacg.core.model.GamePhase.CEASE_FIRE.ordinal,
            captured = view.captured.getValue(opp),
            analystPending = view.opponentAnalystPending,
            doubleAgentIntel = view.opponentDoubleAgentIntel,
        )

        val pending = view.pending.map { it.toDecision(deck, objectiveDeck) }

        return GameState(
            matchId = view.matchId,
            seed = 0L,
            rng = rng.nextLong(),
            round = view.round,
            step = view.step,
            balanceHolder = view.balanceHolder,
            firstPlayer = view.firstPlayer,
            activePlayer = view.activePlayer,
            objectiveId = view.objectiveId,
            objectiveDeck = objectiveDeck,
            objectiveDiscard = view.objectiveDiscard,
            groupDeck = deck,
            groupDiscard = discard,
            sides = mapOf(me to myState, opp to oppState),
            consecutivePasses = view.consecutivePasses,
            pending = pending,
            resolution = null,
            lastReport = view.lastReport,
            outcome = view.outcome,
        )
    }

    private fun peekedGroups(view: PlayerView): List<String> {
        val c = view.current ?: return emptyList()
        return when (c.kind) {
            PendingKind.MEDIA_INSPECT, PendingKind.ANALYST_REORDER -> if (c.owner == view.viewer) c.cards else emptyList()
            else -> emptyList()
        }
    }

    private fun spaceRacePeek(view: PlayerView): List<String> {
        val c = view.current ?: return emptyList()
        return if (c.kind == PendingKind.SPACE_RACE && c.owner == view.viewer) c.cards else emptyList()
    }

    private fun PendingView.toDecision(deck: List<String>, objectives: List<String>): PendingDecision = when (kind) {
        PendingKind.CHOOSE_FIRST -> PendingDecision.ChooseFirstPlayer(owner!!)
        PendingKind.ANALYST_REORDER -> PendingDecision.AnalystReorder(owner!!, cards.ifEmpty { deck.take(3) })
        PendingKind.CHOOSE_AGENT -> PendingDecision.ChooseAgent(owner!!)
        PendingKind.INFLUENCE_TURN -> PendingDecision.InfluenceTurn(owner!!)
        PendingKind.MEDIA_INSPECT -> PendingDecision.MediaInspect(owner!!, cards.firstOrNull() ?: deck.first(), sourceGroupId ?: "")
        PendingKind.NOBEL -> PendingDecision.NobelOption(owner!!)
        PendingKind.DOUBLE_AGENT_LEAVE -> PendingDecision.DoubleAgentLeave(owner!!, cards)
        PendingKind.ROUND_REVIEW -> PendingDecision.RoundReview(owner)
        PendingKind.OLYMPIC -> PendingDecision.OlympicOption(owner!!, cards)
        PendingKind.SPACE_RACE -> PendingDecision.SpaceRaceOption(owner!!, cards.ifEmpty { objectives.take(3) })
    }
}
