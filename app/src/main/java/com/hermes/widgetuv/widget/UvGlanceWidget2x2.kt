package com.hermes.widgetuv.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.width
import com.hermes.widgetuv.data.model.ProtectionStatus
import com.hermes.widgetuv.data.model.UvSnapshot
import com.hermes.widgetuv.ui.UvTexts

/** 2x2: the same as the 2x1 with the hours under the bars and the peak. */
class UvGlanceWidget2x2 : UvBaseWidget(design = DpSize(160.dp, 160.dp)) {

    @Composable
    override fun Content(snapshot: UvSnapshot, texts: UvTexts, scale: WidgetScale) {
        val size = LocalSize.current
        val width = size.width.value - 2 * PADDING_H - 2 * SIDE
        val lines = texts.widget(snapshot, isLarge = true)
        val showsTomorrow = (snapshot.status as? ProtectionStatus.After)?.tomorrow != null
        val day = if (showsTomorrow) snapshot.tomorrow else snapshot.today

        Column(modifier = GlanceModifier.width(width.dp)) {
            if (snapshot.placeName.isNotBlank()) WidgetLine(snapshot.placeName, 11f, width, scale, SECONDARY)
            if (lines.label.isNotEmpty()) WidgetLine(lines.label, 12f, width, scale, Color.White)
            WidgetLine(lines.main, 28f, width, scale, lines.tone.color, isBold = true)
            if (day != null) {
                // What the four lines of text (61 dp, 1.2 of line height) and the gaps leave free.
                val free = size.height.value - 2 * PADDING_V - scale.dp(61f * 1.2f) - 2 * GAP
                val height = minOf(free, scale.dp(80f))
                if (height >= MIN_BARS) {
                    Spacer(modifier = GlanceModifier.height(GAP.dp))
                    Image(
                        provider = ImageProvider(
                            dayBars(
                                LocalContext.current, day, width, height,
                                snapshot.now.hour.takeUnless { showsTomorrow }, axisTextDp = scale.dp(9f)
                            )
                        ),
                        contentDescription = null,
                        modifier = GlanceModifier.width(width.dp).height(height.dp)
                    )
                    Spacer(modifier = GlanceModifier.height(GAP.dp))
                }
            }
            WidgetLine(lines.detail, 10f, width, scale, SECONDARY)
        }
    }

    private companion object {
        const val SIDE = 8
        const val GAP = 5
        const val MIN_BARS = 28f
    }
}
