package fr.tholeb.standby.core

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/** Android only tells which alarm comes [next]. One that was due when it got replaced has [rang]. */
data class AlarmWatch(val next: Instant? = null, val rang: Instant? = null) {
    fun on(newNext: Instant?, now: Instant) = AlarmWatch(newNext, lastRung(now))

    fun lastRung(now: Instant): Instant? = next?.takeIf { it <= now } ?: rang
}

private val MORNING = Duration.ofHours(2)

/** From a morning alarm, snoozed or stopped, until two hours later. */
fun isAfterMorningAlarm(rang: Instant?, now: ZonedDateTime): Boolean =
    rang != null && rang.atZone(now.zone).hour in 4..11 && Duration.between(rang, now.toInstant()) in Duration.ZERO..<MORNING
