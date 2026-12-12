package com.example.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.data.model.WeatherInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

class WeatherRepository(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    suspend fun fetchWeather(manualCity: String): Result<WeatherInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val (lat, lon, resolvedCity) = resolveLocation(manualCity.trim())

            val urlStr =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto"
            val json = httpGetJson(urlStr)
            val current = json.getJSONObject("current")
            val tempC = current.getDouble("temperature_2m")
            val code = current.optInt("weather_code", 0)
            val isDay = current.optInt("is_day", 1) == 1

            WeatherInfo(
                temperatureCelsius = tempC,
                weatherCode = code,
                isDay = isDay,
                conditionLabel = mapWmoCodeToLabel(code),
                cityName = resolvedCity,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    private suspend fun resolveLocation(trimmedCity: String): Triple<Double, Double, String> {
        if (trimmedCity.isNotEmpty()) return geocodeCityName(trimmedCity)
        if (hasLocationPermission()) {
            val location = obtainDeviceLocation()
            if (location != null) {
                val city = reverseGeocodeCity(location.latitude, location.longitude) ?: "Local"
                return Triple(location.latitude, location.longitude, city)
            }
        }
        // No permission or no GPS fix: infer the city from public IP so weather works unattended.
        return ipGeolocate()
    }

    private fun ipGeolocate(): Triple<Double, Double, String> {
        runCatching {
            val json = httpGetJson("https://ipapi.co/json/")
            val lat = json.optDouble("latitude", Double.NaN)
            val lon = json.optDouble("longitude", Double.NaN)
            if (!lat.isNaN() && !lon.isNaN()) {
                return Triple(lat, lon, json.optString("city", "").ifBlank { "Local" })
            }
        }
        val json = httpGetJson("https://ipinfo.io/json")
        val parts = json.optString("loc", "").split(",")
        check(parts.size == 2) { "IP location unavailable" }
        return Triple(
            parts[0].toDouble(),
            parts[1].toDouble(),
            json.optString("city", "").ifBlank { "Local" },
        )
    }

    private fun geocodeCityName(city: String): Triple<Double, Double, String> {
        val encoded = URLEncoder.encode(city, "UTF-8")
        val json = httpGetJson(
            "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&format=json"
        )
        val results = json.optJSONArray("results")
        if (results == null || results.length() == 0) {
            throw IllegalArgumentException("City \"$city\" not found")
        }
        val first = results.getJSONObject(0)
        val lat = first.getDouble("latitude")
        val lon = first.getDouble("longitude")
        val name = first.optString("name", city).ifBlank { city }
        return Triple(lat, lon, name)
    }

    @SuppressLint("MissingPermission")
    private suspend fun obtainDeviceLocation(): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            return null
        }

        val enabledProviders = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val prioritizedProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            addAll(enabledProviders)
            add(LocationManager.PASSIVE_PROVIDER)
        }.distinct()

        // Fast check: recent last-known location
        val bestLast = prioritizedProviders.mapNotNull { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider) || provider == LocationManager.PASSIVE_PROVIDER) {
                    lm.getLastKnownLocation(provider)
                } else {
                    null
                }
            }.getOrNull()
        }.maxByOrNull { it.time }

        if (bestLast != null && System.currentTimeMillis() - bestLast.time < 3_600_000L) {
            return bestLast
        }

        // Request a fresh single fix with timeout
        for (provider in prioritizedProviders.filter { it != LocationManager.PASSIVE_PROVIDER }) {
            val enabled = runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
            if (!enabled) continue

            val fresh = withTimeoutOrNull(4_500L) {
                suspendCancellableCoroutine { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        LocationManagerCompat.getCurrentLocation(
                            lm,
                            provider,
                            signal,
                            ContextCompat.getMainExecutor(context),
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (fresh != null) return fresh
        }

        return bestLast
    }

    private suspend fun reverseGeocodeCity(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3_000L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            val city = list.firstOrNull()?.let { addr ->
                                addr.locality ?: addr.subAdminArea ?: addr.adminArea
                            }
                            if (cont.isActive) cont.resume(city)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocation(lat, lon, 1)
                list?.firstOrNull()?.let { addr ->
                    addr.locality ?: addr.subAdminArea ?: addr.adminArea
                }
            }.getOrNull()
        }
    }

    private fun httpGetJson(urlString: String): JSONObject {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            require(code in 200..299) { "Weather HTTP $code" }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun mapWmoCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly Clear"
        2 -> "Partly Cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}
