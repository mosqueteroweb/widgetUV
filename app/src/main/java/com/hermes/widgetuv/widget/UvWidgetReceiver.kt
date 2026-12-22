package com.hermes.widgetuv.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.hermes.widgetuv.worker.UvScheduleManager

/**
 * Shared by the three sizes: updates are scheduled with the first widget of any size and cancelled
 * only when none is left. Android calls onDisabled per size, not per app.
 */
abstract class UvBaseWidgetReceiver : GlanceAppWidgetReceiver() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        UvScheduleManager.setupAllSchedules(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!hasAnyWidget(context)) UvScheduleManager.cancelAll(context)
    }

    private fun hasAnyWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return listOf(
            UvWidgetReceiver::class.java,
            UvWidget2x1Receiver::class.java,
            UvWidget2x2Receiver::class.java
        ).any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }
}

class UvWidgetReceiver : UvBaseWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UvGlanceWidget()
}

class UvWidget2x1Receiver : UvBaseWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UvGlanceWidget2x1()
}

class UvWidget2x2Receiver : UvBaseWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UvGlanceWidget2x2()
}
