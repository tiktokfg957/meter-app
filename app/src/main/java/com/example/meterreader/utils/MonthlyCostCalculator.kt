package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading

/**
 * Расчёт справочной стоимости за месяц по текущему тарифу.
 * Ресурсы разных типов не складываются по физическим единицам:
 * потребление считается отдельно по каждому счётчику.
 * Отрицательная разница исключается из расчёта и помечается как требующая проверки.
 */
object MonthlyCostCalculator {

    data class MeterMonthCost(
        val meterId: Long,
        val meterName: String,
        val type: String,
        val consumption: Float,
        val cost: Float,
        val hasData: Boolean,
        val hasInvalidData: Boolean
    )

    data class MonthCost(
        val totalCost: Float,
        val meters: List<MeterMonthCost>,
        val hasData: Boolean,
        val hasInvalidData: Boolean
    ) {
        /** Потребление по типам ресурсов. Значения разных типов не суммируются. */
        fun consumptionByType(): Map<String, Float> {
            val result = mutableMapOf<String, Float>()
            for (item in meters) {
                if (item.hasData && item.consumption > 0f) {
                    val key = item.type.trim().lowercase()
                    result[key] = (result[key] ?: 0f) + item.consumption
                }
            }
            return result
        }
    }

    fun calculateForMeter(meter: Meter, readings: List<Reading>, monthKey: String): MeterMonthCost {
        val meterReadings = readings
            .filter { it.meterId == meter.id }
            .sortedWith(compareBy<Reading> { it.date }.thenBy { it.id })
        val monthReadings = meterReadings.filter { it.date.startsWith(monthKey) }
        if (monthReadings.isEmpty()) {
            return MeterMonthCost(
                meterId = meter.id,
                meterName = meter.name,
                type = meter.type,
                consumption = 0f,
                cost = 0f,
                hasData = false,
                hasInvalidData = false
            )
        }
        val lastOfMonth = monthReadings.last()
        val previous = meterReadings.lastOrNull { it.date < monthKey }
        val previousValue = previous?.value ?: meter.initialReading
        val diff = lastOfMonth.value - previousValue
        if (diff > 0f) {
            return MeterMonthCost(
                meterId = meter.id,
                meterName = meter.name,
                type = meter.type,
                consumption = diff,
                cost = diff * meter.tariff,
                hasData = true,
                hasInvalidData = false
            )
        }
        return MeterMonthCost(
            meterId = meter.id,
            meterName = meter.name,
            type = meter.type,
            consumption = 0f,
            cost = 0f,
            hasData = true,
            hasInvalidData = diff < 0f
        )
    }

    fun calculate(meters: List<Meter>, readings: List<Reading>, monthKey: String): MonthCost {
        val items = meters.map { calculateForMeter(it, readings, monthKey) }
        val totalCost = items.sumOf { it.cost.toDouble() }.toFloat()
        return MonthCost(
            totalCost = totalCost,
            meters = items,
            hasData = items.any { it.hasData },
            hasInvalidData = items.any { it.hasInvalidData }
        )
    }
}
