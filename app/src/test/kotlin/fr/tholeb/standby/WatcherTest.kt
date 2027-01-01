package fr.tholeb.standby

import android.app.KeyguardManager
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Looper
import android.os.PowerManager
import fr.tholeb.standby.core.Phase
import fr.tholeb.standby.watch.WatcherService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowSettings

/** From what the phone senses to StandBy opening and closing. */
@RunWith(RobolectricTestRunner::class)
class WatcherTest {
    private val app = RuntimeEnvironment.getApplication() as StandbyApp
    private val sensors = shadowOf(app.getSystemService(SensorManager::class.java))
    private val accelerometer = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER)
    private val service by lazy { Robolectric.buildService(WatcherService::class.java) }

    @Before fun startWatching() {
        ShadowSettings.setCanDrawOverlays(true)
        sensors.addSensor(accelerometer)
        plug(0)
        lock()
        service.create()
        settle()
    }

    @After fun stopWatching() {
        service.destroy()
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun plug(source: Int) {
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED, source))
        settle()
    }

    private fun screen(on: Boolean, locked: Boolean) {
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(on)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(locked)
        app.sendBroadcast(Intent(if (on) Intent.ACTION_SCREEN_ON else Intent.ACTION_SCREEN_OFF))
        settle()
    }

    private fun lock() = screen(on = false, locked = true)

    private fun tilt(x: Float, y: Float) {
        sensors.sendSensorEventToListeners(
            SensorEventBuilder.newBuilder().setSensor(accelerometer).setValues(floatArrayOf(x, y, 0f)).build(),
        )
        settle()
    }

    private fun onItsSide() = tilt(9.8f, 0f)
    private fun upright() = tilt(0f, 9.8f)

    private fun opened() = shadowOf(app).nextStartedActivity?.component?.className

    @Test fun `opens StandBy once charging on its side while locked`() {
        plug(BatteryManager.BATTERY_PLUGGED_WIRELESS)
        upright()
        assertNull(opened())
        onItsSide()
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `opens when the phone is locked after being set down`() {
        screen(on = true, locked = false)
        plug(BatteryManager.BATTERY_PLUGGED_AC)
        onItsSide()
        assertNull(opened())
        lock()
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `does not even listen to the accelerometer on battery`() {
        onItsSide()
        assertFalse(app.session.value.landscape)
        plug(BatteryManager.BATTERY_PLUGGED_AC)
        onItsSide()
        assertTrue(app.session.value.landscape)
    }

    private fun openAutomatically() = Robolectric.buildActivity(
        StandbyActivity::class.java,
        StandbyActivity.automatic(app),
    ).also {
        plug(BatteryManager.BATTERY_PLUGGED_AC)
        onItsSide()
        it.setup()
        settle()
    }

    @Test fun `closes when unplugged`() {
        val activity = openAutomatically().get()
        assertFalse(activity.isFinishing)
        plug(0)
        assertTrue(activity.isFinishing)
    }

    @Test fun `the power button keeps it ready to be woken`() {
        val activity = openAutomatically()
        lock()
        activity.pause().stop()
        assertFalse(activity.get().isFinishing)
        assertEquals(Phase.Shown, app.session.value.phase)
    }

    @Test fun `leaving it closes it for good`() {
        val activity = openAutomatically()
        screen(on = true, locked = true)
        activity.pause().stop().destroy()
        assertEquals(Phase.Dismissed, app.session.value.phase)
    }

    @Test fun `opened by hand, it does not need a charger`() {
        val activity = Robolectric.buildActivity(StandbyActivity::class.java, StandbyActivity.manual(app)).setup().get()
        settle()
        assertFalse(activity.isFinishing)
    }
}
