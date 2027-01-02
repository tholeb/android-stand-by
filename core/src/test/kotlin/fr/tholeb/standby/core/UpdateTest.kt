package fr.tholeb.standby.core

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateTest {
    @Test fun `versions compare number by number`() {
        for (newer in listOf("1.0.1", "1.1.0", "2.0.0", "1.0.10")) assertEquals(newer, true, isNewer(newer, "1.0.0"))
        assertEquals(true, isNewer("1.10.0", "1.9.9"))
        for (older in listOf("1.9.9", "1.10.0", "0.20.30")) assertEquals(older, false, isNewer(older, "1.10.0"))
    }

    @Test fun `what is not a version is never newer`() {
        for (odd in listOf("", "2", "2.0", "2.0.0-beta", "nightly", "2.0.0.0", "99999999999.0.0")) assertEquals(odd, false, isNewer(odd, "1.0.0"))
        assertEquals(false, isNewer("2.0.0", "unknown"))
    }
}
