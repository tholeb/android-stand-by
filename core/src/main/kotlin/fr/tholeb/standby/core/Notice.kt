package fr.tholeb.standby.core

data class Notice(val key: String, val app: String, val title: String, val text: String, val public: Boolean)

/** A tap reveals the content, except that a locked phone only reveals what the sender marked public. */
fun canReveal(notice: Notice, locked: Boolean): Boolean = !locked || notice.public
