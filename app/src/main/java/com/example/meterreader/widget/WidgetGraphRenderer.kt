package com.example.meterreader.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.meterreader.utils.WidgetGraphData

/**
 * Рисует мини-график последних показаний в Bitmap для RemoteViews.
 */
object WidgetGraphRenderer {

    fun render(
        values: List<Float>,
        widthPx: Int,
        heightPx: Int,
        lineColor: Int,
        gridColor: Int,
        strokeWidthPx: Float,
        density: Float
    ): Bitmap? {
        if (values.isEmpty() || widthPx <= 0 || heightPx <= 0) return null

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val padding = 8f * density
        val usableWidth = widthPx - padding * 2f
        val usableHeight = heightPx - padding * 2f
        if (usableWidth <= 0f || usableHeight <= 0f) return bitmap

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridColor
            strokeWidth = 1f * density
            alpha = 70
            style = Paint.Style.STROKE
        }
        val baselineY = heightPx - padding
        for (i in 1..3) {
            val y = baselineY - usableHeight * i / 4f
            canvas.drawLine(padding, y, widthPx - padding, y, gridPaint)
        }
        canvas.drawLine(padding, baselineY, widthPx - padding, baselineY, gridPaint)

        val heights = WidgetGraphData.normalizedHeights(values)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            strokeWidth = strokeWidthPx
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.FILL
        }

        fun pointX(index: Int): Float {
            if (heights.size == 1) return padding + usableWidth / 2f
            return padding + usableWidth * index / (heights.size - 1)
        }

        fun pointY(heightFraction: Float): Float {
            return baselineY - usableHeight * heightFraction
        }

        if (heights.size >= 2) {
            val path = Path()
            heights.forEachIndexed { index, fraction ->
                val x = pointX(index)
                val y = pointY(fraction)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, linePaint)
        }

        val dotRadius = 3.5f * density
        heights.forEachIndexed { index, fraction ->
            canvas.drawCircle(pointX(index), pointY(fraction), dotRadius, dotPaint)
        }

        // Прозрачный фон: градиент задаёт layout виджета.
        canvas.drawColor(Color.TRANSPARENT)
        return bitmap
    }
}
