package com.hermes.widgetuv.data.repository

import android.content.Context
import com.google.gson.Gson
import com.hermes.widgetuv.data.api.OpenMeteoClient
import com.hermes.widgetuv.data.location.GeoCoordinates
import com.hermes.widgetuv.data.location.LocationHelper
import com.hermes.widgetuv.data.location.PlaceStore
import com.hermes.widgetuv.data.model.LocationSource
import com.hermes.widgetuv.data.model.Place
import com.hermes.widgetuv.data.model.UvForecast
import com.hermes.widgetuv.data.model.UvSnapshot

class UvRepository(context: Context) {
    private val client = OpenMeteoClient()
    private val locationHelper = LocationHelper(context)
    private val places = PlaceStore(context)
    private val prefs = context.getSharedPreferences("widget_uv_forecast_cache", Context.MODE_PRIVATE)
    private val gson = Gson()

    /** What the cache says right now, without location or network. */
    fun snapshot(): UvSnapshot {
        val chosen = places.chosen
        return UvSnapshot.of(readForecast(chosen), fallbackPlace = chosen?.name.orEmpty())
    }

    suspend fun downloadIfMissing() {
        if (!snapshot().hasData) sync()
    }

    /** Locates (unless a town was chosen) and downloads. False when it could not: the old forecast stays. */
    suspend fun sync(): Boolean {
        val chosen = places.chosen
        val target = chosen?.let { GeoCoordinates(it.latitude, it.longitude, it.name, LocationSource.MANUAL) }
            ?: locationHelper.getCurrentLocation()
        val downloaded = client.fetchUv(target.latitude, target.longitude).getOrNull() ?: return false
        // The place was changed meanwhile: this forecast is no longer the one wanted.
        if (places.chosen != chosen) return false

        val forecast = UvForecast(
            days = downloaded.days,
            placeName = target.label,
            latitude = target.latitude,
            longitude = target.longitude,
            zoneId = downloaded.zoneId,
            source = target.source,
            downloadedAt = System.currentTimeMillis()
        )
        prefs.edit().remove(OLD_KEY).putString(KEY, gson.toJson(forecast)).apply()
        return true
    }

    /** Ignores a forecast for another place than the one chosen, so it is never shown under its name. */
    private fun readForecast(chosen: Place?): UvForecast? {
        val forecast = prefs.getString(KEY, null)
            ?.let { runCatching { gson.fromJson(it, UvForecast::class.java) }.getOrNull() } ?: return null
        val matches = if (chosen == null) {
            forecast.source != LocationSource.MANUAL
        } else {
            forecast.source == LocationSource.MANUAL &&
                forecast.latitude == chosen.latitude && forecast.longitude == chosen.longitude
        }
        return forecast.takeIf { matches }
    }

    private companion object {
        const val KEY = "forecast_v3"
        const val OLD_KEY = "day_forecast_v2"
    }
}
