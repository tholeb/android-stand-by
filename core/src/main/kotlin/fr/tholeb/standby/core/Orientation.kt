package fr.tholeb.standby.core

/** [degrees] is clockwise from portrait, or negative when the phone lies flat. Ambiguous angles keep [previous]. */
fun isLandscape(degrees: Int, previous: Boolean): Boolean = when (degrees) {
    in 60..120, in 240..300 -> true
    in 0..30, in 150..210, in 330..359 -> false
    else -> previous
}
