package com.example.meterreader.utils

import java.time.YearMonth

/**
 * Чистые правила системы достижений. Проверяются в unit-тестах.
 */
object AchievementRules {
    const val FIRST_LAUNCH_DAYS = 30
    const val HISTORY_READINGS_TARGET = 12
    const val PUNCTUAL_MONTHS_TARGET = 3
    const val ECONOMY_REDUCTION_PERCENT = 10.0
    const val MAX_TITLES_ACHIEVEMENTS = 8

    /**
     * Самая длинная цепочка последовательных календарных месяцев (формат yyyy-MM).
     */
    fun longestConsecutiveMonths(monthKeys: Collection<String>): Int {
        val months = monthKeys
            .mapNotNull { key -> runCatching { YearMonth.parse(key.trim()) }.getOrNull() }
            .distinct()
            .sorted()
        var best = 0
        var run = 0
        var previous: YearMonth? = null
        for (month in months) {
            run = if (previous != null && previous.plusMonths(1) == month) run + 1 else 1
            if (run > best) best = run
            previous = month
        }
        return best
    }

    /**
     * Максимальное снижение расхода по счётчику между соседними календарными месяцами, в процентах.
     * Учитываются только соседние месяцы с достоверным (неотрицательным) расходом.
     */
    fun maxMonthlyReductionPercent(consumptionByMonth: Map<String, Double>): Double {
        val entries = consumptionByMonth
            .mapNotNull { (key, value) ->
                runCatching { YearMonth.parse(key.trim()) to value }.getOrNull()
            }
            .sortedBy { it.first }
        var best = 0.0
        for (i in 1 until entries.size) {
            val (prevMonth, prevValue) = entries[i - 1]
            val (curMonth, curValue) = entries[i]
            if (prevMonth.plusMonths(1) != curMonth) continue
            if (prevValue <= 0.0 || curValue < 0.0) continue
            val reduction = (prevValue - curValue) / prevValue * 100.0
            if (reduction > best) best = reduction
        }
        return best
    }

    /**
     * Титул пользователя зависит от числа полученных достижений.
     */
    fun titleFor(unlockedCount: Int): String = when {
        unlockedCount >= 8 -> "Легенда ЖКХ"
        unlockedCount >= 6 -> "Мастер учёта"
        unlockedCount >= 4 -> "Опытный хозяин"
        unlockedCount >= 2 -> "Хранитель учёта"
        else -> "Новичок"
    }

    /**
     * Следующий титул и число достижений, необходимое для него.
     */
    fun nextTitle(unlockedCount: Int): Pair<String, Int>? = when {
        unlockedCount < 2 -> "Хранитель учёта" to 2
        unlockedCount < 4 -> "Опытный хозяин" to 4
        unlockedCount < 6 -> "Мастер учёта" to 6
        unlockedCount < 8 -> "Легенда ЖКХ" to 8
        else -> null
    }
}
