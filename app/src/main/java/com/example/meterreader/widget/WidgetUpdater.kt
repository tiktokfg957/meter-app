package com.example.meterreader.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/**
 * Обновляет все экземпляры виджетов после изменения данных или выбора объекта.
 */
object WidgetUpdater {
    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)

        val graphIds = manager.getAppWidgetIds(
            ComponentName(appContext, GraphWidgetProvider::class.java)
        )
        for (id in graphIds) {
            GraphWidgetProvider.updateAppWidget(appContext, manager, id)
        }

        val costIds = manager.getAppWidgetIds(
            ComponentName(appContext, MonthlyCostWidgetProvider::class.java)
        )
        for (id in costIds) {
            MonthlyCostWidgetProvider.updateAppWidget(appContext, manager, id)
        }
    }
}
