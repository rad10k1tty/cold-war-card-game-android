package com.arpk.cwacg.core.designsystem

import com.arpk.cwacg.core.designsystem.card.art.generated.generatedSceneFactories
import com.arpk.cwacg.core.model.CatalogJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Exhaustive ID -> Kotlin renderer mapping: all 57 catalog IDs, no extras, no generic fallback. */
class CardArtworkRegistryTest {
    private val cards = CatalogJson.parseCards(File(System.getProperty("cwacg.catalogDir"), "cards.json").readText())

    @Test
    fun everyCatalogCardHasDedicatedRenderer() {
        assertEquals(57, generatedSceneFactories.size)
        assertEquals(cards.map { it.id }.toSet(), generatedSceneFactories.keys)
    }

    @Test
    fun renderersAreDistinctFunctions() {
        assertEquals(57, generatedSceneFactories.values.map { it.toString() }.toSet().size)
        assertTrue(generatedSceneFactories.keys.all { it.isNotBlank() })
    }
}
