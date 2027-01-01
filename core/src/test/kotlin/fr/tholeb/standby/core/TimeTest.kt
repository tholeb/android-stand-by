package fr.tholeb.standby.core

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeTest {
    @Test fun `hands move continuously`() {
        assertEquals(Hands(0f, 0f, 0f), hands(LocalTime.MIDNIGHT))
        assertEquals(Hands(90f, 0f, 0f), hands(LocalTime.of(15, 0)))
        assertEquals(Hands(105f, 183f, 180f), hands(LocalTime.of(3, 30, 30)).let { it.copy(hour = it.hour - .25f) })
    }

    @Test fun `month is laid out in full weeks from the locale's first day`() {
        val january = monthGrid(YearMonth.of(2027, 1), DayOfWeek.MONDAY) // the 1st is a Friday
        assertEquals(listOf(null, null, null, null, 1, 2, 3), january.first())
        assertEquals(listOf(25, 26, 27, 28, 29, 30, 31), january.last())
        assertEquals(listOf(null, null, null, null, null, 1, 2), monthGrid(YearMonth.of(2027, 1), DayOfWeek.SUNDAY).first())
        assertEquals(listOf(listOf(1, 2, 3, 4, 5, 6, 7)), monthGrid(YearMonth.of(2027, 2), DayOfWeek.MONDAY).take(1))
        assertEquals(4, monthGrid(YearMonth.of(2027, 2), DayOfWeek.MONDAY).size)
        assertEquals(listOf(29, 30, null, null, null, null, null), monthGrid(YearMonth.of(2027, 11), DayOfWeek.MONDAY).last())
    }

    @Test fun `offset is relative to local time`() {
        val paris = ZonedDateTime.of(2027, 1, 1, 10, 9, 0, 0, ZoneId.of("Europe/Paris"))
        assertEquals("+8", offsetLabel(paris, ZoneId.of("Asia/Tokyo")))
        assertEquals("−6", offsetLabel(paris, ZoneId.of("America/New_York")))
        assertEquals("+4:30", offsetLabel(paris, ZoneId.of("Asia/Kolkata")))
        assertEquals("−4:30", offsetLabel(paris, ZoneId.of("America/St_Johns")))
        assertEquals("", offsetLabel(paris, ZoneId.of("Europe/Madrid")))
    }

    @Test fun `sun peaks at 13h and is lowest at 1h`() {
        assertEquals(1f, sunHeight(LocalTime.of(13, 0)), .001f)
        assertEquals(-1f, sunHeight(LocalTime.of(1, 0)), .001f)
        assertEquals(0f, sunHeight(LocalTime.of(7, 0)), .001f)
        assertEquals(.5f, sunHeight(LocalTime.of(9, 0)), .001f)
    }

    @Test fun `shift moves every minute, stays within reach and visits the whole area`() {
        val path = (0L until 49).map { burnInShift(it, reach = 3) }
        assertTrue(path.zipWithNext().all { (a, b) -> a != b })
        assertEquals((-3..3).flatMap { x -> (-3..3).map { x to it } }.toSet(), path.toSet())
        assertTrue("one step at a time", (0L until 200).map { burnInShift(it, 3) }.zipWithNext()
            .all { (a, b) -> maxOf(kotlin.math.abs(a.first - b.first), kotlin.math.abs(a.second - b.second)) == 1 })
    }
}
