package fr.tholeb.standby

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import fr.tholeb.standby.core.canReveal
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.ClockStyle
import fr.tholeb.standby.data.MediaAction
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.RightWidget
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.StandbyActions
import fr.tholeb.standby.ui.StandbyScreen
import fr.tholeb.standby.ui.StandbyUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StandbyScreenTest {
    @get:Rule val compose = createComposeRule()
    private var ui by mutableStateOf(sampleUi())
    private var dimmed by mutableStateOf(false)

    private fun show(start: StandbyUi, locked: Boolean = false) {
        ui = start
        val actions = StandbyActions(
            change = { change -> ui = ui.copy(settings = ui.settings.change()) },
            canReveal = { canReveal(it.notice, locked) },
            dismissNotice = { ui = ui.copy(incoming = null) },
            dim = { dimmed = it },
        )
        compose.setContent { StandbyScreen(ui, actions) }
    }

    @Test fun `swiping sideways remembers the page`() {
        show(sampleUi())
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(Page.Weather, ui.settings.page)
    }

    private fun wait(seconds: Int) {
        compose.mainClock.advanceTimeBy(seconds * 1_000L)
        compose.waitForIdle()
    }

    @Test fun `slides change by themselves`() {
        show(sampleUi())
        compose.onNodeWithText("Janvier").assertIsDisplayed()
        wait(32)
        compose.onNodeWithText("Déjeuner en famille").assertIsDisplayed()
        wait(30)
        compose.onNodeWithText("Clair de lune").assertIsDisplayed()
        wait(30)
        compose.onNodeWithText("Éclaircies").assertIsDisplayed()
    }

    @Test fun `touching the screen holds the slide for a minute`() {
        show(sampleUi())
        wait(25)
        compose.onRoot().performClick()
        compose.waitForIdle()
        wait(55)
        assertEquals(Settings(), ui.settings)
        wait(10)
        assertEquals(RightWidget.Agenda, ui.settings.right)
    }

    @Test fun `dims after ten seconds and brightens when touched`() {
        show(sampleUi())
        assertFalse(dimmed)
        wait(11)
        assertTrue(dimmed)
        compose.onRoot().performClick()
        compose.waitForIdle()
        assertFalse(dimmed)
        wait(11)
        assertTrue(dimmed)
    }

    private val home = @Composable { BasicText("Lumières") }

    @Test fun `the home page opens by itself when the morning comes, and leaves with it`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        ui = ui.copy(home = home)
        wait(2)
        compose.onNodeWithText("Lumières").assertIsDisplayed()
        wait(300)
        compose.onNodeWithText("Lumières").assertIsDisplayed()
        ui = ui.copy(home = null)
        wait(2)
        compose.onNodeWithText("Lumières").assertDoesNotExist()
        compose.onNodeWithText("Janvier").assertIsDisplayed()
    }

    @Test fun `outside the morning there is no home page to swipe to`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        compose.onRoot().performTouchInput { swipeLeft() }
        wait(2)
        assertEquals(Page.Clocks, ui.settings.page)
    }

    @Test fun `the digital clock shows the whole time`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("10:09").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().isLineEllipsized(0))
    }

    @Test fun `swiping up on the clock changes its style`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        compose.onNodeWithText("10:09").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals(ClockStyle.Analog, ui.settings.clock)
    }

    @Test fun `long press on the clock changes its colour`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        compose.onRoot().performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(Accent.Rose, ui.settings.accent)
    }

    @Test fun `widget stacks are swiped independently`() {
        show(sampleUi())
        compose.onNodeWithText("Janvier").performTouchInput { swipeUp(startY = centerY, endY = centerY - 600f) }
        compose.waitForIdle()
        assertEquals(Settings(right = RightWidget.Agenda), ui.settings)
        compose.onNodeWithText("Déjeuner en famille").assertIsDisplayed()
    }

    @Test fun `media buttons drive the player`() {
        val done = mutableListOf<MediaAction>()
        val start = sampleUi(Settings(right = RightWidget.Media))
        show(start.copy(media = start.media?.copy(perform = done::add)))
        for (label in listOf("Précédent", "Pause", "Suivant")) compose.onNodeWithContentDescription(label).performClick()
        assertEquals(MediaAction.entries.toList(), done)
    }

    @Test fun `a notice shows its sender, then its content on tap, then leaves`() {
        show(sampleUi().copy(incoming = sampleNotice()))
        compose.onNodeWithText("On se retrouve à 18 h ?").assertDoesNotExist()
        compose.onNodeWithText("Messages").performClick()
        compose.onNodeWithText("On se retrouve à 18 h ?").assertIsDisplayed()
        compose.onNodeWithText("Messages").performClick()
        assertNull(ui.incoming)
    }

    @Test fun `a locked phone never shows the content`() {
        show(sampleUi().copy(incoming = sampleNotice()), locked = true)
        compose.onNodeWithText("Messages").performClick()
        compose.onNodeWithText("On se retrouve à 18 h ?").assertDoesNotExist()
    }

    @Test fun `a notice leaves by itself`() {
        show(sampleUi().copy(incoming = sampleNotice()))
        compose.mainClock.advanceTimeBy(8_500)
        compose.waitForIdle()
        assertNull(ui.incoming)
    }
}
