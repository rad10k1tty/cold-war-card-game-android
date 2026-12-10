package com.arpk.cwacg.core.domain

import com.arpk.cwacg.core.model.Language
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.GameState
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    /** Loads and validates cards.json, card_artwork.json and card_localizations.json. */
    suspend fun load(): CatalogBundle
}

data class StoredMatch(val config: MatchConfig, val state: GameState, val actions: List<GameAction>)

interface MatchRepository {
    suspend fun create(config: MatchConfig, initial: GameState)

    /** Atomically persists the new state and the accepted action (one transaction per command). */
    suspend fun append(matchId: String, action: GameAction, newState: GameState)

    /** @throws CorruptedMatchException if the stored state cannot be decoded or migrated. */
    suspend fun load(matchId: String): StoredMatch

    fun observeSummaries(): Flow<List<MatchSummary>>

    suspend fun delete(matchId: String)

    suspend fun latestActive(): MatchSummary?
}

interface SettingsRepository {
    val settings: Flow<Settings>
    suspend fun setLanguage(language: Language)
    suspend fun setFirstLaunchDone()
    suspend fun setSound(enabled: Boolean)
    suspend fun setMusic(enabled: Boolean)
    suspend fun setReducedMotion(enabled: Boolean)
    suspend fun setHotseatPrivacy(enabled: Boolean)
    suspend fun setConfirmPass(enabled: Boolean)
    suspend fun setTutorialHints(enabled: Boolean)
}
