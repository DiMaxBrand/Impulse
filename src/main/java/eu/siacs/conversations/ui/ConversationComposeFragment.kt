package eu.siacs.conversations.ui

import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.media.MediaRecorder
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import androidx.activity.BackEventCompat
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import eu.siacs.conversations.Config
import eu.siacs.conversations.R
import eu.siacs.conversations.utils.Compatibility
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.entities.Transferable
import eu.siacs.conversations.utils.Emoticons
import eu.siacs.conversations.services.CallIntegrationConnectionService
import eu.siacs.conversations.services.XmppConnectionService
import eu.siacs.conversations.ui.interfaces.OnConversationRead
import androidx.lifecycle.lifecycleScope
import eu.siacs.conversations.ui.util.Attachment
import eu.siacs.conversations.ui.util.PresenceSelector
import eu.siacs.conversations.ui.util.ViewUtil
import eu.siacs.conversations.xmpp.jingle.RtpCapability
import eu.siacs.conversations.xmpp.manager.HttpUploadManager
import eu.siacs.conversations.xmpp.manager.ModerationManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

/**
 * Jetpack Compose replacement for [ConversationFragment]: the screen showing a single
 * conversation. Rendering lives in [ConversationScreen]; this fragment bridges the screen to
 * [XmppConnectionService].
 */
class ConversationComposeFragment : XmppFragment(), ConversationScreenListener {

    private val state = ConversationScreenState()
    private var conversation: Conversation? = null
    private var pendingConversationUuid: String? = null
    private val loadingMoreMessages = AtomicBoolean(false)
    private var historyLoad: kotlinx.coroutines.Job? = null
    private var historyGeneration = 0
    private var pendingTrustAction: (() -> Unit)? = null
    private var pendingTrustCancellation: (() -> Unit)? = null
    private var lastComposedText = ""
    private var typingPauseJob: kotlinx.coroutines.Job? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: java.io.File? = null
    private var recordingStartMs = 0L
    private var totalPausedMs = 0L
    private var pauseStartMs = 0L
    private var timerJob: kotlinx.coroutines.Job? = null
    private val recordingEnvelope = RecordingWaveform()
    private val recordingSegments = mutableListOf<java.io.File>()
    private var sendingVoiceDraft = false
    private fun voiceDraftPreferences() = requireContext().getSharedPreferences("voice_drafts", Context.MODE_PRIVATE)

    private fun saveVoiceDraft(elapsed: Long) {
        val id = conversation?.getUuid() ?: return
        val json = org.json.JSONObject()
            .put("elapsed", elapsed)
            .put("segments", org.json.JSONArray(recordingSegments.map { it.absolutePath }))
            .put("bars", org.json.JSONArray(state.recordingBars.value))
        voiceDraftPreferences().edit().putString(id, json.toString()).commit()
    }

    private fun restoreVoiceDraft(c: Conversation) {
        if (context == null || state.recordingState.value is RecordingUiState.Active) return
        val stored = voiceDraftPreferences().getString(c.getUuid(), null) ?: return
        try {
            val json = org.json.JSONObject(stored)
            val paths = json.getJSONArray("segments")
            val files = (0 until paths.length()).map { java.io.File(paths.getString(it)) }
            if (files.isEmpty() || files.any { !it.isFile || it.length() == 0L }) return
            recordingSegments.clear()
            recordingSegments.addAll(files)
            val elapsed = json.getLong("elapsed")
            pauseStartMs = android.os.SystemClock.elapsedRealtime()
            recordingStartMs = pauseStartMs - elapsed
            totalPausedMs = 0L
            val bars = json.optJSONArray("bars")
            state.recordingBars.value = if (bars == null) emptyList() else
                (0 until bars.length()).map { bars.optDouble(it, 0.0).toFloat() }
            state.recordingState.value = RecordingUiState.Active(elapsed, paused = true)
        } catch (_: org.json.JSONException) {
            return
        }
    }
    private var recordingPreview: android.media.MediaPlayer? = null
    private var previewJob: kotlinx.coroutines.Job? = null
    private val pendingTakePhotoUri = eu.siacs.conversations.ui.util.PendingItem<Uri>()
    private var pendingSharedUris: List<Uri> = emptyList()
    private var pendingSharedMimeType: String? = null
    private var predictiveReturnActive = false
    private var navigationReturnAnimator: ValueAnimator? = null
    private val navigationBackCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackStarted(backEvent: BackEventCompat) {
            predictiveReturnActive = false
            val c = conversation ?: return
            if (!ConversationsActivity.isTabletView(requireActivity())) {
                predictiveReturnActive = ChatNavigationMotion.beginReturn(
                    c,
                    gesture = true,
                    fromLeftEdge = backEvent.swipeEdge == BackEventCompat.EDGE_LEFT,
                )
            }
        }

        override fun handleOnBackProgressed(backEvent: BackEventCompat) {
            if (!predictiveReturnActive) return
            ChatNavigationMotion.updateReturnProgress(
                smoothBackProgress(ChatNavigationMotion.returnProgress, backEvent.progress), backEvent.touchY,
            )
        }

        override fun handleOnBackCancelled() {
            if (!predictiveReturnActive) return
            ChatNavigationMotion.cancelReturn()
            predictiveReturnActive = false
            val cancelledTicket = ChatNavigationMotion.ticket
            animateNavigationReturn(0f, 180L) {
                cancelledTicket?.let(ChatNavigationMotion::clear)
            }
        }

        override fun handleOnBackPressed() = performConversationBack(fromPredictiveGesture = predictiveReturnActive)
    }

    private val takePhotoLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == AppCompatActivity.RESULT_OK) {
                val uri = pendingTakePhotoUri.pop()
                if (uri != null) {
                    stageUris(listOf(uri), eu.siacs.conversations.ui.util.Attachment.Type.IMAGE)
                }
            } else {
                pendingTakePhotoUri.pop()
            }
            clearActivityStatus()
        }

    private val takePhotoPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launchCameraCapture() else clearActivityStatus()
        }

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
            val ctx = context ?: return@registerForActivityResult
            uris.forEach { uri ->
                val mime = ctx.contentResolver.getType(uri)
                val type = if (mime?.startsWith("video/") == true) Attachment.Type.FILE else Attachment.Type.IMAGE
                stageUris(listOf(uri), type)
            }
            clearActivityStatus()
        }

    private val pickFileLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) stageUris(listOf(uri), Attachment.Type.FILE)
            clearActivityStatus()
        }

    // Location: the old chat's logic, kept. The picker (the share-location plugin if the person uses
    // one, else the built-in map) answers with latitude, longitude and an accuracy; the place is
    // staged as a LOCATION attachment, shown in the preview strip and sent with the send button
    // through attachLocationToConversation (a plain geo: message, no storage permission needed).
    private val shareLocationLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == AppCompatActivity.RESULT_OK) {
                val data = result.data
                val ctx = context
                if (data != null && ctx != null) {
                    val latitude = data.getDoubleExtra("latitude", 0.0)
                    val longitude = data.getDoubleExtra("longitude", 0.0)
                    val accuracy = data.getIntExtra("accuracy", 0)
                    val geo =
                        if (accuracy > 0) Uri.parse("geo:$latitude,$longitude;u=$accuracy")
                        else Uri.parse("geo:$latitude,$longitude")
                    state.attachments.addAll(Attachment.of(ctx, geo, Attachment.Type.LOCATION))
                }
            }
            clearActivityStatus()
        }

    // A contact from the phone's address book, attached as a vCard file. Picking gives a temporary
    // read of that one contact; if the system still refuses to hand over the card, the contacts
    // permission is asked for once and the same contact is read again.
    private var pendingContactUri: Uri? = null

    private val pickPhoneContactLauncher =
        registerForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            if (uri != null) stagePhoneContact(uri)
            clearActivityStatus()
        }

    private val readContactsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val uri = pendingContactUri
            pendingContactUri = null
            if (granted && uri != null) {
                stagePhoneContact(uri)
            } else {
                val ctx = context ?: return@registerForActivityResult
                Toast.makeText(
                    ctx,
                    getString(R.string.no_contacts_permission, getString(R.string.app_name)),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }

    // An Impulse contact, sent as an xmpp: link (the chat shows it as a tappable chip that opens a
    // conversation with that person).
    private val pickImpulseContactLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != AppCompatActivity.RESULT_OK) {
                clearActivityStatus()
                return@registerForActivityResult
            }
            val jid = result.data?.getStringExtra("contact")
            if (jid == null) {
                clearActivityStatus()
                return@registerForActivityResult
            }
            // Two lines readable in any client (name and username, then the link); Impulse shows it as a card.
            val name = try {
                conversation?.getAccount()?.roster?.getContact(eu.siacs.conversations.xmpp.Jid.of(jid))?.getDisplayName()
            } catch (_: Exception) {
                null
            }
            sendPlainMessage(contactCardBody(name, jid))
            clearActivityStatus()
        }

    private val trustKeysLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val action = pendingTrustAction
            val cancel = pendingTrustCancellation
            pendingTrustAction = null
            pendingTrustCancellation = null
            if (result.resultCode == AppCompatActivity.RESULT_OK) action?.invoke() else cancel?.invoke()
        }

    private val audioCallPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) triggerRtpSession(RtpSessionActivity.ACTION_MAKE_VOICE_CALL)
        }

    private val videoCallPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results.values.all { it }) {
                triggerRtpSession(RtpSessionActivity.ACTION_MAKE_VIDEO_CALL)
            }
        }

    private val recordVoiceLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == AppCompatActivity.RESULT_OK) {
                val data = result.data
                val uri = data?.data
                if (uri != null) {
                    val autoSend =
                        data.getBooleanExtra(RecordingActivity.EXTRA_AUTO_SEND_RECORDING, false)
                    if (autoSend) {
                        commitAttachments(
                            Attachment.of(requireContext(), uri, Attachment.Type.RECORDING)
                        )
                    } else {
                        stageUris(listOf(uri), Attachment.Type.RECORDING)
                    }
                }
            }
        }

    private val inviteLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == AppCompatActivity.RESULT_OK && result.data != null) {
                val invite = XmppActivity.ConferenceInvite.parse(result.data)
                if (invite != null && invite.execute(requireXmppActivity())) {
                    Toast.makeText(
                            requireContext(),
                            R.string.creating_conference,
                            Toast.LENGTH_LONG,
                        )
                        .show()
                }
            }
        }

    private val recordAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startNativeRecording()
            }
        }

    private val mediaViewerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == AppCompatActivity.RESULT_OK) {
                val uuid = result.data?.getStringExtra(MediaViewerActivity.EXTRA_RESULT_SHOW_UUID)
                if (uuid != null) showMessageInChat(uuid)
            }
        }

    private fun showMessageInChat(uuid: String) {
        val service = getXmppConnectionService() ?: return
        val c = conversation ?: return
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val message = service.databaseBackend.getMessage(c, uuid)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (message != null) onScrollToMessage(message)
            }
        }
    }

    // MediaSelectionActivity's result only ever reaches this Fragment, never the Compose tree
    // directly — the two outcomes below (merge into the ongoing chat selection, or open a delete
    // sheet scoped to the picked subset) are pushed back in through ConversationScreenState, the
    // same channel used for the media viewer's own results.
    private val mediaSelectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != AppCompatActivity.RESULT_OK) return@registerForActivityResult
            val data = result.data ?: return@registerForActivityResult
            val uuids = data.getStringArrayListExtra(MediaSelectionActivity.EXTRA_RESULT_UUIDS) ?: return@registerForActivityResult
            val forDelete = data.getBooleanExtra(MediaSelectionActivity.EXTRA_RESULT_FOR_DELETE, false)
            if (forDelete) {
                val service = getXmppConnectionService() ?: return@registerForActivityResult
                val c = conversation ?: return@registerForActivityResult
                lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val messages = uuids.mapNotNull { service.databaseBackend.getMessage(c, it) }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        if (messages.isNotEmpty()) state.deleteGroupTarget.value = messages
                    }
                }
            } else {
                state.pendingSelectionMerge.value = uuids
            }
        }

    override fun onOpenMediaSelector(messages: List<Message>, forDelete: Boolean) {
        val c = conversation ?: return
        val uuids = messages.mapNotNull { it.getUuid() }
        if (uuids.isEmpty()) return
        mediaSelectionLauncher.launch(
            MediaSelectionActivity.launch(requireContext(), c.getUuid(), uuids, forDelete)
        )
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (pendingSharedUris.isNotEmpty()) {
            val uris = pendingSharedUris
            val mimeType = pendingSharedMimeType
            pendingSharedUris = emptyList()
            pendingSharedMimeType = null
            stageUris(uris, if (mimeType?.startsWith("image/") == true) Attachment.Type.IMAGE else Attachment.Type.FILE)
        }
    }

    private fun publishActivityStatus(
        type: eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type,
        progress: Int? = null,
    ) {
        conversation?.let {
            eu.siacs.conversations.xmpp.manager.ActivityStatusManager.send(it, type, progress)
        }
    }

    private fun clearActivityStatus() =
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CLEAR)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val composeView = ComposeView(requireContext())
        ConversationScreenHelper.setup(composeView, state, this)
        return composeView
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireActivity().onBackPressedDispatcher.addCallback(this, navigationBackCallback)
        if (savedInstanceState != null) {
            pendingConversationUuid = savedInstanceState.getString(STATE_CONVERSATION_UUID)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val uuid = conversation?.getUuid() ?: pendingConversationUuid
        if (uuid != null) outState.putString(STATE_CONVERSATION_UUID, uuid)
    }

    override fun onResume() {
        super.onResume()
        val opened = conversation
        if (opened?.getStatus() == Conversation.STATUS_ARCHIVED) {
            (activity as? ConversationsActivity)?.onConversationArchived(opened)
            return
        }
        dismissOpenedChatNotification()
        // Read-marking is now progressive (see onMarkReadUpTo / the viewport-tracking effect in
        // MessageList) — it fires as soon as the first layout pass populates visibleItemsInfo,
        // which happens right after this anyway, so there's no blanket "mark everything read"
        // call here anymore. That used to mark a whole unread backlog as read the instant the
        // conversation opened, before the user had actually scrolled up to see any of it.
        val activity = activity ?: return
        val color = com.google.android.material.elevation.SurfaceColors.SURFACE_2.getColor(activity)
        activity.window.statusBarColor = color
        val isLight = (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) !=
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        androidx.core.view.WindowInsetsControllerCompat(activity.window, activity.window.decorView)
            .isAppearanceLightStatusBars = isLight
        AudioPlaybackController.onTransition = ::handleListenTransition
        // The first time a chat opens its fragment is created in the same step as reInit, so it is not attached
        // yet there: the offer to add the person to the address book is made here.
        conversation?.let {
            restoreVoiceDraft(it)
            maybeOfferAddressBook(it)
        }
    }

    override fun onPause() {
        pauseActiveRecording()
        stopRecordingPreview()
        storeNextMessage()
        val current = conversation
        if (current != null) getXmppConnectionService()?.databaseBackend?.updateConversation(current)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        state.sendLaunches.clear(keepGeometry = true)
        onAttachmentMenuActivity(false, false)
        // pauseForBackground() fires a PAUSED transition; keep the handler registered until
        // after it runs so backgrounding mid-listen still sends a best-effort "paused" stanza.
        val fullReactionPickerOpen =
            (parentFragmentManager.findFragmentByTag(AddReactionDialogFragment.TAG) as? AddReactionDialogFragment)
                ?.fullPickerOpen == true ||
                (parentFragmentManager.findFragmentByTag(QuickReactionDialogFragment.TAG) as? QuickReactionDialogFragment)
                    ?.fullPickerOpen == true
        if (!fullReactionPickerOpen) {
            AudioPlaybackController.pauseForBackground()
            AudioPlaybackController.onTransition = null
        }
        // Safety net for reInit()'s own save: this covers backgrounding the whole app (home
        // button, app switcher, screen off) without ever switching to a different conversation,
        // which reInit() never sees.
        storeNextMessage()
        // Same gap reInit() had for switching conversations mid-edit (see its own comment) applies
        // here too: backgrounding the app without explicitly cancelling or sending an in-progress
        // edit never sent a "stop", leaving the peer's copy of that message marked as
        // remotely-being-edited forever.
        state.correcting.value?.let(::onEditingStopped)
        state.correcting.value = null
    }

    override fun onDestroyView() {
        state.roundVideoOpen.value = false
        val navigation = ChatNavigationMotion.ticket
        if (navigation?.direction == ChatNavigationMotion.Direction.RETURNING &&
            ChatNavigationMotion.returnMode != ChatNavigationMotion.ReturnMode.GESTURE &&
            ChatNavigationMotion.returnMode != ChatNavigationMotion.ReturnMode.CANCELLED) {
            ChatNavigationMotion.showReturnOverlayInList()
        }
        navigationReturnAnimator?.cancel()
        navigationReturnAnimator = null
        super.onDestroyView()
    }

    /** Persists whatever's currently in the composer as this conversation's draft (XMPP
     * concept: Conversation.setNextMessage — an in-DB attribute, not just in-memory state, so it
     * survives the app being killed) so leaving without sending doesn't silently lose it. Mirrors
     * the old ConversationFragment.storeNextMessage(): skipped for archived conversations and for
     * a MUC room not yet joined, since a draft has nothing meaningful to attach to there. Returns
     * whether anything actually changed, purely so callers can skip a pointless DB write. */
    private fun storeNextMessage(): Boolean {
        val c = conversation ?: return false
        val service = getXmppConnectionService() ?: return false
        val msg = state.getInput()
        val participating = c.getMode() == Conversational.MODE_SINGLE || c.mucOptions.participating()
        if (c.getStatus() != Conversation.STATUS_ARCHIVED && participating && c.setNextMessage(msg)) {
            service.updateConversation(c)
            return true
        }
        return false
    }

    private fun handleListenTransition(uuid: String, wireState: String) {
        val message = conversation?.findMessageWithUuid(uuid) ?: return
        if (message.status != Message.STATUS_RECEIVED) return
        if (message.mimeType?.startsWith("audio/") != true) return
        if (wireState == ListenStatusManager.WIRE_LISTENED) {
            ListenStatusManager.markLocallyListened(uuid)
            message.listenStatus = Message.LISTEN_STATUS_LISTENED
            getXmppConnectionService()?.updateMessage(message, false)
        }
        sendListenStatusStanza(message, wireState)
    }

    /** Tells the sender what we're doing with their voice message. 1:1 chats only — in group
     * rooms this would broadcast listening habits to everyone present. Only ever fires for
     * INCOMING messages (playing back your own sent message says nothing useful to anyone). */
    private fun sendListenStatusStanza(message: Message, wireState: String) {
        val service = getXmppConnectionService() ?: return
        val c = message.conversation as? Conversation ?: return
        if (c.getMode() != eu.siacs.conversations.entities.Conversational.MODE_SINGLE) return
        val packet = im.conversations.android.xmpp.model.stanza.Message()
        packet.setFrom(c.getAccount().jid)
        packet.setTo(message.counterpart.asBareJid())
        val el = eu.siacs.conversations.xml.Element(
            "listening",
            eu.siacs.conversations.xml.Namespace.IMPULSE_LISTEN_STATUS,
        )
        // Reference the id the sender knows their message by: their uuid, which arrived on our
        // side as remoteMsgId. (Same reasoning as editing indicators and retractions — a local
        // uuid means nothing to the other device.)
        el.setAttribute("id", message.remoteMsgId ?: message.getUuid())
        el.setAttribute("state", wireState)
        packet.addChild(el)
        // Ephemeral transitions (listening/paused) are worthless hours later — don't archive
        // them. The terminal "listened" is the one worth delivering even if the sender is
        // offline right now, like a displayed marker.
        if (wireState == ListenStatusManager.WIRE_LISTENED) {
            packet.addExtension(im.conversations.android.xmpp.model.hints.Store())
        } else {
            packet.addExtension(im.conversations.android.xmpp.model.hints.NoStore())
        }
        service.sendMessagePacket(c.getAccount(), packet)
    }

    private val offeredAddressBook = HashSet<String>()

    /**
     * Somebody in the roster who is not in the phone's address book yet: once, offer to add them (Add / Ignore).
     * With the contacts permission the address book is checked first (nothing is offered for someone who is there);
     * without it the offer comes anyway, and "Add" asks for the permission.
     */
    private fun maybeOfferAddressBook(c: Conversation) {
        val ctx = context ?: return
        if (c.getMode() != Conversational.MODE_SINGLE) return
        val contact = c.getContact()
        if (!contact.showInContactList()) return
        val address = c.getAddress().asBareJid().toString()
        if (AddressBook.isHandled(ctx, address) || AddressBook.isSnoozed(ctx, address) || address in offeredAddressBook) return
        val name = contact.getDisplayName()
        viewLifecycleOwner.lifecycleScope.launch {
            // Without the permission the address book cannot be looked in: the offer comes anyway, and the question
            // about the permission is asked when "Add" is tapped.
            val present = AddressBook.hasPermission(ctx) &&
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { AddressBook.hasAddress(ctx, address) }
            if (present) {
                AddressBook.markHandled(ctx, address)
            } else if (isAdded && this@ConversationComposeFragment.conversation === c) {
                // Counted as offered only once it was really shown (it can be skipped while the screen is busy).
                if (AddToAddressBookDialogFragment.show(requireActivity(), name, address, null, offer = true)) {
                    offeredAddressBook.add(address)
                }
            }
        }
    }

    fun reInit(conversation: Conversation, extras: Bundle) {
        val switchedConversation = this.conversation !== conversation
        if (switchedConversation) {
            state.roundVideoOpen.value = false
            onAttachmentMenuActivity(false, false)
            // A draft in this recorder belongs to the previous chat.
            if (state.recordingState.value is RecordingUiState.Active) {
                clearActivityStatus()
                pauseActiveRecording()
                stopRecordingPreview()
                recordingSegments.clear()
                state.recordingState.value = RecordingUiState.Idle
            }
            state.sendLaunches.clear()
            // Persist whatever was sitting unsent in the composer against the conversation we're
            // leaving (this.conversation, still the old one at this point) before switching away
            // from it — otherwise navigating away silently threw the draft out.
            storeNextMessage()
            historyLoad?.cancel()
            historyGeneration++
            state.requestScrollToUuid.value = null
            state.pendingRemovalUuids.clear()
            state.update(conversation, emptyList())
            state.replyingTo.value = null
            // Abandoning an edit by switching conversations (rather than explicitly cancelling or
            // sending it) still needs its own "stop" sent — otherwise the peer's copy of this
            // message is left marked as remotely-being-edited forever, since nothing else will
            // ever tell them we stopped.
            state.correcting.value?.let(::onEditingStopped)
            state.correcting.value = null
            val participating = conversation.getMode() == Conversational.MODE_SINGLE ||
                conversation.mucOptions.participating()
            // Restore whatever draft the conversation we're switching *to* was holding, instead
            // of always starting blank — same "participating" guard as the draft's own display in
            // the chat list (a MUC you haven't joined has nothing meaningful to draft into).
            state.setInput(if (participating) conversation.getNextMessage() else "")
        }
        this.conversation = conversation
        dismissOpenedChatNotification()
        if (switchedConversation) restoreVoiceDraft(conversation)
        this.pendingConversationUuid = null
        conversation.messagesLoaded.set(true)
        // The fragment may not be attached yet on the first open (see onResume): then this does nothing.
        maybeOfferAddressBook(conversation)
        val text = extras.getString(Intent.EXTRA_TEXT)
        if (!text.isNullOrBlank() &&
            !extras.getBoolean(ConversationsActivity.EXTRA_DO_NOT_APPEND, false)
        ) {
            state.setInput(text)
        }
        val sharedUris: List<Uri> = run {
            @Suppress("DEPRECATION")
            val list = extras.getParcelableArrayList<Uri>(Intent.EXTRA_STREAM)
            if (!list.isNullOrEmpty()) list
            else {
                @Suppress("DEPRECATION")
                listOfNotNull(extras.getParcelable<Uri>(Intent.EXTRA_STREAM))
            }
        }
        if (sharedUris.isNotEmpty()) {
            val mimeType = extras.getString(ConversationsActivity.EXTRA_TYPE)
            if (context != null) {
                stageUris(sharedUris, if (mimeType?.startsWith("image/") == true) Attachment.Type.IMAGE else Attachment.Type.FILE)
            } else {
                pendingSharedUris = sharedUris
                pendingSharedMimeType = mimeType
            }
        }
        val nick = extras.getString(ConversationsActivity.EXTRA_NICK)
        if (!nick.isNullOrEmpty()) {
            if (extras.getBoolean(ConversationsActivity.EXTRA_IS_PRIVATE_MESSAGE, false)) {
                val address = conversation.getAddress()
                try {
                    privateMessageWith(
                        eu.siacs.conversations.xmpp.Jid.of(
                            address.getLocal(),
                            address.getDomain(),
                            nick,
                        )
                    )
                } catch (_: IllegalArgumentException) {}
            } else if (conversation.mucOptions.participating() ||
                conversation.getNextCounterpart() != null
            ) {
                highlightInConference(nick)
            }
        }
        if (ConversationsActivity.POST_ACTION_RECORD_VOICE ==
            extras.getString(ConversationsActivity.EXTRA_POST_INIT_ACTION)
        ) {
            onStartRecording()
        }
        // Notification tap deep-linking to a specific message (NotificationService's
        // createContentIntent) -- reuses the exact same scroll+highlight mechanism a tapped reply
        // card already triggers, including its "message not in the currently loaded window yet"
        // fallback, rather than just opening the conversation at its default (bottom) position.
        val messageUuid = extras.getString(ConversationsActivity.EXTRA_MESSAGE_UUID)
        val messageTime = extras.getLong(ConversationsActivity.EXTRA_MESSAGE_TIME, 0L)
        if (!messageUuid.isNullOrEmpty()) {
            if (messageTime > 0) {
                // From message search: the message may be far back in history.
                refreshMessages()
                scrollToMessage(messageUuid, messageTime, replyToIt = false)
            } else {
                conversation.findMessageWithUuid(messageUuid)?.let(::onScrollToMessage)
            }
        }
        val replyUuid = extras.getString(ConversationsActivity.EXTRA_REPLY_TO_UUID)
        if (!replyUuid.isNullOrEmpty() && messageTime > 0) {
            refreshMessages()
            scrollToMessage(replyUuid, messageTime, replyToIt = true)
        }
        refreshMessages()
    }

    /** Switches the composer to a private message addressed to the given MUC participant. */
    fun privateMessageWith(counterpart: eu.siacs.conversations.xmpp.Jid) {
        val c = conversation ?: return
        eu.siacs.conversations.xmpp.manager.ChatStateManager.send(c, Config.DEFAULT_CHAT_STATE)
        c.setNextCounterpart(counterpart)
        state.setInput("")
        refreshMessages()
    }

    private fun highlightInConference(nick: String) {
        val current = state.getInput()
        state.setInput(
            when {
                current.isBlank() -> "$nick: "
                current.endsWith(" ") -> "$current$nick "
                else -> "$current $nick "
            }
        )
    }

    fun getConversation(): Conversation? = conversation

    fun onArrowUpCtrlPressed(): Boolean = false

    override fun refresh() {
        refreshMessages()
    }

    override fun onBackendConnected() {
        val service = getXmppConnectionService() ?: return
        dismissOpenedChatNotification()
        val uuid = pendingConversationUuid
        if (conversation == null && uuid != null) {
            val restored = service.findConversationByUuidReliable(uuid)
            if (restored != null) {
                reInit(restored, Bundle())
                return
            }
        }
        refreshMessages()
    }

    private fun refreshMessages() {
        val c = conversation
        if (c == null) {
            state.update(null, emptyList())
            return
        }
        try {
            addSupportContactIfNeeded(c)
        } catch (_: RuntimeException) {
            // best effort; the banner still offers "Add to contacts"
        }
        val freshList = ArrayList<Message>()
        c.populateWithMessages(freshList)
        // Clean up foreign rows retained in memory by an earlier build; never animate them in.
        freshList.filter { it.getConversationUuid() != c.getUuid() }.forEach { c.remove(it) }
        freshList.removeAll { it.getConversationUuid() != c.getUuid() }
        // A message that just disappeared from conversation.messages between this refresh and
        // the last one -- a remote retraction/moderation reaching us, most commonly -- would
        // otherwise just vanish the instant this runs, with no chance for MessageRow's delete
        // slide-out (see ConversationScreen's animatedDelete()) to play at all, since that
        // mechanism only fires for deletions *we* initiate through a delete sheet. Detect it here
        // instead and give it the same animated exit: keep showing the message a little longer
        // (spliced back into `merged` at roughly its old chronological position) while marking it
        // pendingRemoval, then do the real, fully up-to-date refresh once the exit's had time to
        // play. Excludes uuids already pending -- that's our own delete flow already handling it,
        // don't double up.
        val previous = messagesForConversation(c.getUuid(), state.messages.value)
        val previousUuids = previous.mapNotNull { it.getUuid() }.toSet()
        val freshUuids = freshList.mapNotNull { it.getUuid() }.toSet()
        val newlyGone = (previousUuids - freshUuids) - state.pendingRemovalUuids.toSet()
        val list: List<Message>
        if (newlyGone.isNotEmpty()) {
            val goneMessages = previous.filter { it.getUuid() in newlyGone }
            val merged = ArrayList(freshList)
            for (gone in goneMessages) {
                val insertAt = merged.indexOfFirst { it.timeSent > gone.timeSent }
                if (insertAt == -1) merged.add(gone) else merged.add(insertAt, gone)
            }
            list = merged
            state.pendingRemovalUuids.addAll(newlyGone)
            val generation = historyGeneration
            lifecycleScope.launch {
                kotlinx.coroutines.delay(280)
                if (conversation !== c || historyGeneration != generation) return@launch
                state.pendingRemovalUuids.removeAll(newlyGone)
                refreshMessages()
            }
        } else {
            list = freshList
        }
        state.update(c, list)
        // Sync remote-editing indicators: in-memory map (live) OR persisted DB flag (survives navigation)
        val service = getXmppConnectionService()
        val indicators = service?.remoteEditingIndicators
        val selfChat = c.getMode() == Conversational.MODE_SINGLE &&
            c.getAddress().asBareJid() == c.getAccount().jid.asBareJid()
        for (msg in list) {
            val uuid = msg.getUuid() ?: continue
            val active = indicators?.get(uuid) == true || msg.isRemoteEditing()
            if (selfChat && active) service?.updateRemoteEditingIndicator(uuid, false)
            state.setRemoteEditing(uuid, active && !selfChat)
        }
        refreshPinned()
    }

    private fun markRead() {
        val c = conversation ?: return
        if (!isResumed) return
        val activity = activity as? OnConversationRead ?: return
        val lastUuid = state.messages.value.lastOrNull()?.getUuid()
        activity.onConversationRead(c, lastUuid ?: "")
        state.unreadCount.intValue = 0
    }

    private fun dismissOpenedChatNotification() {
        if (!isResumed) return
        val opened = conversation ?: return
        getXmppConnectionService()?.notificationService?.dismissOpenedChatNotification(opened)
    }

    override fun onMarkReadUpTo(uuid: String) {
        if (!isResumed) return
        val activity = activity as? OnConversationRead ?: return
        activity.onConversationRead(conversation ?: return, uuid)
    }

    // ---- ConversationScreenListener ----

    override fun onBackPressed() {
        performConversationBack()
    }

    private fun performConversationBack(fromPredictiveGesture: Boolean = false) {
        val c = conversation
        val activity = requireActivity()
        val returnStarted = c != null && !ConversationsActivity.isTabletView(activity) &&
            if (fromPredictiveGesture) {
                ChatNavigationMotion.ticket?.direction == ChatNavigationMotion.Direction.RETURNING
            } else {
                ChatNavigationMotion.beginReturn(c)
            }
        if (returnStarted) {
            if (fromPredictiveGesture) {
                ChatNavigationMotion.commitReturn()
                predictiveReturnActive = false
            }
            // Keep chat content opaque inside the shrinking row-shaped aperture. The list below
            // remains visible outside it, and shares the same live progress for the moving identity.
            val returnTicket = ChatNavigationMotion.ticket
            animateNavigationReturn(1f, if (fromPredictiveGesture) 150L else 310L) {
                navigationBackCallback.isEnabled = false
                activity.onBackPressedDispatcher.onBackPressed()
                Handler(Looper.getMainLooper()).postDelayed({ returnTicket?.let(ChatNavigationMotion::clear) }, 90L)
            }
        } else {
            navigationBackCallback.isEnabled = false
            activity.onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun animateNavigationReturn(target: Float, durationMs: Long, onEnd: () -> Unit) {
        navigationReturnAnimator?.cancel()
        navigationReturnAnimator = ValueAnimator.ofFloat(ChatNavigationMotion.returnProgress, target).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener { animator ->
                ChatNavigationMotion.updateReturnProgress(animator.animatedValue as Float, Float.NaN)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) { cancelled = true }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!cancelled) {
                        navigationReturnAnimator = null
                        onEnd()
                    }
                }
            })
            start()
        }
    }

    override suspend fun onScheduleMessage(at: Long, voice: Boolean): Boolean {
        val target = conversation ?: return false
        val ctx = context ?: return false
        val draft = state.getInput()
        val staged = state.attachments.toList()
        val worker = eu.siacs.conversations.worker.ScheduledReminderWorker.Companion
        if (!state.canSchedule(target)) return false
        if (target.nextEncryption == Message.ENCRYPTION_AXOLOTL &&
            trustKeysIfNeeded(target) {}
        ) return false
        if (!voice) {
            val saved = worker.enqueue(ctx.applicationContext, target, draft.trim(), at, staged)
            if (saved && conversation === target) {
                state.attachments.removeAll(staged.toSet())
                if (state.getInput() == draft) {
                    state.setInput("")
                    onInputChanged("")
                }
            }
            return saved
        }

        if (sendingVoiceDraft || state.recordingDiscarding.value) return false
        val duration = VoiceRecordingPolicy.activeDuration(recordingStartMs,
            android.os.SystemClock.elapsedRealtime(), totalPausedMs, pauseStartMs)
        if (!VoiceRecordingPolicy.canSend(duration)) return false
        stopRecordingPreview()
        pauseActiveRecording()
        val segments = recordingSegments.toList()
        if (segments.isEmpty()) return false
        val preferences = voiceDraftPreferences()
        val draftId = target.getUuid()
        val savedDraft = preferences.getString(draftId, null)
        val opus = eu.siacs.conversations.Config.USE_OPUS_VOICE_MESSAGES &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val output = eu.siacs.conversations.persistance.FileBackend.Cache(ctx).recording(
            if (opus) MediaRecorder.OutputFormat.OGG else MediaRecorder.OutputFormat.MPEG_4,
        )
        sendingVoiceDraft = true
        return try {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                VoiceDraftAudio.join(segments, output, opus)
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
            val attachments = Attachment.of(ctx, uri, Attachment.Type.RECORDING)
            val saved = attachments.isNotEmpty() &&
                worker.enqueue(ctx.applicationContext, target, "", at, attachments)
            if (saved && preferences.getString(draftId, null) == savedDraft) {
                preferences.edit().remove(draftId).commit()
                segments.forEach { it.delete() }
                if (conversation === target) {
                    recordingSegments.clear()
                    state.recordingState.value = RecordingUiState.Idle
                    clearActivityStatus()
                }
            }
            saved
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        } finally {
            output.delete()
            sendingVoiceDraft = false
        }
    }

    override fun onSendTextMessage(body: String) {
        val c = conversation ?: return
        if (body.isBlank() || state.getInput().trim() != body) return
        val service = getXmppConnectionService() ?: return
        when (c.nextEncryption) {
            Message.ENCRYPTION_AXOLOTL -> {
                if (trustKeysIfNeeded(c) { if (conversation === c) onSendTextMessage(body) }) return
            }
            Message.ENCRYPTION_PGP -> {
                // OpenPGP sending is not wired into the Compose screen yet.
                Toast.makeText(requireContext(), R.string.openpgp_error, Toast.LENGTH_SHORT).show()
                return
            }
        }
        val correcting = state.correcting.value
        val message: Message
        if (correcting != null) {
            onEditingStopped(correcting)
            message = correcting
            // Captured before the body overwrite and the uuid reassignment right below -- same
            // mechanism as MessageParser's received-correction path, see Message's own doc
            // comment on the field.
            message.pendingMorphFromBody = message.getBody()
            message.setBody(body)
            message.putEdited(message.getUuid(), message.serverMsgId)
            message.replaceUuid(java.util.UUID.randomUUID().toString())
        } else {
            message = Message(c, body, c.nextEncryption)
            Message.configurePrivateMessage(message)
        }
        val reply = state.replyingTo.value
        if (reply != null) {
            // XEP-0461: for received messages, use remoteMsgId (the sender's original stanza id)
            // — both sides know it. Our server's archive id (serverMsgId) is meaningless to the
            // sender's client. For own sent messages, use serverMsgId ?? uuid (uuid = stanza id).
            val replyId = if (reply.status == Message.STATUS_RECEIVED) {
                reply.remoteMsgId ?: reply.serverMsgId ?: reply.getUuid()
            } else {
                reply.serverMsgId ?: reply.getUuid()
            }
            message.setRepliedTo(replyId)
        }
        service.sendMessage(message)
        state.onTextSent(body, message.getUuid(), c.getUuid(), AppearanceState.fullEffects)
        if (state.composerEditor == null && state.getInput().isEmpty()) onInputChanged("")
        c.getAccount().xmppConnection
            .getManager(eu.siacs.conversations.xmpp.manager.ReplyStatusManager::class.java)
            ?.clearAfterSend(c.getAddress())
        state.replyingTo.value = null
        state.correcting.value = null
        refreshMessages()
        markRead()
    }

    override fun onStartRecording() {
        // Material's recording transition removes the native EditText composer from the view
        // hierarchy. If it remains the focused View while that happens, Android performs a focus
        // search and can hand focus to the list's Material search field underneath/alongside this
        // fragment. That expands search even though this tap correctly started recording. Clear
        // the native focus (and its IME) *before* the recording state replaces the composer.
        activity?.currentFocus?.let { focused ->
            val token = focused.windowToken
            focused.clearFocus()
            if (token != null) {
                requireContext()
                    .getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    ?.hideSoftInputFromWindow(token, 0)
            }
        }
        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onOpenRoundVideo() {
        if (sendingVoiceDraft || state.recordingDiscarding.value) return
        pauseActiveRecording()
        stopRecordingPreview()
        state.roundVideoOpen.value = true
    }

    override fun onCloseRoundVideo(resumeVoice: Boolean) {
        state.roundVideoOpen.value = false
        val voice = state.recordingState.value as? RecordingUiState.Active ?: return
        if (resumeVoice && voice.paused) onPauseRecording()
        else if (!resumeVoice) onCancelRecording()
    }

    override fun onSendRoundVideo(file: java.io.File) {
        val target = conversation ?: run { file.delete(); return }
        if (state.recordingState.value is RecordingUiState.Active) {
            clearRecordingDraft()
            state.recordingState.value = RecordingUiState.Idle
        }
        val context = context ?: run { file.delete(); return }
        if (target.nextEncryption == Message.ENCRYPTION_AXOLOTL &&
            trustKeysIfNeeded(target, onCancel = { file.delete() }) {
                if (conversation === target) onSendRoundVideo(file) else file.delete()
            }
        ) return
        val attachment = Attachment.of(context, Uri.fromFile(file), Attachment.Type.FILE)
            .firstOrNull() ?: run { file.delete(); return }
        state.recordingDiscarding.value = true
        commitAttachments(listOf(attachment), onVoicePrepared = {
            file.delete()
            state.recordingDiscarding.value = false
        })
    }

    override fun onPauseRecording() {
        if (state.recordingDiscarding.value || sendingVoiceDraft) return
        val recording = state.recordingState.value as? RecordingUiState.Active ?: return
        if (!recording.paused) {
            pauseActiveRecording()
        } else {
            stopRecordingPreview()
            startNativeRecording(resuming = true)
        }
    }

    private fun pauseActiveRecording() {
        val recording = state.recordingState.value as? RecordingUiState.Active ?: return
        if (recording.paused || state.recordingDiscarding.value) return
        // Finalize the segment so both Ogg and MP4 can be previewed and resumed.
        pauseStartMs = android.os.SystemClock.elapsedRealtime()
        if (stopRecordingSession(save = true)) recordingFile?.let { recordingSegments += it }
        recordingFile = null
        clearActivityStatus()
        val elapsed = VoiceRecordingPolicy.activeDuration(
            recordingStartMs, pauseStartMs, totalPausedMs, pauseStartMs,
        )
        state.recordingState.value = RecordingUiState.Active(elapsed, paused = true)
        if (recordingSegments.isNotEmpty()) saveVoiceDraft(elapsed)
    }

    override fun onSetReplyStatus(code: String, clearOnSend: Boolean) {
        val c = conversation ?: return
        if (c.getMode() != Conversational.MODE_SINGLE) return
        // A connection can still be coming up while this screen is already interactive. The
        // manager is registered for every normal connection; this guard makes that brief state
        // a normal "connect" outcome rather than a tap-triggered crash.
        val sent = c.getAccount().xmppConnection
            .getManager(eu.siacs.conversations.xmpp.manager.ReplyStatusManager::class.java)
            ?.send(c.getAddress(), code, clearOnSend) ?: false
        if (sent) {
            state.onReplyStatusChosen(code)
            // Explicitly invalidate both composer implementations after the manager persists
            // the local status. This also covers hosts whose backdrop/menu composition is not
            // observing the ReplyStatuses snapshot map while its menu is open.
            state.revision.intValue++
        }
        else context?.let { Toast.makeText(it, R.string.reply_status_offline, Toast.LENGTH_SHORT).show() }
    }

    override fun onCancelRecording() {
        if (state.recordingDiscarding.value || sendingVoiceDraft) return
        conversation?.let {
            eu.siacs.conversations.xmpp.manager.ActivityStatusManager.send(
                it, eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CLEAR,
            )
        }
        stopRecordingSession(save = false)
        clearRecordingDraft()
        state.recordingDiscarding.value = true
        lifecycleScope.launch {
            kotlinx.coroutines.delay(if (AppearanceState.fullEffects) 320 else 0)
            state.recordingState.value = RecordingUiState.Idle
            state.recordingDiscarding.value = false
        }
    }

    override fun onSendRecording() {
        if (state.recordingDiscarding.value || sendingVoiceDraft) return
        if (state.recordingState.value !is RecordingUiState.Active) return
        val duration = VoiceRecordingPolicy.activeDuration(recordingStartMs,
            android.os.SystemClock.elapsedRealtime(), totalPausedMs, pauseStartMs)
        // An early second tap is ignored: keep the microphone and recording session alive.
        if (!VoiceRecordingPolicy.canSend(duration)) return
        val launchOrigin = state.sendLaunches.voiceOrigin
        val launchTimer = recordingTimerText(duration)
        stopRecordingPreview()
        pauseActiveRecording()
        conversation?.let {
            eu.siacs.conversations.xmpp.manager.ActivityStatusManager.send(
                it, eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_AUDIO, 0,
            )
        }
        val ctx = context ?: return
        val targetConversation = conversation ?: return
        val preferences = voiceDraftPreferences()
        val draftId = targetConversation.getUuid()
        val savedDraft = preferences.getString(draftId, null)
        val segments = recordingSegments.toList()
        if (segments.isEmpty()) return
        val opus = eu.siacs.conversations.Config.USE_OPUS_VOICE_MESSAGES && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val output = eu.siacs.conversations.persistance.FileBackend.Cache(ctx).recording(
            if (opus) MediaRecorder.OutputFormat.OGG else MediaRecorder.OutputFormat.MPEG_4)
        sendingVoiceDraft = true
        lifecycleScope.launch {
            var retained: java.io.File? = null
            try {
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    VoiceDraftAudio.join(segments, output, opus)
                }
                if (conversation !== targetConversation || !isAdded) return@launch
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
                val attachment = Attachment.of(ctx, uri, Attachment.Type.RECORDING).firstOrNull()
                if (attachment == null) throw java.io.IOException()
                commitAttachments(listOf(attachment), voiceOrigin = launchOrigin, voiceTimer = launchTimer,
                    onVoicePrepared = { success ->
                        sendingVoiceDraft = false
                        if (success && preferences.getString(draftId, null) == savedDraft) {
                            preferences.edit().remove(draftId).commit()
                            segments.forEach { it.delete() }
                            if (conversation === targetConversation) {
                                recordingSegments.clear()
                                state.recordingState.value = RecordingUiState.Idle
                            }
                        }
                        file.delete()
                    })
                retained = file
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (_: Exception) {
                targetConversation?.let {
                    eu.siacs.conversations.xmpp.manager.ActivityStatusManager.send(
                        it, eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CLEAR,
                    )
                }
                Toast.makeText(ctx, R.string.unable_to_save_recording, Toast.LENGTH_SHORT).show()
            } finally {
                if (retained == null) sendingVoiceDraft = false
                if (output != retained) output.delete()
            }
        }
    }

    private fun startNativeRecording(resuming: Boolean = false) {
        if (mediaRecorder != null) return
        val ctx = context ?: return
        val outputFormat =
            if (eu.siacs.conversations.Config.USE_OPUS_VOICE_MESSAGES &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            ) {
                MediaRecorder.OutputFormat.OGG
            } else {
                MediaRecorder.OutputFormat.MPEG_4
            }
        val file = newRecordingFile(ctx, outputFormat)
        recordingFile = file

        @Suppress("DEPRECATION")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(ctx)
        } else {
            MediaRecorder()
        }
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        } catch (e: RuntimeException) {
            recorder.release()
            Toast.makeText(ctx, R.string.unable_to_start_recording, Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            recorder.setPrivacySensitive(true)
        }
        if (eu.siacs.conversations.Config.USE_OPUS_VOICE_MESSAGES &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        ) {
            recorder.setOutputFormat(MediaRecorder.OutputFormat.OGG)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            recorder.setAudioEncodingBitRate(32_000)
        } else {
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.HE_AAC)
            recorder.setAudioSamplingRate(24_000)
            recorder.setAudioEncodingBitRate(28_000)
        }
        recorder.setOutputFile(file.absolutePath)
        try {
            recorder.prepare()
            recorder.start()
        } catch (e: Exception) {
            recorder.release()
            Toast.makeText(ctx, R.string.unable_to_start_recording, Toast.LENGTH_SHORT).show()
            return
        }

        mediaRecorder = recorder
        if (resuming) totalPausedMs += android.os.SystemClock.elapsedRealtime() - pauseStartMs
        else {
            clearRecordingDraft()
            recordingEnvelope.clear()
            state.recordingBars.value = emptyList()
            recordingStartMs = android.os.SystemClock.elapsedRealtime()
            totalPausedMs = 0L
        }
        pauseStartMs = 0L
        state.recordingState.value = RecordingUiState.Active(
            VoiceRecordingPolicy.activeDuration(recordingStartMs, android.os.SystemClock.elapsedRealtime(), totalPausedMs, 0), paused = false)
        conversation?.let {
            eu.siacs.conversations.xmpp.manager.ActivityStatusManager.send(
                it, eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.RECORDING_AUDIO,
            )
        }
        startRecordingTimer()
    }

    private fun startRecordingTimer() {
        timerJob?.cancel()
        timerJob = lifecycleScope.launch {
            while (true) {
                val elapsed = VoiceRecordingPolicy.activeDuration(recordingStartMs,
                    android.os.SystemClock.elapsedRealtime(), totalPausedMs, pauseStartMs)
                val current = state.recordingState.value
                if (current is RecordingUiState.Active && !current.paused) {
                    val amplitude = try { mediaRecorder?.maxAmplitude ?: 0 } catch (_: RuntimeException) { 0 }
                    recordingEnvelope.add(amplitude)
                    state.recordingBars.value = recordingEnvelope.bars()
                    state.recordingState.value = RecordingUiState.Active(elapsed, paused = false)
                }
                kotlinx.coroutines.delay(100)
            }
        }
    }

    private fun newRecordingFile(ctx: android.content.Context, format: Int): java.io.File {
        val directory = java.io.File(ctx.filesDir, "voice_drafts")
        directory.mkdirs()
        val extension = if (format == MediaRecorder.OutputFormat.OGG) ".oga" else ".m4a"
        return java.io.File.createTempFile("VOICE_", extension, directory)
    }

    private fun clearRecordingDraft() {
        stopRecordingPreview()
        conversation?.let { voiceDraftPreferences().edit().remove(it.getUuid()).commit() }
        recordingSegments.forEach { it.delete() }
        recordingSegments.clear()
    }

    private fun stopRecordingPreview() {
        previewJob?.cancel(); previewJob = null
        recordingPreview?.release(); recordingPreview = null
        state.recordingPreviewPlaying.value = false
        state.recordingPreviewFraction.floatValue = 0f
    }

    override fun onPreviewRecording() {
        val recording = state.recordingState.value as? RecordingUiState.Active ?: return
        if (!recording.paused || state.recordingDiscarding.value || recordingSegments.isEmpty()) return
        if (state.recordingPreviewPlaying.value) {
            try { recordingPreview?.pause() } catch (_: IllegalStateException) { stopRecordingPreview(); return }
            previewJob?.cancel()
            state.recordingPreviewPlaying.value = false
            return
        }
        fun ticker(beforeMs: Int) {
            previewJob?.cancel()
            previewJob = lifecycleScope.launch {
                while (state.recordingPreviewPlaying.value) {
                    val position = try { recordingPreview?.currentPosition ?: 0 } catch (_: IllegalStateException) { 0 }
                    state.recordingPreviewFraction.floatValue =
                        ((beforeMs + position).toFloat() / recording.elapsedMs.coerceAtLeast(1)).coerceIn(0f, 1f)
                    kotlinx.coroutines.delay(50)
                }
            }
        }
        // Resume an existing preview without resetting its current segment or playhead.
        recordingPreview?.let { player ->
            try {
                player.start(); state.recordingPreviewPlaying.value = true
                val before = (state.recordingPreviewFraction.floatValue * recording.elapsedMs).toInt() - player.currentPosition
                ticker(before.coerceAtLeast(0))
            } catch (_: Exception) { stopRecordingPreview() }
            return
        }
        fun playSegment(index: Int, beforeMs: Int) {
            if (index >= recordingSegments.size) { stopRecordingPreview(); return }
            val player = android.media.MediaPlayer()
            recordingPreview = player
            try {
                player.setDataSource(recordingSegments[index].absolutePath)
                player.prepare()
                player.setOnErrorListener { _, _, _ -> stopRecordingPreview(); true }
                player.setOnCompletionListener {
                    if (recordingPreview === player) {
                        val duration = player.duration
                        player.release(); recordingPreview = null
                        playSegment(index + 1, beforeMs + duration)
                    }
                }
                player.start()
                state.recordingPreviewPlaying.value = true
                ticker(beforeMs)
            } catch (_: Exception) {
                stopRecordingPreview()
                context?.let { Toast.makeText(it, R.string.audio_playback_failed, Toast.LENGTH_SHORT).show() }
            }
        }
        AudioPlaybackController.pauseForBackground()
        playSegment(0, 0)
    }

    private fun stopRecordingSession(save: Boolean): Boolean {
        timerJob?.cancel()
        timerJob = null
        val recorder = mediaRecorder ?: run {
            recordingFile?.delete()
            recordingFile = null
            return false
        }
        var stopped = false
        try {
            recorder.stop()
            stopped = true
        } catch (_: Exception) {
        } finally {
            recorder.release()
            mediaRecorder = null
        }
        val keep = save && stopped && (recordingFile?.length() ?: 0L) > 0L
        if (!keep) {
            recordingFile?.delete()
            recordingFile = null
        }
        return keep
    }

    private fun stageUris(uris: List<Uri>, type: Attachment.Type) {
        val context = context ?: return
        for (uri in uris) {
            state.attachments.addAll(Attachment.of(context, uri, type))
        }
    }

    override fun onCommitAttachments() {
        val c = conversation ?: return
        if (c.nextEncryption == Message.ENCRYPTION_AXOLOTL &&
            trustKeysIfNeeded(c) { onCommitAttachments() }
        ) {
            return
        }
        val attachments = state.attachments.toList()
        state.attachments.clear()
        // What is typed next to the attachments is their caption (see CaptionResolver).
        var caption = state.getInput().trim()
        if (caption.isNotEmpty() && c.nextEncryption == Message.ENCRYPTION_PGP) {
            Toast.makeText(requireContext(), R.string.openpgp_error, Toast.LENGTH_SHORT).show()
            caption = ""
        }
        if (caption.isNotEmpty()) state.setInput("")
        commitAttachments(attachments, caption)
    }

    private fun commitAttachments(attachments: List<Attachment>, caption: String = "",
        voiceOrigin: androidx.compose.ui.geometry.Rect? = null, voiceTimer: String = "",
        onVoicePrepared: ((Boolean) -> Unit)? = null) {
        val c = conversation ?: run { onVoicePrepared?.invoke(false); return }
        val service = getXmppConnectionService() ?: run { onVoicePrepared?.invoke(false); return }
        val context = context ?: run { onVoicePrepared?.invoke(false); return }
        val reply = state.replyingTo.value
        val replyId = if (reply != null) {
            if (reply.status == Message.STATUS_RECEIVED) {
                reply.remoteMsgId ?: reply.serverMsgId ?: reply.getUuid()
            } else {
                reply.serverMsgId ?: reply.getUuid()
            }
        } else null
        state.replyingTo.value = null
        attachments.firstOrNull()?.let { attachment ->
            val activityType = when (attachment.type) {
                Attachment.Type.RECORDING -> eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_AUDIO
                Attachment.Type.IMAGE -> eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_PHOTO
                Attachment.Type.FILE -> when (attachment.getMime()?.substringBefore('/')) {
                    "video" -> eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_VIDEO
                    "image" -> eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_PHOTO
                    "audio" -> eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_AUDIO
                    else -> eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.UPLOADING_FILE
                }
                Attachment.Type.LOCATION -> null
            }
            if (activityType != null) publishActivityStatus(activityType, 0)
        }
        val known = c.snapshotMessages().map { it.getUuid() }.toSet()
        val futures = ArrayList<com.google.common.util.concurrent.ListenableFuture<Void>>()
        for (attachment in attachments) {
            val future =
                when (attachment.type) {
                    // A place is just a geo: message (the old chat's logic), not an upload.
                    Attachment.Type.LOCATION -> service.attachLocationToConversation(c, attachment.uri)
                    Attachment.Type.IMAGE ->
                        service.attachImageToConversation(c, attachment.uri, attachment.mime, replyId)
                    else -> service.attachFileToConversation(c, attachment.uri, attachment.mime, replyId,
                        if (attachment.type == Attachment.Type.RECORDING && voiceOrigin != null &&
                            AppearanceState.fullEffects) {
                            java.util.function.Consumer { prepared ->
                                // Preparation is asynchronous. Never infer identity from whichever
                                // message happens to be newest, and never carry a flight into a new chat.
                                ContextCompat.getMainExecutor(context).execute {
                                    if (conversation === c && isResumed && AppearanceState.fullEffects) {
                                        state.sendLaunches.enqueue(prepared.getUuid(), c.getUuid(), voiceOrigin, voiceTimer, true)
                                    }
                                }
                            }
                        } else null)
                }
            futures.add(future)
            Futures.addCallback(
                future,
                object : FutureCallback<Void?> {
                    override fun onSuccess(result: Void?) {
                        onVoicePrepared?.invoke(true)
                        runOnUiThread {
                            c.getAccount().xmppConnection
                                .getManager(eu.siacs.conversations.xmpp.manager.ReplyStatusManager::class.java)
                                ?.clearAfterSend(c.getAddress())
                            refreshMessages()
                        }
                    }

                    override fun onFailure(t: Throwable) {
                        onVoicePrepared?.invoke(false)
                        runOnUiThread {
                            val ctx = getContext() ?: return@runOnUiThread
                            Toast.makeText(ctx, t.message, Toast.LENGTH_LONG).show()
                            // This is caught here, not an uncaught crash — ExceptionHandler's
                            // Thread.UncaughtExceptionHandler (and the "send crash report?" prompt
                            // it queues for next launch) never sees it, so it silently never
                            // reaches support unless we report it ourselves right here.
                            eu.siacs.conversations.utils.ExceptionHelper.reportCaughtException(
                                activity as? eu.siacs.conversations.ui.XmppActivity, t,
                            )
                        }
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        }
        if (caption.isNotEmpty()) {
            // Once every attachment has been prepared the text follows, linked to them.
            Futures.addCallback(
                Futures.successfulAsList(futures),
                object : FutureCallback<List<Void?>> {
                    override fun onSuccess(result: List<Void?>) {
                        val text = Message(c, caption, c.nextEncryption)
                        Message.configurePrivateMessage(text)
                        if (!service.sendCaption(c, text, known)) {
                            runOnUiThread { if (state.getInput().isEmpty()) state.setInput(caption) }
                        }
                        runOnUiThread {
                            refreshMessages()
                            markRead()
                        }
                    }

                    override fun onFailure(t: Throwable) {}
                },
                ContextCompat.getMainExecutor(context),
            )
        }
    }

    override fun onInputChanged(text: String) {
        val c = conversation ?: return
        if (getXmppConnectionService() == null) return
        if (state.correcting.value == null) storeNextMessage()
        typingPauseJob?.cancel()
        if (text.isEmpty() && lastComposedText.isNotEmpty()) {
            eu.siacs.conversations.xmpp.manager.ChatStateManager.send(
                c,
                Config.DEFAULT_CHAT_STATE,
            )
        } else if (text.isNotEmpty() && text != lastComposedText) {
            eu.siacs.conversations.xmpp.manager.ChatStateManager.send(
                c,
                im.conversations.android.xmpp.model.state.Composing::class.java,
            )
            typingPauseJob =
                viewLifecycleOwner.lifecycleScope.launch {
                    kotlinx.coroutines.delay(3000)
                    eu.siacs.conversations.xmpp.manager.ChatStateManager.send(
                        c,
                        im.conversations.android.xmpp.model.state.Paused::class.java,
                    )
                }
        }
        lastComposedText = text
    }

    /** Returns true when the OMEMO trust screen had to be opened first. */
    private fun trustKeysIfNeeded(
        conversation: Conversation,
        onCancel: (() -> Unit)? = null,
        action: () -> Unit,
    ): Boolean {
        val axolotlService = conversation.getAccount().axolotlService
        val targets = axolotlService.getCryptoTargets(conversation)
        return if (eu.siacs.conversations.worker.ScheduledReminderWorker.needsKeyTrust(conversation)) {
            axolotlService.createSessionsIfNeeded(conversation)
            pendingTrustCancellation?.invoke()
            pendingTrustCancellation = onCancel
            pendingTrustAction = action
            val intent = Intent(requireActivity(), TrustKeysActivity::class.java)
            intent.putExtra("contacts", targets.map { it.toString() }.toTypedArray())
            intent.putExtra(
                XmppActivity.EXTRA_ACCOUNT,
                conversation.getAccount().jid.asBareJid().toString(),
            )
            intent.putExtra("conversation", conversation.getUuid())
            trustKeysLauncher.launch(intent)
            true
        } else {
            false
        }
    }

    override fun onAttachmentMenuActivity(open: Boolean, replyStatus: Boolean) {
        val chat = conversation ?: return
        eu.siacs.conversations.xmpp.manager.ActivityStatusManager.updateAttachmentMenu(chat, open, replyStatus)
    }

    override fun onAttachImage() {
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CHOOSING_MEDIA)
        pickMediaLauncher.launch(
            androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    override fun onTakePhoto() {
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CHOOSING_MEDIA)
        // The manifest holds android.permission.CAMERA (for calls), which means
        // ACTION_IMAGE_CAPTURE crashes with a SecurityException on many devices — notably
        // Samsung's stock Camera app — unless that permission is actually granted at runtime,
        // even though the capture itself is delegated to the camera app.
        takePhotoPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun launchCameraCapture() {
        val ctx = requireContext()
        val takePhotoFile = eu.siacs.conversations.persistance.FileBackend.Cache(ctx).takePicture()
        val photoUri = Uri.fromFile(takePhotoFile)
        pendingTakePhotoUri.push(photoUri)
        val intent = android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(
                android.provider.MediaStore.EXTRA_OUTPUT,
                eu.siacs.conversations.persistance.FileBackend.getUriForFile(ctx, takePhotoFile),
            )
            addFlags(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        takePhotoLauncher.launch(intent)
    }

    override fun onAttachFile() {
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CHOOSING_FILE)
        pickFileLauncher.launch("*/*")
    }

    override fun onShareLocation() {
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CHOOSING_LOCATION)
        shareLocationLauncher.launch(eu.siacs.conversations.utils.GeoHelper.getFetchIntent(requireContext()))
    }

    override fun onSharePhoneContact() {
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CHOOSING_CONTACT)
        pickPhoneContactLauncher.launch(null)
    }

    override fun onShareImpulseContact() {
        val c = conversation ?: return
        publishActivityStatus(eu.siacs.conversations.xmpp.manager.ActivityStatusManager.Type.CHOOSING_CONTACT)
        val intent =
            Intent(requireActivity(), ChooseContactActivity::class.java).apply {
                putExtra(ChooseContactActivity.EXTRA_TITLE_RES_ID, R.string.attach_impulse_contact_title)
                putExtra(ChooseContactActivity.EXTRA_SELECT_MULTIPLE, false)
                putExtra(ChooseContactActivity.EXTRA_SHOW_ENTER_JID, false)
                putExtra(
                    XmppActivity.EXTRA_ACCOUNT,
                    c.getAccount().getJid().asBareJid().toString(),
                )
            }
        pickImpulseContactLauncher.launch(intent)
    }

    /** Reads the picked contact's vCard into a cache file and stages it as a file attachment. */
    private fun stagePhoneContact(contactUri: Uri) {
        val ctx = context ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            var denied = false
            val vcard =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        readVCard(ctx, contactUri)
                    } catch (_: SecurityException) {
                        denied = true
                        null
                    } catch (_: Exception) {
                        null
                    }
                }
            when {
                vcard != null -> stageUris(listOf(vcard), Attachment.Type.FILE)
                denied -> {
                    pendingContactUri = contactUri
                    readContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
                else -> Toast.makeText(ctx, R.string.contact_read_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun readVCard(ctx: Context, contactUri: Uri): Uri? {
        val resolver = ctx.contentResolver
        val (lookup, name) =
            resolver
                .query(
                    contactUri,
                    arrayOf(
                        android.provider.ContactsContract.Contacts.LOOKUP_KEY,
                        android.provider.ContactsContract.Contacts.DISPLAY_NAME,
                    ),
                    null,
                    null,
                    null,
                )
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) to cursor.getString(1) else null
                } ?: return null
        val vcardUri =
            Uri.withAppendedPath(android.provider.ContactsContract.Contacts.CONTENT_VCARD_URI, lookup)
        val directory = java.io.File(ctx.cacheDir, "SharedContacts").apply { mkdirs() }
        val fileName = name.orEmpty().replace(Regex("[^\\p{L}\\p{N} _.-]"), "").trim().ifEmpty { "contact" }
        val file = java.io.File(directory, "$fileName.vcf")
        resolver.openAssetFileDescriptor(vcardUri, "r")?.use { afd ->
            afd.createInputStream().use { input -> file.outputStream().use { input.copyTo(it) } }
        } ?: return null
        return eu.siacs.conversations.persistance.FileBackend.getUriForFile(ctx, file)
    }

    /** Sends [body] as it is, without touching the text field or a reply in progress (the Impulse
     * contact link). Same encryption rules as a typed message. */
    private fun sendPlainMessage(body: String) {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        when (c.nextEncryption) {
            Message.ENCRYPTION_AXOLOTL ->
                if (trustKeysIfNeeded(c) { sendPlainMessage(body) }) return
            Message.ENCRYPTION_PGP -> {
                Toast.makeText(requireContext(), R.string.openpgp_error, Toast.LENGTH_SHORT).show()
                return
            }
        }
        val message = Message(c, body, c.nextEncryption)
        Message.configurePrivateMessage(message)
        service.sendMessage(message)
        refreshMessages()
        markRead()
    }

    override fun onCall(video: Boolean) {
        val c = conversation ?: return
        if (c.getMode() != Conversational.MODE_SINGLE) return
        val service = getXmppConnectionService() ?: return
        // An ongoing call with this contact takes precedence: return to it instead.
        val ongoing =
            try {
                c.getAccount()
                    .xmppConnection
                    .getManager(eu.siacs.conversations.xmpp.manager.JingleManager::class.java)
                    .getOngoingRtpConnection(c.getContact())
            } catch (_: Exception) {
                com.google.common.base.Optional.absent()
            }
        if (ongoing.isPresent) {
            returnToOngoingCall(c, ongoing.get())
            return
        }
        if (eu.siacs.conversations.xmpp.manager.JingleManager.isBusy(service.accounts)) {
            Toast.makeText(requireContext(), R.string.only_one_call_at_a_time, Toast.LENGTH_LONG)
                .show()
            return
        }
        if (video) {
            videoCallPermissionLauncher.launch(
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            )
        } else {
            audioCallPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun returnToOngoingCall(
        c: Conversation,
        id: eu.siacs.conversations.xmpp.jingle.OngoingRtpSession,
    ) {
        val account = c.getAccount()
        val intent = Intent(requireActivity(), RtpSessionActivity::class.java)
        intent.action = Intent.ACTION_VIEW
        intent.putExtra(RtpSessionActivity.EXTRA_ACCOUNT, account.jid.asBareJid().toString())
        intent.putExtra(RtpSessionActivity.EXTRA_WITH, id.getWith().toString())
        when (id) {
            is eu.siacs.conversations.xmpp.jingle.AbstractJingleConnection -> {
                intent.putExtra(RtpSessionActivity.EXTRA_SESSION_ID, id.getSessionId())
                startActivity(intent)
            }
            is eu.siacs.conversations.xmpp.manager.JingleManager.RtpSessionProposal -> {
                intent.putExtra(
                    RtpSessionActivity.EXTRA_LAST_ACTION,
                    if (eu.siacs.conversations.xmpp.jingle.Media.audioOnly(id.media))
                        RtpSessionActivity.ACTION_MAKE_VOICE_CALL
                    else RtpSessionActivity.ACTION_MAKE_VIDEO_CALL,
                )
                intent.putExtra(RtpSessionActivity.EXTRA_PROPOSED_SESSION_ID, id.sessionId)
                startActivity(intent)
            }
        }
    }

    private fun triggerRtpSession(action: String) {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        val account = c.getAccount()
        val contact = c.getContact()
        if (Config.USE_JINGLE_MESSAGE_INIT && RtpCapability.jmiSupport(contact)) {
            CallIntegrationConnectionService.placeCall(
                service,
                account,
                contact.getAddress().asBareJid(),
                RtpSessionActivity.actionToMedia(action),
            )
        } else {
            val capability =
                if (action == RtpSessionActivity.ACTION_MAKE_VIDEO_CALL)
                    RtpCapability.Capability.VIDEO
                else RtpCapability.Capability.AUDIO
            PresenceSelector.selectFullJidForDirectRtpConnection(requireActivity(), contact, capability) {
                fullJid ->
                CallIntegrationConnectionService.placeCall(
                    service,
                    account,
                    fullJid,
                    RtpSessionActivity.actionToMedia(action),
                )
            }
        }
    }

    override fun onOpenDetails() {
        val c = conversation ?: return
        val avatarBounds = ChatNavigationMotion.targetAvatarBounds?.takeUnless { it.isEmpty }?.let {
            android.graphics.RectF(it.left, it.top, it.right, it.bottom)
        }
        val nameBounds = ChatNavigationMotion.targetNameBounds?.takeUnless { it.isEmpty }?.let {
            android.graphics.RectF(it.left, it.top, it.right, it.bottom)
        }
        if (avatarBounds != null && nameBounds != null) ProfileReturnMotion.prepare(c.getUuid())
        if (c.getMode() == Conversational.MODE_SINGLE) {
            requireXmppActivity().switchToContactDetails(c.getContact(), null, avatarBounds, nameBounds)
        } else {
            ConferenceDetailsActivity.open(requireActivity(), c, avatarBounds, nameBounds)
        }
    }

    override fun onOpenMessage(message: Message) {
        val service = getXmppConnectionService() ?: return
        val context = context ?: return
        when {
            message.isGeoUri -> {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(message.body)))
                } catch (e: Exception) {
                    Toast.makeText(context, R.string.no_application_found_to_open_file, Toast.LENGTH_SHORT)
                        .show()
                }
            }
            isMediaCell(message) -> {
                val file = service.fileBackend.getFile(message)
                if (file.exists()) {
                    mediaViewerLauncher.launch(MediaViewerActivity.launch(requireContext(), message, fromChat = true))
                }
                // else: download is in progress or pending — the bubble UI handles it
            }
            message.isFileOrImage && !message.isDeleted -> {
                val file = service.fileBackend.getFile(message)
                if (file.exists()) {
                    ViewUtil.view(context, file, message.getUuid() ?: "")
                }
                // else: download is in progress or pending — the bubble UI handles it
            }
            message.treatAsDownloadable() -> onDownloadMessage(message)
        }
    }

    override fun onOpenMediaGroup(messages: List<Message>, tapped: Message) {
        val service = getXmppConnectionService() ?: return
        val file = service.fileBackend.getFile(tapped)
        if (!file.exists()) return // download in progress/pending — the bubble UI handles it
        val batchUuids = messages.mapNotNull { it.getUuid() }
        mediaViewerLauncher.launch(MediaViewerActivity.launch(requireContext(), tapped, batchUuids, fromChat = true))
    }

    override fun onDownloadMessage(message: Message) {
        val service = getXmppConnectionService() ?: return
        val transferable = message.transferable
        if (transferable != null &&
            (transferable.getStatus() == Transferable.STATUS_OFFER ||
                transferable.getStatus() == Transferable.STATUS_OFFER_CHECK_FILESIZE)) {
            transferable.start()
            return
        }
        service.httpConnectionManager.createNewDownloadConnection(message, true)
    }

    override fun onLoadMoreMessages() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        if (!c.messagesLoaded.get()) return
        val oldest = state.messages.value.firstOrNull() ?: return
        if (!loadingMoreMessages.compareAndSet(false, true)) return
        service.loadMoreMessages(
            c,
            oldest.timeSent,
            object : XmppConnectionService.OnMoreMessagesLoaded {
                override fun onMoreMessagesLoaded(count: Int, conversation: Conversation) {
                    loadingMoreMessages.set(false)
                    runOnUiThread {
                        if (this@ConversationComposeFragment.conversation == conversation) {
                            refreshMessages()
                        }
                    }
                }

                override fun informUser(r: Int) {
                    loadingMoreMessages.set(false)
                    runOnUiThread {
                        val ctx = context ?: return@runOnUiThread
                        Toast.makeText(ctx, r, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    override fun onScrolledToBottom() {
        markRead()
    }

    override fun onSearchMessages() {
        val c = conversation ?: return
        val intent = Intent(requireActivity(), SearchActivity::class.java)
        intent.putExtra(SearchActivity.EXTRA_CONVERSATION_UUID, c.getUuid())
        startActivity(intent)
    }

    override fun onInviteContact() {
        val c = conversation ?: return
        inviteLauncher.launch(ChooseContactActivity.create(requireActivity(), c))
    }

    override fun onChooseEncryption() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        val labels =
            arrayOf<CharSequence>(
                getString(R.string.encryption_choice_omemo),
                getString(R.string.encryption_choice_unencrypted),
            )
        val encryptions = intArrayOf(Message.ENCRYPTION_AXOLOTL, Message.ENCRYPTION_NONE)
        val checked = encryptions.indexOf(c.nextEncryption).coerceAtLeast(0)
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.choose_encryption)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                if (c.setNextEncryption(encryptions[which])) {
                    service.updateConversation(c)
                }
                refreshMessages()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onMuteConversation() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        val durations = resources.getIntArray(R.array.mute_options_durations)
        val labels =
            Array<CharSequence>(durations.size) { i ->
                if (durations[i] == -1) getString(R.string.until_further_notice)
                else
                    eu.siacs.conversations.utils.TimeFrameUtils.resolve(
                        requireContext(),
                        1000L * durations[i],
                    )
            }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.disable_notifications)
            .setItems(labels) { _, which ->
                val till =
                    if (durations[which] == -1) Long.MAX_VALUE
                    else System.currentTimeMillis() + durations[which] * 1000L
                c.setMutedTill(till)
                service.updateConversation(c)
                (activity as? ConversationsActivity)?.onConversationsListItemUpdated()
                refreshMessages()
            }
            .show()
    }

    override fun onUnmuteConversation() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        c.setMutedTill(0)
        service.updateConversation(c)
        (activity as? ConversationsActivity)?.onConversationsListItemUpdated()
        refreshMessages()
    }

    override fun onTogglePinned() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        val pinned = c.getBooleanAttribute(Conversation.ATTRIBUTE_PINNED_ON_TOP, false)
        c.setAttribute(Conversation.ATTRIBUTE_PINNED_ON_TOP, !pinned)
        service.updateConversation(c)
        refreshMessages()
    }

    override fun onClearHistory() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        val dialogView =
            requireActivity().layoutInflater.inflate(R.layout.dialog_clear_history, null)
        val endConversationCheckBox =
            dialogView.findViewById<android.widget.CheckBox>(R.id.end_conversation_checkbox)
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireActivity())
            .setTitle(R.string.clear_conversation_history)
            .setView(dialogView)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.confirm) { _, _ ->
                service.clearConversationHistory(c)
                if (endConversationCheckBox.isChecked) {
                    service.archiveConversation(c)
                    (activity as? ConversationsActivity)?.onConversationArchived(c)
                } else {
                    (activity as? ConversationsActivity)?.onConversationsListItemUpdated()
                    refreshMessages()
                }
            }
            .show()
    }

    override fun onAddContact() {
        val c = conversation ?: return
        getXmppConnectionService()?.createContact(c.getContact())
    }

    // Writing to the support address from the Help sheet: save it as a contact named "Impulse
    // support" so its replies arrive like any other contact's. Roster entry only -- no request
    // to see the user's online status goes out.
    private fun addSupportContactIfNeeded(c: Conversation) {
        val contact = c.getContact()
        if (!contact.getAddress().asBareJid().toString().equals(
                HelpSupportSheetFragment.SUPPORT_JID,
                ignoreCase = true,
            )
        ) return
        if (contact.showInContactList() || supportContactRequested == c.getUuid()) return
        supportContactRequested = c.getUuid()
        contact.setServerName(getString(R.string.support_contact_name))
        contact.getAccount().getXmppConnection()
            .getManager(eu.siacs.conversations.xmpp.manager.RosterManager::class.java)
            .addRosterItem(contact, null)
    }

    private var supportContactRequested: String? = null

    override fun onOpenHelp() {
        HelpSupportSheetFragment().show(parentFragmentManager, HelpSupportSheetFragment.TAG)
    }

    /** Support only: sends the tracking command and a normal, durable chat announcement. */
    override fun onTrackForContact(
        kind: String,
        titleEn: String,
        titleRu: String,
        checkNow: Boolean,
    ) {
        val c = supportTarget() ?: return
        val context = context ?: return
        val id = eu.siacs.conversations.update.BugReportRegistry(context).newId(kind)
        val item = eu.siacs.conversations.update.SupportTracking.Item(id, kind, titleEn, titleRu, checkNow)
        val sent = supportManager()?.sendTrack(c.getAddress(), item, knownResources(c)) ?: false
        if (!sent) {
            Toast.makeText(context, R.string.support_not_connected, Toast.LENGTH_LONG).show()
            return
        }
        val service = getXmppConnectionService() ?: return
        val supportAccount = service.accounts.firstOrNull {
            eu.siacs.conversations.utils.SupportAccounts.isSupportAddress(it.jid) && it.isOnlineAndConnected
        } ?: return
        val supportChat = service.findOrCreateConversation(supportAccount, c.getAddress().asBareJid(), false, false)
        service.sendMessage(Message(supportChat,
            eu.siacs.conversations.update.SupportChatTracking.announcement(item), supportChat.nextEncryption))
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(id, id))
        Toast.makeText(context, getString(R.string.track_sent_copied, id), Toast.LENGTH_LONG).show()
    }

    /** Support only: asks this contact's phone to look for an update. It answers in this chat. */
    override fun onSupportCheckUpdates() {
        val c = supportTarget() ?: return
        val context = context ?: return
        val sent = supportManager()?.sendCheckRequest(c.getAddress(), knownResources(c)) ?: false
        Toast.makeText(
            context,
            if (sent) R.string.support_check_sent else R.string.support_not_connected,
            Toast.LENGTH_LONG,
        ).show()
    }

    /**
     * The commands must come from the support address -- the phone that receives them accepts
     * nothing else -- so they are sent over the support account's connection even though the chat
     * with the person usually belongs to a personal account of this phone.
     */
    private fun supportManager(): eu.siacs.conversations.xmpp.manager.SupportCommandManager? {
        val service = getXmppConnectionService() ?: return null
        val account = service.accounts.firstOrNull {
            eu.siacs.conversations.utils.SupportAccounts.isSupportAddress(it.jid) && it.isOnlineAndConnected
        } ?: return null
        return account.xmppConnection
            .getManager(eu.siacs.conversations.xmpp.manager.SupportCommandManager::class.java)
    }

    /** The online sessions of the person as seen by the account the chat belongs to. */
    private fun knownResources(c: Conversation): List<eu.siacs.conversations.xmpp.Jid> =
        c.getAccount().xmppConnection
            .getManager(eu.siacs.conversations.xmpp.manager.PresenceManager::class.java)
            .getPresences(c.getAddress().asBareJid())
            .mapNotNull { it.from }

    /** The conversation the support tools act on: one-to-one, and this phone has a support account.
     * The phone that receives the command checks the sender itself; this only hides the tools. */
    private fun supportTarget(): Conversation? {
        val c = conversation ?: return null
        val context = context ?: return null
        if (c.getMode() != Conversational.MODE_SINGLE ||
            !eu.siacs.conversations.utils.SupportAccounts.hasSupportAccount(context)
        ) {
            return null
        }
        return c
    }

    override fun onOpenUpdates() {
        startActivity(
            android.content.Intent(requireContext(), eu.siacs.conversations.ui.activity.UpdatesActivity::class.java)
        )
    }

    override fun onBlockContact() {
        val c = conversation ?: return
        val activity = activity as? XmppActivity ?: return
        BlockContactDialog.show(activity, c)
    }

    override fun onArchiveConversation() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        if (c.getMode() == Conversational.MODE_MULTI) {
            val host = activity as? ConversationsActivity ?: return
            ConferenceDetailsActivity.confirmLeave(host, service, c) { host.onConversationArchived(c) }
        } else {
            service.archiveConversation(c)
        }
    }

    override fun onSendReactions(message: Message, reactions: Set<String>) {
        val activity = activity as? XmppActivity ?: return
        activity.sendReactions(message, reactions)
    }

    override fun onAddReaction(message: Message) {
        val conversationUuid = message.getConversation().getUuid() ?: return
        val messageUuid = message.getUuid() ?: return
        AddReactionDialogFragment.newInstance(conversationUuid, messageUuid)
            .show(parentFragmentManager, AddReactionDialogFragment.TAG)
    }

    override fun onDoubleTapReaction(message: Message) {
        val activity = activity as? XmppActivity ?: return
        val appSettings = eu.siacs.conversations.AppSettings(activity)
        val remembered = appSettings.quickReactionEmojis
        if (appSettings.isQuickReactionRemember && remembered != null) {
            applyQuickReaction(activity, message, remembered)
        } else {
            // No remembered choice yet, or the user opted to keep being asked -- show the same
            // picker used by Settings -> Interface -> Quick Reactions, bound to this specific
            // message so picking a choice also sends it, not just saves the default.
            val conversationUuid = message.getConversation().getUuid() ?: return
            val messageUuid = message.getUuid() ?: return
            QuickReactionDialogFragment.newInstance(conversationUuid, messageUuid)
                .show(parentFragmentManager, QuickReactionDialogFragment.TAG)
        }
    }

    override fun onShowReactionDetails(message: Message, emoji: String) {
        val ctx = context ?: return
        val normalized = Emoticons.normalizeToVS16(emoji)
        val reactions = message.getReactions().filter { it.normalizedReaction() == normalized }
        val isMuc = message.conversation.getMode() == Conversational.MODE_MULTI
        val names = reactions.map { r ->
            if (isMuc) r.from?.getResource() ?: "?"
            else r.from?.asBareJid()?.toString() ?: "?"
        }.toTypedArray()
        MaterialAlertDialogBuilder(ctx)
            .setTitle(emoji)
            .setItems(names, null)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    override fun onCopyLink(message: Message) {
        val activity = requireXmppActivity()
        eu.siacs.conversations.ui.util.ShareUtil.copyLinkToClipboard(activity, message)
    }

    override fun onCopyUrl(message: Message) {
        val activity = requireXmppActivity()
        eu.siacs.conversations.ui.util.ShareUtil.copyUrlToClipboard(activity, message)
    }

    override fun onShareMessage(message: Message) {
        val activity = requireXmppActivity()
        eu.siacs.conversations.ui.util.ShareUtil.share(activity, message)
    }

    override fun onForwardMessage(message: Message) {
        val activity = requireXmppActivity()
        eu.siacs.conversations.ui.util.ShareUtil.forward(activity, listOf(message), captionTextFor(listOf(message)))
    }

    /** The text that was sent with these photos, to forward along with them (null when none). */
    private fun captionTextFor(photos: List<Message>): String? {
        val media = photos.filter { it.isFileOrImage }
        val all = (media.firstOrNull()?.conversation as? Conversation)?.snapshotMessages() ?: return null
        val last = media.maxByOrNull { all.indexOf(it) } ?: return null
        val candidate = all.getOrNull(all.indexOf(last) + 1)
        return if (isCaptionFor(media, candidate)) candidate?.body?.trim() else null
    }

    override fun onPrivateMessage(message: Message) {
        val counterpart = message.counterpart ?: return
        privateMessageWith(counterpart)
    }

    override fun onSaveFile(message: Message) {
        val ctx = context ?: return
        val storageLocation = message.getRelativeFilePath() ?: return
        if (storageLocation.sharedStorage()) return
        val future = requireXmppActivity().xmppConnectionService.fileBackend
            .saveInternalToExternal(storageLocation)
        Futures.addCallback(future, object : FutureCallback<Void?> {
            override fun onSuccess(result: Void?) {
                Toast.makeText(ctx,
                    resources.getQuantityString(R.plurals.attachments_saved, 1, 1),
                    Toast.LENGTH_LONG).show()
            }
            override fun onFailure(t: Throwable) {
                Toast.makeText(ctx, R.string.could_not_save_files, Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    override fun onDeleteMessage(message: Message) {
        state.deleteTarget.value = message
    }

    override fun onDeleteForEveryone(message: Message) {
        retractMessage(message)
    }

    override fun onDeleteForMyself(message: Message) {
        deleteMessageLocally(message)
    }

    // Confirmation/disclaimer (shown once per 5-minute window) is handled in Compose before this
    // is called — this just performs the actual XEP-0425 moderation request.
    override fun onModerateMessage(message: Message) {
        val account = (message.conversation as? Conversation)?.getAccount() ?: return
        val manager = account.getXmppConnection().getManager(ModerationManager::class.java)
        val future = manager.moderate(message)
        Futures.addCallback(future, object : FutureCallback<Void?> {
            override fun onSuccess(result: Void?) {}
            override fun onFailure(t: Throwable) {
                Toast.makeText(context, R.string.could_not_moderate_message, Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    // Batch delete is local-only for every message in the selection (same semantics as the
    // single-message "Delete for myself") — deliberately not attempting per-message retraction
    // or moderation here, since a mixed selection could have wildly different eligibility per
    // item. Inlines deleteMessageLocally's per-item work instead of calling it in a loop so this
    // does one refreshMessages() at the end instead of one per message.
    override fun onDeleteSelectedMessages(messages: List<Message>) {
        val service = getXmppConnectionService() ?: return
        for (message in messages) {
            if (message.isFileOrImage && !message.isDeleted && message.getRelativeFilePath() != null) {
                if (service.fileBackend.deleteFile(message)) {
                    message.setDeleted(true)
                    service.evictPreview(message.getUuid())
                    service.updateMessage(message, false)
                }
                continue
            }
            val c = message.conversation as? Conversation ?: continue
            if (message.isFileOrImage && message.getRelativeFilePath() != null) {
                service.fileBackend.deleteFile(message)
                service.evictPreview(message.getUuid())
            }
            c.remove(message)
            service.databaseBackend.deleteMessage(message.getUuid())
            service.getNotificationService().clear(message)
        }
        refreshMessages()
    }

    // Reachable only when isRetractable() held true for every message in the group (Compose's
    // DeleteGroupSheet gates the button on that). Fire-and-forget per message, same as the
    // single-message flow — no artificial delay, one refreshMessages() at the end rather than
    // per-item.
    override fun onDeleteMediaGroupForEveryone(messages: List<Message>) {
        val service = getXmppConnectionService() ?: return
        for (message in messages) {
            val c = message.conversation as? Conversation ?: continue
            val packet = service.getMessageGenerator().generateRetraction(message)
            service.sendMessagePacket(c.getAccount(), packet)
            if (message.isFileOrImage && message.getRelativeFilePath() != null) {
                service.fileBackend.deleteFile(message)
                service.evictPreview(message.getUuid())
            }
            c.remove(message)
            service.databaseBackend.deleteMessage(message.getUuid())
            service.getNotificationService().clear(message)
        }
        refreshMessages()
    }

    // Reachable only when isModeratable() held true for every message in the group. Each
    // ModerationManager.moderate() call does its own local removal + updateConversationUi() on
    // success — successfulAsList so one failed IQ among the batch doesn't stop the rest from
    // completing; a single toast covers however many came back null.
    override fun onModerateMediaGroup(messages: List<Message>) {
        val account = (messages.firstOrNull()?.conversation as? Conversation)?.getAccount() ?: return
        val manager = account.getXmppConnection().getManager(ModerationManager::class.java)
        val futures = messages.map { manager.moderate(it) }
        val combined = Futures.successfulAsList(futures)
        Futures.addCallback(combined, object : FutureCallback<List<Void?>> {
            override fun onSuccess(result: List<Void?>) {
                if (result.any { it == null }) {
                    val ctx = context ?: return
                    Toast.makeText(ctx, R.string.could_not_moderate_message, Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(t: Throwable) {
                val ctx = context ?: return
                Toast.makeText(ctx, R.string.could_not_moderate_message, Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    override fun onCopySelectedMessages(messages: List<Message>) {
        eu.siacs.conversations.ui.util.ShareUtil.copyToClipboard(requireXmppActivity(), messages)
    }

    override fun onForwardSelectedMessages(messages: List<Message>) {
        eu.siacs.conversations.ui.util.ShareUtil.forward(requireXmppActivity(), messages, captionTextFor(messages))
    }

    override fun onEditingStarted(message: Message) {
        sendEditingStanza(message, "start")
    }

    override fun onEditingStopped(message: Message) {
        sendEditingStanza(message, "stop")
    }

    private fun sendEditingStanza(message: Message, action: String) {
        val service = getXmppConnectionService() ?: return
        val c = message.conversation as? Conversation ?: return
        if (c.getMode() == Conversational.MODE_SINGLE &&
            c.getAddress().asBareJid() == c.getAccount().jid.asBareJid()) return
        val packet = im.conversations.android.xmpp.model.stanza.Message()
        packet.setFrom(c.getAccount().jid)
        if (c.getMode() == eu.siacs.conversations.entities.Conversational.MODE_SINGLE) {
            packet.setTo(message.counterpart.asBareJid())
            packet.setType(im.conversations.android.xmpp.model.stanza.Message.Type.CHAT)
        } else if (message.isPrivateMessage()) {
            // A private message's counterpart is the occupant's full room@service/Nickname JID —
            // the *resource* is the only thing that routes to that one specific occupant instead
            // of the room itself, so this must NOT be reduced to a bare JID the way the plain MUC
            // broadcast case below is. Same routing MessageGenerator.generateRetraction() already
            // uses for a private message's own retraction.
            packet.setTo(message.counterpart)
            packet.setType(im.conversations.android.xmpp.model.stanza.Message.Type.CHAT)
        } else {
            // Without an explicit type='groupchat', this isn't a valid MUC broadcast per XEP-0045
            // — same mistake the retraction/regular-chat generators avoid via
            // MessageGenerator.preparePacket()/generateRetraction(). Some servers are lenient
            // enough to still reflect a type-less stanza back to its own sender (which the
            // MessageParser-side self-reflection guard now also defends against on its own), but
            // this shouldn't rely on that leniency to reach OTHER occupants at all.
            packet.setTo(c.getAddress().asBareJid())
            packet.setType(im.conversations.android.xmpp.model.stanza.Message.Type.GROUPCHAT)
        }
        val editing = eu.siacs.conversations.xml.Element("editing", eu.siacs.conversations.xml.Namespace.IMPULSE_EDITING)
        // For already-edited messages, the current UUID is a replacement UUID — the receiver
        // stored the original UUID as remoteMsgId. Use editedIdWireFormat (= original UUID before
        // any edits) to stay in sync with what the Replace stanza also references.
        val indicatorId = if (message.edited()) message.editedIdWireFormat
                          else message.remoteMsgId ?: message.getUuid()
        editing.setAttribute("id", indicatorId)
        editing.setAttribute("action", action)
        packet.addChild(editing)
        service.sendMessagePacket(c.getAccount(), packet)
    }

    private fun retractMessage(message: Message) {
        val service = getXmppConnectionService() ?: return
        val c = message.conversation as? Conversation ?: return
        // Belt-and-suspenders backstop for DeleteMessageSheet's own canRetract gate: without a
        // real server-assigned stanza-id, a MUC retraction only matches the sender's own local
        // UUID and is a no-op for everyone else — refuse rather than wipe the local copy while
        // silently doing nothing for other occupants. Private messages are exempt from this the
        // same way isRetractable() (ConversationScreen.kt) already is — they're relayed as a
        // direct type='chat' stanza and never get a serverMsgId in the first place, so this guard
        // was blocking every private-message retraction outright, even though generateRetraction()
        // already has a correct uuid fallback for exactly this case.
        if (c.getMode() == Conversational.MODE_MULTI &&
            !message.isPrivateMessage() &&
            message.serverMsgId == null
        ) {
            Toast.makeText(activity, R.string.cannot_delete_for_everyone_yet, Toast.LENGTH_SHORT).show()
            return
        }
        val packet = service.getMessageGenerator().generateRetraction(message)
        service.sendMessagePacket(c.getAccount(), packet)
        deleteMessageEntirely(message)
    }

    private fun deleteMessageLocally(message: Message) {
        if (message.isFileOrImage && !message.isDeleted && message.getRelativeFilePath() != null) {
            val service = getXmppConnectionService() ?: return
            if (service.fileBackend.deleteFile(message)) {
                message.setDeleted(true)
                service.evictPreview(message.getUuid())
                service.updateMessage(message, false)
                refreshMessages()
            }
            return
        }
        deleteMessageEntirely(message)
    }

    private fun deleteMessageEntirely(message: Message) {
        val service = getXmppConnectionService() ?: return
        val c = message.conversation as? Conversation ?: return
        if (message.isFileOrImage && message.getRelativeFilePath() != null) {
            service.fileBackend.deleteFile(message)
            service.evictPreview(message.getUuid())
        }
        c.remove(message)
        service.databaseBackend.deleteMessage(message.getUuid())
        service.getNotificationService().clear(message)
        refreshMessages()
    }

    override fun onCancelTransmission(message: Message) {
        val service = getXmppConnectionService() ?: return
        val t = message.transferable
        if (t != null) {
            t.cancel()
        } else if (message.status != Message.STATUS_RECEIVED) {
            service.markMessage(message, Message.STATUS_SEND_FAILED, Message.ERROR_MESSAGE_CANCELLED)
        }
    }

    override fun onResendMessage(message: Message) {
        resendMessage(message, forceP2P = false)
    }

    override fun onRetryAsP2P(message: Message) {
        resendMessage(message, forceP2P = true)
    }

    private fun resendMessage(message: Message, forceP2P: Boolean) {
        val service = getXmppConnectionService() ?: return
        val activity = activity as? XmppActivity ?: return
        val conversation = message.conversation as? Conversation ?: return
        if (message.isFileOrImage) {
            val file = service.fileBackend.getFile(message)
            if ((file.exists() && file.canRead()) || message.hasFileOnRemoteHost()) {
                val xmppConnection = conversation.getAccount().getXmppConnection()
                val needsPresence = !message.hasFileOnRemoteHost() &&
                    xmppConnection != null &&
                    conversation.getMode() == Conversational.MODE_SINGLE &&
                    (
                        !xmppConnection.getManager(HttpUploadManager::class.java)
                            .isAvailableForSize(message.fileParams.size) || forceP2P
                        )
                if (needsPresence) {
                    // Picks (or prompts for) which of the peer's online resources to target —
                    // required for a direct P2P transfer, and harmless for a plain server resend.
                    activity.selectPresence(conversation) {
                        message.setCounterpart(conversation.nextCounterpart)
                        service.resendFailedMessages(message, forceP2P)
                    }
                    return
                }
            } else if (!Compatibility.hasStoragePermission(activity)) {
                Toast.makeText(
                    activity,
                    getString(R.string.no_storage_permission, getString(R.string.app_name)),
                    Toast.LENGTH_SHORT,
                ).show()
                return
            } else {
                Toast.makeText(activity, R.string.file_deleted, Toast.LENGTH_SHORT).show()
                message.setDeleted(true)
                service.updateMessage(message, false)
                (activity as? ConversationsActivity)?.onConversationsListItemUpdated()
                refreshMessages()
                return
            }
        }
        service.resendFailedMessages(message, forceP2P)
    }

    override fun onScrollToMessage(message: Message) {
        if (message.getConversationUuid() != conversation?.getUuid()) return
        val uuid = message.getUuid() ?: return
        scrollToMessage(uuid, message.timeSent, replyToIt = false)
    }

    /**
     * Brings the message into the loaded window (reading older history from the database when it
     * is not there yet) and either scrolls to it with the usual highlight, or starts a reply to it.
     */
    private fun scrollToMessage(uuid: String, timeSent: Long, replyToIt: Boolean) {
        val c = conversation ?: return
        historyLoad?.cancel()
        val generation = ++historyGeneration
        val arrive = {
            if (replyToIt) {
                state.messages.value.firstOrNull { it.getUuid() == uuid }?.let {
                    state.correcting.value = null
                    state.replyingTo.value = it
                }
            } else {
                state.requestScrollToUuid.value = uuid
            }
        }
        if (messagesForConversation(c.getUuid(), state.messages.value).none { it.getUuid() == uuid }) {
            val service = getXmppConnectionService() ?: return
            // Snapshot the model of this conversation, never the reusable screen's displayed rows.
            val current = messagesForConversation(c.getUuid(), c.snapshotMessages())
            historyLoad = lifecycleScope.launch {
                val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val db = service.databaseBackend
                    val older = db.getMessages(c, 50, timeSent + 1)
                    val oldest = minOf(timeSent, older.minOfOrNull { it.timeSent } ?: timeSent,
                        current.minOfOrNull { it.timeSent } ?: timeSent)
                    val newest = maxOf(timeSent, current.maxOfOrNull { it.timeSent } ?: timeSent)
                    db.getMessagesBetween(c, oldest, newest)
                }
                // A cancelled database query may still finish; it must never update another chat.
                if (conversation !== c || historyGeneration != generation || !isAdded) return@launch
                val live = messagesForConversation(c.getUuid(), c.snapshotMessages())
                val merged = mergeConversationHistory(c.getUuid(), live, loaded)
                if (merged.none { it.getUuid() == uuid }) return@launch
                val existing = live.mapTo(HashSet()) { it.getUuid() }
                c.addAll(0, merged.filter { it.getUuid() !in existing })
                c.sort()
                refreshMessages()
                arrive()
            }
        } else {
            arrive()
        }
    }

    override fun onPinMessage(message: Message) {
        val service = getXmppConnectionService() ?: return
        message.setPinned(true)
        service.updateMessage(message, false)
        refreshPinned()
        refresh()
    }

    override fun onUnpinMessage(message: Message) {
        val service = getXmppConnectionService() ?: return
        message.setPinned(false)
        service.updateMessage(message, false)
        refreshPinned()
        refresh()
    }

    private fun refreshPinned() {
        val c = conversation ?: return
        val service = getXmppConnectionService() ?: return
        val pinned = service.databaseBackend.getPinnedMessages(c)
        state.updatePinned(pinned)
    }

    companion object {
        private const val STATE_CONVERSATION_UUID =
            "eu.siacs.conversations.ui.ConversationComposeFragment.uuid"

        @JvmStatic
        fun get(activity: AppCompatActivity): ConversationComposeFragment? {
            val fragmentManager = activity.supportFragmentManager
            for (@IdRes id in intArrayOf(R.id.main_fragment, R.id.secondary_fragment)) {
                val fragment = fragmentManager.findFragmentById(id)
                if (fragment is ConversationComposeFragment) return fragment
            }
            return null
        }

        @JvmStatic
        fun getConversation(activity: FragmentActivity): Conversation? {
            for (@IdRes id in intArrayOf(R.id.main_fragment, R.id.secondary_fragment)) {
                val fragment = activity.supportFragmentManager.findFragmentById(id)
                if (fragment is ConversationComposeFragment) return fragment.conversation
            }
            return null
        }

        @JvmStatic
        fun getConversationReliable(activity: AppCompatActivity): Conversation? {
            return getConversation(activity)
        }
    }
}
