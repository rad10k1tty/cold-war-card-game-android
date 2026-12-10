package com.arpk.cwacg.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogTest {
    private val dir = File(System.getProperty("cwacg.catalogDir"))
    private val catalog = CatalogJson.parseCatalog(
        File(dir, "cards.json").readText(),
        File(dir, "card_artwork.json").readText(),
    )
    private val texts = CatalogJson.parseLocalizations(File(dir, "card_localizations.json").readText())

    @Test
    fun catalogHas57UniqueCards() {
        assertEquals(57, catalog.all.size)
        assertEquals(57, catalog.byId.size)
        assertEquals(12, catalog.agents.size)
        assertEquals(24, catalog.groups.size)
        assertEquals(15, catalog.objectives.count { it.eventKind == null })
        assertEquals(6, catalog.objectives.count { it.eventKind != null })
    }

    @Test
    fun agentsAreSixPerSideWithDistinctInitiative() {
        for (side in Side.entries) {
            val inits = catalog.agentsOf(side).map { it.initiative }
            assertEquals(listOf(1, 2, 3, 4, 5, 6), inits)
        }
    }

    @Test
    fun groupsAreSixPerCategoryInfluenceOneToSix() {
        for (c in Category.entries) {
            assertEquals(listOf(1, 2, 3, 4, 5, 6), catalog.groups.filter { it.category == c }.map { it.influence }.sorted())
        }
    }

    @Test
    fun biasContainsAllFourCategoriesOnce() {
        for (o in catalog.objectives) {
            assertEquals(o.id, Category.entries.toSet(), o.bias.toSet())
            assertEquals(4, o.bias.size)
        }
    }

    @Test
    fun everyCardHasArtMetaAndThreeLocalizations() {
        for (card in catalog.all) {
            assertNotNull(card.id, catalog.art[card.id])
            for (lang in Language.entries) {
                val t = texts.languages[lang]?.cards?.get(card.id)
                assertNotNull("${card.id} ${lang.tag}", t)
                assertTrue(t!!.name.isNotBlank())
            }
        }
    }

    @Test
    fun fourSharedBacks() {
        assertEquals(CardBack.entries.toSet(), catalog.all.map { it.back }.toSet())
        for (card in catalog.all) assertEquals(card.id, catalog.art[card.id]!!.back, card.back)
    }
}
