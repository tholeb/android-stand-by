package fr.tholeb.standby.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.util.Log
import fr.tholeb.standby.core.HourForecast
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.core.WeatherGap
import fr.tholeb.standby.core.skyOf
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.ZERO
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

fun Context.hasWeatherAccess() =
    checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

private val FRESH = 30.minutes
private val RETRY = 5.minutes
private val RECENT = 1.hours

/** The forecast where the phone is, kept from one opening to the next. Without the permission it never touches the network. */
class WeatherStore(
    private val context: Context,
    private val download: suspend (url: String) -> List<HourForecast>? = ::download,
) {
    private val _state = MutableStateFlow(Weather())
    val state = _state.asStateFlow()
    private var receivedAt: Long? = null

    /** Runs while the weather may be looked at. */
    suspend fun keepFresh() {
        while (true) {
            val left = receivedAt?.let { FRESH - (SystemClock.elapsedRealtime() - it).milliseconds } ?: ZERO
            delay(left)
            if (!refresh()) delay(RETRY)
        }
    }

    /** True when a new forecast came in. */
    internal suspend fun refresh(): Boolean {
        val manager = context.getSystemService(LocationManager::class.java)
        if (!context.hasWeatherAccess()) return missing(WeatherGap.NotAllowed)
        if (!manager.isLocationEnabled) return missing(WeatherGap.LocationOff)
        missing(WeatherGap.Searching)
        val place = manager.place(context) ?: return missing(WeatherGap.NoLocation)
        val hours = download(forecastUrl(place.latitude, place.longitude)) ?: return missing(WeatherGap.Unreachable)
        _state.value = Weather(hours)
        receivedAt = SystemClock.elapsedRealtime()
        return true
    }

    private fun missing(gap: WeatherGap): Boolean {
        _state.update { it.copy(gap = gap) }
        return false
    }
}

/** Where the phone is, or was within the hour: finding out anew can take half a minute, and weather changes slowly. */
@SuppressLint("MissingPermission") // refresh() checks it
private suspend fun LocationManager.place(context: Context): Location? {
    val provider = LocationManager.FUSED_PROVIDER
    if (!hasProvider(provider)) return null
    val last = getLastKnownLocation(provider)
    if (last != null && last.elapsedRealtimeAgeMillis.milliseconds < RECENT) return last
    return suspendCancellableCoroutine { waiting ->
        getCurrentLocation(provider, null, context.mainExecutor) { waiting.resume(it) }
    } ?: last
}

/** One decimal is about 10 km: enough for the weather, and it tells the service no more than it needs. */
internal fun forecastUrl(latitude: Double, longitude: Double) =
    "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f".format(Locale.ROOT, latitude, longitude) +
        "&hourly=temperature_2m,weather_code,is_day&forecast_days=3&timeformat=unixtime"

private suspend fun download(url: String): List<HourForecast>? = withContext(Dispatchers.IO) {
    try {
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
