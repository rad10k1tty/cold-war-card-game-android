package com.arpk.cwacg.feature.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arpk.cwacg.core.designsystem.R
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.LogEntry
import com.arpk.cwacg.engine.LogType

/** Localised, viewer-filtered log line. Private entries only reach their owner (filtered by the engine projection). */
@Composable
fun formatLog(e: LogEntry, viewer: Side): String {
    val p = LocalCardPresentation.current
    val side = e.side?.let { p.sideLabel(it) } ?: ""
    val c0 = e.cards.getOrNull(0)?.let { p.name(it) } ?: ""
    val c1 = e.cards.getOrNull(1)?.let { p.name(it) } ?: ""
    val all = e.cards.joinToString(", ") { p.name(it) }
    val v0 = e.values.getOrNull(0) ?: 0
    val v1 = e.values.getOrNull(1) ?: 0
    val v2 = e.values.getOrNull(2) ?: 0
    return when (e.type) {
        LogType.MATCH_STARTED -> stringResource(R.string.log_match_started)
        LogType.ROUND_STARTED -> stringResource(R.string.log_round_started, v0)
        LogType.OBJECTIVE_REVEALED -> stringResource(R.string.log_objective_revealed, c0)
        LogType.BALANCE_ASSIGNED -> stringResource(R.string.log_balance, side)
        LogType.GROUPS_SHUFFLED -> stringResource(R.string.log_groups_shuffled)
        LogType.ANALYST_REORDERED -> if (e.visibleTo != null) stringResource(R.string.log_analyst_private, all) else stringResource(R.string.log_analyst, side)
        LogType.FIRST_PLAYER_CHOSEN -> stringResource(R.string.log_first_player, side)
        LogType.AGENT_ASSIGNED -> stringResource(R.string.log_agent_assigned, side)
        LogType.AGENT_ASSIGNED_PRIVATE -> stringResource(R.string.log_agent_assigned_private, c0)
        LogType.NO_AGENT_AVAILABLE -> stringResource(R.string.log_no_agent, side)
        LogType.DOUBLE_AGENT_INTEL_SEEN -> stringResource(R.string.log_intel_seen, c0)
        LogType.LEAVE_RETURNED -> stringResource(R.string.log_leave_returned, side, all)
        LogType.RECRUITED, LogType.RECRUITED_PRIVATE -> stringResource(R.string.log_recruited, side, c0)
        LogType.ACTIVATED -> if (c1.isNotEmpty()) stringResource(R.string.log_activated_target, side, c0, c1) else stringResource(R.string.log_activated, side, c0)
        LogType.GROUP_DESTROYED -> stringResource(R.string.log_destroyed, c0, side)
        LogType.GROUP_MOVED -> stringResource(R.string.log_moved, c0, side)
        LogType.GROUP_TOGGLED -> stringResource(if (v0 == 1) R.string.log_toggled_mobilized else R.string.log_toggled_ready, c0)
        LogType.MEDIA_INSPECTED -> stringResource(R.string.log_media_inspected, side)
        LogType.MEDIA_RECRUITED -> stringResource(R.string.log_media_recruited, side, c0)
        LogType.MEDIA_DISCARDED -> stringResource(R.string.log_media_discarded, side, c0)
        LogType.MEDIA_KEPT -> if (e.visibleTo != null) stringResource(R.string.log_media_kept_private, c0) else stringResource(R.string.log_media_kept, side)
        LogType.PASSED -> stringResource(R.string.log_passed, side, v0)
        LogType.EVENT_USED -> stringResource(R.string.log_event_used, side, c0, v0)
        LogType.LIVE_BENEFIT_RECRUITED -> stringResource(R.string.log_live_benefit, side, c0)
        LogType.NUCLEAR_DISCARDED -> stringResource(R.string.log_nuclear, side, all)
        LogType.SUMMIT_REVEALED -> stringResource(R.string.log_summit, c0)
        LogType.INFLUENCE_ENDED -> stringResource(R.string.log_influence_ended)
        LogType.CEASE_FIRE -> stringResource(R.string.log_cease_fire, p.sideLabel(Side.CIA), v0, p.sideLabel(Side.KGB), v1, v2)
        LogType.TOKEN_PLACED -> stringResource(R.string.log_token, side)
        LogType.BIAS_DECIDED -> stringResource(R.string.log_bias, side, p.categoryLabel(Category.entries[v0]))
        LogType.TIE_UNRESOLVED -> stringResource(R.string.review_tie_unresolved)
        LogType.CIVIL_DISORDER -> stringResource(R.string.log_disorder, side)
        LogType.AGENT_REVEALED -> stringResource(R.string.log_agent_revealed, side, c0)
        LogType.AGENT_TERMINATED -> stringResource(R.string.log_terminated, side, c0)
        LogType.AGENT_IMMUNE -> stringResource(R.string.log_immune, side, c0)
        LogType.AGENT_SAVED_BY_NOBEL -> stringResource(R.string.log_nobel_saved, side, c0)
        LogType.OBJECTIVE_CLAIMED -> stringResource(R.string.log_claimed, side, c0)
        LogType.OBJECTIVE_TO_BOTTOM -> stringResource(R.string.log_to_bottom, c0)
        LogType.MASTER_SPY_EFFECT -> stringResource(R.string.log_master_spy, side)
        LogType.DOUBLE_AGENT_LEAVE -> stringResource(R.string.log_double_agent_leave, side, c0)
        LogType.DOUBLE_AGENT_INTEL -> stringResource(R.string.log_double_agent_intel, side)
        LogType.ANALYST_EFFECT -> stringResource(R.string.log_analyst_effect, side)
        LogType.ASSASSIN_EFFECT -> stringResource(R.string.log_assassin, side)
        LogType.DIRECTOR_EFFECT -> stringResource(R.string.log_director, side, c0)
        LogType.AGENT_NO_EFFECT -> stringResource(R.string.log_no_effect, side, c0)
        LogType.AGENT_SKIPPED_PAIR -> stringResource(R.string.log_skipped_pair, side, c0)
        LogType.AGENTS_TO_LEAVE -> stringResource(if (v0 == 1) R.string.log_to_leave else R.string.log_to_hq, side, c0)
        LogType.GROUPS_DISCARDED -> stringResource(R.string.log_groups_discarded)
        LogType.OLYMPIC_RESTORED -> stringResource(R.string.log_olympic, side, c0)
        LogType.SPACE_RACE_REORDERED -> if (e.visibleTo != null) stringResource(R.string.log_space_race_private, all) else stringResource(R.string.log_space_race, side)
        LogType.SCORES -> stringResource(R.string.log_scores, p.sideLabel(Side.CIA), v0, p.sideLabel(Side.KGB), v1)
        LogType.EXTENDED_MATCH -> stringResource(R.string.game_extended_match)
        LogType.GAME_OVER -> if (e.side != null) stringResource(R.string.result_winner, side) else stringResource(R.string.result_draw)
    }
}
