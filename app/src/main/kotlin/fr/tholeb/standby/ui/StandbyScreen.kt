package fr.tholeb.standby.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.tholeb.standby.core.Countdown
import fr.tholeb.standby.IncomingNotice
import fr.tholeb.standby.R
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.core.from
import fr.tholeb.standby.core.nightMatrix
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.AgendaEvent
import fr.tholeb.standby.data.Battery
import fr.tholeb.standby.data.ClockStyle
import fr.tholeb.standby.data.NowPlaying
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.Settings
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/** Everything StandBy draws. */
data class StandbyUi(
    val now: ZonedDateTime,
    val settings: Settings,
    val night: Boolean = false,
    val weather: Weather = Weather(),
    val battery: Battery = Battery(0, charging = false),
    val alarm: ZonedDateTime? = null,
    val agenda: List<AgendaEvent> = emptyList(),
    val media: NowPlaying? = null,
    val photo: ImageBitmap? = null,
    /** The Google Home page, only while it has a reason to be there. */
    val home: (@Composable () -> Unit)? = null,
    val incoming: IncomingNotice? = null,
    /** How far the sun has risen before the alarm, from 0 to 1, or null. */
    val sunrise: Float? = null,
    /** Running or paused in the phone's clock app. */
    val timers: List<Countdown> = emptyList(),
)

class StandbyActions(
    val change: (Settings.() -> Settings) -> Unit = {},
    val canReveal: (IncomingNotice) -> Boolean = { true },
    val dismissNotice: () -> Unit = {},
    val dim: (Boolean) -> Unit = {},
    val endSunrise: () -> Unit = {},
)

@Composable
fun StandbyScreen(ui: StandbyUi, actions: StandbyActions) {
    val red by animateFloatAsState(if (ui.night) 1f else 0f, tween(1_500), label = "night")
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(touches) {
        actions.dim(false)
        delay(10.seconds)
        actions.dim(true)
    }
    val empty by rememberUpdatedState(ui.emptyPages())
    LaunchedEffect(touches, ui.settings.slideTime) {
        if (touches > 0) delay(30.seconds) // on top of the usual wait: someone is reading
        while (true) {
            delay(ui.settings.slideTime.seconds.seconds)
            actions.change { nextSlide(empty) }
        }
    }
    Box(Modifier.fillMaxSize().onTouch { touches++ }.nightTint { red }.background(Color.Black)) {
        val pages = ui.settings.slides + listOfNotNull(Page.Home.takeIf { ui.home != null })
        LaunchedEffect(pages) { if (Page.Home in pages) actions.change { copy(page = Page.Home) } }
        // Keyed, because a pager cannot lose the page it is on.
        val pager = key(pages) {
            val page = ui.settings.page.takeIf { it in pages } ?: pages.first()
            rememberEnumPagerState(pages, page) { actions.change { copy(page = it) } }
        }
        HorizontalPager(pager, Modifier.fillMaxSize()) { index ->
            when (pages[index]) {
                Page.Widgets -> WidgetsPage(ui, actions)
                Page.Weather -> WeatherPage(ui.now, ui.weather)
                Page.Photos -> PhotosPage(ui)
                Page.Home -> Box(Modifier.fillMaxSize().burnInShift(ui.now)) { ui.home?.invoke() }
                Page.Clocks -> ClocksPage(ui, actions)
            }
        }
        PhoneTimers(ui.now, ui.timers, ui.settings.color, Modifier.align(Alignment.TopEnd).burnInShift(ui.now).padding(16.dp))
        ui.sunrise?.let { Sunrise(it, ui.now, ui.alarm, actions.endSunrise) }
        ui.incoming?.let { NoticeOverlay(it, actions) }
    }
}

private fun StandbyUi.emptyPages() = buildSet {
    if (weather.hours.from(now.toInstant()).isEmpty()) add(Page.Weather)
    if (photo == null) add(Page.Photos)
    if (home == null) add(Page.Home)
}

/** Sees every touch without taking it from the content. */
private fun Modifier.onTouch(action: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        action()
    }
}

/** Draws the content through [nightMatrix], so that photos and icons turn red too. */
private fun Modifier.nightTint(amount: () -> Float) = drawWithContent {
    if (amount() == 0f) return@drawWithContent drawContent()
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(nightMatrix(amount()))) }
    drawIntoCanvas {
        it.saveLayer(Rect(Offset.Zero, size), paint)
        drawContent()
        it.restore()
    }
}

/** A pager over [entries] that follows [selected] and reports the page the user settles on, but not the one it starts with. */
@Composable
private fun <E> rememberEnumPagerState(entries: List<E>, selected: E, onSelect: (E) -> Unit): PagerState {
    val state = rememberPagerState(entries.indexOf(selected)) { entries.size }
    val select by rememberUpdatedState(onSelect)
    LaunchedEffect(state, selected) {
        val target = entries.indexOf(selected)
        if (state.settledPage != target) state.animateScrollToPage(target)
    }
    LaunchedEffect(state) { snapshotFlow { state.settledPage }.drop(1).collect { select(entries[it]) } }
    return state
}

@Composable
fun <E> VerticalEnumPager(entries: List<E>, selected: E, onSelect: (E) -> Unit, content: @Composable (E) -> Unit) {
    VerticalPager(rememberEnumPagerState(entries, selected, onSelect), Modifier.fillMaxSize()) { content(entries[it]) }
}

/** Swipe up or down for another style, long press for another colour. */
@Composable
private fun ClocksPage(ui: StandbyUi, actions: StandbyActions) {
    val nextAccent = Modifier.pointerInput(Unit) {
        detectTapGestures(onLongPress = {
            actions.change { copy(accent = Accent.entries[(accent.ordinal + 1) % Accent.entries.size]) }
        })
    }
    Box(Modifier.fillMaxSize().then(nextAccent)) {
        VerticalEnumPager(ClockStyle.entries, ui.settings.clock, { actions.change { copy(clock = it) } }) { style ->
            Clock(style, ui.now, ui.settings.color)
        }
        // The ticks of the analog clock fill the corners: there, it goes inside the dial.
        val place = if (ui.settings.clock == ClockStyle.Analog) BiasAlignment(.5f, .42f) else Alignment.TopStart
        WetAhead(ui.now, ui.weather, Modifier.align(place).burnInShift(ui.now).padding(horizontal = 32.dp, vertical = 16.dp))
    }
}

@Composable
private fun PhotosPage(ui: StandbyUi) {
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
        if (ui.photo == null) {
            Label(stringResource(R.string.photos_empty), maxHeight * .06f, color = Dim)
            return@BoxWithConstraints
        }
        Crossfade(ui.photo, animationSpec = tween(1_500), label = "photo") {
            Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        val format = timeFormat()
        val unit = maxHeight / 100
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.6f to Color.Transparent, 1f to Color.Black.copy(alpha = .6f))))
        Column(Modifier.align(Alignment.BottomStart).burnInShift(ui.now).padding(32.dp)) {
            Label(format.date(ui.now, "EEEEdMMMM"), unit * 6)
            Label(format.time(ui.now), unit * 20, weight = FontWeight.Black)
        }
    }
}

/** Full-screen notification: who it is from, then what it says once tapped. Goes away by itself. */
@Composable
private fun NoticeOverlay(incoming: IncomingNotice, actions: StandbyActions) {
    var revealed by remember(incoming) { mutableStateOf(false) }
    LaunchedEffect(incoming, revealed) {
        delay(if (revealed) 15.seconds else 8.seconds)
        actions.dismissNotice()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                if (!revealed && actions.canReveal(incoming)) revealed = true else actions.dismissNotice()
            },
        Alignment.Center,
    ) {
        val unit = maxHeight / 100
        Column(Modifier.padding(horizontal = 64.dp), Arrangement.spacedBy(unit * 3), Alignment.CenterHorizontally) {
            incoming.icon?.let { Image(it, null, Modifier.size(unit * if (revealed) 18 else 34)) }
            if (revealed) {
                Label(incoming.notice.title, unit * 11, weight = FontWeight.Black, align = TextAlign.Center)
                Label(incoming.notice.text, unit * 8, align = TextAlign.Center, lines = 3)
            }
            Label(incoming.notice.app, unit * if (revealed) 6 else 11, color = if (revealed) Dim else Color.White)
        }
    }
}
