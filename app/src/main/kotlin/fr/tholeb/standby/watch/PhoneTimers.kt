package fr.tholeb.standby.watch

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.service.notification.StatusBarNotification
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.core.view.descendants
import fr.tholeb.standby.core.Countdown
import fr.tholeb.standby.core.writtenDuration
import java.time.Duration
import java.time.Instant

/**
 * The timer that a clock app shows in [sbn], if any. Android has no way to ask for the timers themselves,
 * and each clock app has its own way to show them: from the most precise to the least.
 */
fun Context.phoneTimer(sbn: StatusBarNotification): Countdown? {
    val notification = sbn.notification
    if (notification.category == Notification.CATEGORY_STOPWATCH || !isClock(sbn.packageName)) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) metricTimer(notification)?.let { return it }
    val extras = notification.extras
    if (extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) {
        val down = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        return if (down) Countdown.Until(Instant.ofEpochMilli(notification.`when`)) else null
    }
    val views = customViews(notification)
    views.filterIsInstance<Chronometer>().firstOrNull()?.let { return it.countdown() }
    val texts = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT).map(extras::getCharSequence) +
        views.filterIsInstance<TextView>().map { it.text }
    return texts.firstNotNullOfOrNull { writtenDuration("$it") }?.let(Countdown::Frozen)
}

private fun Context.isClock(app: String) =
    packageManager.queryIntentActivities(Intent(AlarmClock.ACTION_SET_TIMER), 0).any { it.activityInfo.packageName == app }

@RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
private fun Context.metricTimer(notification: Notification): Countdown? {
    val style = Notification.Builder.recoverBuilder(this, notification).style as? Notification.MetricStyle
    val timer = style?.metrics.orEmpty().map { it.value }
        .filterIsInstance<Notification.Metric.TimeDifference>().firstOrNull { it.isTimer } ?: return null
    return timer.pausedDuration?.let(Countdown::Frozen)
        ?: (timer.zeroTime ?: timer.zeroElapsedRealtime?.let(::atElapsedRealtime))?.let(Countdown::Until)
}

/** The layouts that the app drew itself. What another app sends may not open here: then there is nothing to read. */
private fun Context.customViews(notification: Notification): List<View> =
    @Suppress("DEPRECATION") // where the custom views are, whichever way they were set
    listOfNotNull(notification.contentView, notification.bigContentView).flatMap { remote ->
        val parent = FrameLayout(this)
        runCatching { remote.apply(this, parent) }.getOrNull()?.let(parent::addView)
        parent.descendants.toList()
    }

private fun Chronometer.countdown() = if (isCountDown) Countdown.Until(atElapsedRealtime(base)) else null

private fun atElapsedRealtime(millis: Long): Instant = Instant.now() + Duration.ofMillis(millis - SystemClock.elapsedRealtime())
