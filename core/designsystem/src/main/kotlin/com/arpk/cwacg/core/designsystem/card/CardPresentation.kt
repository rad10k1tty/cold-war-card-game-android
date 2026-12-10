package com.arpk.cwacg.core.designsystem.card

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.arpk.cwacg.core.model.AgentCard
import com.arpk.cwacg.core.model.Card
import com.arpk.cwacg.core.model.CardBack
import com.arpk.cwacg.core.model.CardTexts
import com.arpk.cwacg.core.model.CardType
import com.arpk.cwacg.core.model.Catalog
import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.GroupCard
import com.arpk.cwacg.core.model.Language
import com.arpk.cwacg.core.model.ObjectiveCard
import com.arpk.cwacg.core.model.Side

/** Catalog + EN/RU/UK card texts + current language, provided once at the app root. */
@Immutable
class CardPresentation(val catalog: Catalog, val texts: CardTexts, val language: Language) {
    private val cache = HashMap<String, CardUiModel>()

    fun label(key: String): String = texts.label(language, key)
    fun name(id: String): String = texts.card(language, id).name
    fun backTitle(back: CardBack): String = label(
        when (back) {
            CardBack.CIA -> "CIA"; CardBack.KGB -> "KGB"; CardBack.GROUP -> "group"; CardBack.OBJECTIVE -> "objective"
        },
    )
    fun sideLabel(side: Side): String = label(side.name)
    fun categoryLabel(c: Category): String = label(c.name.lowercase())

    fun model(id: String): CardUiModel = synchronized(cache) { cache.getOrPut(id) { build(catalog.byId.getValue(id)) } }

    private fun build(card: Card): CardUiModel {
        val t = texts.card(language, card.id)
        val accent = catalog.art[card.id]?.accent?.let { Color(it) } ?: Color(0xFF53634D)
        val typeKey = when (card.type) { CardType.AGENT -> "agent"; CardType.GROUP -> "group"; CardType.NATION -> "nation"; CardType.EVENT -> "event" }
        val left = when (card) {
            is AgentCard -> label(card.side.name)
            is GroupCard -> label(card.category.name.lowercase())
            else -> label(typeKey)
        }
        val stats = when (card) {
            is AgentCard -> listOf(CardStat(label("initiative"), card.initiative.toString()))
            is GroupCard -> listOf(CardStat(label("influence"), card.influence.toString()))
            is ObjectiveCard -> listOf(
                CardStat(label("stability"), card.stability.toString()),
                CardStat(label("population"), card.population.toString()),
                CardStat(label("vp"), card.vp.toString()),
            )
        }
        val bias = (card as? ObjectiveCard)?.let { o ->
            label("bias") + ": " + o.bias.joinToString(" → ") { label(it.name.lowercase()) }
        }
        return CardUiModel(
            id = card.id,
            type = card.type,
            back = card.back,
            accent = accent,
            tagLeft = left,
            tagRight = label(typeKey),
            name = t.name,
            description = t.description,
            eventCost = if (card.type == CardType.EVENT) label("cost") else null,
            stats = stats,
            biasLine = bias,
            backTitle = backTitle(card.back),
            classifiedLabel = label("classified"),
        )
    }
}

val LocalCardPresentation = staticCompositionLocalOf<CardPresentation> { error("CardPresentation not provided") }

/** Convenience: renders face or back of a catalog card. */
@Composable
fun CatalogCard(
    presentation: CardPresentation,
    id: String,
    modifier: Modifier = Modifier,
    faceUp: Boolean = true,
    state: CardVisualState = CardVisualState(),
    scrollable: Boolean = false,
) {
    val model = remember(presentation, id) { presentation.model(id) }
    if (faceUp) {
        CardFace(model, modifier, state, scrollableDescription = scrollable)
    } else {
        CardBackFace(model.back, model.backTitle, model.classifiedLabel, modifier, state)
    }
}
