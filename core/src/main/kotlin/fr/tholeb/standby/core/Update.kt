package fr.tholeb.standby.core

/** What is known of a version newer than the installed one. */
sealed interface Update {
    data object Checking : Update
    data object UpToDate : Update
    data object Unreachable : Update
    data class Available(val version: String, val url: String) : Update
}

/** Compares versions like 1.2.3, number by number. Anything else is never newer. */
fun isNewer(version: String, installed: String): Boolean {
    val pairs = numbers(version).zip(numbers(installed))
    val (new, old) = pairs.firstOrNull { (new, old) -> new != old } ?: return false
    return new > old
}

/** Empty if it is not a version. */
private fun numbers(version: String): List<Int> =
    version.split('.').map { it.toIntOrNull() ?: return emptyList() }.takeIf { it.size == 3 }.orEmpty()
