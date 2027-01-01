package fr.tholeb.standby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.tholeb.standby.R
import fr.tholeb.standby.core.hands
import fr.tholeb.standby.core.offsetLabel
import fr.tholeb.standby.core.sunHeight
import fr.tholeb.standby.data.ClockStyle
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

@Composable
fun Clock(style: ClockStyle, now: ZonedDateTime, accent: Color) = when (style) {
    ClockStyle.Digital -> DigitalClock(now, accent)
    ClockStyle.Analog -> Dial(now.toLocalTime(), accent, Modifier.fillMaxSize().burnInShift(now).padding(20.dp))
    ClockStyle.Solar -> SolarClock(now)
    ClockStyle.Float -> FloatClock(now, accent)
    ClockStyle.World -> WorldClock(now, accent)
}

@Composable
private fun DigitalClock(now: ZonedDateTime, accent: Color) {
    val format = timeFormat()
    BoxWithConstraints(Modifier.fillMaxSize().burnInShift(now), Alignment.Center) {
        Label(format.time(now), minOf(maxHeight * .86f, maxWidth * .34f), color = accent, weight = FontWeight.Black)
        Label(format.date(now, "EEEEdMMMM"), maxHeight * .06f, Modifier.align(Alignment.TopCenter).padding(top = 20.dp), Dim)
    }
}

/** Oversized digits that overlap, each in its own tint. */
@Composable
private fun FloatClock(now: ZonedDateTime, accent: Color) {
    val digits = timeFormat().time(now).filter(Char::isDigit)
    BoxWithConstraints(Modifier.fillMaxSize().burnInShift(now), Alignment.Center) {
        val size = minOf(maxHeight * .95f, maxWidth * .42f)
        Row(horizontalArrangement = Arrangement.spacedBy(size * -.09f)) {
            digits.forEachIndexed { i, digit ->
                val up = i % 2 == 0
                Label(
                    "$digit",
                    size,
                    Modifier.offset(y = size * if (up) -.04f else .04f).rotate(if (up) -5f else 4f),
                    color = lerp(accent, if (up) Color.White else Color(0xFFB0206A), i * .14f).copy(alpha = .86f),
                    weight = FontWeight.Black,
                )
            }
        }
    }
}

private val Night = Color(0xFF060A1E) to Color(0xFF14204A)
private val Dusk = Color(0xFF2B2A66) to Color(0xFFF08A4B)
private val Day = Color(0xFF1767C2) to Color(0xFF7CC4F5)

private fun sky(height: Float): List<Color> {
    val (from, to) = if (height < 0) Dusk to Night else Dusk to Day
    val amount = (abs(height) * 2.5f).coerceAtMost(1f)
    return listOf(lerp(from.first, to.first, amount), lerp(from.second, to.second, amount))
}

@Composable
private fun SolarClock(now: ZonedDateTime) {
    val format = timeFormat()
    val time = now.toLocalTime()
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(sky(sunHeight(time))))) {
        val unit = maxHeight
        Canvas(Modifier.fillMaxSize()) { drawSunPath(time) }
        Column(Modifier.burnInShift(now).padding(start = 40.dp, top = 28.dp)) {
            Label(format.time(now), unit * .3f)
            Label(format.date(now, "EEEEdMMMM"), unit * .06f, color = Color.White.copy(alpha = .8f))
        }
    }
}

private fun DrawScope.drawSunPath(time: LocalTime) {
    val horizon = size.height * .68f
    fun point(at: LocalTime) =
        Offset(size.width * at.toSecondOfDay() / 86_400f, horizon - sunHeight(at) * size.height * .2f)

    val path = Path().apply {
        for (minute in 0 until 1_440 step 10) point(LocalTime.ofSecondOfDay(minute * 60L)).let {
            if (minute == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y)
        }
        lineTo(size.width, point(LocalTime.MIDNIGHT).y)
    }
    drawRect(Color.Black.copy(alpha = .22f), Offset(0f, horizon), Size(size.width, size.height - horizon))
    drawPath(path, Color.White.copy(alpha = .35f), style = Stroke(3.dp.toPx()))
    val sun = point(time)
    val glow = 60.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .6f), Color.Transparent), sun, glow), glow, sun)
    drawCircle(Color.White, 12.dp.toPx(), sun)
}

private class City(val name: Int, zone: String) {
    val zone: ZoneId = ZoneId.of(zone)
}

private val cities = listOf(
    City(R.string.city_new_york, "America/New_York"),
    City(R.string.city_london, "Europe/London"),
    City(R.string.city_tokyo, "Asia/Tokyo"),
    City(R.string.city_sydney, "Australia/Sydney"),
)

@Composable
private fun WorldClock(now: ZonedDateTime, accent: Color) {
    val format = timeFormat()
    BoxWithConstraints(Modifier.fillMaxSize().burnInShift(now).padding(horizontal = 24.dp), Alignment.Center) {
        val unit = maxHeight
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp)) {
            cities.forEach { city ->
                val local = now.withZoneSameInstant(city.zone)
                val day = sunHeight(local.toLocalTime()) > 0
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.aspectRatio(1f).background(if (day) Color(0xFFF2F2F5) else Color(0xFF1C1C20), CircleShape)) {
                        Dial(
                            local.toLocalTime(), accent, Modifier.fillMaxSize().padding(6.dp),
                            ink = if (day) Color.Black else Color.White, squareness = 2f,
                        )
                    }
                    Label(stringResource(city.name), unit * .065f, Modifier.padding(top = 14.dp))
                    Label("${format.time(local)}  ${offsetLabel(now, city.zone)}".trim(), unit * .055f, color = Dim)
                }
            }
        }
    }
}

/** Analog face that fills its box. [squareness] 2 is an ellipse; higher values hug the corners. */
@Composable
fun Dial(time: LocalTime, accent: Color, modifier: Modifier, ink: Color = Color.White, squareness: Float = 5f) {
    BoxWithConstraints(modifier, Alignment.Center) {
        val (halfWidth, halfHeight) = maxWidth / 2 to maxHeight / 2
        val small = minOf(halfWidth, halfHeight)
        Canvas(Modifier.fillMaxSize()) {
            drawTicks(ink, squareness)
            drawHands(time, accent, ink)
        }
        for (hour in listOf(12, 3, 6, 9)) {
            val (x, y) = direction(hour * 30f)
            Label(
                "$hour", small * .24f, color = ink,
                modifier = Modifier.offset((halfWidth - small * .3f) * x, (halfHeight - small * .3f) * y),
            )
        }
    }
}

private fun direction(degrees: Float): Offset {
    val angle = degrees * PI.toFloat() / 180f
    return Offset(sin(angle), -cos(angle))
}

private fun DrawScope.drawTicks(ink: Color, squareness: Float) {
    val small = size.minDimension / 2
    for (minute in 0 until 60) {
        val major = minute % 5 == 0
        val way = direction(minute * 6f)
        val edge = (abs(way.x / (size.width / 2)).pow(squareness) + abs(way.y / (size.height / 2)).pow(squareness))
            .pow(-1 / squareness)
        drawLine(
            ink.copy(alpha = if (major) 1f else .35f),
            center + way * (edge - small * .02f),
            center + way * (edge - small * if (major) .12f else .08f),
            small * if (major) .022f else .014f,
            StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawHands(time: LocalTime, accent: Color, ink: Color) {
    val small = size.minDimension / 2
    val hands = hands(time)
    fun hand(degrees: Float, from: Float, to: Float, width: Float, color: Color) {
        val way = direction(degrees)
        drawLine(color, center + way * (small * from), center + way * (small * to), small * width, StrokeCap.Round)
    }
    for ((degrees, length) in listOf(hands.hour to .46f, hands.minute to .76f)) {
        hand(degrees, 0f, length, .03f, ink)
        hand(degrees, .14f, length, .075f, ink)
    }
    hand(hands.second, -.14f, .84f, .016f, accent)
    drawCircle(accent, small * .04f)
}
