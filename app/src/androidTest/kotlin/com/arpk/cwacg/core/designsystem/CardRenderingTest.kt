package com.arpk.cwacg.core.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arpk.cwacg.core.designsystem.card.CardPresentation
import com.arpk.cwacg.core.designsystem.card.CatalogCard
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.card.art.CardArtworkRegistry
import com.arpk.cwacg.core.designsystem.theme.ColdWarTheme
import com.arpk.cwacg.core.model.CatalogJson
import com.arpk.cwacg.core.model.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Renders every face (57) and every back (4) in EN/RU/UK at 5:7 and saves PNGs for visual QA
 * (files under the app's external files dir, pull with adb). Requires an emulator/device.
 */
@RunWith(AndroidJUnit4::class)
class CardRenderingTest {
    @get:Rule val rule = createComposeRule()

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun presentation(lang: Language): CardPresentation {
        fun read(n: String) = ctx.assets.open("catalog/$n").bufferedReader().readText()
        return CardPresentation(CatalogJson.parseCatalog(read("cards.json"), read("card_artwork.json")), CatalogJson.parseLocalizations(read("card_localizations.json")), lang)
    }

    @Test
    fun everySceneBuildsWithoutFallback() {
        val p = presentation(Language.EN)
        for (card in p.catalog.all) {
            val scene = CardArtworkRegistry.scene(card.id)
            assertTrue(card.id, scene.operationCount > 3)
        }
        assertEquals(57, CardArtworkRegistry.ids.size)
    }

    @Test
    fun renderAllFacesAndBacksForQa() {
        val out = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "card_qa").apply { mkdirs() }
        for (lang in Language.entries) {
            val p = presentation(lang)
            val ids = p.catalog.all.map { it.id }
            var current by mutableStateOf(ids.first() to true)
            rule.setContent {
                ColdWarTheme {
                    CompositionLocalProvider(LocalCardPresentation provides p) {
                        CatalogCard(p, current.first, Modifier.width(320.dp).testTag("card"), faceUp = current.second)
                    }
                }
            }
            for (id in ids) {
                current = id to true
                rule.waitForIdle()
                save(rule.onNodeWithTag("card").captureToImage().asAndroidBitmap(), File(out, "${lang.tag}_$id.png"))
            }
            for (id in listOf("cia_1", "kgb_1", "military_1", "obj_cuba")) {
                current = id to false
                rule.waitForIdle()
                save(rule.onNodeWithTag("card").captureToImage().asAndroidBitmap(), File(out, "${lang.tag}_back_${p.model(id).back.name.lowercase()}.png"))
            }
        }
    }

    private fun save(b: Bitmap, f: File) = f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
