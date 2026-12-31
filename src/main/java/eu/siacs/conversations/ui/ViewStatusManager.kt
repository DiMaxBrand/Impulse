package eu.siacs.conversations.ui

import androidx.compose.runtime.mutableStateMapOf
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.services.XmppConnectionService

/** Observable viewing receipts for images and videos in one-to-one chats. */
object ViewStatusManager {

    enum class State { NOT_VIEWED, VIEWING, VIEWED, HALF_VIEWED, PAUSED, UNKNOWN }

    /** Wire tokens — descriptive strings, not integers, so the protocol stays readable. */
    const val WIRE_VIEWING = "viewing"
    const val WIRE_VIEWED = "viewed"
    const val WIRE_HALF_VIEWED = "half_viewed"
    const val WIRE_PAUSED = "paused"
    const val WIRE_UNKNOWN = "unknown"

    /** Sent after a "viewing" the viewer then backed out of too quickly to count (a video they
     * came straight back from): clears the sender's gray eye so it returns to the plain checkmark
     * instead of staying "viewing" forever. */
    const val WIRE_NOT_VIEWED = "not_viewed"

    /** A fast swipe past a still image does not count as a view. */
    const val MIN_IMAGE_DWELL_MS = 1_000L

    /** Keyed by the OUTGOING message's local uuid. Compose-observable. */
    val peerStates = mutableStateMapOf<String, State>()

    /** Called from MessageParser when a view-status stanza arrives for one of our messages. */
    @JvmStatic
    fun onPeerTransition(uuid: String, wireState: String) {
        if (wireState == WIRE_NOT_VIEWED) {
            peerStates.remove(uuid)
            return
        }
        peerStates[uuid] = when (wireState) {
            WIRE_VIEWING -> State.VIEWING
            WIRE_VIEWED -> State.VIEWED
            WIRE_HALF_VIEWED -> State.HALF_VIEWED
            WIRE_PAUSED -> State.PAUSED
            WIRE_UNKNOWN -> State.UNKNOWN
            else -> return
        }
    }

    fun onVideoPlayTapped(service: XmppConnectionService, message: Message) {
        if (message.status == Message.STATUS_RECEIVED) {
            sendViewStatusStanza(service, message, WIRE_UNKNOWN)
        }
    }

    /** Reports actual player events. Resuming a clip returns its eye to the watching state. */
    fun reportVideo(service: XmppConnectionService?, message: Message, state: String) {
        if (service != null && message.status == Message.STATUS_RECEIVED) {
            sendViewStatusStanza(service, message, state)
        }
    }
}

/** Sends image/video playback receipts to the sender of a one-to-one message. */
fun sendViewStatusStanza(
    service: XmppConnectionService,
    message: Message,
    wireState: String,
) {
    val conversation = message.conversation as? Conversation ?: return
    if (conversation.getMode() != Conversational.MODE_SINGLE) return
    val packet = im.conversations.android.xmpp.model.stanza.Message()
    packet.setFrom(conversation.getAccount().jid)
    packet.setTo(message.counterpart.asBareJid())
    val el = eu.siacs.conversations.xml.Element(
        "viewing",
        eu.siacs.conversations.xml.Namespace.IMPULSE_VIEW_STATUS,
    )
    el.setAttribute("id", message.remoteMsgId ?: message.getUuid())
    el.setAttribute("state", wireState)
    packet.addChild(el)
    // Same reasoning as listen-status: the ephemeral "viewing" transition is worthless hours
    // later, but the terminal "viewed" (and, for video, the best-effort "unknown") are worth
    // delivering even if the sender is offline right now.
    if (wireState == ViewStatusManager.WIRE_VIEWING || wireState == ViewStatusManager.WIRE_NOT_VIEWED ||
        wireState == ViewStatusManager.WIRE_PAUSED) {
        packet.addExtension(im.conversations.android.xmpp.model.hints.NoStore())
    } else {
        packet.addExtension(im.conversations.android.xmpp.model.hints.Store())
    }
    service.sendMessagePacket(conversation.getAccount(), packet)
}
