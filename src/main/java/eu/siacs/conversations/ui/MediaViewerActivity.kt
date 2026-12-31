package eu.siacs.conversations.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import eu.siacs.conversations.Config
import eu.siacs.conversations.R
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.entities.Transferable
import eu.siacs.conversations.services.XmppConnectionService
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import eu.siacs.conversations.ui.glass.LiquidGlassButton
import eu.siacs.conversations.ui.glass.LiquidViewerMenuOverlay
import eu.siacs.conversations.ui.glass.LiquidViewerTopBar
import eu.siacs.conversations.ui.glass.LiquidGlassStyle
import eu.siacs.conversations.ui.glass.rememberGlassStack
import eu.siacs.conversations.ui.glass.rememberLiquidMenuState
import eu.siacs.conversations.ui.glass.rememberMergingGlass
import eu.siacs.conversations.ui.util.ShareUtil
import eu.siacs.conversations.ui.util.ViewUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import kotlin.math.roundToInt

/**
 * Full-screen in-app photo/video viewer — replaces the external "Open with" gallery hand-off.
 * Pages across every photo/video in the conversation (not just the tapped grid tile), loading
 * further messages dynamically as the user approaches either edge of the currently-loaded window.
 */
class MediaViewerActivity : XmppActivity() {

    companion object {
        private const val EXTRA_CONVERSATION = "conversation"
        private const val EXTRA_MESSAGE_UUID = "message_uuid"
        private const val EXTRA_BATCH_UUIDS = "batch_uuids"
        const val EXTRA_RESULT_SHOW_UUID = "show_in_chat_uuid"
        // Opened from the chat itself (not from, say, a search result): with the liquid glass
        // experiment the chat's top bar then carries over into the viewer's, see LiquidViewerTopBar.
        private const val EXTRA_FROM_CHAT = "from_chat"

        @JvmStatic
        @JvmOverloads
        fun launch(
            context: Context,
            message: Message,
            batchUuids: List<String> = emptyList(),
            fromChat: Boolean = false,
        ): Intent {
            val conversation = message.conversation as? Conversation
            return Intent(context, MediaViewerActivity::class.java).apply {
                putExtra(EXTRA_CONVERSATION, conversation?.getUuid())
                putExtra(EXTRA_MESSAGE_UUID, message.getUuid())
                putStringArrayListExtra(EXTRA_BATCH_UUIDS, ArrayList(batchUuids))
                putExtra(EXTRA_FROM_CHAT, fromChat)
            }
        }
    }

    // True when the glass viewer carries the chat's top bar over: then the default slide between the
    // two screens is replaced by a plain fade, so the bar that is in both stays where it is.
    private var glassCarryOver = false

    private val conversationState = mutableStateOf<Conversation?>(null)
    private val startMessageState = mutableStateOf<Message?>(null)
    // Message.transferable's progress/status mutate in place — nothing about the Message
    // reference itself changes, so Compose has no signal to recompose on a transfer tick without
    // this. Bumped from refreshUiReal() (called whenever the rest of the app calls
    // updateConversationUi(), which includes every transfer progress update), threaded down to
    // MediaViewerPage the same way ConversationScreen.kt threads its own `revision` int.
    private val revisionState = mutableIntStateOf(0)
    private var batchUuids: Set<String> = emptySet()
    private var failed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        batchUuids = intent.getStringArrayListExtra(EXTRA_BATCH_UUIDS)?.toSet() ?: emptySet()
        glassCarryOver = intent.getBooleanExtra(EXTRA_FROM_CHAT, false) && LiquidGlass.enabled(this)
        if (glassCarryOver) {
            // Not the default slide: the chat stays where it is and the viewer fades in over it
            // (and out again on the way back), so the top bar, which is in both, does not move.
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.glass_viewer_enter, R.anim.glass_hold)
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.glass_hold, R.anim.glass_viewer_exit)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(R.anim.glass_viewer_enter, R.anim.glass_hold)
            }
        }
        setContent {
            ImpulseExpressiveTheme {
                val conversation = conversationState.value
                val start = startMessageState.value
                if (conversation != null && start != null) {
                    // Adaptive glass chrome: MediaViewerScreen measures how bright the photo is behind
                    // the top bar and flips this. Dark underneath -> light text on dark-tinted glass;
                    // bright underneath -> dark text on light-tinted ("illuminated") glass. This has
                    // nothing to do with the app theme: a night photo is dark in a light theme too.
                    val onDark = remember { mutableStateOf(true) }
                    val viewerColors = if (rememberLiquidGlassEnabled()) {
                        dynamicOrStaticColorScheme(this@MediaViewerActivity, onDark.value)
                    } else MaterialTheme.colorScheme
                    MaterialTheme(colorScheme = viewerColors, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
                    MediaViewerScreen(
                        service = xmppConnectionService,
                        conversation = conversation,
                        startMessage = start,
                        revision = revisionState.intValue,
                        batchUuids = batchUuids,
                        carryOver = glassCarryOver,
                        chromeOnDark = onDark,
                        onClose = { finish() },
                        onShare = { message -> ShareUtil.share(this@MediaViewerActivity, message) },
                        onSave = { message -> saveToDevice(message) },
                        onShowInChat = { message ->
                            setResult(RESULT_OK, Intent().putExtra(EXTRA_RESULT_SHOW_UUID, message.getUuid()))
                            finish()
                        },
                        onOpenExternally = { message ->
                            val file = xmppConnectionService.fileBackend.getFile(message)
                            if (!message.isDeleted && !mediaTransferInProgress(message.transferable?.getStatus()) &&
                                file.hasLocalVideoData()) {
                                if (ViewUtil.view(this@MediaViewerActivity, file, message.getUuid() ?: "")) {
                                    ViewStatusManager.onVideoPlayTapped(xmppConnectionService, message)
                                }
                            } else {
                                Toast.makeText(this@MediaViewerActivity, R.string.error_file_not_found, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteForEveryone = { message -> retractMessage(message) },
                        onDeleteForMyself = { message -> deleteMessageLocally(message) },
                        onModerate = { message -> moderateMessage(message) },
                    )
                    }
                } else {
                    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                        if (!failed) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }
            }
        }
    }

    override fun finish() {
        super.finish()
        // Before Android 14 the closing transition cannot be declared up front.
        if (glassCarryOver && android.os.Build.VERSION.SDK_INT < 34) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.glass_hold, R.anim.glass_viewer_exit)
        }
    }

    // Mirrors ConversationComposeFragment's retractMessage/deleteMessageLocally/onModerateMessage
    // exactly — same primitives, just triggered from this separate Activity. updateConversationUi()
    // is what makes the chat behind us reflect the change without needing this Activity to know
    // anything about the Fragment's own state: it's the same OnConversationUpdate -> refreshUi()
    // -> refresh() -> refreshMessages() chain that already runs for every other local/remote delete.
    private fun retractMessage(message: Message) {
        val conversation = message.conversation as? Conversation ?: return
        // Same belt-and-suspenders guard as ConversationComposeFragment.retractMessage(): without
        // a real server-assigned stanza-id, a MUC retraction only matches the sender's own local
        // uuid and is a no-op for everyone else. Private messages are exempt — they're relayed
        // directly and never get a serverMsgId in the first place; generateRetraction() already
        // falls back to the message's own uuid correctly for that case.
        if (conversation.getMode() == Conversational.MODE_MULTI &&
            !message.isPrivateMessage() &&
            message.serverMsgId == null
        ) {
            Toast.makeText(this, R.string.cannot_delete_for_everyone_yet, Toast.LENGTH_SHORT).show()
            return
        }
        val packet = xmppConnectionService.getMessageGenerator().generateRetraction(message)
        xmppConnectionService.sendMessagePacket(conversation.getAccount(), packet)
        deleteMessageEntirely(message)
    }

    private fun deleteMessageLocally(message: Message) {
        if (message.isFileOrImage && !message.isDeleted && message.getRelativeFilePath() != null) {
            if (xmppConnectionService.fileBackend.deleteFile(message)) {
                message.setDeleted(true)
                xmppConnectionService.evictPreview(message.getUuid())
                xmppConnectionService.updateMessage(message, false)
                xmppConnectionService.updateConversationUi()
            }
            return
        }
        deleteMessageEntirely(message)
    }

    private fun deleteMessageEntirely(message: Message) {
        val conversation = message.conversation as? Conversation ?: return
        if (message.isFileOrImage && message.getRelativeFilePath() != null) {
            xmppConnectionService.fileBackend.deleteFile(message)
            xmppConnectionService.evictPreview(message.getUuid())
        }
        conversation.remove(message)
        xmppConnectionService.databaseBackend.deleteMessage(message.getUuid())
        xmppConnectionService.getNotificationService().clear(message)
        xmppConnectionService.updateConversationUi()
    }

    private fun moderateMessage(message: Message) {
        val account = (message.conversation as? Conversation)?.getAccount() ?: return
        val manager = account.getXmppConnection().getManager(eu.siacs.conversations.xmpp.manager.ModerationManager::class.java)
        val future = manager.moderate(message)
        Futures.addCallback(
            future,
            object : FutureCallback<Void?> {
                override fun onSuccess(result: Void?) {}
                override fun onFailure(t: Throwable) {
                    Toast.makeText(this@MediaViewerActivity, R.string.could_not_moderate_message, Toast.LENGTH_LONG).show()
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    private fun saveToDevice(message: Message) {
        val storageLocation = message.getRelativeFilePath() ?: return
        if (storageLocation.sharedStorage()) return
        val future = xmppConnectionService.fileBackend.saveInternalToExternal(storageLocation)
        Futures.addCallback(
            future,
            object : FutureCallback<Void?> {
                override fun onSuccess(result: Void?) {
                    Toast.makeText(
                        this@MediaViewerActivity,
                        resources.getQuantityString(R.plurals.attachments_saved, 1, 1),
                        Toast.LENGTH_LONG,
                    ).show()
                }

                override fun onFailure(t: Throwable) {
                    Toast.makeText(this@MediaViewerActivity, R.string.could_not_save_files, Toast.LENGTH_LONG).show()
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    override fun refreshUiReal() {
        // No legacy (non-Compose) UI to refresh, but this is still the app-wide signal that a
        // Message's mutable state (transfer progress among it) may have changed — see
        // revisionState's own comment.
        revisionState.intValue++
    }

    override fun onBackendConnected() {
        val conversationUuid = intent.getStringExtra(EXTRA_CONVERSATION)
        val messageUuid = intent.getStringExtra(EXTRA_MESSAGE_UUID)
        val conversation = conversationUuid?.let { xmppConnectionService.findConversationByUuid(it) }
        if (conversation == null || messageUuid == null) {
            failed = true
            finish()
            return
        }
        conversationState.value = conversation
        lifecycleScope.launch(Dispatchers.IO) {
            val message = xmppConnectionService.databaseBackend.getMessage(conversation, messageUuid)
            withContext(Dispatchers.Main) {
                if (message != null) {
                    startMessageState.value = preferLive(conversation, message)
                } else {
                    failed = true
                    finish()
                }
            }
        }
    }
}

private const val WINDOW_BATCH = 12
private const val VIEWER_IMAGE_SIZE_PX = 1600

internal fun mediaTransferInProgress(status: Int?): Boolean = when (status) {
    Transferable.STATUS_CHECKING, Transferable.STATUS_COMPRESSING,
    Transferable.STATUS_UPLOADING, Transferable.STATUS_DOWNLOADING -> true
    else -> false
}

internal fun File.hasLocalVideoData(): Boolean = isFile && canRead() && length() > 0L

/** A playable video can have no decodable preview. Check the file independently of thumbnail IO. */
@Composable
private fun rememberLocalVideo(service: XmppConnectionService, message: Message, revision: Int): Boolean? {
    // The transfer mutates on the same Message instance. Observe the viewer's revision, but
    // only repeat the file check when eligibility or the actual file changes.
    val transferring = remember(message, revision) { mediaTransferInProgress(message.transferable?.getStatus()) }
    if (message.mimeType?.startsWith("video/") != true || transferring) return null
    if (message.isDeleted) return false
    val available = remember(message.getUuid(), message.relativeFilePath) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(available) {
        available.value = withContext(Dispatchers.IO) {
            service.fileBackend.getFile(message).hasLocalVideoData()
        }
    }
    return available.value
}

/** Prefers the conversation's own live in-memory Message over a fresh database read. A DB read
 * (databaseBackend.getMessages*()) always constructs a brand-new Message object with no
 * `transferable` attached, even for a message that's actively uploading/downloading right now —
 * that field only ever lives on the instance the rest of the app is actively mutating, which is
 * the one sitting in Conversation's own in-memory list. Without this, the viewer's real
 * upload/download progress silently never showed for *any* message, including the exact one just
 * tapped to open it, because every message reaching this screen came from one of the DB reads
 * below. Falls back to the DB copy when the conversation has no in-memory copy (older history not
 * currently loaded) — fine, since only recent, actively-transferring messages ever need this.
 */
private fun preferLive(conversation: Conversation, dbMessage: Message): Message =
    conversation.findMessageWithUuid(dbMessage.getUuid()) ?: dbMessage

/** Older-first collection of up to [needed] media messages strictly before [beforeTimestamp],
 * expanding the search further back until either enough are found or history is exhausted. */
private suspend fun collectMediaOlder(
    service: XmppConnectionService,
    conversation: Conversation,
    beforeTimestamp: Long,
    needed: Int,
): List<Message> {
    val result = ArrayList<Message>()
    var cursor = beforeTimestamp
    while (result.size < needed) {
        val batch = service.databaseBackend.getMessages(conversation, 100, cursor)
        if (batch.isEmpty()) break
        cursor = batch.first().timeSent
        result.addAll(0, batch.filter { isMediaCell(it) }.map { preferLive(conversation, it) })
        if (batch.size < 100) break
    }
    return if (result.size > needed) result.subList(result.size - needed, result.size) else result
}

/** Newer-first collection of up to [needed] media messages strictly after [afterTimestamp]. */
private suspend fun collectMediaNewer(
    service: XmppConnectionService,
    conversation: Conversation,
    afterTimestamp: Long,
    needed: Int,
): List<Message> {
    val result = ArrayList<Message>()
    var cursor = afterTimestamp
    while (result.size < needed) {
        val batch = service.databaseBackend.getMessagesAfter(conversation, 100, cursor)
        if (batch.isEmpty()) break
        cursor = batch.last().timeSent
        result.addAll(batch.filter { isMediaCell(it) }.map { preferLive(conversation, it) })
        if (batch.size < 100) break
    }
    return if (result.size > needed) result.subList(0, needed) else result
}

// sendViewStatusStanza itself now lives in ViewStatusManager.kt (same package) -- shared with its
// own video timer instead of duplicated here.

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun MediaViewerScreen(
    service: XmppConnectionService,
    conversation: Conversation,
    startMessage: Message,
    revision: Int,
    batchUuids: Set<String>,
    // The liquid glass viewer was opened from the chat's glass top bar: its own top bar starts out
    // looking like that one and turns into the viewer's (see LiquidViewerTopBar).
    carryOver: Boolean,
    // Written by the brightness sampler below; read by the activity to pick the chrome's colours.
    chromeOnDark: androidx.compose.runtime.MutableState<Boolean>,
    onClose: () -> Unit,
    onShare: (Message) -> Unit,
    onSave: (Message) -> Unit,
    onShowInChat: (Message) -> Unit,
    onOpenExternally: (Message) -> Unit,
    onDeleteForEveryone: (Message) -> Unit,
    onDeleteForMyself: (Message) -> Unit,
    onModerate: (Message) -> Unit,
) {
    val items = remember { mutableStateListOf<Message>() }
    var initialIndex by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var loadingNewer by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Liquid glass experiment (flag): glass top bar, menu and play button over the photo. With the
    // flag off none of this is used and the viewer is as it was.
    val glass = rememberLiquidGlassEnabled()
    val viewerBackdrop = rememberLayerBackdrop()
    // Each glass piece adapts its glass and text to the photo behind it.
    val glassStack = rememberGlassStack(viewerBackdrop, adaptive = true)
    val topMenu = rememberLiquidMenuState()
    val viewerHost = eu.siacs.conversations.ui.glass.rememberFluidHost(rememberMergingGlass())
    // 0: the top bar still looks like the chat's; 1: it is the viewer's. Starts done unless the
    // viewer came from the chat's glass bar.
    val barEnter = remember { Animatable(if (glass && carryOver) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (barEnter.value < 1f) {
            delay(90) // let the fade-in finish before the bar starts to change
            barEnter.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 380f))
        }
    }

    LaunchedEffect(startMessage.getUuid()) {
        val older = withContext(Dispatchers.IO) {
            collectMediaOlder(service, conversation, startMessage.timeSent, WINDOW_BATCH)
        }
        val newer = withContext(Dispatchers.IO) {
            collectMediaNewer(service, conversation, startMessage.timeSent, WINDOW_BATCH)
        }
        // Siblings sharing startMessage's exact timestamp never show up in `older`/`newer` above
        // — both use strict </> on timeSent, so a message tied with the anchor falls through
        // both (see getMessagesAtTimestamp's own doc for why ties are common: a multi-photo album
        // delivered together, especially via MAM/offline delivery, often lands on one timestamp).
        // Without this, opening the viewer on any photo from such an album showed only that one
        // photo with nothing to swipe to — every sibling silently missing from both queries.
        val tied = withContext(Dispatchers.IO) {
            service.databaseBackend.getMessagesAtTimestamp(conversation, startMessage.timeSent)
                .filter { isMediaCell(it) }
                .map { preferLive(conversation, it) }
        }.ifEmpty { listOf(startMessage) }
        items.clear()
        items.addAll(older)
        items.addAll(tied)
        items.addAll(newer)
        val tiedIndex = tied.indexOfFirst { it.getUuid() == startMessage.getUuid() }
        initialIndex = older.size + if (tiedIndex >= 0) tiedIndex else 0
        ready = true
    }

    if (!ready || items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
        return
    }

    val pagerState = rememberPagerState(initialPage = initialIndex) { items.size }

    LaunchedEffect(pagerState.currentPage, items.size) {
        if (pagerState.currentPage <= 2 && !loadingOlder) {
            val oldest = items.firstOrNull()
            if (oldest != null) {
                loadingOlder = true
                val more = withContext(Dispatchers.IO) {
                    collectMediaOlder(service, conversation, oldest.timeSent, WINDOW_BATCH)
                }
                loadingOlder = false
                if (more.isNotEmpty()) {
                    val anchorUuid = items.getOrNull(pagerState.currentPage)?.getUuid()
                    items.addAll(0, more)
                    val newIndex = items.indexOfFirst { it.getUuid() == anchorUuid }
                    if (newIndex >= 0 && newIndex != pagerState.currentPage) {
                        pagerState.scrollToPage(newIndex)
                    }
                }
            }
        }
        if (pagerState.currentPage >= items.size - 3 && !loadingNewer) {
            val newest = items.lastOrNull()
            if (newest != null) {
                loadingNewer = true
                val more = withContext(Dispatchers.IO) {
                    collectMediaNewer(service, conversation, newest.timeSent, WINDOW_BATCH)
                }
                loadingNewer = false
                if (more.isNotEmpty()) items.addAll(more)
            }
        }
    }

    val currentMessage = items.getOrNull(pagerState.currentPage) ?: startMessage
    val localVideo = rememberLocalVideo(service, currentMessage, revision)
    // A "batch" of 1 (a lone bubble, not a grid tile) never counts as being "in the batch" —
    // there's nothing distinct from whole-history to show for a single photo.
    val inBatch = batchUuids.size > 1 && currentMessage.getUuid() in batchUuids
    var chromeVisible by remember { mutableStateOf(true) }

    // View-status: report "viewing" once an incoming image's page has actually been current for
    // MIN_IMAGE_DWELL_MS (not the instant it becomes current) and "viewed" when it stops being
    // current after that — debounced so a fast swipe-through never reports anything at all,
    // rather than flashing gray-then-green for a photo nobody actually looked at.
    // Video viewing receipts come from the playback callbacks below.
    DisposableEffect(currentMessage.getUuid()) {
        val message = currentMessage
        val reportable = message.type == Message.TYPE_IMAGE && message.status == Message.STATUS_RECEIVED
        var reportedViewing = false
        val dwellJob = if (reportable) {
            scope.launch {
                delay(ViewStatusManager.MIN_IMAGE_DWELL_MS)
                reportedViewing = true
                sendViewStatusStanza(service, message, ViewStatusManager.WIRE_VIEWING)
            }
        } else null
        onDispose {
            dwellJob?.cancel()
            if (reportedViewing) sendViewStatusStanza(service, message, ViewStatusManager.WIRE_VIEWED)
        }
    }
    // Tapping the photo to hide the top bar also hides the system status/navigation bars, same
    // full-immersive behavior as the stock gallery/Photos apps — and the reverse on tapping again.
    // WindowCompat.getInsetsController() needs the Activity's real Window, not anything Compose
    // hands out on its own, hence going through LocalView.current's hosting Activity.
    val view = LocalView.current
    LaunchedEffect(chromeVisible) {
        val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = (view.context as? android.app.Activity)?.window ?: return@onDispose
            WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }
    var deleteTarget by remember { mutableStateOf<Message?>(null) }
    var deleting by remember { mutableStateOf(false) }
    // Destination half of the save-button shared-bounds transform — see saveButton below and the
    // Card at the bottom of this Box. Collapses on its own BackHandler like Invite's own card.
    var saveCardExpanded by remember { mutableStateOf(false) }

    fun confirmDelete(action: (Message) -> Unit) {
        val target = deleteTarget ?: return
        deleteTarget = null
        scope.launch {
            // Brief, non-cancelable grace period — just enough to register that the tap landed
            // and something is about to happen, not a real undo window.
            deleting = true
            delay(600)
            action(target)
            onClose()
        }
    }

    val saveBack = rememberOverlayBackProgress(saveCardExpanded) { saveCardExpanded = false }
    // Same spring pairing StartConversationScreen's Invite row→card transform uses: more bounce
    // expanding out, a quicker settle collapsing back in.
    val saveBoundsTransform = BoundsTransform { _, _ ->
        spring(
            stiffness = 380f,
            dampingRatio = if (saveCardExpanded) Spring.DampingRatioMediumBouncy else 0.8f,
        )
    }

    val videoUuid = currentMessage.getUuid()
    val videoFile = remember(currentMessage, localVideo) {
        if (localVideo == true) runCatching { service.fileBackend.getFile(currentMessage) }.getOrNull()
        else null
    }
    var viewerPlaying by remember(videoUuid) { mutableStateOf(false) }
    var viewerOpened by remember(videoUuid) { mutableStateOf(false) }
    var viewerFinished by remember(videoUuid) { mutableStateOf(false) }
    var playbackReported by remember(videoUuid) { mutableStateOf(false) }
    var viewerSeek by remember(videoUuid) { mutableStateOf<RoundVideoSeek?>(null) }
    fun pauseViewerReceipt() {
        if (playbackReported) {
            playbackReported = false
            ViewStatusManager.reportVideo(service, currentMessage, ViewStatusManager.WIRE_PAUSED)
        }
    }
    DisposableEffect(videoUuid) {
        onDispose {
            pauseViewerReceipt()
            if (videoUuid != null) AudioPlaybackController.pauseRoundVideo(videoUuid)
        }
    }
    var viewerProgress by remember(videoUuid) { mutableFloatStateOf(0f) }
    var scrubProgress by remember(videoUuid) { mutableStateOf<Float?>(null) }
    var bottomChromeHeight by remember { mutableIntStateOf(0) }
    val videoBottomInset = with(LocalDensity.current) { bottomChromeHeight.toDp() }
    val viewerBackground = Color.Black
    val videoDuration by produceState(0, videoFile) {
        if (videoFile != null) value = withContext(Dispatchers.IO) {
            service.fileBackend.getLocalMediaRuntime(currentMessage)
        }
    }
    val playing = viewerPlaying && videoUuid != null && AudioPlaybackController.roundVideoUuid == videoUuid
    LaunchedEffect(playing) { if (!playing) pauseViewerReceipt() }
    val openExternal: (() -> Unit)? = if (videoFile != null && videoUuid != null) {
        {
            pauseViewerReceipt()
            viewerPlaying = false
            AudioPlaybackController.pauseRoundVideo(videoUuid)
            onOpenExternally(currentMessage)
        }
    } else null

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().background(viewerBackground)) {
        // The photo is what the glass looks through (recorded as the stack's screen), so the pager
        // alone; nothing glass is inside it.
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = scrubProgress == null,
            // The black behind the photo is part of what the glass looks through too.
            modifier = Modifier.fillMaxSize()
                .then(if (glass) Modifier.layerBackdrop(viewerBackdrop).background(viewerBackground) else Modifier),
        ) { page ->
            val showPlayer = page == pagerState.currentPage && viewerOpened && videoFile != null && videoUuid != null
            Box(
                Modifier.fillMaxSize().padding(bottom = if (localVideo == true && chromeVisible) videoBottomInset else 0.dp),
            ) {
                if (showPlayer && videoFile != null && videoUuid != null) {
                    Box(Modifier.fillMaxSize().clickable(indication = null,
                        interactionSource = remember { MutableInteractionSource() }) {
                        chromeVisible = !chromeVisible
                    }) {
                        RoundVideoPlayback(
                            videoFile, playing, fit = true, seek = viewerSeek, initialProgress = viewerProgress,
                            onStop = { viewerPlaying = false; AudioPlaybackController.pauseRoundVideo(videoUuid) },
                            onStarted = {
                                playbackReported = true
                                ViewStatusManager.reportVideo(service, currentMessage, ViewStatusManager.WIRE_VIEWING)
                            },
                            onProgress = { viewerProgress = it },
                            onFinished = {
                                playbackReported = false
                                viewerFinished = true
                                ViewStatusManager.reportVideo(service, currentMessage, ViewStatusManager.WIRE_VIEWED)
                            },
                        )
                    }
                } else {
                    MediaViewerPage(
                        service = service,
                        message = items[page],
                        revision = revision,
                        onTap = { chromeVisible = !chromeVisible },
                    )
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart).zIndex(1f),
        ) {
            if (glass) {
                LiquidViewerTopBar(
                    conversation = conversation,
                    revision = revision,
                    dateText = rememberViewerDateText(currentMessage),
                    glass = glassStack,
                    menu = topMenu,
                    enter = { barEnter.value },
                    onBack = onClose,
                    onShare = { onShare(currentMessage) },
                    fluidHost = viewerHost,
                    downloadBubble = { bubbleGlass, icon ->
                        // Its own AnimatedVisibility, as the Material bar's save button has:
                        // the real scope to hand to sharedBounds, the source half of the
                        // transform into the save card.
                        AnimatedVisibility(
                            visible = !saveCardExpanded,
                            enter = EnterTransition.None,
                            exit = ExitTransition.None,
                        ) {
                            LiquidGlassButton(
                                onClick = { saveCardExpanded = true },
                                glass = bubbleGlass,
                                style = LiquidGlassStyle.Bar,
                                modifier = Modifier.size(48.dp).sharedBounds(
                                    rememberSharedContentState("save_card"),
                                    animatedVisibilityScope = this@AnimatedVisibility,
                                    enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                                    exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                                    boundsTransform = saveBoundsTransform,
                                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                ),
                                content = icon,
                            )
                        }
                    },
                )
            } else MediaViewerTopBar(
                message = currentMessage,
                conversation = conversation,
                onBack = onClose,
                onShare = { onShare(currentMessage) },
                onShowInChat = { onShowInChat(currentMessage) },
                onOpenExternally = openExternal,
                onDelete = { deleteTarget = currentMessage },
                saveButton = {
                    // Its own AnimatedVisibility (rather than relying on the outer chrome one)
                    // so this item carries a real AnimatedVisibilityScope to hand to sharedBounds
                    // below — the source half of the transform into the destination Card.
                    AnimatedVisibility(
                        visible = !saveCardExpanded,
                        enter = EnterTransition.None,
                        exit = ExitTransition.None,
                    ) {
                        ViewerChipButton(
                            iconRes = R.drawable.ic_download_24dp,
                            contentDescription = stringResource(R.string.save),
                            onClick = { saveCardExpanded = true },
                            modifier = Modifier.sharedBounds(
                                rememberSharedContentState("save_card"),
                                animatedVisibilityScope = this@AnimatedVisibility,
                                enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                                exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                                boundsTransform = saveBoundsTransform,
                                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                            ),
                        )
                    }
                },
            )
        }
        if (localVideo == false && !pagerState.isScrollInProgress) {
            Text(stringResource(R.string.error_file_not_found), color = Color.White,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.7f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (glass) {
            LiquidViewerMenuOverlay(
                menu = topMenu,
                glass = glassStack,
                deleteLabel = stringResource(
                    if (mediaKindOf(currentMessage) == MediaKind.IMAGE) R.string.delete_images
                    else R.string.delete_files
                ),
                onShowInChat = { onShowInChat(currentMessage) },
                onOpenExternally = openExternal,
                onDelete = { deleteTarget = currentMessage },
                fluid = viewerHost,
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomStart),
        ) {
            Column(Modifier.onSizeChanged { bottomChromeHeight = it.height }) {
                if (videoFile != null && videoUuid != null) {
                    VideoTransport(
                        background = viewerBackground,
                        playing = playing,
                        progress = scrubProgress ?: viewerProgress,
                        durationMs = videoDuration,
                        onPlayPause = {
                            if (playing) {
                                viewerPlaying = false
                                AudioPlaybackController.pauseRoundVideo(videoUuid)
                            } else {
                                if (viewerFinished) {
                                    viewerSeek = RoundVideoSeek(0f)
                                    viewerProgress = 0f
                                }
                                viewerFinished = false
                                viewerOpened = true
                                viewerPlaying = true
                                AudioPlaybackController.playRoundVideo(videoUuid, keepRoundPreview = false)
                            }
                        },
                        onScrub = { scrubProgress = it },
                        onSeek = {
                            val fraction = scrubProgress ?: return@VideoTransport
                            scrubProgress = null
                            viewerProgress = fraction
                            viewerFinished = fraction >= 1f
                            viewerSeek = RoundVideoSeek(fraction)
                            viewerOpened = true
                        },
                    )
                }
                MediaViewerFilmstrip(
                    service = service,
                    items = items,
                    currentIndex = pagerState.currentPage,
                    batchUuids = batchUuids,
                    inBatch = inBatch,
                    onSelect = { idx -> scope.launch { pagerState.animateScrollToPage(idx) } },
                )
            }
        }
        // Outgoing photo/video opened from a batch: its own status icons, bottom right above the
        // filmstrip -- the same two-icon rendering the chat footer uses (error left, live/check
        // icon right), for the photo currently on screen.
        val viewerStatus =
            if (inBatch && currentMessage.status != Message.STATUS_RECEIVED) {
                summarizeStatus(listOf(currentMessage), null)
            } else null
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && viewerStatus != null && !viewerStatus.isEmpty,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 14.dp, bottom = if (videoFile != null) videoBottomInset else 76.dp),
        ) {
            if (viewerStatus != null) {
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.46f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    OutgoingStatusIcons(
                        summary = viewerStatus,
                        size = 22.dp,
                        grayColor = Color.White.copy(alpha = 0.85f),
                        tappable = false,
                    )
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = deleting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(text = stringResource(R.string.deleting), color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }

        val saveScrimAlpha by animateFloatAsState(
            targetValue = if (saveCardExpanded) 0.32f else 0f,
            animationSpec = spring(stiffness = 1600f, dampingRatio = 1.0f),
            label = "save_card_scrim",
        )
        if (saveScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .predictiveScrim(saveBack)
                    .background(Color.Black.copy(alpha = saveScrimAlpha))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) { saveCardExpanded = false },
            )
        }
        // Destination half of the transform — a floating elevated card, same treatment as
        // Invite/Add Contact, that grows from the save button's own position.
        AnimatedVisibility(
            visible = saveCardExpanded,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
            modifier = Modifier.align(Alignment.Center),
        ) {
            val alreadySaved = remember(currentMessage.getUuid()) {
                currentMessage.getRelativeFilePath()?.sharedStorage() == true
            }
            Surface(
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .predictiveOverlayMotion(saveBack, androidx.compose.ui.graphics.TransformOrigin(0f, 1f))
                    .sharedBounds(
                        rememberSharedContentState("save_card"),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                        exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                        boundsTransform = saveBoundsTransform,
                        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                    )
                    // Consume touches so taps inside don't fall through to the scrim.
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) {},
            ) {
                SaveStatusCardContent(
                    heroIconRes = R.drawable.ic_download_24dp,
                    alreadySaved = alreadySaved,
                    onSave = { onSave(currentMessage) },
                    onClose = { saveCardExpanded = false },
                )
            }
        }
    }
    }
    val target = deleteTarget
    if (target != null) {
        DeleteMessageSheet(
            message = target,
            onDeleteForEveryone = { confirmDelete(onDeleteForEveryone) },
            onDeleteForMyself = { confirmDelete(onDeleteForMyself) },
            onModerate = { confirmDelete(onModerate) },
            onDismiss = { deleteTarget = null },
        )
    }
}

private enum class MediaKind { IMAGE, FILE }

private fun mediaKindOf(message: Message): MediaKind =
    if (message.mimeType?.startsWith("video/") == true) MediaKind.FILE else MediaKind.IMAGE

/** When the photo was sent, for the line under the name in the top bar (both versions of it). */
@Composable
private fun rememberViewerDateText(message: Message): String {
    val context = LocalContext.current
    // Same "Today / Yesterday / weekday-if-within-7-days / full date" convention as the chat's
    // own date pills — a bare weekday name (e.g. "Sunday") is only unambiguous for a recent
    // message; anything older needs the actual date, which formatDatePill already handles.
    val day = formatDatePill(context, message.timeSent)
    val time = remember(message.getUuid()) {
        android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(message.timeSent))
    }
    return "$day · $time"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VideoTransport(
    background: Color,
    playing: Boolean,
    progress: Float,
    durationMs: Int,
    onPlayPause: () -> Unit,
    onScrub: (Float) -> Unit,
    onSeek: () -> Unit,
) {
    val seekLabel = stringResource(R.string.video_seek)
    val colors = MaterialTheme.colorScheme
    val accent = remember(colors.primary, background) {
        val preferred = colors.primary
        if (videoControlContrast(preferred, background) >= 4.5f) {
            preferred
        } else {
            listOf(Color(0xFFA9CBFF), Color(0xFF123D80))
                .maxBy { videoControlContrast(it, background) }
                .takeIf { videoControlContrast(it, background) >= 4.5f }
                ?: videoControlMonochrome(background)
        }
    }
    val iconColor = videoControlMonochrome(accent)
    val inactiveTrack = lerp(background, accent, 0.65f)
        .takeIf { videoControlContrast(it, background) >= 3f } ?: accent
    val fraction = progress.coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledIconButton(
            onClick = onPlayPause,
            shapes = IconButtonDefaults.shapes(
                shape = RoundedCornerShape(if (playing) 16.dp else 26.dp),
                pressedShape = RoundedCornerShape(12.dp),
            ),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accent,
                contentColor = iconColor,
            ),
            modifier = Modifier.size(52.dp),
        ) {
            Icon(
                painterResource(if (playing) R.drawable.ic_pause_24dp else R.drawable.ic_play_arrow_24dp),
                stringResource(if (playing) R.string.recording_pause else R.string.play_video),
            )
        }
        Column(Modifier.weight(1f)) {
            Slider(
                value = fraction,
                onValueChange = onScrub,
                onValueChangeFinished = onSeek,
                enabled = durationMs > 0,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = inactiveTrack,
                    activeTickColor = iconColor,
                    inactiveTickColor = background,
                ),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = seekLabel },
            )
            VideoSeekTimes(fraction, durationMs, accent)
        }
    }
}

private fun videoControlMonochrome(background: Color): Color =
    if (videoControlContrast(Color.Black, background) >= 4.5f) Color.Black else Color.White

private fun videoControlContrast(first: Color, second: Color): Float {
    val firstLuminance = first.luminance()
    val secondLuminance = second.luminance()
    return (maxOf(firstLuminance, secondLuminance) + 0.05f) /
        (minOf(firstLuminance, secondLuminance) + 0.05f)
}

@Composable
private fun VideoSeekTimes(progress: Float, durationMs: Int, color: Color) {
    val elapsed = (durationMs * progress).roundToInt()
    val style = MaterialTheme.typography.labelMedium
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Text(videoTime(elapsed), Modifier.clearAndSetSemantics {}, color = color, style = style, maxLines = 1)
            Text("−${videoTime((durationMs - elapsed).coerceAtLeast(0))}",
                Modifier.clearAndSetSemantics {}, color = color, style = style, maxLines = 1)
            Text(videoTime(durationMs), color = color, style = style, maxLines = 1)
        },
    ) { measurables, constraints ->
        val (elapsedLabel, remainingLabel, totalLabel) =
            measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val width = constraints.maxWidth
        val height = maxOf(elapsedLabel.height, remainingLabel.height, totalLabel.height)
        val handleGap = 8.dp.roundToPx()
        val fadeDistance = 10.dp.toPx()
        val handleX = (width * progress).roundToInt()
        val elapsedX = handleX - handleGap - elapsedLabel.width
        val remainingX = handleX + handleGap
        val totalX = width - totalLabel.width
        val elapsedClearance = minOf(elapsedX, totalX - handleX)
        val remainingClearance = totalX - handleGap - remainingX - remainingLabel.width

        layout(width, height) {
            totalLabel.placeRelative(totalX, 0)
            if (durationMs > 0 && elapsedClearance > 0) {
                elapsedLabel.placeRelativeWithLayer(elapsedX, 0) {
                    alpha = (elapsedClearance / fadeDistance).coerceAtMost(1f)
                }
            }
            if (durationMs > 0 && remainingClearance > 0) {
                remainingLabel.placeRelativeWithLayer(remainingX, 0) {
                    alpha = (remainingClearance / fadeDistance).coerceAtMost(1f)
                }
            }
        }
    }
}

private fun videoTime(milliseconds: Int): String =
    eu.siacs.conversations.utils.TimeFrameUtils.formatElapsedTime(milliseconds.toLong(), false)

@Composable
private fun MediaViewerTopBar(
    message: Message,
    conversation: Conversation,
    onBack: () -> Unit,
    onShare: () -> Unit,
    // Built by the caller (MediaViewerScreen) rather than a plain onClick — it carries the
    // save-card shared-bounds transform's source half, which needs a real AnimatedVisibilityScope
    // only available up in the SharedTransitionLayout this bar itself doesn't have access to.
    saveButton: @Composable () -> Unit,
    onShowInChat: () -> Unit,
    onOpenExternally: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val dateText = rememberViewerDateText(message)
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.4f))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
    ) {
        ViewerChipButton(iconRes = R.drawable.ic_arrow_back_24dp, contentDescription = stringResource(R.string.back), onClick = onBack)
        Spacer(Modifier.width(10.dp))
        androidx.compose.foundation.layout.Column {
            Text(
                text = conversation.getName()?.toString() ?: "",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(text = dateText, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ViewerChipButton(iconRes = R.drawable.ic_share_24dp, contentDescription = stringResource(R.string.share), onClick = onShare)
            saveButton()
            Box {
                ViewerChipButton(
                    iconRes = R.drawable.ic_more_horiz_24dp,
                    contentDescription = stringResource(R.string.more_options),
                    onClick = { menuExpanded = true },
                )
                ExpressiveDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    ExpressiveMenuItem(
                        iconRes = R.drawable.ic_visibility_24dp,
                        label = stringResource(R.string.show_in_chat),
                        onClick = {
                            menuExpanded = false
                            onShowInChat()
                        },
                    )
                    if (onOpenExternally != null) {
                        ExpressiveMenuItem(
                            iconRes = R.drawable.ic_video_open_external,
                            label = stringResource(R.string.video_open_external),
                            onClick = {
                                menuExpanded = false
                                onOpenExternally()
                            },
                        )
                    }
                    val deleteLabel = if (mediaKindOf(message) == MediaKind.IMAGE) {
                        stringResource(R.string.delete_images)
                    } else {
                        stringResource(R.string.delete_files)
                    }
                    ExpressiveMenuItem(
                        iconRes = R.drawable.ic_delete_24dp,
                        label = deleteLabel,
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerChipButton(
    iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun MediaViewerPage(
    service: XmppConnectionService,
    message: Message,
    revision: Int,
    onTap: () -> Unit,
) {
    val uuid = message.getUuid()
    val isVideo = message.mimeType?.startsWith("video/") == true
    val bitmapState = remember(uuid) { mutableStateOf<ImageBitmap?>(null) }
    val transferStatus = message.transferable?.getStatus()
    val downloading = transferStatus == Transferable.STATUS_DOWNLOADING
    LaunchedEffect(uuid, downloading, message.relativeFilePath) {
        if (downloading) return@LaunchedEffect
        val bm = withContext(Dispatchers.IO) {
            try {
                service.fileBackend.getThumbnail(message, VIEWER_IMAGE_SIZE_PX, false, false)
            } catch (_: Exception) {
                null
            }
        }
        if (bm != null) bitmapState.value = bm.asImageBitmap()
    }
    val bitmap = bitmapState.value
    // transferable.getProgress() mutates in place; reading `revision` re-triggers this read — same
    // pattern MessageContent/MediaGridCell use for their own upload/download progress. A local
    // thumbnail decodes instantly once the file exists on disk (true immediately for an outgoing
    // message, before the upload itself even starts), so `uploading` has to be checked separately
    // from "no bitmap yet" — otherwise this page would look finished the whole time it's uploading,
    // same bug the grid cell had.
    val transferable = message.transferable
    val transferableProgress = remember(uuid, revision) { transferable?.getProgress() }
    val transferring = mediaTransferInProgress(transferStatus)
    val animatedProgress by animateFloatAsState(
        targetValue = (transferableProgress ?: 0) / 100f,
        animationSpec = tween(durationMillis = 300),
        label = "viewerTransferProgress",
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            val zoomableState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 5f))
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().zoomable(zoomableState, onClick = { onTap() }),
            )
            if (transferring) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                if ((transferableProgress ?: 0) > 0) {
                    CircularWavyProgressIndicator(progress = { animatedProgress }, color = Color.White)
                } else {
                    CircularWavyProgressIndicator(color = Color.White)
                }
            }
        } else if (isVideo && !transferring) {
            Box(Modifier.fillMaxSize().clickable(onClick = onTap))
        } else if (transferring && (transferableProgress ?: 0) > 0) {
            CircularWavyProgressIndicator(progress = { animatedProgress }, color = Color.White)
        } else {
            CircularWavyProgressIndicator(color = Color.White)
        }
    }
}

@Composable
private fun MediaViewerFilmstrip(
    service: XmppConnectionService,
    items: List<Message>,
    currentIndex: Int,
    batchUuids: Set<String>,
    inBatch: Boolean,
    onSelect: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .background(Color.Black.copy(alpha = 0.46f)),
    ) {
        AnimatedContent(
            targetState = inBatch,
            transitionSpec = {
                (scaleIn(tween(220), initialScale = 0.7f) + fadeIn(tween(220)))
                    .togetherWith(scaleOut(tween(160), targetScale = 0.7f) + fadeOut(tween(160)))
            },
            label = "filmstripScope",
        ) { showBatchOnly ->
            val strip = if (showBatchOnly) {
                items.filter { it.getUuid() in batchUuids }
            } else {
                val from = (currentIndex - 6).coerceAtLeast(0)
                val to = (currentIndex + 7).coerceAtMost(items.size)
                items.subList(from, to)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                strip.forEach { message ->
                    val index = items.indexOf(message)
                    val isCurrent = index == currentIndex
                    FilmstripThumb(
                        service = service,
                        message = message,
                        current = isCurrent,
                        onClick = { if (index >= 0) onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilmstripThumb(service: XmppConnectionService, message: Message, current: Boolean, onClick: () -> Unit) {
    val uuid = message.getUuid()
    val size = if (current) 44.dp else 40.dp
    val shape = RoundedCornerShape(if (current) 15.dp else 12.dp)
    // Most filmstrip entries were never rendered as a grid tile or bubble, so ThumbnailCache
    // won't have them yet — decode on demand, same as MediaGridCell does for the in-chat grid.
    if (ThumbnailCache.get(uuid) == null) {
        LaunchedEffect(uuid) {
            val bm = withContext(Dispatchers.IO) {
                try { service.fileBackend.getThumbnail(message, 120, false, false) } catch (_: Exception) { null }
            }
            if (bm != null) ThumbnailCache.put(uuid, bm.asImageBitmap())
        }
    }
    val bitmap = ThumbnailCache.get(uuid)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .then(
                if (current) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.15f)))
        }
    }
}
