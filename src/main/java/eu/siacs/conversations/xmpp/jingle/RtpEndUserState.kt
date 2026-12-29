package eu.siacs.conversations.xmpp.jingle

enum class RtpEndUserState {
    INCOMING_CALL, // received a 'propose' message
    CONNECTING, // session-initiate or session-accepted but no webrtc peer connection yet
    CONNECTED, // session-accepted and webrtc peer connection is connected
    RECONNECTING, // session-accepted and webrtc peer connection was connected once but is currently disconnected or failed
    INCOMING_CONTENT_ADD, // session-accepted with a pending, incoming content-add
    FINDING_DEVICE, // 'propose' has been sent out; no 184 ack yet
    CALLING, // proposal acknowledged or session initiated
    RINGING, // remote device explicitly reported ringing
    ACCEPTING_CALL, // 'proceed' message has been sent; but no session-initiate has been received
    ENDING_CALL, // libwebrtc says 'closed' but session-terminate has not gone through
    ENDED, // close UI
    DECLINED_OR_BUSY, // remote rejection did not distinguish decline from busy
    DECLINED,
    BUSY,
    CONTACT_OFFLINE, // when `JINGLE_MESSAGE_INIT_STRICT_OFFLINE_CHECK` is true and contact is offline
    CONNECTIVITY_ERROR, // network error; retry button
    NO_INTERNET, // triggers exclusively after discovery timeout when there is no internet
    CONNECTIVITY_LOST_ERROR, // network error but for call duration > 0
    RETRACTED, // user pressed home or power button during 'ringing' - shows retry button
    APPLICATION_ERROR, // something rather bad happened; libwebrtc failed or we got an IQ-error
    SECURITY_ERROR // problem with DTLS (missing) or verification
}
