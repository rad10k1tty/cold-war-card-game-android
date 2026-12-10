package com.arpk.cwacg.core.domain

import com.arpk.cwacg.core.model.CardTexts
import com.arpk.cwacg.core.model.Catalog
import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Language
import com.arpk.cwacg.core.model.Side

data class CatalogBundle(val catalog: Catalog, val texts: CardTexts)

enum class MatchStatus { ACTIVE, FINISHED, CORRUPTED }

data class MatchConfig(
    val mode: GameMode,
    /** Side controlled by the local human in SOLO; in HOTSEAT both sides are human. */
    val humanSide: Side,
    val difficulty: Difficulty,
    val seed: Long,
    val tutorial: Boolean = false,
)

data class MatchSummary(
    val matchId: String,
    val mode: GameMode,
    val difficulty: Difficulty,
    val humanSide: Side,
    val status: MatchStatus,
    val round: Int,
    val ciaScore: Int,
    val kgbScore: Int,
    val winner: Side?,
    val createdAt: Long,
    val updatedAt: Long,
    val tutorial: Boolean,
    val actionCount: Int,
)

data class Settings(
    val language: Language = Language.RU,
    val firstLaunchDone: Boolean = false,
    val soundEnabled: Boolean = false,
    val musicEnabled: Boolean = false,
    val reducedMotion: Boolean = false,
    val hotseatPrivacy: Boolean = true,
    val confirmPass: Boolean = true,
    val tutorialHints: Boolean = true,
)

data class Statistics(
    val played: Int,
    val won: Int,
    val lost: Int,
    val drawn: Int,
    val totalPoints: Int,
    val bestScore: Int,
    val bySide: Map<Side, Int>,
    val agentsUsed: Map<String, Int>,
)

enum class Achievement { FIRST_MATCH, FIRST_VICTORY, WIN_AS_CIA, WIN_AS_KGB, WIN_HARD, HUNDRED_POINTS, FIVE_MATCHES, HOTSEAT_MATCH }

/** A saved match that could not be decoded; kept on disk, never silently deleted. */
class CorruptedMatchException(val matchId: String, cause: Throwable) : Exception("Match $matchId could not be restored", cause)
