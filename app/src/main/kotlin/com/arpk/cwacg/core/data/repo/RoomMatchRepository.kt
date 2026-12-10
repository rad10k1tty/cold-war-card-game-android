package com.arpk.cwacg.core.data.repo

import com.arpk.cwacg.core.data.db.ActionEntity
import com.arpk.cwacg.core.data.db.MatchDao
import com.arpk.cwacg.core.data.db.MatchEntity
import com.arpk.cwacg.core.data.db.MatchSummaryEntity
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.CorruptedMatchException
import com.arpk.cwacg.core.domain.IoDispatcher
import com.arpk.cwacg.core.domain.MatchConfig
import com.arpk.cwacg.core.domain.MatchRepository
import com.arpk.cwacg.core.domain.MatchStatus
import com.arpk.cwacg.core.domain.MatchSummary
import com.arpk.cwacg.core.domain.StoredMatch
import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.GameEngine
import com.arpk.cwacg.engine.GameState
import com.arpk.cwacg.engine.STATE_SCHEMA_VERSION
import com.arpk.cwacg.engine.Step
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class ConfigDto(val mode: GameMode, val humanSide: Side, val difficulty: Difficulty, val seed: Long, val tutorial: Boolean = false)

@Singleton
class RoomMatchRepository @Inject constructor(
    private val dao: MatchDao,
    private val catalogRepository: CatalogRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : MatchRepository {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = false }

    override suspend fun create(config: MatchConfig, initial: GameState) = withContext(io) {
        val now = System.currentTimeMillis()
        dao.create(matchEntity(config, initial, now), summary(config, initial, now, now, scoresOf(initial)))
    }

    override suspend fun append(matchId: String, action: GameAction, newState: GameState) = withContext(io) {
        val existing = dao.match(matchId) ?: error("Unknown match $matchId")
        val config = decodeConfig(existing)
        val created = dao.summary(matchId)?.createdAt ?: existing.updatedAt
        val now = System.currentTimeMillis()
        val seq = dao.lastSequence(matchId) + 1
        dao.appendAction(
            ActionEntity(matchId, seq, json.encodeToString(GameAction.serializer(), action)),
            matchEntity(config, newState, now),
            summary(config, newState, created, now, scoresOf(newState)),
        )
    }

    override suspend fun load(matchId: String): StoredMatch = withContext(io) {
        val entity = dao.match(matchId) ?: throw CorruptedMatchException(matchId, IllegalStateException("missing"))
        try {
            val state = migrate(entity)
            val actions = dao.actions(matchId).map { json.decodeFromString(GameAction.serializer(), it.actionJson) }
            StoredMatch(decodeConfig(entity), state, actions)
        } catch (t: Throwable) {
            // Never silently drop a save: flag it so the user can see and delete it explicitly.
            dao.setMatchStatus(matchId, MatchStatus.CORRUPTED.name)
            dao.setSummaryStatus(matchId, MatchStatus.CORRUPTED.name)
            throw CorruptedMatchException(matchId, t)
        }
    }

    /** Schema migrations of the serialized engine state. Version 1 is current. */
    private fun migrate(entity: MatchEntity): GameState {
        require(entity.schemaVersion <= STATE_SCHEMA_VERSION) { "Save from a newer app version (${entity.schemaVersion})" }
        return when (entity.schemaVersion) {
            STATE_SCHEMA_VERSION -> json.decodeFromString(GameState.serializer(), entity.stateJson)
            else -> error("No migration path from schema ${entity.schemaVersion}")
        }
    }

    override fun observeSummaries(): Flow<List<MatchSummary>> = dao.observeSummaries().map { list -> list.map { it.toDomain() } }

    override suspend fun delete(matchId: String) = withContext(io) { dao.delete(matchId) }

    override suspend fun latestActive(): MatchSummary? = withContext(io) { dao.latestActive()?.toDomain() }

    private fun decodeConfig(e: MatchEntity): MatchConfig {
        val d = json.decodeFromString(ConfigDto.serializer(), e.configJson)
        return MatchConfig(d.mode, d.humanSide, d.difficulty, d.seed, d.tutorial)
    }

    private fun matchEntity(config: MatchConfig, state: GameState, now: Long) = MatchEntity(
        id = state.matchId,
        schemaVersion = state.schemaVersion,
        stateJson = json.encodeToString(GameState.serializer(), state),
        configJson = json.encodeToString(ConfigDto.serializer(), ConfigDto(config.mode, config.humanSide, config.difficulty, config.seed, config.tutorial)),
        updatedAt = now,
        mode = config.mode.name,
        status = status(state).name,
    )

    private suspend fun scoresOf(state: GameState): Map<Side, Int> = GameEngine(catalogRepository.load().catalog).scores(state)

    private fun summary(config: MatchConfig, state: GameState, created: Long, now: Long, scores: Map<Side, Int>): MatchSummaryEntity {
        return MatchSummaryEntity(
            matchId = state.matchId,
            mode = config.mode.name,
            difficulty = config.difficulty.name,
            humanSide = config.humanSide.name,
            status = status(state).name,
            round = state.round,
            ciaScore = state.outcome?.scores?.get(Side.CIA) ?: scores.getValue(Side.CIA),
            kgbScore = state.outcome?.scores?.get(Side.KGB) ?: scores.getValue(Side.KGB),
            winner = state.outcome?.winner?.name,
            createdAt = created,
            updatedAt = now,
            tutorial = config.tutorial,
            actionCount = state.actionCount,
        )
    }

    private fun status(state: GameState) = if (state.step == Step.GAME_OVER) MatchStatus.FINISHED else MatchStatus.ACTIVE

    private fun MatchSummaryEntity.toDomain() = MatchSummary(
        matchId = matchId,
        mode = GameMode.valueOf(mode),
        difficulty = Difficulty.valueOf(difficulty),
        humanSide = Side.valueOf(humanSide),
        status = MatchStatus.valueOf(status),
        round = round,
        ciaScore = ciaScore,
        kgbScore = kgbScore,
        winner = winner?.let { Side.valueOf(it) },
        createdAt = createdAt,
        updatedAt = updatedAt,
        tutorial = tutorial,
        actionCount = actionCount,
    )
}
