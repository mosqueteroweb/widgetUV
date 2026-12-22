package com.hermes.widgetuv.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.Preferences
import androidx.glance.currentState
import com.hermes.widgetuv.data.model.UvCurrentInfo
import com.hermes.widgetuv.data.model.UvHourlyPoint
import com.hermes.widgetuv.data.model.formatUv
import com.hermes.widgetuv.data.repository.UvRepository
import java.util.Locale

/**
 * Forecast read inside the composition and read again on every refresh. Glance keeps a widget session
 * alive for up to a minute and does not run provideGlance again meanwhile, so data captured there got stale.
 */
@Composable
internal fun rememberUvInfo(repository: UvRepository): Pair<UvCurrentInfo, List<UvHourlyPoint>> {
    val trigger = currentState<Preferences>()[WidgetKeys.REFRESH_TRIGGER]
    return remember(trigger) { repository.cachedUvInfo() }
}

/** Value, level badge and spoken text shared by the three widgets, also when there is no forecast. */
internal class WidgetSummary(info: UvCurrentInfo, isEnglish: Boolean) {
    private val risk = info.riskLevel

    /** "UV Madrid": every size says which place the figures are for. */
    val header: String = if (info.hasData && info.locationName.isNotBlank()) "UV ${info.locationName}" else "☀️ UV"

    private val place = if (info.locationName.isNotBlank()) "${info.locationName}. " else ""

    val value: String = if (info.hasData) formatUv(info.currentUv, isEnglish) else "–"

    val valueColor: Color = if (info.hasData) risk.textColor(onDark = true) else NO_DATA_GREY

    val badge: String = when {
        info.hasData -> risk.getLabel(isEnglish).uppercase(Locale.getDefault())
        isEnglish -> "NO DATA"
        else -> "SIN DATOS"
    }

    val badgeColor: Color = if (info.hasData) risk.color else NO_DATA_GREY

    val badgeTextColor: Color = if (info.hasData) risk.badgeTextColor else Color.Black

    val description: String = when {
        info.hasData && isEnglish ->
            "$place${risk.spokenDescription(value, true)}. Peak ${formatUv(info.maxTodayUv, true)} at ${info.maxTime}"
        info.hasData ->
            "$place${risk.spokenDescription(value, false)}. Máximo ${formatUv(info.maxTodayUv, false)} a las ${info.maxTime}"
        isEnglish -> "UV index: no data. Open the app to update"
        else -> "Índice UV sin datos. Abre la app para actualizar"
    }

    companion object {
        private val NO_DATA_GREY = Color(0xFF94A3B8)

        fun openAppHint(isEnglish: Boolean): String = if (isEnglish) "Open the app" else "Abre la app"
    }
}
