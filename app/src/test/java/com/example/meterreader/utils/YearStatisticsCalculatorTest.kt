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

    private fun typeStat(stat: YearStatisticsCalculator.YearStat, type: String) =
        stat.types.first { it.resourceTypeKey == type.trim().lowercase() }

    @Test
    fun negativeDifferenceIsExcludedAndFlagged() {
        val readings = listOf(
            reading(1, value = 100.0, date = "2026-01-10"),
            reading(2, value = 90.0, date = "2026-02-10")
        )
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), readings)
        val water = typeStat(stat, "Вода")
        val january = water.months[0]
        val february = water.months[1]
        assertEquals(100.0, january.consumption, 0.001)
        assertEquals(0.0, february.consumption, 0.001)
        assertTrue(february.hasInvalidData)
        assertFalse(january.hasInvalidData)
        assertEquals(100.0, water.totalConsumption, 0.001)
    }

    @Test
    fun consumptionUsesPreviousReadingAcrossYearBoundary() {
        val readings = listOf(
            reading(1, value = 50.0, date = "2025-12-15"),
            reading(2, value = 80.0, date = "2026-01-15")
        )
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), readings)
        val january = typeStat(stat, "Вода").months[0]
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
        val water = typeStat(stat, "Вода")
        val february = water.months[1]
        assertEquals(30.0, february.consumption, 0.001)
        assertEquals(200.0, february.changeVsPrevMonthPercent!!, 0.001)
        assertEquals(200.0, february.changeVsSameMonthLastYearPercent!!, 0.001)
        assertEquals(300.0, water.changeVsPrevYearPercent!!, 0.001)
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
        val water = typeStat(stat, "Вода")
        assertEquals(50.0, water.totalConsumption, 0.001)
        assertEquals(-50.0, water.changeVsPrevYearPercent!!, 0.001)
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
        assertEquals(35.0, typeStat(all, "Вода").totalConsumption, 0.001)
        assertEquals(10.0, typeStat(first, "Вода").totalConsumption, 0.001)
        assertTrue(typeStat(first, "Вода").meterMonths.all { it.objectId == 10L })
    }

    @Test
    fun emptyDataProducesEmptyYear() {
        val stat = YearStatisticsCalculator.calculate(2026, listOf(meter()), emptyList())
        assertFalse(stat.hasData)
        val water = typeStat(stat, "Вода")
        assertFalse(water.hasData)
        assertEquals(0.0, water.totalConsumption, 0.001)
        assertEquals(0.0, water.totalCost, 0.001)
        assertTrue(water.months.all { !it.hasData })
        assertNull(water.changeVsPrevYearPercent)
    }

    @Test
    fun differentResourceTypesAreNeverSummedTogether() {
        val meters = listOf(
            meter(id = 1L, name = "Холодная вода", type = "Вода"),
            meter(id = 2L, name = "Электричество", type = "Свет", tariff = 5.0)
        )
        val readings = listOf(
            reading(1, meterId = 1L, value = 10.0, date = "2026-03-01"),
            reading(2, meterId = 2L, value = 120.0, date = "2026-03-01")
        )
        val stat = YearStatisticsCalculator.calculate(2026, meters, readings)

        assertEquals(2, stat.types.size)
        val water = typeStat(stat, "Вода")
        val light = typeStat(stat, "Свет")
        assertEquals(10.0, water.totalConsumption, 0.001)
        assertEquals(400.0, water.totalCost, 0.001)
        assertEquals(120.0, light.totalConsumption, 0.001)
        assertEquals(600.0, light.totalCost, 0.001)
        // Each type owns its own month list; there is no combined total field.
        assertEquals(10.0, water.months[2].consumption, 0.001)
        assertEquals(120.0, light.months[2].consumption, 0.001)
    }

    @Test
    fun comparisonsAreCalculatedSeparatelyForEachResourceType() {
        val meters = listOf(
            meter(id = 1L, name = "Вода", type = "Вода"),
            meter(id = 2L, name = "Свет", type = "Свет")
        )
        val readings = listOf(
            reading(1, meterId = 1L, value = 10.0, date = "2026-01-10"),
            reading(2, meterId = 1L, value = 40.0, date = "2026-02-10"),
            reading(3, meterId = 2L, value = 100.0, date = "2026-01-10"),
            reading(4, meterId = 2L, value = 300.0, date = "2026-02-10")
        )
        val stat = YearStatisticsCalculator.calculate(2026, meters, readings)
        val water = typeStat(stat, "Вода")
        val light = typeStat(stat, "Свет")

        assertEquals(200.0, water.months[1].changeVsPrevMonthPercent!!, 0.001)
        assertEquals(100.0, light.months[1].changeVsPrevMonthPercent!!, 0.001)
        assertEquals(40.0, water.totalConsumption, 0.001)
        assertEquals(300.0, light.totalConsumption, 0.001)
    }

    @Test
    fun sameTypeMetersAreSummedWithinTheirTypeOnly() {
        val meters = listOf(
            meter(id = 1L, name = "Вода 1", type = "Вода"),
            meter(id = 2L, name = "Вода 2", type = "Вода", tariff = 30.0),
            meter(id = 3L, name = "Газ", type = "Газ", tariff = 7.0)
        )
        val readings = listOf(
            reading(1, meterId = 1L, value = 10.0, date = "2026-03-01"),
            reading(2, meterId = 2L, value = 5.0, date = "2026-03-01"),
            reading(3, meterId = 3L, value = 100.0, date = "2026-03-01")
        )
        val stat = YearStatisticsCalculator.calculate(2026, meters, readings)

        assertEquals(2, stat.types.size)
        val water = typeStat(stat, "Вода")
        val gas = typeStat(stat, "Газ")
        assertEquals(15.0, water.totalConsumption, 0.001)
        assertEquals(10.0 * 40.0 + 5.0 * 30.0, water.totalCost, 0.001)
        assertEquals(100.0, gas.totalConsumption, 0.001)
        assertEquals(700.0, gas.totalCost, 0.001)
    }

    @Test
    fun unknownOrBlankTypeIsKeptSeparateWithoutInventedUnit() {
        val meters = listOf(
            meter(id = 1L, name = "Вода", type = "Вода"),
            meter(id = 2L, name = "Неизвестный счётчик", type = "  ")
        )
        val readings = listOf(
            reading(1, meterId = 1L, value = 12.0, date = "2026-04-01"),
            reading(2, meterId = 2L, value = 7.0, date = "2026-04-01")
        )
        val stat = YearStatisticsCalculator.calculate(2026, meters, readings)

        assertEquals(2, stat.types.size)
        assertEquals(12.0, typeStat(stat, "Вода").totalConsumption, 0.001)
        val unknown = stat.types.first { it.resourceTypeKey.isEmpty() }
        assertEquals("", unknown.resourceType)
        assertEquals(7.0, unknown.totalConsumption, 0.001)
    }
}
