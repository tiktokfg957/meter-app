package com.example.meterreader

import android.content.Context
import androidx.work.WorkerParameters

/**
 * Совместимость со старой версией приложения: старая задача WorkManager с именем
 * "reminder" могла быть поставлена с этим классом. Класс остаётся тонкой обёрткой
 * и выполняет новую логику напоминаний. При запуске приложения старая задача
 * отменяется в ReminderManager.migrateLegacyWork и заменяется на "reminder_work".
 */
class ReminderWorker(context: Context, params: WorkerParameters) :
    com.example.meterreader.workers.ReminderWorker(context, params)
