package fr.tholeb.standby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.SettingsActions
import fr.tholeb.standby.ui.SettingsScreen
import fr.tholeb.standby.ui.accentOf
import fr.tholeb.standby.ui.color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w384dp-h1100dp-port")
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()
    private var settings by mutableStateOf(Settings())

    @Before fun show() = compose.setContent {
        SettingsScreen(settings, emptySet(), SettingsActions(change = { settings = settings.it() }))
    }

    private fun press(button: String) = compose.onNodeWithText(button).performScrollTo().performClick()
    private fun slide(name: String, to: Float) {
        compose.onNodeWithContentDescription(name).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(to) }
        compose.waitForIdle()
    }

    @Test fun `random gives another color each time`() {
        val colors = List(5) { press("Aléatoire"); compose.waitForIdle(); settings.color }
        assertEquals(5, colors.distinct().size)
    }

    @Test fun `the sliders make a custom color`() {
        compose.onNodeWithContentDescription("Teinte").assertDoesNotExist()
        press("Personnaliser")
        slide("Intensité", .5f)
        slide("Teinte", 120f)
        assertEquals(Color(0xFF80FF80), settings.color)
    }

    @Test fun `going through white keeps the hue`() {
        press("Personnaliser")
        slide("Teinte", 120f)
        slide("Intensité", 0f)
        assertEquals(Color.White, settings.color)
        slide("Intensité", .5f)
        assertEquals(Color(0xFF80FF80), settings.color)
    }

    @Test fun `a custom color is kept while trying a preset`() {
        press("Aléatoire")
        compose.waitForIdle()
        val mine = settings.color
        compose.onNodeWithContentDescription("Mint").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Accent.Mint, settings.accent)
        press("Personnaliser")
        compose.onNodeWithContentDescription("Teinte").performScrollTo().assertIsDisplayed()
        assertEquals(mine, settings.color)
    }

    @Test fun `every color stands out on black`() {
        (0..359).forEach { hue -> assertTrue("$hue", (accentOf(hue.toFloat(), .75f).luminance() + .05f) / .05f >= 3f) }
    }
}
