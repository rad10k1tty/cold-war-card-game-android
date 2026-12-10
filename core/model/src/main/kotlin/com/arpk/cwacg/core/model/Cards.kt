package com.arpk.cwacg.core.model

/** Immutable catalog card. Original IDs from cards.json are preserved verbatim. */
sealed interface Card {
    val id: String
    val name: String
    val type: CardType
    val back: CardBack
}

data class AgentCard(
    override val id: String,
    override val name: String,
    val side: Side,
    val initiative: Int,
) : Card {
    val role: AgentRole get() = AgentRole.fromInitiative(initiative)
    override val type: CardType get() = CardType.AGENT
    override val back: CardBack get() = if (side == Side.CIA) CardBack.CIA else CardBack.KGB
}

data class GroupCard(
    override val id: String,
    override val name: String,
    val category: Category,
    val influence: Int,
) : Card {
    override val type: CardType get() = CardType.GROUP
    override val back: CardBack get() = CardBack.GROUP
}

/** Nation or event objective. Events carry an [eventKind]. */
data class ObjectiveCard(
    override val id: String,
    override val name: String,
    val stability: Int,
    val population: Int,
    val vp: Int,
    val bias: List<Category>,
    val eventKind: EventKind? = null,
    val effectSummary: String? = null,
) : Card {
    override val type: CardType get() = if (eventKind != null) CardType.EVENT else CardType.NATION
    override val back: CardBack get() = CardBack.OBJECTIVE
}

/** Visual metadata from card_artwork.json (no runtime file references). */
data class CardArtMeta(
    val id: String,
    val template: String,
    val accent: Long,
    val motif: String,
    val back: CardBack,
    val flagNote: String? = null,
)

class Catalog(cards: List<Card>, val art: Map<String, CardArtMeta> = emptyMap()) {
    val all: List<Card> = cards
    val byId: Map<String, Card> = cards.associateBy { it.id }
    val agents: List<AgentCard> = cards.filterIsInstance<AgentCard>()
    val groups: List<GroupCard> = cards.filterIsInstance<GroupCard>()
    val objectives: List<ObjectiveCard> = cards.filterIsInstance<ObjectiveCard>()

    init {
        require(byId.size == cards.size) { "Duplicate card IDs in catalog" }
    }

    fun agent(id: String): AgentCard = byId[id] as? AgentCard ?: error("Not an agent: $id")
    fun group(id: String): GroupCard = byId[id] as? GroupCard ?: error("Not a group: $id")
    fun objective(id: String): ObjectiveCard = byId[id] as? ObjectiveCard ?: error("Not an objective: $id")
    fun agentsOf(side: Side): List<AgentCard> = agents.filter { it.side == side }.sortedBy { it.initiative }
}
