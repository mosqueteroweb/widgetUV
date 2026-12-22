package com.hermes.widgetuv.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import com.hermes.widgetuv.data.model.DayUv
import com.hermes.widgetuv.data.model.UvRiskLevel

/** Profile of the day, one bar per hour from 7 to 21. Drawn as an image: Glance rows take 10 children at most. */
internal fun dayBars(
    context: Context,
    day: DayUv,
    widthDp: Float,
    heightDp: Float,
    nowHour: Int?,
    axisTextDp: Float = 0f
): Bitmap {
    val density = context.resources.displayMetrics.density
    val width = (widthDp * density).toInt().coerceAtLeast(1)
    val height = (heightDp * density).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val step = width / HOURS.count().toFloat()
    val barWidth = step * 0.68f
    val dot = 2f * density
    val top = dot * 3
    val bottom = height - if (axisTextDp > 0f) (axisTextDp + 4f) * density else 0f
    val scaleMax = maxOf(8.0, day.max)

    HOURS.forEachIndexed { index, hour ->
        val uv = day.hours[hour] ?: 0.0
        val left = index * step + (step - barWidth) / 2
        val barTop = bottom - maxOf(2f * density, (bottom - top) * (uv / scaleMax).toFloat())
        paint.color = UvRiskLevel.fromValue(uv).color.toArgb()
        canvas.drawRoundRect(left, barTop, left + barWidth, bottom, density, density, paint)
        if (hour == nowHour) {
            paint.color = android.graphics.Color.WHITE
            canvas.drawCircle(left + barWidth / 2, barTop - dot * 1.8f, dot, paint)
        }
        if (axisTextDp > 0f && hour in AXIS_HOURS) {
            paint.color = UvBaseWidget.SECONDARY.toArgb()
            paint.textSize = axisTextDp * density
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("$hour", left + barWidth / 2, height - 1.5f * density, paint)
        }
    }
    return bitmap
}

private val HOURS = 7..21
private val AXIS_HOURS = setOf(8, 11, 14, 17, 20)
