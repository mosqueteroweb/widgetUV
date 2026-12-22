package com.hermes.widgetuv.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.hermes.widgetuv.data.model.LocationSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val source: LocationSource = LocationSource.CURRENT
)

/** Why the phone could not be located. */
enum class LocationProblem { NO_PERMISSION, TURNED_OFF, NOT_FOUND }

class LocationHelper(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    // Fallback default coordinates (Madrid, Spain)
    val defaultLocation = GeoCoordinates(40.4168, -3.7038, "Madrid", LocationSource.DEFAULT)

    /** What the user has to change for the phone to be located, or null when nothing is in the way. */
    fun obstacle(): LocationProblem? {
        if (!hasLocationPermission()) return LocationProblem.NO_PERMISSION
        val isOn = locationManager?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false
        return if (isOn) null else LocationProblem.TURNED_OFF
    }

    private fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    /** Only with the app on screen: Android gives no location in the background. */
    suspend fun getCurrentLocation(): GeoCoordinates {
        val location = (if (obstacle() == null) locate() else null) ?: return getSavedOrDefault()
        // Rounded to ~1 km before it is stored or sent to Open-Meteo / BigDataCloud: UV does not change within a town.
        val lat = toKilometre(location.latitude)
        val lon = toKilometre(location.longitude)
        val coords = GeoCoordinates(lat, lon, getProvinceName(lat, lon))
        saveCustomLocation(coords.latitude, coords.longitude, coords.label)
        return coords
    }

    /**
     * A position the phone already has is good enough if it is recent. Otherwise a new one is requested and,
     * if it does not come in time (usual indoors), the known one is used while it is from the last few hours.
     */
    private suspend fun locate(): Location? {
        val known = lastKnown()
        if (known != null && known.ageMillis() <= RECENT_MILLIS) return known
        return requestNew() ?: known?.takeIf { it.ageMillis() <= USABLE_MILLIS }
    }

    /** The newest of what Google Play services and Android itself remember. */
    @SuppressLint("MissingPermission")
    private suspend fun lastKnown(): Location? {
        val fromGoogle = orNull(2_000) { fusedClient.lastLocation.await() }
        val fromAndroid = locationManager?.let { manager ->
            manager.allProviders.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        }.orEmpty()
        return (fromAndroid + listOfNotNull(fromGoogle)).minByOrNull { it.ageMillis() }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestNew(): Location? {
        val cancellation = CancellationTokenSource()
        return try {
            orNull(REQUEST_MILLIS) {
                fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellation.token).await()
            }
        } finally {
            cancellation.cancel()
        }
    }

    /** Null when it fails or takes longer than [millis]; leaving the screen still cancels it. */
    private suspend fun <T> orNull(millis: Long, block: suspend () -> T?): T? = try {
        withTimeoutOrNull(millis) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun Location.ageMillis(): Long =
        (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos).coerceAtLeast(0) / 1_000_000

    suspend fun getProvinceName(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        // 1. Try Android Native Geocoder
        try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale("es", "ES"))
                val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    var resultList: List<Address>? = null
                    val lock = Object()
                    var isDone = false
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            resultList = addresses
                            synchronized(lock) {
                                isDone = true
                                lock.notifyAll()
                            }
                        }
                        override fun onError(errorMessage: String?) {
                            synchronized(lock) {
                                isDone = true
                                lock.notifyAll()
                            }
                        }
                    })
                    synchronized(lock) {
                        if (!isDone) {
                            lock.wait(2500)
                        }
                    }
                    resultList
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)
                }

                val address = addresses?.firstOrNull()
                if (address != null) {
                    val subAdmin = address.subAdminArea // Province in Spain (e.g. "Madrid", "Sevilla", "Barcelona")
                    val locality = address.locality
                    val admin = address.adminArea

                    val resolved = when {
                        !subAdmin.isNullOrBlank() -> subAdmin
                        !locality.isNullOrBlank() -> locality
                        !admin.isNullOrBlank() -> admin
                        else -> null
                    }
                    if (!resolved.isNullOrBlank()) {
                        return@withContext resolved
                    }
                }
            }
        } catch (e: Exception) {
            // Fallback to HTTP reverse geocoder
        }

        // 2. HTTP Reverse Geocoder Fallback (BigDataCloud Free Client API)
        try {
            val urlString = String.format(
                Locale.US,
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.2f&longitude=%.2f&localityLanguage=es",
                lat,
                lon
            )
            val url = URL(urlString)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode == 200) {
                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val jsonStr = reader.readText()
                reader.close()
                val json = JSONObject(jsonStr)

                val principalSubdivision = json.optString("principalSubdivision", "")
                val city = json.optString("city", "")
                val locality = json.optString("locality", "")

                val result = when {
                    principalSubdivision.isNotBlank() -> principalSubdivision
                    city.isNotBlank() -> city
                    locality.isNotBlank() -> locality
                    else -> ""
                }
                if (result.isNotBlank()) {
                    return@withContext result
                }
            }
        } catch (e: Exception) {
            // Ignore fallback failure
        }

        return@withContext "Ubicación actual"
    }

    private fun toKilometre(value: Double): Double = Math.round(value * 100.0) / 100.0

    /** The last place found, or Madrid, without asking the phone. */
    fun getSavedOrDefault(): GeoCoordinates {
        val prefs = context.getSharedPreferences("widget_uv_prefs", Context.MODE_PRIVATE)
        val lat = prefs.getFloat("custom_lat", defaultLocation.latitude.toFloat()).toDouble()
        val lon = prefs.getFloat("custom_lon", defaultLocation.longitude.toFloat()).toDouble()
        val label = prefs.getString("custom_label", defaultLocation.label) ?: defaultLocation.label
        val source = if (prefs.contains("custom_lat")) LocationSource.SAVED else LocationSource.DEFAULT
        return GeoCoordinates(lat, lon, label, source)
    }

    fun saveCustomLocation(lat: Double, lon: Double, label: String) {
        val prefs = context.getSharedPreferences("widget_uv_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putFloat("custom_lat", lat.toFloat())
            .putFloat("custom_lon", lon.toFloat())
            .putString("custom_label", label)
            .apply()
    }

    private companion object {
        const val RECENT_MILLIS = 10 * 60_000L
        const val USABLE_MILLIS = 6 * 60 * 60_000L
        const val REQUEST_MILLIS = 10_000L
    }
}
