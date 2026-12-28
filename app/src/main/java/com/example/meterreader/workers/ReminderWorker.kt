package com.example.meterreader.workers

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.meterreader.DatabaseHelper
import com.example.meterreader.utils.NotificationHelper
import com.example.meterreader.utils.ReminderManager
import com.example.meterreader.utils.ReminderSchedule
import java.time.LocalDateTime

open class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val context = applicationContext
        if (!ReminderManager.isReminderEnabled(context)) return Result.success()

        val day = ReminderManager.getReminderDay(context)
        val now = LocalDateTime.now()
        if (!ReminderSchedule.isDue(now, day)) return Result.success()

        val monthKey = ReminderSchedule.monthKey(now.toLocalDate())
        if (ReminderManager.isNotifiedForMonth(context, monthKey)) return Result.success()

        val dbHelper = DatabaseHelper(context)
        val meters = dbHelper.getAllMeters()
        if (meters.isEmpty()) return Result.success()

        val readings = dbHelper.getAllReadings()
        val missing = ReminderSchedule.missingMetersForMonth(meters, readings, monthKey)

        // Показания за месяц уже внесены — напоминание не показываем и помечаем месяц обработанным.
        if (missing.isEmpty()) {
            ReminderManager.markNotifiedForMonth(context, monthKey)
            return Result.success()
        }

        NotificationHelper(context).showReminder(missing.map { it.name })
        ReminderManager.markNotifiedForMonth(context, monthKey)
        return Result.success()
    }
}
