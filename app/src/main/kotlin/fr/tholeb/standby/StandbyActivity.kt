package fr.tholeb.standby

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import fr.tholeb.standby.core.NightMode
import fr.tholeb.standby.core.Phase
import fr.tholeb.standby.core.SessionEvent
import fr.tholeb.standby.core.canReveal
import fr.tholeb.standby.core.isNight
import fr.tholeb.standby.data.Battery
import fr.tholeb.standby.data.agenda
import fr.tholeb.standby.data.ambientLux
import fr.tholeb.standby.data.battery
import fr.tholeb.standby.data.loadPhoto
import fr.tholeb.standby.data.nextAlarm
import fr.tholeb.standby.data.nowPlaying
import fr.tholeb.standby.ui.StandbyActions
import fr.tholeb.standby.ui.StandbyScreen
import fr.tholeb.standby.ui.StandbyUi
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

class StandbyActivity : ComponentActivity() {
    /** Opened by the watcher, which also closes it. Opened by hand, it stays until the user leaves. */
    private val automatic get() = intent.getBooleanExtra(AUTOMATIC, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        app.incoming.value = null
        setContent { StandbyScreen(rememberUi(), remember { actions() }) }
        lifecycleScope.launch {
            app.session.first { automatic && it.phase != Phase.Shown }
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    /** Covered while the screen is on means the user left; with the screen off it waits to be woken. */
    override fun onStop() {
        super.onStop()
        if (getSystemService(PowerManager::class.java).isInteractive) finish()
    }

    override fun onDestroy() {
        if (isFinishing && automatic) app.dispatch(SessionEvent.ClosedByUser)
        super.onDestroy()
    }

    private fun actions(): StandbyActions {
        val keyguard = getSystemService(KeyguardManager::class.java)
        return StandbyActions(
            change = { change -> app.settings.update(change) },
            canReveal = { canReveal(it.notice, keyguard.isDeviceLocked) },
            dismissNotice = { app.incoming.value = null },
        )
    }

    @Composable
    private fun rememberUi(): StandbyUi {
        val settings by app.settings.state.collectAsStateWithLifecycle()
        val incoming by app.incoming.collectAsStateWithLifecycle()
        val now by live(ZonedDateTime.now()) { everySecond() }
        val battery by live(Battery(0, charging = false)) { battery() }
        val alarm by live(null) { nextAlarm() }
        val agenda by live(emptyList()) { agenda() }
        val media by live(null) { nowPlaying() }
        val night by live(settings.night == NightMode.Always, settings.night) { night(settings.night) }
        val photo by photo(settings.photos, now.toEpochSecond() / PHOTO_SECONDS)
        LaunchedEffect(night) {
            window.attributes = window.attributes.apply {
                screenBrightness = if (night) NIGHT_BRIGHTNESS else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
        return StandbyUi(now, settings, night, battery, alarm, agenda, media, photo, incoming)
    }

    @Composable
    private fun <T> live(initial: T, key: Any? = Unit, source: () -> Flow<T>) =
        remember(key) { source() }.collectAsStateWithLifecycle(initial)

    private fun night(mode: NightMode): Flow<Boolean> =
        ambientLux().runningFold(mode == NightMode.Always) { previous, lux -> isNight(mode, lux, previous) }

    /** Keeps the current photo on screen until the next one is decoded. */
    @Composable
    private fun photo(uris: List<String>, turn: Long) = remember { mutableStateOf<ImageBitmap?>(null) }.also {
        LaunchedEffect(uris, turn) {
            val longSide = resources.displayMetrics.run { maxOf(widthPixels, heightPixels) }
            it.value = uris.getOrNull(turn.mod(uris.size.coerceAtLeast(1)))?.let { uri -> loadPhoto(uri, longSide) }
        }
    }

    companion object {
        private const val AUTOMATIC = "automatic"
        private const val PHOTO_SECONDS = 30
        private const val NIGHT_BRIGHTNESS = .02f

        fun automatic(context: Context): Intent = manual(context).putExtra(AUTOMATIC, true)

        fun manual(context: Context): Intent =
            Intent(context, StandbyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

private fun everySecond(): Flow<ZonedDateTime> = flow {
    while (true) {
        val now = ZonedDateTime.now()
        emit(now)
        delay(1_000L - now.nano / 1_000_000)
    }
}
