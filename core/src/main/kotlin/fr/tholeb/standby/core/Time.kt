package fr.tholeb.standby.core

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** Degrees clockwise from twelve o'clock. */
data class Hands(val hour: Float, val minute: Float, val second: Float)

fun hands(time: LocalTime): Hands {
    val seconds = time.toSecondOfDay()
    return Hands(hour = seconds % 43_200 / 120f, minute = seconds % 3_600 / 10f, second = seconds % 60 * 6f)
}

/** Weeks of [month]; null pads the days that belong to the neighbouring months. */
fun monthGrid(month: YearMonth, firstDay: DayOfWeek): List<List<Int?>> {
    val before = (month.atDay(1).dayOfWeek.value - firstDay.value).mod(7)
    val weeks = (before + month.lengthOfMonth() + 6) / 7
    return List(weeks) { week ->
        List(7) { day -> (week * 7 + day - before + 1).takeIf { it in 1..month.lengthOfMonth() } }
    }
}

/** Offset of [zone] from the local time, such as "+5:30" or "−6". Empty when they agree. */
fun offsetLabel(now: ZonedDateTime, zone: ZoneId): String {
    val minutes = (now.withZoneSameInstant(zone).offset.totalSeconds - now.offset.totalSeconds) / 60
    if (minutes == 0) return ""
    val sign = if (minutes > 0) "+" else "−"
    val (hours, rest) = abs(minutes) / 60 to abs(minutes) % 60
    return if (rest == 0) "$sign$hours" else "$sign$hours:%02d".format(rest)
}

/** Height of the sun in a schematic day: 1 at 13:00, -1 at 01:00. */
fun sunHeight(time: LocalTime): Float = cos((time.toSecondOfDay() / 3_600f - 13f) / 24f * 2f * PI.toFloat())

/** Shift in dp, in -1..1 steps of [reach], that moves every minute so no OLED pixel stays lit. */
fun burnInShift(epochMinute: Long, reach: Int): Pair<Int, Int> {
    val side = 2 * reach + 1
    val last = side * side - 1
    val step = epochMinute.mod(2 * last)
    val cell = if (step <= last) step else 2 * last - step // walk the grid, then walk it back
    val row = cell / side
    val column = (cell % side).let { if (row % 2 == 0) it else side - 1 - it }
    return column - reach to row - reach
}
