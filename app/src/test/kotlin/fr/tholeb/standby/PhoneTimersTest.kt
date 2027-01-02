package fr.tholeb.standby

import android.app.Notification
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import android.os.SystemClock
import android.provider.AlarmClock
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import fr.tholeb.standby.core.Countdown
import fr.tholeb.standby.watch.NoticeListener
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
class PhoneTimersTest {
    private val app = RuntimeEnvironment.getApplication() as StandbyApp
    private val listener = Robolectric.buildService(NoticeListener::class.java).create().get()
    private val clock = "com.example.clock"

    @Before fun `install a clock app`() {
        val activity = ComponentName(clock, "$clock.Timers")
        shadowOf(app.packageManager).run {
            addActivityIfNotPresent(activity)
            addIntentFilterForActivity(activity, IntentFilter(AlarmClock.ACTION_SET_TIMER).apply { addCategory(Intent.CATEGORY_DEFAULT) })
        }
    }

    private fun sbn(from: String = clock, id: Int = 1, build: Notification.Builder.() -> Unit) = StatusBarNotification(
        from, from, id, null, 1, 1, 0,
        Notification.Builder(app, "timers").setSmallIcon(R.drawable.ic_alarm).setOngoing(true).apply(build).build(),
        Process.myUserHandle(), System.currentTimeMillis(),
    )

    private fun post(sbn: StatusBarNotification) = listener.onNotificationPosted(sbn, Shadow.newInstanceOf(RankingMap::class.java))

    private val timers get() = app.timers.value.values.toList()

    private fun assertFiveMinutes(countdown: Countdown) {
        assertTrue("$countdown", countdown is Countdown.Until)
        assertEquals(300f, countdown.left(Instant.now()).seconds.toFloat(), 3f)
    }

    private fun Notification.Builder.countdown(down: Boolean = true) =
        setUsesChronometer(true).setChronometerCountDown(down).setWhen(System.currentTimeMillis() + 300_000)

    private fun chronometer(down: Boolean): RemoteViews {
        fun id(name: String, type: String) = app.resources.getIdentifier(name, type, "android")
        return RemoteViews(app.packageName, id("notification_template_part_chronometer", "layout")).apply {
            setChronometer(id("chronometer", "id"), SystemClock.elapsedRealtime() + 300_000, null, true)
            setChronometerCountDown(id("chronometer", "id"), down)
        }
    }

    @Test fun `follows the clock app, until the timer is gone`() {
        val timer = sbn { countdown() }
        post(timer)
        assertFiveMinutes(timers.single())
        listener.onNotificationRemoved(timer)
        assertEquals(emptyList<Countdown>(), timers)
    }

    @Test fun `a timer that stops being one is dropped`() {
        post(sbn { countdown() })
        post(sbn { setContentTitle("Time's up") })
        assertEquals(emptyList<Countdown>(), timers)
    }

    @Test fun `reads a countdown in the clock app's own layout`() {
        post(sbn { setCustomContentView(chronometer(down = true)) })
        assertFiveMinutes(timers.single())
    }

    @Test fun `reads the time left written as text`() {
        post(sbn { setContentTitle("Eggs").setContentText("00:04:59") })
        assertEquals(listOf(Countdown.Frozen(Duration.ofSeconds(299))), timers)
    }

    @Test fun `a stopwatch, an alarm or another app is not a timer`() {
        post(sbn(id = 1) { countdown(down = false).setContentText("00:04:59") })
        post(sbn(id = 2) { setCustomContentView(chronometer(down = false)).setContentText("00:04:59") })
        post(sbn(id = 3) { setCategory(Notification.CATEGORY_STOPWATCH).setContentText("00:04:59") })
        post(sbn(id = 4) { setContentText("Alarm at 07:30") })
        post(sbn(from = "com.example.food", id = 5) { countdown() })
        assertEquals(emptyList<Countdown>(), timers)
    }

    @Test fun `finds the timers already running when it starts`() {
        shadowOf(listener).addActiveNotification(sbn { countdown() })
        listener.onListenerConnected()
        assertFiveMinutes(timers.single())
        listener.onListenerDisconnected()
        assertEquals(emptyList<Countdown>(), timers)
    }
}
