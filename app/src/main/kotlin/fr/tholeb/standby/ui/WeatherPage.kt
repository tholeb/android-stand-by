package fr.tholeb.standby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.tholeb.standby.R
import fr.tholeb.standby.core.Sky
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.core.WeatherGap
import fr.tholeb.standby.core.from
import java.time.ZonedDateTime

private const val NEXT_HOURS = 6

@Composable
fun WeatherPage(now: ZonedDateTime, weather: Weather) {
    val format = timeFormat()
    val hours = weather.hours.from(now.toInstant())
    BoxWithConstraints(Modifier.fillMaxSize().burnInShift(now).padding(32.dp), Alignment.Center) {
        val unit = maxHeight / 100
        val current = hours.firstOrNull()
        if (current == null) {
            Label(stringResource(weather.gap.label), unit * 7, color = Dim, align = TextAlign.Center, lines = 2)
            return@BoxWithConstraints
        }
        Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(unit * 8), Alignment.CenterVertically) {
                SkyIcon(current.sky, current.day, unit * 44)
                Label("${current.celsius}°", unit * 46, weight = FontWeight.Black)
                Column {
                    Label(format.time(now), unit * 14)
                    Label(stringResource(current.sky.label), unit * 9, color = Dim)
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                hours.drop(1).take(NEXT_HOURS).forEach { hour ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(format.time(hour.at.atZone(now.zone)), unit * 7, color = Dim)
                        SkyIcon(hour.sky, hour.day, unit * 14)
                        Label("${hour.celsius}°", unit * 9)
                    }
                }
            }
        }
    }
}

private val WeatherGap.label
    get() = when (this) {
        WeatherGap.Searching -> R.string.weather_searching
        WeatherGap.NotAllowed -> R.string.weather_not_allowed
        WeatherGap.LocationOff -> R.string.weather_location_off
        WeatherGap.NoLocation -> R.string.weather_no_location
        WeatherGap.Unreachable -> R.string.weather_unreachable
    }

private val Sky.label
    get() = when (this) {
        Sky.Clear -> R.string.sky_clear
        Sky.PartlyCloudy -> R.string.sky_partly_cloudy
        Sky.Cloudy -> R.string.sky_cloudy
        Sky.Fog -> R.string.sky_fog
        Sky.Rain -> R.string.sky_rain
        Sky.Snow -> R.string.sky_snow
        Sky.Storm -> R.string.sky_storm
    }

private val Sun = Color(0xFFFFD60A)
private val Moon = Color(0xFFE5E5F0)
private val Cloud = Color(0xFFC7CCD6)
private val Water = Color(0xFF64B5FF)

@Composable
private fun SkyIcon(sky: Sky, day: Boolean, size: Dp) = Canvas(Modifier.size(size)) {
    when (sky) {
        Sky.Clear -> drawSunOrMoon(day)
        Sky.PartlyCloudy -> {
            withTransform({ scale(.7f, .7f, Offset(this.size.width, 0f)) }) { drawSunOrMoon(day) }
            drawCloud()
        }
        Sky.Cloudy -> drawCloud()
        Sky.Fog -> for (line in 0..3) drawStroke(Cloud, .14f, .3f + line * .14f, .86f, .3f + line * .14f)
        Sky.Rain -> {
            drawCloud()
            for (x in listOf(.32f, .52f, .72f)) drawStroke(Water, x, .78f, x - .06f, .94f)
        }
        Sky.Snow -> {
            drawCloud()
            for (x in listOf(.3f, .5f, .7f)) drawCircle(Color.White, this.size.width * .04f, at(x, .87f))
        }
        Sky.Storm -> {
            drawCloud()
            drawStroke(Sun, .54f, .72f, .44f, .85f)
            drawStroke(Sun, .44f, .85f, .56f, .85f)
            drawStroke(Sun, .56f, .85f, .46f, .98f)
        }
    }
}

private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.drawStroke(color: Color, fromX: Float, fromY: Float, toX: Float, toY: Float) =
    drawLine(color, at(fromX, fromY), at(toX, toY), size.width * .06f, StrokeCap.Round)

private fun DrawScope.drawSunOrMoon(day: Boolean) {
    if (day) {
        drawCircle(Sun, size.width * .22f)
        for (ray in 0 until 8) rotate(ray * 45f) { drawStroke(Sun, .5f, .1f, .5f, .17f) }
    } else {
        val disc = Path().apply { addOval(Rect(center, size.width * .34f)) }
        val shadow = Path().apply { addOval(Rect(at(.66f, .38f), size.width * .3f)) }
        drawPath(Path.combine(PathOperation.Difference, disc, shadow), Moon)
    }
}

private fun DrawScope.drawCloud() {
    drawCircle(Cloud, size.width * .2f, at(.44f, .44f))
    drawCircle(Cloud, size.width * .15f, at(.66f, .5f))
    drawRoundRect(Cloud, at(.12f, .46f), Size(size.width * .76f, size.height * .22f), CornerRadius(size.width * .11f))
}
