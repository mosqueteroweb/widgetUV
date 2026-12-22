package com.hermes.widgetuv.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.LocalSize
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import com.hermes.widgetuv.data.model.UvSnapshot
import com.hermes.widgetuv.ui.UvTexts

/** 1x1: when to protect yourself, and the index right now below. */
class UvGlanceWidget : UvBaseWidget(design = DpSize(80.dp, 80.dp)) {

    @Composable
    override fun Content(snapshot: UvSnapshot, texts: UvTexts, scale: WidgetScale) {
        val width = LocalSize.current.width.value - 2 * PADDING_H
        val lines = texts.widget(snapshot, isLarge = false)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (snapshot.placeName.isNotBlank()) WidgetLine(snapshot.placeName, 10f, width, scale, SECONDARY)
            if (lines.label.isNotEmpty()) WidgetLine(lines.label, 11f, width, scale, Color.White)
            WidgetLine(lines.main, 18f, width, scale, lines.tone.color, isBold = true)
            WidgetLine(lines.detail, 10f, width, scale, SECONDARY)
        }
    }
}
