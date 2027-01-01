package fr.tholeb.standby.core

enum class Phase { Waiting, Shown, Dismissed }

sealed interface SessionEvent {
    data class Power(val charging: Boolean) : SessionEvent
    data class Orientation(val landscape: Boolean) : SessionEvent

    /** In use = screen on and unlocked. StandBy never interrupts a phone in use. */
    data class Usage(val inUse: Boolean) : SessionEvent
    data object ClosedByUser : SessionEvent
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
        SessionEvent.ClosedByUser -> if (phase == Phase.Shown) copy(phase = Phase.Dismissed).settled() else this
    }

    private fun settled() = copy(
        phase = when {
            !charging || !landscape -> Phase.Waiting
            phase == Phase.Waiting && !inUse -> Phase.Shown
            phase == Phase.Dismissed && inUse -> Phase.Waiting
            else -> phase
        },
    )
}
