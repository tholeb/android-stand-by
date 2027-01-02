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
import fr.tholeb.standby.core.Countdown
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.ClockStyle
import fr.tholeb.standby.data.MediaAction
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.RightWidget
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.data.SlideTime
import fr.tholeb.standby.ui.StandbyActions
import fr.tholeb.standby.ui.StandbyScreen
import fr.tholeb.standby.ui.StandbyUi
import java.time.Duration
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
        compose.onNodeWithText("January").assertIsDisplayed()
        wait(32)
        compose.onNodeWithText("Family lunch").assertIsDisplayed()
        wait(30)
        compose.onNodeWithText("Clair de lune").assertIsDisplayed()
        wait(30)
        compose.onNodeWithText("Sunny spells").assertIsDisplayed()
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

    @Test fun `a page turned off cannot be swiped to`() {
        show(sampleUi(Settings(hidden = setOf(Page.Weather, Page.Photos))))
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(Page.Clocks, ui.settings.page)
    }

    @Test fun `a slide stays as long as chosen`() {
        show(sampleUi(Settings(slideTime = SlideTime.OneMinute)))
        wait(55)
        assertEquals(RightWidget.Month, ui.settings.right)
        wait(7)
        assertEquals(RightWidget.Agenda, ui.settings.right)
    }

    private val home = @Composable { BasicText("Lights") }

    @Test fun `the home page opens by itself when the morning comes, and leaves with it`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        ui = ui.copy(home = home)
        wait(2)
        compose.onNodeWithText("Lights").assertIsDisplayed()
        wait(300)
        compose.onNodeWithText("Lights").assertIsDisplayed()
        ui = ui.copy(home = null)
        wait(2)
        compose.onNodeWithText("Lights").assertDoesNotExist()
        compose.onNodeWithText("January").assertIsDisplayed()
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

    @Test fun `the clocks announce the rain`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        compose.onNodeWithText("Rain at 13:00").assertIsDisplayed()
        ui = ui.copy(weather = Weather())
        compose.onNodeWithText("Rain at 13:00").assertDoesNotExist()
    }

    @Test fun `the phone's timers show on every page, the next to end first`() {
        show(sampleUi(Settings(page = Page.Photos)))
        val now = ui.now.toInstant()
        ui = ui.copy(timers = listOf(Countdown.Frozen(Duration.ofHours(1)), Countdown.Until(now.plusSeconds(299)), Countdown.Until(now)))
        compose.onNodeWithContentDescription("Timers").assertIsDisplayed()
        val tops = listOf("4:59", "1:00:00").map { compose.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().positionInRoot.x }
        assertEquals(tops.sorted(), tops)
        compose.onNodeWithText("0:00").assertDoesNotExist()
        ui = ui.copy(timers = emptyList())
        compose.onNodeWithContentDescription("Timers").assertDoesNotExist()
    }

    @Test fun `long press on the clock changes its colour`() {
        show(sampleUi(Settings(page = Page.Clocks)))
        compose.onRoot().performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(Accent.Rose, ui.settings.accent)
    }

    @Test fun `widget stacks are swiped independently`() {
        show(sampleUi())
        compose.onNodeWithText("January").performTouchInput { swipeUp(startY = centerY, endY = centerY - 600f) }
        compose.waitForIdle()
        assertEquals(Settings(right = RightWidget.Agenda), ui.settings)
        compose.onNodeWithText("Family lunch").assertIsDisplayed()
    }

    @Test fun `media buttons drive the player`() {
        val done = mutableListOf<MediaAction>()
        val start = sampleUi(Settings(right = RightWidget.Media))
        show(start.copy(media = start.media?.copy(perform = done::add)))
        for (label in listOf("Previous", "Pause", "Next")) compose.onNodeWithContentDescription(label).performClick()
        assertEquals(MediaAction.entries.toList(), done)
    }

    @Test fun `a notice shows its sender, then its content on tap, then leaves`() {
        show(sampleUi().copy(incoming = sampleNotice()))
        compose.onNodeWithText("See you at 6?").assertDoesNotExist()
        compose.onNodeWithText("Messages").performClick()
        compose.onNodeWithText("See you at 6?").assertIsDisplayed()
        compose.onNodeWithText("Messages").performClick()
        assertNull(ui.incoming)
    }

    @Test fun `a locked phone never shows the content`() {
        show(sampleUi().copy(incoming = sampleNotice()), locked = true)
        compose.onNodeWithText("Messages").performClick()
        compose.onNodeWithText("See you at 6?").assertDoesNotExist()
    }

    @Test fun `a notice leaves by itself`() {
        show(sampleUi().copy(incoming = sampleNotice()))
        compose.mainClock.advanceTimeBy(8_500)
        compose.waitForIdle()
        assertNull(ui.incoming)
    }
}
