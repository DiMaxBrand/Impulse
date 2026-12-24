package eu.siacs.conversations.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Gives the moving profile identity sole ownership until the source window closes. */
internal object ProfileReturnMotion {
    class Ticket(val chat: String) {
        var hideIdentity by mutableStateOf(false)
    }

    var ticket by mutableStateOf<Ticket?>(null)
        private set

    fun prepare(chat: String) { ticket = Ticket(chat) }
    fun clear(expected: Ticket) { if (ticket === expected) ticket = null }
}
