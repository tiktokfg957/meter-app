package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetGraphDataTest {

    @Test
    fun selectMeterReturnsFirstOrNull() {
        val meters = listOf(
            Meter(id = 1, name = "Вода", type = "Вода", objectId = 2),
            Meter(id = 2, name = "Свет", type = "Свет", objectId = 2)
        )
        assertEquals(1L, WidgetGraphData.selectMeter(meters)?.id)
        assertNull(WidgetGraphData.selectMeter(emptyList()))
    }

    @Test
    fun selectMeterWithReadingsPrefersLatestReadingAndIgnoresOtherObjects() {
        val meters = listOf(
            Meter(id = 1, name = "Вода", type = "Вода", objectId = 2),
            Meter(id = 2, name = "Свет", type = "Свет", objectId = 2)
        )
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 10f, date = "2026-03-10"),
            Reading(id = 2, meterId = 2, value = 20f, date = "2026-03-15"),
            Reading(id = 3, meterId = 99, value = 30f, date = "2026-04-01")
        )
        assertEquals(2L, WidgetGraphData.selectMeter(meters, readings)?.id)
        assertEquals(1L, WidgetGraphData.selectMeter(meters, listOf(Reading(id = 3, meterId = 99, value = 1f, date = "2026-04-01")))?.id)
        assertNull(WidgetGraphData.selectMeter(emptyList(), readings))
    }

    @Test
    fun lastValuesFiltersByMeterAndSortsByDate() {
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 30f, date = "2026-03-10"),
            Reading(id = 2, meterId = 2, value = 999f, date = "2026-03-11"),
            Reading(id = 3, meterId = 1, value = 10f, date = "2026-01-10"),
            Reading(id = 4, meterId = 1, value = 20f, date = "2026-02-10")
        )
        assertEquals(listOf(10f, 20f, 30f), WidgetGraphData.lastValues(readings, 1L))
    }

    @Test
    fun lastValuesKeepsOnlyLastPoints() {
        val readings = (1..15).map { i ->
            Reading(id = i.toLong(), meterId = 1, value = i.toFloat(), date = "2026-01-${i.toString().padStart(2, '0')}")
        }
        val values = WidgetGraphData.lastValues(readings, 1L, limit = 5)
        assertEquals(listOf(11f, 12f, 13f, 14f, 15f), values)
    }

    @Test
    fun lastValuesReturnsEmptyForUnknownMeterOrZeroLimit() {
        val readings = listOf(Reading(id = 1, meterId = 1, value = 5f, date = "2026-03-10"))
        assertTrue(WidgetGraphData.lastValues(readings, 99L).isEmpty())
        assertTrue(WidgetGraphData.lastValues(readings, 1L, limit = 0).isEmpty())
    }

    @Test
    fun normalizedHeightsHandlesEmptyAndConstantSeries() {
        assertTrue(WidgetGraphData.normalizedHeights(emptyList()).isEmpty())
        assertEquals(listOf(0.5f, 0.5f, 0.5f), WidgetGraphData.normalizedHeights(listOf(7f, 7f, 7f)))
    }

    @Test
    fun normalizedHeightsScalesBetweenMinFractionAndOne() {
        val heights = WidgetGraphData.normalizedHeights(listOf(1f, 5f, 9f), minFraction = 0.1f)
        assertEquals(3, heights.size)
        assertEquals(0.1f, heights[0], 0.0001f)
        assertEquals(0.55f, heights[1], 0.0001f)
        assertEquals(1f, heights[2], 0.0001f)
    }
}
