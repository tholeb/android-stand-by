package fr.tholeb.standby

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import fr.tholeb.standby.core.Notice
import fr.tholeb.standby.core.Session
import fr.tholeb.standby.core.SessionEvent
import fr.tholeb.standby.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class IncomingNotice(val notice: Notice, val icon: ImageBitmap?)

/** State shared by the watcher service, the notification listener and the screens. */
class StandbyApp : Application() {
    val settings by lazy { SettingsStore(this) }

    private val _session = MutableStateFlow(Session())
    val session = _session.asStateFlow()
    fun dispatch(event: SessionEvent) = _session.update { it.on(event) }

    val incoming = MutableStateFlow<IncomingNotice?>(null)
}

val Context.app get() = applicationContext as StandbyApp
