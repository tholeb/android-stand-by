package fr.tholeb.standby

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Looper
import android.os.PowerManager
import fr.tholeb.standby.core.Phase
import fr.tholeb.standby.watch.WatcherService
import java.time.Duration
import java.time.Instant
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

    private fun plug(source: Int, percent: Int = 50) {
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED, source).putExtra(BatteryManager.EXTRA_LEVEL, percent))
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

    private fun pass(time: Duration) = shadowOf(Looper.getMainLooper()).idleFor(time)

    private fun actions() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
        .flatMap { it.actions.orEmpty().toList() }.associateBy { it.title.toString() }

    /** Taps a notification button, then lets the running service receive it, as Android would. */
    private fun tap(button: String) {
        actions().getValue(button).actionIntent.send()
        service.withIntent(shadowOf(app).nextStartedService).startCommand(0, 0)
        settle()
    }

    private fun putOnCharger() {
        plug(BatteryManager.BATTERY_PLUGGED_AC)
        onItsSide()
    }

    @Test fun `the notification can open it at once`() {
        putOnCharger()
        tap("Show")
        assertEquals(StandbyActivity::class.java.name, opened())
        assertEquals(emptySet<String>(), actions().keys)
    }

    @Test fun `the notification can delay it by ten minutes`() {
        putOnCharger()
        tap("In 10 min")
        assertEquals(emptySet<String>(), actions().keys)
        pass(Duration.ofSeconds(599))
        assertNull(opened())
        pass(Duration.ofSeconds(1))
        assertEquals(setOf("In 10 min", "Show"), actions().keys)
        pass(Duration.ofSeconds(10))
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `the notification leaves when the phone is picked up`() {
        putOnCharger()
        upright()
        assertEquals(emptySet<String>(), actions().keys)
        pass(Duration.ofSeconds(10))
        assertNull(opened())
    }

    private fun opened() = shadowOf(app).nextStartedActivity?.component?.className

    @Test fun `opens StandBy once charging on its side while locked`() {
        plug(BatteryManager.BATTERY_PLUGGED_WIRELESS)
        upright()
        assertNull(opened())
        onItsSide()
        assertNull(opened())
        pass(Duration.ofSeconds(10))
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `opens when the phone is locked after being set down`() {
        screen(on = true, locked = false)
        plug(BatteryManager.BATTERY_PLUGGED_AC)
        onItsSide()
        assertNull(opened())
        lock()
        pass(Duration.ofSeconds(10))
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `waits for the lock that comes some time after the screen goes off`() {
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
        keyguard.setIsDeviceSecure(true)
        putOnCharger()
        screen(on = false, locked = false)
        pass(Duration.ofMinutes(5))
        assertEquals(emptySet<String>(), actions().keys)
        assertNull(opened())
        keyguard.setKeyguardLocked(true)
        pass(Duration.ofSeconds(13))
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `leaves a phone alone as soon as it is unlocked, even if the lock still seems to be there`() {
        screen(on = true, locked = true)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        settle()
        putOnCharger()
        pass(Duration.ofSeconds(10))
        assertEquals(emptySet<String>(), actions().keys)
        assertNull(opened())
    }

    private fun fullOnWirelessCharger() {
        plug(BatteryManager.BATTERY_PLUGGED_WIRELESS, percent = 100)
        onItsSide()
        plug(0, percent = 100)
    }

    @Test fun `opens on a wireless charger that stopped because the battery is full`() {
        fullOnWirelessCharger()
        pass(Duration.ofSeconds(10))
        assertEquals(StandbyActivity::class.java.name, opened())
        plug(0, percent = 99)
        pass(Duration.ofMinutes(5))
        assertEquals(Phase.Shown, app.session.value.phase)
    }

    @Test fun `a wireless charger that stops just before the phone is on its side still counts`() {
        plug(BatteryManager.BATTERY_PLUGGED_WIRELESS, percent = 100)
        upright()
        plug(0, percent = 100)
        pass(Duration.ofSeconds(3))
        onItsSide()
        pass(Duration.ofSeconds(20))
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `picking up a full phone ends it, until the charger is back`() {
        fullOnWirelessCharger()
        pass(Duration.ofSeconds(10))
        opened()
        upright()
        assertEquals(Phase.Waiting, app.session.value.phase)
        pass(Duration.ofSeconds(5))
        onItsSide()
        pass(Duration.ofSeconds(20))
        assertNull(opened())
        plug(BatteryManager.BATTERY_PLUGGED_WIRELESS, percent = 100)
        onItsSide()
        pass(Duration.ofSeconds(10))
        assertEquals(StandbyActivity::class.java.name, opened())
    }

    @Test fun `no power means unplugged with a cable, or once the battery goes down`() {
        plug(BatteryManager.BATTERY_PLUGGED_AC, percent = 100)
        onItsSide()
        plug(0, percent = 100)
        assertFalse(app.session.value.charging)
        fullOnWirelessCharger()
        assertTrue(app.session.value.charging)
        plug(0, percent = 94)
        assertFalse(app.session.value.charging)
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
        pass(Duration.ofSeconds(10))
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

    @Test fun `a ringing alarm covers it without closing it`() {
        val activity = openAutomatically()
        val alarms = app.getSystemService(AlarmManager::class.java)
        val tap = PendingIntent.getActivity(app, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(Instant.now().toEpochMilli() - 1_000, tap), tap)
        app.sendBroadcast(Intent(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED))
        screen(on = true, locked = true)
        activity.pause().stop()
        assertFalse(activity.get().isFinishing)
        assertEquals(Phase.Shown, app.session.value.phase)
    }

    @Test fun `opened by hand, it does not need a charger`() {
        val activity = Robolectric.buildActivity(StandbyActivity::class.java, StandbyActivity.manual(app)).setup().get()
        settle()
        assertFalse(activity.isFinishing)
    }
}
