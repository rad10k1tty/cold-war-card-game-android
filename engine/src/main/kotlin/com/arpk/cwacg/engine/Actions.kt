package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Side
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Player commands. Every command names its [actor]; illegal commands are rejected without state change. */
@Serializable
sealed interface GameAction {
    val actor: Side

    @Serializable @SerialName("choose_first")
    data class ChooseFirst(override val actor: Side, val first: Side) : GameAction

    /** Analyst: new order of the inspected top group cards (index 0 = new top). */
    @Serializable @SerialName("reorder_groups")
    data class ReorderGroups(override val actor: Side, val order: List<String>) : GameAction

    @Serializable @SerialName("assign_agent")
    data class AssignAgent(override val actor: Side, val agentId: String) : GameAction

    @Serializable @SerialName("recruit")
    data class Recruit(override val actor: Side) : GameAction

    /** Mobilize [groupId] and use its faction power on [targetId] (null for media). */
    @Serializable @SerialName("activate")
    data class Activate(override val actor: Side, val groupId: String, val targetId: String? = null) : GameAction

    @Serializable @SerialName("pass")
    data class Pass(override val actor: Side) : GameAction

    @Serializable @SerialName("media_decision")
    data class MediaDecision(override val actor: Side, val choice: MediaChoice) : GameAction

    @Serializable @SerialName("live_benefit")
    data class UseLiveBenefit(override val actor: Side) : GameAction

    /** Nuclear Escalation; [discardOrder] = order in which military groups go to the discard (last = top). */
    @Serializable @SerialName("nuclear_escalation")
    data class UseNuclearEscalation(override val actor: Side, val discardOrder: List<String>) : GameAction

    @Serializable @SerialName("summit_meeting")
    data class UseSummitMeeting(override val actor: Side) : GameAction

    @Serializable @SerialName("nobel")
    data class NobelDecision(override val actor: Side, val use: Boolean) : GameAction

    @Serializable @SerialName("double_agent_leave")
    data class DoubleAgentLeave(override val actor: Side, val agentId: String) : GameAction

    @Serializable @SerialName("continue")
    data class Continue(override val actor: Side) : GameAction

    /** Olympic Games: restore [agentId] on leave, or decline with null. */
    @Serializable @SerialName("olympic")
    data class OlympicDecision(override val actor: Side, val agentId: String?) : GameAction

    /** Space Race: new order of the inspected objective cards, or decline with null. */
    @Serializable @SerialName("space_race")
    data class SpaceRaceDecision(override val actor: Side, val order: List<String>?) : GameAction
}

sealed interface Transition {
    data class Accepted(val state: GameState) : Transition
    data class Rejected(val reason: String) : Transition
}
