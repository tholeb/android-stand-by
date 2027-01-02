package fr.tholeb.standby.watch

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.core.app.ServiceCompat
import fr.tholeb.standby.R
import fr.tholeb.standby.SettingsActivity
import fr.tholeb.standby.StandbyActivity
import fr.tholeb.standby.app
import fr.tholeb.standby.core.Phase
import fr.tholeb.standby.core.SessionEvent
import fr.tholeb.standby.core.Supply
import fr.tholeb.standby.core.isLandscape
import fr.tholeb.standby.core.supply
import fr.tholeb.standby.data.battery
import fr.tholeb.standby.data.broadcasts
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Feeds the sensors into the session and opens StandBy when the session says so. */
class WatcherService : Service() {
    private val scope = MainScope()
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val wakeLock by lazy { power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StandBy:watch").apply { setReferenceCounted(false) } }
    private val orientation by lazy {
        object : OrientationEventListener(this) {
            override fun onOrientationChanged(degrees: Int) =
                app.dispatch(SessionEvent.Orientation(isLandscape(degrees, app.session.value.landscape)))
        }
    }

    override fun onCreate() {
        super.onCreate()
        ServiceCompat.startForeground(this, WATCHER_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        onCharger().onEach(::onCharging).launchIn(scope)
        phoneInUse().onEach { app.dispatch(SessionEvent.Usage(it)) }.launchIn(scope)
        scope.launch { app.session.map { it.phase }.distinctUntilChanged().collectLatest(::enter) }
    }

    /** Cancelled as soon as the phase changes, which takes the announcement down. */
    private suspend fun enter(phase: Phase) {
        when (phase) {
            Phase.Announced -> announced {
                delay(10.seconds)
                app.dispatch(SessionEvent.ShowNow)
            }
            Phase.Snoozed -> {
                stayAwake()
                delay(SNOOZE)
                app.dispatch(SessionEvent.SnoozeOver)
            }
            Phase.Shown -> if (Settings.canDrawOverlays(this)) startActivity(StandbyActivity.automatic(this))
            Phase.Waiting, Phase.Dismissed -> Unit
        }
    }

    private suspend fun announced(block: suspend () -> Unit) {
        stayAwake()
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.notify(ANNOUNCEMENT_ID, announcement())
        try {
            block()
        } finally {
            notifications.cancel(ANNOUNCEMENT_ID)
        }
    }

    /** Timers stop while the CPU sleeps. Each call restarts the limit, which outlasts [SNOOZE]. */
    private fun stayAwake() = wakeLock.acquire((SNOOZE + 1.minutes).inWholeMilliseconds)

    /** A full phone gets no more power from a wireless charger: it only left it once stood up for a while. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun onCharger(): Flow<Boolean> = battery()
        .runningFold(Supply.None) { previous, now -> supply(now.charging, now.wireless, now.percent, previous) }
        .distinctUntilChanged()
        .transformLatest { supply ->
            if (supply != Supply.Resting) return@transformLatest emit(supply != Supply.None)
            app.session.first { session -> !session.landscape && !turnsBack() }
            emit(false)
        }
        .distinctUntilChanged()

    /** Someone may still be setting the phone down. */
    private suspend fun turnsBack() = withTimeoutOrNull(5.seconds) { app.session.first { it.landscape } } != null

    /** The accelerometer only runs on the charger, so an unplugged phone pays nothing. */
    private fun onCharging(charging: Boolean) {
        if (charging) {
            orientation.enable()
            stayAwake() // to notice the phone being set on its stand with the screen already off
        } else {
            stopSensing()
        }
        app.dispatch(SessionEvent.Power(charging))
    }

    private fun stopSensing() {
        orientation.disable()
        if (wakeLock.isHeld) wakeLock.release()
    }

    /**
     * A phone with a screen lock is in use until it locks, often some time after its screen goes off.
     * Lighting the screen before that would cancel the lock, and closing StandBy would reveal an open phone.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun phoneInUse(): Flow<Boolean> {
        val keyguard = getSystemService(KeyguardManager::class.java)
        fun inUse() = !keyguard.isKeyguardLocked && (power.isInteractive || keyguard.isDeviceSecure)
        return broadcasts(Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT) { it?.action }.transformLatest { action ->
            // Sent on unlocking, a little before the lock is reported gone.
            if (action == Intent.ACTION_USER_PRESENT) return@transformLatest emit(true)
            while (inUse() && !power.isInteractive) { // no broadcast tells when it locks
                emit(true)
                if (app.session.value.charging) stayAwake()
                delay(2.seconds)
            }
            emit(inUse())
        }
    }

    private fun notification(): Notification {
        val channel = NotificationChannel("watcher", getString(R.string.watcher_channel), NotificationManager.IMPORTANCE_MIN)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val open = Intent(this, SettingsActivity::class.java)
        return Notification.Builder(this, channel.id)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(getString(R.string.watcher_title))
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .build()
    }

    /** Silent, but important enough to pop up on the lock screen. Ongoing, so that [NoticeListener] leaves it alone. */
    private fun announcement(): Notification {
        val channel = NotificationChannel("announce", getString(R.string.announce_channel), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(null, null) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        return Notification.Builder(this, channel.id)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(getString(R.string.announce_title))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .addAction(button(R.string.announce_now, ACTION_SHOW))
            .addAction(button(R.string.announce_later, ACTION_SNOOZE))
            .build()
    }

    private fun button(title: Int, action: String): Notification.Action {
        val intent = Intent(this, WatcherService::class.java).setAction(action)
        return Notification.Action.Builder(null, getString(title), PendingIntent.getService(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> app.dispatch(SessionEvent.ShowNow)
            ACTION_SNOOZE -> app.dispatch(SessionEvent.Snooze)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        stopSensing()
        app.dispatch(SessionEvent.Power(false))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val WATCHER_ID = 1
        private const val ANNOUNCEMENT_ID = 2
        private const val ACTION_SHOW = "show"
        private const val ACTION_SNOOZE = "snooze"
        private val SNOOZE = 10.minutes

        /** Starts or stops the service to match the setting. Safe to call repeatedly. */
        fun sync(context: Context) {
            val intent = Intent(context, WatcherService::class.java)
            if (context.app.settings.state.value.autoStart) context.startForegroundService(intent) else context.stopService(intent)
        }
    }
}

/** Brings the watcher back after a reboot or an update. */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = WatcherService.sync(context)
}
