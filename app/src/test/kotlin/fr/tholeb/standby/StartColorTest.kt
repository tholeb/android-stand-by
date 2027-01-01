package fr.tholeb.standby

import android.os.PowerManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** The color of the clock on the real screen, from one start to the next. */
@RunWith(RobolectricTestRunner::class)
class StartColorTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = RuntimeEnvironment.getApplication() as StandbyApp

    private val time = SemanticsMatcher("shows the time") { node ->
        node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.any { Regex("""\d+:\d\d""").matches(it.text) }
    }

    private fun clockColor(): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(time).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color
    }

    private fun colorAtStart() = ActivityScenario.launch(StandbyActivity::class.java).use { clockColor() }

    private fun choose(accent: Accent) = app.settings.update { Settings(page = Page.Clocks, accent = accent) }

    @Test fun `each start draws another color and keeps the custom one`() {
        choose(Accent.EachStart)
        val before = app.settings.state.value
        assertEquals(3, List(3) { colorAtStart() }.distinct().size)
        assertEquals(before, app.settings.state.value)
    }

    @Test fun `waking the screen is a start too`() {
        choose(Accent.EachStart)
        ActivityScenario.launch(StandbyActivity::class.java).use { screen ->
            val first = clockColor()
            shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(false)
            screen.moveToState(Lifecycle.State.CREATED)
            screen.moveToState(Lifecycle.State.RESUMED)
            assertNotEquals(first, clockColor())
        }
    }

    @Test fun `other colors stay the same`() {
        for (accent in listOf(Accent.Mint, Accent.Custom)) {
            choose(accent)
            assertEquals(setOf(app.settings.state.value.color), List(2) { colorAtStart() }.toSet())
        }
    }
}
