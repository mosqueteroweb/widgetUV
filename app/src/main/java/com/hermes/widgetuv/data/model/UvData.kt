package com.hermes.widgetuv.data.model

import androidx.compose.ui.graphics.Color

enum class UvRiskLevel(
    val labelEs: String,
    val labelEn: String,
    val hexColor: String,
    val color: Color,
    val adviceEs: String,
    val adviceEn: String
) {
    LOW(
        "Bajo", "Low",
        "#43A047", Color(0xFF43A047),
        "Sin riesgo. Seguro al aire libre.",
        "Minimal risk. Safe outdoors."
    ),
    MODERATE(
        "Moderado", "Moderate",
        "#FDD835", Color(0xFFFDD835),
        "Usa protector solar y gafas de sol.",
        "Wear sunscreen and sunglasses."
    ),
    HIGH(
        "Alto", "High",
        "#FB8C00", Color(0xFFFB8C00),
        "Busca sombra en las horas centrales.",
        "Seek shade during peak midday hours."
    ),
    VERY_HIGH(
        "Muy Alto", "Very High",
        "#E53935", Color(0xFFE53935),
        "Evita la exposición solar al mediodía.",
        "Avoid midday sun. Extra protection needed."
    ),
    EXTREME(
        "Extremo", "Extreme",
        "#8E24AA", Color(0xFF8E24AA),
        "Peligro severo. Permanece en interiores.",
        "Extreme danger. Avoid outdoor exposure."
    );

    fun getLabel(isEnglish: Boolean): String = if (isEnglish) labelEn else labelEs

    /** Text in the risk colour that keeps 4.5:1 contrast: darker on light backgrounds, lighter on the dark widget. */
    fun textColor(onDark: Boolean): Color = Color(android.graphics.Color.parseColor(
        if (onDark) mapOf(VERY_HIGH to "#E95855", EXTREME to "#C25DDD")[this] ?: hexColor
        else mapOf(LOW to "#358039", MODERATE to "#886F01", HIGH to "#A95E00", VERY_HIGH to "#DA201C")[this] ?: hexColor
    ))

    /** Black text on the level badge, except on the violet "Extremo" where only white reaches 4.5:1. */
    val badgeTextColor: Color get() = if (this == EXTREME) Color.White else Color.Black

    fun spokenDescription(value: String, isEnglish: Boolean): String =
        if (isEnglish) "UV index $value, ${labelEn.lowercase()}" else "Índice UV $value, ${labelEs.lowercase()}"
    fun getAdvice(isEnglish: Boolean): String = if (isEnglish) adviceEn else adviceEs

    val label: String get() = labelEs
    val advice: String get() = adviceEs

    companion object {
        fun fromValue(value: Double): UvRiskLevel = when {
            value < 3.0 -> LOW
            value < 6.0 -> MODERATE
            value < 8.0 -> HIGH
            value < 11.0 -> VERY_HIGH
            else -> EXTREME
        }
    }
}

data class UvHourlyPoint(
    val timeIso: String,
    val hourLabel: String,
    val uv: Double
)

/** Where the forecast's place comes from: anything but CURRENT means the phone could not be located. */
enum class LocationSource { CURRENT, SAVED, DEFAULT }

data class CachedDayForecast(
    val dateIso: String,
    val hourly24Uv: List<Double>,
    val hourly24Labels: List<String>,
    val maxTodayUv: Double,
    val maxTime: String,
    val locationLabel: String,
    val lastSyncTimestamp: Long,
    val syncSlot: String,
    /** Null in forecasts cached before 1.6.1. */
    val locationSource: LocationSource? = null
)

data class UvCurrentInfo(
    val currentUv: Double,
    val maxTodayUv: Double,
    val maxTime: String,
    val isDay: Boolean,
    val locationName: String,
    val syncSlot: String = "",
    val lastUpdated: Long = System.currentTimeMillis(),
    /** False when there is no forecast for today: 0.0 would otherwise read as "low, no risk". */
    val hasData: Boolean = true,
    val locationSource: LocationSource = LocationSource.CURRENT
) {
    val riskLevel: UvRiskLevel
        get() = UvRiskLevel.fromValue(currentUv)

    val maxRiskLevel: UvRiskLevel
        get() = UvRiskLevel.fromValue(maxTodayUv)

    companion object {
        fun noData() = UvCurrentInfo(
            currentUv = 0.0,
            maxTodayUv = 0.0,
            maxTime = "--:--",
            isDay = false,
            locationName = "",
            lastUpdated = 0L,
            hasData = false
        )
    }
}

data class OpenMeteoHourly(
    val time: List<String>,
    val uv_index: List<Double>,
    val is_day: List<Int>?
)

data class OpenMeteoDaily(
    val time: List<String>,
    val uv_index_max: List<Double>
)

data class OpenMeteoResponse(
    val latitude: Double,
    val longitude: Double,
    val hourly: OpenMeteoHourly,
    val daily: OpenMeteoDaily
)

data class OpenMeteoParsedResult(
    val currentInfo: UvCurrentInfo,
    val hourly24Uv: List<Double>,
    val hourly24Labels: List<String>,
    val displayList: List<UvHourlyPoint>
)
