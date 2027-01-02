package fr.tholeb.standby.core

import java.time.Duration
import java.time.Instant

enum class Sky { Clear, PartlyCloudy, Cloudy, Fog, Rain, Snow, Storm }

/** Reads a WMO weather code, as weather services report it. Unknown codes count as cloudy. */
fun skyOf(wmoCode: Int): Sky = when (wmoCode) {
    0, 1 -> Sky.Clear
    2 -> Sky.PartlyCloudy
    45, 48 -> Sky.Fog
    in 51..67, in 80..82 -> Sky.Rain
    in 71..77, 85, 86 -> Sky.Snow
    in 95..99 -> Sky.Storm
    else -> Sky.Cloudy
}

data class HourForecast(val at: Instant, val celsius: Int, val sky: Sky, val day: Boolean)

/** The hour under way, then the next ones. Empty once the forecast is too old to cover [now]. */
fun List<HourForecast>.from(now: Instant): List<HourForecast> = dropWhile { it.at + Duration.ofHours(1) <= now }

/** Why there may be no forecast to show. */
enum class WeatherGap { Searching, NotAllowed, LocationOff, NoLocation, Unreachable }

/** The last forecast received, if any, and the [gap] that explains a missing one. */
data class Weather(val hours: List<HourForecast> = emptyList(), val gap: WeatherGap = WeatherGap.Searching)
