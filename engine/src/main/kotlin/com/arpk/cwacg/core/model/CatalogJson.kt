package com.arpk.cwacg.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pure-Kotlin importer for cards.json / card_artwork.json / card_localizations.json.
 * Unknown fields (e.g. the original "front"/"back" scan paths) are ignored and never
 * reach runtime models.
 */
object CatalogJson {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class CardDto(
        val id: String,
        val name: String,
        val type: String,
        val side: String? = null,
        val initiative: Int? = null,
        val category: String? = null,
        val influence: Int? = null,
        val stability: Int? = null,
        val population: Int? = null,
        val vp: Int? = null,
        val bias: String? = null,
        val effect: String? = null,
    )

    @Serializable
    private data class ArtDto(
        val id: String,
        val template: String,
        val accent: String,
        val motif: String,
        val back: String,
        val flag_note: String? = null,
    )

    fun parseCards(text: String): List<Card> = json.decodeFromString<List<CardDto>>(text).map { d ->
        when (d.type) {
            "agent" -> AgentCard(d.id, d.name, Side.valueOf(d.side!!), d.initiative!!)
            "group" -> GroupCard(d.id, d.name, Category.fromName(d.category!!), d.influence!!)
            "nation", "event" -> ObjectiveCard(
                id = d.id,
                name = d.name,
                stability = d.stability!!,
                population = d.population!!,
                vp = d.vp!!,
                bias = d.bias!!.map { Category.fromCode(it) },
                eventKind = if (d.type == "event") {
                    EventKind.fromCardId(d.id) ?: error("Unknown event ${d.id}")
                } else {
                    null
                },
                effectSummary = d.effect,
            )
            else -> error("Unknown card type ${d.type} for ${d.id}")
        }
    }

    fun parseArt(text: String): Map<String, CardArtMeta> =
        json.decodeFromString<List<ArtDto>>(text).associate { d ->
            d.id to CardArtMeta(
                id = d.id,
                template = d.template,
                accent = ("FF" + d.accent.removePrefix("#")).toLong(16),
                motif = d.motif,
                back = when (d.back) {
                    "back_cia" -> CardBack.CIA
                    "back_kgb" -> CardBack.KGB
                    "back_group" -> CardBack.GROUP
                    "back_objective" -> CardBack.OBJECTIVE
                    else -> error("Unknown back ${d.back}")
                },
                flagNote = d.flag_note,
            )
        }

    fun parseCatalog(cardsJson: String, artJson: String?): Catalog =
        Catalog(parseCards(cardsJson), artJson?.let { parseArt(it) } ?: emptyMap())

    @Serializable
    private data class LocalizedCardDto(val name: String, val description: String)

    @Serializable
    private data class LanguageDto(val labels: Map<String, String>, val cards: Map<String, LocalizedCardDto>)

    fun parseLocalizations(text: String): CardTexts {
        val raw = json.decodeFromString<Map<String, LanguageDto>>(text)
        return CardTexts(
            raw.mapNotNull { (tag, dto) ->
                val lang = Language.entries.firstOrNull { it.tag == tag } ?: return@mapNotNull null
                lang to LanguageTexts(dto.labels, dto.cards.mapValues { LocalizedCard(it.value.name, it.value.description) })
            }.toMap(),
        )
    }
}

data class LocalizedCard(val name: String, val description: String)

data class LanguageTexts(val labels: Map<String, String>, val cards: Map<String, LocalizedCard>)

/** EN/RU/UK card texts from card_localizations.json (V6 paraphrased text source). */
class CardTexts(val languages: Map<Language, LanguageTexts>) {
    fun card(lang: Language, id: String): LocalizedCard =
        languages[lang]?.cards?.get(id) ?: languages[Language.EN]?.cards?.get(id) ?: LocalizedCard(id, "")

    fun label(lang: Language, key: String): String =
        languages[lang]?.labels?.get(key) ?: languages[Language.EN]?.labels?.get(key) ?: key
}
