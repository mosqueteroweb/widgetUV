package com.hermes.widgetuv.data.api

import com.google.gson.Gson
import com.hermes.widgetuv.data.model.DayUv
import com.hermes.widgetuv.data.model.OpenMeteoPlaces
import com.hermes.widgetuv.data.model.OpenMeteoResponse
import com.hermes.widgetuv.data.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Hourly UV of the next days and the time zone the hours are in. */
data class DownloadedUv(val days: List<DayUv>, val zoneId: String)

class OpenMeteoClient {
    private val gson = Gson()

    /** Today and the two next days, so a morning without connection still has a forecast. */
    suspend fun fetchUv(lat: Double, lon: Double): Result<DownloadedUv> = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&hourly=uv_index&timezone=auto&forecast_days=3",
                lat,
                lon
            )
            parseForecast(gson.fromJson(download(url), OpenMeteoResponse::class.java))
        }
    }

    suspend fun searchPlaces(name: String, isEnglish: Boolean): Result<List<Place>> = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode(name.trim(), "UTF-8")
            val language = if (isEnglish) "en" else "es"
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$query&count=8&language=$language&format=json"
            parsePlaces(gson.fromJson(download(url), OpenMeteoPlaces::class.java))
        }
    }

    private fun download(address: String): String {
        val conn = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            return conn.inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    // Real answers are a few KB: refuse anything absurdly large.
                    if (out.size() > MAX_RESPONSE_BYTES) throw IOException("Respuesta demasiado grande")
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val MAX_RESPONSE_BYTES = 256 * 1024

        /**
         * The UV index never goes below 0 and has never been recorded above ~25: anything else is a bad value.
         * Rounded to the decimal on screen, so a 2.96 shown as "3,0" is not classified as low.
         */
        fun validUv(value: Double?): Double? =
            value?.takeIf { it.isFinite() && it in 0.0..25.0 }?.let { Math.round(it * 10) / 10.0 }

        internal fun parseForecast(response: OpenMeteoResponse): DownloadedUv {
            val hourly = requireNotNull(response.hourly) { "Sin datos por horas" }
            val times = hourly.time.orEmpty()
            val values = hourly.uv_index.orEmpty()
            // "2026-12-22T09:00": placed by its own date and hour, not by its position in the list.
            val days = times.indices.groupBy { times[it].substringBefore('T') }.map { (date, indices) ->
                val hours = arrayOfNulls<Double>(24)
                for (i in indices) {
                    val hour = times[i].substringAfter('T', "").take(2).toIntOrNull() ?: continue
                    if (hour in 0..23) hours[hour] = validUv(values.getOrNull(i))
                }
                DayUv(date, hours.toList())
            }
            require(days.any { it.isUsable }) { "Previsión incompleta" }
            return DownloadedUv(days, response.timezone.orEmpty())
        }

        internal fun parsePlaces(response: OpenMeteoPlaces): List<Place> =
            response.results.orEmpty().mapNotNull { result ->
                val name = result.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val lat = result.latitude?.takeIf { it in -90.0..90.0 } ?: return@mapNotNull null
                val lon = result.longitude?.takeIf { it in -180.0..180.0 } ?: return@mapNotNull null
                val region = listOfNotNull(result.admin1, result.country)
                    .filter { it.isNotBlank() && it != name }.distinct().joinToString(", ")
                Place(name, region, Math.round(lat * 100) / 100.0, Math.round(lon * 100) / 100.0)
            }.distinct()
    }
}
