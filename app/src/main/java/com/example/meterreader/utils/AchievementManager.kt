package com.example.meterreader.utils

import android.content.Context
import com.example.meterreader.DatabaseHelper
import java.time.LocalDate
import java.time.ZoneId

object AchievementManager {
    private const val PREFS_NAME = "achievements"
    private const val KEY_FIRST_LAUNCH_MS = "first_launch_ms"
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    data class Achievement(
        val id: String,
        val name: String,
        val description: String,
        val icon: String,
        val progress: (AchievementContext) -> Int,
        val target: Int
    ) {
        fun progressIn(context: AchievementContext): Int =
            progress(context).coerceIn(0, target)
    }

    /**
     * Данные приложения, по которым проверяются все достижения.
     */
    data class AchievementContext(
        val metersCount: Int = 0,
        val readingsCount: Int = 0,
        val goalsCount: Int = 0,
        val objectsCount: Int = 0,
        val daysSinceFirstLaunch: Long = 0L,
        val longestConsecutiveMonths: Int = 0,
        val maxReductionPercent: Double = 0.0
    )

    val allAchievements: List<Achievement> = listOf(
        Achievement(
            id = "first_step",
            name = "Первый шаг",
            description = "Добавлен первый счётчик",
            icon = "🔧",
            progress = { it.metersCount },
            target = 1
        ),
        Achievement(
            id = "first_reading",
            name = "Счёт пошёл",
            description = "Сохранено первое показание",
            icon = "📝",
            progress = { it.readingsCount },
            target = 1
        ),
        Achievement(
            id = "master_accounting",
            name = "Мастер учёта",
            description = "Прошло 30 календарных дней с первого запуска приложения",
            icon = "🏆",
            progress = { it.daysSinceFirstLaunch.coerceAtMost(30).toInt() },
            target = AchievementRules.FIRST_LAUNCH_DAYS
        ),
        Achievement(
            id = "keeper_history",
            name = "Хранитель истории",
            description = "Сохранено 12 показаний",
            icon = "📚",
            progress = { it.readingsCount.coerceAtMost(AchievementRules.HISTORY_READINGS_TARGET) },
            target = AchievementRules.HISTORY_READINGS_TARGET
        ),
        Achievement(
            id = "punctual",
            name = "Пунктуальность",
            description = "Показания вносились в течение трёх последовательных календарных месяцев",
            icon = "📅",
            progress = { it.longestConsecutiveMonths.coerceAtMost(AchievementRules.PUNCTUAL_MONTHS_TARGET) },
            target = AchievementRules.PUNCTUAL_MONTHS_TARGET
        ),
        Achievement(
            id = "planner",
            name = "Планировщик",
            description = "Создана первая цель",
            icon = "🎯",
            progress = { it.goalsCount },
            target = 1
        ),
        Achievement(
            id = "order_master",
            name = "Хозяин порядка",
            description = "Создан второй объект учёта",
            icon = "🏠",
            progress = { (it.objectsCount - 1).coerceIn(0, 1) },
            target = 1
        ),
        Achievement(
            id = "economist",
            name = "Экономист",
            description = "Расход по счётчику снизился минимум на 10% в следующем месяце",
            icon = "💰",
            progress = {
                it.maxReductionPercent
                    .coerceAtLeast(0.0)
                    .coerceAtMost(AchievementRules.ECONOMY_REDUCTION_PERCENT)
                    .toInt()
            },
            target = AchievementRules.ECONOMY_REDUCTION_PERCENT.toInt()
        )
    )

    /**
     * Запоминает надёжный timestamp первого запуска приложения.
     * Для уже существующих пользователей берётся дата самого раннего показания,
     * чтобы срок использования учитывался честно. Если данных нет, берётся текущее время.
     */
    fun initFirstLaunch(context: Context, db: DatabaseHelper) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getLong(KEY_FIRST_LAUNCH_MS, 0L) > 0L) return
        val earliestReadingMs = db.getAllReadings()
            .mapNotNull { reading ->
                runCatching {
                    LocalDate.parse(reading.date.trim())
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()
                }.getOrNull()
            }
            .minOrNull()
        val firstLaunch = earliestReadingMs ?: System.currentTimeMillis()
        prefs.edit().putLong(KEY_FIRST_LAUNCH_MS, firstLaunch).apply()
    }

    fun firstLaunchMillis(context: Context): Long =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_FIRST_LAUNCH_MS, 0L)

    /**
     * Строит снимок данных приложения для проверки достижений.
     */
    fun buildContext(
        db: DatabaseHelper,
        nowMillis: Long = System.currentTimeMillis()
    ): AchievementContext {
        val objects = db.getAllObjects()
        val meters = db.getAllMeters()
        val readings = db.getAllReadings()
        val meterIds = meters.map { it.id }.toSet()
        val appReadings = readings.filter { it.meterId in meterIds }
        val months = appReadings.mapNotNull { it.date.trim().take(7).takeIf { m -> m.length == 7 } }.toSet()
        val firstLaunch = firstLaunchMillis(db.context)
        val days = if (firstLaunch > 0L) {
            ((nowMillis - firstLaunch).coerceAtLeast(0L) / DAY_MS)
        } else {
            0L
        }

        var maxReduction = 0.0
        for (meter in meters) {
            val perMonth = monthlyConsumption(meter.initialReading, readings.filter { it.meterId == meter.id })
            val reduction = AchievementRules.maxMonthlyReductionPercent(perMonth)
            if (reduction > maxReduction) maxReduction = reduction
        }

        return AchievementContext(
            metersCount = meters.size,
            readingsCount = appReadings.size,
            goalsCount = db.getGoalsCount(),
            objectsCount = objects.size,
            daysSinceFirstLaunch = days,
            longestConsecutiveMonths = AchievementRules.longestConsecutiveMonths(months),
            maxReductionPercent = maxReduction
        )
    }

    /**
     * Расход по счётчику за каждый месяц (yyyy-MM). Отрицательные разницы пропускаются.
     */
    private fun monthlyConsumption(
        initialReading: Float,
        meterReadings: List<com.example.meterreader.Reading>
    ): Map<String, Double> {
        val sorted = meterReadings.sortedWith(compareBy<com.example.meterreader.Reading> { it.date }.thenBy { it.id })
        val result = linkedMapOf<String, Double>()
        var previousValue = initialReading.toDouble()
        val byMonth = sorted.groupBy { it.date.take(7) }
        for ((month, monthReadings) in byMonth) {
            if (month.length != 7) continue
            val last = monthReadings.last().value.toDouble()
            val diff = last - previousValue
            if (diff >= 0.0) {
                result[month] = diff
            }
            previousValue = last
        }
        return result
    }

    /**
     * Проверяет достижения, сохраняет новые и возвращает список только что полученных.
     * Повторная выдача исключена первичным ключом таблицы achievements.
     */
    fun evaluate(context: Context, db: DatabaseHelper): List<Achievement> {
        initFirstLaunch(context, db)
        val ctx = buildContext(db)
        val unlocked = db.getUnlockedAchievementIds().toMutableSet()
        val newlyUnlocked = mutableListOf<Achievement>()
        for (achievement in allAchievements) {
            if (achievement.id in unlocked) continue
            if (achievement.progressIn(ctx) >= achievement.target) {
                if (db.unlockAchievement(achievement.id)) {
                    newlyUnlocked.add(achievement)
                    unlocked.add(achievement.id)
                }
            }
        }
        if (newlyUnlocked.isNotEmpty()) {
            val title = if (newlyUnlocked.size == 1) {
                "Новое достижение: ${newlyUnlocked.first().name}"
            } else {
                "Новые достижения"
            }
            val text = newlyUnlocked.joinToString(", ") { it.name }
            NotificationHelper(context).showAchievement(title, text)
        }
        return newlyUnlocked
    }

    fun getTitle(unlockedCount: Int): String = AchievementRules.titleFor(unlockedCount)

    fun getNextTitle(unlockedCount: Int): Pair<String, Int>? = AchievementRules.nextTitle(unlockedCount)
}
