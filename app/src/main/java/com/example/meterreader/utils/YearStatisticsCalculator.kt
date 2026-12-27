package com.example.meterreader.utils

import java.util.Locale

object YearStatisticsCalculator {

    data class MeterInfo(
        val id: Long,
        val name: String,
        val type: String,
        val objectId: Long,
        val objectName: String,
        val initialReading: Double,
        val tariff: Double
    )

    data class ReadingInfo(
        val id: Long,
        val meterId: Long,
        val value: Double,
        val date: String
    )

    data class MeterMonthStat(
        val meterId: Long,
        val meterName: String,
        val type: String,
        val objectId: Long,
        val objectName: String,
        val month: Int,
        val consumption: Double,
        val cost: Double,
        val hasReadings: Boolean,
        val hasInvalidData: Boolean,
        val hasValidConsumption: Boolean
    )

    data class MonthStat(
        val month: Int,
        val consumption: Double,
        val cost: Double,
        val hasData: Boolean,
        val hasInvalidData: Boolean,
        val changeVsPrevMonthPercent: Double?,
        val changeVsSameMonthLastYearPercent: Double?
    )

    /**
     * Statistics for one resource type. Consumption is never mixed with
     * other resource types, because the app does not store units reliably.
     */
    data class ResourceTypeStat(
        val resourceTypeKey: String,
        val resourceType: String,
        val totalConsumption: Double,
        val totalCost: Double,
        val hasData: Boolean,
        val hasInvalidData: Boolean,
        val changeVsPrevYearPercent: Double?,
        val months: List<MonthStat>,
        val meterMonths: List<MeterMonthStat>
    )

    /**
     * Year statistics split by resource type. There is no combined total
     * across different resource types on purpose.
     */
    data class YearStat(
        val year: Int,
        val types: List<ResourceTypeStat>,
        val hasData: Boolean,
        val hasInvalidData: Boolean
    )

    fun calculate(
        year: Int,
        meters: List<MeterInfo>,
        readings: List<ReadingInfo>,
        objectId: Long? = null
    ): YearStat {
        val filteredMeters = if (objectId == null) meters else meters.filter { it.objectId == objectId }
        val readingsByMeter = readings
            .filter { reading -> filteredMeters.any { it.id == reading.meterId } }
            .groupBy { it.meterId }

        val groups = filteredMeters.groupBy { typeKey(it.type) }
        val types = groups.map { (key, groupMeters) ->
            val displayName = groupMeters.firstOrNull { it.type.isNotBlank() }?.type?.trim() ?: ""
            calculateType(year, key, displayName, groupMeters, readingsByMeter)
        }.sortedWith(compareBy<ResourceTypeStat> { it.resourceType.lowercase(Locale.getDefault()) }.thenBy { it.resourceTypeKey })

        return YearStat(
            year = year,
            types = types,
            hasData = types.any { it.hasData },
            hasInvalidData = types.any { it.hasInvalidData }
        )
    }

    private fun calculateType(
        year: Int,
        typeKey: String,
        displayName: String,
        typeMeters: List<MeterInfo>,
        readingsByMeter: Map<Long, List<ReadingInfo>>
    ): ResourceTypeStat {
        val meterMonthAcc = mutableMapOf<Pair<Long, Int>, Accumulator>()

        for (meter in typeMeters) {
            val meterReadings = readingsByMeter[meter.id].orEmpty()
                .sortedWith(compareBy<ReadingInfo> { it.date }.thenBy { it.id })
            var previousValue = meter.initialReading
            val safeTariff = if (meter.tariff > 0.0) meter.tariff else 0.0

            for (reading in meterReadings) {
                val parsed = parseYearMonth(reading.date)
                val diff = reading.value - previousValue
                if (year == parsed.year || year - 1 == parsed.year) {
                    val key = meter.id to monthKey(parsed.year, parsed.month)
                    val acc = meterMonthAcc.getOrPut(key) { Accumulator() }
                    acc.hasReadings = true
                    if (diff < 0.0) {
                        acc.hasInvalidData = true
                    } else {
                        acc.consumption += diff
                        acc.cost += diff * safeTariff
                        acc.hasValidConsumption = true
                    }
                }
                previousValue = reading.value
            }
        }

        val currentMonthTotals = Array(12) { MonthAccumulator() }
        val previousMonthTotals = Array(12) { MonthAccumulator() }

        for (meter in typeMeters) {
            for (month in 1..12) {
                val current = meterMonthAcc[meter.id to monthKey(year, month)]
                if (current != null) currentMonthTotals[month - 1].add(current)
                val prev = meterMonthAcc[meter.id to monthKey(year - 1, month)]
                if (prev != null) previousMonthTotals[month - 1].add(prev)
            }
        }

        val months = (1..12).map { month ->
            val acc = currentMonthTotals[month - 1]
            val prevMonthAcc = if (month == 1) {
                previousMonthTotals[11]
            } else {
                currentMonthTotals[month - 2]
            }
            val sameMonthPrevYearAcc = previousMonthTotals[month - 1]
            MonthStat(
                month = month,
                consumption = acc.consumption,
                cost = acc.cost,
                hasData = acc.hasReadings,
                hasInvalidData = acc.hasInvalidData,
                changeVsPrevMonthPercent = percentChange(acc, prevMonthAcc),
                changeVsSameMonthLastYearPercent = percentChange(acc, sameMonthPrevYearAcc)
            )
        }

        val totalConsumption = months.sumOf { it.consumption }
        val totalCost = months.sumOf { it.cost }
        val hasData = months.any { it.hasData }
        val hasInvalidData = months.any { it.hasInvalidData }
        val prevYearConsumption = previousMonthTotals.sumOf { it.consumption }
        val changeVsPrevYear = if (hasData && prevYearConsumption > 0.0) {
            (totalConsumption - prevYearConsumption) / prevYearConsumption * 100.0
        } else {
            null
        }

        val meterMonths = mutableListOf<MeterMonthStat>()
        for (meter in typeMeters) {
            for (month in 1..12) {
                val acc = meterMonthAcc[meter.id to monthKey(year, month)] ?: Accumulator()
                meterMonths.add(
                    MeterMonthStat(
                        meterId = meter.id,
                        meterName = meter.name,
                        type = displayName,
                        objectId = meter.objectId,
                        objectName = meter.objectName,
                        month = month,
                        consumption = acc.consumption,
                        cost = acc.cost,
                        hasReadings = acc.hasReadings,
                        hasInvalidData = acc.hasInvalidData,
                        hasValidConsumption = acc.hasValidConsumption
                    )
                )
            }
        }

        return ResourceTypeStat(
            resourceTypeKey = typeKey,
            resourceType = displayName,
            totalConsumption = totalConsumption,
            totalCost = totalCost,
            hasData = hasData,
            hasInvalidData = hasInvalidData,
            changeVsPrevYearPercent = changeVsPrevYear,
            months = months,
            meterMonths = meterMonths
        )
    }

    private fun typeKey(type: String): String = type.trim().lowercase(Locale.ROOT)

    private fun percentChange(current: MonthAccumulator, previous: MonthAccumulator): Double? {
        if (!current.hasReadings) return null
        if (previous.consumption <= 0.0) return null
        return (current.consumption - previous.consumption) / previous.consumption * 100.0
    }

    private fun monthKey(year: Int, month: Int): Int = year * 100 + month

    private fun parseYearMonth(date: String): ParsedYearMonth {
        val parts = date.split("-")
        val parsedYear = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val parsedMonth = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val safeMonth = if (parsedMonth in 1..12) parsedMonth else 1
        return ParsedYearMonth(parsedYear, safeMonth)
    }

    private data class ParsedYearMonth(val year: Int, val month: Int)

    private class Accumulator {
        var consumption: Double = 0.0
        var cost: Double = 0.0
        var hasReadings: Boolean = false
        var hasInvalidData: Boolean = false
        var hasValidConsumption: Boolean = false
    }

    private class MonthAccumulator {
        var consumption: Double = 0.0
        var cost: Double = 0.0
        var hasReadings: Boolean = false
        var hasInvalidData: Boolean = false

        fun add(acc: Accumulator) {
            consumption += acc.consumption
            cost += acc.cost
            hasReadings = hasReadings || acc.hasReadings
            hasInvalidData = hasInvalidData || acc.hasInvalidData
        }
    }
}
