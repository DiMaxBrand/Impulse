package eu.siacs.conversations.xmpp.manager

import android.util.Log
import android.os.Handler
import android.os.Looper
import com.google.common.collect.ClassToInstanceMap
import com.google.common.collect.ImmutableClassToInstanceMap
import eu.siacs.conversations.AppSettings
import eu.siacs.conversations.Config
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.services.XmppConnectionService
import eu.siacs.conversations.xmpp.Jid
import eu.siacs.conversations.xmpp.XmppConnection
import im.conversations.android.xmpp.model.hints.NoStore
import im.conversations.android.xmpp.model.stanza.Message
import im.conversations.android.xmpp.model.state.Active
import im.conversations.android.xmpp.model.state.ChatStateNotification
import im.conversations.android.xmpp.model.state.Composing
import im.conversations.android.xmpp.model.state.Gone
import im.conversations.android.xmpp.model.state.Inactive
import im.conversations.android.xmpp.model.state.Paused
import java.util.HashMap
import java.util.Objects

class ChatStateManager(private val service: XmppConnectionService, connection: XmppConnection) :
    AbstractManager(service.applicationContext, connection) {

    private val appSettings = AppSettings(service.applicationContext)
    private val incoming = HashMap<Jid, Class<out ChatStateNotification>>()
    private val outgoing = HashMap<Jid, Class<out ChatStateNotification>>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val incomingVersions = HashMap<Jid, Long>()

    fun process(message: Message) {
        // Rich activity is intentionally carried beside XEP-0085 chat states. Handle it first so
        // an activity-only stanza never needs a fake <composing/> child to reach the UI.
        getManager(ActivityStatusManager::class.java).process(message)
        val from = message.getFrom() ?: return
        val chatStateNotification = message.getExtension(ChatStateNotification::class.java) ?: return
        val chatState = chatStateNotification.javaClass
        if (getManager(MultiUserChatManager::class.java).isMuc(message)) {
            val mucOptions =
                getManager(MultiUserChatManager::class.java).getState(from.asBareJid()) ?: return
            val user = mucOptions.getUser(from) ?: return
            user.setChatState(chatState)
        } else {
            val account = getAccount().getJid().asBareJid()
            if (from.asBareJid() == account) {
                val to = message.getTo() ?: return
                Log.d(Config.LOGTAG, "put outgoing ${to.asBareJid()}=$chatState")
                this.outgoing[to.asBareJid()] = chatState
                val conversation = this.service.find(getAccount(), to)
                val activity = listOf(Active::class.java, Composing::class.java).contains(chatState)
                if (activity) {
                    getManager(ActivityManager::class.java)
                        .record(from, ActivityManager.ActivityType.CHAT_STATE)
                }
                if (conversation == null || conversation.getContact().isSelf()) return
                if (activity) {
                    this.service.markRead(conversation)
                }
            } else {
                Log.d(Config.LOGTAG, "put incoming ${from.asBareJid()}=$chatState")
                val address = from.asBareJid()
                val version: Long
                val previous: Class<out ChatStateNotification>?
                synchronized(incoming) {
                    previous = incoming.put(address, chatState)
                    version = (incomingVersions[address] ?: 0L) + 1L
                    incomingVersions[address] = version
                }
                if (chatState == Composing::class.java) {
                    mainHandler.postDelayed({
                        val expired = synchronized(incoming) {
                            if (incomingVersions[address] == version && incoming[address] == Composing::class.java) {
                                incoming.remove(address)
                                incomingVersions.remove(address)
                                true
                            } else false
                        }
                        if (expired) service.updateConversationUi()
                    }, INCOMING_COMPOSING_TIMEOUT_MS)
                }
                if (previous != chatState) {
                    this.service.updateConversationUi()
                }
            }
        }
    }

    fun resetChatStates() {
        synchronized(this.incoming) {
            this.incoming.clear()
            this.incomingVersions.clear()
        }
    }

    fun sendChatState(
        conversation: Conversation,
        chatState: Class<out ChatStateNotification>
    ) {
        if (this.setOutgoingChatState(conversation, chatState)) {
            this.sendChatState(conversation)
        }
    }

    private fun sendChatState(conversation: Conversation, scheduleHeartbeat: Boolean = true) {
        if (!appSettings.isSendChatStates()) return

        val address = conversation.getAddress().asBareJid()
        val extension = getOutgoingChatStateExtension(address)

        val packet = Message()
        packet.setType(
            if (conversation.getMode() == Conversational.MODE_MULTI) Message.Type.GROUPCHAT
            else Message.Type.CHAT
        )
        packet.setTo(address)
        packet.addExtension(extension)
        packet.addExtension(NoStore())
        this.connection.sendMessagePacket(packet)
        // XEP-0085 normally sends only the transition into <composing/>. A receiver which
        // restarts while someone keeps typing would otherwise have no way to rediscover that
        // live state. This sparse heartbeat is still an ephemeral no-store stanza.
        if (scheduleHeartbeat && extension is Composing) {
            scheduleComposingHeartbeat(address)
        }
    }

    private fun scheduleComposingHeartbeat(address: Jid) {
        mainHandler.postDelayed({
            val state = synchronized(outgoing) { outgoing[address] }
            if (state != Composing::class.java) return@postDelayed
            val conversation = service.find(getAccount(), address) ?: return@postDelayed
            sendChatState(conversation, scheduleHeartbeat = false)
            scheduleComposingHeartbeat(address)
        }, COMPOSING_HEARTBEAT_MS)
    }

    fun getOutgoingChatStateExtension(conversation: Conversation): ChatStateNotification {
        return getOutgoingChatStateExtension(conversation.getAddress().asBareJid())
    }

    private fun getOutgoingChatStateExtension(address: Jid): ChatStateNotification {
        val chatState: Class<out ChatStateNotification>?
        synchronized(this.outgoing) {
            chatState = this.outgoing[address]
        }
        val normalized = chatState ?: Config.DEFAULT_CHAT_STATE
        val extension = CHAT_STATE_NOTIFICATIONS[normalized]
            ?: throw AssertionError("Missing Instance of ${normalized.simpleName}")
        return extension
    }

    fun setOutgoingChatState(
        conversation: Conversation,
        chatState: Class<out ChatStateNotification>
    ): Boolean {
        if (conversation.getMode() == Conversational.MODE_SINGLE
            && !conversation.getContact().isSelf()
            || (conversation.isPrivateAndNonAnonymous() && conversation.getNextCounterpart() == null)
        ) {
            synchronized(this.outgoing) {
                val previous = this.outgoing.put(conversation.getAddress().asBareJid(), chatState)
                val normalized = previous ?: Active::class.java
                return normalized != chatState
            }
        }
        return false
    }

    fun getIncoming(address: Jid): Class<out ChatStateNotification>? {
        synchronized(this.incoming) {
            return this.incoming[address.asBareJid()]
        }
    }

    companion object {
        private const val COMPOSING_HEARTBEAT_MS = 8_000L
        private const val INCOMING_COMPOSING_TIMEOUT_MS = 12_000L
        private val CHAT_STATE_NOTIFICATIONS: ClassToInstanceMap<ChatStateNotification> =
            ImmutableClassToInstanceMap.Builder<ChatStateNotification>()
                .put(Active::class.java, Active())
                .put(Composing::class.java, Composing())
                .put(Gone::class.java, Gone())
                .put(Inactive::class.java, Inactive())
                .put(Paused::class.java, Paused())
                .build()

        @JvmStatic
        fun send(conversation: Conversation, state: Class<out ChatStateNotification>) {
            val account = conversation.getAccount()
            val manager = account.getXmppConnection().getManager(ChatStateManager::class.java)
            manager.sendChatState(conversation, state)
        }
    }
}
