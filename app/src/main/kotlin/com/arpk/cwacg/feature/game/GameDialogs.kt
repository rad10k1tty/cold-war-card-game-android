package com.arpk.cwacg.feature.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arpk.cwacg.R
import com.arpk.cwacg.core.designsystem.card.CardBackFace
import com.arpk.cwacg.core.designsystem.card.CardVisualState
import com.arpk.cwacg.core.designsystem.card.CatalogCard
import com.arpk.cwacg.core.designsystem.card.FlippableCard
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.component.CardDetailsSheet
import com.arpk.cwacg.core.designsystem.component.DangerButton
import com.arpk.cwacg.core.designsystem.component.GameSheet
import com.arpk.cwacg.core.designsystem.component.KeyValueRow
import com.arpk.cwacg.core.designsystem.component.PrimaryButton
import com.arpk.cwacg.core.designsystem.component.SecondaryButton
import com.arpk.cwacg.core.designsystem.component.SectionTitle
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.model.CardType
import com.arpk.cwacg.core.model.EventKind
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.AgentStatus
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.LogType
import com.arpk.cwacg.engine.MediaChoice
import com.arpk.cwacg.engine.OutcomeReason
import com.arpk.cwacg.engine.PendingKind
import com.arpk.cwacg.engine.PlayerView
import com.arpk.cwacg.engine.PublicAgentStatus

// ===================================================================================== shells

@Composable
internal fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CwColors.Surface,
        title = { Text(title, color = CwColors.Text) },
        text = { Text(text, color = CwColors.Text) },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text(confirm.uppercase(), color = CwColors.Gold) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel).uppercase(), color = CwColors.Muted) } },
    )
}

// ===================================================================================== decisions

@Composable
internal fun DecisionOverlay(ui: GameUiState.Ready, submit: (GameAction) -> Unit) {
    val kind = ui.view.current?.kind ?: return
    if (kind == PendingKind.INFLUENCE_TURN) return // handled by the board + action bar
    var minimized by rememberSaveable(ui.view.current, ui.view.round) { mutableStateOf(false) }
    if (minimized) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), contentAlignment = Alignment.BottomCenter) {
            PrimaryButton(stringResource(R.string.action_return_to_decision), { minimized = false }, Modifier.fillMaxWidth().padding(bottom = 96.dp))
        }
        return
    }
    val minimize = { minimized = true }
    when (kind) {
        PendingKind.CHOOSE_FIRST -> ChooseFirstSheet(ui, submit, minimize)
        PendingKind.ANALYST_REORDER -> ReorderSheet(
            title = stringResource(R.string.analyst_title),
            text = stringResource(R.string.analyst_text),
            cards = ui.view.current!!.cards,
            declinable = false,
            onMinimize = minimize,
        ) { order -> submit(GameAction.ReorderGroups(ui.viewer, order!!)) }
        PendingKind.CHOOSE_AGENT -> AgentSelectionSheet(ui, submit, minimize)
        PendingKind.MEDIA_INSPECT -> MediaSheet(ui, submit, minimize)
        PendingKind.NOBEL -> EventOptionSheet(
            title = stringResource(R.string.nobel_title),
            text = stringResource(R.string.nobel_text),
            eventId = EventKind.NOBEL_PEACE_PRIZE.cardId,
            onUse = { submit(GameAction.NobelDecision(ui.viewer, true)) },
            onDecline = { submit(GameAction.NobelDecision(ui.viewer, false)) },
            onMinimize = minimize,
        )
        PendingKind.DOUBLE_AGENT_LEAVE -> AgentChoiceSheet(
            title = stringResource(R.string.double_agent_title),
            text = stringResource(R.string.double_agent_text),
            agents = ui.view.current!!.cards,
            onMinimize = minimize,
            onDecline = null,
        ) { submit(GameAction.DoubleAgentLeave(ui.viewer, it)) }
        PendingKind.ROUND_REVIEW -> RoundReviewSheet(ui, onContinue = { submit(GameAction.Continue(ui.viewer)) }, onMinimize = minimize)
        PendingKind.OLYMPIC -> AgentChoiceSheet(
            title = stringResource(R.string.olympic_title),
            text = stringResource(R.string.olympic_text),
            agents = ui.view.current!!.cards,
            onMinimize = minimize,
            onDecline = { submit(GameAction.OlympicDecision(ui.viewer, null)) },
        ) { submit(GameAction.OlympicDecision(ui.viewer, it)) }
        PendingKind.SPACE_RACE -> ReorderSheet(
            title = stringResource(R.string.space_race_title),
            text = stringResource(R.string.space_race_text),
            cards = ui.view.current!!.cards,
            declinable = true,
            onMinimize = minimize,
        ) { order -> submit(GameAction.SpaceRaceDecision(ui.viewer, order)) }
        PendingKind.INFLUENCE_TURN -> Unit
    }
}

@Composable
private fun ChooseFirstSheet(ui: GameUiState.Ready, submit: (GameAction) -> Unit, minimize: () -> Unit) {
    val p = LocalCardPresentation.current
    GameSheet(stringResource(R.string.initiative_title), onDismiss = null, onMinimize = minimize) {
        Text(stringResource(R.string.initiative_text), color = CwColors.Text)
        ui.view.objectiveId?.let { CatalogCard(p, it, Modifier.width(180.dp).align(Alignment.CenterHorizontally)) }
        for (side in Side.entries) {
            PrimaryButton(stringResource(R.string.initiative_first, p.sideLabel(side)), { submit(GameAction.ChooseFirst(ui.viewer, side)) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AgentSelectionSheet(ui: GameUiState.Ready, submit: (GameAction) -> Unit, minimize: () -> Unit) {
    val p = LocalCardPresentation.current
    val v = ui.view
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val legalIds = ui.legal.filterIsInstance<GameAction.AssignAgent>().map { it.agentId }.toSet()
    GameSheet(stringResource(R.string.planning_title), onDismiss = null, onMinimize = minimize) {
        Text(stringResource(R.string.planning_text), color = CwColors.Text)
        v.opponentAgentX?.let {
            Text(stringResource(R.string.planning_intel, p.name(it)), color = CwColors.Success, fontWeight = FontWeight.Bold)
        }
        val agents = p.catalog.agentsOf(ui.viewer)
        // Phones: 2 cards per row (≈150 dp wide, numbers readable); tablets / landscape: 3 per row.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 560.dp) 3 else 2
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (row in agents.chunked(columns)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        for (agent in row) {
                            val id = agent.id
                            val status = v.myAgents[id] ?: AgentStatus.AVAILABLE
                            val available = id in legalIds
                            Column(
                                Modifier.weight(1f).clickable(enabled = available) { selected = id },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CatalogCard(
                                    p, id, Modifier.fillMaxWidth(),
                                    state = CardVisualState(selected = selected == id, disabled = !available, statusLabel = if (!available) p.label(statusKey(status)) else null),
                                )
                                // The key facts repeated at normal text size under the card.
                                Text(
                                    "${p.label("initiative")}: ${agent.initiative}",
                                    color = CwColors.Gold, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                Text(
                                    p.label(statusKey(status)),
                                    color = if (available) CwColors.Success else CwColors.Muted,
                                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                                )
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        selected?.let { id ->
            Text(p.model(id).description, color = CwColors.Text, style = MaterialTheme.typography.bodyMedium)
        }
        PrimaryButton(
            stringResource(R.string.planning_assign),
            { selected?.let { submit(GameAction.AssignAgent(ui.viewer, it)) } },
            Modifier.fillMaxWidth(),
            enabled = selected != null && selected in legalIds,
        )
        Text(stringResource(R.string.planning_secret_note), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MediaSheet(ui: GameUiState.Ready, submit: (GameAction) -> Unit, minimize: () -> Unit) {
    val p = LocalCardPresentation.current
    val card = ui.view.current!!.cards.firstOrNull() ?: return
    val options = ui.legal.filterIsInstance<GameAction.MediaDecision>().map { it.choice }.toSet()
    GameSheet(stringResource(R.string.media_title), onDismiss = null, onMinimize = minimize) {
        Text(stringResource(R.string.media_text), color = CwColors.Text)
        var flipped by remember { mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(Unit) { flipped = true }
        FlippableCard(
            showFront = flipped,
            front = { CatalogCard(p, card, Modifier.width(180.dp)) },
            back = { CatalogCard(p, card, Modifier.width(180.dp), faceUp = false) },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        PrimaryButton(stringResource(R.string.media_recruit), { submit(GameAction.MediaDecision(ui.viewer, MediaChoice.RECRUIT)) }, Modifier.fillMaxWidth(), enabled = MediaChoice.RECRUIT in options)
        if (MediaChoice.RECRUIT !in options) Text(stringResource(R.string.media_recruit_blocked), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        SecondaryButton(stringResource(R.string.media_discard), { submit(GameAction.MediaDecision(ui.viewer, MediaChoice.DISCARD)) }, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.media_keep), { submit(GameAction.MediaDecision(ui.viewer, MediaChoice.KEEP)) }, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun ReorderSheet(
    title: String,
    text: String,
    cards: List<String>,
    declinable: Boolean,
    onMinimize: (() -> Unit)?,
    onDone: (List<String>?) -> Unit,
) {
    val p = LocalCardPresentation.current
    var order by remember(cards) { mutableStateOf(cards) }
    GameSheet(title, onDismiss = null, onMinimize = onMinimize) {
        Text(text, color = CwColors.Text)
        order.forEachIndexed { index, id ->
            Row(
                Modifier.fillMaxWidth().background(CwColors.Surface, RoundedCornerShape(8.dp)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${index + 1}", color = CwColors.Gold, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(28.dp))
                CatalogCard(p, id, Modifier.width(72.dp))
                Spacer(Modifier.width(8.dp))
                Text(p.name(id), color = CwColors.Text, modifier = Modifier.weight(1f))
                IconButton(onClick = { if (index > 0) order = order.toMutableList().also { it.add(index - 1, it.removeAt(index)) } }, enabled = index > 0, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.action_move_up, p.name(id)), tint = CwColors.Gold)
                }
                IconButton(onClick = { if (index < order.lastIndex) order = order.toMutableList().also { it.add(index + 1, it.removeAt(index)) } }, enabled = index < order.lastIndex, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.action_move_down, p.name(id)), tint = CwColors.Gold)
                }
            }
        }
        Text(stringResource(R.string.reorder_top_hint), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        PrimaryButton(stringResource(R.string.action_confirm_order), { onDone(order) }, Modifier.fillMaxWidth())
        if (declinable) SecondaryButton(stringResource(R.string.action_decline), { onDone(null) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun EventOptionSheet(title: String, text: String, eventId: String, onUse: () -> Unit, onDecline: () -> Unit, onMinimize: () -> Unit) {
    val p = LocalCardPresentation.current
    val vp = p.catalog.objective(eventId).vp
    GameSheet(title, onDismiss = null, onMinimize = onMinimize) {
        Text(text, color = CwColors.Text)
        CatalogCard(p, eventId, Modifier.width(180.dp).align(Alignment.CenterHorizontally))
        Text(stringResource(R.string.event_cost, vp), color = CwColors.Error)
        DangerButton(stringResource(R.string.event_use), onUse, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.action_decline), onDecline, Modifier.fillMaxWidth())
    }
}

@Composable
private fun AgentChoiceSheet(title: String, text: String, agents: List<String>, onMinimize: () -> Unit, onDecline: (() -> Unit)?, onPick: (String) -> Unit) {
    val p = LocalCardPresentation.current
    var selected by remember { mutableStateOf<String?>(null) }
    GameSheet(title, onDismiss = null, onMinimize = onMinimize) {
        Text(text, color = CwColors.Text)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(agents, key = { it }) { id ->
                Box(Modifier.clickable { selected = id }) {
                    CatalogCard(p, id, Modifier.width(120.dp), state = CardVisualState(selected = selected == id))
                }
            }
        }
        PrimaryButton(stringResource(R.string.action_confirm), { selected?.let(onPick) }, Modifier.fillMaxWidth(), enabled = selected != null)
        if (onDecline != null) SecondaryButton(stringResource(R.string.action_decline), onDecline, Modifier.fillMaxWidth())
    }
}

// ===================================================================================== round review

@Composable
private fun RoundReviewSheet(ui: GameUiState.Ready, onContinue: () -> Unit, onMinimize: () -> Unit) {
    val r = ui.view.lastReport ?: return
    val p = LocalCardPresentation.current
    GameSheet(stringResource(R.string.review_title, r.round), onDismiss = null, onMinimize = onMinimize) {
        SectionTitle(stringResource(R.string.phase_cease_fire))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CatalogCard(p, r.objectiveId, Modifier.width(110.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (side in Side.entries) {
                    val inf = r.influence.getValue(side)
                    val disorder = side in r.disorder
                    Text(
                        stringResource(R.string.review_influence, p.sideLabel(side), inf, r.stability) +
                            if (disorder) " — " + stringResource(R.string.review_disorder) else "",
                        color = if (disorder) CwColors.Error else CwColors.Text,
                    )
                }
                val dom = r.dominant
                Text(
                    if (dom != null) stringResource(R.string.review_dominant, p.sideLabel(dom)) else stringResource(R.string.review_no_dominant),
                    color = CwColors.Gold, fontWeight = FontWeight.Bold,
                )
                r.biasCategory?.let { Text(stringResource(R.string.review_bias, p.categoryLabel(it)), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall) }
                if (r.tieUnresolved) Text(stringResource(R.string.review_tie_unresolved), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        SectionTitle(stringResource(R.string.phase_debriefing))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (side in Side.entries) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.sideLabel(side), color = CwColors.side(side), fontWeight = FontWeight.Bold)
                    val agent = r.revealed[side]
                    if (agent != null) {
                        CatalogCard(p, agent, Modifier.width(110.dp), state = CardVisualState(statusLabel = if (agent in r.terminated) p.label("terminated") else null))
                    } else {
                        Text(stringResource(R.string.game_no_agent), color = CwColors.Muted)
                    }
                }
            }
        }
        val entries = ui.view.log.filter { it.round == r.round && it.type in REVIEW_TYPES }
        for (e in entries) Text("• " + formatLog(e, ui.viewer), color = CwColors.Text, style = MaterialTheme.typography.bodyMedium)
        val recipient = r.objectiveRecipient
        Text(
            when {
                recipient != null -> stringResource(R.string.review_recipient, p.name(r.objectiveId), p.sideLabel(recipient))
                r.objectiveToBottom -> stringResource(R.string.review_to_bottom, p.name(r.objectiveId))
                else -> ""
            },
            color = CwColors.Gold, style = MaterialTheme.typography.titleSmall,
        )
        for ((side, id) in r.directorClaims) Text(stringResource(R.string.review_director, p.sideLabel(side), p.name(id)), color = CwColors.Gold)
        KeyValueRow(p.sideLabel(Side.CIA), stringResource(R.string.game_vp_short, ui.view.scores.getValue(Side.CIA)))
        KeyValueRow(p.sideLabel(Side.KGB), stringResource(R.string.game_vp_short, ui.view.scores.getValue(Side.KGB)))
        PrimaryButton(stringResource(R.string.review_continue), onContinue, Modifier.fillMaxWidth())
    }
}

private val REVIEW_TYPES = setOf(
    LogType.CIVIL_DISORDER, LogType.AGENT_TERMINATED, LogType.AGENT_IMMUNE, LogType.AGENT_SAVED_BY_NOBEL, LogType.MASTER_SPY_EFFECT,
    LogType.DOUBLE_AGENT_LEAVE, LogType.DOUBLE_AGENT_INTEL, LogType.ANALYST_EFFECT, LogType.ASSASSIN_EFFECT, LogType.DIRECTOR_EFFECT,
    LogType.AGENT_NO_EFFECT, LogType.AGENT_SKIPPED_PAIR, LogType.OBJECTIVE_CLAIMED, LogType.OBJECTIVE_TO_BOTTOM, LogType.EVENT_USED,
)

// ===================================================================================== player sheets

@Composable
internal fun PauseDialog(onDismiss: () -> Unit, onRules: () -> Unit, onSettings: () -> Unit, onExit: () -> Unit) {
    GameSheet(stringResource(R.string.game_pause), onDismiss = onDismiss) {
        PrimaryButton(stringResource(R.string.action_continue), onDismiss, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.menu_rules), onRules, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.menu_settings), onSettings, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.pause_save_exit), onExit, Modifier.fillMaxWidth())
        Text(stringResource(R.string.pause_autosave), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun LogSheet(v: PlayerView, onDismiss: () -> Unit) {
    GameSheet(stringResource(R.string.game_log), onDismiss = onDismiss) {
        val grouped = v.log.filter { it.round > 0 }.groupBy { it.round }
        for ((round, entries) in grouped.toSortedMap(compareByDescending { it })) {
            SectionTitle(stringResource(R.string.game_round, round))
            for (e in entries.reversed()) {
                val private = e.visibleTo != null
                Text(
                    (if (private) "🔒 " else "• ") + formatLog(e, v.viewer),
                    color = if (private) CwColors.Success else CwColors.Text,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
internal fun HeadquartersSheet(v: PlayerView, onCard: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalCardPresentation.current
    GameSheet(stringResource(R.string.game_hq), onDismiss = onDismiss) {
        SectionTitle(stringResource(R.string.hq_mine, p.sideLabel(v.viewer)))
        AgentGrid(p.catalog.agentsOf(v.viewer).map { it.id }, onCard) { id ->
            val st = v.myAgents[id] ?: AgentStatus.AVAILABLE
            if (st == AgentStatus.ASSIGNED) stringResource(R.string.hq_assigned) else p.label(statusKey(st))
        }
        SectionTitle(stringResource(R.string.hq_opponent, p.sideLabel(v.viewer.opponent)))
        Text(stringResource(R.string.hq_opponent_note), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        AgentGrid(p.catalog.agentsOf(v.viewer.opponent).map { it.id }, onCard) { id ->
            when (v.opponentAgents[id]) {
                PublicAgentStatus.LEAVE -> p.label("leave")
                PublicAgentStatus.TERMINATED -> p.label("terminated")
                PublicAgentStatus.ASSIGNED_REVEALED -> stringResource(R.string.hq_assigned)
                else -> stringResource(R.string.hq_unknown)
            }
        }
        if (v.myAnalystPending) Text(stringResource(R.string.hq_analyst_pending), color = CwColors.Success)
        if (v.myDoubleAgentIntel) Text(stringResource(R.string.hq_intel_pending), color = CwColors.Success)
    }
}

@Composable
private fun AgentGrid(ids: List<String>, onCard: (String) -> Unit, status: @Composable (String) -> String) {
    val p = LocalCardPresentation.current
    for (row in ids.chunked(3)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (id in row) {
                val label = status(id)
                Column(Modifier.weight(1f).clickable { onCard(id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    CatalogCard(p, id, Modifier.fillMaxWidth())
                    Text(label, color = CwColors.Text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Captured objectives / world situation: nations and events listed separately (no new mechanics). */
@Composable
internal fun CapturedSheet(v: PlayerView, onCard: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalCardPresentation.current
    GameSheet(stringResource(R.string.captured_title), onDismiss = onDismiss) {
        for (side in Side.entries) {
            val ids = v.captured.getValue(side)
            SectionTitle("${p.sideLabel(side)} — " + stringResource(R.string.game_vp_short, v.scores.getValue(side)))
            val nations = ids.filter { p.catalog.objective(it).type == CardType.NATION }
            val events = ids.filter { p.catalog.objective(it).type == CardType.EVENT }
            if (ids.isEmpty()) Text(stringResource(R.string.captured_none), color = CwColors.Muted)
            if (nations.isNotEmpty()) {
                Text(stringResource(R.string.captured_nations), color = CwColors.Muted, style = MaterialTheme.typography.labelMedium)
                CardStrip(nations, onCard)
            }
            if (events.isNotEmpty()) {
                Text(stringResource(R.string.captured_events), color = CwColors.Muted, style = MaterialTheme.typography.labelMedium)
                CardStrip(events, onCard)
            }
        }
        if (v.objectiveDiscard.isNotEmpty()) {
            SectionTitle(stringResource(R.string.captured_spent))
            CardStrip(v.objectiveDiscard, onCard)
        }
    }
}

@Composable
private fun CardStrip(ids: List<String>, onCard: (String) -> Unit) {
    val p = LocalCardPresentation.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ids, key = { it }) { id -> Box(Modifier.clickable { onCard(id) }) { CatalogCard(p, id, Modifier.width(96.dp)) } }
    }
}

/** Strategic assets: captured events, availability now, cost confirmation and Nuclear Escalation ordering. */
@Composable
internal fun StrategicAssetsSheet(ui: GameUiState.Ready, submit: (GameAction) -> Unit, onDismiss: () -> Unit) {
    val p = LocalCardPresentation.current
    val mine = ui.view.captured.getValue(ui.viewer).filter { p.catalog.objective(it).eventKind != null }
    var confirm by remember { mutableStateOf<GameAction?>(null) }
    var nuclearOrder by remember { mutableStateOf<List<String>?>(null) }
    GameSheet(stringResource(R.string.assets_title), onDismiss = onDismiss) {
        if (mine.isEmpty()) Text(stringResource(R.string.assets_none), color = CwColors.Muted)
        for (id in mine) {
            val kind = p.catalog.objective(id).eventKind!!
            val action = ui.legal.firstOrNull {
                when (kind) {
                    EventKind.LIVE_BENEFIT -> it is GameAction.UseLiveBenefit
                    EventKind.NUCLEAR_ESCALATION -> it is GameAction.UseNuclearEscalation
                    EventKind.SUMMIT_MEETING -> it is GameAction.UseSummitMeeting
                    else -> false
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CatalogCard(p, id, Modifier.width(96.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(p.name(id), color = CwColors.Text, style = MaterialTheme.typography.titleSmall)
                    Text(phaseName(kind.phase), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
                    val forecast = action?.let { ui.forecasts[it] }
                    if (forecast != null) Text(stringResource(R.string.target_forecast, forecast.first, forecast.second), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
                    if (action != null) {
                        PrimaryButton(stringResource(R.string.event_use), {
                            if (action is GameAction.UseNuclearEscalation) nuclearOrder = action.discardOrder else confirm = action
                        }, Modifier.fillMaxWidth())
                    } else {
                        Text(stringResource(R.string.assets_unavailable), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    nuclearOrder?.let { order ->
        ReorderSheet(
            title = stringResource(R.string.nuclear_order_title),
            text = stringResource(R.string.nuclear_order_text),
            cards = order,
            declinable = true,
            onMinimize = null,
        ) { chosen ->
            nuclearOrder = null
            if (chosen != null) confirm = GameAction.UseNuclearEscalation(ui.viewer, chosen)
        }
    }
    confirm?.let { a ->
        val eventId = when (a) {
            is GameAction.UseLiveBenefit -> EventKind.LIVE_BENEFIT.cardId
            is GameAction.UseNuclearEscalation -> EventKind.NUCLEAR_ESCALATION.cardId
            else -> EventKind.SUMMIT_MEETING.cardId
        }
        ConfirmDialog(
            title = p.name(eventId),
            text = stringResource(R.string.event_cost, p.catalog.objective(eventId).vp),
            confirm = stringResource(R.string.event_use),
            onConfirm = { confirm = null; submit(a); onDismiss() },
            onDismiss = { confirm = null },
        )
    }
}

/** Target selection for an activated group with influence forecast. */
@Composable
internal fun TargetSheet(ui: GameUiState.Ready, groupId: String, onConfirm: (GameAction) -> Unit, onDismiss: () -> Unit) {
    val p = LocalCardPresentation.current
    val actions = ui.legal.filterIsInstance<GameAction.Activate>().filter { it.groupId == groupId }
    val category = p.catalog.group(groupId).category
    var selected by remember { mutableStateOf<GameAction.Activate?>(null) }
    GameSheet(stringResource(R.string.target_title, p.name(groupId)), onDismiss = onDismiss) {
        Text(
            stringResource(
                when (category) {
                    com.arpk.cwacg.core.model.Category.MILITARY -> R.string.target_military
                    com.arpk.cwacg.core.model.Category.POLITICAL -> R.string.target_political
                    com.arpk.cwacg.core.model.Category.ECONOMIC -> R.string.target_economic
                    com.arpk.cwacg.core.model.Category.MEDIA -> R.string.target_media
                },
            ),
            color = CwColors.Text,
        )
        if (actions.size == 1 && actions.first().targetId == null) {
            PrimaryButton(stringResource(R.string.target_activate_media), { onConfirm(actions.first()) }, Modifier.fillMaxWidth())
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(actions, key = { it.targetId ?: "" }) { a ->
                    val t = a.targetId!!
                    val owner = if (ui.view.boards.getValue(ui.viewer).any { it.id == t }) ui.viewer else ui.viewer.opponent
                    val mobilized = ui.view.boards.getValue(owner).first { it.id == t }.mobilized
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { selected = a }) {
                        CatalogCard(p, t, Modifier.width(110.dp), state = CardVisualState(selected = selected == a, legalTarget = true, mobilized = mobilized, statusLabel = if (mobilized) p.label("mobilized") else null))
                        Text(p.sideLabel(owner), color = CwColors.side(owner), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            selected?.let { a ->
                ui.forecasts[a]?.let { (mine, theirs) ->
                    Text(stringResource(R.string.target_forecast, mine, theirs), color = CwColors.Gold)
                }
            }
            PrimaryButton(stringResource(R.string.action_confirm), { selected?.let(onConfirm) }, Modifier.fillMaxWidth(), enabled = selected != null)
        }
        SecondaryButton(stringResource(R.string.action_cancel), onDismiss, Modifier.fillMaxWidth())
    }
}

// ===================================================================================== result

@Composable
internal fun MatchResultScreen(ui: GameUiState.Ready, onNewGame: () -> Unit, onHome: () -> Unit) {
    val p = LocalCardPresentation.current
    val o = ui.view.outcome!!
    val title = when {
        o.winner == null -> stringResource(R.string.result_draw)
        ui.config.mode == com.arpk.cwacg.core.model.GameMode.HOTSEAT -> stringResource(R.string.result_winner, p.sideLabel(o.winner!!))
        o.winner == ui.config.humanSide -> stringResource(R.string.result_victory)
        else -> stringResource(R.string.result_defeat)
    }
    Column(
        Modifier.fillMaxSize().background(CwColors.Background).windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title.uppercase(), color = CwColors.Gold, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(
            stringResource(if (o.reason == OutcomeReason.VICTORY_POINTS) R.string.result_reason_vp else R.string.result_reason_exhausted),
            color = CwColors.Muted, textAlign = TextAlign.Center,
        )
        for (side in Side.entries) {
            Row(
                Modifier.fillMaxWidth().border(1.dp, CwColors.side(side), RoundedCornerShape(8.dp)).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(p.sideLabel(side), color = CwColors.Text, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.game_vp_short, o.scores.getValue(side)), color = CwColors.Gold, style = MaterialTheme.typography.titleMedium)
            }
        }
        SectionTitle(stringResource(R.string.result_history))
        val claims = ui.view.log.filter { it.type == LogType.OBJECTIVE_CLAIMED || it.type == LogType.DIRECTOR_EFFECT }
        Column(Modifier.fillMaxWidth()) {
            for (e in claims) Text("• " + stringResource(R.string.game_round, e.round) + ": " + formatLog(e, ui.viewer), color = CwColors.Text, style = MaterialTheme.typography.bodySmall)
        }
        PrimaryButton(stringResource(R.string.menu_new_game), onNewGame, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.action_home), onHome, Modifier.fillMaxWidth())
    }
}
