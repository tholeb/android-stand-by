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
import fr.tholeb.standby.core.Update
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.data.SlideTime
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
@Config(qualifiers = "en-rGB-w384dp-h1100dp-port")
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()
    private var settings by mutableStateOf(Settings())
    private var update by mutableStateOf<Update>(Update.UpToDate)
    private var downloaded: String? = null

    @Before fun show() = compose.setContent {
        val actions = SettingsActions(
            change = { settings = settings.it() },
            checkUpdate = { update = Update.Checking },
            download = { downloaded = it },
        )
        SettingsScreen(settings, emptySet(), actions, "1.0.0", update)
    }

    private fun press(button: String) = compose.onNodeWithText(button).performScrollTo().performClick()
    private fun slide(name: String, to: Float) {
        compose.onNodeWithContentDescription(name).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(to) }
        compose.waitForIdle()
    }

    @Test fun `a new version is offered at the top`() {
        compose.onNodeWithText("Download").assertDoesNotExist()
        update = Update.Available("1.1.0", "https://example.com/new.apk")
        compose.onNodeWithText("Version 1.1.0 is available").assertIsDisplayed()
        compose.onNodeWithText("Download").assertIsDisplayed().performClick()
        assertEquals("https://example.com/new.apk", downloaded)
    }

    @Test fun `the installed version says how it stands, and checks again when touched`() {
        compose.onNodeWithText("Version 1.0.0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Up to date").assertIsDisplayed()
        update = Update.Unreachable
        press("Couldn’t check for updates. Touch to try again")
        compose.onNodeWithText("Checking for updates…").assertIsDisplayed()
    }

    @Test fun `random gives another color each time`() {
        val colors = List(5) { press("Random"); compose.waitForIdle(); settings.color }
        assertEquals(5, colors.distinct().size)
    }

    @Test fun `pages are turned off and on`() {
        press("Clocks")
        assertEquals(setOf(Page.Clocks), settings.hidden)
        press("Clocks")
        assertEquals(emptySet<Page>(), settings.hidden)
        press("1 min")
        assertEquals(SlideTime.OneMinute, settings.slideTime)
    }

    @Test fun `the sunrise is switched on`() {
        press("Sunrise before the alarm")
        assertEquals(true, settings.sunrise)
    }

    @Test fun `the brightness slider is kept`() {
        slide("Brightness", .5f)
        assertEquals(.5f, settings.brightness)
    }

    @Test fun `the sliders make a custom color`() {
        compose.onNodeWithContentDescription("Hue").assertDoesNotExist()
        press("Customize")
        slide("Strength", .5f)
        slide("Hue", 120f)
        assertEquals(Color(0xFF80FF80), settings.color)
    }

    @Test fun `going through white keeps the hue`() {
        press("Customize")
        slide("Hue", 120f)
        slide("Strength", 0f)
        assertEquals(Color.White, settings.color)
        slide("Strength", .5f)
        assertEquals(Color(0xFF80FF80), settings.color)
    }

    @Test fun `a custom color is kept while trying a preset`() {
        press("Random")
        compose.waitForIdle()
        val mine = settings.color
        compose.onNodeWithContentDescription("Mint").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Accent.Mint, settings.accent)
        press("Customize")
        compose.onNodeWithContentDescription("Hue").performScrollTo().assertIsDisplayed()
        assertEquals(mine, settings.color)
    }

    @Test fun `a color at each start needs no sliders`() {
        press("Random at each start")
        compose.waitForIdle()
        assertEquals(Accent.EachStart, settings.accent)
        compose.onNodeWithContentDescription("Hue").assertDoesNotExist()
    }

    @Test fun `every color stands out on black`() {
        (0..359).forEach { hue -> assertTrue("$hue", (accentOf(hue.toFloat(), .75f).luminance() + .05f) / .05f >= 3f) }
    }
}
