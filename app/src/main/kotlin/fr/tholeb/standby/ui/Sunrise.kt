package fr.tholeb.standby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.tholeb.standby.R
import java.time.ZonedDateTime

private class Dawn(val at: Float, val top: Color, val horizon: Color)

/** From here on, dark ink reads better than light ink. */
private const val BRIGHT = .65f

private val dawns = listOf(
    Dawn(0f, Color(0xFF0D0302), Color(0xFF1F0805)),
    Dawn(.35f, Color(0xFF3A0F0A), Color(0xFF7A2A10)),
    Dawn(BRIGHT, Color(0xFFA8502A), Color(0xFFD0702E)),
    Dawn(1f, Color(0xFFFFB45A), Color(0xFFFFE3B0)),
)

/** From the top of the sky to the horizon. */
internal fun dawnColors(risen: Float): List<Color> {
    val (from, to) = dawns.zipWithNext().first { (_, to) -> risen <= to.at }
    val amount = (risen - from.at) / (to.at - from.at)
    return listOf(lerp(from.top, to.top, amount), lerp(from.horizon, to.horizon, amount))
}

/** Dark on a bright sky, light on a dark one. */
internal fun inkOn(risen: Float): Color = if (risen < BRIGHT) Color.White else Color(0xFF2A0E00)

/** Covers everything else while the sun is rising, until touched. */
@Composable
fun Sunrise(risen: Float, now: ZonedDateTime, alarm: ZonedDateTime?, onTouch: () -> Unit) {
    val format = timeFormat()
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(dawnColors(risen)))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTouch),
        Alignment.CenterStart,
    ) {
        val unit = maxHeight / 100
        Canvas(Modifier.fillMaxSize()) {
            val sun = Offset(size.width * .8f, size.height * (1.15f - .7f * risen))
            val glow = size.height * .45f
            drawCircle(Brush.radialGradient(listOf(Color(0x99FFE9C0), Color.Transparent), sun, glow), glow, sun)
            drawCircle(Color(0xFFFFF1D6), size.height * .14f, sun)
        }
        Column(Modifier.burnInShift(now).padding(start = 40.dp)) {
            Label(format.time(now), unit * 44, color = inkOn(risen), weight = FontWeight.Black)
            val hint = if (risen < 1f && alarm != null) stringResource(R.string.alarm_at, format.time(alarm)) else format.date(now, "EEEEdMMMM")
            Label(hint, unit * 9, color = inkOn(risen))
        }
    }
}
