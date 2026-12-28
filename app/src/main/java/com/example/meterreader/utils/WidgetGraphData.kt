package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading

/**
 * Чистая логика для виджета графика: выбор счётчика, последние показания
 * и нормализация значений для отрисовки мини-графика.
 */
object WidgetGraphData {
    const val MAX_POINTS = 10
    private const val MIN_FRACTION = 0.08f

    fun selectMeter(meters: List<Meter>): Meter? = meters.firstOrNull()

    /**
     * Выбирает счётчик выбранного объекта с самой свежей датой показания.
     * Если показаний нет, возвращает первый счётчик объекта. Чужие счётчики не учитываются.
     */
    fun selectMeter(meters: List<Meter>, readings: List<Reading>): Meter? {
        if (meters.isEmpty()) return null
        val meterIds = meters.map { it.id }.toSet()
        val latest = readings
            .filter { it.meterId in meterIds }
            .maxWithOrNull(compareBy<Reading> { it.date }.thenBy { it.id })
        return meters.firstOrNull { it.id == latest?.meterId } ?: meters.first()
    }

    /**
     * Последние [limit] показаний счётчика в порядке возрастания даты.
     */
    fun lastValues(readings: List<Reading>, meterId: Long, limit: Int = MAX_POINTS): List<Float> {
        if (meterId <= 0L || limit <= 0) return emptyList()
        return readings
            .filter { it.meterId == meterId }
            .sortedWith(compareBy<Reading> { it.date }.thenBy { it.id })
            .takeLast(limit)
            .map { it.value }
    }

    /**
     * Доли высоты от 0 до 1 для точек графика. Минимальное значение не опускается
     * на самый низ (MIN_FRACTION), чтобы линия была видна. Ровный ряд даёт 0.5.
     */
    fun normalizedHeights(values: List<Float>, minFraction: Float = MIN_FRACTION): List<Float> {
        if (values.isEmpty()) return emptyList()
        val min = values.minOrNull() ?: return emptyList()
        val max = values.maxOrNull() ?: return emptyList()
        val range = max - min
        if (range <= 0f) return values.map { 0.5f }
        val safeMin = minFraction.coerceIn(0f, 0.5f)
        return values.map { value ->
            val ratio = ((value - min) / range).coerceIn(0f, 1f)
            safeMin + ratio * (1f - safeMin)
        }
    }
}
