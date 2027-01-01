package fr.tholeb.standby.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.util.Log
import fr.tholeb.standby.core.HourForecast
import fr.tholeb.standby.core.skyOf
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONException
import org.json.JSONObject

fun Context.hasWeatherAccess() =
    checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** Hourly forecast where the phone is. Without the location permission it never touches the network. */
fun Context.forecast(): Flow<List<HourForecast>> = flow {
    while (true) {
        val fresh = if (hasWeatherAccess()) location()?.let { download(forecastUrl(it.latitude, it.longitude)) } else null
        if (fresh != null) emit(fresh)
        delay(if (fresh != null) 30.minutes else 2.minutes)
    }
}.flowOn(Dispatchers.IO)

@SuppressLint("MissingPermission") // forecast() checks it
private suspend fun Context.location(): Location? {
    val manager = getSystemService(LocationManager::class.java)
    val provider = LocationManager.FUSED_PROVIDER
    if (!manager.hasProvider(provider)) return null
    return suspendCancellableCoroutine { waiting ->
        manager.getCurrentLocation(provider, null, mainExecutor) { waiting.resume(it) }
    } ?: manager.getLastKnownLocation(provider)
}

/** One decimal is about 10 km: enough for the weather, and it tells the service no more than it needs. */
internal fun forecastUrl(latitude: Double, longitude: Double) =
    "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f".format(Locale.ROOT, latitude, longitude) +
        "&hourly=temperature_2m,weather_code,is_day&forecast_days=3&timeformat=unixtime"

private fun download(url: String): List<HourForecast>? = try {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 15_000
    connection.readTimeout = 15_000
    try {
        parseForecast(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
} catch (e: IOException) {
    Log.w("StandBy", "Weather unreachable", e)
    null
} catch (e: JSONException) {
    Log.w("StandBy", "Weather unreadable", e)
    null
}

internal fun parseForecast(json: String): List<HourForecast> {
    val hourly = JSONObject(json).getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val temperatures = hourly.getJSONArray("temperature_2m")
    val codes = hourly.getJSONArray("weather_code")
    val days = hourly.getJSONArray("is_day")
    return (0 until times.length()).filterNot { temperatures.isNull(it) || codes.isNull(it) }.map {
        HourForecast(
            at = Instant.ofEpochSecond(times.getLong(it)),
            celsius = temperatures.getDouble(it).roundToInt(),
            sky = skyOf(codes.getInt(it)),
            day = days.getInt(it) == 1,
        )
    }
}
