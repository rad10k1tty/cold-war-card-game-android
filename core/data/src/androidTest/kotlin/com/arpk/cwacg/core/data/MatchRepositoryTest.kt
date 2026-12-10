package com.arpk.cwacg.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arpk.cwacg.core.data.db.AppDatabase
import com.arpk.cwacg.core.data.repo.RoomMatchRepository
import com.arpk.cwacg.core.domain.CatalogBundle
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.MatchConfig
import com.arpk.cwacg.core.model.CatalogJson
import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.GameEngine
import com.arpk.cwacg.engine.Transition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented: transactional save after each command, exact restore of state and command log. */
@RunWith(AndroidJUnit4::class)
class MatchRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: RoomMatchRepository
    private lateinit var catalog: CatalogRepository

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        val cards = ctx.assets.open("catalog/cards.json").bufferedReader().readText()
        catalog = object : CatalogRepository {
            override suspend fun load() = CatalogBundle(CatalogJson.parseCatalog(cards, null), com.arpk.cwacg.core.model.CardTexts(emptyMap()))
        }
        repo = RoomMatchRepository(db.matchDao(), catalog, Dispatchers.IO)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun savesEveryActionAndRestoresExactState() = runTest {
        val engine = GameEngine(catalog.load().catalog)
        var s = engine.newGame("m1", 123L)
        val config = MatchConfig(GameMode.HOTSEAT, Side.CIA, Difficulty.NORMAL, 123L)
        repo.create(config, s)
        repeat(40) {
            val actor = s.current!!.owner ?: Side.CIA
            val a = engine.legalActions(s, actor).first()
            s = (engine.reduce(s, a) as Transition.Accepted).state
            repo.append("m1", a, s)
        }
        val stored = repo.load("m1")
        assertEquals(s, stored.state)
        assertEquals(40, stored.actions.size)
        assertEquals(1, repo.observeSummaries().first().size)
    }
}
