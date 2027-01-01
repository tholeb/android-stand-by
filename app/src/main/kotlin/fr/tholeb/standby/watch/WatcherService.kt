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
import fr.tholeb.standby.core.isLandscape
import fr.tholeb.standby.data.battery
import fr.tholeb.standby.data.broadcasts
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** Feeds the sensors into the session and opens StandBy when the session says so. */
class WatcherService : Service() {
    private val scope = MainScope()
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val wakeLock by lazy { power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StandBy:watch") }
    private val orientation by lazy {
        object : OrientationEventListener(this) {
            override fun onOrientationChanged(degrees: Int) =
                app.dispatch(SessionEvent.Orientation(isLandscape(degrees, app.session.value.landscape)))
        }
    }

    override fun onCreate() {
        super.onCreate()
        ServiceCompat.startForeground(this, 1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        battery().map { it.charging }.distinctUntilChanged().onEach(::onCharging).launchIn(scope)
        phoneInUse().onEach { app.dispatch(SessionEvent.Usage(it)) }.launchIn(scope)
        app.session.map { it.phase }.distinctUntilChanged()
            .onEach { if (it == Phase.Shown && Settings.canDrawOverlays(this)) startActivity(StandbyActivity.automatic(this)) }
            .launchIn(scope)
    }

    /** The accelerometer only runs on the charger, so an unplugged phone pays nothing. */
    private fun onCharging(charging: Boolean) {
        if (charging) {
            orientation.enable()
            // Long enough to set the phone on its stand with the screen already off.
            wakeLock.acquire(10.minutes.inWholeMilliseconds)
        } else {
            stopSensing()
        }
        app.dispatch(SessionEvent.Power(charging))
    }

    private fun stopSensing() {
        orientation.disable()
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun phoneInUse(): Flow<Boolean> {
        val keyguard = getSystemService(KeyguardManager::class.java)
        return broadcasts(Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT) {
            power.isInteractive && !keyguard.isKeyguardLocked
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

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        stopSensing()
        app.dispatch(SessionEvent.Power(false))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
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
