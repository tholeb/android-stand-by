package fr.tholeb.standby.core

/** Announced: about to appear, unless the user delays it. Snoozed: delayed, whatever happens to the phone meanwhile. */
enum class Phase { Waiting, Announced, Snoozed, Shown, Dismissed }

sealed interface SessionEvent {
    data class Power(val charging: Boolean) : SessionEvent
    data class Orientation(val landscape: Boolean) : SessionEvent

    /** In use = not locked yet, or screen on if it has no screen lock. StandBy never interrupts a phone in use. */
    data class Usage(val inUse: Boolean) : SessionEvent
    data object ClosedByUser : SessionEvent

    /** The announcement ran out, or the user did not want to wait for it. */
    data object ShowNow : SessionEvent
    data object Snooze : SessionEvent
    data object SnoozeOver : SessionEvent
}

/** Decides when StandBy appears: charging, on its side, and not in use. */
data class Session(
    val charging: Boolean = false,
    val landscape: Boolean = false,
    val inUse: Boolean = true,
    val phase: Phase = Phase.Waiting,
) {
    fun on(event: SessionEvent): Session = when (event) {
        is SessionEvent.Power -> copy(charging = event.charging).settled()
        is SessionEvent.Orientation -> copy(landscape = event.landscape).settled()
        is SessionEvent.Usage -> copy(inUse = event.inUse).settled()
        SessionEvent.ShowNow -> move(Phase.Announced, Phase.Shown)
        SessionEvent.Snooze -> move(Phase.Announced, Phase.Snoozed)
        SessionEvent.SnoozeOver -> move(Phase.Snoozed, Phase.Waiting)
        SessionEvent.ClosedByUser -> move(Phase.Shown, Phase.Dismissed)
    }

    /** Events that arrive too late, once the phase has changed, do nothing. */
    private fun move(from: Phase, to: Phase) = if (phase == from) copy(phase = to).settled() else this

    private fun settled() = copy(
        phase = when {
            phase == Phase.Snoozed -> phase
            !charging || !landscape -> Phase.Waiting
            phase == Phase.Shown -> phase
            inUse -> Phase.Waiting
            phase == Phase.Waiting -> Phase.Announced
            else -> phase
        },
    )
}
