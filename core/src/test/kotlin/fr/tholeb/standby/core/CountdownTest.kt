package fr.tholeb.standby.core

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountdownTest {
    private val now = Instant.parse("2027-01-02T12:00:00Z")
    private val five = Duration.ofMinutes(5)

    @Test fun `a running timer goes down, a paused one does not`() {
        val later = now.plusSeconds(60)
        assertEquals(Duration.ofMinutes(4), Countdown.Until(now + five).left(later))
        assertEquals(five, Countdown.Frozen(five).left(later))
    }

    @Test fun `reads the time left, but not the time of an alarm`() {
        assertEquals(Duration.ofSeconds(299), writtenDuration("00:04:59"))
        assertEquals(Duration.ofSeconds(3725), writtenDuration("Eggs 1:02:05 left"))
        for (text in listOf("07:30", "", "Timer", "1:2:3", "12:34:56:78")) assertNull(text, writtenDuration(text))
    }

    @Test fun `shows hours only when there are some`() {
        assertEquals(listOf("0:05", "4:59", "1:02:05"), listOf(5L, 299L, 3725L).map { Duration.ofSeconds(it).asCountdown() })
    }

    @Test fun `a timer set to five minutes starts at five minutes`() {
        assertEquals("5:00", five.minusMillis(300).asCountdown())
    }
}
