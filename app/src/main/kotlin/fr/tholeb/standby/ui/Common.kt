package fr.tholeb.standby.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import fr.tholeb.standby.R
import fr.tholeb.standby.core.burnInShift
import fr.tholeb.standby.data.Settings
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val Nunito = FontFamily(
    Font(R.font.nunito_light, FontWeight.Light),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_black, FontWeight.Black),
)

val Dim = Color(0xFF98989F)

/** What [Dim] is on black, for text on a coloured sky. */
val Faded = Color.White.copy(alpha = .8f)
val Card = Color(0xFF161618)
val Settings.color get() = Color(accent.argb ?: customColor)
fun Settings.withCustom(color: Color) = copy(customColor = color.toArgb().toLong() and 0xFFFFFFFF)

/** Nudges whatever stays on screen every minute, to spare the OLED panel. Backgrounds do not need it. */
fun Modifier.burnInShift(now: ZonedDateTime): Modifier {
    val (x, y) = burnInShift(now.toEpochSecond() / 60, reach = 3)
    return offset((x * 2).dp, (y * 2).dp)
}

/** Text sized by the screen, not by the system font scale: it is read from across the room. */
@Composable
fun Label(
    text: String,
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    weight: FontWeight = FontWeight.Bold,
    align: TextAlign = TextAlign.Start,
    lines: Int = 1,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = with(LocalDensity.current) { size.toSp() },
            fontFamily = Nunito,
            fontWeight = weight,
            fontFeatureSettings = "tnum",
            textAlign = align,
            lineHeight = 1.15.em,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        ),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Formats with the phone's language and 12/24-hour setting. */
class TimeFormat(private val locale: Locale, is24Hour: Boolean) {
    private val clock = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)

    fun time(at: ZonedDateTime): String = clock.format(at)

    fun date(at: ZonedDateTime, skeleton: String): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(at)
            .replaceFirstChar { it.titlecase(locale) }
}

@Composable
@ReadOnlyComposable
fun timeFormat() =
    TimeFormat(LocalConfiguration.current.locales[0], DateFormat.is24HourFormat(LocalContext.current))
