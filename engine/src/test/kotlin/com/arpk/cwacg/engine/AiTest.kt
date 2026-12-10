package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.ai.AiPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTest {
    private val e = TestSupport.engine

    private fun play(seed: Long, cia: AiPlayer, kgb: AiPlayer, maxActions: Int = 3000): GameState {
        var s = e.newGame("ai$seed", seed)
        var n = 0
        while (s.step != Step.GAME_OVER && n++ < maxActions) {
            val p = s.current!!
            val actor = p.owner ?: s.balanceHolder
            val legal = e.legalActions(s, actor)
            val ai = if (actor == Side.CIA) cia else kgb
            val a = ai.chooseAction(e.project(s, actor), legal)
            assertTrue("AI chose illegal action $a", a in legal || a is GameAction.UseNuclearEscalation)
            s = (e.reduce(s, a) as Transition.Accepted).state
        }
        return s
    }

    @Test
    fun hundredEasyVsEasyGamesComplete() {
        var finished = 0
        val wins = mutableMapOf<Side?, Int>()
        for (seed in 1L..100L) {
            val s = play(seed, AiPlayer(TestSupport.catalog, Difficulty.EASY, seed), AiPlayer(TestSupport.catalog, Difficulty.EASY, seed + 1000))
            if (s.step == Step.GAME_OVER) finished++
            wins.merge(s.outcome?.winner, 1, Int::plus)
        }
        println("Easy vs Easy: finished $finished/100, results $wins")
        assertEquals(100, finished)
    }

    @Test
    fun normalVsEasyCompletesAndNormalUsuallyWins() {
        var normalWins = 0
        var finished = 0
        val games = 20
        for (seed in 1L..games) {
            val fast = { d: Difficulty, sd: Long -> AiPlayer(TestSupport.catalog, d, sd, timeBudgetMs = 40L) }
            val normalIsCia = seed % 2 == 0L
            val s = play(seed, fast(if (normalIsCia) Difficulty.NORMAL else Difficulty.EASY, seed), fast(if (normalIsCia) Difficulty.EASY else Difficulty.NORMAL, seed + 7))
            if (s.step == Step.GAME_OVER) finished++
            val normalSide = if (normalIsCia) Side.CIA else Side.KGB
            if (s.outcome?.winner == normalSide) normalWins++
        }
        println("Normal vs Easy: normal won $normalWins/$games")
        assertEquals(games, finished)
        assertTrue(normalWins >= games / 2)
    }

    @Test
    fun aiDecisionTimesWithinBudget() {
        var s = e.newGame("timing", 99L)
        val normal = AiPlayer(TestSupport.catalog, Difficulty.NORMAL, 1L)
        val hard = AiPlayer(TestSupport.catalog, Difficulty.HARD, 2L)
        var maxNormal = 0L
        var maxHard = 0L
        var n = 0
        while (s.step != Step.GAME_OVER && n++ < 60) {
            val actor = s.current!!.owner ?: s.balanceHolder
            val legal = e.legalActions(s, actor)
            val v = e.project(s, actor)
            val t0 = System.nanoTime(); normal.chooseAction(v, legal); maxNormal = maxOf(maxNormal, (System.nanoTime() - t0) / 1_000_000)
            val t1 = System.nanoTime(); val a = hard.chooseAction(v, legal); maxHard = maxOf(maxHard, (System.nanoTime() - t1) / 1_000_000)
            s = (e.reduce(s, a) as Transition.Accepted).state
        }
        println("Max decision time (JVM, CI machine): normal=${maxNormal}ms hard=${maxHard}ms")
        assertTrue(maxNormal < 1000)
        assertTrue(maxHard < 3000)
    }
}
