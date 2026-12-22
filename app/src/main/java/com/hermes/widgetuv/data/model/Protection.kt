package com.hermes.widgetuv.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

/** From this index on, the WHO recommends sun protection. */
const val PROTECTION_THRESHOLD = 3.0

/** Whole hours of the day, end not included: 11 to 17. */
data class ProtectionWindow(val startHour: Int, val endHour: Int) {
    val length: Int get() = endHour - startHour
}

/**
 * From the first to the last moment the index reaches 3, clouds in between included. The exact moment is
 * interpolated between hours and rounded outwards, to the safe side, unless it is under 15 minutes away.
 */
fun protectionWindow(hours: List<Double?>): ProtectionWindow? {
    val values = hours.map { it ?: 0.0 }
    val first = values.indexOfFirst { it >= PROTECTION_THRESHOLD }
    if (first < 0) return null
    val last = values.indexOfLast { it >= PROTECTION_THRESHOLD }

    val start = if (first == 0) 0.0 else first - fractionAbove(values[first], values[first - 1])
    val end = if (last == values.lastIndex) 24.0 else last + fractionAbove(values[last], values[last + 1])

    val startHour = floor(start + TOLERANCE_HOURS).toInt()
    val endHour = ceil(end - TOLERANCE_HOURS).toInt().coerceIn(startHour + 1, 24)
    return ProtectionWindow(startHour, endHour)
}

private const val TOLERANCE_HOURS = 0.25

/** Part of the hour between [above] and [below] that is still at or over the threshold. */
private fun fractionAbove(above: Double, below: Double): Double =
    (above - PROTECTION_THRESHOLD) / (above - below)

sealed interface ProtectionStatus {
    data object NoData : ProtectionStatus
    data object NotNeeded : ProtectionStatus
    data class Before(val window: ProtectionWindow) : ProtectionStatus
    data class During(val window: ProtectionWindow) : ProtectionStatus
    /** [tomorrow] is null when it is not needed tomorrow either, or tomorrow is unknown. */
    data class After(val tomorrow: ProtectionWindow?) : ProtectionStatus
}

/** What the forecast says at one moment, in the time of the place it is for. */
data class UvSnapshot(
    val placeName: String,
    val source: LocationSource,
    val now: LocalDateTime,
    val today: DayUv?,
    val tomorrow: DayUv?,
    val downloadedAt: Long,
    /** Days since the download: 0 is today's forecast, 1 yesterday's. */
    val ageDays: Int,
    /** The place has another time than the phone. */
    val isOtherTimeZone: Boolean
) {
    val hasData: Boolean get() = today != null

    val currentUv: Double? get() = today?.hours?.get(now.hour)

    val status: ProtectionStatus
        get() {
            val day = today ?: return ProtectionStatus.NoData
            val window = day.window ?: return ProtectionStatus.NotNeeded
            return when {
                now.hour < window.startHour -> ProtectionStatus.Before(window)
                now.hour < window.endHour -> ProtectionStatus.During(window)
                else -> ProtectionStatus.After(tomorrow?.window)
            }
        }

    companion object {
        fun of(
            forecast: UvForecast?,
            instant: Instant = Instant.now(),
            phoneZone: ZoneId = ZoneId.systemDefault(),
            fallbackPlace: String = ""
        ): UvSnapshot {
            val zone = forecast?.let { runCatching { ZoneId.of(it.zoneId) }.getOrNull() } ?: phoneZone
            val now = LocalDateTime.ofInstant(instant, zone)
            val date = now.toLocalDate()
            fun day(of: LocalDate) = forecast?.days?.find { it.dateIso == of.toString() }?.takeIf { it.isUsable }
            val downloaded = Instant.ofEpochMilli(forecast?.downloadedAt ?: instant.toEpochMilli())
            return UvSnapshot(
                placeName = forecast?.placeName ?: fallbackPlace,
                source = forecast?.source ?: LocationSource.CURRENT,
                now = now,
                today = day(date),
                tomorrow = day(date.plusDays(1)),
                downloadedAt = forecast?.downloadedAt ?: 0L,
                ageDays = ChronoUnit.DAYS.between(downloaded.atZone(zone).toLocalDate(), date).toInt().coerceAtLeast(0),
                isOtherTimeZone = zone.rules.getOffset(instant) != phoneZone.rules.getOffset(instant)
            )
        }
    }
}
