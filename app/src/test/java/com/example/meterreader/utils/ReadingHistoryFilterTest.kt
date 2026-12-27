package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadingHistoryFilterTest {

    private fun meter(
        id: Long,
        name: String = "Счётчик $id",
        type: String = "Вода",
        initial: Float = 0f,
        tariff: Float = 10f,
        tag: String = ""
    ) = Meter(id = id, name = name, type = type, initialReading = initial, tariff = tariff, tag = tag, objectId = 1L)

    private fun reading(id: Long, meterId: Long, value: Float, date: String) =
        Reading(id = id, meterId = meterId, value = value, date = date)

    private fun sampleMeters() = listOf(
        meter(1, "Кухня", "Вода", initial = 100f, tariff = 2f, tag = "hot"),
        meter(2, "Светлый", "Свет", initial = 0f, tariff = 5f, tag = "day")
    )

    private fun sampleReadings() = listOf(
        reading(1, 1, 120f, "2026-01-10"),
        reading(2, 1, 150f, "2026-02-10"),
        reading(3, 1, 200f, "2026-03-10"),
        reading(4, 2, 40f, "2026-02-15"),
        reading(5, 2, 70f, "2026-03-15")
    )

    @Test
    fun differenceIsCalculatedFromFullMeterHistoryNotFromFilteredList() {
        val items = ReadingHistoryFilter.buildItems(sampleReadings(), sampleMeters())
        val filtered = ReadingHistoryFilter.filter(items, query = "2026-03-10")

        assertEquals(1, filtered.size)
        val item = filtered.first()
        assertEquals(1L, item.meter.id)
        assertEquals(200f, item.reading.value, 0.001f)
        // Previous reading in full history is 150, not initial 100 and not the previous filtered row.
        assertEquals(50f, item.difference, 0.001f)
        assertEquals(100f, item.cost, 0.001f)
    }

    @Test
    fun firstReadingUsesMeterInitialValue() {
        val items = ReadingHistoryFilter.buildItems(sampleReadings(), sampleMeters())

        val water = items.filter { it.meter.id == 1L }.sortedBy { it.reading.date }
        assertEquals(20f, water[0].difference, 0.001f)
        assertEquals(40f, water[0].cost, 0.001f)
        assertEquals(30f, water[1].difference, 0.001f)
    }

    @Test
    fun searchMatchesMeterNameTypeTagDateAndValue() {
        val items = ReadingHistoryFilter.buildItems(sampleReadings(), sampleMeters())

        assertEquals(3, ReadingHistoryFilter.filter(items, query = "кух").size)
        assertEquals(3, ReadingHistoryFilter.filter(items, query = "ВОДА").size)
        assertEquals(3, ReadingHistoryFilter.filter(items, query = "hot").size)
        assertEquals(1, ReadingHistoryFilter.filter(items, query = "2026-02-15").size)
        assertEquals(1, ReadingHistoryFilter.filter(items, query = "70").size)
        assertTrue(ReadingHistoryFilter.filter(items, query = "  ").size == 5)
        assertTrue(ReadingHistoryFilter.filter(items, query = "нет такого").isEmpty())
    }

    @Test
    fun filterByMeterAndType() {
        val items = ReadingHistoryFilter.buildItems(sampleReadings(), sampleMeters())

        val byMeter = ReadingHistoryFilter.filter(items, meterId = 2L)
        assertEquals(2, byMeter.size)
        assertTrue(byMeter.all { it.meter.id == 2L })

        val byType = ReadingHistoryFilter.filter(items, typeKey = " вода ")
        assertEquals(3, byType.size)
        assertTrue(byType.all { it.meter.id == 1L })
    }

    @Test
    fun filtersCombineTogether() {
        val items = ReadingHistoryFilter.buildItems(sampleReadings(), sampleMeters())
        val filtered = ReadingHistoryFilter.filter(
            items = items,
            query = "2026-03",
            meterId = 1L,
            typeKey = "вода"
        )
        assertEquals(1, filtered.size)
        assertEquals(50f, filtered.first().difference, 0.001f)

        val none = ReadingHistoryFilter.filter(
            items = items,
            query = "2026-01",
            typeKey = "свет"
        )
        assertTrue(none.isEmpty())
    }

    @Test
    fun periodFilterUsesFixedToday() {
        val meters = listOf(
            meter(1, "Вода", "Вода", initial = 0f, tariff = 1f),
            meter(2, "Свет", "Свет", initial = 0f, tariff = 1f),
            meter(3, "Газ", "Газ", initial = 0f, tariff = 1f),
            meter(4, "Старое", "Газ", initial = 0f, tariff = 1f)
        )
        val readings = listOf(
            reading(1, 1, 10f, "2026-03-02"),
            reading(2, 2, 10f, "2026-03-01"),
            reading(3, 3, 10f, "2026-01-01"),
            reading(4, 4, 10f, "2025-12-31")
        )
        val items = ReadingHistoryFilter.buildItems(readings, meters)
        val today = LocalDate.of(2026, 3, 31)

        val last30 = ReadingHistoryFilter.filter(items, period = HistoryPeriod.LAST_30_DAYS, today = today)
        assertEquals(listOf(1L), last30.map { it.reading.id })

        val last90 = ReadingHistoryFilter.filter(items, period = HistoryPeriod.LAST_90_DAYS, today = today)
        assertEquals(setOf(1L, 2L, 3L), last90.map { it.reading.id }.toSet())

        val thisYear = ReadingHistoryFilter.filter(items, period = HistoryPeriod.THIS_YEAR, today = today)
        assertEquals(setOf(1L, 2L, 3L), thisYear.map { it.reading.id }.toSet())

        val all = ReadingHistoryFilter.filter(items, period = HistoryPeriod.ALL, today = today)
        assertEquals(4, all.size)
    }

    @Test
    fun negativeDifferenceIsFlagged() {
        val meters = listOf(meter(1, "Вода", "Вода", initial = 100f, tariff = 2f))
        val readings = listOf(reading(1, 1, 90f, "2026-01-10"))
        val items = ReadingHistoryFilter.buildItems(readings, meters)

        assertEquals(1, items.size)
        assertTrue(items[0].isNegativeDifference)
        assertEquals(-10f, items[0].difference, 0.001f)
        assertEquals(-20f, items[0].cost, 0.001f)
    }

    @Test
    fun itemsAreSortedByDateDescending() {
        val items = ReadingHistoryFilter.buildItems(sampleReadings(), sampleMeters())
        val dates = items.map { it.reading.date }
        assertEquals(dates.sortedDescending(), dates)
        assertEquals("2026-03-15", dates.first())
        assertEquals("2026-01-10", dates.last())
    }

    @Test
    fun readingsOfUnknownMetersAreIgnored() {
        val meters = listOf(meter(1))
        val readings = listOf(
            reading(1, 1, 10f, "2026-01-10"),
            reading(2, 999, 50f, "2026-01-11")
        )
        val items = ReadingHistoryFilter.buildItems(readings, meters)
        assertEquals(1, items.size)
        assertEquals(1L, items[0].meter.id)
    }

    @Test
    fun emptyDataProducesEmptyList() {
        assertTrue(ReadingHistoryFilter.buildItems(emptyList(), sampleMeters()).isEmpty())
        assertTrue(ReadingHistoryFilter.buildItems(sampleReadings(), emptyList()).isEmpty())
    }

    @Test
    fun availableTypesAreNormalizedAndSeparateBlankType() {
        val meters = listOf(
            meter(1, "A", "Вода"),
            meter(2, "B", " вода "),
            meter(3, "C", "Свет"),
            meter(4, "D", "   ")
        )
        assertEquals(listOf("", "вода", "свет"), ReadingHistoryFilter.availableTypes(meters))

        val items = ReadingHistoryFilter.buildItems(
            listOf(
                reading(1, 1, 5f, "2026-01-01"),
                reading(2, 4, 5f, "2026-01-01")
            ),
            meters
        )
        val water = ReadingHistoryFilter.filter(items, typeKey = "вода")
        assertEquals(listOf(1L), water.map { it.meter.id })
        val blank = ReadingHistoryFilter.filter(items, typeKey = "")
        assertEquals(listOf(4L), blank.map { it.meter.id })
        assertFalse(water.any { it.meter.id == 4L })
    }
}
