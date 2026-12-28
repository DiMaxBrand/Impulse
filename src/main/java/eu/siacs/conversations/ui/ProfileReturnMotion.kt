package eu.siacs.conversations.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap

/** Gives the moving profile identity sole ownership until the source window closes. */
internal object ProfileReturnMotion {
    data class ChatIdentity(val chat: String, val status: String?, val avatar: ImageBitmap?, val statusLines: Int)
    var chatIdentity: ChatIdentity? = null

    class Ticket(val chat: String, val identity: ChatIdentity?, val statusBounds: Rect?) {
        var opening = true
        var hideStatus by mutableStateOf(false)
        var hideIdentity by mutableStateOf(false)
    }

    var ticket by mutableStateOf<Ticket?>(null)
        private set

    fun prepare(chat: String) {
        val identity = chatIdentity?.takeIf { it.chat == chat }
        ticket = Ticket(chat, identity, ChatNavigationMotion.targetStatusBounds.takeIf { identity?.status != null })
    }
    fun clear(expected: Ticket) { if (ticket === expected) ticket = null }
}

@androidx.compose.runtime.Composable
internal fun RecordChatProfileIdentity(
    conversation: eu.siacs.conversations.entities.Conversation?,
    header: ChatHeaderState,
    subtitle: String?,
    statusLines: Int,
) {
    val chat = conversation?.getUuid() ?: return
    val avatar = header.avatar.value
    androidx.compose.runtime.SideEffect {
        ProfileReturnMotion.chatIdentity = ProfileReturnMotion.ChatIdentity(chat, subtitle, avatar, statusLines)
    }
}
