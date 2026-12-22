package com.hermes.widgetuv

import com.google.gson.Gson
import com.hermes.widgetuv.data.api.OpenMeteoClient
import com.hermes.widgetuv.data.model.OpenMeteoPlaces
import com.hermes.widgetuv.data.model.OpenMeteoResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoParsingTest {
    private fun forecast(vararg days: String, uv: (Int) -> Double?): OpenMeteoResponse {
        val times = days.flatMap { day -> (0..23).map { "\"%sT%02d:00\"".format(day, it) } }
        val values = days.flatMap { (0..23).map { hour -> uv(hour).toString() } }
        val json = """{"timezone":"Europe/Madrid","hourly":{"time":$times,"uv_index":$values}}"""
        return Gson().fromJson(json, OpenMeteoResponse::class.java)
    }

    @Test fun impossibleUvValuesAreMissingAndNotZero() {
        listOf(-1.0, 26.0, Double.NaN, Double.POSITIVE_INFINITY, null).forEach { assertNull(OpenMeteoClient.validUv(it)) }
        assertEquals(0.0, OpenMeteoClient.validUv(0.0)!!, 0.0)
        assertEquals(14.0, OpenMeteoClient.validUv(14.0)!!, 0.0)
    }

    @Test fun valuesAreRoundedToTheDecimalOnScreen() {
        assertEquals(3.0, OpenMeteoClient.validUv(2.96)!!, 0.0)
        assertEquals(2.9, OpenMeteoClient.validUv(2.94)!!, 0.0)
    }

    @Test fun eachDayGetsItsOwnHours() {
        val result = OpenMeteoClient.parseForecast(forecast("2026-06-20", "2026-06-21") { it / 10.0 })
        assertEquals(listOf("2026-06-20", "2026-06-21"), result.days.map { it.dateIso })
        assertEquals(1.4, result.days[1].hours[14]!!, 0.0)
        assertEquals("Europe/Madrid", result.zoneId)
    }

    @Test fun aMissingDaylightHourMakesTheDayUnusableButNotANightOne() {
        assertThrows(IllegalArgumentException::class.java) {
            OpenMeteoClient.parseForecast(forecast("2026-06-20") { if (it == 13) null else 1.0 })
        }
        assertTrue(OpenMeteoClient.parseForecast(forecast("2026-06-20") { if (it == 2) null else 1.0 }).days[0].isUsable)
    }

    @Test fun anEmptyAnswerIsAnErrorAndNotAForecast() {
        assertThrows(IllegalArgumentException::class.java) {
            OpenMeteoClient.parseForecast(Gson().fromJson("{}", OpenMeteoResponse::class.java))
        }
    }

    @Test fun placesWithoutCoordinatesAreLeftOut() {
        val json = """{"results":[{"name":"Cádiz","admin1":"Andalucía","country":"España","latitude":36.52672,"longitude":-6.2891},
            {"name":"Madrid","admin1":"Madrid","country":"España","latitude":40.4165,"longitude":-3.70256},{"name":"Nada"}]}"""
        val places = OpenMeteoClient.parsePlaces(Gson().fromJson(json, OpenMeteoPlaces::class.java))
        assertEquals(listOf("Andalucía, España", "España"), places.map { it.region })
        assertEquals(36.53, places[0].latitude, 0.0)
        assertTrue(OpenMeteoClient.parsePlaces(Gson().fromJson("{}", OpenMeteoPlaces::class.java)).isEmpty())
        assertFalse(places.any { it.name == "Nada" })
    }
}
