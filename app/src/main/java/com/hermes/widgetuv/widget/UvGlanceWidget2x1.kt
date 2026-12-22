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

class UvGlanceWidget2x1 : GlanceAppWidget() {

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
            UvWidget2x1Content(isEnglish = isEnglish, info = info, hourlyList = hourly)
        }
    }

    @Composable
    private fun UvWidget2x1Content(isEnglish: Boolean, info: UvCurrentInfo, hourlyList: List<UvHourlyPoint>) {
        val size = LocalSize.current
        val scale = widgetScale(size, 160.dp, 80.dp)
        val summary = WidgetSummary(info, isEnglish)
        val darkCardBg = Color(0xDD121316)
        val textSecondary = Color(0xFF94A3B8)
        val currentHour = LocalDateTime.now().hour
        // As many hours as fit whole in the right half (outer padding 24 dp, divider 9 dp), each about
        // 21 dp wide at design size and growing with the text, so none is clipped at the edge.
        val hourSlots = (((size.width.value - 33f) / 2f) / (21f * scale)).toInt().coerceIn(2, 8)

        // Filter upcoming hours starting from current hour
        val upcomingHours = hourlyList.filter {
            val hour = try { it.hourLabel.split(":")[0].toInt() } catch (e: Exception) { -1 }
            hour >= currentHour
        }.take(hourSlots)

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(darkCardBg))
                .cornerRadius(22.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clickable(actionStartActivity<MainActivity>())
                .semantics {
                    contentDescription = summary.description
                }
        ) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Block: Current UV Value and Risk
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = summary.header,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(textSecondary),
                                fontSize = (11 * scale).sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    Text(
                        text = summary.value,
                        style = TextStyle(
                            color = ColorProvider(summary.valueColor),
                            fontSize = (26 * scale).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    )

                    Box(
                        modifier = GlanceModifier
                            .background(ColorProvider(summary.badgeColor))
                            .cornerRadius(6.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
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
                }

                // Vertical Divider
                Spacer(
                    modifier = GlanceModifier
                        .width(1.dp)
                        .height(55.dp)
                        .background(ColorProvider(Color(0x33FFFFFF)))
                )

                Spacer(modifier = GlanceModifier.width(8.dp))

                // Right Block: Upcoming Mini Forecast + Daily Peak
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 4 Mini Hourly Pills
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val displayItems = if (upcomingHours.isNotEmpty()) upcomingHours else hourlyList.take(hourSlots)
                        displayItems.forEach { item ->
                            val itemRisk = UvRiskLevel.fromValue(item.uv)
                            val itemColor = Color(android.graphics.Color.parseColor(itemRisk.hexColor))
                            val hourShort = item.hourLabel.split(":")[0] + "h"

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = GlanceModifier.padding(horizontal = 3.dp)
                            ) {
                                Text(
                                    text = hourShort,
                                    style = TextStyle(
                                        color = ColorProvider(textSecondary),
                                        fontSize = (10 * scale).sp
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

                    Spacer(modifier = GlanceModifier.height(4.dp))

                    // Peak Info
                    val peakLabel = if (isEnglish) "Peak" else "Máx"
                    Text(
                        text = if (info.hasData) "$peakLabel ${formatUv(info.maxTodayUv, isEnglish)} · ${info.maxTime.substringBefore(":").toInt()}h" else WidgetSummary.openAppHint(isEnglish),
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(textSecondary),
                            fontSize = (10 * scale).sp,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        }
    }
}
