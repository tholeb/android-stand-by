package fr.tholeb.standby.core

import fr.tholeb.standby.core.SessionEvent.ClosedByUser
import fr.tholeb.standby.core.SessionEvent.Orientation
import fr.tholeb.standby.core.SessionEvent.Power
import fr.tholeb.standby.core.SessionEvent.ShowNow
import fr.tholeb.standby.core.SessionEvent.Snooze
import fr.tholeb.standby.core.SessionEvent.SnoozeOver
import fr.tholeb.standby.core.SessionEvent.Usage
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTest {
    private fun phaseAfter(vararg events: SessionEvent) = events.fold(Session(), Session::on).phase

    private val ready = arrayOf(Usage(false), Power(true), Orientation(true))
    private val shown = arrayOf(*ready, ShowNow)

    @Test fun `announces itself once idle, charging and on its side, in any order, then appears`() {
        assertEquals(Phase.Announced, phaseAfter(*ready))
        assertEquals(Phase.Announced, phaseAfter(*ready.reversedArray()))
        assertEquals(Phase.Shown, phaseAfter(*ready, ShowNow))
    }

    @Test fun `picking the phone up cancels the announcement`() {
        for (change in listOf(Usage(true), Power(false), Orientation(false))) {
            assertEquals("$change", Phase.Waiting, phaseAfter(*ready, change, ShowNow))
        }
    }

    @Test fun `a delay holds even if the phone is used, turned or replugged`() {
        val meanwhile = arrayOf(Usage(true), Orientation(false), Power(false), *ready, ShowNow)
        assertEquals(Phase.Snoozed, phaseAfter(*ready, Snooze, *meanwhile))
    }

    @Test fun `after the delay it announces itself again, if it still makes sense`() {
        assertEquals(Phase.Announced, phaseAfter(*ready, Snooze, SnoozeOver))
        assertEquals(Phase.Waiting, phaseAfter(*ready, Snooze, Power(false), SnoozeOver))
        assertEquals(Phase.Waiting, phaseAfter(*ready, Snooze, Usage(true), SnoozeOver))
    }

    @Test fun `delaying or its end means nothing at any other time`() {
        assertEquals(Phase.Shown, phaseAfter(*shown, Snooze))
        assertEquals(Phase.Dismissed, phaseAfter(*shown, ClosedByUser, SnoozeOver))
    }

    @Test fun `each condition is required`() {
        ready.forEach { missing ->
            assertEquals("without $missing", Phase.Waiting, phaseAfter(*(ready.toList() - missing).toTypedArray()))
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
        assertEquals(Phase.Announced, phaseAfter(*shown, ClosedByUser, Usage(true), Usage(false)))
        assertEquals(Phase.Announced, phaseAfter(*shown, ClosedByUser, Power(false), Power(true)))
        assertEquals(Phase.Announced, phaseAfter(*shown, ClosedByUser, Orientation(false), Orientation(true)))
    }

    @Test fun `closing something that is not shown changes nothing`() {
        assertEquals(Phase.Shown, phaseAfter(ClosedByUser, *shown))
    }
}
