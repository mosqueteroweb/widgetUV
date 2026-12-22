package com.hermes.widgetuv.widget

import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import com.hermes.widgetuv.data.model.formatUv
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.SizeMode
import androidx.glance.LocalSize
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.*
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.hermes.widgetuv.data.LanguageManager
import com.hermes.widgetuv.data.model.UvCurrentInfo
import com.hermes.widgetuv.data.model.UvHourlyPoint
import com.hermes.widgetuv.data.model.UvRiskLevel
import com.hermes.widgetuv.data.repository.UvRepository
import com.hermes.widgetuv.ui.MainActivity
import java.time.LocalDateTime
import java.util.Locale

class UvGlanceWidget2x2 : GlanceAppWidget() {

    override var stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    // Recompose with the real size of each placed widget, so text and hours follow the cell size.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = UvRepository(context)
        // Downloads today's forecast if it is not cached yet; the content reads it from the cache.
        repository.getCurrentUvInfo(forceGpsSync = false)

        provideContent {
            val prefs = currentState<Preferences>()
            val (info, hourly) = rememberUvInfo(repository)
            val isEnglish = prefs[WidgetKeys.IS_ENGLISH] ?: LanguageManager.isEnglish(context)
            UvWidget2x2Content(isEnglish = isEnglish, info = info, hourlyList = hourly)
        }
    }

    @Composable
    private fun UvWidget2x2Content(isEnglish: Boolean, info: UvCurrentInfo, hourlyList: List<UvHourlyPoint>) {
        val size = LocalSize.current
        val scale = widgetScale(size, 160.dp, 160.dp)
        val risk = info.riskLevel
        val summary = WidgetSummary(info, isEnglish)
        val darkCardBg = Color(0xDD121316)
        val textSecondary = Color(0xFF94A3B8)
        val currentHour = LocalDateTime.now().hour
        // As many hours as fit whole across the widget (padding 24 dp plus the current-hour highlight),
        // each about 23 dp wide at design size and growing with the text.
        val hourSlots = ((size.width.value - 30f) / (23f * scale)).toInt().coerceIn(3, 8)
        val before = (hourSlots - 1) / 2

        // Center the hours around the current hour
        val currentIndex = hourlyList.indexOfFirst {
            val h = try { it.hourLabel.split(":")[0].toInt() } catch (e: Exception) { -1 }
            h == currentHour
        }

        val startIndex = when {
            currentIndex < 0 -> 0
            currentIndex - before < 0 -> 0
            currentIndex + (hourSlots - before) > hourlyList.size -> (hourlyList.size - hourSlots).coerceAtLeast(0)
            else -> currentIndex - before
        }
        val displayHours = hourlyList.drop(startIndex).take(hourSlots)

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(darkCardBg))
                .cornerRadius(24.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>())
                .semantics {
                    contentDescription = summary.description
                }
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Header (Province + Current Time)
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (info.hasData) "📍 ${info.locationName}" else "☀️ UV",
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = (12 * scale).sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = String.format(Locale.US, "%02d:00", currentHour),
                        style = TextStyle(
                            color = ColorProvider(textSecondary),
                            fontSize = (11 * scale).sp
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Center Value & Risk Badge
                Text(
                    text = summary.value,
                    style = TextStyle(
                        color = ColorProvider(summary.valueColor),
                        fontSize = (34 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )

                Box(
                    modifier = GlanceModifier
                        .background(ColorProvider(summary.badgeColor))
                        .cornerRadius(6.dp)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = summary.badge,
                        style = TextStyle(
                            color = ColorProvider(summary.badgeTextColor),
                            fontSize = (10 * scale).sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(2.dp))

                val peakPrefix = if (isEnglish) "Peak:" else "Pico hoy:"
                Text(
                    text = if (info.hasData) "$peakPrefix ${formatUv(info.maxTodayUv, isEnglish)} (${info.maxTime})" else "",
                    style = TextStyle(
                        color = ColorProvider(textSecondary),
                        fontSize = (10 * scale).sp,
                        textAlign = TextAlign.Center
                    )
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Hourly Mini Evolution Row Centered on Current Hour
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    displayHours.forEach { item ->
                        val itemRisk = UvRiskLevel.fromValue(item.uv)
                        val itemColor = Color(android.graphics.Color.parseColor(itemRisk.hexColor))
                        val isThisHour = item.hourLabel.startsWith(String.format(Locale.US, "%02d", currentHour))
                        val hourShort = item.hourLabel.split(":")[0] + "h"

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = GlanceModifier
                                .padding(horizontal = 3.dp)
                                .then(
                                    if (isThisHour) GlanceModifier
                                        .background(ColorProvider(Color(0x33F59E0B)))
                                        .cornerRadius(6.dp)
                                        .padding(horizontal = 3.dp, vertical = 2.dp)
                                    else GlanceModifier
                                )
                        ) {
                            Text(
                                text = hourShort,
                                style = TextStyle(
                                    color = if (isThisHour) ColorProvider(Color(0xFFF59E0B)) else ColorProvider(textSecondary),
                                    fontSize = (10 * scale).sp,
                                    fontWeight = if (isThisHour) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Box(
                                modifier = GlanceModifier
                                    .size(6.dp)
                                    .background(ColorProvider(itemColor))
                                    .cornerRadius(3.dp)
                            ) {}
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = formatUv(item.uv, isEnglish),
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = (10 * scale).sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Bottom Protection Tip Capsule
                Box(
                    modifier = GlanceModifier
                        .background(ColorProvider(Color(0x33FFFFFF)))
                        .cornerRadius(8.dp)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    val tip = if (!info.hasData) {
                        if (isEnglish) "Open the app to update" else "Abre la app para actualizar"
                    } else if (isEnglish) {
                        when (risk) {
                            UvRiskLevel.LOW -> "🟢 Safe outdoors with no risk"
                            UvRiskLevel.MODERATE -> "🟡 Wear SPF 30 & sunglasses"
                            UvRiskLevel.HIGH -> "🟠 SPF 50+ & seek midday shade"
                            UvRiskLevel.VERY_HIGH, UvRiskLevel.EXTREME -> "🔴 Avoid direct midday sun exposure"
                        }
                    } else {
                        when (risk) {
                            UvRiskLevel.LOW -> "🟢 Sin riesgo al aire libre"
                            UvRiskLevel.MODERATE -> "🟡 Usar FPS 30 y gafas"
                            UvRiskLevel.HIGH -> "🟠 FPS 50+ y buscar sombra"
                            UvRiskLevel.VERY_HIGH, UvRiskLevel.EXTREME -> "🔴 Evitar sol del mediodía"
                        }
                    }
                    Text(
                        text = tip,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = (10 * scale).sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}
