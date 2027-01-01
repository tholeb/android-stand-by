package fr.tholeb.standby.core

import fr.tholeb.standby.core.SessionEvent.ClosedByUser
import fr.tholeb.standby.core.SessionEvent.Orientation
import fr.tholeb.standby.core.SessionEvent.Power
import fr.tholeb.standby.core.SessionEvent.Usage
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTest {
    private fun phaseAfter(vararg events: SessionEvent) = events.fold(Session(), Session::on).phase

    private val shown = arrayOf(Usage(false), Power(true), Orientation(true))

    @Test fun `appears once idle, charging and on its side, in any order`() {
        assertEquals(Phase.Shown, phaseAfter(*shown))
        assertEquals(Phase.Shown, phaseAfter(*shown.reversedArray()))
    }

    @Test fun `each condition is required`() {
        shown.forEach { missing ->
            assertEquals("without $missing", Phase.Waiting, phaseAfter(*(shown.toList() - missing).toTypedArray()))
        }
    }

    @Test fun `unplugging or standing the phone up ends it`() {
        assertEquals(Phase.Waiting, phaseAfter(*shown, Power(false)))
        assertEquals(Phase.Waiting, phaseAfter(*shown, Orientation(false)))
    }

    @Test fun `unlocking while it is shown does not end it`() {
        assertEquals(Phase.Shown, phaseAfter(*shown, Usage(true)))
    }

    @Test fun `stays away after being closed on a locked phone`() {
        assertEquals(Phase.Dismissed, phaseAfter(*shown, ClosedByUser))
        assertEquals(Phase.Dismissed, phaseAfter(*shown, ClosedByUser, Usage(false), Power(true)))
    }

    @Test fun `comes back after the phone was used, or replugged, or turned`() {
        assertEquals(Phase.Shown, phaseAfter(*shown, ClosedByUser, Usage(true), Usage(false)))
        assertEquals(Phase.Shown, phaseAfter(*shown, ClosedByUser, Power(false), Power(true)))
        assertEquals(Phase.Shown, phaseAfter(*shown, ClosedByUser, Orientation(false), Orientation(true)))
    }

    @Test fun `closing something that is not shown changes nothing`() {
        assertEquals(Phase.Shown, phaseAfter(ClosedByUser, *shown))
    }
}
