package com.arpk.cwacg.feature.game

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpk.cwacg.R
import com.arpk.cwacg.core.designsystem.card.BoardGroupCard
import com.arpk.cwacg.core.designsystem.card.CardBackFace
import com.arpk.cwacg.core.designsystem.card.CardVisualState
import com.arpk.cwacg.core.designsystem.card.CatalogCard
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.component.CardDetailsSheet
import com.arpk.cwacg.core.designsystem.component.ErrorState
import com.arpk.cwacg.core.designsystem.component.LoadingState
import com.arpk.cwacg.core.designsystem.component.Pill
import com.arpk.cwacg.core.designsystem.component.PrimaryButton
import com.arpk.cwacg.core.designsystem.component.SecondaryButton
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.model.CardBack
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.GamePhase
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.AgentStatus
import com.arpk.cwacg.engine.BoardGroup
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.LogType
import com.arpk.cwacg.engine.PendingKind
import com.arpk.cwacg.engine.PlayerView

/** Overlay sheets that are not engine decisions (opened by the player). */
internal enum class Sheet { NONE, PAUSE, LOG, HQ, ASSETS, DETAILS, TARGET, CAPTURED }

@Composable
fun GameRoute(
    onExitToHome: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewGame: () -> Unit,
    viewModel: GameViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) viewModel.onAppBackgrounded() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    when (val s = ui) {
        GameUiState.Loading -> LoadingState()
        is GameUiState.Error -> ErrorState(
            message = if (s.corrupted) stringResource(R.string.error_corrupted_save) else stringResource(R.string.error_generic, s.message),
            onRetry = if (s.corrupted) null else viewModel::load,
        ).also {
            if (s.corrupted) Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomCenter) {
                SecondaryButton(stringResource(R.string.action_home), onExitToHome)
            }
        }
        is GameUiState.Ready -> {
            SecureWindow(enabled = s.config.mode == GameMode.HOTSEAT && s.settings.hotseatPrivacy)
            GameScreen(s, viewModel::submit, viewModel::confirmCurtain, viewModel::consumeMessage, onExitToHome, onOpenRules, onOpenSettings, onNewGame)
        }
    }
}

/** FLAG_SECURE hides hotseat secrets from recent-apps previews and screenshots. */
@Composable
private fun SecureWindow(enabled: Boolean) {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(enabled) {
        if (enabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (enabled) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun GameScreen(
    ui: GameUiState.Ready,
    submit: (GameAction) -> Unit,
    confirmCurtain: () -> Unit,
    consumeMessage: () -> Unit,
    onExitToHome: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewGame: () -> Unit,
) {
    val curtain = ui.curtainFor
    if (curtain != null) {
        HotseatCurtain(curtain, confirmCurtain)
        return
    }
    val outcome = ui.view.outcome
    if (outcome != null) {
        MatchResultScreen(ui, onNewGame, onExitToHome)
        return
    }
    var sheet by rememberSaveable { mutableStateOf(Sheet.NONE) }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedGroup by rememberSaveable { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(CwColors.Background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            Column(Modifier.fillMaxSize()) {
                ScoreBar(ui, onPause = { sheet = Sheet.PAUSE }, onLog = { sheet = Sheet.LOG }, onHq = { sheet = Sheet.HQ })
                if (ui.config.tutorial && ui.settings.tutorialHints) TutorialHint(ui)
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PhaseBanner(ui)
                    ObjectiveStrip(ui.view) { detailsId = it; sheet = Sheet.DETAILS }
                    val cardWidth: Dp = if (wide) 132.dp else 96.dp
                    BoardArea(
                        ui, ui.viewer.opponent, cardWidth,
                        selectedGroup = selectedGroup,
                        onCard = { id -> detailsId = id; sheet = Sheet.DETAILS },
                    )
                    DeckRow(ui.view, cardWidth * 0.8f) { id -> detailsId = id; sheet = Sheet.DETAILS }
                    BoardArea(
                        ui, ui.viewer, cardWidth,
                        selectedGroup = selectedGroup,
                        onCard = { id ->
                            val activatable = ui.legal.any { it is GameAction.Activate && it.groupId == id }
                            if (activatable && ui.view.current?.kind == PendingKind.INFLUENCE_TURN) {
                                selectedGroup = id; sheet = Sheet.TARGET
                            } else {
                                detailsId = id; sheet = Sheet.DETAILS
                            }
                        },
                    )
                    AgentRow(ui.view) { id -> detailsId = id; sheet = Sheet.DETAILS }
                    LastEvents(ui.view)
                    Spacer(Modifier.height(8.dp))
                }
                ActionBar(
                    ui,
                    submit = submit,
                    onEvents = { sheet = Sheet.ASSETS },
                    onCaptured = { sheet = Sheet.CAPTURED },
                )
            }
        }
        if (ui.aiThinking) {
            LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter), color = CwColors.Gold)
        }
        ui.message?.let { msg ->
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                action = { Text(stringResource(R.string.action_ok), color = CwColors.Gold, modifier = Modifier.clickable { consumeMessage() }.padding(8.dp)) },
                containerColor = CwColors.SurfaceHigh,
            ) { Text(stringResource(R.string.error_action_rejected), color = CwColors.Text) }
            LaunchedEffect(msg) { kotlinx.coroutines.delay(3500); consumeMessage() }
        }
    }

    // ---- engine decisions owned by the visible player
    if (ui.canAct) DecisionOverlay(ui, submit)

    // ---- player-opened sheets
    when (sheet) {
        Sheet.NONE -> Unit
        Sheet.PAUSE -> PauseDialog(
            onDismiss = { sheet = Sheet.NONE },
            onRules = { sheet = Sheet.NONE; onOpenRules() },
            onSettings = { sheet = Sheet.NONE; onOpenSettings() },
            onExit = { sheet = Sheet.NONE; onExitToHome() },
        )
        Sheet.LOG -> LogSheet(ui.view) { sheet = Sheet.NONE }
        Sheet.HQ -> HeadquartersSheet(ui.view, onCard = { detailsId = it; sheet = Sheet.DETAILS }) { sheet = Sheet.NONE }
        Sheet.CAPTURED -> CapturedSheet(ui.view, onCard = { detailsId = it; sheet = Sheet.DETAILS }) { sheet = Sheet.NONE }
        Sheet.ASSETS -> StrategicAssetsSheet(ui, submit) { sheet = Sheet.NONE }
        Sheet.DETAILS -> detailsId?.let { CardDetailsSheet(it) { sheet = Sheet.NONE } } ?: run { sheet = Sheet.NONE }
        Sheet.TARGET -> selectedGroup?.let { g ->
            TargetSheet(ui, g, onConfirm = { a -> submit(a); selectedGroup = null; sheet = Sheet.NONE }) { selectedGroup = null; sheet = Sheet.NONE }
        } ?: run { sheet = Sheet.NONE }
    }
}

// ------------------------------------------------------------------------------------ header

@Composable
private fun ScoreBar(ui: GameUiState.Ready, onPause: () -> Unit, onLog: () -> Unit, onHq: () -> Unit) {
    val v = ui.view
    val p = LocalCardPresentation.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).background(CwColors.Surface).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPause, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.game_pause), tint = CwColors.Gold)
        }
        ScoreChip(p.sideLabel(Side.CIA), v.scores.getValue(Side.CIA), CwColors.Cia, Modifier.weight(1f))
        // Round shown stacked ("РАУНД" over the number) so both score chips get more width.
        val roundDesc = stringResource(R.string.game_round, v.round)
        Column(
            Modifier.padding(horizontal = 4.dp).semantics(mergeDescendants = true) { contentDescription = roundDesc },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.game_round_label).uppercase(),
                color = CwColors.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
            )
            Text(v.round.toString(), color = CwColors.Text, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        }
        ScoreChip(p.sideLabel(Side.KGB), v.scores.getValue(Side.KGB), CwColors.Kgb, Modifier.weight(1f))
        IconButton(onClick = onHq, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Person, contentDescription = stringResource(R.string.game_hq), tint = CwColors.Gold)
        }
        IconButton(onClick = onLog, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.List, contentDescription = stringResource(R.string.game_log), tint = CwColors.Gold)
        }
    }
}

@Composable
private fun ScoreChip(label: String, score: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val desc = stringResource(R.string.game_score_desc, label, score)
    // Always one line: nothing wraps. On very narrow chips the "VP" unit is dropped (the number stays;
    // TalkBack still reads the full "N victory points").
    BoxWithConstraints(
        modifier.padding(horizontal = 2.dp, vertical = 4.dp).border(1.dp, color, RoundedCornerShape(6.dp))
            .semantics(mergeDescendants = true) { contentDescription = desc; liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        val showUnit = maxWidth >= 84.dp
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                label, color = CwColors.Text, style = MaterialTheme.typography.labelMedium,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (showUnit) stringResource(R.string.game_vp_short, score) else score.toString(),
                color = CwColors.Gold, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false,
            )
        }
    }
}

@Composable
private fun PhaseBanner(ui: GameUiState.Ready) {
    val v = ui.view
    val p = LocalCardPresentation.current
    val phase = phaseName(v.phase)
    val owner = v.current?.owner
    val who = when {
        owner == null -> stringResource(R.string.game_waiting_any)
        ui.config.mode == GameMode.SOLO && owner != ui.config.humanSide -> stringResource(R.string.game_waiting_ai, p.sideLabel(owner))
        owner == ui.viewer -> stringResource(R.string.game_your_turn, p.sideLabel(owner))
        else -> stringResource(R.string.game_waiting_side, p.sideLabel(owner))
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(phase.uppercase(), color = CwColors.Gold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Pill(stringResource(R.string.game_balance_holder, p.sideLabel(v.balanceHolder)), CwColors.side(v.balanceHolder))
        }
        Text(who, color = CwColors.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (v.phase == GamePhase.INFLUENCE) {
            Text(stringResource(R.string.game_passes, v.consecutivePasses), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (v.log.lastOrNull { it.round == v.round && it.type == LogType.EXTENDED_MATCH } != null ||
            v.log.any { it.type == LogType.EXTENDED_MATCH && it.round == v.round - 1 }
        ) {
            Text(stringResource(R.string.game_extended_match), color = CwColors.Error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun phaseName(phase: GamePhase): String = stringResource(
    when (phase) {
        GamePhase.BRIEFING -> R.string.phase_briefing
        GamePhase.PLANNING -> R.string.phase_planning
        GamePhase.INFLUENCE -> R.string.phase_influence
        GamePhase.CEASE_FIRE -> R.string.phase_cease_fire
        GamePhase.DEBRIEFING -> R.string.phase_debriefing
        GamePhase.DETENTE -> R.string.phase_detente
        GamePhase.GAME_OVER -> R.string.phase_game_over
    },
)

@Composable
private fun ObjectiveStrip(v: PlayerView, onDetails: (String) -> Unit) {
    val id = v.objectiveId ?: return
    val p = LocalCardPresentation.current
    val obj = p.catalog.objective(id)
    Row(
        Modifier.fillMaxWidth().background(CwColors.Surface, RoundedCornerShape(8.dp)).clickable { onDetails(id) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CatalogCard(p, id, Modifier.width(78.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.game_objective).uppercase(), color = CwColors.Muted, style = MaterialTheme.typography.labelSmall)
            Text(p.name(id), color = CwColors.Text, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.game_objective_stats, obj.stability, obj.population, obj.vp), color = CwColors.Text, style = MaterialTheme.typography.bodySmall)
            Text(p.model(id).biasLine ?: "", color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.game_objective_deck, v.objectiveDeckCount), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ------------------------------------------------------------------------------------ boards

@Composable
private fun BoardArea(ui: GameUiState.Ready, side: Side, cardWidth: Dp, selectedGroup: String?, onCard: (String) -> Unit) {
    val v = ui.view
    val p = LocalCardPresentation.current
    val obj = v.objectiveId?.let { p.catalog.objective(it) }
    val influence = v.influence.getValue(side)
    val board: List<BoardGroup> = v.boards.getValue(side)
    val over = obj != null && influence > obj.stability
    val isMe = side == ui.viewer
    Column(
        Modifier.fillMaxWidth().border(1.dp, CwColors.side(side), RoundedCornerShape(8.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                (if (isMe) stringResource(R.string.game_your_side, p.sideLabel(side)) else stringResource(R.string.game_opponent_side, p.sideLabel(side))).uppercase(),
                color = CwColors.Text, style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.weight(1f))
            if (obj != null) {
                Text(
                    stringResource(R.string.game_influence_of, influence, obj.stability),
                    color = if (over) CwColors.Error else CwColors.Gold, style = MaterialTheme.typography.titleSmall,
                )
                Text(stringResource(R.string.game_groups_of, board.size, obj.population), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (over) {
            Text(
                if (isMe) stringResource(R.string.game_disorder_warning_self) else stringResource(R.string.game_disorder_warning_opponent),
                color = CwColors.Error, style = MaterialTheme.typography.bodySmall,
            )
        }
        if (board.isEmpty()) {
            Text(stringResource(R.string.game_no_groups), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(end = 8.dp)) {
                items(board, key = { it.id }) { g ->
                    val activatable = isMe && ui.canAct && ui.legal.any { it is GameAction.Activate && it.groupId == g.id }
                    val isTarget = selectedGroup != null && ui.legal.any { it is GameAction.Activate && it.groupId == selectedGroup && it.targetId == g.id }
                    val state = CardVisualState(
                        selected = g.id == selectedGroup,
                        legalTarget = isTarget || activatable,
                        mobilized = g.mobilized,
                        statusLabel = if (g.mobilized) p.label("mobilized") else null,
                    )
                    val desc = groupDescription(g, activatable)
                    Box(Modifier.clickable { onCard(g.id) }.semantics(mergeDescendants = true) { contentDescription = desc }) {
                        BoardGroupCard(p.model(g.id), cardWidth, state)
                    }
                }
            }
        }
    }
}

@Composable
private fun groupDescription(g: BoardGroup, activatable: Boolean): String {
    val p = LocalCardPresentation.current
    val card = p.catalog.group(g.id)
    val base = "${p.name(g.id)}, ${p.categoryLabel(card.category)}, ${p.label("influence")} ${card.influence}"
    val state = if (g.mobilized) p.label("mobilized") else stringResource(R.string.game_ready)
    val act = if (activatable) ", " + stringResource(R.string.game_can_activate) else ""
    return "$base, $state$act"
}

@Composable
private fun DeckRow(v: PlayerView, cardWidth: Dp, onCard: (String) -> Unit) {
    val p = LocalCardPresentation.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CardBackFace(CardBack.GROUP, p.backTitle(CardBack.GROUP), p.label("classified"), Modifier.width(cardWidth))
            Text(stringResource(R.string.game_deck_count, v.groupDeckCount), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val top = v.groupDiscardTop
            if (top != null) {
                Box(Modifier.clickable { onCard(top) }) { CatalogCard(p, top, Modifier.width(cardWidth)) }
            } else {
                Box(Modifier.width(cardWidth).height(cardWidth * 1.4f).border(1.dp, CwColors.Border, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.game_discard_empty), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
            Text(stringResource(R.string.game_discard_count, v.groupDiscardCount), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AgentRow(v: PlayerView, onCard: (String) -> Unit) {
    val p = LocalCardPresentation.current
    val me = v.viewer
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.game_your_agent).uppercase(), color = CwColors.Muted, style = MaterialTheme.typography.labelSmall)
            val mine = v.myAgentX
            if (mine != null) {
                Box(Modifier.clickable { onCard(mine) }) { CatalogCard(p, mine, Modifier.width(86.dp)) }
            } else {
                Text(stringResource(R.string.game_no_agent), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.game_opponent_agent).uppercase(), color = CwColors.Muted, style = MaterialTheme.typography.labelSmall)
            val theirs = v.opponentAgentX
            when {
                theirs != null -> Box(Modifier.clickable { onCard(theirs) }) { CatalogCard(p, theirs, Modifier.width(86.dp)) }
                v.opponentHasAgentX -> {
                    val back = if (me.opponent == Side.CIA) CardBack.CIA else CardBack.KGB
                    CardBackFace(back, p.backTitle(back), p.label("classified"), Modifier.width(86.dp))
                }
                else -> Text(stringResource(R.string.game_no_agent), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun LastEvents(v: PlayerView) {
    val entries = v.log.filter { it.round == v.round && it.type in VISIBLE_TICKER }.takeLast(3)
    if (entries.isEmpty()) return
    Column(Modifier.fillMaxWidth().background(CwColors.Surface, RoundedCornerShape(8.dp)).padding(10.dp)) {
        for (e in entries) Text("• " + formatLog(e, v.viewer), color = CwColors.Text, style = MaterialTheme.typography.bodySmall)
    }
}

private val VISIBLE_TICKER = setOf(
    LogType.RECRUITED, LogType.GROUP_DESTROYED, LogType.GROUP_MOVED, LogType.GROUP_TOGGLED, LogType.MEDIA_INSPECTED,
    LogType.MEDIA_RECRUITED, LogType.MEDIA_DISCARDED, LogType.MEDIA_KEPT, LogType.PASSED, LogType.EVENT_USED,
    LogType.LIVE_BENEFIT_RECRUITED, LogType.NUCLEAR_DISCARDED, LogType.FIRST_PLAYER_CHOSEN, LogType.AGENT_ASSIGNED,
)

// ------------------------------------------------------------------------------------ action bar

@Composable
private fun ActionBar(ui: GameUiState.Ready, submit: (GameAction) -> Unit, onEvents: () -> Unit, onCaptured: () -> Unit) {
    val v = ui.view
    val me = ui.viewer
    val inTurn = ui.canAct && v.current?.kind == PendingKind.INFLUENCE_TURN
    val recruit = ui.legal.firstOrNull { it is GameAction.Recruit }
    val pass = ui.legal.firstOrNull { it is GameAction.Pass }
    val canActivate = ui.legal.any { it is GameAction.Activate }
    val eventActions = ui.legal.filter { it is GameAction.UseLiveBenefit || it is GameAction.UseNuclearEscalation || it is GameAction.UseSummitMeeting }
    var confirmPass by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(CwColors.Surface).padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (inTurn) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PrimaryButton(stringResource(R.string.action_recruit), { recruit?.let(submit) }, Modifier.weight(1f), enabled = recruit != null)
                SecondaryButton(stringResource(R.string.action_pass), {
                    val endsPhase = v.consecutivePasses >= 1
                    if (pass != null) {
                        if (endsPhase && ui.settings.confirmPass) confirmPass = true else submit(pass)
                    }
                }, Modifier.weight(1f), enabled = pass != null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                SecondaryButton(stringResource(R.string.action_events_count, eventActions.size), onEvents, Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.action_captured), onCaptured, Modifier.weight(1f))
            }
            val hint = when {
                v.boards.getValue(me).isEmpty() && recruit != null -> stringResource(R.string.game_must_recruit)
                recruit == null && v.groupDeckCount == 0 -> stringResource(R.string.game_recruit_disabled_deck)
                recruit == null -> stringResource(R.string.game_recruit_disabled_population)
                canActivate -> stringResource(R.string.game_activate_hint)
                else -> null
            }
            if (hint != null) Text(hint, color = CwColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryButton(stringResource(R.string.action_events_count, eventActions.size), onEvents, Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.action_captured), onCaptured, Modifier.weight(1f))
            }
        }
    }
    if (confirmPass && pass != null) {
        ConfirmDialog(
            title = stringResource(R.string.pass_confirm_title),
            text = stringResource(R.string.pass_confirm_text),
            confirm = stringResource(R.string.action_pass),
            onConfirm = { confirmPass = false; submit(pass) },
            onDismiss = { confirmPass = false },
        )
    }
}

// ------------------------------------------------------------------------------------ hotseat

@Composable
internal fun HotseatCurtain(next: Side, onReady: () -> Unit) {
    val p = LocalCardPresentation.current
    Column(
        Modifier.fillMaxSize().background(CwColors.Background).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = CwColors.Gold, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.hotseat_title).uppercase(), color = CwColors.Text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.hotseat_text, p.sideLabel(next)), color = CwColors.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.hotseat_ready, p.sideLabel(next)), onReady, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun TutorialHint(ui: GameUiState.Ready) {
    val kind = ui.view.current?.kind ?: return
    val owner = ui.view.current?.owner
    if (owner != null && owner != ui.viewer) return
    val text = stringResource(
        when (kind) {
            PendingKind.CHOOSE_FIRST -> R.string.tutorial_choose_first
            PendingKind.ANALYST_REORDER -> R.string.tutorial_analyst
            PendingKind.CHOOSE_AGENT -> R.string.tutorial_choose_agent
            PendingKind.INFLUENCE_TURN -> R.string.tutorial_influence
            PendingKind.MEDIA_INSPECT -> R.string.tutorial_media
            PendingKind.NOBEL -> R.string.tutorial_nobel
            PendingKind.DOUBLE_AGENT_LEAVE -> R.string.tutorial_double_agent
            PendingKind.ROUND_REVIEW -> R.string.tutorial_round_review
            PendingKind.OLYMPIC -> R.string.tutorial_olympic
            PendingKind.SPACE_RACE -> R.string.tutorial_space_race
        },
    )
    Row(
        Modifier.fillMaxWidth().background(CwColors.Event).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.tutorial_label).uppercase(), color = CwColors.Gold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(text, color = CwColors.Text, style = MaterialTheme.typography.bodySmall)
    }
}

internal fun statusKey(status: AgentStatus): String = when (status) {
    AgentStatus.AVAILABLE -> "available"
    AgentStatus.ASSIGNED -> "available"
    AgentStatus.LEAVE -> "leave"
    AgentStatus.TERMINATED -> "terminated"
}
