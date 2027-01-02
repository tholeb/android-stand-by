package fr.tholeb.standby

import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_OFF
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import fr.tholeb.standby.core.NightMode
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

/** From the light in the room to the brightness of the screen. */
@RunWith(RobolectricTestRunner::class)
class BrightnessTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = RuntimeEnvironment.getApplication() as StandbyApp
    private val sensors = shadowOf(app.getSystemService(SensorManager::class.java))
    private val lightSensor = ShadowSensor.newInstance(Sensor.TYPE_LIGHT)

    @Before fun addSensor() = sensors.addSensor(lightSensor)

    private fun open() = Robolectric.buildActivity(StandbyActivity::class.java, StandbyActivity.manual(app)).setup().get()
        .also { pass(1) }

    private fun pass(seconds: Long) {
        compose.mainClock.advanceTimeBy(seconds * 1_000)
        compose.waitForIdle()
    }

    private fun light(lux: Float) {
        sensors.sendSensorEventToListeners(
            SensorEventBuilder.newBuilder().setSensor(lightSensor).setValues(floatArrayOf(lux)).build(),
        )
        pass(1)
    }

    private val StandbyActivity.brightness get() = window.attributes.screenBrightness

    @Test fun `left alone, it follows the light of the room`() {
        val activity = open()
        light(0f)
        pass(11)
        assertEquals(BRIGHTNESS_OVERRIDE_OFF, activity.brightness)
        light(30f)
        assertEquals(.14f, activity.brightness, .01f)
        light(300f)
        assertEquals(.55f, activity.brightness, .01f)
        light(5_000f)
        assertEquals(1f, activity.brightness)
        light(0f)
        assertEquals(BRIGHTNESS_OVERRIDE_OFF, activity.brightness)
    }

    @Test fun `while touched, only daylight overrides the phone's own brightness`() {
        val activity = open()
        light(30f)
        assertEquals(BRIGHTNESS_OVERRIDE_NONE, activity.brightness)
        light(300f)
        assertEquals(.55f, activity.brightness, .01f)
    }

    @Test fun `the slider makes it dimmer or brighter`() {
        val activity = open()
        light(200f)
        app.settings.update { it.copy(brightness = 1f) }
        pass(1)
        assertEquals(1f, activity.brightness)
        app.settings.update { it.copy(brightness = -1f) }
        pass(1)
        assertEquals(.15f, activity.brightness, .01f)
    }

    @Test fun `stays readable in daylight even when always in night mode`() {
        app.settings.update { it.copy(night = NightMode.Always) }
        val activity = open()
        light(0f)
        assertEquals(BRIGHTNESS_OVERRIDE_OFF, activity.brightness)
        light(300f)
        assertEquals(.55f, activity.brightness, .01f)
    }

    @Test fun `without a light sensor it still dims`() {
        sensors.removeSensor(lightSensor)
        val activity = open()
        pass(11)
        assertEquals(BRIGHTNESS_OVERRIDE_OFF, activity.brightness)
    }
}
