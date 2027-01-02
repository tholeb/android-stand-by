package fr.tholeb.standby.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.tholeb.standby.R
import fr.tholeb.standby.core.Countdown
import fr.tholeb.standby.core.asCountdown
import fr.tholeb.standby.core.monthGrid
import fr.tholeb.standby.data.AgendaEvent
import fr.tholeb.standby.data.Battery
import fr.tholeb.standby.data.LeftWidget
import fr.tholeb.standby.data.MediaAction
import fr.tholeb.standby.data.NowPlaying
import fr.tholeb.standby.data.RightWidget
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun WidgetsPage(ui: StandbyUi, actions: StandbyActions) {
    val accent = ui.settings.color
    Row(Modifier.fillMaxSize().burnInShift(ui.now).padding(20.dp), Arrangement.spacedBy(16.dp)) {
        Stack(ui.settings.left, { actions.change { copy(left = it) } }, Modifier.weight(1f)) { widget, unit ->
            when (widget) {
                LeftWidget.Clock -> Dial(ui.now.toLocalTime(), accent, Modifier.fillMaxSize())
                LeftWidget.Alarm -> AlarmWidget(ui.alarm, unit, accent)
                LeftWidget.Battery -> BatteryWidget(ui.battery, unit)
            }
        }
        Stack(ui.settings.right, { actions.change { copy(right = it) } }, Modifier.weight(1f)) { widget, unit ->
            when (widget) {
                RightWidget.Month -> MonthWidget(ui.now, unit, accent)
                RightWidget.Agenda -> AgendaWidget(ui.now, ui.agenda, unit, accent)
                RightWidget.Media -> MediaWidget(ui.media, unit)
            }
        }
    }
}

/** Widgets swiped vertically. The content gets a unit of 1% of the card height to size itself with. */
@Composable
private inline fun <reified W : Enum<W>> Stack(
    selected: W,
    noinline onSelect: (W) -> Unit,
    modifier: Modifier,
    crossinline content: @Composable (W, Dp) -> Unit,
) {
    Box(modifier.fillMaxHeight().clip(RoundedCornerShape(36.dp)).background(Card)) {
        VerticalEnumPager(enumValues<W>().toList(), selected, onSelect) { widget ->
            BoxWithConstraints(Modifier.fillMaxSize().padding(24.dp)) { content(widget, maxHeight / 100) }
        }
    }
}

@Composable
private fun AlarmWidget(alarm: ZonedDateTime?, unit: Dp, accent: Color) {
    val format = timeFormat()
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(R.drawable.ic_alarm, null, unit * 20, accent)
        Label(alarm?.let(format::time) ?: "–", unit * 36, weight = FontWeight.Black)
        Label(
            alarm?.let { format.date(it, "EEEEdMMMM") } ?: stringResource(R.string.widget_alarm_none),
            unit * 8, color = Dim,
        )
    }
}

@Composable
private fun BatteryWidget(battery: Battery, unit: Dp) {
    val color = if (battery.percent <= 20 && !battery.charging) Color(0xFFFF453A) else Color(0xFF32D74B)
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Canvas(Modifier.size(unit * 88)) {
            val stroke = Stroke(size.minDimension * .09f, cap = StrokeCap.Round)
            drawCircle(color.copy(alpha = .2f), size.minDimension * .455f, style = stroke)
            val inset = size.minDimension * .045f
            drawArc(
                color, -90f, battery.percent * 3.6f, false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                style = stroke,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Label(stringResource(R.string.widget_battery_level, battery.percent), unit * 22, weight = FontWeight.Black)
            Label(
                stringResource(if (battery.charging) R.string.widget_battery_charging else R.string.widget_battery),
                unit * 7, color = Dim,
            )
        }
    }
}

@Composable
private fun MonthWidget(now: ZonedDateTime, unit: Dp, accent: Color) {
    val locale = LocalConfiguration.current.locales[0]
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val weeks = monthGrid(YearMonth.from(now), firstDay)
    Column(Modifier.fillMaxSize()) {
        Label(timeFormat().date(now, "LLLL"), unit * 10, color = accent, weight = FontWeight.Black)
        Week(Modifier.padding(top = unit * 2)) { Label(dayInitial(firstDay.plus(it.toLong()), locale), unit * 6.5f, color = Dim) }
        weeks.forEach { week ->
            Week(Modifier.weight(1f)) { column ->
                week[column]?.let { day ->
                    val today = day == now.dayOfMonth
                    val weekend = firstDay.plus(column.toLong()) >= DayOfWeek.SATURDAY
                    Box(Modifier.size(unit * 12).background(if (today) accent else Color.Transparent, CircleShape), Alignment.Center) {
                        Label("$day", unit * 7.5f, color = if (today) Color.Black else if (weekend) Dim else Color.White)
                    }
                }
            }
        }
    }
}

private fun dayInitial(day: DayOfWeek, locale: Locale) = day.getDisplayName(TextStyle.NARROW_STANDALONE, locale)

@Composable
private fun Week(modifier: Modifier, cell: @Composable (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        repeat(7) { Box(Modifier.weight(1f), Alignment.Center) { cell(it) } }
    }
}

@Composable
private fun AgendaWidget(now: ZonedDateTime, events: List<AgendaEvent>, unit: Dp, accent: Color) {
    val format = timeFormat()
    Column(Modifier.fillMaxSize()) {
        Label(format.date(now, "EEEE"), unit * 8, color = accent)
        Row(horizontalArrangement = Arrangement.spacedBy(unit * 4)) {
            Label("${now.dayOfMonth}", unit * 24, Modifier.alignByBaseline(), weight = FontWeight.Black)
            Label(format.date(now, "LLLL"), unit * 12, Modifier.alignByBaseline())
        }
        if (events.isEmpty()) Label(stringResource(R.string.widget_agenda_none), unit * 8, color = Dim)
        events.take(3).forEach { event ->
            Row(Modifier.padding(top = unit * 3), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(unit * 15).background(Color(event.argb).copy(alpha = 1f), CircleShape))
                Column(Modifier.padding(start = 12.dp)) {
                    Label(event.title, unit * 7.5f)
                    Label(eventTime(event, now, format), unit * 6f, color = Dim)
                }
            }
        }
    }
}

@Composable
private fun eventTime(event: AgendaEvent, now: ZonedDateTime, format: TimeFormat): String {
    val time = if (event.allDay) stringResource(R.string.widget_all_day) else format.time(event.start)
    val later = event.start.toLocalDate() > now.toLocalDate()
    return if (later) "${format.date(event.start, "EEE")} $time" else time
}

@Composable
private fun MediaWidget(media: NowPlaying?, unit: Dp) {
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        if (media == null) {
            Label(stringResource(R.string.widget_media_none), unit * 8, color = Dim)
            return@Column
        }
        media.art?.let {
            Image(it, null, Modifier.size(unit * 44).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
        }
        Label(media.title, unit * 9, Modifier.padding(top = unit * 4), align = TextAlign.Center)
        Label(media.artist, unit * 7, color = Dim, align = TextAlign.Center)
        Row(Modifier.padding(top = unit * 3), Arrangement.spacedBy(unit * 6)) {
            MediaButton(R.drawable.ic_previous, R.string.previous, unit) { media.perform(MediaAction.Previous) }
            MediaButton(
                if (media.playing) R.drawable.ic_pause else R.drawable.ic_play,
                if (media.playing) R.string.pause else R.string.play,
                unit,
            ) { media.perform(MediaAction.PlayPause) }
            MediaButton(R.drawable.ic_next, R.string.next, unit) { media.perform(MediaAction.Next) }
        }
    }
}

/** What is left of the phone's timers, the next to end first. */
@Composable
fun PhoneTimers(now: ZonedDateTime, timers: List<Countdown>, accent: Color, modifier: Modifier = Modifier) {
    val left = timers.map { it.left(now.toInstant()) }.filter { it > Duration.ZERO }.sorted().take(3)
    if (left.isEmpty()) return
    Row(
        modifier.clip(CircleShape).background(Color(0xE6242426)).padding(horizontal = 14.dp, vertical = 6.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Icon(R.drawable.ic_timer, stringResource(R.string.timers), 24.dp, accent)
        left.forEach { Label(it.asCountdown(), 24.dp) }
    }
}

@Composable
private fun MediaButton(icon: Int, label: Int, unit: Dp, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).clickable(onClick = onClick).padding(unit * 2)) {
        Icon(icon, stringResource(label), unit * 14, Color.White)
    }
}

@Composable
private fun Icon(id: Int, description: String?, size: Dp, tint: Color) =
    Image(painterResource(id), description, Modifier.size(size), colorFilter = ColorFilter.tint(tint))
