package fr.tholeb.standby.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmTest {
    private val seven = ZonedDateTime.of(2027, 1, 4, 7, 0, 0, 0, ZoneId.of("Europe/Paris"))
    private val alarm = seven.toInstant()
    private fun after(minutes: Long): Instant = alarm + Duration.ofMinutes(minutes)
    private val set = AlarmWatch().on(alarm, after(-500))

    @Test fun `an alarm has rung once its time comes`() {
        assertNull(set.lastRung(after(-1)))
        assertEquals(alarm, set.lastRung(alarm))
    }

    @Test fun `it is remembered when Android moves on to the next one`() {
        assertEquals(alarm, set.on(after(1440), after(0)).lastRung(after(1)))
        assertEquals(alarm, set.on(null, after(0)).lastRung(after(1)))
    }

    @Test fun `a snoozed alarm rings again`() {
        val snoozed = set.on(after(10), after(1))
        assertEquals(alarm, snoozed.lastRung(after(9)))
        assertEquals(after(10), snoozed.lastRung(after(10)))
    }

    @Test fun `an alarm turned off beforehand never rang`() {
        assertNull(set.on(null, after(-60)).lastRung(after(1)))
    }

    @Test fun `the sun rises for 15 minutes before the alarm`() {
        assertEquals(listOf(null, 0f, .5f, 1f), listOf(-900_001L, -900_000, -450_000, 0).map { sunrise(alarm.plusMillis(it), alarm, rang = null) })
        assertNull(sunrise(after(-5), next = null, rang = null))
    }

    @Test fun `it stays up for 10 minutes after the alarm, snoozed or not`() {
        for (next in listOf(null, after(9), after(1440))) {
            assertEquals(listOf(1f, 1f), listOf(1L, 9L).map { sunrise(after(it), next, rang = alarm) })
        }
        assertNull(sunrise(after(10), after(1440), rang = alarm))
    }

    private fun shown(alarmHour: Int, minutesLater: Long): Boolean {
        val rang = seven.withHour(alarmHour)
        return isAfterMorningAlarm(rang.toInstant(), rang.plusMinutes(minutesLater))
    }

    @Test fun `the morning lasts two hours after an alarm between 4 and noon`() {
        assertEquals(listOf(true, true, false), listOf(0L, 119L, 120L).map { shown(7, it) })
        assertEquals(listOf(false, true, true, false), listOf(3, 4, 11, 12).map { shown(it, 1) })
        assertEquals(false, isAfterMorningAlarm(null, seven))
    }
}
