package com.hermes.widgetuv.data.model

import androidx.compose.ui.graphics.Color

/** WHO levels. The badge text is black except on violet, where only white reaches 4.5:1. */
enum class UvRiskLevel(
    private val labelEs: String,
    private val labelEn: String,
    val color: Color,
    val badgeTextColor: Color = Color.Black
) {
    LOW("Bajo", "Low", Color(0xFF43A047)),
    MODERATE("Moderado", "Moderate", Color(0xFFFDD835)),
    HIGH("Alto", "High", Color(0xFFFB8C00)),
    VERY_HIGH("Muy alto", "Very high", Color(0xFFE53935)),
    EXTREME("Extremo", "Extreme", Color(0xFF8E24AA), Color.White);

    fun getLabel(isEnglish: Boolean): String = if (isEnglish) labelEn else labelEs

    companion object {
        /** Lower bound of each level above LOW, for the grid and colour bands of the chart. */
        val THRESHOLDS = listOf(3.0, 6.0, 8.0, 11.0)

        fun fromValue(value: Double): UvRiskLevel = when {
            value < 3.0 -> LOW
            value < 6.0 -> MODERATE
            value < 8.0 -> HIGH
            value < 11.0 -> VERY_HIGH
            else -> EXTREME
        }
    }
}

/** Where the forecast's place comes from. SAVED and DEFAULT mean the phone could not be located. */
enum class LocationSource { CURRENT, SAVED, DEFAULT, MANUAL }

/** A town chosen by hand. */
data class Place(
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double
)

/** One day of hourly UV, 0 h to 23 h in the time of the place. Null means the service gave no valid value. */
data class DayUv(val dateIso: String, val hours: List<Double?>) {

    /** With a daylight hour missing the protection hours could be wrong, so the day is not used at all. */
    val isUsable: Boolean
        get() = hours.size == 24 && DAYLIGHT.all { hours[it] != null }

    val max: Double get() = hours.maxOf { it ?: 0.0 }
    val maxHour: Int get() = hours.indexOfFirst { it == max }.coerceAtLeast(0)

    val window: ProtectionWindow? get() = protectionWindow(hours)

    companion object {
        private val DAYLIGHT = 6..21
    }
}

data class UvForecast(
    val days: List<DayUv>,
    val placeName: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
    val source: LocationSource,
    val downloadedAt: Long
)
