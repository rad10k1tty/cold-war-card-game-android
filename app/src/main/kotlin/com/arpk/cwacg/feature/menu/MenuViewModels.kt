package com.arpk.cwacg.feature.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arpk.cwacg.core.domain.Achievement
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.MatchConfig
import com.arpk.cwacg.core.domain.MatchRepository
import com.arpk.cwacg.core.domain.MatchStatus
import com.arpk.cwacg.core.domain.MatchSummary
import com.arpk.cwacg.core.domain.ObserveAchievementsUseCase
import com.arpk.cwacg.core.domain.ObserveStatisticsUseCase
import com.arpk.cwacg.core.domain.Settings
import com.arpk.cwacg.core.domain.SettingsRepository
import com.arpk.cwacg.core.domain.StartMatchUseCase
import com.arpk.cwacg.core.domain.Statistics
import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Language
import com.arpk.cwacg.core.model.Side
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.SecureRandom
import javax.inject.Inject

// ------------------------------------------------------------------ startup (screen 01)

sealed interface StartupState {
    data object Loading : StartupState
    data class Ready(val firstLaunch: Boolean) : StartupState
    data class Error(val message: String) : StartupState
}

@HiltViewModel
class StartupViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val settingsRepository: SettingsRepository,
    private val matchRepository: MatchRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<StartupState>(StartupState.Loading)
    val state: StateFlow<StartupState> = _state.asStateFlow()

    init { start() }

    fun start() {
        _state.value = StartupState.Loading
        viewModelScope.launch {
            _state.value = try {
                catalogRepository.load()
                matchRepository.latestActive() // opens / migrates the database
                StartupState.Ready(firstLaunch = !settingsRepository.settings.first().firstLaunchDone)
            } catch (e: Exception) {
                StartupState.Error(e.message ?: e.toString())
            }
        }
    }
}

// ------------------------------------------------------------------ home / saves / history

@HiltViewModel
class MatchesViewModel @Inject constructor(
    private val matchRepository: MatchRepository,
) : ViewModel() {
    val matches: StateFlow<List<MatchSummary>?> = matchRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val latestActive: StateFlow<MatchSummary?> = matchRepository.observeSummaries()
        .map { list -> list.firstOrNull { it.status == MatchStatus.ACTIVE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(id: String) {
        viewModelScope.launch { matchRepository.delete(id) }
    }
}

// ------------------------------------------------------------------ new game (04–07) and tutorial

/** First wizard step: 0 = mode choice, 1 = difficulty (mode fixed to SOLO while hotseat is disabled). */
val SETUP_FIRST_STEP: Int = if (FeatureFlags.HOTSEAT_ENABLED) 0 else 1

data class SetupState(
    val step: Int = SETUP_FIRST_STEP,
    val mode: GameMode = GameMode.SOLO,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val side: Side? = Side.CIA,
    val creating: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class NewGameViewModel @Inject constructor(
    private val startMatch: StartMatchUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(SetupState())
    val state: StateFlow<SetupState> = _state.asStateFlow()
    private val random = SecureRandom()

    fun setMode(m: GameMode) {
        if (m == GameMode.HOTSEAT && !FeatureFlags.HOTSEAT_ENABLED) return
        _state.update { it.copy(mode = m) }
    }
    fun setDifficulty(d: Difficulty) = _state.update { it.copy(difficulty = d) }
    fun setSide(s: Side?) = _state.update { it.copy(side = s) }
    fun next() = _state.update { st ->
        val skipDifficulty = st.mode == GameMode.HOTSEAT && st.step == 0
        st.copy(step = (st.step + if (skipDifficulty) 2 else 1).coerceAtMost(3))
    }
    fun back(): Boolean {
        val st = _state.value
        if (st.step <= SETUP_FIRST_STEP) return false
        val skip = st.mode == GameMode.HOTSEAT && st.step == 2
        _state.update { it.copy(step = it.step - if (skip) 2 else 1) }
        return true
    }

    fun create(onCreated: (String) -> Unit) {
        val st = _state.value
        if (st.creating) return
        _state.update { it.copy(creating = true, error = null) }
        viewModelScope.launch {
            try {
                val side = st.side ?: if (random.nextBoolean()) Side.CIA else Side.KGB
                val mode = if (FeatureFlags.HOTSEAT_ENABLED) st.mode else GameMode.SOLO
                val id = startMatch(MatchConfig(mode, side, st.difficulty, random.nextLong()))
                onCreated(id)
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: e.toString()) }
            } finally {
                _state.update { it.copy(creating = false) }
            }
        }
    }

    fun createTutorial(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val id = startMatch(MatchConfig(GameMode.SOLO, Side.CIA, Difficulty.EASY, seed = 1962L, tutorial = true))
            onCreated(id)
        }
    }
}

// ------------------------------------------------------------------ settings / first launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<Settings?> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setLanguage(l: Language) = viewModelScope.launch { repo.setLanguage(l) }
    fun setSound(v: Boolean) = viewModelScope.launch { repo.setSound(v) }
    fun setMusic(v: Boolean) = viewModelScope.launch { repo.setMusic(v) }
    fun setReducedMotion(v: Boolean) = viewModelScope.launch { repo.setReducedMotion(v) }
    fun setHotseatPrivacy(v: Boolean) = viewModelScope.launch { repo.setHotseatPrivacy(v) }
    fun setConfirmPass(v: Boolean) = viewModelScope.launch { repo.setConfirmPass(v) }
    fun setTutorialHints(v: Boolean) = viewModelScope.launch { repo.setTutorialHints(v) }
    fun completeFirstLaunch(done: () -> Unit) = viewModelScope.launch { repo.setFirstLaunchDone(); done() }
}

// ------------------------------------------------------------------ statistics / achievements

@HiltViewModel
class StatsViewModel @Inject constructor(
    observeStatistics: ObserveStatisticsUseCase,
    observeAchievements: ObserveAchievementsUseCase,
) : ViewModel() {
    val statistics: StateFlow<Statistics?> = observeStatistics().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val achievements: StateFlow<Set<Achievement>?> = observeAchievements().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
