package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.GamePhase
import com.arpk.cwacg.core.model.Side
import kotlinx.serialization.Serializable

/** What a player may know about an opponent agent. */
@Serializable
enum class PublicAgentStatus { IN_HQ_UNKNOWN, ASSIGNED_REVEALED, LEAVE, TERMINATED }

@Serializable
enum class PendingKind {
    CHOOSE_FIRST, ANALYST_REORDER, CHOOSE_AGENT, INFLUENCE_TURN, MEDIA_INSPECT, NOBEL, DOUBLE_AGENT_LEAVE,
    ROUND_REVIEW, OLYMPIC, SPACE_RACE,
}

/** Pending decision as seen by a viewer. Private card lists are only filled for the owner. */
@Serializable
data class PendingView(
    val kind: PendingKind,
    val owner: Side?,
    val cards: List<String> = emptyList(),
    val sourceGroupId: String? = null,
)

/**
 * Hidden-information-safe projection of [GameState] for one [viewer].
 * Contains no RNG state, no deck order and no hidden opponent choice.
 */
@Serializable
data class PlayerView(
    val viewer: Side,
    val matchId: String,
    val round: Int,
    val phase: GamePhase,
    val step: Step,
    val balanceHolder: Side,
    val firstPlayer: Side?,
    val activePlayer: Side?,
    val objectiveId: String?,
    val objectiveDeckCount: Int,
    val objectiveDiscard: List<String>,
    val groupDeckCount: Int,
    val groupDiscardTop: String?,
    val groupDiscardCount: Int,
    val boards: Map<Side, List<BoardGroup>>,
    val influence: Map<Side, Int>,
    val scores: Map<Side, Int>,
    val captured: Map<Side, List<String>>,
    val myAgents: Map<String, AgentStatus>,
    val opponentAgents: Map<String, PublicAgentStatus>,
    val myAgentX: String?,
    val opponentHasAgentX: Boolean,
    /** Opponent Agent X when legitimately known (public reveal, Summit Meeting, Double Agent intel). */
    val opponentAgentX: String?,
    val consecutivePasses: Int,
    val pending: List<PendingView>,
    val myAnalystPending: Boolean,
    val myDoubleAgentIntel: Boolean,
    val opponentAnalystPending: Boolean,
    val opponentDoubleAgentIntel: Boolean,
    val lastReport: RoundReport?,
    val log: List<LogEntry>,
    val outcome: Outcome?,
) {
    val current: PendingView? get() = pending.firstOrNull()
    val isMyDecision: Boolean get() = current != null && (current!!.owner == null || current!!.owner == viewer)
}

fun GameEngine.project(state: GameState, viewer: Side): PlayerView {
    val me = state.side(viewer)
    val opp = state.side(viewer.opponent)
    val oppAgentKnown = opp.agentX != null && (
        opp.agentXRevealed || me.summitIntel ||
            (state.step == Step.PLANNING_CHOICES && me.doubleAgentIntel)
        )
    return PlayerView(
        viewer = viewer,
        matchId = state.matchId,
        round = state.round,
        phase = state.phase,
        step = state.step,
        balanceHolder = state.balanceHolder,
        firstPlayer = state.firstPlayer,
        activePlayer = state.activePlayer,
        objectiveId = state.objectiveId,
        objectiveDeckCount = state.objectiveDeck.size,
        objectiveDiscard = state.objectiveDiscard,
        groupDeckCount = state.groupDeck.size,
        groupDiscardTop = state.groupDiscard.lastOrNull(),
        groupDiscardCount = state.groupDiscard.size,
        boards = state.sides.mapValues { it.value.board },
        influence = Side.entries.associateWith { influence(state, it) },
        scores = scores(state),
        captured = state.sides.mapValues { it.value.captured },
        myAgents = me.agents,
        opponentAgents = opp.agents.mapValues { (id, st) ->
            when (st) {
                AgentStatus.LEAVE -> PublicAgentStatus.LEAVE
                AgentStatus.TERMINATED -> PublicAgentStatus.TERMINATED
                AgentStatus.ASSIGNED -> if (oppAgentKnown && opp.agentX == id) PublicAgentStatus.ASSIGNED_REVEALED else PublicAgentStatus.IN_HQ_UNKNOWN
                AgentStatus.AVAILABLE -> PublicAgentStatus.IN_HQ_UNKNOWN
            }
        },
        myAgentX = me.agentX,
        opponentHasAgentX = opp.agentX != null,
        opponentAgentX = if (oppAgentKnown) opp.agentX else null,
        consecutivePasses = state.consecutivePasses,
        pending = state.pending.map { it.toView(viewer) },
        myAnalystPending = me.analystPending,
        myDoubleAgentIntel = me.doubleAgentIntel,
        opponentAnalystPending = opp.analystPending,
        opponentDoubleAgentIntel = opp.doubleAgentIntel,
        lastReport = state.lastReport,
        log = state.log.filter { it.visibleTo == null || it.visibleTo == viewer },
        outcome = state.outcome,
    )
}

private fun PendingDecision.toView(viewer: Side): PendingView {
    val mine = owner == null || owner == viewer
    return when (this) {
        is PendingDecision.ChooseFirstPlayer -> PendingView(PendingKind.CHOOSE_FIRST, owner)
        is PendingDecision.AnalystReorder -> PendingView(PendingKind.ANALYST_REORDER, owner, if (mine) cards else emptyList())
        is PendingDecision.ChooseAgent -> PendingView(PendingKind.CHOOSE_AGENT, owner)
        is PendingDecision.InfluenceTurn -> PendingView(PendingKind.INFLUENCE_TURN, owner)
        is PendingDecision.MediaInspect -> PendingView(PendingKind.MEDIA_INSPECT, owner, if (mine) listOf(cardId) else emptyList(), sourceGroupId)
        is PendingDecision.NobelOption -> PendingView(PendingKind.NOBEL, owner)
        is PendingDecision.DoubleAgentLeave -> PendingView(PendingKind.DOUBLE_AGENT_LEAVE, owner, choices)
        is PendingDecision.RoundReview -> PendingView(PendingKind.ROUND_REVIEW, owner)
        is PendingDecision.OlympicOption -> PendingView(PendingKind.OLYMPIC, owner, choices)
        is PendingDecision.SpaceRaceOption -> PendingView(PendingKind.SPACE_RACE, owner, if (mine) cards else emptyList())
    }
}
