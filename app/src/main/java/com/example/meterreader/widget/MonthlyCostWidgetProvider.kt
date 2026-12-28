package com.example.meterreader.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.meterreader.DatabaseHelper
import com.example.meterreader.MainActivity
import com.example.meterreader.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MonthlyCostWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val appContext = context.applicationContext
            val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
            val currentObjectId = prefs.getLong("current_object_id", 1L)
            val dbHelper = DatabaseHelper(appContext)
            val meters = dbHelper.getAllMeters(currentObjectId)
            val readings = dbHelper.getAllReadings()
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.ROOT).format(Date())
            val monthCost = com.example.meterreader.utils.MonthlyCostCalculator.calculate(
                meters = meters,
                readings = readings,
                monthKey = currentMonth
            )

            val views = RemoteViews(appContext.packageName, R.layout.widget_monthly_cost)
            val amountText = if (meters.isEmpty() || !monthCost.hasData) {
                appContext.getString(R.string.no_data)
            } else {
                String.format(Locale.ROOT, "%.2f ₽", monthCost.totalCost)
            }
            views.setTextViewText(R.id.widget_amount, amountText)

            val intent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_monthly_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
