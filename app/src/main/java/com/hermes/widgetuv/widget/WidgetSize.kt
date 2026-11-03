package com.hermes.widgetuv.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize

/**
 * How much bigger than its design size the widget is drawn. Launchers give larger cells on
 * tablets and on the inner screen of a foldable; with a single fixed layout the text stayed
 * small in the middle of a big empty card. Never shrinks below the design size.
 */
internal fun widgetScale(size: DpSize, designWidth: Dp, designHeight: Dp): Float {
    if (size.width.value <= 0f || size.height.value <= 0f) return 1f
    val byWidth = size.width / designWidth
    val byHeight = size.height / designHeight
    return minOf(byWidth, byHeight).coerceIn(1f, 1.7f)
}
