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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import fr.tholeb.standby.core.DAYLIGHT
import fr.tholeb.standby.core.NightMode
import fr.tholeb.standby.core.Phase
import fr.tholeb.standby.core.SessionEvent
import fr.tholeb.standby.core.adjusted
import fr.tholeb.standby.core.brightness
import fr.tholeb.standby.core.canReveal
import fr.tholeb.standby.core.isAfterMorningAlarm
import fr.tholeb.standby.core.isNight
import fr.tholeb.standby.core.sunrise
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.Battery
import fr.tholeb.standby.data.agenda
import fr.tholeb.standby.data.ambientLux
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.battery
import fr.tholeb.standby.data.loadPhoto
import fr.tholeb.standby.data.nextAlarm
import fr.tholeb.standby.data.nowPlaying
import fr.tholeb.standby.ui.StandbyActions
import fr.tholeb.standby.ui.StandbyScreen
import fr.tholeb.standby.ui.StandbyUi
import fr.tholeb.standby.ui.randomAccent
import fr.tholeb.standby.ui.withCustom
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

class StandbyActivity : ComponentActivity() {
    /** Opened by the watcher, which also closes it. Opened by hand, it stays until the user leaves. */
    private val automatic get() = intent.getBooleanExtra(AUTOMATIC, false)

    private var dimmed by mutableStateOf(false)

    /** Touching the sunrise ends it, for this alarm only. */
    private var noSunriseBefore by mutableStateOf(Instant.EPOCH)

    /** What [Accent.EachStart] shows until the next start. */
    private var drawn by mutableStateOf(randomAccent())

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
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { app.weather.keepFresh() } }
        lifecycleScope.launch {
            app.session.first { automatic && it.phase != Phase.Shown }
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        drawn = randomAccent()
        app.widgetHost.startListening()
    }

    /**
     * Covered while the screen is on means the user left, unless an alarm is ringing: then it stays underneath.
     * With the screen off it waits to be woken.
     */
    override fun onStop() {
        super.onStop()
        app.widgetHost.stopListening()
        val alarmRinging = app.lastAlarm()?.let { Duration.between(it, Instant.now()) < Duration.ofMinutes(1) } == true
        if (getSystemService(PowerManager::class.java).isInteractive && !alarmRinging) finish()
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
            dim = { dimmed = it },
            endSunrise = { noSunriseBefore = Instant.now() + Duration.ofMinutes(25) },
        )
    }

    @Composable
    private fun rememberUi(): StandbyUi {
        val settings by app.settings.state.collectAsStateWithLifecycle()
        val incoming by app.incoming.collectAsStateWithLifecycle()
        val now by live(ZonedDateTime.now()) { everySecond() }
        val battery by live(Battery(0, charging = false)) { battery() }
        val alarm by live(null) { nextAlarm() }
        val weather by app.weather.state.collectAsStateWithLifecycle()
        val agenda by live(emptyList()) { agenda() }
        val media by live(null) { nowPlaying() }
        val dark by live(settings.night == NightMode.Always, settings.night) { night(settings.night) }
        val suited by live(0f) { ambientLux().runningFold(0f) { previous, lux -> brightness(lux, previous) } }
        val photo by photo(settings.photos, settings.page == Page.Photos)
        val widget = remember(settings.homeWidget) { settings.homeWidget?.let(::homePage) }
        val home = widget.takeIf { isAfterMorningAlarm(app.lastAlarm(), now) }
        // The home page is for the time after the alarm: the sun leaves it the screen.
        val sunrise = now.toInstant().takeIf { settings.sunrise && it > noSunriseBefore }
            ?.let { sunrise(it, alarm?.toInstant(), app.lastAlarm().takeIf { home == null }) }
        val timers by app.timers.collectAsStateWithLifecycle()
        val night = dark && sunrise == null
        LaunchedEffect(night, dimmed, suited, settings.brightness, sunrise) {
            window.attributes = window.attributes.apply {
                val own = adjusted(suited, settings.brightness)
                screenBrightness = when {
                    sunrise != null -> maxOf(own, sunrise * sunrise) // slowly at first
                    night || dimmed || suited >= DAYLIGHT -> own
                    else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
        val shown = if (settings.accent == Accent.EachStart) settings.withCustom(drawn) else settings
        return StandbyUi(now, shown, night, weather, battery, alarm, agenda, media, photo, home, incoming, sunrise, timers.values.toList())
    }

    @Composable
    private fun <T> live(initial: T, key: Any? = Unit, source: () -> Flow<T>) =
        remember(key) { source() }.collectAsStateWithLifecycle(initial)

    private fun night(mode: NightMode): Flow<Boolean> =
        ambientLux().runningFold(mode == NightMode.Always) { previous, lux -> isNight(mode, lux, previous) }

    /** A new photo every 30 seconds while they are on screen, and the next one decoded ahead for the next visit. */
    @Composable
    private fun photo(uris: List<String>, onScreen: Boolean): State<ImageBitmap?> {
        val photo = remember(uris) { mutableStateOf<ImageBitmap?>(null) }
        val upcoming = remember(uris) { uris.shuffled().let { generateSequence { it }.flatten().iterator() } }
        LaunchedEffect(uris, onScreen) {
            if (uris.isEmpty()) return@LaunchedEffect
            val longSide = resources.displayMetrics.run { maxOf(widthPixels, heightPixels) }
            do {
                if (photo.value != null) delay(if (onScreen) 30.seconds else 2.seconds) // 2 s: let the page slide away
                photo.value = loadPhoto(upcoming.next(), longSide) ?: photo.value
            } while (onScreen)
        }
        return photo
    }

    companion object {
        private const val AUTOMATIC = "automatic"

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
