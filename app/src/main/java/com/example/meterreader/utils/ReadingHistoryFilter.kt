package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

enum class HistoryPeriod {
    ALL,
    LAST_30_DAYS,
    LAST_90_DAYS,
    THIS_YEAR
}

data class ReadingHistoryItem(
    val reading: Reading,
    val meter: Meter,
    val difference: Float,
    val cost: Float
) {
    val isNegativeDifference: Boolean
        get() = difference < 0f
}

/**
 * Pure Kotlin helper for the reading history screen.
 * Difference and cost are always calculated from the full reading history of the meter,
 * never from the filtered list.
 */
object ReadingHistoryFilter {

    fun normalizeType(type: String?): String = (type ?: "").trim().lowercase(Locale.ROOT)

    fun buildItems(readings: List<Reading>, meters: List<Meter>): List<ReadingHistoryItem> {
        val result = mutableListOf<ReadingHistoryItem>()
        for (meter in meters) {
            val meterReadings = readings
                .filter { it.meterId == meter.id }
                .sortedWith(compareBy<Reading>({ it.date }, { it.id }))
            var previousValue = meter.initialReading
            for (reading in meterReadings) {
                val difference = reading.value - previousValue
                result.add(
                    ReadingHistoryItem(
                        reading = reading,
                        meter = meter,
                        difference = difference,
                        cost = difference * meter.tariff
                    )
                )
                previousValue = reading.value
            }
        }
        return result.sortedWith(
            compareByDescending<ReadingHistoryItem> { it.reading.date }
                .thenByDescending { it.reading.id }
        )
    }

    fun availableTypes(meters: List<Meter>): List<String> {
        val keys = LinkedHashSet<String>()
        for (meter in meters) {
            keys.add(normalizeType(meter.type))
        }
        return keys.sorted()
    }

    fun filter(
        items: List<ReadingHistoryItem>,
        query: String = "",
        meterId: Long? = null,
        typeKey: String? = null,
        period: HistoryPeriod = HistoryPeriod.ALL,
        today: LocalDate = LocalDate.now()
    ): List<ReadingHistoryItem> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        val normalizedTypeKey = typeKey?.let { normalizeType(it) }
        return items.filter { item ->
            matchesMeter(item, meterId) &&
                matchesType(item, normalizedTypeKey) &&
                matchesQuery(item, normalizedQuery) &&
                matchesPeriod(item.reading.date, period, today)
        }
    }

    private fun matchesMeter(item: ReadingHistoryItem, meterId: Long?): Boolean {
        return meterId == null || item.meter.id == meterId
    }

    private fun matchesType(item: ReadingHistoryItem, typeKey: String?): Boolean {
        return typeKey == null || normalizeType(item.meter.type) == typeKey
    }

    private fun matchesQuery(item: ReadingHistoryItem, query: String): Boolean {
        if (query.isEmpty()) return true
        val haystack = listOf(
            item.meter.name,
            item.meter.type,
            item.meter.tag,
            item.reading.date,
            formatValue(item.reading.value),
            item.reading.value.toString()
        ).joinToString("\n").lowercase(Locale.ROOT)
        return haystack.contains(query)
    }

    private fun matchesPeriod(date: String, period: HistoryPeriod, today: LocalDate): Boolean {
        if (period == HistoryPeriod.ALL) return true
        if (period == HistoryPeriod.THIS_YEAR) {
            return date.trim().startsWith(today.year.toString() + "-")
        }
        val parsed = try {
            LocalDate.parse(date.trim())
        } catch (e: DateTimeParseException) {
            return false
        }
        val days = if (period == HistoryPeriod.LAST_30_DAYS) 30L else 90L
        return !parsed.isBefore(today.minusDays(days - 1)) && !parsed.isAfter(today)
    }

    private fun formatValue(value: Float): String {
        val text = String.format(Locale.ROOT, "%.2f", value)
        return text.trimEnd('0').trimEnd('.')
    }
}
