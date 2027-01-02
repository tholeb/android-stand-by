package fr.tholeb.standby.core

import java.time.Duration
import java.time.Instant

/** A timer of the phone. */
sealed interface Countdown {
    fun left(now: Instant): Duration

    data class Until(val end: Instant) : Countdown {
        override fun left(now: Instant): Duration = Duration.between(now, end)
    }

    /** Paused, or written again every second by the clock app. */
    data class Frozen(val left: Duration) : Countdown {
        override fun left(now: Instant): Duration = left
    }
}

/** Reads "0:04:59". Only with seconds: "07:30" is more likely an alarm. */
fun writtenDuration(text: String): Duration? = WRITTEN.find(text)?.destructured?.let { (hours, minutes, seconds) ->
    Duration.ofHours(hours.toLong()).plusMinutes(minutes.toLong()).plusSeconds(seconds.toLong())
}

private val WRITTEN = Regex("""(?<![\d:])(\d{1,2}):(\d{2}):(\d{2})(?![\d:])""")

/** "4:59", or "1:04:59" from an hour on. */
fun Duration.asCountdown(): String {
    val rounded = plusMillis(999) // a timer that just started shows its full time
    val (hours, minutes, seconds) = Triple(rounded.toHours(), rounded.toMinutesPart(), rounded.toSecondsPart())
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
