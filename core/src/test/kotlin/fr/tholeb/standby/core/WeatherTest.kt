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

    private fun hours(vararg skies: Sky) = skies.mapIndexed { i, sky -> HourForecast(noon.plusSeconds(i * 3600L), i, sky, day = true) }

    @Test fun `rain, snow and storms are announced from the hour they start`() {
        for (wet in listOf(Sky.Rain, Sky.Snow, Sky.Storm)) {
            assertEquals(2, hours(Sky.Clear, Sky.Fog, wet, Sky.Rain).wetAhead(noon)?.celsius)
        }
        assertEquals(null, hours(Sky.Clear, Sky.Cloudy, Sky.PartlyCloudy, Sky.Fog).wetAhead(noon))
    }

    @Test fun `nothing to announce while it already rains, nor for more than 12 hours ahead`() {
        assertEquals(null, hours(Sky.Rain, Sky.Clear, Sky.Rain).wetAhead(noon))
        val dry = Array(12) { Sky.Clear }
        assertEquals(12, hours(*dry, Sky.Rain).wetAhead(noon)?.celsius)
        assertEquals(null, hours(*dry, Sky.Clear, Sky.Rain).wetAhead(noon))
        assertEquals(null, emptyList<HourForecast>().wetAhead(noon))
    }

    @Test fun `an outdated forecast shows nothing rather than something wrong`() {
        assertEquals(emptyList<HourForecast>(), forecast.from(noon.plusSeconds(3 * 3600)))
    }
}
