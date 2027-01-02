package fr.tholeb.standby

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.applyCanvas
import fr.tholeb.standby.core.HourForecast
import fr.tholeb.standby.core.Notice
import fr.tholeb.standby.core.Sky
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.data.AgendaEvent
import fr.tholeb.standby.data.Battery
import fr.tholeb.standby.data.NowPlaying
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.StandbyUi
import java.time.ZoneId
import java.time.ZonedDateTime

private val now = ZonedDateTime.of(2027, 1, 1, 10, 9, 36, 0, ZoneId.of("Europe/Paris"))

private fun gradient(width: Int, height: Int, vararg colors: Int): ImageBitmap = createBitmap(width, height).applyCanvas {
    val shader = LinearGradient(0f, 0f, width * .3f, height.toFloat(), colors, null, Shader.TileMode.CLAMP)
    drawPaint(Paint().apply { this.shader = shader })
}.asImageBitmap()

private val sunset = intArrayOf(0xFF1B2A6B.toInt(), 0xFFB5446E.toInt(), 0xFFFFB25B.toInt())

fun sampleUi(settings: Settings = Settings()) = StandbyUi(
    now = now,
    settings = settings,
    weather = Weather(listOf(Sky.PartlyCloudy, Sky.Clear, Sky.Cloudy, Sky.Rain, Sky.Storm, Sky.Snow, Sky.Fog).mapIndexed { i, sky ->
        HourForecast(now.withMinute(0).withSecond(0).plusHours(i.toLong()).toInstant(), 7 - i, sky, day = i < 6)
    }),
    battery = Battery(72, charging = true),
    alarm = now.plusDays(1).withHour(7).withMinute(30),
    agenda = listOf(
        AgendaEvent("Family lunch", now.withHour(12).withMinute(30), allDay = false, argb = 0xFF64B5FF.toInt()),
        AgendaEvent("Dentist", now.plusDays(1).withHour(9).withMinute(0), allDay = false, argb = 0xFFFF6482.toInt()),
    ),
    media = NowPlaying("Clair de lune", "Claude Debussy", playing = true, art = gradient(300, 300, *sunset)) {},
    photo = gradient(1600, 740, *sunset),
)

fun sampleNotice() = IncomingNotice(
    Notice("k", "Messages", "Léa", "See you at 6?", public = false),
    icon = gradient(128, 128, 0xFF34C759.toInt(), 0xFF1E8E3E.toInt()),
)
