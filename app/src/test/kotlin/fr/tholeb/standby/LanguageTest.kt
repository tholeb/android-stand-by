package fr.tholeb.standby

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import fr.tholeb.standby.data.LeftWidget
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

    private fun standbyShows(vararg texts: String) {
        compose.setContent { StandbyScreen(sampleUi(Settings(left = LeftWidget.Battery, right = RightWidget.Month)), StandbyActions()) }
        texts.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test @Config(qualifiers = "fr-rFR-$PORTRAIT") fun `settings in French`() = settingsShow("Afficher maintenant", "Menthe")
    @Test @Config(qualifiers = "en-rUS-$PORTRAIT") fun `settings in English`() = settingsShow("Show now", "Mint")
    @Test @Config(qualifiers = "de-rDE-$PORTRAIT") fun `other languages get English`() = settingsShow("Show now", "Mint")

    @Test @Config(qualifiers = "+fr-rFR") fun `standby in French`() = standbyShows("72\u00a0%", "En charge", "Janvier")
    @Test fun `standby in English`() = standbyShows("72%", "Charging", "January")
}
