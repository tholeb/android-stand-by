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

    @Test fun `a room is lit or not with hysteresis`() {
        assertEquals(false, isLit(lux = 49f, previous = false))
        assertEquals(true, isLit(lux = 50f, previous = false))
        assertEquals(true, isLit(lux = 25f, previous = true))
        assertEquals(false, isLit(lux = 24f, previous = true))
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
