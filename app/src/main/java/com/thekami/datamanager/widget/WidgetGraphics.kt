package com.thekami.datamanager.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path

internal object WidgetGraphics {
    fun chart(values: List<Long?>, accent: Int, track: Int, rtl: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(600, 120, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (rtl) canvas.scale(-1f, 1f, bitmap.width / 2f, 0f)
        val floor = 114f
        val peak = (values.filterNotNull().maxOrNull() ?: 0L).coerceAtLeast(1L)
        val step = 582f / (values.size - 1).coerceAtLeast(1)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = track; strokeWidth = 2f }
        canvas.drawLine(9f, floor, 591f, floor, guide)
        continuousRuns(values).forEach { run ->
            val points = run.map { (index, bytes) -> 9f + index * step to (floor - (bytes.toDouble() / peak * 102).toFloat()) }
            if (points.size > 1) {
                val line = Path().apply {
                    moveTo(points.first().first, points.first().second)
                    points.zipWithNext { (x1, y1), (x2, y2) ->
                        val mid = (x1 + x2) / 2
                        cubicTo(mid, y1, mid, y2, x2, y2)
                    }
                }
                val area = Path(line).apply { lineTo(points.last().first, floor); lineTo(points.first().first, floor); close() }
                ink.style = Paint.Style.FILL
                ink.alpha = 30
                canvas.drawPath(area, ink)
                ink.alpha = Color.alpha(accent)
                ink.style = Paint.Style.STROKE
                ink.strokeWidth = 4.2f
                ink.strokeCap = Paint.Cap.ROUND
                canvas.drawPath(line, ink)
            }
            ink.style = Paint.Style.FILL
            points.forEach { (x, y) -> canvas.drawCircle(x, y, 4f, ink) }
        }
        return bitmap
    }

    fun ring(usedPercent: Float, accent: Int, track: Int): Bitmap {
        val size = 88
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
            color = track
        }
        canvas.drawCircle(44f, 44f, 37f, ink)
        ink.color = accent
        if (usedPercent > 0f) canvas.drawArc(7f, 7f, 81f, 81f, -90f, usedPercent.coerceAtMost(1f) * 360f, false, ink)
        return bitmap
    }
}
