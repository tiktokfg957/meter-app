package com.example.meterreader.utils

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.meterreader.workers.ReminderWorker
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object ReminderManager {
    private const val WORK_NAME = "reminder_work"

    // Имя периодической задачи из старой версии приложения (класс com.example.meterreader.ReminderWorker).
    private const val LEGACY_WORK_NAME = "reminder"

    const val PREFS_NAME = "settings"
    const val KEY_REMINDER_DAY = "reminder_day"
    const val KEY_REMINDER_ENABLED = "reminder_enabled"
    const val KEY_LAST_NOTIFIED_MONTH = "reminder_last_notified_month"

    const val LEGACY_PREFS_NAME = "reminder_prefs"

    /**
     * Переносит настройку из старого файла reminder_prefs в settings.
     * Возвращает true, если настройка была перенесена в этом вызове.
     */
    fun migrateLegacyPrefs(context: Context): Boolean {
        val settings = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (settings.contains(KEY_REMINDER_ENABLED) || settings.contains(KEY_REMINDER_DAY)) return false
        val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyDay = legacy.getInt(KEY_REMINDER_DAY, -1)
        if (legacyDay in 1..31) {
            settings.edit()
                .putInt(KEY_REMINDER_DAY, legacyDay)
                .putBoolean(KEY_REMINDER_ENABLED, true)
                .apply()
            return true
        }
        return false
    }

    /**
     * Безопасная совместимость с задачами WorkManager старой версии.
     * Старая задача "reminder" ссылалась на корневой класс ReminderWorker: отменяем её,
     * чтобы не оставался лишний 30-дневный цикл. Задача "reminder_work" использует
     * тот же класс workers.ReminderWorker, поэтому она продолжает работать с новой логикой;
     * при переносе старой настройки перепланируем её. Если напоминание выключено,
     * отменяем оставшуюся старую задачу "reminder_work".
     */
    fun migrateLegacyWork(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(LEGACY_WORK_NAME)
        val migrated = migrateLegacyPrefs(context)
        if (!isReminderEnabled(context)) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        if (migrated) {
            scheduleReminder(context)
        }
    }

    fun getReminderDay(context: Context): Int {
        migrateLegacyPrefs(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_REMINDER_DAY, 1).coerceIn(1, 31)
    }

    fun isReminderEnabled(context: Context): Boolean {
        migrateLegacyPrefs(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_REMINDER_ENABLED, false)
    }

    fun setReminder(context: Context, day: Int, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_REMINDER_DAY, day.coerceIn(1, 31))
            .putBoolean(KEY_REMINDER_ENABLED, enabled)
            .apply()
        if (enabled) {
            scheduleReminder(context)
        } else {
            cancelReminder(context)
        }
    }

    fun isNotifiedForMonth(context: Context, monthKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_NOTIFIED_MONTH, null) == monthKey
    }

    fun markNotifiedForMonth(context: Context, monthKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_NOTIFIED_MONTH, monthKey).apply()
    }

    fun scheduleReminder(context: Context) {
        if (!isReminderEnabled(context)) {
            cancelReminder(context)
            return
        }
        val day = getReminderDay(context)
        val now = LocalDateTime.now()
        val next = ReminderSchedule.nextReminderDateTime(now, day)
        val delayMillis = Duration.between(now, next).toMillis().coerceAtLeast(0L)

        val workRequest = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
    }

    fun cancelReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
