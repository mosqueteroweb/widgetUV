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
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.width
import com.hermes.widgetuv.data.model.ProtectionStatus
import com.hermes.widgetuv.data.model.UvSnapshot
import com.hermes.widgetuv.ui.UvTexts

/** 2x1: when to protect yourself on the left, the profile of the day on the right. */
class UvGlanceWidget2x1 : UvBaseWidget(design = DpSize(160.dp, 80.dp)) {

    @Composable
    override fun Content(snapshot: UvSnapshot, texts: UvTexts, scale: WidgetScale) {
        val size = LocalSize.current
        val inner = size.width.value - 2 * PADDING_H - 2 * SIDE
        val lines = texts.widget(snapshot, isLarge = false)
        val showsTomorrow = (snapshot.status as? ProtectionStatus.After)?.tomorrow != null
        // On a day without protection hours the bars add nothing and the sentence needs the room.
        val day = when {
            showsTomorrow -> snapshot.tomorrow
            snapshot.today?.window != null -> snapshot.today
            else -> null
        }
        val barsWidth = if (day != null) inner * 0.36f else 0f
        val textWidth = if (day != null) inner - barsWidth - GAP else inner

        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(modifier = GlanceModifier.width(SIDE.dp))
            Column(modifier = GlanceModifier.width(textWidth.dp)) {
                if (snapshot.placeName.isNotBlank()) WidgetLine(snapshot.placeName, 10f, textWidth, scale, SECONDARY)
                if (lines.label.isNotEmpty()) WidgetLine(lines.label, 11f, textWidth, scale, Color.White)
                WidgetLine(lines.main, 21f, textWidth, scale, lines.tone.color, isBold = true)
                WidgetLine(lines.detail, 10f, textWidth, scale, SECONDARY)
            }
            if (day != null) {
                val height = minOf(size.height.value - 2 * PADDING_V, scale.dp(50f))
                Spacer(modifier = GlanceModifier.width(GAP.dp))
                Image(
                    provider = ImageProvider(
                        dayBars(LocalContext.current, day, barsWidth, height, snapshot.now.hour.takeUnless { showsTomorrow })
                    ),
                    contentDescription = null,
                    modifier = GlanceModifier.width(barsWidth.dp).height(height.dp)
                )
            }
        }
    }

    private companion object {
        const val SIDE = 6
        const val GAP = 8
    }
}
