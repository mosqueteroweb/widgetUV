package com.hermes.widgetuv

import com.hermes.widgetuv.data.model.DayUv
import com.hermes.widgetuv.data.model.LocationSource
import com.hermes.widgetuv.data.model.ProtectionStatus
import com.hermes.widgetuv.data.model.ProtectionWindow
import com.hermes.widgetuv.data.model.UvForecast
import com.hermes.widgetuv.data.model.UvSnapshot
import com.hermes.widgetuv.data.model.protectionWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 24 hours from the ones between 7 and 21 h; the rest is night. */
internal fun hours(vararg from7: Double): List<Double?> =
    List(7) { 0.0 } + from7.toList() + List(24 - 7 - from7.size) { 0.0 }

internal val SUNNY = hours(0.0, .2, .8, 1.7, 3.1, 4.9, 6.4, 7.1, 6.4, 4.8, 3.0, 1.6, .7, .2, 0.0)
internal val MILD = hours(0.0, .1, .6, 1.3, 2.4, 3.6, 4.7, 5.2, 4.7, 3.5, 2.2, 1.2, .5, .1, 0.0)
internal val WINTER = hours(0.0, 0.0, .2, .6, 1.1, 1.6, 1.9, 1.8, 1.4, .8, .3, 0.0, 0.0, 0.0, 0.0)

internal val MADRID: ZoneId = ZoneId.of("Europe/Madrid")
internal val DAY: LocalDate = LocalDate.of(2026, 6, 20)

internal fun snapshot(
    today: List<Double?>?,
    tomorrow: List<Double?>?,
    hour: Int,
    daysLater: Long = 0,
    zone: ZoneId = MADRID,
    phone: ZoneId = MADRID
): UvSnapshot {
    val now = DAY.plusDays(daysLater).atTime(hour, 0).atZone(zone).toInstant()
    val days = listOfNotNull(
        today?.let { DayUv(DAY.plusDays(daysLater).toString(), it) },
        tomorrow?.let { DayUv(DAY.plusDays(daysLater + 1).toString(), it) }
    )
    val downloaded = DAY.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
    return UvSnapshot.of(UvForecast(days, "Madrid", 40.42, -3.7, zone.id, LocationSource.CURRENT, downloaded), now, phone)
}

class ProtectionTest {
    @Test fun windowGoesFromTheFirstToTheLastMomentAtThree() {
        assertEquals(ProtectionWindow(11, 17), protectionWindow(SUNNY))
        assertNull(protectionWindow(WINTER))
        assertNull(protectionWindow(List(24) { 2.9 }))
    }

    @Test fun windowIsRoundedToTheSafeSide() {
        // Crosses 3 at 11:30 and 16:23: the hours in between are never left out.
        assertEquals(ProtectionWindow(11, 17), protectionWindow(MILD))
    }

    @Test fun aSinglePeakOrACloudyGapStillGiveOneWindow() {
        assertEquals(ProtectionWindow(12, 13), protectionWindow(List(24) { if (it == 12) 3.0 else 0.0 }))
        val cloudy = SUNNY.toMutableList().also { it[14] = 1.0 }
        assertEquals(ProtectionWindow(11, 17), protectionWindow(cloudy))
        assertEquals(ProtectionWindow(0, 24), protectionWindow(List(24) { 4.0 }))
    }

    @Test fun everyHourAtThreeOrMoreIsInsideItsWindow() {
        for (peak in 30..140 step 7) for (centre in 10..16) {
            val day = List<Double?>(24) { maxOf(0.0, peak / 10.0 - (it - centre) * (it - centre) * 0.4) }
            val window = protectionWindow(day)!!
            day.forEachIndexed { hour, uv ->
                if (uv!! >= 3.0) assertTrue("$peak $centre $hour", hour in window.startHour..window.endHour)
            }
        }
    }

    @Test fun statusFollowsTheHour() {
        val window = ProtectionWindow(11, 17)
        assertEquals(ProtectionStatus.Before(window), snapshot(SUNNY, MILD, 9).status)
        assertEquals(ProtectionStatus.Before(window), snapshot(SUNNY, MILD, 10).status)
        assertEquals(ProtectionStatus.During(window), snapshot(SUNNY, MILD, 11).status)
        assertEquals(ProtectionStatus.During(window), snapshot(SUNNY, MILD, 16).status)
        assertEquals(ProtectionStatus.After(window), snapshot(SUNNY, MILD, 17).status)
        assertEquals(ProtectionStatus.After(null), snapshot(SUNNY, WINTER, 20).status)
        assertEquals(ProtectionStatus.NotNeeded, snapshot(WINTER, SUNNY, 13).status)
        assertEquals(ProtectionStatus.NoData, snapshot(null, null, 13).status)
    }

    @Test fun missingHoursAreNeverNoRisk() {
        val broken = WINTER.toMutableList().also { it[13] = null }
        assertEquals(ProtectionStatus.NoData, snapshot(broken, null, 9).status)
    }

    @Test fun yesterdaysForecastIsUsedAndDated() {
        val nextDay = snapshot(SUNNY, null, 9, daysLater = 1)
        assertTrue(nextDay.hasData)
        assertEquals(1, nextDay.ageDays)
        assertEquals(0, snapshot(SUNNY, null, 9).ageDays)
    }

    @Test fun nowIsTheTimeOfThePlaceAndNotOfThePhone() {
        val sydney = snapshot(SUNNY, MILD, 13, zone = ZoneId.of("Australia/Sydney"))
        assertEquals(LocalDateTime.of(2026, 6, 20, 13, 0), sydney.now)
        assertEquals(6.4, sydney.currentUv!!, 0.0)
        assertTrue(sydney.isOtherTimeZone)
        assertFalse(snapshot(SUNNY, MILD, 13).isOtherTimeZone)
        // Same clock, different zone name: nothing to warn about.
        assertFalse(snapshot(SUNNY, MILD, 13, phone = ZoneId.of("Europe/Paris")).isOtherTimeZone)
    }
}
