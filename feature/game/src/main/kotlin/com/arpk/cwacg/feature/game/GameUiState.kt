package com.arpk.cwacg.feature.game

import androidx.compose.runtime.Immutable
import com.arpk.cwacg.core.domain.MatchConfig
import com.arpk.cwacg.core.domain.Settings
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.PlayerView

sealed interface GameUiState {
    data object Loading : GameUiState
    data class Error(val corrupted: Boolean, val message: String) : GameUiState

    @Immutable
    data class Ready(
        val config: MatchConfig,
        val view: PlayerView,
        /** Side whose perspective is shown. */
        val viewer: Side,
        /** Legal commands for [viewer] right now (empty when waiting for AI / opponent / curtain). */
        val legal: List<GameAction>,
        val aiThinking: Boolean,
        /** Hotseat: neutral screen until the next player confirms they hold the device. */
        val curtainFor: Side?,
        val settings: Settings,
        /** Influence forecast per candidate action (my influence, opponent influence) for target selection. */
        val forecasts: Map<GameAction, Pair<Int, Int>>,
        val message: String? = null,
    ) : GameUiState {
        val canAct: Boolean get() = legal.isNotEmpty() && curtainFor == null && !aiThinking
    }
}
