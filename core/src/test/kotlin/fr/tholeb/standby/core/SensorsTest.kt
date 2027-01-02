package fr.tholeb.standby.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class SensorsTest {
    @Test fun `either side counts as landscape`() {
        for (d in listOf(60, 90, 120, 240, 270, 300)) assertEquals("$d", true, isLandscape(d, previous = false))
    }

    @Test fun `upright and upside down are portrait`() {
        for (d in listOf(0, 30, 150, 180, 210, 330, 359)) assertEquals("$d", false, isLandscape(d, previous = true))
    }

    @Test fun `flat or diagonal keeps the last orientation`() {
        for (d in listOf(-1, 31, 45, 59, 121, 149, 211, 239, 301, 329)) for (previous in listOf(true, false)) {
            assertEquals("$d", previous, isLandscape(d, previous))
        }
    }

    @Test fun `auto night follows the light with hysteresis`() {
        assertEquals(true, isNight(NightMode.Auto, lux = 2f, previous = false))
        assertEquals(false, isNight(NightMode.Auto, lux = 3f, previous = false))
        assertEquals(true, isNight(NightMode.Auto, lux = 9f, previous = true))
        assertEquals(false, isNight(NightMode.Auto, lux = 10f, previous = true))
    }

    @Test fun `forced modes ignore the light`() {
        assertEquals(true, isNight(NightMode.Always, lux = 1000f, previous = false))
        assertEquals(false, isNight(NightMode.Never, lux = 0f, previous = true))
    }

    @Test fun `brightness rises with the light, from the lowest to full`() {
        for (dark in listOf(0f, 5f, 10f)) assertEquals("$dark", 0f, brightness(dark, previous = 0f))
        val rising = listOf(11f, 50f, 100f, 200f, 500f, 1_000f, 2_000f).map { brightness(it, previous = 0f) }
        assertEquals(rising.distinct().sorted(), rising)
        assertEquals(.2f, brightness(50f, previous = 0f), .001f)
        assertEquals(.45f, brightness(200f, previous = 0f), .001f)
        for (sunny in listOf(2_000f, 50_000f)) assertEquals("$sunny", 1f, brightness(sunny, previous = 0f))
    }

    @Test fun `small changes of light leave the brightness alone`() {
        for (near in listOf(150f, 200f, 260f)) assertEquals("$near", .45f, brightness(near, previous = .45f))
        for (far in listOf(60f, 800f)) assertEquals("$far", brightness(far, previous = 0f), brightness(far, previous = .45f))
        assertEquals(0f, brightness(5f, previous = .05f))
    }

    @Test fun `the user makes it up to three times brighter or dimmer`() {
        assertEquals(.3f, adjusted(.3f, level = 0f), .001f)
        assertEquals(.9f, adjusted(.3f, level = 1f), .001f)
        assertEquals(.1f, adjusted(.3f, level = -1f), .001f)
        assertEquals(1f, adjusted(.6f, level = 1f))
        assertEquals(0f, adjusted(0f, level = 1f))
    }

    /** What the screen shows for an RGBA colour. */
    private fun apply(m: FloatArray, vararg c: Float) =
        FloatArray(4) { row -> (0..3).map { m[row * 5 + it] * c[it] }.sum() + m[row * 5 + 4] }

    @Test fun `night colour is pure red and keeps white at full strength`() {
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 1f), apply(nightMatrix(1f), 1f, 1f, 1f, 1f), 0.001f)
        assertArrayEquals(floatArrayOf(0.7152f, 0f, 0f, 1f), apply(nightMatrix(1f), 0f, 1f, 0f, 1f), 0.001f)
    }

    @Test fun `day colour is untouched and the change is gradual`() {
        assertArrayEquals(floatArrayOf(.2f, .4f, .6f, 1f), apply(nightMatrix(0f), .2f, .4f, .6f, 1f), 0.001f)
        assertArrayEquals(floatArrayOf(1f, .5f, .5f, 1f), apply(nightMatrix(.5f), 1f, 1f, 1f, 1f), 0.001f)
    }

    @Test fun `a locked phone reveals only public notices`() {
        val secret = Notice("k", "Messages", "Léa", "Hello", public = false)
        assertEquals(false, canReveal(secret, locked = true))
        assertEquals(true, canReveal(secret, locked = false))
        assertEquals(true, canReveal(secret.copy(public = true), locked = true))
    }
}
