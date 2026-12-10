package com.arpk.cwacg.core.domain

import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.GameEngine
import com.arpk.cwacg.engine.GameState
import com.arpk.cwacg.engine.Transition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

class StartMatchUseCase @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val matchRepository: MatchRepository,
) {
    suspend operator fun invoke(config: MatchConfig): String {
        val bundle = catalogRepository.load()
        val id = UUID.randomUUID().toString()
        val engine = GameEngine(bundle.catalog)
        val state = engine.newGame(id, config.seed)
        matchRepository.create(config, state)
        return id
    }
}

/** Validates a command with the engine and persists it transactionally. */
class SubmitActionUseCase @Inject constructor(
    private val matchRepository: MatchRepository,
) {
    sealed interface Result {
        data class Accepted(val state: GameState) : Result
        data class Rejected(val reason: String) : Result
    }

    suspend operator fun invoke(engine: GameEngine, state: GameState, action: GameAction): Result =
        when (val t = engine.reduce(state, action)) {
            is Transition.Rejected -> Result.Rejected(t.reason)
            is Transition.Accepted -> {
                matchRepository.append(state.matchId, action, t.state)
                Result.Accepted(t.state)
            }
        }
}

/** Rebuilds a match from seed + command log and compares it with the stored snapshot. */
class VerifyReplayUseCase @Inject constructor(private val catalogRepository: CatalogRepository) {
    suspend operator fun invoke(stored: StoredMatch): Boolean {
        val engine = GameEngine(catalogRepository.load().catalog)
        var s = engine.newGame(stored.state.matchId, stored.state.seed)
        for (a in stored.actions) {
            s = (engine.reduce(s, a) as? Transition.Accepted)?.state ?: return false
        }
        return s == stored.state
    }
}

class ObserveStatisticsUseCase @Inject constructor(private val matchRepository: MatchRepository) {
    operator fun invoke(): Flow<Statistics> = matchRepository.observeSummaries().map { list -> compute(list) }

    companion object {
        fun compute(list: List<MatchSummary>): Statistics {
            val done = list.filter { it.status == MatchStatus.FINISHED && !it.tutorial }
            val solo = done.filter { it.mode == GameMode.SOLO }
            var won = 0; var lost = 0; var drawn = 0
            for (m in solo) when (m.winner) { null -> drawn++; m.humanSide -> won++; else -> lost++ }
            val points = solo.sumOf { if (it.humanSide == Side.CIA) it.ciaScore else it.kgbScore }
            val best = done.maxOfOrNull { maxOf(it.ciaScore, it.kgbScore) } ?: 0
            return Statistics(
                played = done.size, won = won, lost = lost, drawn = drawn, totalPoints = points, bestScore = best,
                bySide = Side.entries.associateWith { s -> solo.count { it.humanSide == s } },
                agentsUsed = emptyMap(),
            )
        }
    }
}

class ObserveAchievementsUseCase @Inject constructor(private val matchRepository: MatchRepository) {
    operator fun invoke(): Flow<Set<Achievement>> = matchRepository.observeSummaries().map { compute(it) }

    companion object {
        fun compute(list: List<MatchSummary>): Set<Achievement> {
            val done = list.filter { it.status == MatchStatus.FINISHED && !it.tutorial }
            val wins = done.filter { it.mode == GameMode.SOLO && it.winner == it.humanSide }
            return buildSet {
                if (done.isNotEmpty()) add(Achievement.FIRST_MATCH)
                if (wins.isNotEmpty()) add(Achievement.FIRST_VICTORY)
                if (wins.any { it.humanSide == Side.CIA }) add(Achievement.WIN_AS_CIA)
                if (wins.any { it.humanSide == Side.KGB }) add(Achievement.WIN_AS_KGB)
                if (wins.any { it.difficulty == Difficulty.HARD }) add(Achievement.WIN_HARD)
                if (done.any { maxOf(it.ciaScore, it.kgbScore) >= 100 }) add(Achievement.HUNDRED_POINTS)
                if (done.size >= 5) add(Achievement.FIVE_MATCHES)
                if (done.any { it.mode == GameMode.HOTSEAT }) add(Achievement.HOTSEAT_MATCH)
            }
        }
    }
}
