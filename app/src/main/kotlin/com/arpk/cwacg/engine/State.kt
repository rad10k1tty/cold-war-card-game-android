package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.GamePhase
import com.arpk.cwacg.core.model.Side
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val STATE_SCHEMA_VERSION = 1
const val VICTORY_POINTS = 100

/** Centralised agent status; transitions only happen inside [GameEngine]. */
@Serializable
enum class AgentStatus { AVAILABLE, ASSIGNED, LEAVE, TERMINATED }

@Serializable
data class BoardGroup(val id: String, val mobilized: Boolean = false)

/** Fine-grained engine step. [GamePhase] is derived from it for display. */
@Serializable
enum class Step(val phase: GamePhase) {
    BRIEFING_DECISIONS(GamePhase.BRIEFING),
    PLANNING_CHOICES(GamePhase.PLANNING),
    INFLUENCE_TURNS(GamePhase.INFLUENCE),
    CEASE_FIRE_DECISIONS(GamePhase.CEASE_FIRE),
    DEBRIEF_RESOLVE(GamePhase.DEBRIEFING),
    ROUND_REVIEW(GamePhase.DEBRIEFING),
    DETENTE_EVENTS(GamePhase.DETENTE),
    GAME_OVER(GamePhase.GAME_OVER),
}

@Serializable
data class SideState(
    val board: List<BoardGroup> = emptyList(),
    /** Agent id -> status, for this side's six agents. */
    val agents: Map<String, AgentStatus>,
    /** Agent X assigned this round (secret until revealed). */
    val agentX: String? = null,
    /** Agent X has been publicly revealed (cease-fire disorder or debriefing). */
    val agentXRevealed: Boolean = false,
    /** Agent X has already been handled during cease-fire (civil disorder) and does not resolve. */
    val agentXHandledAtCeaseFire: Boolean = false,
    /** Captured objective/event card ids, in capture order. */
    val captured: List<String> = emptyList(),
    /** Successful Analyst: reorder top three groups at next briefing. */
    val analystPending: Boolean = false,
    /** Non-dominant Double Agent: may see the opponent's Agent X before choosing next planning. */
    val doubleAgentIntel: Boolean = false,
    /** Summit Meeting used this round: this side privately knows the opponent's Agent X. */
    val summitIntel: Boolean = false,
)

@Serializable
enum class MediaChoice { RECRUIT, DISCARD, KEEP }

@Serializable
enum class OutcomeReason { VICTORY_POINTS, OBJECTIVES_EXHAUSTED }

@Serializable
data class Outcome(val winner: Side?, val reason: OutcomeReason, val scores: Map<Side, Int>)

/** Working data of the current cease-fire / debriefing. */
@Serializable
data class Resolution(
    val influence: Map<Side, Int>,
    val stability: Int,
    val disorder: List<Side>,
    /** Side that placed its domination token (null: no token placed). */
    val dominant: Side?,
    /** Bias category that decided an influence tie, if any. */
    val biasCategory: Category? = null,
    /** True when the bias comparison could not decide a tie (both sides have no groups). */
    val tieUnresolved: Boolean = false,
    val claimedByDisorder: Boolean = false,
    val objectiveResolved: Boolean = false,
    val objectiveRecipient: Side? = null,
    val objectiveToBottom: Boolean = false,
    val nobelUsed: List<Side> = emptyList(),
    /** Sides whose Agent X resolves in debriefing, in resolution order. */
    val debriefOrder: List<Side> = emptyList(),
    val cursor: Int = 0,
    val directorClaims: Map<Side, String> = emptyMap(),
    val terminated: List<String> = emptyList(),
    val revealed: Map<Side, String> = emptyMap(),
)

/** Public summary of the last completed cease-fire + debriefing. */
@Serializable
data class RoundReport(
    val round: Int,
    val objectiveId: String,
    val influence: Map<Side, Int>,
    val stability: Int,
    val disorder: List<Side>,
    val dominant: Side?,
    val biasCategory: Category?,
    val tieUnresolved: Boolean,
    val revealed: Map<Side, String>,
    val objectiveRecipient: Side?,
    val objectiveToBottom: Boolean,
    val directorClaims: Map<Side, String>,
    val terminated: List<String>,
)

@Serializable
sealed interface PendingDecision {
    /** Player who must act, or null when either player may acknowledge. */
    val owner: Side?

    @Serializable @SerialName("choose_first")
    data class ChooseFirstPlayer(override val owner: Side) : PendingDecision

    @Serializable @SerialName("analyst_reorder")
    data class AnalystReorder(override val owner: Side, val cards: List<String>) : PendingDecision

    @Serializable @SerialName("choose_agent")
    data class ChooseAgent(override val owner: Side) : PendingDecision

    @Serializable @SerialName("influence_turn")
    data class InfluenceTurn(override val owner: Side) : PendingDecision

    @Serializable @SerialName("media_inspect")
    data class MediaInspect(override val owner: Side, val cardId: String, val sourceGroupId: String) : PendingDecision

    @Serializable @SerialName("nobel")
    data class NobelOption(override val owner: Side) : PendingDecision

    @Serializable @SerialName("double_agent_leave")
    data class DoubleAgentLeave(override val owner: Side, val choices: List<String>) : PendingDecision

    @Serializable @SerialName("round_review")
    data class RoundReview(override val owner: Side? = null) : PendingDecision

    @Serializable @SerialName("olympic")
    data class OlympicOption(override val owner: Side, val choices: List<String>) : PendingDecision

    @Serializable @SerialName("space_race")
    data class SpaceRaceOption(override val owner: Side, val cards: List<String>) : PendingDecision
}

/** Log entry. [visibleTo] = null means public; otherwise only that side may see it. */
@Serializable
data class LogEntry(
    val round: Int,
    val type: LogType,
    val side: Side? = null,
    val cards: List<String> = emptyList(),
    val values: List<Int> = emptyList(),
    val visibleTo: Side? = null,
)

@Serializable
enum class LogType {
    MATCH_STARTED, ROUND_STARTED, OBJECTIVE_REVEALED, BALANCE_ASSIGNED, GROUPS_SHUFFLED, ANALYST_REORDERED,
    FIRST_PLAYER_CHOSEN, AGENT_ASSIGNED, AGENT_ASSIGNED_PRIVATE, NO_AGENT_AVAILABLE, DOUBLE_AGENT_INTEL_SEEN, LEAVE_RETURNED,
    RECRUITED, RECRUITED_PRIVATE, ACTIVATED, GROUP_DESTROYED, GROUP_MOVED, GROUP_TOGGLED, MEDIA_INSPECTED, MEDIA_RECRUITED,
    MEDIA_DISCARDED, MEDIA_KEPT, PASSED, EVENT_USED, LIVE_BENEFIT_RECRUITED, NUCLEAR_DISCARDED, SUMMIT_REVEALED,
    INFLUENCE_ENDED, CEASE_FIRE, TOKEN_PLACED, BIAS_DECIDED, TIE_UNRESOLVED, CIVIL_DISORDER, AGENT_REVEALED,
    AGENT_TERMINATED, AGENT_IMMUNE, AGENT_SAVED_BY_NOBEL, OBJECTIVE_CLAIMED, OBJECTIVE_TO_BOTTOM,
    MASTER_SPY_EFFECT, DOUBLE_AGENT_LEAVE, DOUBLE_AGENT_INTEL, ANALYST_EFFECT, ASSASSIN_EFFECT, DIRECTOR_EFFECT,
    AGENT_NO_EFFECT, AGENT_SKIPPED_PAIR, AGENTS_TO_LEAVE, GROUPS_DISCARDED, OLYMPIC_RESTORED, SPACE_RACE_REORDERED,
    SCORES, EXTENDED_MATCH, GAME_OVER,
}

@Serializable
data class GameState(
    val schemaVersion: Int = STATE_SCHEMA_VERSION,
    val matchId: String,
    val seed: Long,
    val rng: Long,
    val round: Int = 0,
    val step: Step = Step.BRIEFING_DECISIONS,
    val balanceHolder: Side,
    val firstPlayer: Side? = null,
    val activePlayer: Side? = null,
    val objectiveId: String? = null,
    /** Index 0 = top of the facedown objective deck. */
    val objectiveDeck: List<String>,
    val objectiveDiscard: List<String> = emptyList(),
    /** Index 0 = top of the facedown group deck. */
    val groupDeck: List<String>,
    /** Last element = top (faceup) card of the group discard pile. */
    val groupDiscard: List<String> = emptyList(),
    val sides: Map<Side, SideState>,
    val consecutivePasses: Int = 0,
    /** Decision queue; the first element is the decision currently awaited. */
    val pending: List<PendingDecision> = emptyList(),
    val resolution: Resolution? = null,
    val lastCeaseFireWinner: Side? = null,
    val lastBothDisorder: Boolean = false,
    val lastReport: RoundReport? = null,
    val log: List<LogEntry> = emptyList(),
    val outcome: Outcome? = null,
    val actionCount: Int = 0,
) {
    val phase: GamePhase get() = step.phase
    val current: PendingDecision? get() = pending.firstOrNull()
    fun side(s: Side): SideState = sides.getValue(s)
}
