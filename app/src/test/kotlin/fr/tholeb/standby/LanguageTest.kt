package fr.tholeb.standby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.core.WeatherGap
import fr.tholeb.standby.data.LeftWidget
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.RightWidget
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.SettingsActions
import fr.tholeb.standby.ui.SettingsScreen
import fr.tholeb.standby.ui.StandbyActions
import fr.tholeb.standby.ui.StandbyScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PORTRAIT = "w384dp-h1100dp-port"

@RunWith(RobolectricTestRunner::class)
class LanguageTest {
    @get:Rule val compose = createComposeRule()

    private fun settingsShow(start: String, mint: String) {
        compose.setContent { SettingsScreen(Settings(), emptySet(), SettingsActions()) }
        compose.onNodeWithText(start).assertIsDisplayed()
        compose.onNodeWithContentDescription(mint).assertIsDisplayed()
    }

    @Test fun `each weather problem has its own message`() {
        val texts = mapOf(
            WeatherGap.Searching to "Looking for the weather…",
            WeatherGap.NotAllowed to "Allow the weather in the StandBy app",
            WeatherGap.LocationOff to "Turn on the phone’s location to see the weather",
            WeatherGap.NoLocation to "The phone can’t tell where it is. Trying again soon",
            WeatherGap.Unreachable to "The weather service isn’t answering. Trying again soon",
        )
        var gap by mutableStateOf(WeatherGap.Searching)
        compose.setContent { StandbyScreen(sampleUi(Settings(page = Page.Weather)).copy(weather = Weather(gap = gap)), StandbyActions()) }
        for (each in WeatherGap.entries) {
            gap = each
            compose.onNodeWithText(texts.getValue(each)).assertIsDisplayed()
        }
    }

    private fun standbyShows(vararg texts: String, settings: Settings = Settings(left = LeftWidget.Battery, right = RightWidget.Month)) {
        compose.setContent { StandbyScreen(sampleUi(settings), StandbyActions()) }
        texts.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test @Config(qualifiers = "fr-rFR-$PORTRAIT") fun `settings in French`() = settingsShow("Afficher maintenant", "Menthe")
    @Test @Config(qualifiers = "en-rUS-$PORTRAIT") fun `settings in English`() = settingsShow("Show now", "Mint")
    @Test @Config(qualifiers = "de-rDE-$PORTRAIT") fun `other languages get English`() = settingsShow("Show now", "Mint")

    @Test @Config(qualifiers = "+fr-rFR") fun `standby in French`() = standbyShows("72\u00a0%", "En charge", "Janvier")
    @Test fun `standby in English`() = standbyShows("72%", "Charging", "January")

    private val dates = Settings(left = LeftWidget.Alarm, right = RightWidget.Agenda)

    @Test fun `dates come with their month`() = standbyShows("Saturday 2 January", "Friday", "1", "January", settings = dates)
    @Test @Config(qualifiers = "+fr-rFR") fun `dates in French`() =
        standbyShows("Samedi 2 janvier", "Vendredi", "1", "Janvier", settings = dates)
}
