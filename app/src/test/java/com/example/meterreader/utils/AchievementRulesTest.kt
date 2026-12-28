package com.example.meterreader.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AchievementRulesTest {

    @Test
    fun threeConsecutiveMonthsRequiredForPunctuality() {
        assertEquals(3, AchievementRules.longestConsecutiveMonths(listOf("2026-01", "2026-02", "2026-03")))
        assertEquals(1, AchievementRules.longestConsecutiveMonths(listOf("2026-03", "2026-03", "2026-03")))
        assertEquals(2, AchievementRules.longestConsecutiveMonths(listOf("2026-01", "2026-03", "2026-04")))
        assertEquals(3, AchievementRules.longestConsecutiveMonths(listOf("2025-12", "2026-01", "2026-02")))
        assertEquals(0, AchievementRules.longestConsecutiveMonths(emptyList()))
        assertEquals(0, AchievementRules.longestConsecutiveMonths(listOf("bad", "")))
    }

    @Test
    fun economyRequiresTenPercentReductionBetweenNeighbouringMonths() {
        val tenPercent = AchievementRules.maxMonthlyReductionPercent(
            mapOf("2026-01" to 100.0, "2026-02" to 90.0)
        )
        assertEquals(10.0, tenPercent, 0.001)

        val smallDrop = AchievementRules.maxMonthlyReductionPercent(
            mapOf("2026-01" to 100.0, "2026-02" to 95.0)
        )
        assertEquals(5.0, smallDrop, 0.001)

        val nonNeighbouring = AchievementRules.maxMonthlyReductionPercent(
            mapOf("2026-01" to 100.0, "2026-03" to 10.0)
        )
        assertEquals(0.0, nonNeighbouring, 0.001)

        val growthOnly = AchievementRules.maxMonthlyReductionPercent(
            mapOf("2026-01" to 50.0, "2026-02" to 80.0)
        )
        assertEquals(0.0, growthOnly, 0.001)
    }

    @Test
    fun economyIgnoresZeroAndNegativeConsumption() {
        val result = AchievementRules.maxMonthlyReductionPercent(
            mapOf("2026-01" to 0.0, "2026-02" to -5.0, "2026-03" to 10.0)
        )
        assertEquals(0.0, result, 0.001)
    }

    @Test
    fun titlesFollowAchievementOrder() {
        assertEquals("Новичок", AchievementRules.titleFor(0))
        assertEquals("Новичок", AchievementRules.titleFor(1))
        assertEquals("Хранитель учёта", AchievementRules.titleFor(2))
        assertEquals("Опытный хозяин", AchievementRules.titleFor(4))
        assertEquals("Мастер учёта", AchievementRules.titleFor(6))
        assertEquals("Легенда ЖКХ", AchievementRules.titleFor(8))
        assertEquals("Хранитель учёта" to 2, AchievementRules.nextTitle(0))
        assertEquals("Мастер учёта" to 6, AchievementRules.nextTitle(4))
        assertNull(AchievementRules.nextTitle(8))
    }
}
