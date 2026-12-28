package com.example.meterreader.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.meterreader.DatabaseHelper
import com.example.meterreader.MainActivity
import com.example.meterreader.R
import com.example.meterreader.utils.ReminderManager
import com.example.meterreader.utils.WidgetGraphData

class GraphWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val appContext = context.applicationContext
            val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
            val currentObjectId = prefs.getLong("current_object_id", 1L)
            val dbHelper = DatabaseHelper(appContext)

            val meters = dbHelper.getAllMeters(currentObjectId)
            val allReadings = dbHelper.getAllReadings()
            val meter = WidgetGraphData.selectMeter(meters, allReadings)
            val values = if (meter != null) {
                WidgetGraphData.lastValues(allReadings, meter.id)
            } else {
                emptyList()
            }

            val views = RemoteViews(appContext.packageName, R.layout.widget_graph)

            val title = if (meter != null) {
                val type = meter.type.trim()
                if (type.isEmpty()) meter.name else "${meter.name} · $type"
            } else {
                appContext.getString(R.string.no_data)
            }
            views.setTextViewText(R.id.widget_graph_title, title)

            val density = appContext.resources.displayMetrics.density
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val chartHeightPx = (60f * density).toInt()
            val chartWidthPx = ((minWidthDp - 40).coerceAtLeast(120) * density).toInt()
            val chart = WidgetGraphRenderer.render(
                values = values,
                widthPx = chartWidthPx,
                heightPx = chartHeightPx,
                lineColor = ContextCompat.getColor(appContext, R.color.widget_accent),
                gridColor = ContextCompat.getColor(appContext, R.color.widget_text_secondary),
                strokeWidthPx = 2.5f * density,
                density = density
            )

            if (chart != null) {
                views.setImageViewBitmap(R.id.widget_graph_image, chart)
                views.setViewVisibility(R.id.widget_graph_image, View.VISIBLE)
                views.setViewVisibility(R.id.widget_graph_empty, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_graph_image, View.GONE)
                views.setViewVisibility(R.id.widget_graph_empty, View.VISIBLE)
            }

            val reminderText = if (ReminderManager.isReminderEnabled(appContext)) {
                appContext.getString(R.string.widget_reminder_text, ReminderManager.getReminderDay(appContext))
            } else {
                appContext.getString(R.string.widget_reminder_disabled)
            }
            views.setTextViewText(R.id.widget_reminder, reminderText)

            val intent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_graph_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
