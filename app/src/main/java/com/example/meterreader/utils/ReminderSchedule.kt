package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale

object ReminderSchedule {
    const val REMINDER_HOUR = 10
    const val REMINDER_MINUTE = 0

    /**
     * Дата напоминания в заданном месяце. Если в месяце меньше дней, берётся последний день.
     */
    fun reminderDate(year: Int, month: Int, day: Int): LocalDate {
        val safeDay = day.coerceIn(1, YearMonth.of(year, month).lengthOfMonth())
        return LocalDate.of(year, month, safeDay)
    }

    fun reminderTimeInMonth(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = REMINDER_HOUR,
        minute: Int = REMINDER_MINUTE
    ): LocalDateTime = reminderDate(year, month, day).atTime(hour, minute)

    /**
     * Ближайшее напоминание строго после [now].
     */
    fun nextReminderDateTime(
        now: LocalDateTime,
        day: Int,
        hour: Int = REMINDER_HOUR,
        minute: Int = REMINDER_MINUTE
    ): LocalDateTime {
        val thisMonth = reminderTimeInMonth(now.year, now.monthValue, day, hour, minute)
        if (thisMonth.isAfter(now)) return thisMonth
        val nextMonth = YearMonth.from(now).plusMonths(1)
        return reminderTimeInMonth(nextMonth.year, nextMonth.monthValue, day, hour, minute)
    }

    /**
     * Напоминание за текущий месяц уже наступило.
     */
    fun isDue(now: LocalDateTime, day: Int): Boolean {
        val dueDate = reminderDate(now.year, now.monthValue, day)
        return !now.toLocalDate().isBefore(dueDate)
    }

    fun monthKey(date: LocalDate): String =
        String.format(Locale.ROOT, "%04d-%02d", date.year, date.monthValue)

    /**
     * Счётчики без показаний за месяц [monthKey] (формат yyyy-MM).
     */
    fun missingMetersForMonth(meters: List<Meter>, readings: List<Reading>, monthKey: String): List<Meter> {
        if (meters.isEmpty()) return emptyList()
        val metersWithReadings = readings.asSequence()
            .filter { it.date.startsWith(monthKey) }
            .map { it.meterId }
            .toSet()
        return meters.filter { it.id !in metersWithReadings }
    }
}
