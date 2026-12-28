package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthlyCostCalculatorTest {

    @Test
    fun controlExampleTotals780Rubles() {
        val meters = listOf(
            Meter(id = 1, name = "Электричество", type = "Свет", initialReading = 0f, tariff = 6.5f, objectId = 1),
            Meter(id = 2, name = "Вода", type = "Вода", initialReading = 0f, tariff = 45f, objectId = 1),
            Meter(id = 3, name = "Газ", type = "Газ", initialReading = 0f, tariff = 8f, objectId = 1),
            Meter(id = 4, name = "Отопление", type = "Отопление", initialReading = 0f, tariff = 50f, objectId = 1)
        )
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 50f, date = "2026-03-10"),
            Reading(id = 2, meterId = 2, value = 5f, date = "2026-03-10"),
            Reading(id = 3, meterId = 3, value = 10f, date = "2026-03-10"),
            Reading(id = 4, meterId = 4, value = 3f, date = "2026-03-10")
        )

        val result = MonthlyCostCalculator.calculate(meters, readings, "2026-03")

        assertEquals(325f, result.meters.first { it.meterId == 1L }.cost, 0.001f)
        assertEquals(225f, result.meters.first { it.meterId == 2L }.cost, 0.001f)
        assertEquals(80f, result.meters.first { it.meterId == 3L }.cost, 0.001f)
        assertEquals(150f, result.meters.first { it.meterId == 4L }.cost, 0.001f)
        assertEquals(780f, result.totalCost, 0.001f)
    }

    @Test
    fun differentResourceTypesAreNotSummedByConsumption() {
        val meters = listOf(
            Meter(id = 1, name = "Свет", type = "Свет", initialReading = 0f, tariff = 6.5f),
            Meter(id = 2, name = "Вода", type = "Вода", initialReading = 0f, tariff = 45f)
        )
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 50f, date = "2026-03-10"),
            Reading(id = 2, meterId = 2, value = 5f, date = "2026-03-10")
        )

        val result = MonthlyCostCalculator.calculate(meters, readings, "2026-03")
        val byType = result.consumptionByType()

        assertEquals(50f, byType["свет"]!!, 0.001f)
        assertEquals(5f, byType["вода"]!!, 0.001f)
        assertFalse(byType.values.any { it == 55f })
    }

    @Test
    fun eachObjectUsesOnlyItsOwnMeters() {
        val meters = listOf(
            Meter(id = 1, name = "Свет", type = "Свет", initialReading = 0f, tariff = 6.5f, objectId = 1),
            Meter(id = 2, name = "Свет дача", type = "Свет", initialReading = 0f, tariff = 6.5f, objectId = 2)
        )
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 50f, date = "2026-03-10"),
            Reading(id = 2, meterId = 2, value = 100f, date = "2026-03-10")
        )

        val flat = MonthlyCostCalculator.calculate(meters.filter { it.objectId == 1L }, readings, "2026-03")
        val dacha = MonthlyCostCalculator.calculate(meters.filter { it.objectId == 2L }, readings, "2026-03")

        assertEquals(325f, flat.totalCost, 0.001f)
        assertEquals(650f, dacha.totalCost, 0.001f)
    }

    @Test
    fun consumptionUsesPreviousReadingAndNegativeDifferenceIsFlagged() {
        val meter = Meter(id = 1, name = "Вода", type = "Вода", initialReading = 10f, tariff = 45f)
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 20f, date = "2026-02-10"),
            Reading(id = 2, meterId = 1, value = 15f, date = "2026-03-10")
        )

        val result = MonthlyCostCalculator.calculate(listOf(meter), readings, "2026-03")
        val item = result.meters.first()

        assertEquals(0f, item.cost, 0.001f)
        assertTrue(item.hasInvalidData)
        assertFalse(result.totalCost > 0f)
        assertTrue(result.hasData)
    }

    @Test
    fun meterWithoutReadingsInMonthIsEmpty() {
        val meter = Meter(id = 1, name = "Вода", type = "Вода", initialReading = 0f, tariff = 45f)
        val readings = listOf(Reading(id = 1, meterId = 1, value = 20f, date = "2026-02-10"))

        val result = MonthlyCostCalculator.calculate(listOf(meter), readings, "2026-03")

        assertFalse(result.hasData)
        assertEquals(0f, result.totalCost, 0.001f)
        assertFalse(result.meters.first().hasData)
    }
}
