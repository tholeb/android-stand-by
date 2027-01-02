package fr.tholeb.standby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import fr.tholeb.standby.core.HourForecast
import fr.tholeb.standby.core.Sky
import fr.tholeb.standby.core.Weather
import fr.tholeb.standby.ui.Faded
import fr.tholeb.standby.ui.WeatherPage
import fr.tholeb.standby.ui.iconColors
import fr.tholeb.standby.ui.skyColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeatherSkyTest {
    @get:Rule val compose = createComposeRule()
    private val now = sampleUi().now
    private var weather by mutableStateOf(Weather())

    private val skies = Sky.entries.flatMap { sky -> listOf(true, false).map { sky to it } }

    /** The four corners of the page, which only the background reaches. */
    private fun corners(): List<Color> {
        compose.waitForIdle()
        val page = compose.onRoot().captureToImage().asAndroidBitmap()
        return listOf(0, page.width - 1).flatMap { x -> listOf(0, page.height - 1).map { y -> Color(page.getPixel(x, y)) } }
    }

    private fun brightness() = corners().map { it.luminance() }.average()

    @Test fun `the background is the sky of the hour`() {
        compose.setContent { WeatherPage(now, weather) }
        assertEquals(List(4) { Color.Black }, corners())
        val seen = skies.associateWith { (sky, day) ->
            weather = Weather(listOf(HourForecast(now.toInstant(), 7, sky, day)))
            corners() to brightness()
        }
        assertEquals(skies.size, seen.values.map { it.first }.distinct().size)
        for (sky in Sky.entries) {
            assertTrue("$sky", seen.getValue(sky to true).second > seen.getValue(sky to false).second)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + .05f) / (dark + .05f)
    }

    /** WCAG: 4.5 for text, 3 for large text and icons. The next hours may show any icon on any sky. */
    @Test fun `everything stays readable on every sky`() {
        for ((sky, day) in skies) for (back in skyColors(sky, day)) {
            assertTrue("text on $sky $day", contrast(Color.White, back) >= 4.5f)
            for (front in iconColors + Faded.compositeOver(back)) assertTrue("$front on $sky $day", contrast(front, back) >= 3f)
        }
    }
}
