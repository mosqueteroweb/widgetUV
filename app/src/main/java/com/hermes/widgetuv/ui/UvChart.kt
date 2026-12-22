package com.hermes.widgetuv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hermes.widgetuv.ui.theme.card
import com.hermes.widgetuv.data.model.DayUv
import com.hermes.widgetuv.data.model.UvRiskLevel
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val FIRST_HOUR = 7
private const val LAST_HOUR = 21

/** The curve of the day. Touching it tells the index of each hour. */
@Composable
internal fun ChartCard(day: DayUv, now: LocalDateTime?, isEnglish: Boolean, texts: UvTexts) {
    var touchedHour by remember(day.dateIso) { mutableStateOf<Int?>(null) }

    InfoCard {
        CardTitle(if (isEnglish) "Hour by hour" else "El día hora a hora")
        Text(
            text = touchedHour?.let { hour ->
                val uv = day.hours[hour] ?: 0.0
                "${texts.hour(hour)}: ${texts.uv(uv)}, ${UvRiskLevel.fromValue(uv).getLabel(isEnglish).lowercase()}"
            } ?: if (isEnglish) "Touch the curve to see each hour" else "Toca la curva para ver cada hora",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (touchedHour != null) FontWeight.Bold else FontWeight.Normal,
            color = if (touchedHour != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        UvChart(day, now, touchedHour, isEnglish, texts) { touchedHour = it }
    }
}

@Composable
private fun UvChart(
    day: DayUv,
    now: LocalDateTime?,
    touchedHour: Int?,
    isEnglish: Boolean,
    texts: UvTexts,
    onTouch: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val small = TextStyle(fontSize = 12.sp, color = colors.onSurfaceVariant)
    val spoken = (FIRST_HOUR..LAST_HOUR).joinToString(". ") { "${texts.hour(it)}: ${texts.uv(day.hours[it] ?: 0.0)}" }
    // Room for the labels grows with the system font size.
    val sample = measurer.measure("20", small).size

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clearAndSetSemantics { contentDescription = (if (isEnglish) "UV index by hour. " else "Índice UV por horas. ") + spoken }
            .pointerInput(day.dateIso) {
                detectTapGestures { onTouch(hourAt(it.x, size.width.toFloat(), sample.width + 8.dp.toPx(), 8.dp.toPx())) }
            }
            .pointerInput(day.dateIso) {
                detectHorizontalDragGestures { change, _ ->
                    onTouch(hourAt(change.position.x, size.width.toFloat(), sample.width + 8.dp.toPx(), 8.dp.toPx()))
                }
            }
    ) {
        val left = sample.width + 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = sample.height + 6.dp.toPx()
        val bottom = size.height - sample.height - 6.dp.toPx()
        val scaleMax = maxOf(8.0, ceil(day.max + 0.4))
        fun x(hour: Double) = left + (right - left) * ((hour - FIRST_HOUR) / (LAST_HOUR - FIRST_HOUR)).toFloat()
        fun y(uv: Double) = bottom - (bottom - top) * (uv / scaleMax).toFloat()

        day.window?.let {
            val start = x(it.startHour.coerceIn(FIRST_HOUR, LAST_HOUR).toDouble())
            val end = x(it.endHour.coerceIn(FIRST_HOUR, LAST_HOUR).toDouble())
            drawRect(colors.primary.copy(alpha = 0.12f), Offset(start, top), Size(end - start, bottom - top))
        }

        val points = (FIRST_HOUR..LAST_HOUR).map { Offset(x(it.toDouble()), y(day.hours[it] ?: 0.0)) }
        val area = curve(points, top, bottom).apply {
            lineTo(points.last().x, bottom)
            lineTo(points.first().x, bottom)
            close()
        }
        // Each level in its own colour: the same area drawn once per band.
        val limits = listOf(0.0) + UvRiskLevel.THRESHOLDS.filter { it < scaleMax } + scaleMax
        limits.zipWithNext { low, high ->
            clipRect(top = y(high), bottom = y(low)) { drawPath(area, UvRiskLevel.fromValue(low).color) }
        }

        UvRiskLevel.THRESHOLDS.filter { it < scaleMax }.forEach { limit ->
            drawLine(
                colors.outline.copy(alpha = 0.6f), Offset(left, y(limit)), Offset(right, y(limit)),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
            )
            val label = measurer.measure("${limit.toInt()}", small)
            drawText(label, topLeft = Offset(0f, y(limit) - label.size.height / 2f))
        }
        drawLine(colors.outline, Offset(left, bottom), Offset(right, bottom), 1.dp.toPx())

        for (hour in FIRST_HOUR..LAST_HOUR step 2) {
            val label = measurer.measure("$hour", small)
            drawText(label, topLeft = Offset(x(hour.toDouble()) - label.size.width / 2f, bottom + 4.dp.toPx()))
        }

        val nowHour = now?.let { it.hour + it.minute / 60.0 }?.takeIf { it >= FIRST_HOUR && it <= LAST_HOUR }
        if (nowHour != null) {
            val whole = nowHour.toInt()
            val from = day.hours[whole] ?: 0.0
            val uv = from + ((day.hours[whole + 1] ?: from) - from) * (nowHour - whole)
            val label = measurer.measure(if (isEnglish) "Now" else "Ahora", small.copy(color = colors.primary, fontWeight = FontWeight.Bold))
            val labelX = (x(nowHour) - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
            drawText(label, topLeft = Offset(labelX, 0f))
            drawLine(colors.primary, Offset(x(nowHour), top), Offset(x(nowHour), bottom), 2.dp.toPx())
            drawCircle(colors.card, 7.dp.toPx(), Offset(x(nowHour), y(uv)))
            drawCircle(colors.primary, 5.dp.toPx(), Offset(x(nowHour), y(uv)))
        }

        // Above the curve; left out when the "now" line would run through it.
        if (day.maxHour in FIRST_HOUR..LAST_HOUR && (nowHour == null || abs(nowHour - day.maxHour) > 1.2)) {
            val label = measurer.measure(texts.uv(day.max), small.copy(fontSize = 14.sp, color = colors.onSurface, fontWeight = FontWeight.Bold))
            val labelX = (x(day.maxHour.toDouble()) - label.size.width / 2f).coerceIn(left, right - label.size.width)
            drawText(label, topLeft = Offset(labelX, y(day.max) - label.size.height - 2.dp.toPx()))
        }

        touchedHour?.let {
            val point = points[it - FIRST_HOUR]
            drawLine(colors.onSurface, Offset(point.x, top), Offset(point.x, bottom), 1.dp.toPx())
            drawCircle(colors.onSurface, 4.dp.toPx(), point)
        }
    }
}

private fun hourAt(x: Float, width: Float, left: Float, rightMargin: Float): Int {
    val part = (x - left) / (width - rightMargin - left)
    return (FIRST_HOUR + part * (LAST_HOUR - FIRST_HOUR)).roundToInt().coerceIn(FIRST_HOUR, LAST_HOUR)
}

/** Smooth line through the points (Catmull-Rom), kept inside the plot. */
private fun curve(points: List<Offset>, top: Float, bottom: Float) = Path().apply {
    moveTo(points.first().x, points.first().y)
    for (i in 0 until points.lastIndex) {
        val before = points[maxOf(i - 1, 0)]
        val from = points[i]
        val to = points[i + 1]
        val after = points[minOf(i + 2, points.lastIndex)]
        cubicTo(
            from.x + (to.x - before.x) / 6, (from.y + (to.y - before.y) / 6).coerceIn(top, bottom),
            to.x - (after.x - from.x) / 6, (to.y - (after.y - from.y) / 6).coerceIn(top, bottom),
            to.x, to.y
        )
    }
}
