package fr.tholeb.standby

import fr.tholeb.standby.core.Countdown

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import fr.tholeb.standby.core.Sky
import fr.tholeb.standby.core.Update
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.core.WeatherGap
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.ClockStyle
import fr.tholeb.standby.data.LeftWidget
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.RightWidget
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.Access
import fr.tholeb.standby.ui.SettingsActions
import fr.tholeb.standby.ui.SettingsScreen
import fr.tholeb.standby.ui.StandbyActions
import fr.tholeb.standby.ui.StandbyScreen
import fr.tholeb.standby.ui.StandbyUi
import fr.tholeb.standby.ui.WeatherPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** `./gradlew recordRoborazziDebug` refreshes docs/screenshots, `verifyRoborazziDebug` compares with it. */
@RunWith(RobolectricTestRunner::class)
class ScreenshotTest {
    private fun shoot(name: String, content: @Composable () -> Unit) =
        captureRoboImage("../docs/screenshots/$name.png") { content() }

    private fun standby(name: String, ui: StandbyUi) = shoot(name) { StandbyScreen(ui, StandbyActions()) }

    private fun clock(style: ClockStyle, accent: Accent = Accent.Orange) =
        standby("clock-${style.name.lowercase()}", sampleUi(Settings(page = Page.Clocks, clock = style, accent = accent)))

    @Test fun digital() = clock(ClockStyle.Digital)
    @Test fun analog() = clock(ClockStyle.Analog)
    @Test fun solar() = clock(ClockStyle.Solar)
    @Test fun float() = clock(ClockStyle.Float, Accent.Rose)
    @Test fun world() = clock(ClockStyle.World)

    @Test fun widgets() = standby("widgets", sampleUi())

    @Test fun alarmAndAgenda() =
        standby("widgets-alarm-agenda", sampleUi(Settings(left = LeftWidget.Alarm, right = RightWidget.Agenda)))

    @Test fun batteryAndMedia() =
        standby("widgets-battery-media", sampleUi(Settings(left = LeftWidget.Battery, right = RightWidget.Media)))

    @Test fun weather() = standby("weather", sampleUi(Settings(page = Page.Weather)))

    /** Every sky, by day then by night. */
    @Test
    @Config(qualifiers = "en-rGB-w832dp-h1400dp-port-mdpi")
    fun weatherSkies() = shoot("weather-skies") {
        val ui = sampleUi()
        val next = ui.weather.hours.drop(1)
        Column {
            for (sky in Sky.entries) Row(Modifier.weight(1f)) {
                for (day in listOf(true, false)) Box(Modifier.weight(1f)) {
                    WeatherPage(ui.now, Weather(listOf(ui.weather.hours.first().copy(sky = sky, day = day)) + next))
                }
            }
        }
    }

    @Test fun weatherMissing() =
        standby("weather-missing", sampleUi(Settings(page = Page.Weather)).copy(weather = Weather(gap = WeatherGap.LocationOff)))

    @Test fun photo() = standby("photo", sampleUi(Settings(page = Page.Photos)))
    @Test fun night() = standby("night", sampleUi().copy(night = true))
    @Test fun timer() = standby("timer", sampleUi().run { copy(timers = listOf(Countdown.Until(now.toInstant().plusSeconds(299)))) })
    @Test fun sunrise() = standby("sunrise", sampleUi().run { copy(now = alarm!!.minusMinutes(4), sunrise = .75f) })
    @Test fun notice() = standby("notice", sampleUi().copy(incoming = sampleNotice()))

    @Test
    @Config(qualifiers = "en-rGB-w384dp-h1800dp-port-night-xhdpi")
    fun settings() = shoot("settings") {
        SettingsScreen(Settings(autoStart = true), setOf(Access.Overlay, Access.Battery), SettingsActions())
    }

    @Test
    @Config(qualifiers = "en-rGB-w384dp-h640dp-port-night-xhdpi")
    fun update() = shoot("settings-update") {
        val update = Update.Available("1.1.0", "")
        SettingsScreen(Settings(autoStart = true), setOf(Access.Overlay, Access.Battery), SettingsActions(), "1.0.0", update)
    }

    @Test
    @Config(qualifiers = "en-rGB-w384dp-h1100dp-port-night-xhdpi")
    fun customColor() = shoot("settings-color") {
        SettingsScreen(Settings(accent = Accent.Custom), emptySet(), SettingsActions())
    }
}
