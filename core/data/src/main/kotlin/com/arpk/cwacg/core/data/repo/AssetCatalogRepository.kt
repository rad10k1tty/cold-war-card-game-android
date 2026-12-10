package com.arpk.cwacg.core.data.repo

import android.content.Context
import com.arpk.cwacg.core.domain.CatalogBundle
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.IoDispatcher
import com.arpk.cwacg.core.model.CatalogJson
import com.arpk.cwacg.core.model.Language
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Imports the catalog JSON shipped in app assets (data only; no card images are packaged). */
@Singleton
class AssetCatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) : CatalogRepository {
    private val mutex = Mutex()
    @Volatile private var cached: CatalogBundle? = null

    override suspend fun load(): CatalogBundle = cached ?: mutex.withLock {
        cached ?: withContext(io) {
            fun read(name: String) = context.assets.open("catalog/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val catalog = CatalogJson.parseCatalog(read("cards.json"), read("card_artwork.json"))
            val texts = CatalogJson.parseLocalizations(read("card_localizations.json"))
            validate(CatalogBundle(catalog, texts))
        }.also { cached = it }
    }

    private fun validate(bundle: CatalogBundle): CatalogBundle {
        val c = bundle.catalog
        check(c.all.size == 57) { "Catalog must contain 57 cards, found ${c.all.size}" }
        check(c.agents.size == 12 && c.groups.size == 24 && c.objectives.size == 21) { "Unexpected catalog composition" }
        for (card in c.all) {
            check(c.art.containsKey(card.id)) { "Missing artwork metadata for ${card.id}" }
            for (lang in Language.entries) {
                check(bundle.texts.languages[lang]?.cards?.containsKey(card.id) == true) { "Missing ${lang.tag} text for ${card.id}" }
            }
        }
        return bundle
    }
}
