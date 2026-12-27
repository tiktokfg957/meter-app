package com.example.meterreader.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YearStatisticsCalculatorTest {

    private fun meter(
        id: Long = 1L,
        name: String = "Вода",
        type: String = "Вода",
        objectId: Long = 10L,
        objectName: String = "Квартира",
        initial: Double = 0.0,
        tariff: Double = 40.0
    ) = YearStatisticsCalculator.MeterInfo(id, name, type, objectId, objectName, initial, tariff)

    private fun reading(id: Long, meterId: Long = 1L, value: Double, date: String) =
        YearStatisticsCalculator.ReadingInfo(id, meterId, value, date)

    @Test
    fun negativeDifferenceIsExcludedAndFlagged() {
        val readings = listOf(
            reading(1, value = 100.0, date = "2026-01-10"),
            reading(2, value = 90.0, date = "2026-02-10")
        )
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), readings)
        val january = stat.months[0]
        val february = stat.months[1]
        assertEquals(100.0, january.consumption, 0.001)
        assertEquals(0.0, february.consumption, 0.001)
        assertTrue(february.hasInvalidData)
        assertFalse(january.hasInvalidData)
        assertEquals(100.0, stat.totalConsumption, 0.001)
    }

    @Test
    fun consumptionUsesPreviousReadingAcrossYearBoundary() {
        val readings = listOf(
            reading(1, value = 50.0, date = "2025-12-15"),
            reading(2, value = 80.0, date = "2026-01-15")
        )
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), readings)
        val january = stat.months[0]
        assertEquals(30.0, january.consumption, 0.001)
        assertEquals(30.0 * 40.0, january.cost, 0.001)
        // January is compared with December of the previous year.
        assertEquals(-40.0, january.changeVsPrevMonthPercent!!, 0.001)
        assertNull(january.changeVsSameMonthLastYearPercent)
    }

    @Test
    fun comparesWithPreviousMonthAndSameMonthLastYear() {
        val readings = listOf(
            reading(1, value = 0.0, date = "2025-01-01"),
            reading(2, value = 10.0, date = "2025-02-01"),
            reading(3, value = 20.0, date = "2026-01-01"),
            reading(4, value = 50.0, date = "2026-02-01")
        )
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), readings)
        val february = stat.months[1]
        assertEquals(30.0, february.consumption, 0.001)
        assertEquals(200.0, february.changeVsPrevMonthPercent!!, 0.001)
        assertEquals(200.0, february.changeVsSameMonthLastYearPercent!!, 0.001)
        assertEquals(300.0, stat.changeVsPrevYearPercent!!, 0.001)
    }

    @Test
    fun yearComparisonUsesPreviousYearTotal() {
        val readings = listOf(
            reading(1, value = 0.0, date = "2025-01-01"),
            reading(2, value = 100.0, date = "2025-06-01"),
            reading(3, value = 100.0, date = "2026-01-01"),
            reading(4, value = 150.0, date = "2026-06-01")
        )
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), readings)
        assertEquals(50.0, stat.totalConsumption, 0.001)
        assertEquals(-50.0, stat.changeVsPrevYearPercent!!, 0.001)
    }

    @Test
    fun filtersByObject() {
        val meters = listOf(meter(id = 1L, objectId = 10L), meter(id = 2L, objectId = 20L, objectName = "Дача"))
        val readings = listOf(
            reading(1, meterId = 1L, value = 10.0, date = "2026-03-01"),
            reading(2, meterId = 2L, value = 25.0, date = "2026-03-01")
        )
        val all = YearStatisticsCalculator.calculate(2026, meters, readings)
        val first = YearStatisticsCalculator.calculate(2026, meters, readings, objectId = 10L)
        assertEquals(35.0, all.totalConsumption, 0.001)
        assertEquals(10.0, first.totalConsumption, 0.001)
        assertTrue(first.meterMonths.all { it.objectId == 10L })
    }

    @Test
    fun emptyDataProducesEmptyYear() {
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), emptyList())
        assertFalse(stat.hasData)
        assertEquals(0.0, stat.totalConsumption, 0.001)
        assertEquals(0.0, stat.totalCost, 0.001)
        assertNull(stat.changeVsPrevYearPercent)
        assertTrue(stat.months.all { !it.hasData })
    }
}
