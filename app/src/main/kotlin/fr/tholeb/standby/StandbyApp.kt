package fr.tholeb.standby

import android.app.Application
import android.appwidget.AppWidgetHost
import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import fr.tholeb.standby.core.AlarmWatch
import fr.tholeb.standby.core.Countdown
import fr.tholeb.standby.core.Notice
import fr.tholeb.standby.core.Session
import fr.tholeb.standby.core.SessionEvent
import fr.tholeb.standby.data.SettingsStore
import fr.tholeb.standby.data.WeatherStore
import fr.tholeb.standby.data.nextAlarm
import java.time.Instant
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

data class IncomingNotice(val notice: Notice, val icon: ImageBitmap?)

/** State shared by the watcher service, the notification listener and the screens. */
class StandbyApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val weather by lazy { WeatherStore(this) }

    private val _session = MutableStateFlow(Session())
    val session = _session.asStateFlow()
    fun dispatch(event: SessionEvent) = _session.update { it.on(event) }

    private val alarms = MutableStateFlow(AlarmWatch())
    fun lastAlarm(): Instant? = alarms.value.lastRung(Instant.now())

    val widgetHost by lazy { AppWidgetHost(this, 1) }

    override fun onCreate() {
        super.onCreate()
        nextAlarm().onEach { next -> alarms.update { it.on(next?.toInstant(), Instant.now()) } }.launchIn(MainScope())
    }

    /** The timers of the phone's clock app, by notification. */
    val timers = MutableStateFlow<Map<String, Countdown>>(emptyMap())
    val incoming = MutableStateFlow<IncomingNotice?>(null)
}

val Context.app get() = applicationContext as StandbyApp
