package fr.tholeb.standby.core

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test fun `each family of WMO codes has its sky`() {
        val expected = mapOf(
            Sky.Clear to listOf(0, 1),
            Sky.PartlyCloudy to listOf(2),
            Sky.Cloudy to listOf(3, 1000),
            Sky.Fog to listOf(45, 48),
            Sky.Rain to listOf(51, 61, 67, 80, 82),
            Sky.Snow to listOf(71, 77, 85, 86),
            Sky.Storm to listOf(95, 99),
        )
        expected.forEach { (sky, codes) -> codes.forEach { assertEquals("$it", sky, skyOf(it)) } }
    }

    private val noon = Instant.parse("2027-01-02T12:00:00Z")
    private val forecast = (0L..2L).map { HourForecast(noon.plusSeconds(it * 3600), it.toInt(), Sky.Clear, day = true) }

    @Test fun `starts with the hour under way`() {
        assertEquals(listOf(0, 1, 2), forecast.from(noon).map { it.celsius })
        assertEquals(listOf(0, 1, 2), forecast.from(noon.plusSeconds(3599)).map { it.celsius })
        assertEquals(listOf(1, 2), forecast.from(noon.plusSeconds(3600)).map { it.celsius })
    }

    @Test fun `an outdated forecast shows nothing rather than something wrong`() {
        assertEquals(emptyList<HourForecast>(), forecast.from(noon.plusSeconds(3 * 3600)))
    }
}
