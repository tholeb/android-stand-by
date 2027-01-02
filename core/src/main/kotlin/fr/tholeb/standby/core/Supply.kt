package fr.tholeb.standby.core

/** Resting: on a wireless charger that gives no power any more, most likely because the battery is full. */
enum class Supply { None, Wired, Wireless, Resting }

/** From here on, a wireless charger may stop by itself. The level Android goes by too. */
private const val NEARLY_FULL = 95

fun supply(powered: Boolean, wireless: Boolean, percent: Int, previous: Supply): Supply = when {
    powered -> if (wireless) Supply.Wireless else Supply.Wired
    previous in setOf(Supply.Wireless, Supply.Resting) && percent >= NEARLY_FULL -> Supply.Resting
    else -> Supply.None
}
