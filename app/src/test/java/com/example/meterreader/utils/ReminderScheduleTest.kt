package com.example.meterreader.utils

import com.example.meterreader.Meter
import com.example.meterreader.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderScheduleTest {

    @Test
    fun reminderDateClampsToLastDayOfShortMonth() {
        assertEquals(LocalDate.of(2026, 2, 28), ReminderSchedule.reminderDate(2026, 2, 31))
        assertEquals(LocalDate.of(2026, 2, 28), ReminderSchedule.reminderDate(2026, 2, 30))
        assertEquals(LocalDate.of(2028, 2, 29), ReminderSchedule.reminderDate(2028, 2, 31))
        assertEquals(LocalDate.of(2026, 4, 30), ReminderSchedule.reminderDate(2026, 4, 31))
        assertEquals(LocalDate.of(2026, 1, 31), ReminderSchedule.reminderDate(2026, 1, 31))
        assertEquals(LocalDate.of(2026, 3, 15), ReminderSchedule.reminderDate(2026, 3, 15))
    }

    @Test
    fun nextReminderUsesCurrentMonthWhenTimeIsAhead() {
        val now = LocalDateTime.of(2026, 3, 10, 9, 0)
        val next = ReminderSchedule.nextReminderDateTime(now, 10)
        assertEquals(LocalDateTime.of(2026, 3, 10, 10, 0), next)
    }

    @Test
    fun nextReminderRollsToNextMonthWhenTimeHasPassed() {
        val now = LocalDateTime.of(2026, 3, 10, 10, 0)
        val next = ReminderSchedule.nextReminderDateTime(now, 10)
        assertEquals(LocalDateTime.of(2026, 4, 10, 10, 0), next)

        val later = LocalDateTime.of(2026, 3, 10, 10, 1)
        assertEquals(LocalDateTime.of(2026, 4, 10, 10, 0), ReminderSchedule.nextReminderDateTime(later, 10))
    }

    @Test
    fun nextReminderForDay31UsesFebruaryEndAndRollsOverYear() {
        val now = LocalDateTime.of(2026, 2, 28, 11, 0)
        assertEquals(LocalDateTime.of(2026, 3, 31, 10, 0), ReminderSchedule.nextReminderDateTime(now, 31))

        val beforeFebEnd = LocalDateTime.of(2026, 2, 27, 12, 0)
        assertEquals(LocalDateTime.of(2026, 2, 28, 10, 0), ReminderSchedule.nextReminderDateTime(beforeFebEnd, 31))

        val leap = LocalDateTime.of(2028, 2, 28, 12, 0)
        assertEquals(LocalDateTime.of(2028, 2, 29, 10, 0), ReminderSchedule.nextReminderDateTime(leap, 31))

        val december = LocalDateTime.of(2026, 12, 31, 12, 0)
        assertEquals(LocalDateTime.of(2027, 1, 31, 10, 0), ReminderSchedule.nextReminderDateTime(december, 31))
    }

    @Test
    fun isDueIsFalseBeforeReminderDateAndTrueFromReminderDate() {
        val day = 10
        assertFalse(ReminderSchedule.isDue(LocalDateTime.of(2026, 3, 9, 23, 59), day))
        assertTrue(ReminderSchedule.isDue(LocalDateTime.of(2026, 3, 10, 0, 0), day))
        assertTrue(ReminderSchedule.isDue(LocalDateTime.of(2026, 3, 20, 12, 0), day))
    }

    @Test
    fun isDueForDay31InFebruaryTriggersOnLastDay() {
        assertFalse(ReminderSchedule.isDue(LocalDateTime.of(2026, 2, 27, 12, 0), 31))
        assertTrue(ReminderSchedule.isDue(LocalDateTime.of(2026, 2, 28, 9, 0), 31))
        assertFalse(ReminderSchedule.isDue(LocalDateTime.of(2028, 2, 28, 23, 0), 31))
        assertTrue(ReminderSchedule.isDue(LocalDateTime.of(2028, 2, 29, 0, 1), 31))
    }

    @Test
    fun monthKeyHasYearAndTwoDigitMonth() {
        assertEquals("2026-03", ReminderSchedule.monthKey(LocalDate.of(2026, 3, 15)))
        assertEquals("2026-12", ReminderSchedule.monthKey(LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun missingMetersForMonthChecksReadingsOfCurrentMonthOnly() {
        val meters = listOf(
            Meter(id = 1, name = "Вода", type = "Вода", objectId = 1),
            Meter(id = 2, name = "Свет", type = "Свет", objectId = 1),
            Meter(id = 3, name = "Газ", type = "Газ", objectId = 1)
        )
        val readings = listOf(
            Reading(id = 1, meterId = 1, value = 10f, date = "2026-03-05"),
            Reading(id = 2, meterId = 2, value = 20f, date = "2026-02-28"),
            Reading(id = 3, meterId = 3, value = 30f, date = "2026-03-01")
        )

        val missing = ReminderSchedule.missingMetersForMonth(meters, readings, "2026-03")
        assertEquals(listOf(2L), missing.map { it.id })
    }

    @Test
    fun missingMetersForMonthReturnsEmptyWhenAllReadingsEnteredOrNoMeters() {
        val meters = listOf(Meter(id = 1, name = "Вода", type = "Вода", objectId = 1))
        val readings = listOf(Reading(id = 1, meterId = 1, value = 10f, date = "2026-03-05"))

        assertTrue(ReminderSchedule.missingMetersForMonth(meters, readings, "2026-03").isEmpty())
        assertTrue(ReminderSchedule.missingMetersForMonth(emptyList(), readings, "2026-03").isEmpty())
        assertEquals(
            listOf(1L),
            ReminderSchedule.missingMetersForMonth(meters, emptyList(), "2026-03").map { it.id }
        )
    }
}
