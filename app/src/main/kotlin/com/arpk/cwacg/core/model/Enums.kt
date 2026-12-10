package com.arpk.cwacg.core.model

import kotlinx.serialization.Serializable

/** The two symmetric factions. */
@Serializable
enum class Side {
    CIA, KGB;

    val opponent: Side get() = if (this == CIA) KGB else CIA
}

/** Group factions. [code] is the bias icon code used in cards.json (M P $ E). */
@Serializable
enum class Category(val code: Char) {
    MILITARY('M'), POLITICAL('P'), ECONOMIC('$'), MEDIA('E');

    companion object {
        fun fromCode(c: Char): Category = entries.firstOrNull { it.code == c }
            ?: throw IllegalArgumentException("Unknown bias code '$c'")

        fun fromName(name: String): Category = valueOf(name.uppercase())
    }
}

/** Agent abilities, keyed by the printed initiative value. */
@Serializable
enum class AgentRole(val initiative: Int) {
    MASTER_SPY(1), DEPUTY_DIRECTOR(2), DOUBLE_AGENT(3), ANALYST(4), ASSASSIN(5), DIRECTOR(6);

    companion object {
        fun fromInitiative(i: Int): AgentRole = entries.firstOrNull { it.initiative == i }
            ?: throw IllegalArgumentException("Unknown initiative $i")
    }
}

/** Phase in which an event ability may be used. */
@Serializable
enum class GamePhase { BRIEFING, PLANNING, INFLUENCE, CEASE_FIRE, DEBRIEFING, DETENTE, GAME_OVER }

/** The six captured-objective event abilities. */
@Serializable
enum class EventKind(val cardId: String, val phase: GamePhase) {
    NOBEL_PEACE_PRIZE("event_nobel_peace_prize", GamePhase.CEASE_FIRE),
    OLYMPIC_GAMES("event_olympic_games", GamePhase.DETENTE),
    LIVE_BENEFIT("event_live_benefit", GamePhase.INFLUENCE),
    NUCLEAR_ESCALATION("event_nuclear_escalation", GamePhase.INFLUENCE),
    SPACE_RACE("event_space_race", GamePhase.DETENTE),
    SUMMIT_MEETING("event_summit_meeting", GamePhase.INFLUENCE);

    companion object {
        fun fromCardId(id: String): EventKind? = entries.firstOrNull { it.cardId == id }
    }
}

enum class CardType { AGENT, GROUP, NATION, EVENT }

/** Shared back designs (four decks). */
enum class CardBack { CIA, KGB, GROUP, OBJECTIVE }

enum class Language(val tag: String) {
    RU("ru"), EN("en"), UK("uk"), FR("fr"), DE("de");

    companion object {
        fun fromTag(tag: String?): Language = entries.firstOrNull { it.tag == tag } ?: RU
    }
}

enum class Difficulty { EASY, NORMAL, HARD }

enum class GameMode { SOLO, HOTSEAT }
