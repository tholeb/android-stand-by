package fr.tholeb.standby

import android.content.Context
import androidx.core.content.edit
import fr.tholeb.standby.core.HourForecast
import fr.tholeb.standby.core.NightMode
import fr.tholeb.standby.core.Sky
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.ClockStyle
import fr.tholeb.standby.data.LeftWidget
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.RightWidget
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.data.SlideTime
import fr.tholeb.standby.data.SettingsStore
import fr.tholeb.standby.data.eventStart
import fr.tholeb.standby.data.forecastUrl
import fr.tholeb.standby.data.parseForecast
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DataTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test fun `settings survive a restart`() {
        val custom = Settings(
            true, NightMode.Always, Accent.Mint, Page.Clocks, ClockStyle.World, LeftWidget.Battery, RightWidget.Media,
            listOf("content://a", "content://b"),
            homeWidget = 42,
            customColor = 0xFF123456,
            brightness = -.5f,
            hidden = setOf(Page.Photos, Page.Widgets),
            slideTime = SlideTime.FiveMinutes,
            sunrise = true,
        )
        SettingsStore(context).update { custom }
        assertEquals(custom, SettingsStore(context).state.value)
    }

    @Test fun `first launch and unknown values fall back to the defaults`() {
        assertEquals(Settings(), SettingsStore(context).state.value)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit { putString("Accent", "Removed") }
        assertEquals(Accent.Orange, SettingsStore(context).state.value.accent)
    }

    private fun tour(start: Settings, steps: Int, empty: Set<Page> = emptySet()) =
        generateSequence(start) { it.nextSlide(empty) }.take(steps + 1).toList()

    @Test fun `the tour shows every widget, then every page, and starts over`() {
        val clocks = Settings(page = Page.Clocks, clock = ClockStyle.Float)
        val slides = tour(clocks, 6, empty = setOf(Page.Home))
        assertEquals(
            listOf(Page.Clocks, Page.Widgets, Page.Widgets, Page.Widgets, Page.Weather, Page.Photos, Page.Clocks),
            slides.map { it.page },
        )
        assertEquals(LeftWidget.entries.zip(RightWidget.entries), slides.subList(1, 4).map { it.left to it.right })
        assertTrue("the clock style is the user's", slides.all { it.clock == ClockStyle.Float })
    }

    @Test fun `the tour skips pages with nothing to show`() {
        val last = Settings(left = LeftWidget.Battery, right = RightWidget.Month)
        assertEquals(Page.Clocks, last.nextSlide(setOf(Page.Weather, Page.Photos, Page.Home)).page)
    }

    @Test fun `the tour skips the pages turned off`() {
        val slides = tour(Settings(page = Page.Clocks, hidden = setOf(Page.Widgets, Page.Photos)), 3, empty = setOf(Page.Home))
        assertEquals(listOf(Page.Clocks, Page.Weather, Page.Clocks, Page.Weather), slides.map { it.page })
    }

    @Test fun `with a single page the tour stays there, even if it is empty`() {
        val weather = Settings(page = Page.Weather, hidden = setOf(Page.Widgets, Page.Photos, Page.Clocks))
        assertEquals(weather, weather.nextSlide(setOf(Page.Home)))
        assertEquals(weather, weather.nextSlide(setOf(Page.Home, Page.Weather)))
    }

    @Test fun `the last page cannot be turned off`() {
        val one = listOf(Page.Widgets, Page.Weather, Page.Photos, Page.Clocks).fold(Settings()) { settings, page -> settings.toggled(page) }
        assertEquals(listOf(Page.Clocks), one.slides)
        assertEquals(listOf(Page.Weather, Page.Clocks), one.toggled(Page.Weather).slides)
    }

    @Test fun `reads an Open-Meteo answer and ignores the hours without data`() {
        val json = """{"latitude":48.9,"hourly_units":{"time":"unixtime"},"hourly":{
            "time":[1798884000,1798887600,1798891200],"temperature_2m":[6.6,-0.4,null],
            "weather_code":[61,0,null],"is_day":[1,0,0]}}"""
        assertEquals(
            listOf(
                HourForecast(Instant.ofEpochSecond(1798884000), 7, Sky.Rain, day = true),
                HourForecast(Instant.ofEpochSecond(1798887600), 0, Sky.Clear, day = false),
            ),
            parseForecast(json),
        )
    }

    @Test fun `only a rounded position leaves the phone, whatever its language`() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.FRANCE)
        try {
            assertTrue(forecastUrl(48.85837, 2.29448).contains("latitude=48.9&longitude=2.3&"))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun `an all-day event keeps its date west of Greenwich`() {
        val newYork = ZoneId.of("America/New_York")
        val millis = Instant.parse("2027-01-02T00:00:00Z").toEpochMilli()
        assertEquals(ZonedDateTime.of(2027, 1, 2, 0, 0, 0, 0, newYork), eventStart(millis, allDay = true, newYork))
        assertEquals(ZonedDateTime.of(2027, 1, 1, 19, 0, 0, 0, newYork), eventStart(millis, allDay = false, newYork))
    }
}
