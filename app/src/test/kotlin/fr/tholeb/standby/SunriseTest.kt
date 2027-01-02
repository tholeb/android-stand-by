package fr.tholeb.standby

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.provider.Settings.System
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.ui.dawnColors
import fr.tholeb.standby.ui.inkOn
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SunriseTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = RuntimeEnvironment.getApplication() as StandbyApp
    private val alarm = Instant.now() + Duration.ofMinutes(3)

    private fun open(on: Boolean): StandbyActivity {
        System.putString(app.contentResolver, System.TIME_12_24, "24")
        app.settings.update { Settings(sunrise = on) }
        val tap = PendingIntent.getActivity(app, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
        app.getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(alarm.toEpochMilli(), tap), tap)
        return Robolectric.buildActivity(StandbyActivity::class.java, StandbyActivity.manual(app)).setup().get().also { settle() }
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    private val StandbyActivity.brightness get() = window.attributes.screenBrightness
    private val label = "Alarm at " + DateTimeFormatter.ofPattern("HH:mm").format(alarm.atZone(ZoneId.systemDefault()))

    @Test fun `shortly before the alarm the screen is a bright sky, until touched`() {
        val activity = open(on = true)
        compose.onNodeWithText(label).assertIsDisplayed()
        assertEquals(.64f, activity.brightness, .03f)
        compose.onNodeWithText(label).performClick()
        settle()
        compose.onNodeWithText(label).assertDoesNotExist()
        assertTrue(activity.brightness < .1f)
    }

    @Test fun `no sunrise unless asked for`() {
        open(on = false)
        compose.onNodeWithText(label).assertDoesNotExist()
    }

    private val steps = (0..100).map { it / 100f }
    private fun contrast(a: Color, b: Color) = (maxOf(a.luminance(), b.luminance()) + .05f) / (minOf(a.luminance(), b.luminance()) + .05f)

    @Test fun `the sky only gets brighter, and the time stays readable on it`() {
        val skies = steps.map { dawnColors(it) }
        for (i in 0..1) skies.zipWithNext { a, b -> assertTrue(b[i].luminance() >= a[i].luminance()) }
        assertTrue(skies.first().all { it.luminance() < .02f })
        assertTrue(skies.last().all { it.luminance() > .4f })
        for (step in steps) for (sky in dawnColors(step)) assertTrue("at $step", contrast(inkOn(step), sky) >= 3f)
    }
}
