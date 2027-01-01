package fr.tholeb.standby.core

/** [degrees] is clockwise from portrait, or negative when the phone lies flat. Ambiguous angles keep [previous]. */
fun isLandscape(degrees: Int, previous: Boolean): Boolean = when (degrees % 180) { // both sides behave alike
    in 60..120 -> true
    in 0..30, in 150..179 -> false
    else -> previous
}
