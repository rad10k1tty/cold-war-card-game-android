package com.arpk.cwacg.core.domain

import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatisticsTest {
    private fun m(id: String, side: Side, winner: Side?, c: Int, k: Int, mode: GameMode = GameMode.SOLO, d: Difficulty = Difficulty.NORMAL) =
        MatchSummary(id, mode, d, side, MatchStatus.FINISHED, 9, c, k, winner, 0, 0, false, 100)

    @Test
    fun computesWinsLossesAndAchievements() {
        val list = listOf(
            m("1", Side.CIA, Side.CIA, 105, 60, d = Difficulty.HARD),
            m("2", Side.KGB, Side.CIA, 100, 40),
            m("3", Side.KGB, null, 50, 50),
            m("4", Side.CIA, Side.KGB, 30, 101, mode = GameMode.HOTSEAT),
        )
        val s = ObserveStatisticsUseCase.compute(list)
        assertEquals(4, s.played)
        assertEquals(1, s.won); assertEquals(1, s.lost); assertEquals(1, s.drawn)
        val a = ObserveAchievementsUseCase.compute(list)
        assertTrue(Achievement.WIN_HARD in a && Achievement.HOTSEAT_MATCH in a && Achievement.HUNDRED_POINTS in a)
        assertTrue(Achievement.WIN_AS_KGB !in a)
    }
}
