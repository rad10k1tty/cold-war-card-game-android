package com.arpk.cwacg.feature.game

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.CorruptedMatchException
import com.arpk.cwacg.core.domain.DefaultDispatcher
import com.arpk.cwacg.core.domain.MatchConfig
import com.arpk.cwacg.core.domain.MatchRepository
import com.arpk.cwacg.core.domain.Settings
import com.arpk.cwacg.core.domain.SettingsRepository
import com.arpk.cwacg.core.domain.SubmitActionUseCase
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.GameEngine
import com.arpk.cwacg.engine.GameState
import com.arpk.cwacg.engine.PendingDecision
import com.arpk.cwacg.engine.Step
import com.arpk.cwacg.engine.Transition
import com.arpk.cwacg.engine.ai.AiPlayer
import com.arpk.cwacg.engine.project
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * MVVM controller of a match. The full [GameState] never leaves this class: the UI receives a
 * [com.arpk.cwacg.engine.PlayerView] for the side currently allowed to look at the device plus the
 * list of legal commands. Commands are serialised through a [Mutex] so a double tap or a racing AI
 * move can never be applied twice; every accepted command is persisted before it is published.
 */
@HiltViewModel
class GameViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
    private val matchRepository: MatchRepository,
    private val settingsRepository: SettingsRepository,
    private val submitAction: SubmitActionUseCase,
    @DefaultDispatcher private val default: CoroutineDispatcher,
) : ViewModel() {

    val matchId: String = checkNotNull(savedStateHandle["matchId"]) { "matchId missing" }

    private val _ui = MutableStateFlow<GameUiState>(GameUiState.Loading)
    val ui: StateFlow<GameUiState> = _ui.asStateFlow()

    private val mutex = Mutex()
    private lateinit var engine: GameEngine
    private lateinit var config: MatchConfig
    private var state: GameState? = null
    private var settings = Settings()
    private var viewer: Side = Side.CIA
    private var curtainFor: Side? = null
    private var ai: AiPlayer? = null
    private var aiJob: Job? = null
    private var message: String? = null

    init {
        load()
        viewModelScope.launch {
            settingsRepository.settings.collect { s ->
                settings = s
                if (state != null) publish()
            }
        }
    }

    fun load() {
        _ui.value = GameUiState.Loading
        viewModelScope.launch {
            try {
                val bundle = catalogRepository.load()
                engine = GameEngine(bundle.catalog)
                settings = settingsRepository.settings.first()
                val stored = matchRepository.load(matchId)
                config = stored.config
                state = stored.state
                viewer = when (config.mode) {
                    GameMode.SOLO -> config.humanSide
                    GameMode.HOTSEAT -> stored.state.current?.owner ?: config.humanSide
                }
                if (config.mode == GameMode.SOLO) {
                    ai = AiPlayer(bundle.catalog, config.difficulty, config.seed xor 0x5DEECE66DL)
                } else if (settings.hotseatPrivacy && stored.state.step != Step.GAME_OVER) {
                    curtainFor = viewer // resuming a hotseat match always starts behind the neutral screen
                }
                publish()
                scheduleAi()
            } catch (e: CorruptedMatchException) {
                _ui.value = GameUiState.Error(corrupted = true, message = e.message ?: "")
            } catch (e: Exception) {
                _ui.value = GameUiState.Error(corrupted = false, message = e.message ?: e.toString())
            }
        }
    }

    /** Human command from the UI. Ignored unless it is currently legal for the visible side. */
    fun submit(action: GameAction) {
        viewModelScope.launch {
            mutex.withLock {
                val s = state ?: return@withLock
                if (curtainFor != null) return@withLock
                if (!isHumanControlled(action.actor) && s.current?.owner != null) return@withLock
                if (action.actor != viewer) return@withLock
                applyLocked(s, action)
            }
            scheduleAi()
        }
    }

    /** Hotseat: the next player confirms they hold the device. */
    fun confirmCurtain() {
        curtainFor = null
        publish()
    }

    /** Hotseat: hide private information when the app goes to background. */
    fun onAppBackgrounded() {
        if (config.mode == GameMode.HOTSEAT && state?.step != Step.GAME_OVER && settings.hotseatPrivacy) {
            curtainFor = viewer
            publish()
        }
    }

    fun consumeMessage() {
        message = null
        publish()
    }

    private suspend fun applyLocked(s: GameState, action: GameAction) {
        when (val r = submitAction(engine, s, action)) {
            is SubmitActionUseCase.Result.Rejected -> {
                message = r.reason
            }
            is SubmitActionUseCase.Result.Accepted -> {
                state = r.state
                updateViewer(r.state)
            }
        }
        publish()
    }

    private fun updateViewer(s: GameState) {
        if (config.mode != GameMode.HOTSEAT) return
        val owner = s.current?.owner ?: return // public decisions (round review) keep the current viewer
        if (owner != viewer) {
            viewer = owner
            if (settings.hotseatPrivacy) curtainFor = owner
        }
    }

    private fun isHumanControlled(side: Side) = config.mode == GameMode.HOTSEAT || side == config.humanSide

    private fun scheduleAi() {
        val s = state ?: return
        val aiPlayer = ai ?: return
        val owner = s.current?.owner ?: return // round review is acknowledged by the human
        if (owner == config.humanSide || s.step == Step.GAME_OVER) return
        if (aiJob?.isActive == true) return
        aiJob = viewModelScope.launch {
            publish(aiThinking = true)
            val view = engine.project(s, owner)
            val legal = engine.legalActions(s, owner)
            val started = System.currentTimeMillis()
            val action = try {
                withContext(default) {
                    aiPlayer.chooseAction(view, legal) { !isActive }
                }
            } catch (e: Exception) {
                legal.first() // fallback legal action
            }
            // presentation pacing only; never affects rules
            val elapsed = System.currentTimeMillis() - started
            if (!settings.reducedMotion && elapsed < 450) delay(450 - elapsed)
            ensureActive()
            mutex.withLock {
                val current = state ?: return@withLock
                if (current != s) return@withLock // state changed meanwhile; recompute
                applyLocked(current, action)
            }
            aiJob = null
            scheduleAi()
        }
    }

    private fun publish(aiThinking: Boolean = aiJob?.isActive == true) {
        val s = state ?: return
        val view = engine.project(s, viewer)
        val owner = s.current?.owner
        val canHumanAct = curtainFor == null && (owner == null || (owner == viewer && isHumanControlled(owner)))
        val legal = if (canHumanAct && s.step != Step.GAME_OVER) engine.legalActions(s, viewer) else emptyList()
        _ui.value = GameUiState.Ready(
            config = config,
            view = view,
            viewer = viewer,
            legal = legal,
            aiThinking = aiThinking && owner != null && !isHumanControlled(owner),
            curtainFor = curtainFor,
            settings = settings,
            forecasts = forecasts(s, legal),
            message = message,
        )
    }

    /** Influence after each targeted activation / event, shown during target selection. */
    private fun forecasts(s: GameState, legal: List<GameAction>): Map<GameAction, Pair<Int, Int>> {
        if (s.current !is PendingDecision.InfluenceTurn) return emptyMap()
        val me = s.current!!.owner!!
        val sim = GameEngine(engine.catalog, logging = false)
        return legal.filter { it is GameAction.Activate && it.targetId != null || it is GameAction.UseNuclearEscalation || it is GameAction.UseLiveBenefit }
            .associateWith { a ->
                val t = sim.reduce(s, a)
                if (t is Transition.Accepted) sim.influence(t.state, me) to sim.influence(t.state, me.opponent)
                else sim.influence(s, me) to sim.influence(s, me.opponent)
            }
    }

    override fun onCleared() {
        aiJob?.cancel()
        super.onCleared()
    }
}
