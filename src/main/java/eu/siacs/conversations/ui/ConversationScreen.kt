@file:Suppress("RestrictedApi")

package eu.siacs.conversations.ui

import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import android.text.InputType
import android.text.TextWatcher
import android.text.format.DateUtils
import android.widget.EditText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.ime
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.toPath
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import eu.siacs.conversations.ui.glass.LiquidChatMenuOverlay
import eu.siacs.conversations.ui.glass.LiquidGlassPanel
import eu.siacs.conversations.ui.glass.LiquidGlassStyle
import eu.siacs.conversations.ui.glass.LiquidInputBar
import eu.siacs.conversations.ui.glass.LiquidTopBar
import eu.siacs.conversations.ui.glass.rememberGlassScrollMeter
import eu.siacs.conversations.ui.glass.rememberGlassStack
import eu.siacs.conversations.ui.glass.rememberLiquidMenuState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.siacs.conversations.AppSettings
import eu.siacs.conversations.R
import eu.siacs.conversations.entities.Conversation
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.entities.Message
import eu.siacs.conversations.entities.Reaction
import eu.siacs.conversations.entities.Transferable
import eu.siacs.conversations.ui.adapter.MessageAdapter
import eu.siacs.conversations.utils.MessageUtils
import eu.siacs.conversations.utils.UIHelper
import im.conversations.android.xmpp.model.reactions.Restrictions
import im.conversations.android.xmpp.model.stanza.Presence
import im.conversations.android.xmpp.model.state.Composing
import eu.siacs.conversations.xmpp.manager.ChatStateManager
import eu.siacs.conversations.xmpp.manager.ActivityStatusManager
import eu.siacs.conversations.xmpp.manager.EntityTimeManager
import eu.siacs.conversations.xmpp.manager.JingleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.withContext

sealed class RecordingUiState {
    object Idle : RecordingUiState()
    data class Active(val elapsedMs: Long, val paused: Boolean) : RecordingUiState()
}

internal enum class ReactionHelpAction { DISMISS, SCROLL }

/** Observable state for the Compose conversation screen. */
class ConversationScreenState {
    val roundVideoOpen = mutableStateOf(false)
    internal val roundVideoControls = RoundVideoControls()
    internal val sendLaunches = SendLaunchState()
    // Bound only for the lifetime of the AndroidView in ComposerTextField.
    internal var composerEditor: EditText? = null
    // neverEqualPolicy: Conversation is a mutable Java object — same reference after an
    // in-place status update looks equal to structuralEqualityPolicy, so Compose would skip
    // recomposition. neverEqualPolicy treats every write as a change.
    internal val conversation = mutableStateOf<Conversation?>(null, androidx.compose.runtime.neverEqualPolicy())
    // neverEqualPolicy: same Message references after in-place status mutation look equal to
    // structuralEqualityPolicy, causing Compose to skip recomposition and leaving the status
    // icon stale. neverEqualPolicy treats every write as a change.
    internal val messages = mutableStateOf<List<Message>>(emptyList(), androidx.compose.runtime.neverEqualPolicy())
    internal val revision = mutableIntStateOf(0)
    internal val unreadCount = mutableIntStateOf(0)
    internal val inputText = mutableStateOf("")
    internal val replyingTo = mutableStateOf<Message?>(null)
    internal val correcting = mutableStateOf<Message?>(null)
    internal val attachments: SnapshotStateList<eu.siacs.conversations.ui.util.Attachment> =
        mutableStateListOf()
    val recordingState = mutableStateOf<RecordingUiState>(RecordingUiState.Idle)
    val recordingBars = mutableStateOf<List<Float>>(emptyList())
    val recordingPreviewPlaying = mutableStateOf(false)
    val recordingPreviewFraction = androidx.compose.runtime.mutableFloatStateOf(0f)
    val recordingDiscarding = mutableStateOf(false)

    internal val pinnedMessages = mutableStateOf<List<Message>>(emptyList())
    internal val pinnedBannerVisible = mutableStateOf(false)
    // The "a message was sent again automatically" card (expanded from the scroll button).
    internal val resentCardVisible = mutableStateOf(false)
    internal val reactionHelpVisible = mutableStateOf(false)
    internal val reactionHelpAction = mutableStateOf<ReactionHelpAction?>(null)
    internal val showPinnedMessagesOverlay = mutableStateOf(false)
    // The support-only "Track for this person" card (see TrackItemCard.kt).
    internal val trackCardVisible = mutableStateOf(false)
    internal val replyStatusPickerVisible = mutableStateOf(false)
    internal val replyStatusAnchor = mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    internal val replyStatusContainer = mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    internal val replyStatusChoiceEpoch = mutableIntStateOf(0)
    // The attach card (see AttachCard.kt): open or not, how far its expansion has got, where the
    // paperclip button is (window coordinates) and how tall the message bar is.
    internal val attachCardOpen = mutableStateOf(false)
    internal val attachOverKeyboard = mutableStateOf(false)
    internal val attachProgress = androidx.compose.animation.core.Animatable(0f)
    internal val attachAnchor = mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    internal val inputBarHeightPx = mutableIntStateOf(0)
    // Bumped (event counter) by MessageList when the list reaches the bottom after being scrolled
    // away; InputBar plays its springy arch on every change. Only ever written behind the
    // EXPERIMENTAL_ANIMATIONS flag.
    // The single rubber-band stretch (px, 0 at rest, >0 = stretched) shared by the message list
    // (lifts) and the input bar (its top edge arches up) so the two move as one. Driven only by
    // MessageList behind EXPERIMENTAL_ANIMATIONS; read in graphicsLayer/drawBehind so a change never
    // recomposes anything.
    internal val rubber = androidx.compose.animation.core.Animatable(0f)
    internal val barBump = mutableIntStateOf(0)
    // 0..1: how hard the list arrived at the bottom (fling velocity), scaling the bump.
    internal val barBumpStrength = androidx.compose.runtime.mutableFloatStateOf(1f)
    // Pull-up-at-the-bottom: displayed pull in px (rubber-banded) while a finger is dragging, and
    // whether one still is; when it isn't, InputBar springs its own copy back to 0.
    internal val barPullPx = androidx.compose.runtime.mutableFloatStateOf(0f)
    internal val barPullDragging = mutableStateOf(false)
    internal val requestScrollToUuid = mutableStateOf<String?>(null)
    // Messages that got a reaction while off screen (uuid -> the new emoji). They turn the
    // scroll button into a heart; tapping it walks to them one by one.
    internal val pendingReactions = androidx.compose.runtime.mutableStateMapOf<String, Set<String>>()
    // Set when the heart is tapped, promoted to [reactionBlink] once the scroll has landed.
    internal var pendingBlink: Pair<String, Set<String>>? = null
    // (message uuid, emoji) whose chips flash right now.
    internal val reactionBlink = mutableStateOf<Pair<String, Set<String>>?>(null)
    internal val deleteTarget = mutableStateOf<Message?>(null)
    internal val moderateTarget = mutableStateOf<Message?>(null)
    // Both set by the Fragment after MediaSelectionActivity returns a result — Compose can't be
    // handed a result directly (the picker is a separate Activity), so these are the drop box.
    internal val deleteGroupTarget = mutableStateOf<List<Message>?>(null)
    internal val pendingSelectionMerge = mutableStateOf<List<String>?>(null)
    // message UUIDs that a remote peer is actively editing right now
    internal val remoteEditingIds = mutableStateOf<Set<String>>(emptySet())
    // UUIDs mid-way through the delete slide-out+collapse animation -- still present in
    // `messages` (the actual retraction/local-delete call is deliberately deferred until the
    // animation finishes, see ConversationScreen's animatedDelete()), but MessageRow renders them
    // as AnimatedVisibility(visible = false) so they visually leave first and the rest of the
    // list reflows into the gap, instead of just vanishing the instant the action fires.
    internal val pendingRemovalUuids: SnapshotStateList<String> = mutableStateListOf()

    fun update(conversation: Conversation?, source: List<Message>) {
        this.conversation.value = conversation
        messages.value = messagesForConversation(conversation?.getUuid(), source)
        unreadCount.intValue = conversation?.unreadCount() ?: 0
        revision.intValue++
    }

    fun setRemoteEditing(messageId: String, active: Boolean) {
        val current = remoteEditingIds.value
        remoteEditingIds.value = if (active) current + messageId else current - messageId
    }

    fun updatePinned(pinned: List<Message>) {
        pinnedMessages.value = pinned
        if (pinned.isEmpty()) pinnedBannerVisible.value = false
        else if (!pinnedBannerVisible.value) pinnedBannerVisible.value = true
    }

    fun setInput(text: String) {
        inputText.value = text
    }

    fun getInput(): String = inputText.value

    /** Consume only the submitted draft. No animation callback ever mutates the editor. */
    internal fun onTextSent(body: String, uuid: String?, chat: String?, fullEffects: Boolean) {
        if (getInput().trim() != body) return
        val editor = composerEditor?.takeIf { it.text.toString().trim() == body }
        val origin = sendLaunches.textOrigin
        if (fullEffects && correcting.value == null && !origin.isEmpty) {
            sendLaunches.enqueue(uuid, chat, origin, body, voice = false, textPicture = editor?.captureSendText())
        }
        setInput("")
        // Clear Android's Editable now as well, so the next IME event starts with an empty buffer.
        // Its TextWatcher persists the change and clears the outgoing composing state.
        editor?.text?.clear()
    }

    // The picker and the final submit must agree, even if the draft changed while it was open.
    internal fun canSchedule(target: Conversation): Boolean =
        target !is DemoConversation && correcting.value == null && replyingTo.value == null &&
            eu.siacs.conversations.worker.ScheduledReminderWorker.canSchedule(target)

    internal fun onReplyStatusChosen(code: String) {
        if (code != "clear" && getInput() == "..." && correcting.value == null) setInput("")
        replyStatusPickerVisible.value = false
        attachCardOpen.value = false
        // The floating Glass menu owns its own open state.
        replyStatusChoiceEpoch.intValue++
    }
}

/** Actions the screen delegates back to the hosting fragment. */
interface ConversationScreenListener {
    fun onBackPressed()

    /** "Help and support" in the chat's overflow menu. */
    fun onOpenHelp()

    /** The banner shown for someone who is not in the user's contacts: add them. */
    fun onAddContact()

    fun onSendTextMessage(body: String)

    suspend fun onScheduleMessage(at: Long, voice: Boolean = false): Boolean = false

    fun onAttachmentMenuActivity(open: Boolean, replyStatus: Boolean) {}
    fun onAttachImage()

    fun onTakePhoto()

    fun onAttachFile()

    /** Opens the location picker; the chosen place is staged like any attachment. */
    fun onShareLocation()

    /** Pick someone from the phone's address book and attach them as a contact card (vCard). */
    fun onSharePhoneContact()

    /** Pick an Impulse contact and send it as a link that opens a chat with them. */
    fun onShareImpulseContact()

    /** Support only: track a fix, improvement or feature for this contact (see SupportTracking). */
    fun onTrackForContact(kind: String, titleEn: String, titleRu: String, checkNow: Boolean)

    /** Support only: ask this contact's phone to look for an update and answer in this chat. */
    fun onSupportCheckUpdates()

    /** Opens the Updates screen (the "Update" button under an automatic check's answer). */
    fun onOpenUpdates()

    fun onCall(video: Boolean)

    fun onOpenDetails()

    fun onOpenMessage(message: Message)

    /** Grid tile tapped — [messages] is the whole batch, [tapped] the specific cell. */
    fun onOpenMediaGroup(messages: List<Message>, tapped: Message)

    fun onDownloadMessage(message: Message)

    fun onLoadMoreMessages()

    fun onScrolledToBottom()

    // Progressive read-marking: called with the UUID of the newest message that has actually
    // been on screen (present in the LazyColumn's visibleItemsInfo, i.e. genuinely rendered —
    // not a recycled/off-screen slot), as the user scrolls through an unread run. Marks
    // everything up to and including it as read, same as XEP-0333 "displayed" semantics.
    fun onMarkReadUpTo(uuid: String)

    fun onStartRecording()

    fun onOpenRoundVideo() {}
    fun onCloseRoundVideo(resumeVoice: Boolean) {}
    fun onSendRoundVideo(file: java.io.File) { file.delete() }
    fun onPauseRecording()
    fun onPreviewRecording() {}
    fun onSetReplyStatus(code: String, clearOnSend: Boolean) {}

    fun onCancelRecording()

    fun onSendRecording()

    fun onInputChanged(text: String)

    fun onCommitAttachments()

    fun onSearchMessages()

    fun onInviteContact()

    fun onChooseEncryption()

    fun onMuteConversation()

    fun onUnmuteConversation()

    fun onTogglePinned()

    fun onClearHistory()

    fun onBlockContact()

    fun onArchiveConversation()

    fun onSendReactions(message: Message, reactions: Set<String>)
    fun onAddReaction(message: Message)
    fun onDoubleTapReaction(message: Message)
    fun onShowReactionDetails(message: Message, emoji: String)
    fun onScrollToMessage(message: Message)
    fun onCopyLink(message: Message)
    fun onCopyUrl(message: Message)
    fun onShareMessage(message: Message)
    fun onForwardMessage(message: Message)
    fun onPrivateMessage(message: Message)
    fun onSaveFile(message: Message)
    fun onDeleteMessage(message: Message)
    fun onDeleteForEveryone(message: Message)
    fun onDeleteForMyself(message: Message)
    fun onModerateMessage(message: Message)
    fun onEditingStarted(message: Message)
    fun onEditingStopped(message: Message)
    fun onCancelTransmission(message: Message)
    fun onResendMessage(message: Message)
    fun onRetryAsP2P(message: Message)
    fun onPinMessage(message: Message)
    fun onUnpinMessage(message: Message)

    fun onDeleteSelectedMessages(messages: List<Message>)

    /** "Delete for everyone" on a whole grid tile — every message must be uniformly
     * retractable (checked by the caller); loops the same per-message retraction the
     * single-message flow uses. */
    fun onDeleteMediaGroupForEveryone(messages: List<Message>)

    /** XEP-0425 moderation of every message in a grid tile, when uniformly moderatable. */
    fun onModerateMediaGroup(messages: List<Message>)
    fun onCopySelectedMessages(messages: List<Message>)
    fun onForwardSelectedMessages(messages: List<Message>)

    /** Opens [MediaSelectionActivity] to hand-pick a subset of [messages] — the "+N" overflow
     * cell of an in-progress selection, or the "Select Photos"/"Select to delete" grid actions.
     * [forDelete] tells the caller which sheet to open with the picked result: merge into the
     * ongoing chat selection (false), or [DeleteGroupSheet] scoped to exactly that subset (true). */
    fun onOpenMediaSelector(messages: List<Message>, forDelete: Boolean)
}

object ConversationScreenHelper {
    @JvmStatic
    fun setup(
        composeView: ComposeView,
        state: ConversationScreenState,
        listener: ConversationScreenListener,
    ) {
        composeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeView.setContent {
            ImpulseExpressiveTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalReactionBlink provides state.reactionBlink
                ) {
                    ConversationScreen(state, listener)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ImpulseExpressiveTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    // Samsung's darker surfaceContainerHigh is corrected in one shared place, see
    // withSamsungSurfaceFix(): the chat list's own theme needs the very same fix (search bar).
    val colorScheme = dynamicOrStaticColorScheme(context, isDark).withSamsungSurfaceFix(isDark)
    // Material3 has no built-in "success" role. We pick a green seed and harmonize its hue
    // toward the dynamic primary (same algorithm M3 itself uses), so it still feels designed
    // together with the wallpaper-derived palette instead of clashing as a flat, static green.
    val successColors = remember(colorScheme.primary, isDark) {
        val seedGreen = 0xFF2E7D32.toInt()
        val harmonized =
            com.google.android.material.color.utilities.Blend.harmonize(
                seedGreen,
                colorScheme.primary.toArgb(),
            )
        val palette = com.google.android.material.color.utilities.TonalPalette.fromInt(harmonized)
        if (isDark) {
            SuccessColors(success = Color(palette.tone(80)), onSuccess = Color(palette.tone(20)))
        } else {
            SuccessColors(success = Color(palette.tone(40)), onSuccess = Color(palette.tone(100)))
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalSuccessColors provides successColors) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
        ) {
            // Nothing sets a content colour for text that has none of its own unless a Surface does,
            // and the default is black. A ComposeView hosted in a bottom sheet or a dialog (the update
            // sheet, for one) has no Surface at its root, so its text was black on the dark sheet in
            // dark mode. Provide the theme's own text colour once, here.
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides colorScheme.onSurface,
                content = content,
            )
        }
    }
}

/** Material3 has no standard "success" role; this is harmonized with the dynamic palette in [ImpulseExpressiveTheme]. */
private data class SuccessColors(val success: Color, val onSuccess: Color)

private val LocalSuccessColors =
    androidx.compose.runtime.staticCompositionLocalOf { SuccessColors(Color(0xFF2E7D32), Color.White) }

/** A chronological list entry: either a message bubble or a date pill. */
private sealed interface ChatItem {
    val key: String

    data class Msg(
        val message: Message,
        val firstOfGroup: Boolean,
        val lastOfGroup: Boolean,
        // The text sent with this photo, shown inside its bubble (see isCaptionFor).
        val caption: Message? = null,
    ) : ChatItem {
        override val key: String
            get() = message.getUuid() ?: message.hashCode().toString()
    }

    data class DatePill(val timestamp: Long) : ChatItem {
        override val key: String
            get() = "date-$timestamp"
    }

    data class NewMessagesPill(val count: Int) : ChatItem {
        override val key: String
            get() = "new-messages"
    }

    /** A run of 2+ consecutive same-sender photos/videos, rendered as one grid tile. */
    data class MediaGroup(
        val messages: List<Message>,
        val firstOfGroup: Boolean,
        val lastOfGroup: Boolean,
        // The text sent with these photos, shown inside the bubble below them (see isCaptionFor).
        val caption: Message? = null,
    ) : ChatItem {
        override val key: String
            get() = messages.first().getUuid() ?: messages.hashCode().toString()
    }
}

/** Stable identities for the messages represented by a row, independent of grouping/reordering. */
private fun ChatItem.messageUuids(): Set<String> = when (this) {
    is ChatItem.Msg -> buildSet {
        message.getUuid()?.let(::add)
        caption?.getUuid()?.let(::add)
    }
    is ChatItem.MediaGroup -> buildSet {
        messages.forEach { it.getUuid()?.let(::add) }
        caption?.getUuid()?.let(::add)
    }
    is ChatItem.DatePill, is ChatItem.NewMessagesPill -> emptySet()
}

/** Would render as its own photo/video thumbnail — the unit media grouping operates on, and (via
 * ConversationComposeFragment.onOpenMessage()) what decides whether a tap opens the in-app
 * MediaViewerActivity instead of handing off to an external app. PDFs get fileParams.width/height
 * populated too (needed for the page-render preview), so without the explicit mime check below
 * they'd satisfy this the same as a real photo — landing in the in-app viewer's single-page,
 * baked-in-icon preview instead of the user's own PDF app, which is wrong for a multi-page
 * document (and unreadable for anything needing real fidelity, like a QR code). Restricted to
 * genuinely visual media only; anything else with dimensions still falls through to the external
 * "isFileOrImage" branch right below the isMediaCell() check at that call site. */
internal fun isMediaCell(message: Message): Boolean {
    val mime = message.mimeType
    val isVisualMedia = mime?.startsWith("image/") == true || mime?.startsWith("video/") == true
    return isVisualMedia &&
        message.isFileOrImage &&
        !message.isDeleted &&
        message.encryption != Message.ENCRYPTION_PGP &&
        message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED &&
        message.fileParams.width > 0 &&
        message.fileParams.height > 0
}

/** Would render with a real page/frame thumbnail in its own single bubble — a strictly broader
 * set than [isMediaCell]: also true for PDFs, which get a rendered-first-page preview same as a
 * photo, just with the baked-in "open PDF" icon watermarked on top so it's still obviously not a
 * photo. Deliberately NOT used for grid-grouping eligibility or the in-app-viewer-vs-external-app
 * tap decision — those stay on isMediaCell() specifically, since a PDF grouped into a multi-photo
 * grid (whose tap handler always opens the in-app viewer, unconditionally) or opened in the
 * single-page in-app viewer would still be wrong for the same reasons isMediaCell() excludes it.
 * This only governs which composable draws the bubble's resting content. */
internal fun hasBubbleThumbnailPreview(message: Message): Boolean {
    val mime = message.mimeType
    val isPreviewableMedia =
        mime?.startsWith("image/") == true || mime?.startsWith("video/") == true || mime == "application/pdf"
    return isPreviewableMedia &&
        message.isFileOrImage &&
        !message.isDeleted &&
        message.encryption != Message.ENCRYPTION_PGP &&
        message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED &&
        message.fileParams.width > 0 &&
        message.fileParams.height > 0
}

private fun sameDay(a: Long, b: Long): Boolean {
    return UIHelper.sameDay(a, b)
}

// Compresses content horizontally (scaleX only, height untouched) instead of ellipsizing when it
// doesn't fit — measures the child unconstrained to get its natural width, then scales it down to
// the available width if needed. Below minScale it clips rather than shrinking further, so text
// never becomes illegibly small.
private fun Modifier.squeezeToFit(minScale: Float = 0.65f): Modifier =
    this.layout { measurable, constraints ->
        val natural = measurable.measure(Constraints(maxHeight = constraints.maxHeight))
        val availableWidth = constraints.maxWidth
        if (availableWidth == Constraints.Infinity || natural.width <= availableWidth) {
            layout(natural.width, natural.height) { natural.placeRelative(0, 0) }
        } else {
            val scale = (availableWidth.toFloat() / natural.width.toFloat()).coerceAtLeast(minScale)
            val placedWidth = (natural.width * scale).toInt().coerceIn(0, availableWidth)
            layout(placedWidth, natural.height) {
                natural.placeWithLayer(0, 0) {
                    scaleX = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    clip = true
                }
            }
        }
    }

private fun sameSender(a: Message, b: Message): Boolean {
    val aReceived = a.status == Message.STATUS_RECEIVED
    val bReceived = b.status == Message.STATUS_RECEIVED
    if (aReceived != bReceived) return false
    if (!aReceived) return true
    val ac = a.counterpart
    val bc = b.counterpart
    return ac != null && bc != null && ac == bc
}

private const val GROUP_WINDOW_MILLIS = 5 * 60 * 1000L

/**
 * Is [c] the caption of the photos just before it: text from the same sender that is waiting for
 * them (paused), that replies to one of them, or that was not sent because they were not. It is
 * then drawn inside the photos' bubble instead of as a bubble of its own.
 */
internal fun isCaptionFor(photos: List<Message>, c: Message?): Boolean {
    if (c == null || photos.isEmpty()) return false
    if (c.type != Message.TYPE_TEXT && c.type != Message.TYPE_PRIVATE) return false
    if (c.isFileOrImage || c.isDeleted || c.body.isNullOrBlank()) return false
    if (!sameSender(photos.last(), c)) return false
    if (c.status == Message.STATUS_PAUSED) return true
    if (c.status == Message.STATUS_SEND_FAILED &&
        (c.errorMessage == Message.ERROR_CAPTION_PHOTOS || c.errorMessage == Message.ERROR_CAPTION_PHOTO)
    ) {
        return true
    }
    val reply = c.repliedTo ?: return false
    return photos.any { p -> reply == p.getUuid() || reply == p.serverMsgId || reply == p.remoteMsgId }
}

/** The error text to show: the caption failures are stored as markers, shown in the app's language. */
@Composable
internal fun displayError(error: String): String =
    when (error) {
        Message.ERROR_CAPTION_PHOTOS -> stringResource(R.string.caption_photos_failed)
        Message.ERROR_CAPTION_PHOTO -> stringResource(R.string.caption_photo_failed)
        else -> error
    }

private fun groupable(a: Message, b: Message): Boolean {
    if (a.type == Message.TYPE_STATUS || b.type == Message.TYPE_STATUS) return false
    if (a.type == Message.TYPE_RTP_SESSION || b.type == Message.TYPE_RTP_SESSION) return false
    return sameSender(a, b) &&
        Math.abs(a.timeSent - b.timeSent) < GROUP_WINDOW_MILLIS &&
        sameDay(a.timeSent, b.timeSent)
}

/**
 * Builds the display list, newest first (for the reversed LazyColumn). [newMessagesBoundaryUuid]
 * and [newMessagesCount] are frozen at conversation-open time by the caller (not recomputed live
 * as messages get progressively marked read) — the pill marks "where you left off when you
 * opened this", not a running unread count that would shrink/flicker as you scroll.
 */
private fun buildChatItems(
    messages: List<Message>,
    newMessagesBoundaryUuid: String? = null,
    newMessagesCount: Int = 0,
): List<ChatItem> {
    val chronological = ArrayList<ChatItem>(messages.size + 8)
    var pillInserted = newMessagesBoundaryUuid == null
    var i = 0
    while (i < messages.size) {
        val message = messages[i]
        val previous = messages.getOrNull(i - 1)
        if (AppearanceState.showDatePills &&
            (previous == null || !sameDay(previous.timeSent, message.timeSent))) {
            chronological.add(ChatItem.DatePill(message.timeSent))
        }
        if (!pillInserted && message.getUuid() == newMessagesBoundaryUuid) {
            chronological.add(ChatItem.NewMessagesPill(newMessagesCount))
            pillInserted = true
        }
        // Collect a run of consecutive, groupable, media-only messages so they can render as one
        // grid tile — but never merge across the new-messages boundary, so the pill always lands
        // between two items rather than mid-group.
        if (isMediaCell(message) && !message.isRoundVideo()) {
            val run = ArrayList<Message>()
            run.add(message)
            var j = i + 1
            while (j < messages.size) {
                val candidate = messages[j]
                if (candidate.getUuid() == newMessagesBoundaryUuid) break
                if (isMediaCell(candidate) && !candidate.isRoundVideo() && groupable(run.last(), candidate)) {
                    run.add(candidate)
                    j++
                } else {
                    break
                }
            }
            // The text sent with the photos sits right after them and belongs to their bubble.
            val captionCandidate = messages.getOrNull(j)
            val caption =
                if (captionCandidate != null && captionCandidate.getUuid() != newMessagesBoundaryUuid &&
                    isCaptionFor(run, captionCandidate)) captionCandidate else null
            if (caption != null) j++
            if (run.size >= 2) {
                val next = messages.getOrNull(j)
                val firstOfGroup = previous == null || !groupable(previous, message)
                val lastOfGroup =
                    next == null || !groupable(run.last(), next) || !sameDay(run.last().timeSent, next.timeSent)
                chronological.add(ChatItem.MediaGroup(run, firstOfGroup, lastOfGroup, caption))
                i = j
                continue
            }
            if (caption != null) {
                val next = messages.getOrNull(j)
                val firstOfGroup = previous == null || !groupable(previous, message)
                val lastOfGroup =
                    next == null || !groupable(caption, next) || !sameDay(caption.timeSent, next.timeSent)
                chronological.add(ChatItem.Msg(message, firstOfGroup, lastOfGroup, caption))
                i = j
                continue
            }
        }
        val next = messages.getOrNull(i + 1)
        val firstOfGroup = previous == null || !groupable(previous, message)
        val lastOfGroup =
            next == null || !groupable(message, next) || !sameDay(message.timeSent, next.timeSent)
        chronological.add(ChatItem.Msg(message, firstOfGroup, lastOfGroup))
        i++
    }
    return chronological.asReversed()
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ConversationScreen(state: ConversationScreenState, listener: ConversationScreenListener) {
    val conversation = state.conversation.value
    val context = LocalContext.current
    var menuTarget by remember { mutableStateOf<Message?>(null) }
    // Set alongside menuTarget when the long-press originated on a grid tile — lets the context
    // sheet's Delete action operate on the whole batch instead of silently acting on just the
    // first message it happens to represent.
    var menuTargetGroup by remember { mutableStateOf<List<Message>?>(null) }
    // True only when the long-press specifically landed on the "+N" overflow cell (or any other
    // cell that isn't a distinguishable single photo) -- every other grid-cell long-press names an
    // actual, individually visible photo, so Delete should act on just that one photo there, the
    // same as a standalone (non-grouped) message. Only the ambiguous overflow cell falls back to
    // "the whole batch," and says so explicitly ("Delete all files") rather than silently acting
    // on N photos when the user long-pressed what looked like a single tile.
    var menuTargetIsOverflowCell by remember { mutableStateOf(false) }
    // Bottom sheet offering "All Photos" vs "Select Photos" when "Select" is tapped on a grid
    // tile's context sheet — set to the tapped tile's whole batch, null when not showing.
    var selectPopupGroup by remember { mutableStateOf<List<Message>?>(null) }
    // Same idea for "Delete" on a grid tile, when the long-press named a specific, individually
    // visible photo (never for the ambiguous "+N" overflow cell, which already goes straight to
    // "Delete all files" with no need to ask) — offers "This photo" vs "Delete all files" instead
    // of silently assuming either one.
    var deleteChoiceTarget by remember { mutableStateOf<Message?>(null) }
    var deleteChoiceGroup by remember { mutableStateOf<List<Message>?>(null) }
    // First-time edit/delete explainer — set by MessageContextSheet's onNeedsOnboarding, run
    // once MessageActionOnboardingSheet is dismissed (Got it), never again for that action.
    var pendingOnboarding by remember { mutableStateOf<OnboardingKind?>(null) }
    var onboardingContinuation by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Multi-select is pure screen-local UI state — nothing here has a business-logic effect
    // until one of the batch actions in the top bar actually fires, so (like menuTarget above)
    // it lives as local Compose state rather than in ConversationScreenState.
    val selectedUuids = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val deleteAnimScope = androidx.compose.runtime.rememberCoroutineScope()
    // Plays the delete slide-out+collapse animation before actually performing [action] --
    // marking uuids as pending removal makes every matching MessageRow animate itself out
    // (AnimatedVisibility, direction per its own outgoing/incoming alignment) while the message
    // is still genuinely present in state.messages, so the real retraction/local-delete call
    // (and the data actually disappearing) only happens once that's finished playing, not before.
    fun animatedDelete(uuids: Collection<String>, action: () -> Unit) {
        if (uuids.isEmpty()) {
            action()
            return
        }
        state.pendingRemovalUuids.addAll(uuids)
        deleteAnimScope.launch {
            delay(280)
            action()
            state.pendingRemovalUuids.removeAll(uuids)
        }
    }
    // Back press while a selection is active should clear the selection first, not leave the
    // conversation — same "back backs out of the mode before backing out of the screen" pattern
    // as e.g. exiting search.
    BackHandler(enabled = selectedUuids.isNotEmpty()) { selectedUuids.clear() }

    // Liquid glass experiment (feature flag): the chat has a separate glass top bar
    // (LiquidTopBar) and message bar (LiquidInputBar) instead of the Material ones. The chat
    // background and the list are each recorded as a backdrop for the glass to show through.
    // With the flag off none of this is used and the layout is exactly the Material one.
    val glass = rememberLiquidGlassEnabled()
    // Developer flag: the bars' bubbles as one body of fluid glass.
    val mergingGlass = eu.siacs.conversations.ui.glass.rememberMergingGlass()
    val backgroundBackdrop = rememberLayerBackdrop()
    val listBackdrop = rememberLayerBackdrop()
    val combinedGlassBackdrop = rememberCombinedBackdrop(backgroundBackdrop, listBackdrop)
    val glassBackdrop = if (eu.siacs.conversations.ui.glass.GlassTuning.messageBackdrop) combinedGlassBackdrop else backgroundBackdrop
    val replyStatusUnderlay = rememberLayerBackdrop()
    val replyStatusGlass = rememberGlassStack(rememberCombinedBackdrop(glassBackdrop, replyStatusUnderlay), adaptive = true, includeLayers = false)
    // The glass pieces of the chat look through the background, the messages and each other.
    // Each glass piece adapts its glass and text to what is behind it.
    val glassStack = rememberGlassStack(glassBackdrop, adaptive = true, includeLayers = false)
    val topMenu = rememberLiquidMenuState()
    // With merging glass on, the top bar and the banners under it are one body of glass (one host).
    val barDensity = LocalDensity.current.density
    val barHost = remember(mergingGlass, glass) {
        if (mergingGlass && glass) {
            eu.siacs.conversations.ui.glass.FluidGlassHost(barDensity, LiquidGlassStyle.Bar, reachDp = 5f, softnessDp = 10f, responseSeconds = 0.3f)
        } else null
    }
    val barStack = remember(glassStack, barHost) { barHost?.let { glassStack.withFluid(it) } ?: glassStack }

    // What the top bar's selection actions do; both top bars use these.
    val selectionCopyEnabled = state.messages.value.any {
        it.getUuid() in selectedUuids && !it.isFileOrImage && !it.body.isNullOrBlank()
    }
    val forwardSelected: () -> Unit = {
        val selected = state.messages.value.filter { it.getUuid() in selectedUuids }
        selectedUuids.clear()
        if (selected.isNotEmpty()) listener.onForwardSelectedMessages(selected)
    }
    val copySelected: () -> Unit = {
        val selected = state.messages.value.filter { it.getUuid() in selectedUuids }
        selectedUuids.clear()
        if (selected.isNotEmpty()) listener.onCopySelectedMessages(selected)
    }
    // Same DeleteGroupSheet a grid-tile's whole-batch delete uses -- Everyone/Myself/
    // Moderate, gated per-message by isRetractable()/isModeratable() same as there.
    // A mixed selection (some retractable, some not) only lights up "myself", exactly
    // like an ineligible grid tile already does.
    val deleteSelected: () -> Unit = {
        state.deleteGroupTarget.value =
            state.messages.value.filter { it.getUuid() in selectedUuids }
    }
    val navigationTicket = ChatNavigationMotion.ticket?.takeIf {
        it.conversationUuid == conversation?.getUuid()
    }
    val navigationSource = if (navigationTicket != null) ChatNavigationMotion.sourceBounds else null
    val navigationStatus = if (navigationTicket != null) ChatNavigationMotion.sourceStatusBounds else null
    val sourceRootOrigin = ChatNavigationMotion.sourceRootOrigin
    val revealProgress = when (navigationTicket?.direction) {
        ChatNavigationMotion.Direction.OPENING -> ChatNavigationMotion.openingProgress
        ChatNavigationMotion.Direction.RETURNING -> 1f - ChatNavigationMotion.returnProgress
        null -> 1f
    }
    val profileReturn = ProfileReturnMotion.ticket?.takeIf { it.chat == conversation?.getUuid() }
    val navigationAlpha = ChatNavigationMotion.destinationIdentityAlpha()
    val identityAlpha = if (profileReturn?.hideIdentity == true) 0f else navigationAlpha
    val statusAlpha = if (profileReturn?.hideStatus == true) 0f else navigationAlpha
    var screenRootSize by remember(navigationTicket) { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var screenRootOrigin by remember(navigationTicket) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    Box(Modifier.fillMaxSize().onSizeChanged { screenRootSize = it }.onGloballyPositioned {
        screenRootOrigin = it.boundsInWindow().topLeft
    }) {
    androidx.compose.animation.SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
    val recorderBlur by androidx.compose.animation.core.animateDpAsState(
        if (state.roundVideoOpen.value) 16.dp else 0.dp, label = "roundVideoBlur",
    )
    Scaffold(
        modifier = Modifier.fillMaxSize()
            .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && recorderBlur > 0.dp)
                Modifier.blur(recorderBlur, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier)
            // During predictive return, let the chat content fade away as the row contracts.
            // The avatar/name/status bridge is drawn separately above this layer and remains
            // visible all the way into the destination row.
            .graphicsLayer {
                alpha = if (navigationTicket?.direction == ChatNavigationMotion.Direction.RETURNING) {
                    (1f - ChatNavigationMotion.returnProgress).coerceIn(0f, 1f)
                } else {
                    1f
                }
            }
            .drawWithContent {
            if (navigationTicket == null || navigationSource == null) {
                drawContent()
            } else {
                val left = navigationSource.left - screenRootOrigin.x
                val top = navigationSource.top - screenRootOrigin.y
                val right = navigationSource.right - screenRootOrigin.x
                val bottom = navigationSource.bottom - screenRootOrigin.y
                val p = revealProgress
                val reveal = androidx.compose.ui.geometry.Rect(
                    left = left + (0f - left) * p,
                    top = top + (0f - top) * p,
                    right = right + (size.width - right) * p,
                    bottom = bottom + (size.height - bottom) * p,
                )
                val radius = 16.dp.toPx() * (1f - p)
                val path = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            reveal,
                            androidx.compose.ui.geometry.CornerRadius(radius, radius),
                        )
                    )
                }
                clipPath(path) { this@drawWithContent.drawContent() }
            }
        },
        topBar = {
            if (!glass) {
                ConversationTopBar(
                    conversation = conversation,
                    revision = state.revision.intValue,
                    listener = listener,
                    selectedCount = selectedUuids.size,
                    copyEnabled = selectionCopyEnabled,
                    onExitSelection = { selectedUuids.clear() },
                    onForwardSelected = forwardSelected,
                    onCopySelected = copySelected,
                    onDeleteSelected = deleteSelected,
                    identityAlpha = identityAlpha,
                    statusAlpha = statusAlpha,
                    onAvatarBounds = ChatNavigationMotion::updateTargetAvatar,
                    onNameBounds = ChatNavigationMotion::updateTargetName,
                    onStatusBounds = ChatNavigationMotion::updateTargetStatus,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        // The activity is not edge-to-edge: the system already insets the window for status/nav
        // bars before Compose sees it. Letting Scaffold re-apply those insets doubles them,
        // producing a gray gap above the top bar (especially visible when the keyboard opens).
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    ) { padding ->
        val pinned = state.pinnedMessages.value
        val bannerVisible = state.pinnedBannerVisible.value
        val overlayVisible = state.showPinnedMessagesOverlay.value && pinned.isNotEmpty()
        val pinnedBack = rememberOverlayBackProgress(overlayVisible) { state.showPinnedMessagesOverlay.value = false }
        // Scrim fades in/out independently of the container-transform below, same split the
        // update screen's own channel-picker overlay uses.
        val scrimAlpha by animateFloatAsState(
            targetValue = if (overlayVisible) 0.32f else 0f,
            animationSpec = spring(stiffness = 1600f, dampingRatio = 1.0f),
            label = "pinned_overlay_scrim",
        )
        var glassBarHeightPx by remember { mutableIntStateOf(0) }
        var glassTopHeightPx by remember { mutableIntStateOf(0) }
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        if (glass) {
            // Capture the Scaffold surface as well as the chosen background. Without it, a plain
            // chat leaves transparent holes in the lens input and the live list shows through.
            Box(Modifier.matchParentSize().layerBackdrop(backgroundBackdrop).background(MaterialTheme.colorScheme.surface)) {
                ChatBackgroundLayer(Modifier.matchParentSize())
            }
        } else {
            ChatBackgroundLayer(Modifier.matchParentSize())
        }
        // The banners above the messages are the same in both layouts; only how everything is
        // arranged differs (below). A ColumnScope lambda, so they animate as column children.
        val banners: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // Someone who is not in the user's contacts has written: say so, and offer the two
            // sensible answers. (The old chat screen had a "received message from stranger" bar
            // with Block; this one showed nothing, so a stranger looked like any contact.)
            val strangerRevision = state.revision.intValue
            val isStranger =
                remember(conversation, strangerRevision) {
                    conversation != null &&
                        try {
                            conversation.isWithStranger() &&
                                conversation.countMessages() != 0 &&
                                !conversation.isBlocked()
                        } catch (_: Exception) {
                            false
                        }
                }
            AnimatedVisibility(visible = isStranger) {
                val strangerContent: @Composable () -> Unit = {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.stranger_banner_text),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            androidx.compose.material3.TextButton(onClick = { listener.onBlockContact() }) {
                                Text(stringResource(R.string.block))
                            }
                            androidx.compose.material3.TextButton(onClick = { listener.onAddContact() }) {
                                Text(stringResource(R.string.stranger_banner_add))
                            }
                        }
                    }
                }
                if (glass) {
                    // Glass like the pinned message and the birthday card: the same card colour as a tint on glass.
                    LiquidGlassPanel(
                        glass = barStack,
                        tint = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides
                                MaterialTheme.colorScheme.onSurface,
                        ) { strangerContent() }
                    }
                } else {
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) { strangerContent() }
                }
            }
            // The person you are writing to has their birthday today (they chose to share it with
            // their contacts, see BirthdayManager).
            val birthdayContext = LocalContext.current
            val birthdayToday = remember(conversation, state.revision.intValue) {
                if (conversation == null ||
                    conversation.getMode() != eu.siacs.conversations.entities.Conversational.MODE_SINGLE) {
                    null
                } else {
                    try {
                        val accountUuid = conversation.getAccount().getUuid()
                        if (accountUuid == null) null
                        else eu.siacs.conversations.utils.BirthdayStore(birthdayContext)
                            .get(accountUuid, conversation.getAddress().asBareJid().toString())
                            ?.takeIf { it.isOn(java.time.LocalDate.now()) }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            AnimatedVisibility(visible = birthdayToday != null) {
                val age = birthdayToday?.ageOn(java.time.LocalDate.now())
                val name = conversation?.getName()?.toString() ?: ""
                val birthdayRow: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎂", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (age != null) stringResource(R.string.birthday_banner_turns, name, age)
                            else stringResource(R.string.birthday_banner_today, name),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (glass) {
                    // The same card colour, but as a tint on glass instead of an opaque slab.
                    LiquidGlassPanel(
                        glass = barStack,
                        tint = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides
                                MaterialTheme.colorScheme.onSurface,
                        ) { birthdayRow() }
                    }
                } else {
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) { birthdayRow() }
                }
            }
            // Hidden (not just covered) while the card is expanded -- it's the container-
            // transform's actual source, matching UpdatesScreen's channel row/picker pattern.
            AnimatedVisibility(
                visible = bannerVisible && pinned.isNotEmpty() && !overlayVisible,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
            ) {
                val bannerShared = Modifier.sharedBounds(
                        rememberSharedContentState("pinned_card"),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                        exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                        boundsTransform = androidx.compose.animation.BoundsTransform { _, _ ->
                            spring(stiffness = 380f, dampingRatio = 0.8f)
                        },
                        resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.RemeasureToBounds,
                    )
                if (glass) {
                    LiquidPinnedBanner(
                        pinnedMessages = pinned,
                        glass = barStack,
                        onDismiss = { state.pinnedBannerVisible.value = false },
                        onUnpin = { listener.onUnpinMessage(it) },
                        onScrollTo = { listener.onScrollToMessage(it) },
                        onOpenAll = { state.showPinnedMessagesOverlay.value = true },
                        modifier = bannerShared,
                    )
                } else {
                    PinnedBanner(
                        pinnedMessages = pinned,
                        onDismiss = { state.pinnedBannerVisible.value = false },
                        onUnpin = { listener.onUnpinMessage(it) },
                        onScrollTo = { listener.onScrollToMessage(it) },
                        onLongPress = { state.showPinnedMessagesOverlay.value = true },
                        modifier = bannerShared,
                    )
                }
            }
        }
        // The message list, the same in both layouts: it is told how much room to leave at the top and
        // the bottom (nothing in the Material layout, where the bars sit above and below it, and the
        // height of the glass bars in the glass one, where it runs under them).
        val messageList: @Composable (Modifier, Dp, Dp) -> Unit = { listModifier, topInset, bottomInset ->
            MessageList(
                state = state,
                listener = listener,
                onLongPress = {
                    menuTarget = it
                    menuTargetGroup = null
                    menuTargetIsOverflowCell = false
                },
                onLongPressGroupCell = { tapped, messages, isOverflowCell ->
                    menuTarget = tapped
                    menuTargetGroup = messages
                    menuTargetIsOverflowCell = isOverflowCell
                },
                onOpenSelector = { messages -> listener.onOpenMediaSelector(messages, false) },
                selectedUuids = selectedUuids,
                onToggleSelected = { uuid ->
                    if (!selectedUuids.remove(uuid)) selectedUuids.add(uuid)
                },
                modifier = listModifier,
                bottomInset = bottomInset,
                topInset = topInset,
            )
        }
        if (glass) {
            // Liquid glass: the messages fill the whole area and run under the glass bars, which
            // float above them (drawn after the list, so a bubble dragged downward stays on top of
            // the messages instead of being cut off by a bar it stands on). Each bar is only its
            // bubbles: no bar-shaped surface behind them.
            val density = LocalDensity.current
            val keyboardVisible = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density) > 0
            messageList(
                // The meter flips the glass to its cheap look while the list flies past.
                Modifier.fillMaxSize().then(if (eu.siacs.conversations.ui.glass.GlassTuning.messageBackdrop) Modifier.layerBackdrop(listBackdrop) else Modifier).then(rememberGlassScrollMeter()),
                with(density) { glassTopHeightPx.toDp() },
                // Keep a stable resting gap above the floating composer. This is intentionally
                // separate from the gesture inset: the latter can change under a held chat and
                // must never make the reversed message list reanchor.
                with(density) { glassBarHeightPx.toDp() } + if (keyboardVisible) 0.dp else 16.dp,
            )
            // The messages run up under the status bar, blurred there.
            eu.siacs.conversations.ui.glass.GlassStatusBarBlur(glassBackdrop, Modifier.align(Alignment.TopCenter))
            eu.siacs.conversations.ui.glass.GlassNavigationBarBlur(glassBackdrop, Modifier.align(Alignment.BottomCenter))
            val topModifier = Modifier.align(Alignment.TopCenter).onSizeChanged { glassTopHeightPx = it.height }
                .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars)
            val topContent: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
                LiquidTopBar(
                    conversation = conversation,
                    revision = state.revision.intValue,
                    listener = listener,
                    backdrop = barStack,
                    menu = topMenu,
                    selectedCount = selectedUuids.size,
                    copyEnabled = selectionCopyEnabled,
                    onExitSelection = { selectedUuids.clear() },
                    onForwardSelected = forwardSelected,
                    onCopySelected = copySelected,
                    onDeleteSelected = deleteSelected,
                    identityAlpha = identityAlpha,
                    statusAlpha = statusAlpha,
                    onAvatarBounds = ChatNavigationMotion::updateTargetAvatar,
                    onNameBounds = ChatNavigationMotion::updateTargetName,
                    onStatusBounds = ChatNavigationMotion::updateTargetStatus,
                )
                banners()
            }
            if (barHost != null) {
                // The bar and the banners under it: one host, so one body of glass.
                eu.siacs.conversations.ui.glass.FluidGlassHost(glassStack.base, barHost, topModifier) {
                    Column { topContent() }
                }
            } else {
                Column(topModifier) { topContent() }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalRoundVideoTransition provides this@SharedTransitionLayout) {
                LiquidInputBar(
                    state = state,
                    listener = listener,
                    backdrop = glassStack,
                    onBarHeight = { glassBarHeightPx = it },
                    merging = mergingGlass,
                    modifier = Modifier.layerBackdrop(replyStatusUnderlay),
                )
            }
            // The three dots grow into this menu; drawn over the whole screen area.
            LiquidChatMenuOverlay(topMenu, glassStack, conversation, state.revision.intValue, listener, fluid = barHost)
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                banners()
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    messageList(Modifier.fillMaxSize(), 0.dp, 0.dp)
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalRoundVideoTransition provides this@SharedTransitionLayout) {
                    InputBar(state = state, listener = listener)
                }
            }
        }
        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .predictiveScrim(pinnedBack)
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    ) { state.showPinnedMessagesOverlay.value = false },
            )
        }
        AnimatedVisibility(
            visible = overlayVisible,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
        ) {
            PinnedMessagesOverlay(
                pinnedMessages = pinned,
                onDismiss = { state.showPinnedMessagesOverlay.value = false },
                onUnpin = { listener.onUnpinMessage(it) },
                onScrollTo = {
                    listener.onScrollToMessage(it)
                    state.showPinnedMessagesOverlay.value = false
                },
                modifier = Modifier.predictiveOverlayMotion(pinnedBack, androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)).sharedBounds(
                    rememberSharedContentState("pinned_card"),
                    animatedVisibilityScope = this@AnimatedVisibility,
                    enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                    exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                    boundsTransform = androidx.compose.animation.BoundsTransform { _, _ ->
                        spring(stiffness = 380f, dampingRatio = 0.8f)
                    },
                    resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.RemeasureToBounds,
                ),
            )
        }
        // The Material layout's attach card, grown out of the paperclip.
        if (!glass) {
            val menuOpen = state.attachCardOpen.value
            val replyOpen = state.replyStatusPickerVisible.value
            LaunchedEffect(conversation, menuOpen, replyOpen) {
                listener.onAttachmentMenuActivity(menuOpen || replyOpen, replyOpen)
            }
        }
        val attachmentVisible = state.attachCardOpen.value || state.attachProgress.value > 0.002f
        val coverKeyboard = state.attachOverKeyboard.value
        val expressiveBlur = !glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        if (attachmentVisible && (coverKeyboard || expressiveBlur) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            KeyboardAttachmentWindow(
                onBack = {
                    if (state.replyStatusPickerVisible.value) state.replyStatusPickerVisible.value = false
                    else state.attachCardOpen.value = false
                },
                onBackProgress = { progress ->
                    if (state.attachCardOpen.value && !state.replyStatusPickerVisible.value) {
                        if (progress == null) {
                            state.attachProgress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f))
                        } else {
                            state.attachProgress.snapTo(attachmentBackFraction(progress))
                        }
                    }
                },
                blurBehind = expressiveBlur,
                blurProgress = { state.attachProgress.value },
            ) { inPanel -> AttachCardOverlay(state, listener, inPanel && coverKeyboard) }
        } else {
            AttachCardOverlay(state, listener)
        }
        ReplyStatusOverlay(state, listener, if (glass) replyStatusGlass else null)
        SendLaunchOverlay(state.sendLaunches, if (glass) glassStack else null)
        // Support only: the "Track for this person" card, from the attach menu's option.
        TrackItemOverlay(
            visible = state.trackCardVisible.value,
            contactName = conversation?.getName()?.toString().orEmpty(),
            onDismiss = { state.trackCardVisible.value = false },
            onSend = { kind, en, ru, check ->
                state.trackCardVisible.value = false
                listener.onTrackForContact(kind, en, ru, check)
            },
        )
        val reactionHelp = state.reactionHelpVisible.value
        LaunchedEffect(conversation?.getUuid()) {
            state.reactionHelpVisible.value = false
            state.reactionHelpAction.value = null
        }
        val closeReactionHelp = { state.reactionHelpVisible.value = false }
        val reactionHelpBack = rememberOverlayBackProgress(reactionHelp, onDismiss = closeReactionHelp)
        val reactionScrim by animateFloatAsState(
            if (reactionHelp) 0.32f else 0f,
            label = "reaction_help_scrim",
        )
        if (reactionScrim > 0f) {
            Box(Modifier.fillMaxSize().predictiveScrim(reactionHelpBack)
                .background(Color.Black.copy(alpha = reactionScrim))
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    onClick = closeReactionHelp,
                ))
        }
        AnimatedVisibility(visible = reactionHelp, enter = EnterTransition.None, exit = ExitTransition.None) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ChatNoticeCard(
                    onGotIt = closeReactionHelp,
                    title = R.string.reaction_jump_help_title,
                    body = R.string.reaction_jump_help_body,
                    icon = R.drawable.ic_favorite_24dp,
                    primary = true,
                    actions = {
                        ReactionHelpButtons(
                            onClose = closeReactionHelp,
                            onAction = { action ->
                                state.reactionHelpAction.value = action
                                closeReactionHelp()
                            },
                        )
                    },
                    modifier = Modifier.predictiveOverlayMotion(reactionHelpBack).sharedBounds(
                        rememberSharedContentState("reaction_jump_help"),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        boundsTransform = androidx.compose.animation.BoundsTransform { _, _ ->
                            spring(stiffness = 380f, dampingRatio = 0.8f)
                        },
                    ),
                )
            }
        }
        // "A message was sent again automatically": expands out of the scroll button.
        val resentVisible = state.resentCardVisible.value
        val resentScrim by animateFloatAsState(
            targetValue = if (resentVisible) 0.32f else 0f,
            animationSpec = spring(stiffness = 1600f, dampingRatio = 1.0f),
            label = "resent_scrim",
        )
        val resentBack = rememberOverlayBackProgress(resentVisible) { state.resentCardVisible.value = false }
        if (resentScrim > 0f) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .predictiveScrim(resentBack)
                    .background(Color.Black.copy(alpha = resentScrim))
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    ) { state.resentCardVisible.value = false },
            )
        }
        AnimatedVisibility(
            visible = resentVisible,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ChatNoticeCard(
                    onGotIt = {
                        // Acknowledge, close, then take the user to the message and highlight it.
                        val resent = state.messages.value.lastOrNull {
                            it.autoResent && !it.autoResentAcknowledged
                        }
                        state.messages.value.forEach { if (it.autoResent) it.autoResentAcknowledged = true }
                        state.resentCardVisible.value = false
                        resent?.getUuid()?.let { state.requestScrollToUuid.value = it }
                    },
                    modifier = Modifier.predictiveOverlayMotion(resentBack, androidx.compose.ui.graphics.TransformOrigin(1f, 1f)).sharedBounds(
                        rememberSharedContentState("resent_card"),
                        animatedVisibilityScope = this@AnimatedVisibility,
                        enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                        exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                        boundsTransform = androidx.compose.animation.BoundsTransform { _, _ ->
                            spring(stiffness = 380f, dampingRatio = 0.8f)
                        },
                        resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.RemeasureToBounds,
                    ),
                )
            }
        }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalRoundVideoTransition provides this@SharedTransitionLayout) {
        RoundVideoOverlay(state, listener)
    }
    }
    if (navigationTicket != null && navigationSource != null && screenRootSize.width > 0) {
        ChatNavigationOverlay(
            ticket = navigationTicket,
            conversation = conversation!!,
            source = navigationSource,
            sourceAvatar = ChatNavigationMotion.sourceAvatarBounds,
            sourceName = ChatNavigationMotion.sourceNameBounds,
            sourceStatus = navigationStatus,
            sourceShape = ChatNavigationMotion.sourceShape ?: RoundedCornerShape(16.dp),
            rootOrigin = screenRootOrigin,
            rootSize = screenRootSize,
            drawCard = false,
            progressOverride = revealProgress,
            revision = state.revision.intValue,
        )
    }
    }
    // A picker-screen result to merge into the ongoing chat selection — set by the hosting
    // Fragment (which can't reach this Compose-local selectedUuids list directly, since
    // MediaSelectionActivity's result only ever reaches it, not this composable) via
    // ConversationScreenState, the one channel that crosses that boundary.
    LaunchedEffect(state.pendingSelectionMerge.value) {
        val toMerge = state.pendingSelectionMerge.value
        if (toMerge != null) {
            toMerge.forEach { uuid -> if (uuid !in selectedUuids) selectedUuids.add(uuid) }
            state.pendingSelectionMerge.value = null
        }
    }
    val target = menuTarget
    if (StatusLegendSheetState.visible.value) {
        StatusLegendSheet(onDismiss = { StatusLegendSheetState.visible.value = false })
    }
    if (target != null) {
        MessageContextSheet(
            message = target,
            groupMessages = menuTargetGroup,
            groupLongPressOnOverflow = menuTargetIsOverflowCell,
            state = state,
            listener = listener,
            onSelect = { it.getUuid()?.let { uuid -> selectedUuids.add(uuid) } },
            onSelectGroup = { selectPopupGroup = it },
            onSelectToDelete = { listener.onOpenMediaSelector(it, true) },
            onDeleteGroup = { state.deleteGroupTarget.value = it },
            onDeleteChoice = { msg, group ->
                deleteChoiceTarget = msg
                deleteChoiceGroup = group
            },
            onNeedsOnboarding = { kind, action ->
                pendingOnboarding = kind
                onboardingContinuation = action
            },
            onSaveFile = { listener.onSaveFile(it) },
            onDismiss = {
                menuTarget = null
                menuTargetGroup = null
                menuTargetIsOverflowCell = false
            },
        )
    }
    val onboardingKind = pendingOnboarding
    if (onboardingKind != null) {
        MessageActionOnboardingSheet(
            kind = onboardingKind,
            onDismiss = {
                val prefs = eu.siacs.conversations.utils.OnboardingPreferences(context)
                when (onboardingKind) {
                    OnboardingKind.EDIT -> prefs.hasSeenEditOnboarding = true
                    OnboardingKind.DELETE -> prefs.hasSeenDeleteOnboarding = true
                }
                pendingOnboarding = null
                val action = onboardingContinuation
                onboardingContinuation = null
                action?.invoke()
            },
        )
    }
    val popupGroup = selectPopupGroup
    if (popupGroup != null) {
        SelectModePopupSheet(
            onAllPhotos = {
                selectPopupGroup = null
                popupGroup.forEach { it.getUuid()?.let { uuid -> if (uuid !in selectedUuids) selectedUuids.add(uuid) } }
            },
            onSelectPhotos = {
                selectPopupGroup = null
                listener.onOpenMediaSelector(popupGroup, false)
            },
            onDismiss = { selectPopupGroup = null },
        )
    }
    val deleteChoiceMsg = deleteChoiceTarget
    val deleteChoiceGrp = deleteChoiceGroup
    if (deleteChoiceMsg != null && deleteChoiceGrp != null) {
        DeleteChoicePopupSheet(
            onThisPhoto = {
                deleteChoiceTarget = null
                deleteChoiceGroup = null
                state.deleteTarget.value = deleteChoiceMsg
            },
            onAllFiles = {
                deleteChoiceTarget = null
                deleteChoiceGroup = null
                state.deleteGroupTarget.value = deleteChoiceGrp
            },
            onDismiss = {
                deleteChoiceTarget = null
                deleteChoiceGroup = null
            },
        )
    }
    val groupToDelete = state.deleteGroupTarget.value
    if (groupToDelete != null) {
        // Doubles as the multi-select batch-delete sheet (onDeleteSelected above feeds the
        // selection into this same state) -- selectedUuids.clear() here is a no-op for the
        // grid-tile case (nothing was ever selected) and exits selection mode for the batch case,
        // same as onForwardSelected/onCopySelected already do once their action fires.
        val groupUuids = groupToDelete.mapNotNull { it.getUuid() }
        DeleteGroupSheet(
            messages = groupToDelete,
            onDeleteForEveryone = {
                state.deleteGroupTarget.value = null
                selectedUuids.clear()
                animatedDelete(groupUuids) { listener.onDeleteMediaGroupForEveryone(groupToDelete) }
            },
            onDeleteForMyself = {
                state.deleteGroupTarget.value = null
                selectedUuids.clear()
                animatedDelete(groupUuids) { listener.onDeleteSelectedMessages(groupToDelete) }
            },
            onModerate = {
                state.deleteGroupTarget.value = null
                selectedUuids.clear()
                animatedDelete(groupUuids) { listener.onModerateMediaGroup(groupToDelete) }
            },
            onDismiss = { state.deleteGroupTarget.value = null },
        )
    }
    val deleteTarget = state.deleteTarget.value
    if (deleteTarget != null) {
        val deleteTargetUuid = listOfNotNull(deleteTarget.getUuid())
        DeleteMessageSheet(
            message = deleteTarget,
            onDeleteForEveryone = {
                state.deleteTarget.value = null
                animatedDelete(deleteTargetUuid) { listener.onDeleteForEveryone(deleteTarget) }
            },
            onDeleteForMyself = {
                state.deleteTarget.value = null
                animatedDelete(deleteTargetUuid) { listener.onDeleteForMyself(deleteTarget) }
            },
            onModerate = {
                state.deleteTarget.value = null
                if (isModerationDisclaimerAcked()) {
                    animatedDelete(deleteTargetUuid) { listener.onModerateMessage(deleteTarget) }
                } else {
                    state.moderateTarget.value = deleteTarget
                }
            },
            onDismiss = { state.deleteTarget.value = null },
        )
    }
    val moderateTarget = state.moderateTarget.value
    if (moderateTarget != null) {
        ModerationDisclaimerDialog(
            onConfirm = { doNotShowAgain ->
                if (doNotShowAgain) markModerationDisclaimerAcked()
                state.moderateTarget.value = null
                animatedDelete(listOfNotNull(moderateTarget.getUuid())) { listener.onModerateMessage(moderateTarget) }
            },
            onDismiss = { state.moderateTarget.value = null },
        )
    }
}

/** M3 Expressive floating menu: large rounded container on surfaceContainer. */
@Composable
internal fun ExpressiveDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val collapse = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(expanded) {
        if (expanded) collapse.snapTo(0f)
    }
    // DropdownMenu renders in its own Popup window. Register the predictive handler from that
    // popup's content composition so the popup window receives gesture progress itself instead
    // of dismissing before the host-window handler can animate it.
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // Material's Popup normally consumes Back and closes itself immediately. Keep that
        // built-in dismissal disabled so the handler below receives the system's progress frames.
        properties = PopupProperties(dismissOnBackPress = false),
        shape = RoundedCornerShape(20.dp),
        // The stock menu Surface sits above the supplied modifier, which meant the previous
        // transform scaled only the item column. Keep that surface transparent and draw our own
        // scaled Surface inside it, so background, corners, shadow and contents move together.
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        content = {
            PredictiveBackHandler(enabled = expanded) { backEvents ->
                try {
                    var previousProgress = 0f
                    backEvents.collect { event ->
                        val p = smoothBackProgress(previousProgress, event.progress.coerceIn(0f, 1f))
                        previousProgress = p
                        val eased = p * p * (3f - 2f * p)
                        val rubber = 0.035f * 4f * p * (1f - p)
                        collapse.snapTo((0.90f * eased + rubber).coerceAtMost(0.93f))
                    }
                    collapse.animateTo(1f, tween(120))
                    onDismissRequest()
                } catch (_: kotlinx.coroutines.CancellationException) {
                    if (expanded) {
                        scope.launch {
                            collapse.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 520f))
                        }
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 3.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = 1f - 0.07f * collapse.value
                    scaleY = 1f - 0.12f * collapse.value
                    transformOrigin = TransformOrigin(1f, 0f)
                },
            ) {
                Column(content = content)
            }
        },
    )
}

@Composable
internal fun ExpressiveMenuItem(iconRes: Int, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun PinnedBanner(
    pinnedMessages: List<Message>,
    onDismiss: () -> Unit,
    onUnpin: (Message) -> Unit,
    onScrollTo: (Message) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentIndex by remember(pinnedMessages) { mutableIntStateOf(0) }
    val message = pinnedMessages.getOrNull(currentIndex) ?: return
    val total = pinnedMessages.size

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().then(modifier),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_push_pin_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f).combinedClickable(
                    onClick = {
                        onScrollTo(message)
                        currentIndex = (currentIndex + 1) % total
                    },
                    onLongClick = onLongPress,
                )
            ) {
                Text(
                    text = if (total > 1)
                        stringResource(R.string.pinned_message) + " ${currentIndex + 1}/$total"
                    else
                        stringResource(R.string.pinned_message),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = MessageUtils.replyPreview(message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Hide banner temporarily
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_visibility_off),
                    contentDescription = stringResource(R.string.hide),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            // Unpin the current message
            IconButton(onClick = { onUnpin(message) }, modifier = Modifier.size(32.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_push_pin_off_24dp),
                    contentDescription = stringResource(R.string.unpin_message),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * The pinned message in the glass chat: a floating glass pill that can be pulled down (it follows the
 * finger with a rubber band and springs back); pulled far enough and let go, it opens the full list
 * of pinned messages, which is the ordinary Material card, unchanged. Tap still jumps to the pinned
 * message, long-press opens the list as well.
 */
@Composable
private fun LiquidPinnedBanner(
    pinnedMessages: List<Message>,
    glass: eu.siacs.conversations.ui.glass.GlassStack,
    onDismiss: () -> Unit,
    onUnpin: (Message) -> Unit,
    onScrollTo: (Message) -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentIndex by remember(pinnedMessages) { mutableIntStateOf(0) }
    val message = pinnedMessages.getOrNull(currentIndex) ?: return
    val total = pinnedMessages.size
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cap = with(density) { 64.dp.toPx() }
    val openAt = with(density) { 70.dp.toPx() }
    val pull = remember { Animatable(0f) }
    var dragged = 0f

    Box(modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
        LiquidGlassPanel(
            glass = glass,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                // A layout offset, not a layer translation: the glass element follows where the panel is laid
                // out, so its glass and its text move by the same amount (a layer translation was also added
                // to the glass by hand, which put it ahead of the text).
                .offset { androidx.compose.ui.unit.IntOffset(0, pull.value.toInt()) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { dragged = 0f },
                        onVerticalDrag = { change, delta ->
                            change.consume()
                            dragged = (dragged + delta).coerceAtLeast(-cap / 4f)
                            // A rubber band: it gives with the finger, less and less.
                            scope.launch { pull.snapTo(cap * kotlin.math.tanh(dragged / (cap * 1.4f))) }
                        },
                        onDragEnd = {
                            val open = dragged > openAt
                            scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 320f)) }
                            if (open) onOpenAll()
                        },
                        onDragCancel = {
                            scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 320f)) }
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_push_pin_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f).combinedClickable(
                        onClick = {
                            onScrollTo(message)
                            currentIndex = (currentIndex + 1) % total
                        },
                        onLongClick = onOpenAll,
                    )
                ) {
                    eu.siacs.conversations.ui.glass.InkRegion {
                    Text(
                        text = if (total > 1)
                            stringResource(R.string.pinned_message) + " ${currentIndex + 1}/$total"
                        else
                            stringResource(R.string.pinned_message),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    }
                    eu.siacs.conversations.ui.glass.InkRegion {
                    Text(
                        text = MessageUtils.replyPreview(message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_visibility_off),
                        contentDescription = stringResource(R.string.hide),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = { onUnpin(message) }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_push_pin_off_24dp),
                        contentDescription = stringResource(R.string.unpin_message),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// A true floating card, not a ModalBottomSheet -- the request was specifically for padding on
// every edge (including top/bottom) with all four corners rounded, which a bottom sheet (flush
// to the screen's left/right/bottom edges, only top corners rounded) can't give.
// Container transform, not a plain fade/slide: the banner Surface and this card's Surface share
// a `sharedBounds` key ("pinned_card", wired up at the call site in ConversationScreen), so the
// banner visibly grows/morphs into the full card and back -- same technique and spring
// (stiffness 380, dampingRatio 0.8) as UpdatesScreen's settings-row -> channel-picker transform.
// That's why this composable itself has no entrance/exit animation of its own anymore (no local
// `visible` state, no Dialog): the outer AnimatedVisibility + sharedBounds modifier the caller
// applies does all of it, and a real Android Dialog would open a separate window the shared-
// element transition can't reach across.
@Composable
private fun PinnedMessagesOverlay(
    pinnedMessages: List<Message>,
    onDismiss: () -> Unit,
    onUnpin: (Message) -> Unit,
    onScrollTo: (Message) -> Unit,
    modifier: Modifier = Modifier,
) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(24.dp).then(modifier),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pinned_messages),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close_24dp),
                            contentDescription = stringResource(R.string.hide),
                        )
                    }
                }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    itemsIndexed(pinnedMessages, key = { index, m -> m.getUuid() ?: index }) { _, message ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onScrollTo(message) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = UIHelper.getMessageDisplayName(message),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = MessageUtils.replyPreview(message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onUnpin(message) }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_push_pin_off_24dp),
                                    contentDescription = stringResource(R.string.unpin_message),
                                )
                            }
                        }
                        androidx.compose.material3.HorizontalDivider()
                    }
                }
            }
        }
}

@Composable
private fun ConversationTopBar(
    conversation: Conversation?,
    revision: Int,
    listener: ConversationScreenListener,
    selectedCount: Int,
    // Whether the current selection has anything actually copyable — a photo/file message's
    // `body` is its upload URL, not text meant to be copied, so a selection of only photos has
    // nothing to offer here. See ShareUtil.copyToClipboard(List<Message>) for the matching filter
    // on the copy side itself.
    copyEnabled: Boolean,
    onExitSelection: () -> Unit,
    onForwardSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    identityAlpha: Float,
    statusAlpha: Float,
    onAvatarBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    onNameBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    onStatusBounds: (androidx.compose.ui.geometry.Rect?) -> Unit,
) {
    val context = LocalContext.current
    // What the bar shows about the contact (presence, typing, last seen, picture) is worked out by
    // the shared helper below, which the liquid glass top bar uses too.
    val header = rememberChatHeaderState(conversation, revision)
    val isSingle = header.isSingle
    val availability = header.availability
    val isFeminine = header.isFeminine
    val lastUserInteraction = header.lastUserInteraction
    val isTyping = header.isTyping
    val avatarState = header.avatar

    var menuOpen by remember { mutableStateOf(false) }

    val inSelectionMode = selectedCount > 0
    TopAppBar(
        navigationIcon = {
            // Crossfade + scale rather than a shared-path morph (there's no natural arrow→X path
            // morph the way the FAB's plus→cross rotation trick works) — still reads as one
            // continuous transition rather than an abrupt swap.
            androidx.compose.animation.AnimatedContent(
                targetState = inSelectionMode,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = tween(180))) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.7f, animationSpec = tween(120)))
                },
                label = "conversationTopBarNavIcon",
            ) { selecting ->
                IconButton(onClick = if (selecting) onExitSelection else listener::onBackPressed) {
                    Icon(
                        painter = painterResource(
                            if (selecting) R.drawable.ic_close_24dp else R.drawable.ic_arrow_back_24dp
                        ),
                        contentDescription = stringResource(
                            if (selecting) R.string.close_selection else R.string.back
                        ),
                    )
                }
            }
        },
        title = if (inSelectionMode) {
            {
                Text(
                    text = stringResource(R.string.messages_selected_count, selectedCount),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        } else {
            {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { listener.onOpenDetails() }
                        .padding(vertical = 2.dp, horizontal = 2.dp),
            ) {
                val avatar = avatarState.value
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(40.dp).clip(CircleShape)
                            .onGloballyPositioned { onAvatarBounds(it.boundsInWindow()) }
                            .graphicsLayer { alpha = identityAlpha },
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .onGloballyPositioned { onAvatarBounds(it.boundsInWindow()) }
                                .graphicsLayer { alpha = identityAlpha }
                    )
                }
                Spacer(Modifier.width(12.dp))
                // weight(1f) claims all remaining width in the row (up to wherever TopAppBar
                // starts reserving space for the actions/call button) — without this the column
                // only sizes to its own content, leaving the subtitle way less room than is
                // actually available.
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conversation?.getName()?.toString() ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.onGloballyPositioned { onNameBounds(it.boundsInWindow()) }
                            .graphicsLayer { alpha = identityAlpha },
                    )
                    val subtitle = chatSubtitle(conversation, header)
                    RecordChatProfileIdentity(conversation, header, subtitle, 1)
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                if (isTyping) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.squeezeToFit()
                                .onGloballyPositioned { onStatusBounds(it.boundsInWindow()) }
                                .graphicsLayer { alpha = statusAlpha },
                        )
                    } else {
                        SideEffect { onStatusBounds(null) }
                    }
                }
            }
            }
        },
        actions = {
            if (inSelectionMode) {
                var selectionOverflowOpen by remember { mutableStateOf(false) }
                IconButton(onClick = onForwardSelected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_forward_24dp),
                        contentDescription = stringResource(R.string.forward_message),
                    )
                }
                IconButton(onClick = onDeleteSelected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_24dp),
                        contentDescription = stringResource(R.string.delete_message),
                    )
                }
                // Copy is currently the overflow menu's only item — nothing copyable in the
                // selection (e.g. only photos, whose "body" is an upload URL, not text) means
                // there's nothing this button would open, so it's hidden entirely rather than
                // opening onto an empty menu.
                if (copyEnabled) {
                    IconButton(onClick = { selectionOverflowOpen = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_horiz_24dp),
                            contentDescription = stringResource(R.string.more_options),
                        )
                    }
                    ExpressiveDropdownMenu(
                        expanded = selectionOverflowOpen,
                        onDismissRequest = { selectionOverflowOpen = false },
                    ) {
                        ExpressiveMenuItem(R.drawable.ic_check_24dp, stringResource(android.R.string.copy)) {
                            selectionOverflowOpen = false
                            onCopySelected()
                        }
                    }
                }
            } else {
            if (isSingle) {
                IconButton(onClick = { listener.onCall(false) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_call_24dp),
                        contentDescription = stringResource(R.string.audio_call),
                    )
                }
                IconButton(onClick = { listener.onCall(true) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_videocam_24dp),
                        contentDescription = stringResource(R.string.video_call),
                    )
                }
            }
            // Menu visibility state, refreshed with every conversation update (shared with the
            // liquid glass top bar's menu).
            val menuFlags = rememberChatMenuFlags(conversation, revision, isSingle)
            val isMuted = menuFlags.isMuted
            val isPinned = menuFlags.isPinned
            val isBlocked = menuFlags.isBlocked
            val canInvite = menuFlags.canInvite
            val showEncryption = menuFlags.showEncryption
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_horiz_24dp),
                    contentDescription = stringResource(R.string.more_options),
                )
            }
            ExpressiveDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                val dismissThen: (() -> Unit) -> () -> Unit = { action ->
                    {
                        menuOpen = false
                        action()
                    }
                }
                ExpressiveMenuItem(
                    R.drawable.ic_search_24dp,
                    stringResource(R.string.search_messages),
                    dismissThen(listener::onSearchMessages),
                )
                if (canInvite) {
                    ExpressiveMenuItem(
                        R.drawable.ic_person_add_24dp,
                        stringResource(
                            if (isSingle) R.string.start_group_chat else R.string.invite_contact
                        ),
                        dismissThen(listener::onInviteContact),
                    )
                }
                if (showEncryption) {
                    ExpressiveMenuItem(
                        R.drawable.ic_lock_24dp,
                        stringResource(R.string.choose_encryption),
                        dismissThen(listener::onChooseEncryption),
                    )
                }
                if (isMuted) {
                    ExpressiveMenuItem(
                        R.drawable.ic_notifications_24dp,
                        stringResource(R.string.enable_notifications),
                        dismissThen(listener::onUnmuteConversation),
                    )
                } else {
                    ExpressiveMenuItem(
                        R.drawable.ic_notifications_off_24dp,
                        stringResource(R.string.disable_notifications),
                        dismissThen(listener::onMuteConversation),
                    )
                }
                ExpressiveMenuItem(
                    R.drawable.ic_star_24dp,
                    stringResource(
                        if (isPinned) R.string.remove_from_favorites
                        else R.string.add_to_favorites
                    ),
                    dismissThen(listener::onTogglePinned),
                )
                ExpressiveMenuItem(
                    R.drawable.ic_delete_24dp,
                    stringResource(R.string.action_clear_history),
                    dismissThen(listener::onClearHistory),
                )
                if (isSingle && conversation?.getContact()?.isSelf != true) {
                    ExpressiveMenuItem(
                        R.drawable.ic_cancel_24dp,
                        stringResource(
                            if (isBlocked) R.string.action_unblock_contact
                            else R.string.action_block_contact
                        ),
                        dismissThen(listener::onBlockContact),
                    )
                }
                ExpressiveMenuItem(
                    R.drawable.ic_archive_24dp,
                    stringResource(when {
                        conversation == null || isSingle -> R.string.action_archive_chat
                        conversation.mucOptions.moderated() -> R.string.room_leave_channel
                        else -> R.string.room_leave_group
                    }),
                    dismissThen(listener::onArchiveConversation),
                )
                ExpressiveMenuItem(
                    R.drawable.ic_help_24dp,
                    stringResource(R.string.help_and_support),
                    dismissThen(listener::onOpenHelp),
                )
            }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
        // fitsSystemWindows on the host FrameLayout already consumed the status bar inset.
        // TopAppBar adds it again by default — zero it out to prevent the double-height gap.
        windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    )
}

/**
 * What the chat's top bar shows about the contact: presence, whether they are typing, last seen,
 * and their picture. Worked out in [rememberChatHeaderState] for both the Material top bar and the
 * liquid glass one.
 */
internal class ChatHeaderState(
    val isSingle: Boolean,
    val availability: Presence.Availability?,
    val isFeminine: Boolean,
    val lastUserInteraction: im.conversations.android.xmpp.model.idle.LastUserInteraction?,
    val isTyping: Boolean,
    val avatar: androidx.compose.runtime.MutableState<ImageBitmap?>,
)

@Composable
internal fun rememberChatHeaderState(conversation: Conversation?, revision: Int): ChatHeaderState {
    val context = LocalContext.current
    val isSingle = conversation?.getMode() == Conversational.MODE_SINGLE

    val availability: Presence.Availability? =
        remember(conversation, revision) {
            if (conversation != null && isSingle) {
                try {
                    conversation.getContact().shownStatus
                } catch (_: Exception) {
                    null
                }
            } else null
        }
    // "Away"/"Extended away" are gendered past-tense verbs in Russian ("Отошёл"/"Отошла") —
    // resolve the same way the chat list does (ConversationList.kt) so this bar agrees too.
    val isFeminine: Boolean =
        remember(conversation, revision) {
            if (conversation != null && isSingle) {
                try {
                    UIHelper.resolveGender(context, conversation.getContact()) ==
                        eu.siacs.conversations.utils.NameGenderGuesser.Gender.FEMININE
                } catch (_: Exception) {
                    false
                }
            } else false
        }
    // Same "am I mid-call with this specific contact" check the chat list uses for the
    // soft-burst avatar shape (ConversationList.kt) — last-seen has no place in the subtitle
    // while a call is actually happening.
    val hasOngoingCall: Boolean =
        remember(conversation, revision) {
            if (conversation != null && isSingle) {
                try {
                    conversation.getAccount()
                        .xmppConnection
                        .getManager(JingleManager::class.java)
                        .getOngoingRtpConnection(conversation.getContact())
                        .isPresent
                } catch (_: Exception) {
                    false
                }
            } else false
        }
    // Same reciprocity rule as the legacy screen (ConversationFragment.mShowLastUserInteraction):
    // showing someone else's last-seen time is gated on whether you broadcast your own — if you
    // don't share yours, the app doesn't show others' to you either.
    val lastUserInteraction: im.conversations.android.xmpp.model.idle.LastUserInteraction? =
        remember(conversation, revision, hasOngoingCall) {
            if (conversation != null &&
                isSingle &&
                !hasOngoingCall &&
                AppSettings(context).isBroadcastLastActivity
            ) {
                try {
                    conversation.getContact().lastUserInteraction
                } catch (_: Exception) {
                    null
                }
            } else null
        }
    val isTyping: Boolean =
        remember(conversation, revision) {
            if (conversation != null && isSingle) {
                try {
                    val s =
                        conversation.getAccount()
                            .xmppConnection
                            ?.getManager(ChatStateManager::class.java)
                            ?.getIncoming(conversation.getAddress())
                    s == Composing::class.java
                } catch (_: Exception) {
                    false
                }
            } else false
        }

    val avatarState = remember(conversation?.getUuid()) { mutableStateOf<ImageBitmap?>(null) }
    val avatarSizePx = with(LocalDensity.current) { 40.dp.toPx() }.toInt()
    LaunchedEffect(conversation, revision) {
        val activity = context as? XmppActivity ?: return@LaunchedEffect
        val c = conversation ?: return@LaunchedEffect
        val bm =
            withContext(Dispatchers.IO) {
                try {
                    activity.avatarService().get(c, avatarSizePx, false)
                } catch (_: Exception) {
                    null
                }
            }
        if (bm != null) avatarState.value = bm.asImageBitmap()
    }
    return ChatHeaderState(isSingle, availability, isFeminine, lastUserInteraction, isTyping, avatarState)
}

/** The line under the contact's name: "typing…", their status, "last seen …", or null. */
@Composable
internal fun chatSubtitle(conversation: Conversation?, header: ChatHeaderState): String? {
    return formatProfilePresence(
        LocalContext.current,
        conversation?.let { runCatching { it.getContact() }.getOrNull() },
        header.availability, header.isFeminine, header.lastUserInteraction, header.isTyping,
    )
}

internal fun formatProfilePresence(
    context: android.content.Context,
    contact: eu.siacs.conversations.entities.Contact?,
    availability: Presence.Availability?,
    isFeminine: Boolean,
    lastUserInteraction: im.conversations.android.xmpp.model.idle.LastUserInteraction?,
    isTyping: Boolean = false,
): String? {
    // Only the Idle variant carries genuine "last seen at time X" data — Online
    // just means "no XEP-0319 Idle element on this presence".
    val idleInteraction =
        lastUserInteraction
            as? im.conversations.android.xmpp.model.idle.LastUserInteraction.Idle
    // For Away/Extended away specifically, the label is redundant once we have a
    // real timing to show instead — "last seen just now" already says he just
    // went away, so showing "Away · last seen just now" is noise. Fall back to
    // the plain label only when no timing is available (broadcast disabled on
    // either side). Other statuses (Online, DND) always keep their label — the
    // timing is supplementary there, not a replacement.
    val statusLabel: String? =
        when {
            isTyping -> context.getString(R.string.typing_indicator)
            availability == Presence.Availability.CHAT ||
                availability == Presence.Availability.ONLINE ->
                context.getString(R.string.presence_online)
            availability == Presence.Availability.AWAY ->
                if (idleInteraction != null) null
                else context.getString(
                    if (isFeminine) R.string.presence_away_feminine
                    else R.string.presence_away
                )
            availability == Presence.Availability.XA ->
                if (idleInteraction != null) null
                else context.getString(
                    if (isFeminine) R.string.presence_xa_feminine
                    else R.string.presence_xa
                )
            availability == Presence.Availability.DND ->
                context.getString(R.string.presence_dnd)
            else -> null
        }
    val lastSeenText: String? =
        if (!isTyping &&
            availability != Presence.Availability.CHAT &&
            availability != Presence.Availability.ONLINE &&
            idleInteraction != null
        ) {
            UIHelper.lastUserInteraction(
                context,
                idleInteraction,
                contact,
            )
        } else null
    return when {
        statusLabel != null && lastSeenText != null -> "$statusLabel · $lastSeenText"
        statusLabel != null -> statusLabel
        else -> lastSeenText
    }
}

/** Which of the chat's overflow-menu entries apply right now. */
internal class ChatMenuFlags(
    val isMuted: Boolean,
    val isPinned: Boolean,
    val isBlocked: Boolean,
    val canInvite: Boolean,
    val showEncryption: Boolean,
)

@Composable
internal fun rememberChatMenuFlags(
    conversation: Conversation?,
    revision: Int,
    isSingle: Boolean,
): ChatMenuFlags {
    val isMuted =
        remember(conversation, revision) {
            try {
                conversation?.isMuted ?: false
            } catch (_: Exception) {
                false
            }
        }
    val isPinned =
        remember(conversation, revision) {
            conversation?.getBooleanAttribute(
                Conversation.ATTRIBUTE_PINNED_ON_TOP,
                false,
            ) ?: false
        }
    val isBlocked =
        remember(conversation, revision) {
            try {
                conversation?.isBlocked() ?: false
            } catch (_: Exception) {
                false
            }
        }
    val canInvite =
        remember(conversation, revision) {
            try {
                if (conversation == null) false
                else if (isSingle)
                    !conversation
                        .getAccount()
                        .xmppConnection
                        .getManager(
                            eu.siacs.conversations.xmpp.manager.MultiUserChatManager::class
                                .java
                        )
                        .services
                        .isEmpty()
                else conversation.mucOptions.canInvite()
            } catch (_: Exception) {
                false
            }
        }
    val showEncryption =
        remember(conversation, revision) {
            try {
                conversation != null &&
                    !eu.siacs.conversations.crypto.OmemoSetting.isAlways() &&
                    (isSingle || conversation.mucOptions.participating())
            } catch (_: Exception) {
                false
            }
        }
    return ChatMenuFlags(isMuted, isPinned, isBlocked, canInvite, showEncryption)
}

// Bridges a Guava ListenableFuture (used throughout the XMPP manager layer, incl.
// EntityTimeManager) into a suspend call — null on failure/cancellation rather than throwing, so
// callers can treat "couldn't get it" the same as "don't have it".
private suspend fun <T> com.google.common.util.concurrent.ListenableFuture<T>.awaitOrNull(): T? =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        com.google.common.util.concurrent.Futures.addCallback(
            this,
            object : com.google.common.util.concurrent.FutureCallback<T> {
                override fun onSuccess(result: T) {
                    if (cont.isActive) cont.resume(result) {}
                }

                override fun onFailure(t: Throwable) {
                    if (cont.isActive) cont.resume(null) {}
                }
            },
            com.google.common.util.concurrent.MoreExecutors.directExecutor(),
        )
        cont.invokeOnCancellation { this@awaitOrNull.cancel(false) }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun androidx.compose.animation.SharedTransitionScope.MessageList(
    state: ConversationScreenState,
    listener: ConversationScreenListener,
    onLongPress: (Message) -> Unit,
    // The specific cell that was long-pressed, the whole group it belongs to, and whether that
    // cell was the ambiguous "+N" overflow tile — the sheet tailors Reply/Open/Share/Forward and
    // (unless it was the overflow tile) Delete to that one message; Reaction/Pin still act on the
    // whole group, and Delete only falls back to the whole group when the overflow tile itself was
    // what got long-pressed.
    onLongPressGroupCell: (Message, List<Message>, Boolean) -> Unit,
    onOpenSelector: (List<Message>) -> Unit,
    selectedUuids: List<String>,
    onToggleSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    // Room left at the bottom for the floating glass message bar (liquid glass experiment); zero
    // in the ordinary layout, where the bar sits below the list instead of over it.
    bottomInset: Dp = 0.dp,
    // The same for the top, where the glass top bar floats over the list.
    topInset: Dp = 0.dp,
) {
    val revision = state.revision.intValue
    val legacyFlagContext = LocalContext.current
    val flagPreferences = remember(legacyFlagContext) { eu.siacs.conversations.utils.FeatureFlagPreferences(legacyFlagContext) }
    val flag = eu.siacs.conversations.FeatureFlag.LEGACY_MESSAGE_LAYOUT
    var legacyMessageLayout by remember(flagPreferences) { mutableStateOf(flagPreferences.isEnabled(flag)) }
    DisposableEffect(flagPreferences, legacyFlagContext) {
        val store = legacyFlagContext.getSharedPreferences("feature_flag_prefs", android.content.Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == flag.key) legacyMessageLayout = flagPreferences.isEnabled(flag)
        }
        store.registerOnSharedPreferenceChangeListener(listener)
        legacyMessageLayout = flagPreferences.isEnabled(flag)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val rememberLiquidGlassForJump = rememberLiquidGlassEnabled()
    // Compute items in composable scope, not in derivedStateOf. derivedStateOf suppresses
    // recomposition when the result is structurally equal — same Message instances produce equal
    // ChatItem.Msg wrappers, so in-place status changes (sent→delivered→read) would be invisible.
    // Reading `revision` here makes MessageList recompose on every refresh(), which rebuilds items
    // and passes the new `revision` into every visible MessageRow so footers re-render.
    @Suppress("UNUSED_EXPRESSION") revision
    val conversation = state.conversation.value
    // Frozen once per conversation-open, not recomputed live as progressive read-marking (see
    // the scroll-driven read-marker effect below) shrinks the real unread count — the pill marks
    // "where you left off when you opened this", not a live counter that would shrink/flicker
    // under it while it's still on screen.
    //
    // Gated on state.messages.value actually being non-empty, not just conversation?.getUuid()
    // changing -- XmppConnectionService.restoreMessages() loads a conversation's messages from
    // the DB asynchronously (a background executor), while getFirstUnreadMessage() is purely
    // in-memory-list-based. On a warm app this race never shows (the conversation's messages are
    // already loaded), but on a cold start -- e.g. tapping a notification when Impulse wasn't
    // already running -- this composable can run before that restore finishes. Keying only on
    // the UUID captured `null` (the list looked empty) permanently for that whole conversation-
    // open, even after the real messages arrived moments later, silently disabling scroll-to-
    // first-unread and landing at the bottom instead. Re-keying on hasMessages fixes that: the
    // remember block still only runs once messages genuinely exist, and (per remember's own
    // semantics) never again after that for this conversation-open, since hasMessages only ever
    // flips false->true, not back.
    val hasMessages = state.messages.value.isNotEmpty()
    val newMessagesBoundary =
        remember(conversation?.getUuid(), hasMessages) {
            if (!hasMessages) {
                null
            } else {
                val first =
                    try {
                        conversation?.getFirstUnreadMessage()
                    } catch (_: Exception) {
                        null
                    }
                if (first != null) first.getUuid() to (conversation?.unreadCount() ?: 0) else null
            }
        }
    val fullItems = buildChatItems(state.messages.value, newMessagesBoundary?.first, newMessagesBoundary?.second ?: 0)
    var jumpWindow by remember(conversation?.getUuid()) { mutableStateOf<List<ChatItem>?>(null) }
    val items = jumpWindow ?: fullItems
    val jumping = jumpWindow != null
    val listState = androidx.compose.runtime.key(conversation?.getUuid()) { rememberLazyListState() }
    if (AppearanceState.fullEffects) TrackSendRows(state.sendLaunches, listState)
    var rowAnimationsReady by remember(conversation?.getUuid()) { mutableStateOf(false) }
    var navigationEpoch by remember(conversation?.getUuid()) { mutableIntStateOf(0) }
    val listScrolling by remember(listState) { androidx.compose.runtime.derivedStateOf { listState.isScrollInProgress } }
    if (rememberLiquidGlassForJump) eu.siacs.conversations.ui.glass.pauseGlassInkWhile {
        listState.isScrollInProgress
    }
    LaunchedEffect(jumping, listScrolling, state.requestScrollToUuid.value, navigationEpoch) {
        rowAnimationsReady = false
        if (!jumping && !listScrolling && state.requestScrollToUuid.value == null) {
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            rowAnimationsReady = true
        }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Declared here (not down by the effect that actually sets it) so the onScrolledToBottom
    // effect below can gate on it too -- see that effect's own comment for why it has to.
    val hasPositioned = remember(conversation?.getUuid()) { mutableStateOf(false) }

    val isTyping: Boolean =
        remember(conversation, revision) {
            if (conversation != null && conversation.getMode() == Conversational.MODE_SINGLE) {
                try {
                    val s =
                        conversation
                            .getAccount()
                            .xmppConnection
                            ?.getManager(ChatStateManager::class.java)
                            ?.getIncoming(conversation.getAddress())
                    s == Composing::class.java
                } catch (_: Exception) {
                    false
                }
            } else false
        }

    val peerActivity: ActivityStatusManager.Status? =
        remember(conversation, revision) {
            if (conversation != null && conversation.getMode() == Conversational.MODE_SINGLE) {
                try {
                    conversation.getAccount().xmppConnection
                        ?.getManager(ActivityStatusManager::class.java)
                        ?.getIncoming(conversation.getAddress())
                } catch (_: Exception) {
                    null
                }
            } else null
        }

    val peerReplyStatus = rememberReplyStatus(conversation, false)
    val newest = state.messages.value.lastOrNull()
    val newestUuid = newest?.getUuid()
    var pendingActivity by remember(conversation?.getUuid()) { mutableStateOf<PendingActivityHandoff?>(null) }
    var completedHandoff by remember(conversation?.getUuid()) { mutableStateOf<Pair<String, ActivityStatusManager.Status>?>(null) }
    var consumedType by remember(conversation?.getUuid()) { mutableStateOf<ActivityStatusManager.Type?>(null) }
    val waiting = pendingActivity
    val newestIsLive = newest != null && newest.status == Message.STATUS_RECEIVED
    val arriving = if (AppearanceState.fullEffects && !jumping && newestIsLive &&
        newestUuid != null && waiting != null && newestUuid != waiting.previousUuid &&
        waiting.activity.type.matchesIncoming(newest) &&
        newest?.timeSent?.let { it >= waiting.previousTimestamp } == true
    ) newestUuid to waiting.activity else null
    SideEffect {
        if (arriving != null) {
            completedHandoff = arriving
            consumedType = peerActivity?.type
            pendingActivity = null
        } else if (peerActivity == null || peerActivity.type != consumedType) {
            consumedType = null
            if (peerActivity?.type?.canHandOff() == true) {
                pendingActivity = PendingActivityHandoff(
                    peerActivity,
                    waiting?.takeIf { it.activity.type == peerActivity.type }?.previousUuid ?: newestUuid,
                    waiting?.takeIf { it.activity.type == peerActivity.type }?.previousTimestamp ?: newest?.timeSent ?: 0L,
                )
            } else if (peerActivity != null) {
                pendingActivity = null
            }
        }
    }
    LaunchedEffect(conversation?.getUuid(), peerActivity?.type) {
        if (peerActivity == null) {
            delay(1_000)
            pendingActivity = null
        }
    }
    val handoff = arriving ?: completedHandoff
    val visibleActivity = if (arriving != null) null else
        peerActivity?.takeUnless { it.type == consumedType } ?: waiting?.activity
    val showReplyIndicator = visibleActivity != null || isTyping || peerReplyStatus != null

    // EntityTime (XEP-0202) "it's late for them" indicator, ported from the old screen — shown
    // as a plain row at the bottom of the list (same slot as TypingBubble below), not its own
    // chat bubble. Independent of DND: DND already shows in the top bar subtitle, so it no
    // longer needs its own separate status message here like the old screen did. Gated on: 1:1
    // chat, not currently typing (typing takes priority and hides this), no message received in
    // the last 12 minutes (goes quiet once a conversation is actively happening), a successfully
    // resolved contact-side time, that time being in a different zone than this device's own,
    // and it being "night" for them.
    val quietLongEnough: Boolean =
        remember(conversation, revision) {
            conversation != null && EntityTimeManager.noRecentMessages(conversation)
        }
    val entityTime =
        remember(conversation?.getUuid()) { mutableStateOf<java.time.ZonedDateTime?>(null) }
    LaunchedEffect(conversation?.getUuid(), isTyping, quietLongEnough) {
        val c = conversation
        if (c == null || c is DemoConversation || c.getMode() != Conversational.MODE_SINGLE || isTyping || !quietLongEnough) {
            return@LaunchedEffect
        }
        val connection = try {
            c.getAccount().xmppConnection
        } catch (_: Exception) {
            null
        } ?: return@LaunchedEffect
        val future =
            try {
                connection.getManager(EntityTimeManager::class.java).getZonedDateTime(c.getAddress())
            } catch (_: Exception) {
                null
            } ?: return@LaunchedEffect
        entityTime.value = future.awaitOrNull()
    }
    val localTimeForContact: java.time.ZonedDateTime? =
        entityTime.value?.takeIf {
            showReplyIndicator.not() &&
                quietLongEnough &&
                conversation?.getMode() == Conversational.MODE_SINGLE &&
                EntityTimeManager.isDifferentTimeZone(it) &&
                EntityTimeManager.isNightTime(it)
        }

    // EXPERIMENTAL_ANIMATIONS: signal InputBar to play its arch-and-spring when the list lands on
    // the bottom after having been scrolled away (a fling or the scroll-to-bottom button; opening
    // a chat already at the bottom never counts, hence the wasAway ratchet).
    val flagContext = LocalContext.current
    // Speed (px/s) of the most recent fling, captured before the list consumes it; 0 for a plain
    // drag or slow scroll. The scroll-to-bottom button sets it to a fixed value instead, since a
    // programmatic scroll has no fling of its own. Read (and reset) when the bottom is reached.
    val flingSpeed = remember { floatArrayOf(0f) }
    val experimentalAnimations =
        AppearanceState.fullEffects
    // Pull-up-at-the-bottom (the cookie): while the list is already at the bottom, a finger drag
    // that has nowhere left to scroll accumulates into rawPull instead of being wasted. A rubber-
    // band curve turns that into state.barPullPx (px, saturating), and letting go hands it to
    // InputBar's spring. Also records fling speed for the arch above. One connection for both.
    val pullDensity = androidx.compose.ui.platform.LocalDensity.current
    val maxPullPx = with(pullDensity) { 56.dp.toPx() }
    val impulsePx = with(pullDensity) { 24.dp.toPx() }
    val rawPull = remember { floatArrayOf(0f) }
    val flingTracker =
        remember(experimentalAnimations) {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                private fun publish() {
                    state.barPullPx.floatValue =
                        maxPullPx * (1f - kotlin.math.exp(-rawPull[0] / (maxPullPx * 1.4f)))
                }

                override fun onPreScroll(
                    available: androidx.compose.ui.geometry.Offset,
                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                ): androidx.compose.ui.geometry.Offset {
                    // Dragging back down while a pull is out shrinks the pull before anything
                    // else scrolls.
                    if (experimentalAnimations && rawPull[0] > 0f && available.y > 0f) {
                        val used = kotlin.math.min(rawPull[0], available.y)
                        rawPull[0] -= used
                        publish()
                        if (rawPull[0] <= 0f) state.barPullDragging.value = false
                        return androidx.compose.ui.geometry.Offset(0f, used)
                    }
                    return androidx.compose.ui.geometry.Offset.Zero
                }

                override fun onPostScroll(
                    consumed: androidx.compose.ui.geometry.Offset,
                    available: androidx.compose.ui.geometry.Offset,
                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                ): androidx.compose.ui.geometry.Offset {
                    if (experimentalAnimations &&
                        source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput &&
                        available.y < 0f &&
                        listState.firstVisibleItemIndex == 0 &&
                        listState.firstVisibleItemScrollOffset == 0
                    ) {
                        rawPull[0] -= available.y
                        state.barPullDragging.value = true
                        publish()
                        return androidx.compose.ui.geometry.Offset(0f, available.y)
                    }
                    return androidx.compose.ui.geometry.Offset.Zero
                }

                override suspend fun onPreFling(
                    available: androidx.compose.ui.unit.Velocity
                ): androidx.compose.ui.unit.Velocity {
                    flingSpeed[0] = kotlin.math.abs(available.y)
                    if (rawPull[0] > 0f) {
                        // Let go: InputBar springs the pull back to 0 from wherever it is.
                        rawPull[0] = 0f
                        state.barPullDragging.value = false
                    }
                    return androidx.compose.ui.unit.Velocity.Zero
                }
            }
        }
    if (experimentalAnimations) {
        // Finger pulling past the bottom: the band follows the drag exactly; on release it springs
        // back underdamped (a couple of bounces).
        LaunchedEffect(state.barPullPx.floatValue, state.barPullDragging.value) {
            if (state.barPullDragging.value) {
                state.rubber.snapTo(state.barPullPx.floatValue)
            } else if (state.rubber.value != 0f) {
                state.rubber.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessLow))
            }
        }
        // Arriving at the bottom hard (a fling, or the scroll-to-bottom button): a quick stretch
        // scaled by how hard, then the same underdamped release.
        LaunchedEffect(state.barBump.intValue) {
            if (state.barBump.intValue == 0) return@LaunchedEffect
            state.rubber.snapTo(0f)
            state.rubber.animateTo(
                state.barBumpStrength.floatValue * impulsePx,
                spring(dampingRatio = 1f, stiffness = Spring.StiffnessHigh),
            )
            state.rubber.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = Spring.StiffnessLow))
        }
    }
    if (experimentalAnimations) {
        LaunchedEffect(listState) {
            var wasAway = false
            snapshotFlow {
                    Triple(
                        hasPositioned.value,
                        listState.firstVisibleItemIndex,
                        listState.firstVisibleItemScrollOffset,
                    )
                }
                .collect { (positioned, index, offset) ->
                    if (!positioned) return@collect
                    if (index >= 3) wasAway = true
                    else if (index == 0 && offset == 0 && wasAway) {
                        wasAway = false
                        // Only a real fling (or the button) bounces; a slow scroll or drag just
                        // lands. Strength ramps from 0 at 1200 px/s to full at 5000 px/s.
                        val strength = ((flingSpeed[0] - 1200f) / 3800f).coerceIn(0f, 1f)
                        flingSpeed[0] = 0f
                        if (strength > 0.05f) {
                            state.barBumpStrength.floatValue = strength
                            state.barBump.intValue++
                        }
                    }
                }
        }
    }

    // Request older messages when the user approaches the (chronological) top.
    LaunchedEffect(listState, revision, jumping) {
        snapshotFlow {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                !jumping && state.requestScrollToUuid.value == null &&
                    last >= info.totalItemsCount - 4 && info.totalItemsCount > 0
            }
            .distinctUntilChanged()
            .collect { nearTop -> if (nearTop) listener.onLoadMoreMessages() }
    }

    // Notify when the newest message becomes visible so read markers can be sent.
    //
    // Gated on hasPositioned -- markRead() (what onScrolledToBottom() ultimately calls) marks
    // the WHOLE conversation read up to its newest message, not just what's progressively
    // scrolled into view (see that function's own comment). rememberLazyListState() with no
    // initial index always starts at index 0 -- the bottom/newest message, in this reversed
    // layout -- so on every fresh composition, firstVisibleItemIndex genuinely IS 0 for at least
    // the first frame, before the scroll-to-first-unread effect below has had a chance to move
    // away from it. Without this gate, that transient starting position reads as "the user has
    // scrolled to the bottom" and marks an entire unread backlog as read that was never actually
    // shown -- exactly what silently broke both scroll-to-first-unread (the messages seen as
    // already read by the time anything else runs) and, separately, a real correctness bug on
    // its own regardless of where the list ends up landing. hasPositioned only becomes true once
    // the scroll-to-first-unread effect has actually run to completion, so this can no longer
    // fire on that first, not-yet-decided frame.

    // Progressive read-marking: mark read only what has actually been on screen (present in
    // visibleItemsInfo — genuinely rendered, not a recycled/off-screen slot), as it happens,
    // instead of blanket-marking the whole unread backlog the instant the conversation opens.
    // markedThroughIndex is a monotonic ratchet (lower index = newer, reverseLayout) so scrolling
    // back up never "unmarks" anything already confirmed seen.
    var markedThroughIndex by remember(conversation?.getUuid()) { mutableIntStateOf(Int.MAX_VALUE) }
    // items is a plain val, rebuilt fresh on every recomposition (see the comment above its
    // declaration — deliberately not remembered, so it reflects new messages as they arrive).
    // LaunchedEffect(conversation?.getUuid()) below only restarts on a conversation switch, so
    // without this, its coroutine would close over whatever `items` existed at the moment the
    // conversation was opened and never see anything that arrived afterward — the effect would
    // keep computing "lowest visible unread" against a permanently stale list, which is exactly
    // why marking only ever seemed to happen via the separate onScrolledToBottom() path (that one
    // never touches `items` at all) and never dynamically as new messages scrolled into view.
    val latestItems = rememberUpdatedState(items)
    // The typing bubble and "it's late for them" row are declared as their own item(key = ...)
    // entries ahead of itemsIndexed(items, ...) below, so whenever either is showing,
    // visibleItemsInfo's raw .index runs ahead of items' own indices by however many of those
    // leading rows are present right now — reading items[idx] directly was silently grabbing the
    // wrong chat item (or nothing) exactly when one of those rows happened to be up, which is
    // why marking looked like a coin flip rather than reliably working or reliably not.
    // rememberUpdatedState (not a plain val) for the same reason items itself needs it above:
    // this LaunchedEffect only restarts on a conversation switch, so isTyping/localTimeForContact
    // — which can flip independently of that — would otherwise be frozen at whatever they were
    // when the effect launched.
    val scheduled = pendingScheduledMessages(conversation?.getUuid())
    val scheduledRowCount = scheduled.size
    val latestLeadingCount = rememberUpdatedState(
        scheduledRowCount + (if (showReplyIndicator) 1 else 0) + (if (localTimeForContact != null) 1 else 0)
    )
    val latestScheduledCount = rememberUpdatedState(scheduledRowCount)
    fun newestMessageIsVisible(): Boolean {
        if (latestScheduledCount.value == 0) return true
        val newestKey = latestItems.value.firstOrNull { it is ChatItem.Msg || it is ChatItem.MediaGroup }?.key
        return newestKey == null || listState.layoutInfo.visibleItemsInfo.any { it.key == newestKey }
    }
    LaunchedEffect(listState, jumping) {
        snapshotFlow {
            !jumping && state.requestScrollToUuid.value == null && hasPositioned.value &&
                listState.firstVisibleItemIndex == 0 && newestMessageIsVisible()
        }.distinctUntilChanged().collect { atBottom ->
            if (atBottom) listener.onScrolledToBottom()
        }
    }
    LaunchedEffect(conversation?.getUuid()) {
        snapshotFlow {
            val leadingCount = latestLeadingCount.value
            listState.layoutInfo.visibleItemsInfo.map { it.index - leadingCount }
        }
            .collect { visibleIndices ->
                if (jumpWindow != null || state.requestScrollToUuid.value != null) return@collect
                val currentItems = latestItems.value
                val lowestVisibleUnread =
                    visibleIndices
                        .filter { idx ->
                            idx >= 0 &&
                                (currentItems.getOrNull(idx) as? ChatItem.Msg)?.message?.let {
                                    it.status == Message.STATUS_RECEIVED && !it.isRead()
                                } == true
                        }
                        .minOrNull()
                if (lowestVisibleUnread != null && lowestVisibleUnread < markedThroughIndex) {
                    val uuid = (currentItems[lowestVisibleUnread] as ChatItem.Msg).message.getUuid()
                    if (uuid != null) {
                        markedThroughIndex = lowestVisibleUnread
                        listener.onMarkReadUpTo(uuid)
                    }
                }
            }
    }

    // Single scroll executor: every scroll request — pin-to-bottom or audio auto-advance —
    // goes through this one LaunchedEffect, keyed on an incrementing nonce. A brand new request
    // always cancels whichever scroll was previously in flight (LaunchedEffect's own key-change
    // cancellation), instead of two independent coroutines each calling animateScrollToItem and
    // fighting each other mid-animation, which is what caused the erratic multi-scroll/snap-back
    // behavior. offsetFraction=0f anchors the item at the bottom; e.g. 0.70f lands it upper-center.
    var scrollRequest by remember { mutableStateOf<Pair<Int, Float>?>(null) }
    var scrollNonce by remember { mutableIntStateOf(0) }
    fun requestScroll(index: Int, offsetFraction: Float) {
        rowAnimationsReady = false
        navigationEpoch++
        scrollRequest = index to offsetFraction
        scrollNonce++
    }
    LaunchedEffect(scrollNonce) {
        val (index, offsetFraction) = scrollRequest ?: return@LaunchedEffect
        // LazyListState.scrollToItem's own KDoc (androidx.compose.foundation.lazy.LazyListState):
        // "positive offset refers to forward scroll, so in a top-to-bottom list, positive offset
        // will scroll the item further upward, taking it partly offscreen." reverseLayout=true
        // mirrors BOTH the layout order AND the scroll direction (see LazyColumn's own KDoc:
        // "reverse the direction of scrolling and layout"), so the mirrored equivalent here is:
        // positive offset pushes the item further off-screen at the BOTTOM (the viewport
        // "start" edge for a reversed list), not up. That is backwards from what we want, and
        // was previously landing auto-advanced messages below the visible screen instead of
        // upper-center. A NEGATIVE offset is what moves the item away from the start edge and
        // higher up the screen.
        val viewportHeight = listState.layoutInfo.viewportSize.height
        val offsetPx =
            if (offsetFraction <= 0f) 0
            else if (viewportHeight > 0) -(viewportHeight * offsetFraction).toInt()
            else -800 // fallback if layout not yet measured
        listState.flyToItem(index, scrollOffset = offsetPx)
        if (index == 0 && newestMessageIsVisible()) listener.onScrolledToBottom()
    }

    // On first opening a conversation with unread messages, land on the first unread one
    // (upper-third position, same offsetFraction used for auto-advance) instead of always
    // jumping straight to the bottom and silently skipping past everything unseen. Only kicks
    // in when the unread run doesn't already fit on screen together with the newest message —
    // if it fits, the natural bottom-start position already shows all of it, nothing to correct.
    // hasPositioned (declared earlier, alongside listState -- see its own comment) gates the
    // "keep pinned to bottom" effect below, and the onScrolledToBottom effect above, so neither
    // can fire a competing scroll-to-bottom / premature mark-read while this is still deciding;
    // it hands off once done, either way.
    //
    // Keyed on newMessagesBoundary too, not just the conversation UUID -- LaunchedEffect only
    // restarts its coroutine when its key changes, and never re-runs a completed one just
    // because some value it closed over has since changed. On a cold start, this composable can
    // first run before newMessagesBoundary has loaded (see its own comment above): with only the
    // UUID as a key, that first launch would see firstUnreadUuid == null, do nothing, and
    // complete -- and since the UUID never changes, this effect would never run again for this
    // conversation-open even once newMessagesBoundary later resolves to the real boundary a
    // moment after. The corrected value would be computed but never acted on, landing at the
    // bottom regardless. newMessagesBoundary only ever transitions null -> a real value at most
    // once per conversation-open (see its own remember key), so adding it here causes at most one
    // extra relaunch -- exactly the one needed to actually consume the corrected value -- not a
    // recurring one.
    LaunchedEffect(conversation?.getUuid(), newMessagesBoundary) {
        val firstUnreadUuid = newMessagesBoundary?.first
        if (firstUnreadUuid == null && state.messages.value.isEmpty()) {
            // Messages are still loading (async restore). Flipping hasPositioned now would let the
            // onScrolledToBottom effect mark the whole backlog read before the divider boundary is
            // ever computed -- the relaunch (boundary changes) cancels this wait and takes over.
            kotlinx.coroutines.withTimeoutOrNull(2000) {
                snapshotFlow { state.messages.value.isNotEmpty() }.first { it }
            }
        }
        if (firstUnreadUuid != null) {
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
            // Target the divider pill itself (not the message under it -- that one can be the head
            // of a MediaGroup and never match as a plain Msg). Instant scrollToItem, done before
            // hasPositioned flips, so nothing can mark-read / re-pin to the bottom mid-animation.
            // Lazy indices run ahead of items' own by the leading rows (typing bubble / local-time
            // row), and the list can still be settling (history/page loads) right after the first
            // layout, so re-check a few times and only stop once the divider is really on screen.
            var attempts = 0
            while (attempts < 4) {
                val targetIndex =
                    latestItems.value.indexOfFirst { it is ChatItem.NewMessagesPill } +
                        latestLeadingCount.value
                if (targetIndex <= latestLeadingCount.value) break
                val info = listState.layoutInfo
                val target = info.visibleItemsInfo.find { it.index == targetIndex }
                if (target != null && target.offset >= info.viewportStartOffset &&
                    (target.offset + target.size) <= info.viewportEndOffset && attempts > 0
                ) break
                val viewportHeight = info.viewportSize.height
                val offsetPx = if (viewportHeight > 0) -(viewportHeight * 0.7f).toInt() else -800
                listState.scrollToItem(targetIndex, scrollOffset = offsetPx)
                attempts++
                kotlinx.coroutines.delay(120)
            }
        }
        hasPositioned.value = true
    }

    // Keep pinned to the bottom when a genuinely new message arrives, or the typing indicator
    // appears/disappears, while we are (nearly) there. The typing bubble is its own list item
    // (added/removed above), which shifts every real message's index by one — without `isTyping`
    // as a key here, that shift never re-triggers this check, so the indicator can slide in
    // below the visible fold and just sit there unseen until something else happens to scroll.
    // The nonce below is incremented only when a new message identity appears in the newest row;
    // row-key changes from regrouping or a shortened navigation window do not start a scroll.
    val newestItem = fullItems.firstOrNull()
    val newestKey = newestItem?.key
    val currentMessageUuids = fullItems.flatMapTo(linkedSetOf()) { it.messageUuids() }
    val newestMessageUuids = newestItem?.messageUuids().orEmpty()
    // Track message identities, not just the current first row key. Grouping can change a row's
    // key without adding a message, which used to replay both the entrance pop and bottom follow.
    var observedMessageUuids by remember(conversation?.getUuid()) { mutableStateOf<Set<String>?>(null) }
    var poppedNewestRowKeys by remember(conversation?.getUuid()) { mutableStateOf<Set<String>>(emptySet()) }
    var pendingNewestPopKey by remember(conversation?.getUuid()) { mutableStateOf<String?>(null) }
    var newestArrivalNonce by remember(conversation?.getUuid()) { mutableIntStateOf(0) }
    LaunchedEffect(conversation?.getUuid(), currentMessageUuids, newestMessageUuids, rowAnimationsReady, hasMessages) {
        if (!hasMessages) return@LaunchedEffect
        if (!rowAnimationsReady) {
            // Initial restore, navigation jumps and active scrolling can all replace the visible
            // projection. Treat its message identities as the baseline, not as new arrivals.
            observedMessageUuids = currentMessageUuids
            pendingNewestPopKey = null
            return@LaunchedEffect
        }
        val previousMessageUuids = observedMessageUuids
        observedMessageUuids = currentMessageUuids
        if (previousMessageUuids == null) return@LaunchedEffect

        val newlyAddedUuids = currentMessageUuids - previousMessageUuids
        if (newlyAddedUuids.any { it in newestMessageUuids }) {
            // Auto-follow and the pop are tied to a real new message in the newest row, not to
            // a row-key change caused by regrouping, read markers, or a scrolling projection.
            newestArrivalNonce++
            val key = newestKey
            if (key != null && key !in poppedNewestRowKeys) {
                poppedNewestRowKeys = poppedNewestRowKeys + key
                pendingNewestPopKey = key
            }
        }
    }
    val launchIds = state.sendLaunches.flights.map { it.uuid }
    val readyLaunchIds = launchIds.filter { id -> items.any { it.key == id } }
    val draggingMessages by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(launchIds, readyLaunchIds, newestKey, conversation?.getUuid(), draggingMessages, jumping) {
        if (draggingMessages || jumping) {
            state.sendLaunches.clear(keepGeometry = true)
            return@LaunchedEffect
        }
        for (flight in state.sendLaunches.flights.toList()) {
            if (flight.conversation != conversation?.getUuid()) {
                state.sendLaunches.finish(flight)
                continue
            }
            // A rapid second send changes launchIds. Do not reposition the first row again.
            if (flight.prepared) continue
            val current = latestItems.value
            val index = current.indexOfFirst { it.key == flight.uuid }
            // Wait for the message to enter the model. A key-preserving remeasure can
            // leave its row below the keyboard until we scroll, even when we were at the end.
            if (index < 0) continue
            val firstVisible = listState.firstVisibleItemIndex
            val dateRow = if (current.getOrNull(1) is ChatItem.DatePill) 1 else 0
            if (index == 0 && state.requestScrollToUuid.value == null &&
                hasPositioned.value && firstVisible <= latestLeadingCount.value + 1 + dateRow &&
                state.sendLaunches.flights.none { it.splitReserved }) {
                listState.scrollToItem(0)
                androidx.compose.runtime.withFrameNanos { }
            }
            val visible = kotlinx.coroutines.withTimeoutOrNull(300) {
                snapshotFlow { listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == flight.uuid } }
                    .first { it != null }
            }
            if (visible == null) {
                // A history reader keeps their position; sending never forces a long jump.
                state.sendLaunches.finish(flight)
                continue
            }
            val above = index >= 0 && current.subList(index + 1, current.size).any { it is ChatItem.Msg || it is ChatItem.MediaGroup }
            val below = index > 0 && current.subList(0, index).any { it is ChatItem.Msg || it is ChatItem.MediaGroup }
            if (above && below && !flight.splitReserved) {
                val height = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == flight.uuid }?.size ?: visible.size
                // reverseLayout: scrolling positively moves rows down. Native insertion
                // reserves all space above; half a row down splits that space equally.
                listState.scrollBy(SendLaunchMotion.displacement(height.toFloat(), above, below).second)
                flight.splitReserved = true
            }
            androidx.compose.runtime.withFrameNanos { }
            flight.prepared = true
        }
    }
    var previousScheduledCount by remember(conversation?.getUuid()) { mutableIntStateOf(0) }
    LaunchedEffect(scheduledRowCount) {
        val added = scheduledRowCount - previousScheduledCount
        previousScheduledCount = scheduledRowCount
        if (added > 0 && hasPositioned.value && !jumping && state.requestScrollToUuid.value == null &&
            listState.firstVisibleItemIndex <= added && listState.firstVisibleItemScrollOffset == 0
        ) {
            listState.scrollToItem(0)
        }
    }
    LaunchedEffect(newestArrivalNonce, showReplyIndicator) {
        if (state.sendLaunches.flights.isNotEmpty()) return@LaunchedEffect
        // A message that's also the first of a new day inserts *two* leading items — itself and
        // a fresh DatePill right after it — not just one, so the "still near the bottom"
        // tolerance needs to widen by one in that case. Without this, auto-scroll only ever
        // worked for a same-day arrival: the previous newest message's index shifts to 2, not 1,
        // and silently failed the plain `<= 1` check every time a message crossed midnight.
        val extraForDatePill = if (items.getOrNull(1) is ChatItem.DatePill) 1 else 0
        if (!jumping && !draggingMessages && state.requestScrollToUuid.value == null &&
            hasPositioned.value && listState.firstVisibleItemIndex <= latestLeadingCount.value + 1 + extraForDatePill
        ) {
            requestScroll(0, 0f)
        }
    }

    // Auto-advance to the next audio message when one finishes playing naturally. Keyed on
    // `revision` (not Unit) so the closure is re-registered with a fresh `items` every time the
    // list actually changes — `items` is a plain val recomputed per recomposition, so a
    // Unit-keyed effect would only ever capture the very first list and silently go stale for
    // any message that arrived after the screen first composed.
    val context = LocalContext.current
    // Holds the currently in-flight "start next playback" sequence, if any. On short messages,
    // a new completion can fire before the previous sequence's 300ms delay has elapsed —
    // cancelling the old one before starting a new one avoids a stale play() call for a message
    // that isn't the current target anymore.
    var autoAdvanceJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    androidx.compose.runtime.DisposableEffect(revision) {
        AudioPlaybackController.onCompletion = onCompletion@{ completedUuid ->
            val completedIdx = items.indexOfFirst { it is ChatItem.Msg && it.message.getUuid() == completedUuid }
            if (completedIdx < 0) return@onCompletion
            // reverseLayout=true: index 0 is the bottom (newest). Lower index = newer = below.
            val next = items.take(completedIdx)
                .filterIsInstance<ChatItem.Msg>()
                .lastOrNull { it.message.mimeType?.startsWith("audio/") == true || it.message.isRoundVideo() }
            if (next != null) {
                val activity = context as? eu.siacs.conversations.ui.XmppActivity
                val file = try { if (next.message.conversation is DemoConversation) next.message.relativeFilePath?.file() else activity?.xmppConnectionService?.fileBackend?.getFile(next.message) } catch (_: Exception) { null }
                if (file != null && file.exists()) {
                    val nextIdx = items.indexOf(next)
                    autoAdvanceJob?.cancel()
                    autoAdvanceJob = scope.launch {
                        kotlinx.coroutines.delay(300)
                        (context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager)
                            .playSoundEffect(android.media.AudioManager.FX_KEY_CLICK)
                        if (nextIdx >= 0) {
                            // Upper-center, not bottom — goes through the single scroll executor
                            // above so it can't race the pin-to-bottom effect.
                            requestScroll(nextIdx + latestLeadingCount.value, 0.70f)
                        }
                        // Start playback after scroll settles to avoid recomposition racing the animation
                        kotlinx.coroutines.delay(400)
                        val uuid = next.message.getUuid()!!
                        if (!AudioPlaybackController.isPlaying && AudioPlaybackController.roundVideoUuid == null) {
                            if (next.message.isRoundVideo()) {
                                AudioPlaybackController.playRoundVideo(uuid)
                            } else AudioPlaybackController.play(uuid, file)
                        }
                    }
                }
            }
        }
        onDispose { AudioPlaybackController.onCompletion = null }
    }

    var highlightKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlightKey) {
        if (highlightKey != null) {
            kotlinx.coroutines.delay(1500)
            highlightKey = null
        }
    }

    // Scroll to a specific message when requested (e.g. from pinned banner tap, or "Show in
    // chat" in the media viewer). Must also match ChatItem.MediaGroup — a message that's part of
    // a grid tile is never a standalone ChatItem.Msg, so a Msg-only lookup silently finds nothing
    // for the common case of a grouped photo.
    val scrollToUuid = state.requestScrollToUuid.value
    LaunchedEffect(conversation?.getUuid(), scrollToUuid) {
        if (scrollToUuid == null) return@LaunchedEffect
        fun contains(item: ChatItem, uuid: String): Boolean = when (item) {
            is ChatItem.Msg -> item.message.getUuid() == uuid || item.caption?.getUuid() == uuid
            is ChatItem.MediaGroup -> item.messages.any { it.getUuid() == uuid } || item.caption?.getUuid() == uuid
            else -> false
        }
        val target = fullItems.indexOfFirst { contains(it, scrollToUuid) }
        if (target < 0) {
            state.requestScrollToUuid.value = null
            return@LaunchedEffect
        }
        // Only the UI projection is shortened. The conversation model remains complete.
        val originKey = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            it.index == listState.firstVisibleItemIndex && fullItems.any { item -> item.key == it.key }
        }?.key
        val origin = fullItems.indexOfFirst { it.key == originKey }.coerceAtLeast(0)
        val preview = navigationWindowIndices(fullItems.size, origin, target).map { fullItems[it] }
        val compactTarget = preview.indexOfFirst { contains(it, scrollToUuid) }
        val frostJump = rememberLiquidGlassForJump
        if (frostJump) eu.siacs.conversations.ui.glass.GlassPerformance.beginProgrammaticScroll()
        try {
            rowAnimationsReady = false
            navigationEpoch++
            if (frostJump) kotlinx.coroutines.delay(260)
            val compactOrigin = preview.indexOfFirst { it.key == originKey }
            if (compactOrigin >= 0) {
                listState.requestScrollToItem(compactOrigin + latestLeadingCount.value, listState.firstVisibleItemScrollOffset)
            }
            jumpWindow = preview
            // Match item keys, not just counts: a same-size list may still be the old layout.
            snapshotFlow {
                val layout = listState.layoutInfo
                layout.visibleItemsInfo.isNotEmpty() && layout.totalItemsCount == preview.size + latestLeadingCount.value &&
                    layout.visibleItemsInfo.all { row ->
                        row.key == "typing-indicator" || row.key == "local-time-indicator" ||
                            preview.any { it.key == row.key }
                    }
            }.first { it }
            listState.animateScrollToItem(compactTarget + latestLeadingCount.value)
            highlightKey = scrollToUuid
            state.pendingBlink?.takeIf { it.first == scrollToUuid }?.let {
                state.pendingBlink = null
                state.reactionBlink.value = it
                scope.launch {
                    kotlinx.coroutines.delay(1100)
                    if (state.reactionBlink.value == it) state.reactionBlink.value = null
                }
            }
        } finally {
            // Restore the full list at the same visible key and pixel offset, in the same layout
            // pass as the swap. Otherwise the compact index can briefly select an unrelated row.
            val anchorKey = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                it.index == listState.firstVisibleItemIndex
            }?.key
            val fullIndex = fullItems.indexOfFirst { it.key == anchorKey }
            if (fullIndex >= 0) {
                listState.requestScrollToItem(fullIndex + latestLeadingCount.value, listState.firstVisibleItemScrollOffset)
            }
            jumpWindow = null
            if (state.requestScrollToUuid.value == scrollToUuid) state.requestScrollToUuid.value = null
            if (frostJump) eu.siacs.conversations.ui.glass.GlassPerformance.endProgrammaticScroll()
        }
    }

    // Resolves the message a reply refers to, by stanza id or uuid.
    val resolveReply: (Message) -> Pair<Message, String?>? =
        remember(revision) {
            { reply ->
                val history = state.messages.value
                val id = reply.repliedTo
                if (id != null) {
                    history.lastOrNull { m -> id == m.serverMsgId || id == m.getUuid() || id == m.remoteMsgId }
                        ?.let { it to null }
                } else {
                    eu.siacs.conversations.utils.MessageUtils.resolveLegacyReply(reply, history)
                        ?.let { it.original to it.answer }
                }
            }
        }

    val onReplyCardClick: (Message) -> Unit = { original ->
        val key = original.getUuid() ?: ""
        val index = items.indexOfFirst { it.key == key }
        if (index >= 0) {
            highlightKey = key
            scope.launch { listState.flyToItem(index + latestLeadingCount.value) }
        }
    }

    Box(modifier = modifier) {
        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = Modifier.fillMaxSize().nestedScroll(flingTracker),
            // The stock stretch would fight the rubber band for the same gesture.
            overscrollEffect =
                if (experimentalAnimations) null
                else androidx.compose.foundation.rememberOverscrollEffect(),
            contentPadding =
                androidx.compose.foundation.layout.PaddingValues(top = 8.dp + topInset, bottom = 8.dp + bottomInset),
        ) {
            // EXPERIMENTAL_ANIMATIONS: every row lifts by the shared rubber band, scaled by how far
            // it sits from the bottom (rubberOffsetFactor), so neighbours separate like a stretched
            // elastic instead of the list sliding as one block. `position` counts the typing bubble
            // and the local-time row, which sit below the first message.
            val localTime = localTimeForContact
            val hasLocalTime = localTime != null && conversation != null
            val rowsBelowMessages = scheduledRowCount + (if (showReplyIndicator) 1 else 0) + (if (hasLocalTime) 1 else 0)
            fun lift(position: Int): Modifier =
                if (experimentalAnimations) Modifier.rubberLift(state.rubber, position) else Modifier
            itemsIndexed(scheduled, key = { _, item -> "scheduled-${item.id}" }) { index, item ->
                ScheduledMessageBubble(item, modifier = lift(index))
            }
            if (showReplyIndicator) {
                item(key = "typing-indicator") {
                    when {
                        visibleActivity != null -> ActivityBubble(visibleActivity, Modifier.animateItem().then(lift(scheduledRowCount)))
                        isTyping || peerReplyStatus == null -> TypingBubble(modifier = Modifier.animateItem().then(lift(scheduledRowCount)))
                        else -> Row(Modifier.animateItem().then(lift(scheduledRowCount)).padding(horizontal = 16.dp, vertical = 6.dp)) {
                            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                ReplyStatusText(peerReplyStatus.code, Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
            }
            if (localTime != null && conversation != null) {
                item(key = "local-time-indicator") {
                    LocalTimeForContactRow(
                        zonedDateTime = localTime,
                        contactName = conversation.getName()?.toString() ?: "",
                        modifier = Modifier.animateItem().then(lift(scheduledRowCount + if (showReplyIndicator) 1 else 0)),
                    )
                }
            }
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                // All three animateItem specs used to be null unconditionally, to prevent
                // intermittent blank bubbles: LinkifiedMessageText used to render message text via
                // an AndroidView-hosted TextView, whose embedded View wasn't through Android's
                // measure/layout pass yet during the same frames animateItem()'s placement spring
                // or enter-fade ran — a VSYNC race that could leave a bubble blank for a frame.
                // LinkifiedMessageText has since been rewritten onto BasicText (pure Compose, see
                // its own definition) -- that race no longer exists for ordinary text/photo/
                // grouped-tile messages, so they get real placement/fade animation again (delete
                // sliding a bubble out and the rest of the list smoothly closing the gap needs
                // exactly this).
                //
                // The one place a comparable AndroidView still exists is MediaThumbnailBubble's
                // TextureView (a live local preview while a video is actively uploading, not shown
                // once sent/received) -- still narrowly guarded here, same reasoning as before, but
                // scoped to just that condition instead of every message in the list.
                val riskyVideoUpload = item is ChatItem.Msg &&
                    item.message.mimeType?.startsWith("video/") == true &&
                    item.message.transferable?.getStatus() == eu.siacs.conversations.entities.Transferable.STATUS_UPLOADING
                val arrivingStatus = handoff?.takeIf {
                    item is ChatItem.Msg && item.message.getUuid() == it.first ||
                        item is ChatItem.MediaGroup && item.messages.any { message -> message.getUuid() == it.first }
                }?.second
                val baseItemModifier = if (arrivingStatus != null || riskyVideoUpload || jumping || listScrolling || !rowAnimationsReady || state.requestScrollToUuid.value != null || state.sendLaunches.flights.isNotEmpty()) {
                    Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
                } else {
                    Modifier.animateItem()
                }
                val itemModifier = baseItemModifier.then(lift(rowsBelowMessages + index))
                    .then(launchRowModifier(state.sendLaunches, item.key))
                when (item) {
                    is ChatItem.DatePill ->
                        DatePill(timestamp = item.timestamp, modifier = itemModifier)
                    is ChatItem.NewMessagesPill ->
                        NewMessagesPill(count = item.count, modifier = itemModifier)
                    is ChatItem.Msg -> ActivityMessageHandoff(item.key, arrivingStatus, itemModifier) { rowModifier ->
                        MessageRow(
                            item = item,
                            legacyMessageLayout = legacyMessageLayout,
                            isNewest = !jumping && index == 0 && item.key == pendingNewestPopKey,
                            onNewestPopStarted = { key ->
                                if (pendingNewestPopKey == key) pendingNewestPopKey = null
                            },
                            highlighted = item.key == highlightKey,
                            isBeingEdited = state.correcting.value?.getUuid() == item.message.getUuid()
                                    || state.remoteEditingIds.value.contains(item.message.getUuid()),
                            revision = revision,
                            listener = listener,
                            onLongPress = onLongPress,
                            resolveReply = resolveReply,
                            onReplyCardClick = onReplyCardClick,
                            selectionActive = selectedUuids.isNotEmpty(),
                            selected = selectedUuids.contains(item.message.getUuid()),
                            onToggleSelected = {
                                item.message.getUuid()?.let { uuid -> onToggleSelected(uuid) }
                            },
                            isPendingRemoval = state.pendingRemovalUuids.contains(item.message.getUuid()),
                            launches = state.sendLaunches,
                            modifier = rowModifier,
                        )
                    }
                    is ChatItem.MediaGroup -> ActivityMessageHandoff(item.key, arrivingStatus, itemModifier) { rowModifier ->
                        val groupUuids = item.messages.mapNotNull { it.getUuid() }
                        MediaGroupRow(
                            item = item,
                            legacyMessageLayout = legacyMessageLayout,
                            revision = revision,
                            highlighted = highlightKey != null && groupUuids.contains(highlightKey),
                            listener = listener,
                            onLongPressCell = { tapped, messages, isOverflowCell -> onLongPressGroupCell(tapped, messages, isOverflowCell) },
                            onOpenSelector = onOpenSelector,
                            selectionActive = selectedUuids.isNotEmpty(),
                            selectedUuids = selectedUuids,
                            selected = groupUuids.isNotEmpty() && groupUuids.all { selectedUuids.contains(it) },
                            onToggleSelected = {
                                val allSelected = groupUuids.all { selectedUuids.contains(it) }
                                groupUuids.forEach { uuid ->
                                    val isSelected = selectedUuids.contains(uuid)
                                    if (allSelected == isSelected) onToggleSelected(uuid)
                                }
                            },
                            onToggleSingle = onToggleSelected,
                            modifier = rowModifier,
                        )
                    }
                }
            }
        }

        // ── New reactions ──
        // Remember which received reactions each message already had; a message that gains one
        // later (not on first sight, so paging in old history does not count) is "pending".
        val knownReactions = remember { HashMap<String, Set<String>>() }
        fun itemIndexOf(uuid: String): Int =
            items.indexOfFirst {
                when (it) {
                    is ChatItem.Msg -> it.message.getUuid() == uuid || it.caption?.getUuid() == uuid
                    is ChatItem.MediaGroup -> it.messages.any { m -> m.getUuid() == uuid } || it.caption?.getUuid() == uuid
                    else -> false
                }
            }
        fun isOnScreen(uuid: String): Boolean {
            val idx = itemIndexOf(uuid)
            val visible = listState.layoutInfo.visibleItemsInfo.map { it.index - latestLeadingCount.value }
            return idx >= 0 && visible.isNotEmpty() && idx in visible.min()..visible.max()
        }
        LaunchedEffect(revision) {
            for (m in state.messages.value) {
                val uuid = m.getUuid() ?: continue
                val now =
                    m.reactions.filter { it.received }
                        .map { it.normalizedReaction() + "|" + (it.trueJid ?: it.from ?: it.occupantId) }
                        .toSet()
                val before = knownReactions.put(uuid, now)
                if (before == null || before.containsAll(now)) continue
                val fresh = (now - before).map { it.substringBefore('|') }.toSet()
                // Already in view: nothing to point at.
                if (isOnScreen(uuid)) continue
                state.pendingReactions[uuid] = (state.pendingReactions[uuid] ?: emptySet()) + fresh
            }
        }
        // Only a manual scroll acknowledges other alerts revealed by a reaction jump.
        var preserveReactionQueue by remember(conversation?.getUuid()) { mutableStateOf(false) }
        LaunchedEffect(conversation?.getUuid()) {
            snapshotFlow {
                Triple(listState.layoutInfo.visibleItemsInfo.size, listState.firstVisibleItemIndex, draggingMessages)
            }.collect { (_, _, dragging) ->
                if (dragging) preserveReactionQueue = false
                if (!preserveReactionQueue && state.requestScrollToUuid.value == null) {
                    state.pendingReactions.keys.toList().forEach { if (isOnScreen(it)) state.pendingReactions.remove(it) }
                }
            }
        }
        val hasPendingReactions = state.pendingReactions.isNotEmpty()
        fun handleNearestReaction(scroll: Boolean) {
            val leading = latestLeadingCount.value
            val visible = listState.layoutInfo.visibleItemsInfo.map { it.index - leading }
            val first = visible.minOrNull() ?: return
            val last = visible.maxOrNull() ?: return
            val uuid = state.pendingReactions.keys
                .mapNotNull { id -> itemIndexOf(id).takeIf { it >= 0 }?.let { id to it } }
                .minByOrNull { (_, index) -> when {
                    index < first -> first - index
                    index > last -> index - last
                    else -> 0
                } }?.first ?: return
            val emojis = state.pendingReactions.remove(uuid).orEmpty()
            if (scroll) {
                preserveReactionQueue = true
                state.pendingBlink = uuid to emojis
                state.requestScrollToUuid.value = uuid
            }
        }
        val reactionAction = state.reactionHelpAction.value
        LaunchedEffect(reactionAction) {
            if (reactionAction != null) {
                state.reactionHelpAction.value = null
                handleNearestReaction(scroll = reactionAction == ReactionHelpAction.SCROLL)
            }
        }
        val showScrollToBottom by
            remember { androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemIndex > 2 } }
        // A message of mine that failed and was sent again automatically keeps its original
        // place in the chat -- above newer messages, easy to miss. While it is off screen the
        // button turns into an "!" that explains it (and takes you there) instead of just
        // scrolling down.
        val resentUuid: String? =
            remember(revision) {
                state.messages.value
                    .lastOrNull {
                        it.autoResent &&
                            !it.autoResentAcknowledged &&
                            (it.status == Message.STATUS_SEND ||
                                it.status == Message.STATUS_SEND_RECEIVED ||
                                it.status == Message.STATUS_SEND_DISPLAYED)
                    }
                    ?.getUuid()
            }
        val resentOffScreen by
            remember(resentUuid) {
                androidx.compose.runtime.derivedStateOf {
                    if (resentUuid == null) {
                        false
                    } else {
                        val idx =
                            items.indexOfFirst {
                                when (it) {
                                    is ChatItem.Msg -> it.message.getUuid() == resentUuid || it.caption?.getUuid() == resentUuid
                                    is ChatItem.MediaGroup ->
                                        it.messages.any { m -> m.getUuid() == resentUuid } || it.caption?.getUuid() == resentUuid
                                    else -> false
                                }
                            }
                        val visible =
                            listState.layoutInfo.visibleItemsInfo.map {
                                it.index - latestLeadingCount.value
                            }
                        idx >= 0 && (visible.isEmpty() || idx !in visible.min()..visible.max())
                    }
                }
            }
        val resentMode = resentUuid != null && resentOffScreen
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(bottom = bottomInset),
        ) {
            AnimatedVisibility(
                visible = hasPendingReactions && !state.reactionHelpVisible.value && !state.resentCardVisible.value,
                enter = scaleIn(),
                exit = scaleOut(),
            ) {
                Box(Modifier.sharedBounds(
                    rememberSharedContentState("reaction_jump_help"),
                    animatedVisibilityScope = this@AnimatedVisibility,
                    boundsTransform = androidx.compose.animation.BoundsTransform { _, _ ->
                        spring(stiffness = 380f, dampingRatio = 0.8f)
                    },
                )) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shadowElevation = 4.dp,
                    ) {
                        Box(
                            Modifier.size(48.dp).combinedClickable(
                                role = androidx.compose.ui.semantics.Role.Button,
                                onClick = { handleNearestReaction(scroll = true) },
                                onLongClickLabel = stringResource(R.string.reaction_jump_help_title),
                                onLongClick = { state.reactionHelpVisible.value = true },
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_favorite_24dp),
                                stringResource(R.string.reaction_jump_button))
                        }
                    }
                    ReactionJumpBadge(state.pendingReactions.size.takeIf { it > 1 } ?: 0,
                        Modifier.align(Alignment.TopEnd))
                }
            }
            AnimatedVisibility(
                visible = (showScrollToBottom || resentMode) && !state.resentCardVisible.value,
                enter = scaleIn(),
                exit = scaleOut(),
            ) {
                Box(
                    modifier =
                        if (resentMode) {
                            // Source of the container transform into the explanation card.
                            Modifier.sharedBounds(
                                rememberSharedContentState("resent_card"),
                                animatedVisibilityScope = this@AnimatedVisibility,
                                enter = fadeIn(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                                exit = fadeOut(spring(stiffness = 1600f, dampingRatio = 1.0f)),
                                boundsTransform = androidx.compose.animation.BoundsTransform { _, _ ->
                                    spring(stiffness = 380f, dampingRatio = 0.8f)
                                },
                                resizeMode =
                                    androidx.compose.animation.SharedTransitionScope.ResizeMode
                                        .RemeasureToBounds,
                            )
                        } else {
                            Modifier
                        }
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            if (resentMode) {
                                state.resentCardVisible.value = true
                                return@SmallFloatingActionButton
                            }
                            // Cleared so the fling detector doesn't also fire on arrival with a stale
                            // speed; the band is triggered explicitly once the scroll has landed.
                            flingSpeed[0] = 0f
                            preserveReactionQueue = false
                            state.messages.value.lastOrNull()?.getUuid()?.let {
                                state.requestScrollToUuid.value = it
                            }
                        },
                        containerColor =
                            if (resentMode) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Icon(
                            painter =
                                painterResource(
                                    if (resentMode) R.drawable.ic_error_24dp
                                    else R.drawable.ic_keyboard_double_arrow_down_24dp
                                ),
                            contentDescription = null,
                            tint =
                                if (resentMode) MaterialTheme.colorScheme.onTertiaryContainer
                                else androidx.compose.material3.LocalContentColor.current,
                        )
                    }
                    if (!resentMode) ReactionJumpBadge(state.unreadCount.intValue, Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

@Composable
private fun ReactionJumpBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(18.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/**
 * Explains why a message of the user's sits above newer ones: it failed to send at first and was
 * sent again automatically, keeping its original place. Hero icon in a neutral (not error) tone,
 * one highlighted "Got it" that closes the card and takes the user to that message.
 */
@Composable
private fun ChatNoticeCard(
    onGotIt: () -> Unit,
    modifier: Modifier = Modifier,
    title: Int = R.string.resent_card_title,
    body: Int = R.string.resent_card_text,
    icon: Int = R.drawable.ic_error_24dp,
    primary: Boolean = false,
    actions: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier.padding(horizontal = 24.dp).fillMaxWidth()
            // Consume touches so tapping inside the card doesn't dismiss it.
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) {},
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = if (primary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = if (primary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            if (actions != null) actions() else androidx.compose.material3.Button(
                onClick = onGotIt,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(stringResource(R.string.resent_card_got_it))
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReactionHelpButtons(onClose: () -> Unit, onAction: (ReactionHelpAction) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
    ) {
        androidx.compose.material3.TextButton(
            onClick = onClose,
            shapes = androidx.compose.material3.ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.reaction_jump_close)) }
        androidx.compose.material3.FilledTonalButton(
            onClick = { onAction(ReactionHelpAction.DISMISS) },
            shapes = androidx.compose.material3.ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.reaction_jump_dismiss)) }
        androidx.compose.material3.Button(
            onClick = { onAction(ReactionHelpAction.SCROLL) },
            shapes = androidx.compose.material3.ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.reaction_jump_scroll)) }
    }
}

@Composable
private fun TypingBubble(modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier.fillMaxWidth().padding(start = 12.dp - TAIL_WIDTH, top = 6.dp, bottom = 1.dp)
    ) {
        Surface(
            shape =
                rememberBubbleShape(firstOfGroup = true, lastOfGroup = true, outgoing = false),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            val transition = rememberInfiniteTransition(label = "typing")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier.padding(
                        start = 16.dp + TAIL_WIDTH,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = 14.dp,
                    ),
            ) {
                repeat(3) { index ->
                    val alpha by
                        transition.animateFloat(
                            initialValue = 0.25f,
                            targetValue = 1f,
                            animationSpec =
                                infiniteRepeatable(
                                    animation =
                                        tween(
                                            durationMillis = 600,
                                            delayMillis = index * 200,
                                            easing = LinearEasing,
                                        ),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                            label = "dot$index",
                        )
                    Box(
                        modifier =
                            Modifier.padding(horizontal = 2.dp)
                                .size(7.dp)
                                .graphicsLayer { this.alpha = alpha }
                                .background(
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                    CircleShape,
                                )
                    )
                }
            }
        }
    }
}

private data class PendingActivityHandoff(
    val activity: ActivityStatusManager.Status,
    val previousUuid: String?,
    val previousTimestamp: Long,
)

private fun ActivityStatusManager.Type.canHandOff() = isUpload() ||
    this == ActivityStatusManager.Type.RECORDING_AUDIO || this == ActivityStatusManager.Type.RECORDING_VIDEO

private fun ActivityStatusManager.Type.matchesIncoming(message: Message?): Boolean {
    if (message?.isFileOrImage != true) return false
    val category = message.mimeType?.substringBefore('/')
    return when (this) {
        ActivityStatusManager.Type.UPLOADING_AUDIO, ActivityStatusManager.Type.RECORDING_AUDIO -> category == "audio"
        ActivityStatusManager.Type.UPLOADING_VIDEO, ActivityStatusManager.Type.RECORDING_VIDEO -> category == "video"
        ActivityStatusManager.Type.UPLOADING_PHOTO -> category == "image"
        ActivityStatusManager.Type.UPLOADING_FILE -> category !in setOf("audio", "video", "image")
        else -> false
    }
}

@Composable
private fun ActivityMessageHandoff(
    key: String,
    activity: ActivityStatusManager.Status?,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val startingActivity = remember(key) { activity }
    if (startingActivity == null) {
        content(modifier)
        return
    }
    var showMessage by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { showMessage = true }
    AnimatedContent(
        targetState = showMessage,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInHorizontally { -minOf(it / 8, 48) })
                .togetherWith(fadeOut(tween(160)) + slideOutHorizontally { minOf(it / 8, 48) })
                .using(SizeTransform(clip = true) { _, _ -> tween(260) })
        },
        label = "activity_to_message",
    ) { ready ->
        if (ready) content(Modifier) else ActivityBubble(startingActivity)
    }
}

/**
 * One compact, non-interactive recipient-side slot for all transient rich activities. The media
 * icon carries the meaning; only an upload spends horizontal room on the progress wave.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActivityBubble(activity: ActivityStatusManager.Status, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 12.dp - TAIL_WIDTH, top = 6.dp, bottom = 1.dp),
    ) {
        Surface(
            shape = rememberBubbleShape(firstOfGroup = true, lastOfGroup = true, outgoing = false),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp + TAIL_WIDTH, end = 16.dp, top = 12.dp, bottom = 12.dp),
            ) {
                // Keep the status in one stable slot. Changing recording/picking/uploading does
                // not insert a second row: the contents crossfade and slide inside this bubble.
                AnimatedContent(
                    targetState = activity.type,
                    transitionSpec = {
                        // Content leaving always travels right and fades out; replacement content
                        // enters from the right and fades in. AnimateContentSize below resizes the
                        // outer surface alongside this transition.
                        (fadeIn(tween(220)) + slideInHorizontally { -it / 3 }) togetherWith
                            (fadeOut(tween(170)) + slideOutHorizontally { it / 3 }) using
                            SizeTransform(clip = false) { _, _ -> tween(260) }
                    },
                    label = "activityStatusContent",
                ) { target ->
                    val type = target
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Use the exact rounded vector used by the rest of Impulse. Keeping it in
                        // a fixed 24dp box avoids the old canvas transform's device-dependent
                        // offset and clipping.
                        if (type == ActivityStatusManager.Type.RECORDING_AUDIO) {
                            AnimatedRecordingMicrophone(tint = tint, size = 24.dp)
                        } else {
                            Icon(
                                painter = painterResource(activityIcon(type)),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        if (type.isUpload()) {
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                painter = painterResource(activityMediaIcon(type)),
                                contentDescription = null,
                                tint = tint.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            val targetProgress = (activity.progress ?: 0).coerceIn(0, 100) / 100f
                            // Network reports arrive in deliberately coarse steps. Ease between
                            // the real values so the wave never snaps, while keeping the endpoint
                            // honest.
                            val progress by animateFloatAsState(
                                targetValue = targetProgress,
                                animationSpec = tween(durationMillis = 420),
                                label = "activityUploadProgress",
                            )
                            LinearWavyProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.width(112.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = tint.copy(alpha = 0.18f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ActivityStatusManager.Type.isUpload(): Boolean = when (this) {
    ActivityStatusManager.Type.UPLOADING_AUDIO,
    ActivityStatusManager.Type.UPLOADING_PHOTO,
    ActivityStatusManager.Type.UPLOADING_VIDEO,
    ActivityStatusManager.Type.UPLOADING_FILE -> true
    else -> false
}

private fun activityIcon(type: ActivityStatusManager.Type): Int = when (type) {
    ActivityStatusManager.Type.RECORDING_VIDEO -> R.drawable.ic_videocam_24dp
    ActivityStatusManager.Type.ATTACHMENT_MENU -> R.drawable.ic_attach_file_24dp
    ActivityStatusManager.Type.CHOOSING_REPLY_STATUS -> R.drawable.ic_schedule_24dp
    ActivityStatusManager.Type.CHOOSING_MEDIA -> R.drawable.ic_image_24dp
    ActivityStatusManager.Type.CHOOSING_FILE -> R.drawable.ic_attach_file_24dp
    ActivityStatusManager.Type.CHOOSING_LOCATION -> R.drawable.ic_location_pin_24dp
    ActivityStatusManager.Type.CHOOSING_CONTACT -> R.drawable.ic_contacts_24dp
    ActivityStatusManager.Type.UPLOADING_AUDIO,
    ActivityStatusManager.Type.UPLOADING_PHOTO,
    ActivityStatusManager.Type.UPLOADING_VIDEO,
    ActivityStatusManager.Type.UPLOADING_FILE -> R.drawable.ic_upload_24dp
    ActivityStatusManager.Type.RECORDING_AUDIO -> R.drawable.ic_mic_24dp
    ActivityStatusManager.Type.CLEAR -> R.drawable.ic_mic_24dp
}

private fun activityMediaIcon(type: ActivityStatusManager.Type): Int = when (type) {
    ActivityStatusManager.Type.UPLOADING_AUDIO -> R.drawable.ic_mic_24dp
    ActivityStatusManager.Type.UPLOADING_PHOTO -> R.drawable.ic_image_24dp
    ActivityStatusManager.Type.UPLOADING_VIDEO -> R.drawable.ic_videocam_24dp
    ActivityStatusManager.Type.UPLOADING_FILE -> R.drawable.ic_attach_file_24dp
    else -> R.drawable.ic_attach_file_24dp
}

// Deliberately plain — no Surface/bubble shape, unlike DatePill/NewMessagesPill/TypingBubble.
// Just an icon and a line of text, same visual weight as a subtitle rather than a message.
@Composable
private fun LocalTimeForContactRow(
    zonedDateTime: java.time.ZonedDateTime,
    contactName: String,
    modifier: Modifier = Modifier,
) {
    val timeText =
        remember(zonedDateTime) {
            zonedDateTime.toLocalTime().truncatedTo(java.time.temporal.ChronoUnit.MINUTES).toString()
        }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_schedule_24dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.its_time_for_contact_compose, timeText, contactName),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun formatDatePill(
    context: android.content.Context,
    timestamp: Long,
    showWeekday: Boolean = false,
): String {
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().also { it.timeInMillis = timestamp }
    fun sameDay(first: java.util.Calendar, second: java.util.Calendar): Boolean =
        first.get(java.util.Calendar.YEAR) == second.get(java.util.Calendar.YEAR) &&
            first.get(java.util.Calendar.DAY_OF_YEAR) == second.get(java.util.Calendar.DAY_OF_YEAR)

    if (sameDay(now, then)) return context.getString(R.string.today)
    val yesterday = (now.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(yesterday, then)) return context.getString(R.string.yesterday)

    val yearFlag = if (then.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR)) {
        DateUtils.FORMAT_NO_YEAR
    } else {
        DateUtils.FORMAT_SHOW_YEAR
    }
    val weekdayFlag = if (showWeekday) DateUtils.FORMAT_SHOW_WEEKDAY else 0
    return DateUtils.formatDateTime(context, timestamp, DateUtils.FORMAT_SHOW_DATE or yearFlag or weekdayFlag)
}

@Composable
private fun DatePill(timestamp: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val label = formatDatePill(context, timestamp, AppearanceState.showDateLabelWeekday)
    Box(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

// Same visual language as DatePill (same shape/color/text style) — this just marks where the
// unread run started instead of a date boundary, and unlike DatePill it doesn't stay forever:
// it fades out on its own after a few seconds once the user has had a chance to notice it.
@Composable
private fun NewMessagesPill(count: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(5000)
        visible = false
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = context.resources.getQuantityString(R.plurals.new_messages_pill, count, count),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private val CORNER_LARGE: Dp = 20.dp
private val CORNER_SMALL: Dp = 5.dp
private val TAIL_WIDTH: Dp = 8.dp

// With an avatar the row cannot move to accommodate the tail. Split that space evenly across
// grouped rows so their content edges stay aligned and the avatar keeps its position.
private fun avatarTailAlignment(lastOfGroup: Boolean, atEnd: Boolean): Dp {
    val shift = if (lastOfGroup) -TAIL_WIDTH / 2 else TAIL_WIDTH / 2
    return if (atEnd) -shift else shift
}
// Window for the non-consuming double-tap-for-reaction watcher in MessageRow -- matches the
// platform's own ViewConfiguration.getDoubleTapTimeout() ballpark (typically ~300ms).
private const val DOUBLE_TAP_TIMEOUT_MS = 300L
private val TAIL_HEIGHT: Dp = 14.dp

/**
 * Bubble shape. Middle-of-group bubbles are plain rounded rects; the last bubble of a group
 * carries a small curled tail at its bottom corner on the sender's side. The tail occupies
 * [TAIL_WIDTH] inside the layout bounds, so callers compensate row padding and content padding
 * on that side to keep bubble bodies aligned within the group.
 */
@Composable
internal fun rememberBubbleShape(
    firstOfGroup: Boolean,
    lastOfGroup: Boolean,
    outgoing: Boolean,
): androidx.compose.ui.graphics.Shape {
    val density = LocalDensity.current
    return remember(firstOfGroup, lastOfGroup, outgoing, density) {
        val top = if (firstOfGroup) CORNER_LARGE else CORNER_SMALL
        if (!lastOfGroup) {
            if (outgoing) {
                RoundedCornerShape(
                    topStart = CORNER_LARGE,
                    topEnd = top,
                    bottomStart = CORNER_LARGE,
                    bottomEnd = CORNER_SMALL,
                )
            } else {
                RoundedCornerShape(
                    topStart = top,
                    topEnd = CORNER_LARGE,
                    bottomStart = CORNER_SMALL,
                    bottomEnd = CORNER_LARGE,
                )
            }
        } else {
            with(density) {
                bubbleTailShape(
                    outgoing = outgoing,
                    groupTopCorner = top.toPx(),
                    largeCorner = CORNER_LARGE.toPx(),
                    tailWidth = TAIL_WIDTH.toPx(),
                    tailHeight = TAIL_HEIGHT.toPx(),
                )
            }
        }
    }
}

internal fun bubbleTailShape(
    outgoing: Boolean,
    groupTopCorner: Float,
    largeCorner: Float,
    tailWidth: Float,
    tailHeight: Float,
): androidx.compose.ui.graphics.Shape =
    androidx.compose.foundation.shape.GenericShape { size, layoutDirection ->
        val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
        val tailOnRight = outgoing != rtl
        val tipR = tailWidth * 0.5f
        val h = size.height
        // Draw the entire bubble+tail outline as one continuous clockwise path so there
        // is no subpath junction at the 0-dp corner where the tail meets the bubble body.
        if (tailOnRight) {
            val right = size.width - tailWidth
            moveTo(largeCorner, 0f)
            lineTo(right - groupTopCorner, 0f)
            arcTo(androidx.compose.ui.geometry.Rect(right - 2 * groupTopCorner, 0f, right, 2 * groupTopCorner), 270f, 90f, false)
            lineTo(right, h - tailHeight)
            cubicTo(right, h - tailHeight * 0.3f, size.width, h - tipR * 2f, size.width, h - tipR)
            arcTo(androidx.compose.ui.geometry.Rect(size.width - tipR * 2, h - tipR * 2, size.width, h), 0f, 90f, false)
            lineTo(right, h)
            lineTo(largeCorner, h)
            arcTo(androidx.compose.ui.geometry.Rect(0f, h - 2 * largeCorner, 2 * largeCorner, h), 90f, 90f, false)
            lineTo(0f, largeCorner)
            arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, 2 * largeCorner, 2 * largeCorner), 180f, 90f, false)
        } else {
            val left = tailWidth
            moveTo(left + groupTopCorner, 0f)
            lineTo(size.width - largeCorner, 0f)
            arcTo(androidx.compose.ui.geometry.Rect(size.width - 2 * largeCorner, 0f, size.width, 2 * largeCorner), 270f, 90f, false)
            lineTo(size.width, h - largeCorner)
            arcTo(androidx.compose.ui.geometry.Rect(size.width - 2 * largeCorner, h - 2 * largeCorner, size.width, h), 0f, 90f, false)
            lineTo(left, h)
            lineTo(tipR, h)
            arcTo(androidx.compose.ui.geometry.Rect(0f, h - 2 * tipR, 2 * tipR, h), 90f, 90f, false)
            cubicTo(0f, h - tipR * 2f, left, h - tailHeight * 0.3f, left, h - tailHeight)
            lineTo(left, groupTopCorner)
            arcTo(androidx.compose.ui.geometry.Rect(left, 0f, left + 2 * groupTopCorner, 2 * groupTopCorner), 180f, 90f, false)
        }
        close()
    }

/** Disables ripple for every interactive element inside a message row -- the audio player's
 * Material3 Slider (its default SliderDefaults.Thumb draws a ripple/state-layer via the ambient
 * LocalIndication, whose touch target extends past the visible thumb, close enough to the
 * duration text next to it to read as "the time has a ripple") and the play/pause and download
 * IconButtons all pick this up automatically since they don't specify their own indication.
 * Matches this app's existing no-ripple design for message rows (the row's own combinedClickable
 * already passes indication = null) -- this just extends the same choice to everything else
 * inside, in one place, instead of hunting down and patching each control individually. */
private object NoRippleIndicationNodeFactory : androidx.compose.foundation.IndicationNodeFactory {
    // A fresh node per call -- Modifier.Node instances are tied to one attachment point each
    // (onAttach/onDetach lifecycle), so sharing a single instance across every interactive
    // element in every message row would be incorrect, not just wasteful.
    override fun create(
        interactionSource: androidx.compose.foundation.interaction.InteractionSource
    ): androidx.compose.ui.node.DelegatableNode =
        object : Modifier.Node(), androidx.compose.ui.node.DrawModifierNode {
            override fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.draw() {
                drawContent()
            }
        }

    // IndicationNodeFactory declares these as abstract members (indication factories are compared
    // e.g. when CompositionLocalProvider decides whether to recompose) -- a plain `object` gets
    // default identity-based equals/hashCode from Kotlin, but the interface still requires an
    // explicit override to count as implemented. Since this is a singleton object, identity
    // equality is exactly the right behavior anyway.
    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MessageRow(
    item: ChatItem.Msg,
    legacyMessageLayout: Boolean,
    isNewest: Boolean,
    onNewestPopStarted: (String) -> Unit,
    highlighted: Boolean,
    isBeingEdited: Boolean,
    // Message objects mutate internally (status, transfer progress); passing the revision
    // counter down defeats Compose skipping so bubbles re-render on every conversation update.
    revision: Int,
    listener: ConversationScreenListener,
    onLongPress: (Message) -> Unit,
    resolveReply: (Message) -> Pair<Message, String?>?,
    onReplyCardClick: (Message) -> Unit,
    selectionActive: Boolean,
    selected: Boolean,
    onToggleSelected: () -> Unit,
    // True while this message is mid-delete -- see ConversationScreen's animatedDelete(). Drives
    // the slide-out+collapse exit below; the message is still genuinely in state.messages for the
    // whole animation (the real retraction/local-delete call is deliberately deferred), it's just
    // rendered as gone.
    isPendingRemoval: Boolean = false,
    launches: SendLaunchState? = null,
    modifier: Modifier = Modifier,
) {
    // Reactions intentionally overlap the bubble in every alignment. Deriving this lift from
    // horizontal overlap with the footer made outgoing reactions move down when they lined up
    // with the timestamp, leaving a visible gap below the bubble.
    val reactionLift = 12.dp
    val message = item.message
    val outgoing = message.status != Message.STATUS_RECEIVED
    val isGroupChat = message.getConversation().getMode() == Conversational.MODE_MULTI
    val atEnd = outgoing && !AppearanceState.alignStart
    val showAvatarSlot = !outgoing && (if (isGroupChat) AppearanceState.groupIncomingAvatars else AppearanceState.avatars11)
    val showOwnAvatar = outgoing && !AppearanceState.alignStart &&
        (if (isGroupChat) AppearanceState.groupOutgoingAvatars else AppearanceState.accountAvatars)

    // Consumed exactly once per fresh row instance -- a correction reassigns this very message's
    // own uuid (see Message.pendingMorphFromBody's own doc comment), so item.key already changed
    // by the time this row exists; remember(item.key) firing only on a genuinely new key is what
    // makes this a one-shot read instead of replaying the morph on every recomposition or when
    // scrolling this row back into view later.
    val morphFromBody = remember(item.key) {
        val pending = message.pendingMorphFromBody
        message.pendingMorphFromBody = null
        pending
    }

    // Expressive "pop": the newest message springs in.
    val launching = launches?.contains(item.key) == true
    var launched by remember(item.key) { mutableStateOf(launching) }
    androidx.compose.runtime.SideEffect { if (launching) launched = true }
    // Keep the one-shot request local after consuming it in the parent. LazyColumn can dispose a
    // row as it crosses the viewport edge; if the parent waited for animation completion to clear
    // the request, that row would re-enter at 80% and replay the spring on every scroll pass.
    var newestPopRequested by remember(item.key) { mutableStateOf(isNewest) }
    var newestPopStarted by remember(item.key) { mutableStateOf(false) }
    LaunchedEffect(isNewest) {
        if (isNewest && !newestPopStarted) newestPopRequested = true
    }
    val pop = remember(item.key) { Animatable(if (isNewest && !AppearanceState.noMotion && !launching) 0.8f else 1f) }
    LaunchedEffect(item.key, newestPopRequested, AppearanceState.noMotion, launching) {
        if (newestPopRequested && !newestPopStarted && !AppearanceState.noMotion && !launching && !launched) {
            newestPopStarted = true
            onNewestPopStarted(item.key)
            // `isNewest` can become true after this LazyColumn item is already composed. Snap
            // immediately before animating so that case gets the same entrance as a first-frame
            // composition, without showing a full-size frame and then popping backward.
            pop.snapTo(0.8f)
            pop.animateTo(
                1f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                ),
            )
            newestPopRequested = false
        } else {
            if (newestPopRequested && !newestPopStarted) {
                newestPopStarted = true
                onNewestPopStarted(item.key)
            }
            pop.snapTo(1f)
        }
    }

    // Avatar for incoming group-chat messages: load once per sender group (last bubble).
    val context = LocalContext.current
    val avatarBitmap = if ((showAvatarSlot || showOwnAvatar) && item.lastOfGroup) {
        val avatarState = remember(item.key) { mutableStateOf<ImageBitmap?>(null) }
        val avatarSizePx = with(LocalDensity.current) { 32.dp.toPx() }.toInt()
        LaunchedEffect(item.key) {
            val activity = context as? XmppActivity ?: return@LaunchedEffect
            val bm = withContext(Dispatchers.IO) {
                try {
                    if (outgoing) activity.avatarService().get(message.getConversation().getAccount(), avatarSizePx, false)
                    else activity.avatarService().get(message, avatarSizePx, false)
                }
                catch (_: Exception) { null }
            }
            if (bm != null) avatarState.value = bm.asImageBitmap()
        }
        avatarState
    } else null

    // The tail of a group's last bubble pokes into the screen margin so bubble bodies stay
    // aligned with the grouped bubbles above.
    val tailInset = if (item.lastOfGroup) TAIL_WIDTH else 0.dp
    Box(modifier = modifier.fillMaxWidth()) {
    // Delete slide-out+collapse: bubble slides toward whichever side it's aligned to (outgoing
    // right, incoming left) while fading and its own height collapses, so the rest of the list
    // smoothly closes the gap via the outer animateItem() placement spring on siblings (see the
    // itemsIndexed comment above). enter = None deliberately -- a message's arrival is already
    // covered by the "pop" spring above and animateItem()'s own fade-in; this AnimatedVisibility
    // exists purely to own the custom exit, not to also animate entrance a second time.
    androidx.compose.animation.AnimatedVisibility(
        visible = !isPendingRemoval,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = androidx.compose.animation.slideOutHorizontally(
            targetOffsetX = { fullWidth -> if (atEnd) fullWidth else -fullWidth },
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
            ),
        ) + androidx.compose.animation.fadeOut(
            animationSpec = androidx.compose.animation.core.tween(220),
        ) + androidx.compose.animation.shrinkVertically(
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
            ),
            shrinkTowards = Alignment.Top,
        ),
    ) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalIndication provides NoRippleIndicationNodeFactory,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = { if (selectionActive) onToggleSelected() },
                onLongClick = { if (selectionActive) onToggleSelected() else onLongPress(message) },
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            )
            // Double-tap-for-reaction, layered as a separate, purely observational detector
            // rather than folded into the combinedClickable above -- images, links, reply
            // cards, file rows etc. inside the bubble all have their own clickables that win
            // Compose's normal hit-testing (children see pointer events before ancestors), so
            // a detectTapGestures block here would only ever fire in the row's own margins, not
            // on the bubble content itself. This watches every first-down in the Initial pass
            // (delivered top-down, before any descendant's Main-pass clickable runs) and never
            // calls consume() on it, so it sees taps everywhere on the row -- including the
            // bubble -- without blocking, delaying, or altering any single-tap/long-press
            // behavior already happening underneath.
            .pointerInput(selectionActive, message.getUuid()) {
                if (selectionActive) return@pointerInput
                var lastTapUptimeMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                    )
                    val now = down.uptimeMillis
                    if (now - lastTapUptimeMs <= DOUBLE_TAP_TIMEOUT_MS) {
                        lastTapUptimeMs = 0L
                        listener.onDoubleTapReaction(message)
                    } else {
                        lastTapUptimeMs = now
                    }
                }
            },
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (atEnd) 48.dp else if (showAvatarSlot) 8.dp else 12.dp - tailInset,
                        end = if (atEnd) (if (showOwnAvatar) 8.dp else 12.dp - tailInset) else 48.dp,
                        top = if (item.firstOfGroup) 6.dp else 1.dp,
                        bottom = 1.dp,
                    )
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                        transformOrigin =
                            androidx.compose.ui.graphics.TransformOrigin(
                                if (atEnd) 1f else 0f,
                                1f,
                            )
                    },
            horizontalArrangement = if (atEnd) Arrangement.End else Arrangement.Start,
        ) {
            AnimatedVisibility(
                visible = selectionActive,
                enter = fadeIn(tween(180)) + androidx.compose.animation.expandHorizontally(tween(180)),
                exit = fadeOut(tween(120)) + androidx.compose.animation.shrinkHorizontally(tween(120)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelectionCheckCircle(selected = selected)
                    Spacer(Modifier.width(6.dp))
                }
            }
            if (showAvatarSlot) {
                val bm = avatarBitmap?.value
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bm != null) {
                        androidx.compose.foundation.Image(
                            bitmap = bm,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            MessageBubble(
                item = item,
                legacyMessageLayout = legacyMessageLayout,
                rowModifier = (if (showOwnAvatar) Modifier.weight(1f, fill = false) else Modifier)
                    .then(if (showOwnAvatar || showAvatarSlot) Modifier.offset(x = avatarTailAlignment(item.lastOfGroup, atEnd)) else Modifier),
                outgoing = outgoing,
                alignEnd = atEnd,
                highlighted = highlighted,
                isBeingEdited = isBeingEdited,
                morphFromBody = morphFromBody,
                launchModifier = launchBubbleModifier(launches, item.key, item.firstOfGroup, item.lastOfGroup, atEnd),
                revision = revision,
                listener = listener,
                onLongPress = onLongPress,
                resolveReply = resolveReply,
                onReplyCardClick = onReplyCardClick,
            )
            if (showOwnAvatar) {
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    val own = avatarBitmap?.value
                    if (own != null) {
                        androidx.compose.foundation.Image(
                            bitmap = own,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape),
                        )
                    }
                }
            }
        }
        ReactionChips(
            message = message,
            outgoing = outgoing,
            alignEnd = atEnd,
            revision = revision,
            listener = listener,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (legacyMessageLayout && atEnd) Modifier.offset(y = (-8).dp)
                    else if (legacyMessageLayout) Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val lift = 18.dp.roundToPx()
                        layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) {
                            placeable.placeRelative(0, -lift)
                        }
                    } else Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val lift = reactionLift.roundToPx()
                        layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) {
                            placeable.placeRelative(0, -lift)
                        }
                    }
                )
                .padding(
                    start = if (atEnd) 48.dp else if (showAvatarSlot) 8.dp + 32.dp + 6.dp else 15.dp,
                    end = if (atEnd) (if (showOwnAvatar) 10.dp + 38.dp else 10.dp) else 48.dp,
                ),
        )
    }
    }
    }
    if (selectionActive) {
        // The row's own combinedClickable above only wins hit-testing where nothing else claims
        // the tap — images, links, reply cards, file rows etc. all have their own clickables
        // further down that would otherwise still fire their normal single-message action while
        // selecting. This transparent overlay sits on top of everything and claims every tap
        // itself instead. Deliberately outside the AnimatedVisibility above -- it targets the
        // outer Box (matchParentSize()), not the animated content, so it isn't affected by a
        // delete animation that may be playing at the same time.
        Box(
            modifier = Modifier
                .matchParentSize()
                .combinedClickable(
                    onClick = onToggleSelected,
                    onLongClick = onToggleSelected,
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                ),
        )
    }
    }
}

private val MEDIA_GRID_WIDTH: Dp = 234.dp
private val MEDIA_GRID_SINGLE_HEIGHT: Dp = 176.dp
private val MEDIA_GRID_HERO_HEIGHT: Dp = 132.dp
private const val MEDIA_GRID_MAX_CELLS = 4

/**
 * Picks which single message in a grid tile's batch should drive the tile's shared status icon —
 * the "weakest link", so the tile reads as one batch instead of just echoing whatever message
 * happens to occupy a fixed position in the group:
 * - Any genuine failure (not a user cancel) wins outright — the tile shows failed even if every
 *   other photo in it went through fine.
 * - Otherwise, anything still in flight (waiting/uploading/offered) keeps the whole tile showing
 *   "uploading" — one photo finishing first doesn't make the batch look done.
 * - Only once every message has actually sent does the tile show delivered/read, and even then
 *   only once *every* message has reached that level (the least-progressed one still gates it).
 */
internal fun groupStatusRepresentative(messages: List<Message>): Message {
    val failed = messages.firstOrNull {
        it.status == Message.STATUS_SEND_FAILED && it.errorMessage != Message.ERROR_MESSAGE_CANCELLED
    }
    if (failed != null) return failed
    val inFlight = messages.firstOrNull {
        it.status == Message.STATUS_UNSEND ||
            it.status == Message.STATUS_WAITING ||
            it.status == Message.STATUS_OFFERED
    }
    if (inFlight != null) return inFlight
    val statusRank = { status: Int ->
        when (status) {
            Message.STATUS_SEND -> 0
            Message.STATUS_SEND_RECEIVED -> 1
            Message.STATUS_SEND_DISPLAYED -> 2
            else -> 0
        }
    }
    return messages.minByOrNull { statusRank(it.status) } ?: messages.last()
}

/**
 * A run of 2+ consecutive same-sender photos/videos collapsed into one grid tile, instead of a
 * separate bubble per message. Layout adapts to the count (see the design mockup this mirrors):
 * 2 side by side at single-photo height, 3 as a hero + two stacked, 4+ as an even 2x2 with the
 * 4th cell flat-dimmed and carrying a "+N" count once there are more than [MEDIA_GRID_MAX_CELLS].
 */
@Composable
private fun MediaGroupRow(
    item: ChatItem.MediaGroup,
    legacyMessageLayout: Boolean,
    revision: Int,
    highlighted: Boolean = false,
    listener: ConversationScreenListener,
    // The specific cell that was long-pressed, the whole group it belongs to, and whether that
    // cell was the "+N" overflow tile — see MessageList's own onLongPressGroupCell doc.
    onLongPressCell: (Message, List<Message>, Boolean) -> Unit,
    // "+N" tile tapped while a selection is already in progress (from this group or elsewhere) —
    // hands off to the picker screen rather than the viewer, since you can't select from inside it.
    onOpenSelector: (List<Message>) -> Unit,
    selectionActive: Boolean,
    selectedUuids: List<String>,
    selected: Boolean,
    onToggleSelected: () -> Unit,
    onToggleSingle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val messages = item.messages
    val first = messages.first()
    val outgoing = first.status != Message.STATUS_RECEIVED
    val isGroupChat = first.getConversation().getMode() == Conversational.MODE_MULTI
    val atEnd = outgoing && !AppearanceState.alignStart
    val showAvatarSlot = !outgoing && (if (isGroupChat) AppearanceState.groupIncomingAvatars else AppearanceState.avatars11)
    val showOwnAvatar = outgoing && !AppearanceState.alignStart &&
        (if (isGroupChat) AppearanceState.groupOutgoingAvatars else AppearanceState.accountAvatars)
    val context = LocalContext.current
    val avatarBitmap = if ((showAvatarSlot || showOwnAvatar) && item.lastOfGroup) {
        val avatarState = remember(item.key) { mutableStateOf<ImageBitmap?>(null) }
        val avatarSizePx = with(LocalDensity.current) { 32.dp.toPx() }.toInt()
        LaunchedEffect(item.key) {
            val activity = context as? XmppActivity ?: return@LaunchedEffect
            val bm = withContext(Dispatchers.IO) {
                try {
                    if (outgoing) activity.avatarService().get(first.getConversation().getAccount(), avatarSizePx, false)
                    else activity.avatarService().get(first, avatarSizePx, false)
                }
                catch (_: Exception) { null }
            }
            if (bm != null) avatarState.value = bm.asImageBitmap()
        }
        avatarState
    } else null
    val tailInset = if (item.lastOfGroup) TAIL_WIDTH else 0.dp
    val shape = rememberBubbleShape(item.firstOfGroup, item.lastOfGroup, atEnd)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (atEnd) 48.dp else if (showAvatarSlot) 8.dp else 12.dp - tailInset,
                    end = if (atEnd) (if (showOwnAvatar) 8.dp else 12.dp - tailInset) else 48.dp,
                    top = if (item.firstOfGroup) 6.dp else 1.dp,
                    bottom = 1.dp,
                ),
            horizontalArrangement = if (atEnd) Arrangement.End else Arrangement.Start,
        ) {
            AnimatedVisibility(
                visible = selectionActive,
                enter = fadeIn(tween(180)) + androidx.compose.animation.expandHorizontally(tween(180)),
                exit = fadeOut(tween(120)) + androidx.compose.animation.shrinkHorizontally(tween(120)),
            ) {
                // The outer whole-tile combinedClickable is gone now that selection is per-cell —
                // this leading checkmark is the one remaining whole-group toggle, so it needs its
                // own click handler.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        onClick = onToggleSelected,
                    ),
                ) {
                    SelectionCheckCircle(selected = selected)
                    Spacer(Modifier.width(6.dp))
                }
            }
            if (showAvatarSlot) {
                val bm = avatarBitmap?.value
                Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    if (bm != null) {
                        androidx.compose.foundation.Image(
                            bitmap = bm,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            val baseColor = if (outgoing) MaterialTheme.colorScheme.primaryContainer
                             else incomingBubbleColor()
            val containerColor by androidx.compose.animation.animateColorAsState(
                targetValue = if (highlighted) MaterialTheme.colorScheme.tertiaryContainer else baseColor,
                label = "mediaGroupHighlight",
            )
            Surface(
                shape = shape,
                color = containerColor,
                // Widen to fit the tail curl, same as the single-message bubble's own
                // `widthIn(max = 320.dp + TAIL_WIDTH)` — the outer Row's padding above already
                // discounts itself by tailInset on this exact side in anticipation of this, but
                // the Surface itself was still the plain fixed width, so the tail curl was
                // carving into (and clipping) the grid content instead of extending past it.
                modifier = Modifier
                    .then(if (showOwnAvatar) Modifier.weight(1f, fill = false) else Modifier)
                    .then(if (showOwnAvatar || showAvatarSlot) Modifier.offset(x = avatarTailAlignment(item.lastOfGroup, atEnd)) else Modifier)
                    .animatedSize(rememberExperimentalAnimations())
                    .width(if (item.lastOfGroup) MEDIA_GRID_WIDTH + TAIL_WIDTH else MEDIA_GRID_WIDTH),
            ) {
                Column {
                    // A small margin on every side keeps the container visible as a frame around
                    // the grid (not just below it, near the footer) — each cell gets its own
                    // modest, uniform rounding. Since cells no longer touch the Surface's own
                    // edge directly, this can't reproduce the earlier bug where a cell's flat
                    // radius fought the bubble's real shape (20dp corners / the curved tail) —
                    // there's a real gap between the two now, so the two roundings never collide.
                    //
                    // Selection is per-cell here, not whole-tile: while selecting, tapping a
                    // specific photo selects just that one; the leading checkmark above is the
                    // only whole-group toggle left. The "+N" cell is the exception — selecting
                    // from it hands off to the picker screen instead, since a dimmed placeholder
                    // cell has no single message of its own to toggle.
                    //
                    // Widening the Surface above only grows the *bubble*; the content's own inset
                    // from that edge was still the plain uniform 4dp everywhere, which is less
                    // than TAIL_WIDTH (8dp) — so the content's edge still landed inside the tail's
                    // reserved region regardless of how wide the Surface got, same clipping as
                    // before. The tail side needs the same "+TAIL_WIDTH on top of the normal inset"
                    // treatment the text bubble gives its own content padding, not just a wider
                    // container.
                    val tailPad = if (item.lastOfGroup) 4.dp + TAIL_WIDTH else 4.dp
                    Box(
                        modifier = Modifier.padding(
                            start = if (item.lastOfGroup && !atEnd) tailPad else 4.dp,
                            end = if (item.lastOfGroup && atEnd) tailPad else 4.dp,
                            top = 4.dp,
                            bottom = 4.dp,
                        ),
                    ) {
                        MediaGridContent(
                            messages = messages,
                            revision = revision,
                            corners = remember(item.firstOfGroup, item.lastOfGroup, atEnd) {
                                mediaGridCorners(item.firstOfGroup, item.lastOfGroup, atEnd)
                            },
                            selectionActive = selectionActive,
                            selectedUuids = selectedUuids,
                            onCellTap = { tapped ->
                                if (selectionActive) {
                                    tapped.getUuid()?.let { onToggleSingle(it) }
                                } else {
                                    listener.onOpenMediaGroup(messages, tapped)
                                }
                            },
                            onCellLongTap = { tapped, isOverflowCell -> onLongPressCell(tapped, messages, isOverflowCell) },
                            onOverflowSelect = { onOpenSelector(messages) },
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 8.dp),
                    ) {
                        // Downloading (incoming) media doesn't drive message.status the same way
                        // uploading does — file.transferable carries that instead, status itself
                        // stays STATUS_RECEIVED throughout — so this count is upload-specific,
                        // scoped to outgoing groups only.
                        val sentCount = remember(revision) {
                            messages.count {
                                it.status != Message.STATUS_UNSEND &&
                                    it.status != Message.STATUS_WAITING &&
                                    it.status != Message.STATUS_OFFERED
                            }
                        }
                        val caption = item.caption
                        if (caption != null) {
                            CaptionBlock(
                                caption = caption,
                                revision = revision,
                                contentColor = if (outgoing) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                onLongPress = { onLongPressCell(caption, listOf(caption), false) },
                            )
                        }
                        MessageFooter(
                            message = caption ?: messages.last(),
                            legacyMessageLayout = legacyMessageLayout,
                            outgoing = outgoing,
                            revision = revision,
                            statusMessage = remember(revision) { groupStatusRepresentative(messages) },
                            groupSentCount = if (outgoing) sentCount to messages.size else null,
                            groupMessages = messages,
                            caption = caption,
                        )
                    }
                }
            }
            if (showOwnAvatar) {
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    val own = avatarBitmap?.value
                    if (own != null) {
                        androidx.compose.foundation.Image(
                            bitmap = own,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape),
                        )
                    }
                }
            }
        }
        // A media group is one visual message, including its optional caption. Render one
        // reaction flow for all of its stanzas and aggregate matching emoji across them.
        ReactionChips(
            message = item.caption ?: messages.last(),
            relatedMessages = messages,
            outgoing = outgoing,
            alignEnd = atEnd,
            revision = revision,
            listener = listener,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (atEnd) 48.dp else if (showAvatarSlot) 8.dp + 32.dp + 6.dp else 15.dp,
                    end = if (atEnd) (if (showOwnAvatar) 10.dp + 38.dp else 10.dp) else 48.dp,
                ),
        )
    }
}

// Interior corners (any grid corner that isn't one of the tile's real outer four — the ones
// facing another cell rather than the bubble's own edge) keep this shared, modest rounding.
private val MEDIA_CELL_DEFAULT_CORNER: Dp = 10.dp

// Floor so a tightly-radiused bubble corner (CORNER_SMALL, 5dp) doesn't nest down to something
// so small it reads as a plain square once the margin is subtracted — still visibly rounded, just
// tight, matching how tight CORNER_SMALL itself already reads on the bubble.
private val MEDIA_CELL_MIN_CORNER: Dp = 2.dp

/** The grid's real outer corner radii — one per corner of the whole tile, not per cell — so each
 * outer cell's own outer corner can nest concentrically inside the bubble's actual corner there
 * instead of using the same flat [MEDIA_CELL_DEFAULT_CORNER] everywhere regardless of what the
 * bubble itself is doing at that corner. Mirrors [rememberBubbleShape]'s own per-corner logic
 * exactly (including the tail case) so this never drifts out of sync with the real bubble shape.
 */
private data class GridCorners(val topStart: Dp, val topEnd: Dp, val bottomStart: Dp, val bottomEnd: Dp)

private fun mediaGridCorners(firstOfGroup: Boolean, lastOfGroup: Boolean, outgoing: Boolean): GridCorners {
    val top = if (firstOfGroup) CORNER_LARGE else CORNER_SMALL
    val sideMargin = 4.dp
    fun nest(outer: Dp, margin: Dp) = (outer - margin).coerceAtLeast(MEDIA_CELL_MIN_CORNER)
    return if (!lastOfGroup) {
        // Plain RoundedCornerShape case (rememberBubbleShape's non-tail branch) — every corner
        // sits behind the same uniform 4dp content margin.
        if (outgoing) {
            GridCorners(
                topStart = nest(CORNER_LARGE, sideMargin),
                topEnd = nest(top, sideMargin),
                bottomStart = nest(CORNER_LARGE, sideMargin),
                bottomEnd = nest(CORNER_SMALL, sideMargin),
            )
        } else {
            GridCorners(
                topStart = nest(top, sideMargin),
                topEnd = nest(CORNER_LARGE, sideMargin),
                bottomStart = nest(CORNER_SMALL, sideMargin),
                bottomEnd = nest(CORNER_LARGE, sideMargin),
            )
        }
    } else {
        // bubbleTailShape's corners — three plain rounded corners plus a curl on the tail side.
        // The curl isn't a circular corner at all, so there's nothing to nest against there; it
        // keeps the shared default. The *other* corner on that same side (the one this row's own
        // content padding widens to clear the curl, see MediaGroupRow's tailPad) still nests
        // against the plain 4dp margin, not the wider one: bubbleTailShape's own path only bulges
        // out near the very bottom of that side (the last TAIL_HEIGHT), so at the top the real
        // bubble edge sits at the exact same position as the non-tail case — nesting against the
        // wider margin there was computing a corner for an edge that isn't actually there,
        // flattening it far more than the bubble's real corner ever does.
        if (outgoing) {
            GridCorners(
                topStart = nest(CORNER_LARGE, sideMargin),
                topEnd = nest(top, sideMargin),
                bottomStart = nest(CORNER_LARGE, sideMargin),
                bottomEnd = MEDIA_CELL_DEFAULT_CORNER,
            )
        } else {
            GridCorners(
                topStart = nest(top, sideMargin),
                topEnd = nest(CORNER_LARGE, sideMargin),
                bottomStart = MEDIA_CELL_DEFAULT_CORNER,
                bottomEnd = nest(CORNER_LARGE, sideMargin),
            )
        }
    }
}

/** Builds one grid cell's corner shape — [topStart]/[topEnd]/[bottomStart]/[bottomEnd] mark which
 * of this specific cell's four corners are real outer corners of the whole tile (and so should
 * use [corners]' matching, bubble-nested value); every other corner of the same cell faces another
 * cell, not the bubble edge, and keeps the shared [MEDIA_CELL_DEFAULT_CORNER] regardless. */
private fun cellShape(
    corners: GridCorners,
    topStart: Boolean = false,
    topEnd: Boolean = false,
    bottomStart: Boolean = false,
    bottomEnd: Boolean = false,
): RoundedCornerShape = RoundedCornerShape(
    topStart = if (topStart) corners.topStart else MEDIA_CELL_DEFAULT_CORNER,
    topEnd = if (topEnd) corners.topEnd else MEDIA_CELL_DEFAULT_CORNER,
    bottomStart = if (bottomStart) corners.bottomStart else MEDIA_CELL_DEFAULT_CORNER,
    bottomEnd = if (bottomEnd) corners.bottomEnd else MEDIA_CELL_DEFAULT_CORNER,
)

@Composable
private fun MediaGridContent(
    messages: List<Message>,
    revision: Int,
    corners: GridCorners,
    selectionActive: Boolean,
    selectedUuids: List<String>,
    onCellTap: (Message) -> Unit,
    onCellLongTap: (Message, Boolean) -> Unit,
    onOverflowSelect: () -> Unit,
) {
    // Every cell gets its own modest rounding, tightened to nest concentrically with the bubble's
    // own corner wherever a cell's corner is actually one of the tile's real outer four — see
    // [cellShape]/[mediaGridCorners]. Safe now that MediaGroupRow insets the whole grid from the
    // Surface's real edge with a margin, so a cell's corner never coincides with (and can't
    // mismatch) the bubble's own shape — it nests just inside it instead.
    when (messages.size) {
        2 -> Row(
            modifier = Modifier.height(MEDIA_GRID_SINGLE_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MediaGridCell(
                messages[0],
                Modifier.weight(1f).fillMaxHeight()
                    .clip(cellShape(corners, topStart = true, bottomStart = true)),
                onCellTap,
                onCellLongTap,
                revision = revision,
                selectionActive = selectionActive,
                selected = messages[0].getUuid() in selectedUuids,
            )
            MediaGridCell(
                messages[1],
                Modifier.weight(1f).fillMaxHeight()
                    .clip(cellShape(corners, topEnd = true, bottomEnd = true)),
                onCellTap,
                onCellLongTap,
                revision = revision,
                selectionActive = selectionActive,
                selected = messages[1].getUuid() in selectedUuids,
            )
        }
        3 -> Row(
            modifier = Modifier.height(MEDIA_GRID_HERO_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MediaGridCell(
                messages[0],
                Modifier.weight(1.3f).fillMaxHeight()
                    .clip(cellShape(corners, topStart = true, bottomStart = true)),
                onCellTap,
                onCellLongTap,
                revision = revision,
                selectionActive = selectionActive,
                selected = messages[0].getUuid() in selectedUuids,
            )
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MediaGridCell(
                    messages[1],
                    Modifier.weight(1f).fillMaxWidth()
                        .clip(cellShape(corners, topEnd = true)),
                    onCellTap,
                    onCellLongTap,
                    revision = revision,
                    selectionActive = selectionActive,
                    selected = messages[1].getUuid() in selectedUuids,
                )
                MediaGridCell(
                    messages[2],
                    Modifier.weight(1f).fillMaxWidth()
                        .clip(cellShape(corners, bottomEnd = true)),
                    onCellTap,
                    onCellLongTap,
                    revision = revision,
                    selectionActive = selectionActive,
                    selected = messages[2].getUuid() in selectedUuids,
                )
            }
        }
        else -> {
            val overflow = messages.size - 3
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    MediaGridCell(
                        messages[0],
                        Modifier.weight(1f).aspectRatio(4f / 5f)
                            .clip(cellShape(corners, topStart = true)),
                        onCellTap,
                        onCellLongTap,
                        revision = revision,
                        selectionActive = selectionActive,
                        selected = messages[0].getUuid() in selectedUuids,
                    )
                    MediaGridCell(
                        messages[1],
                        Modifier.weight(1f).aspectRatio(4f / 5f)
                            .clip(cellShape(corners, topEnd = true)),
                        onCellTap,
                        onCellLongTap,
                        revision = revision,
                        selectionActive = selectionActive,
                        selected = messages[1].getUuid() in selectedUuids,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    MediaGridCell(
                        messages[2],
                        Modifier.weight(1f).aspectRatio(4f / 5f)
                            .clip(cellShape(corners, bottomStart = true)),
                        onCellTap,
                        onCellLongTap,
                        revision = revision,
                        selectionActive = selectionActive,
                        selected = messages[2].getUuid() in selectedUuids,
                    )
                    // The 4th cell is a real message (still tappable — it's genuinely visible,
                    // just dimmed), not a synthetic "more" tile. "+N" counts everything not
                    // fully visible: this dimmed cell plus whatever isn't shown at all. While a
                    // selection is in progress, tapping it hands off to the picker screen instead
                    // of toggling — a dimmed placeholder cell has no single message of its own to
                    // meaningfully "select" on its own.
                    MediaGridCell(
                        messages[3],
                        Modifier.weight(1f).aspectRatio(4f / 5f)
                            .clip(cellShape(corners, bottomEnd = true)),
                        onCellTap,
                        onCellLongTap,
                        revision = revision,
                        selectionActive = selectionActive,
                        selected = messages[3].getUuid() in selectedUuids,
                        overlayCount = if (overflow > 0) overflow + 1 else null,
                        isOverflow = overflow > 0,
                        onOverflowSelect = onOverflowSelect,
                        // Truly-hidden photos only (not messages[3] itself, which is a real,
                        // separately-visible dimmed cell with its own ordinary upload overlay) —
                        // drives the progress ring around the "+N" label below.
                        hiddenMessages = if (overflow > 0) messages.drop(4) else emptyList(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaGridCell(
    message: Message,
    modifier: Modifier,
    onTap: (Message) -> Unit,
    onLongTap: (Message, Boolean) -> Unit,
    revision: Int,
    selectionActive: Boolean,
    selected: Boolean,
    overlayCount: Int? = null,
    isOverflow: Boolean = false,
    onOverflowSelect: () -> Unit = {},
    hiddenMessages: List<Message> = emptyList(),
) {
    val context = LocalContext.current
    val activity = context as? XmppActivity
    val fileBackend = if (message.conversation is DemoConversation) null else activity?.xmppConnectionService?.fileBackend
    val uuid = message.getUuid()
    val isVideo = message.mimeType?.startsWith("video/") == true
    val demoBitmap = if (message.conversation is DemoConversation) remember {
        android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.demo_example_photo).asImageBitmap()
    } else null
    val cachedBitmap = demoBitmap ?: ThumbnailCache.get(uuid)
    if (cachedBitmap == null && fileBackend != null) {
        val sizePx = with(LocalDensity.current) { MEDIA_GRID_WIDTH.toPx() / 2 }.toInt()
        // Keyed on revision too, not just uuid -- this composable stays mounted (same LazyColumn
        // slot, keyed on the group's first uuid) across a download's whole OFFER -> DOWNLOADING ->
        // downloaded lifecycle, unlike the single-bubble case (MessageContent's `when` diverts
        // STATUS_DOWNLOADING to a separate placeholder entirely, so MediaThumbnailBubble there is
        // never even composed until the file is already fully on disk). Uuid-only meant a thumbnail
        // fetch that raced an in-progress download and got null back was never retried -- the cell
        // stayed on this placeholder forever, even once the file actually finished downloading, since
        // nothing about that later completion ever caused uuid itself to change. Re-checking on every
        // revision bump (which fires on every relevant conversation update, download completion
        // included) means a still-empty cache gets a fresh attempt instead of a permanently stuck one.
        LaunchedEffect(uuid, revision) {
            val bm = withContext(Dispatchers.IO) {
                try { fileBackend.getThumbnail(message, sizePx, false, false) } catch (_: Exception) { null }
            }
            if (bm != null) ThumbnailCache.put(uuid, bm.asImageBitmap())
        }
    }
    // transferable.getProgress() mutates in place; reading `revision` re-triggers this read —
    // same pattern MessageContent uses for the single-bubble upload/download indicator.
    val transferable = message.transferable
    val transferableProgress = remember(revision) { transferable?.getProgress() }
    val animatedProgress by animateFloatAsState(
        targetValue = (transferableProgress ?: 0) / 100f,
        animationSpec = tween(durationMillis = 300),
        label = "gridCellTransferProgress",
    )
    val handleTap = { if (selectionActive && isOverflow) onOverflowSelect() else onTap(message) }
    Box(
        modifier = modifier.combinedClickable(
            onClick = handleTap,
            onLongClick = { if (selectionActive) handleTap() else onLongTap(message, isOverflow) },
            indication = null,
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
        ),
        contentAlignment = Alignment.Center,
    ) {
        val uploading = transferable?.getStatus() == Transferable.STATUS_UPLOADING
        val bitmap = ThumbnailCache.get(uuid)
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(modifier = Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceContainerHighest))
        }
        // Progress overlay shows whenever there's no decoded thumbnail yet (downloading, or
        // mid-decode of an already-local file) OR the file is actively uploading. A local
        // thumbnail decodes instantly once the file exists on disk — true immediately for an
        // outgoing message, before the upload itself even starts — so without the `uploading`
        // check here the cell would just look finished the entire time a grouped photo is still
        // uploading, same class of bug the single-message bubble's own upload scrim
        // (MediaThumbnailBubble) already avoids. Scrim only darkens when a thumbnail is already
        // showing underneath; a bare thumbnail-less cell just gets the spinner over its
        // placeholder background.
        if (uploading && bitmap != null) {
            Box(modifier = Modifier.matchParentSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f)))
        }
        if (bitmap == null || uploading) {
            if (transferableProgress != null && transferableProgress > 0) {
                CircularWavyProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                )
            } else {
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                )
            }
        }
        if (isVideo) {
            Icon(
                painter = painterResource(R.drawable.ic_play_circle_24dp),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        if (overlayCount != null) {
            // Aggregate progress across the photos hidden behind this tile (not messages[3]
            // itself — that's a real, separately-visible cell with its own ordinary upload
            // overlay above). Finished ones count as 100 so one straggler doesn't drag the ring
            // back down once the rest are already through.
            val hiddenUploading = remember(revision) {
                hiddenMessages.any { it.transferable?.getStatus() == Transferable.STATUS_UPLOADING }
            }
            val hiddenProgress = remember(revision) {
                if (hiddenMessages.isEmpty()) {
                    0f
                } else {
                    hiddenMessages.map { m ->
                        val t = m.transferable
                        if (t?.getStatus() == Transferable.STATUS_UPLOADING) t.getProgress() else 100
                    }.average().toFloat() / 100f
                }
            }
            val animatedHiddenProgress by animateFloatAsState(
                targetValue = hiddenProgress,
                animationSpec = tween(durationMillis = 300),
                label = "hiddenOverflowProgress",
            )
            Box(
                modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                if (hiddenUploading) {
                    CircularWavyProgressIndicator(
                        progress = { animatedHiddenProgress },
                        modifier = Modifier.size(38.dp),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
                Text(
                    text = "+$overlayCount",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        // Per-cell selection affordance while selecting is in progress — the leading checkmark
        // before the grid toggles the whole group, this one toggles just this specific photo.
        if (selectionActive && !isOverflow) {
            Box(modifier = Modifier.matchParentSize().padding(4.dp), contentAlignment = Alignment.TopEnd) {
                SelectionCheckCircle(selected = selected)
            }
            if (selected) {
                Box(modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.25f)))
            }
        }
    }
}

@Composable
internal fun SelectionCheckCircle(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .then(
                if (selected) {
                    Modifier.background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape)
                } else {
                    Modifier
                        .background(MaterialTheme.colorScheme.surface, androidx.compose.foundation.shape.CircleShape)
                        .border(
                            1.5.dp,
                            MaterialTheme.colorScheme.outline,
                            androidx.compose.foundation.shape.CircleShape,
                        )
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

internal val LocalReactionBlink =
    androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.State<Pair<String, Set<String>>?>?> { null }

@Composable
private fun ReactionChips(
    message: Message,
    relatedMessages: List<Message> = emptyList(),
    outgoing: Boolean,
    alignEnd: Boolean = outgoing,
    revision: Int,
    listener: ConversationScreenListener,
    modifier: Modifier = Modifier,
) {
    val reactionTargets = remember(message, relatedMessages) {
        (listOf(message) + relatedMessages).distinctBy { it.getUuid() }
    }
    val aggregated = remember(revision, reactionTargets) {
        val perMessage = reactionTargets.map { it.getAggregatedReactions() }
        val counts = linkedMapOf<String, Int>()
        perMessage.flatMap { it.reactions }.forEach { entry ->
            counts[entry.key] = (counts[entry.key] ?: 0) + entry.value
        }
        val orderedReactions = counts.entries
            .sortedByDescending { it.value }
            .map { java.util.AbstractMap.SimpleImmutableEntry(it.key, it.value) }
        Reaction.Aggregated(orderedReactions, perMessage.flatMap { it.ourReactions }.toSet())
    }
    val canAdd = !outgoing && Restrictions.reactionsPerUserRemaining(message)
    // Only render the row when there are actual reactions. The + button is shown inline when
    // reactions exist; for messages with no reactions the long-press sheet has "Add reaction".
    if (aggregated.reactions.isEmpty()) return
    Box(modifier = modifier) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart),
        horizontalArrangement = Arrangement.spacedBy(4.dp, if (alignEnd) Alignment.End else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        aggregated.reactions.forEach { entry ->
            val emoji = entry.key
            val count = entry.value
            val isOurs = emoji in aggregated.ourReactions
            // Quick flash (about a second) when the heart button pointed here.
            val blinkState = LocalReactionBlink.current
            val blink = blinkState?.value?.let { it.first == message.getUuid() && emoji in it.second } == true
            val blinkAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
            androidx.compose.runtime.LaunchedEffect(blink) {
                if (blink) {
                    repeat(4) {
                        blinkAlpha.animateTo(0.2f, tween(90))
                        blinkAlpha.animateTo(1f, tween(90))
                    }
                } else {
                    blinkAlpha.snapTo(1f)
                }
            }
            // key() gives each emoji its own composable identity, so a chip that's brand new
            // this recomposition mounts fresh. AnimatedVisibility only plays its enter
            // transition on an actual false→true edge — a MutableTransitionState created
            // already-false-then-pushed-to-true gives it that edge on first composition;
            // `visible = true` alone never transitions, so nothing would have visibly played.
            key(emoji) {
                // Handshake from two people = agreement: bigger emoji and pill, plus one short
                // swing (about 0.4 s) when it BECOMES agreed while on screen. A chip that is
                // already agreed when it first appears is just drawn big, without the swing.
                val agreed = isHandshakeFamily(emoji) && count >= 2
                val growth by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (agreed) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
                    label = "agreedGrowth",
                )
                val swing = remember { androidx.compose.animation.core.Animatable(0f) }
                val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                var wasAgreed by remember { mutableStateOf(agreed) }
                androidx.compose.runtime.LaunchedEffect(agreed) {
                    if (agreed && !wasAgreed && !AppearanceState.noMotion) {
                        kotlinx.coroutines.coroutineScope {
                            launch {
                                pop.animateTo(1.3f, tween(110))
                                pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 500f))
                            }
                            launch {
                                for (angle in listOf(-18f, 14f, -9f, 4f, 0f)) {
                                    swing.animateTo(angle, tween(80))
                                }
                            }
                        }
                    }
                    wasAgreed = agreed
                }
                val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = scaleIn(
                        initialScale = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) + fadeIn(tween(150)),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        // "Ours" uses tertiaryContainer, not primaryContainer: primaryContainer is
                        // also the outgoing bubble's own background, so a reaction you added to
                        // your own message used to be visually identical to the bubble it
                        // overlaps — it read as melting into the bubble rather than as a distinct
                        // chip. tertiary is deliberately hue-shifted further from the seed color
                        // in Material You, so it stays visually distinct from both the outgoing
                        // (primaryContainer) and incoming (surfaceContainerHigh) bubble colors.
                        color =
                            if (isOurs) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                        modifier =
                            Modifier.graphicsLayer { alpha = blinkAlpha.value }.combinedClickable(
                                onClick = {
                                    if (isOurs) {
                                        // A group is presented as one reaction target. Remove
                                        // this user's copy wherever it currently lives in the
                                        // group's media/caption stanzas.
                                        reactionTargets.forEach { target ->
                                            val own = target.getAggregatedReactions().ourReactions
                                            if (emoji in own) {
                                                listener.onSendReactions(target, own - emoji)
                                            }
                                        }
                                    } else {
                                        // New group reactions live on the representative stanza
                                        // (caption when present, otherwise the final media item).
                                        val next = message.getAggregatedReactions().ourReactions + emoji
                                        listener.onSendReactions(message, next)
                                    }
                                },
                                onLongClick = { listener.onShowReactionDetails(message, emoji) },
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(
                                horizontal = (6 + 5 * growth).dp,
                                vertical = (2 + 3 * growth).dp,
                            ),
                        ) {
                            Text(
                                text = emoji,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = (14 + 12 * growth).sp,
                                modifier = Modifier.graphicsLayer {
                                    rotationZ = swing.value
                                    scaleX = pop.value
                                    scaleY = pop.value
                                },
                            )
                            // Two nested transitions, not one: an outer AnimatedVisibility for
                            // the number showing up at all (count crossing 1→2, previously just
                            // popped in unanimated since AnimatedContent has nothing to
                            // transition FROM on the frame it first mounts), and an inner
                            // AnimatedContent for the digit changing once it's already visible.
                            AnimatedVisibility(
                                // Two people agreeing is shown by the look, not by a "2".
                                visible = count > 1 && !(agreed && count == 2),
                                enter = scaleIn(
                                    initialScale = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                ) + fadeIn(tween(150)),
                                exit = fadeOut(tween(100)),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(Modifier.width(3.dp))
                                    AnimatedContent(
                                        targetState = count,
                                        transitionSpec = {
                                            if (targetState > initialState) {
                                                (slideInVertically { it } + fadeIn()) togetherWith
                                                    (slideOutVertically { -it } + fadeOut())
                                            } else {
                                                (slideInVertically { -it } + fadeIn()) togetherWith
                                                    (slideOutVertically { it } + fadeOut())
                                            }
                                        },
                                        label = "reactionCount",
                                    ) { animatedCount ->
                                        Text(
                                            text = animatedCount.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color =
                                                if (isOurs) MaterialTheme.colorScheme.onTertiaryContainer
                                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (canAdd) {
            Surface(
                onClick = { listener.onAddReaction(message) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add_reaction_24dp),
                    contentDescription = stringResource(R.string.add_reaction),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(4.dp).size(16.dp),
                )
            }
        }
    }
    }
}

@Composable
private fun MessageBubble(
    item: ChatItem.Msg,
    legacyMessageLayout: Boolean,
    rowModifier: Modifier = Modifier,
    outgoing: Boolean,
    alignEnd: Boolean,
    highlighted: Boolean,
    isBeingEdited: Boolean,
    // Non-null exactly once, right after this message was just corrected -- see MessageRow's own
    // comment on where this comes from and why. Null for every other row, always.
    morphFromBody: String?,
    launchModifier: Modifier = Modifier,
    revision: Int,
    listener: ConversationScreenListener,
    onLongPress: (Message) -> Unit,
    resolveReply: (Message) -> Pair<Message, String?>?,
    onReplyCardClick: (Message) -> Unit,
) {
    val message = item.message
    val failed = message.status == Message.STATUS_SEND_FAILED
    val roundVideo = !message.isDeleted && message.isRoundVideo()
    val roundUuid = message.getUuid()
    val roundExpanded = roundVideo && roundUuid != null &&
        (AudioPlaybackController.roundVideoUuid == roundUuid ||
            AudioPlaybackController.roundVideoProgress.containsKey(roundUuid))
    val roundWidth = if (roundVideo) {
        androidx.compose.animation.core.animateDpAsState(
            targetValue = if (roundExpanded) 264.dp else 224.dp,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
            label = "roundVideoSize",
        ).value
    } else 224.dp

    val standalone = roundVideo || (!message.isDeleted && message.bodyIsOnlyEmojis() &&
        !message.isFileOrImage && item.caption == null && message.repliedTo == null)
    val baseColor =
        when {
            standalone -> Color.Transparent
            failed -> MaterialTheme.colorScheme.errorContainer
            outgoing -> MaterialTheme.colorScheme.primaryContainer
            else -> incomingBubbleColor()
        }
    val containerColor by
        androidx.compose.animation.animateColorAsState(
            targetValue =
                if (highlighted) MaterialTheme.colorScheme.tertiaryContainer else baseColor,
            label = "bubbleHighlight",
        )
    val contentColor =
        when {
            highlighted -> MaterialTheme.colorScheme.onTertiaryContainer
            standalone -> MaterialTheme.colorScheme.onSurface
            failed -> MaterialTheme.colorScheme.onErrorContainer
            outgoing -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        }

    val fittedMedia = hasBubbleThumbnailPreview(message) &&
        (message.mimeType?.startsWith("image/") == true || message.mimeType?.startsWith("video/") == true)
    val previewRatio = (message.fileParams.width.toFloat() / message.fileParams.height.coerceAtLeast(1)).coerceIn(0.75f, 4f)
    val mediaWidth = minOf(280f, 310f * previewRatio).dp
    val hasTail = item.lastOfGroup && !standalone
    val messageContext = LocalContext.current
    val newBody = NewsMessageText.display(messageContext, message)
    // Plain text only, both sides short enough to bound computeMorphOps' O(n*m) table, and
    // nothing this per-character renderer doesn't understand (a link, /me, emoji-only sizing) --
    // an ineligible edit just falls through to the plain instant-swap rendering below, same as
    // every correction already looked before this existed. Remembered once per row so a
    // recomposition mid-morph (e.g. revision bumping for an unrelated reason) can't re-derive a
    // different answer partway through.
    val morphEligible = remember(item.key) {
        morphFromBody != null && newBody == (message.body ?: "") &&
            !message.isDeleted &&
            message.encryption != Message.ENCRYPTION_AXOLOTL_FAILED &&
            message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED &&
            !message.hasMeCommand() &&
            !message.bodyIsOnlyEmojis() &&
            message.transferable == null &&
            !hasBubbleThumbnailPreview(message) &&
            morphFromBody.codePointCount(0, morphFromBody.length) <= MORPH_MAX_CODEPOINTS &&
            newBody.codePointCount(0, newBody.length) <= MORPH_MAX_CODEPOINTS &&
            de.gultsch.common.Linkify.getLinks(morphFromBody).isEmpty() &&
            de.gultsch.common.Linkify.getLinks(newBody).isEmpty()
    }
    var morphSettled by remember(item.key) { mutableStateOf(false) }
    val showMorph = morphEligible && !morphSettled
    val inlineStatus = !legacyMessageLayout && !showMorph && !isBeingEdited && !message.isFileOrImage &&
        !message.isDeleted && !message.isGeoUri && !message.treatAsDownloadable() &&
        !message.bodyIsOnlyEmojis() && message.transferable == null &&
        message.encryption != Message.ENCRYPTION_PGP &&
        message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED &&
        message.encryption != Message.ENCRYPTION_AXOLOTL_FAILED &&
        message.type != Message.TYPE_RTP_SESSION && parseImpulseContact(message.body) == null && item.caption == null
    // Two pacings, picked by whose edit this is:
    //  - YOUR OWN edit (outgoing): blur clears fully first, then a slower 1s morph runs. The old
    //    wording is yours, so seeing it sharp for a moment gives nothing away and the longer,
    //    sequenced version reads nicely (this graduated from the former SEQUENTIAL_EDIT_MORPH
    //    flag).
    //  - An edit you RECEIVED: the fast version where the blur clears and the morph plays at the
    //    same time. The blur exists so the sender's previous wording is never clearly readable;
    //    fully clearing it before the morph starts would briefly show exactly that.
    val blurClearDurationMs = MORPH_DURATION_MS
    val morphDurationMs = if (outgoing) 1000 else MORPH_DURATION_MS
    val morphStartDelayMs = if (outgoing) blurClearDurationMs.toLong() else 0L
    val blurRadius: Dp = if (showMorph) {
        // Plain Float Animatable (dp magnitude), not Animatable<Dp, ...> -- avoids needing
        // Dp's VectorConverter import for what's otherwise the exact same 5->0 animation. Always
        // animates over blurClearDurationMs regardless of experiment mode -- only the morph's own
        // start delay/duration change; the unblur itself paces the same either way.
        val morphBlur = remember(item.key) { Animatable(5f) }
        LaunchedEffect(item.key) {
            morphBlur.animateTo(0f, animationSpec = tween(blurClearDurationMs))
        }
        morphBlur.value.dp
    } else {
        androidx.compose.animation.core.animateDpAsState(
            targetValue = if (isBeingEdited) 5.dp else 0.dp,
            animationSpec = androidx.compose.animation.core.spring(),
            label = "editingBlur",
        ).value
    }
    val animateSizes = rememberExperimentalAnimations()
    val launchingMessage = launchModifier !== Modifier
    Box(modifier = rowModifier) {
        Surface(
            shape =
                rememberBubbleShape(
                    firstOfGroup = item.firstOfGroup,
                    lastOfGroup = hasTail,
                    outgoing = alignEnd,
                ),
            color = containerColor,
            contentColor = contentColor,
            modifier = launchModifier
                .animatedSize(animateSizes && !launchingMessage && !roundVideo)
                .then(if (roundVideo) Modifier.width(roundWidth)
                    else if (fittedMedia) Modifier.width(mediaWidth + 8.dp + if (hasTail) TAIL_WIDTH else 0.dp)
                    else Modifier.widthIn(max = if (hasTail) 320.dp + TAIL_WIDTH else 320.dp))
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier),
        ) {
            Column(
                modifier =
                    Modifier.combinedClickable(
                            onClick = {
                                if (message.mimeType?.startsWith("audio/") != true) {
                                    listener.onOpenMessage(message)
                                }
                            },
                            onLongClick = { onLongPress(message) },
                        )
                        .padding(
                            start = (if (roundVideo) 0.dp else if (fittedMedia) 4.dp else 12.dp) + if (hasTail && !alignEnd) TAIL_WIDTH else 0.dp,
                            end = (if (roundVideo) 0.dp else if (fittedMedia) 4.dp else 12.dp) + if (hasTail && alignEnd) TAIL_WIDTH else 0.dp,
                            top = if (fittedMedia) 4.dp else 8.dp,
                            bottom = if (legacyMessageLayout && message.reactions.isNotEmpty()) 20.dp else 8.dp,
                        )
            ) {
                val resolvedReply = remember(message, revision, message.body, message.repliedTo) {
                    resolveReply(message)
                }
                if (resolvedReply != null) {
                    ReplyCard(original = resolvedReply.first, onClick = { onReplyCardClick(resolvedReply.first) })
                }
                val replyBody = resolvedReply?.second
                if (showMorph) {
                    MorphingMessageText(
                        old = morphFromBody!!,
                        new = newBody,
                        contentColor = contentColor,
                        blurStartAtDp = 5.dp,
                        durationMs = morphDurationMs,
                        startDelayMs = morphStartDelayMs,
                        onSettled = { morphSettled = true },
                    )
                } else if (inlineStatus) {
                    TextWithMessageStatus(
                        message, revision, contentColor, { onLongPress(message) },
                        matchBubbleWidth = resolvedReply != null,
                        bodyOverride = replyBody,
                        footer = { Column { MessageFooter(message, outgoing, revision, legacyMessageLayout = legacyMessageLayout) } },
                    )
                } else {
                    MessageContent(
                        message = message,
                        revision = revision,
                        contentColor = contentColor,
                        onLongPress = { onLongPress(message) },
                        listener = listener,
                        bodyOverride = replyBody,
                    )
                }
                // The answer of an automatic check that support asked for: when it says a new version
                // is out and it is still newer than what is installed, the phone that said so offers a
                // way into the Updates screen. It only opens it; installing is the person's own tap.
                if (outgoing) {
                    val answer = remember(message.getUuid(), revision) {
                        eu.siacs.conversations.update.SupportTracking.parseCheckAnswer(message.body)
                    }
                    val stillNewer = answer != null && answer.updateAvailable &&
                        eu.siacs.conversations.update.UpdateChecker.isNewerThanInstalled(answer.version)
                    if (stillNewer) {
                        androidx.compose.material3.FilledTonalButton(
                            onClick = { listener.onOpenUpdates() },
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            Text(stringResource(R.string.auto_check_update_button))
                        }
                    }
                }
                Column(modifier = Modifier.align(Alignment.End).then(if (fittedMedia) Modifier.fillMaxWidth().padding(horizontal = 8.dp) else Modifier)) {
                    val caption = item.caption
                    if (caption != null) {
                        CaptionBlock(
                            caption = caption,
                            revision = revision,
                            contentColor = contentColor,
                            onLongPress = { onLongPress(caption) },
                        )
                    }
                    if (!isBeingEdited && !inlineStatus) {
                        MessageFooter(
                            message = caption ?: message,
                            legacyMessageLayout = legacyMessageLayout,
                            outgoing = outgoing,
                            revision = revision,
                            statusMessage = message,
                            groupMessages = if (caption != null) listOf(message) else null,
                            caption = caption,
                        )
                    }
                }
            }
        }
        // Editing indicator: rendered outside the blurred Surface so it stays crisp
        if (isBeingEdited) {
            val infiniteTransition = rememberInfiniteTransition(label = "editingPulse")
            val alpha by infiniteTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "editingAlpha",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.editing),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                )
            }
        }
    }
}

@Composable
private fun ReplyCard(original: Message, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth().padding(bottom = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min),
        ) {
            Box(
                modifier =
                    Modifier.width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
            )
            Column(
                modifier =
                    Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = UIHelper.getMessageDisplayName(original),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = MessageUtils.replyPreview(original),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val isVisualMedia = original.type == Message.TYPE_IMAGE ||
                ((original.type == Message.TYPE_FILE || original.type == Message.TYPE_PRIVATE_FILE) &&
                    original.getMimeType()?.startsWith("video/") == true)
            if (isVisualMedia && !original.isDeleted) {
                val activity = context as? XmppActivity
                val fileBackend = activity?.xmppConnectionService?.fileBackend
                if (fileBackend != null) {
                    val thumb =
                        remember(original.getUuid()) { mutableStateOf<ImageBitmap?>(null) }
                    val sizePx = with(LocalDensity.current) { 40.dp.toPx() }.toInt()
                    LaunchedEffect(original.getUuid()) {
                        val bm =
                            withContext(Dispatchers.IO) {
                                try {
                                    fileBackend.getThumbnail(original, sizePx, false)
                                } catch (_: Exception) {
                                    null
                                }
                            }
                        if (bm != null) thumb.value = bm.asImageBitmap()
                    }
                    val bitmap = thumb.value
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier.padding(end = 6.dp)
                                    .size(40.dp)
                                    // approximates the squircle used by the View reply card
                                    .clip(RoundedCornerShape(28)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageContent(
    message: Message,
    revision: Int,
    contentColor: androidx.compose.ui.graphics.Color,
    onLongPress: () -> Unit,
    listener: ConversationScreenListener,
    bodyOverride: String? = null,
) {
    val context = LocalContext.current
    val activity = context as? XmppActivity
    val transferable = message.transferable
    // transferable.getProgress() mutates in place; reading `revision` re-triggers this read.
    val transferableProgress = remember(revision) { transferable?.getProgress() }
    val animatedProgressRaw by animateFloatAsState(
        targetValue = (transferableProgress ?: 0) / 100f,
        animationSpec = tween(durationMillis = 300),
        label = "transferProgress",
    )
    val animatedProgress = animatedProgressRaw.coerceIn(0f, 1f)

    when {
        message.isDeleted -> {
            Text(
                text = stringResource(R.string.file_deleted),
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        transferable != null && transferable.getStatus() == Transferable.STATUS_DOWNLOADING -> {
            val fp = message.fileParams
            if (fp.width > 0 && fp.height > 0) {
                DownloadingMediaPlaceholder(
                    progress = animatedProgress,
                    aspectRatio = fp.width.toFloat() / fp.height.toFloat(),
                    cropPreview = message.mimeType?.startsWith("image/") == true || message.mimeType?.startsWith("video/") == true,
                )
            } else {
                Column(modifier = Modifier.widthIn(min = 160.dp, max = 240.dp)) {
                    Text(
                        text = stringResource(
                            R.string.receiving_x_file,
                            UIHelper.getFileDescriptionString(context, message),
                            transferableProgress ?: 0,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    if ((transferableProgress ?: 0) > 0) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                        )
                    }
                }
            }
        }
        transferable != null && transferable.getStatus() == Transferable.STATUS_CHECKING -> {
            val fileDescription = UIHelper.getFileDescriptionString(context, message)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.checking_x, fileDescription),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        (transferable != null &&
            (transferable.getStatus() == Transferable.STATUS_COMPRESSING ||
                transferable.getStatus() == Transferable.STATUS_UPLOADING)) ||
            // hasBubbleThumbnailPreview(), not isMediaCell() — this decides which composable draws
            // the bubble's resting content, a broader question than "is this eligible for grid
            // grouping / the in-app viewer" (isMediaCell()). A PDF still gets a real page preview
            // here, same as a photo, just with its baked-in watermark icon so it doesn't read as
            // one — tapping it still hands off externally regardless (that's onOpenMessage()'s own
            // isMediaCell() check, untouched by this).
            (transferable == null && hasBubbleThumbnailPreview(message)) -> {
            val fp = message.fileParams
            val isVideo = message.mimeType?.startsWith("video/") == true
            val hasKnownDimensions = fp.width > 0 && fp.height > 0
            val phase = when {
                transferable?.getStatus() == Transferable.STATUS_COMPRESSING -> MediaBubblePhase.COMPRESSING
                else -> MediaBubblePhase.MEDIA
            }
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(350)) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "mediaBubblePhase",
            ) { animatedPhase ->
                when (animatedPhase) {
                    MediaBubblePhase.COMPRESSING ->
                        CompressingVideoPlaceholder(progress = animatedProgress)
                    // Uploading and sent share one persistent MediaThumbnailBubble instance —
                    // toggling `uploading` doesn't remount it, so its own internal overlays
                    // (upload scrim/spinner, play button) are the only things that animate.
                    // The base image/video itself never re-enters AnimatedContent's transition,
                    // which is what was making the whole bubble zoom instead of just the badge.
                    MediaBubblePhase.MEDIA ->
                        if (hasKnownDimensions) {
                            val uploading = transferable?.getStatus() == Transferable.STATUS_UPLOADING
                            MediaThumbnailBubble(
                                message = message,
                                isVideo = isVideo,
                                aspectRatio = fp.width.toFloat() / fp.height.toFloat(),
                                uploading = uploading,
                                // The spinner's own AnimatedVisibility content stays composed
                                // through its exit animation — hold progress at 1 once sent so
                                // it doesn't visibly reset to 0 while fading/scaling away.
                                progress = if (uploading) animatedProgress else 1f,
                                onOpen = if (uploading) null else { { listener.onOpenMessage(message) } },
                                onLongPress = if (uploading) null else onLongPress,
                            )
                        } else {
                            Column(modifier = Modifier.widthIn(min = 160.dp, max = 240.dp)) {
                                Text(
                                    text = stringResource(R.string.sending_file, transferableProgress ?: 0),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                                )
                            }
                        }
                }
            }
        }
        message.isFileOrImage &&
            !message.isDeleted &&
            message.mimeType?.startsWith("audio/") == true -> {
            AudioMessageContent(message)
        }
        (message.isFileOrImage || transferable != null) &&
            message.encryption != Message.ENCRYPTION_PGP &&
            message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED &&
            (MessageUtils.unInitiatedButKnownSize(message) ||
                (transferable != null && transferable.getStatus() != Transferable.STATUS_UPLOADING)) -> {
            // A pending Jingle (P2P) file offer arrives as a bare TYPE_TEXT message —
            // setFileOffer() never flips message.type to TYPE_FILE/TYPE_IMAGE before the user
            // accepts — so isFileOrImage alone would skip this branch entirely for P2P offers,
            // even though transferable.getStatus() == STATUS_OFFER, falling through to the
            // final LinkifiedMessageText(body="") case: an empty bubble with no accept button.
            val fileDescription = UIHelper.getFileDescriptionString(context, message)
            when {
                MessageUtils.unInitiatedButKnownSize(message) ||
                    transferable?.getStatus() == Transferable.STATUS_OFFER ->
                    FileActionRow(
                        iconRes = R.drawable.ic_download_24dp,
                        label = stringResource(R.string.download_x_file, fileDescription),
                        onClick = { listener.onDownloadMessage(message) },
                    )
                transferable?.getStatus() == Transferable.STATUS_OFFER_CHECK_FILESIZE ->
                    FileActionRow(
                        iconRes = R.drawable.ic_download_24dp,
                        label = stringResource(R.string.check_x_filesize, fileDescription),
                        onClick = { listener.onDownloadMessage(message) },
                    )
                transferable?.getStatus() == Transferable.STATUS_CHECKING ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.checking_x, fileDescription),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                transferable?.getStatus() == Transferable.STATUS_FAILED ->
                    FileActionRow(
                        iconRes = R.drawable.ic_error_24dp,
                        label = stringResource(R.string.file_transmission_failed),
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { listener.onDownloadMessage(message) },
                    )
                transferable?.getStatus() == Transferable.STATUS_CANCELLED ->
                    FileActionRow(
                        iconRes = R.drawable.ic_cancel_24dp,
                        label = stringResource(R.string.file_transmission_cancelled),
                        onClick = { listener.onDownloadMessage(message) },
                    )
                else ->
                    FileActionRow(
                        iconRes = R.drawable.ic_attach_file_24dp,
                        label = fileDescription,
                    )
            }
        }
        message.isFileOrImage && !message.isDeleted && isVCardMime(message.mimeType) &&
            message.encryption != Message.ENCRYPTION_PGP &&
            message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED &&
            vcardOf(message, activity) != null -> {
            // A shared phone contact: a card with the name and the numbers; the button opens it in Contacts.
            ContactCard(
                contact = vcardOf(message, activity)!!,
                actionLabel = stringResource(R.string.contact_card_save),
                onAction = { listener.onOpenMessage(message) },
            )
        }
        message.isFileOrImage &&
            message.encryption != Message.ENCRYPTION_PGP &&
            message.encryption != Message.ENCRYPTION_DECRYPTION_FAILED -> {
            FileActionRow(
                iconRes = R.drawable.ic_attach_file_24dp,
                label = UIHelper.getAttachmentOpenLabel(context, message),
                onClick = { listener.onOpenMessage(message) },
            )
        }
        !message.isFileOrImage && parseImpulseContact(message.body) != null -> {
            // A shared Impulse contact: a card with the name, and the username in brackets.
            val shared = remember(message.getUuid(), revision) { parseImpulseContact(message.body) }
            if (shared != null) {
                val address = shared.username
                // Your own contact sent back to you: the button opens that account, not a chat with yourself.
                val isOwnAccount = address != null && activity?.xmppConnectionService?.accounts?.any {
                    it.getJid().asBareJid().toString().equals(address, ignoreCase = true)
                } == true
                ContactCard(
                    contact = shared,
                    actionLabel = stringResource(if (isOwnAccount) R.string.contact_card_open_account else R.string.contact_card_message),
                    onAction = if (address != null) ({ openUrl(context, "xmpp:$address") }) else null,
                    secondaryLabel = stringResource(R.string.save_to_contact),
                    onSecondary = if (address != null && activity != null && !isOwnAccount) ({
                        AddToAddressBookDialogFragment.show(activity, shared.name, address, null)
                    }) else null,
                )
            }
        }
        message.isGeoUri -> {
            FileRow(
                iconRes = R.drawable.ic_location_pin_24dp,
                label = stringResource(R.string.location),
            )
        }
        message.treatAsDownloadable() -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { listener.onDownloadMessage(message) },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download_24dp),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = UIHelper.getMessagePreview(context, message).first.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        message.type == Message.TYPE_RTP_SESSION -> {
            FileRow(
                iconRes = R.drawable.ic_call_24dp,
                label = UIHelper.getMessagePreview(context, message).first.toString(),
            )
        }
        message.encryption == Message.ENCRYPTION_AXOLOTL_NOT_FOR_THIS_DEVICE -> {
            Text(
                text = stringResource(R.string.not_encrypted_for_this_device),
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        message.encryption == Message.ENCRYPTION_AXOLOTL_FAILED -> {
            Text(
                text = stringResource(R.string.omemo_decryption_failed),
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        message.encryption == Message.ENCRYPTION_DECRYPTION_FAILED -> {
            Text(
                text = stringResource(R.string.decryption_failed),
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        message.bodyIsOnlyEmojis() && message.type != Message.TYPE_PRIVATE -> {
            val emojiText = message.body?.trim() ?: ""
            val scale = if (eu.siacs.conversations.utils.Emoticons.isEmoji(emojiText)) 3.0f else 2.0f
            Text(
                text = emojiText,
                fontSize = (16f * scale * AppearanceState.textScale).sp,
                lineHeight = (16f * scale * AppearanceState.textScale * 1.2f).sp,
            )
        }
        else -> {
            LinkifiedMessageText(
                message = message,
                revision = revision,
                contentColor = contentColor,
                onLongPress = onLongPress,
                bodyOverride = bodyOverride,
            )
        }
    }
}

private fun formatAudioTime(millis: Int): String {
    val totalSeconds = millis / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

/** Inline audio player: play/pause button, seek bar and time, all inside the bubble. */
@Composable
private fun AudioMessageContent(message: Message) {
    val context = LocalContext.current
    val activity = context as? XmppActivity
    val file =
        remember(message.getUuid()) {
            try {
                if (message.conversation is DemoConversation) message.relativeFilePath?.file()
                else activity?.xmppConnectionService?.fileBackend?.getFile(message)
            } catch (_: Exception) {
                null
            }
        }
    if (file == null || !file.exists()) {
        FileRow(
            iconRes = R.drawable.ic_mic_24dp,
            label = UIHelper.getFileDescriptionString(context, message),
        )
        return
    }

    val uuid = message.getUuid() ?: return
    val playing = AudioPlaybackController.activeUuid == uuid && AudioPlaybackController.isPlaying
    var tick by remember(uuid) { mutableIntStateOf(0) }
    // Also keyed on `playing`: the ticker below only advances while playing, so without this,
    // positionMs would freeze at its last ticked value instead of reflecting the reset to 0
    // that happens on natural completion (or the paused position on a manual pause).
    val positionMs = remember(uuid, tick, playing) { AudioPlaybackController.positionFor(uuid) }
    val durationMs =
        AudioPlaybackController.durations[uuid] ?: (message.fileParams?.runtime ?: 0)

    // Peer listen status (outgoing 1:1 voice messages): while the peer is LISTENING, this
    // ticker advances the locally-extrapolated position (wall-clock maps 1:1 to playback
    // position at 1x speed). If the estimate overruns the duration without a "listened"
    // confirmation arriving, we genuinely don't know where they are — flip to UNKNOWN.
    val isOutgoing = message.status != Message.STATUS_RECEIVED
    // In-memory state wins; the persisted terminal LISTENED is the across-restarts fallback.
    val peer =
        if (isOutgoing) {
            ListenStatusManager.peerStates[uuid]
                ?: if (message.listenStatus == Message.LISTEN_STATUS_LISTENED)
                    ListenStatusManager.PeerState(
                        ListenStatusManager.State.LISTENED, 0L, Long.MAX_VALUE
                    )
                else null
        } else null
    var peerTick by remember(uuid) { mutableIntStateOf(0) }
    LaunchedEffect(uuid, peer?.state) {
        while (ListenStatusManager.peerStates[uuid]?.state == ListenStatusManager.State.LISTENING) {
            peerTick++
            if (durationMs > 0 &&
                ListenStatusManager.estimatedListenedMs(uuid) > durationMs + 4000L
            ) {
                ListenStatusManager.markUnknown(uuid)
                break
            }
            kotlinx.coroutines.delay(250)
        }
    }
    val peerFraction =
        if (peer == null || durationMs <= 0) 0f
        else {
            @Suppress("UNUSED_EXPRESSION") peerTick
            when (peer.state) {
                ListenStatusManager.State.LISTENED, ListenStatusManager.State.UNKNOWN -> 1f
                else ->
                    (ListenStatusManager.estimatedListenedMs(uuid).toFloat() / durationMs)
                        .coerceIn(0f, 1f)
            }
        }
    // Local playback owns the track whenever it has any position; otherwise (idle outgoing
    // bubble) the track becomes the peer-progress display, moving entirely natively — same
    // slider, same thumb, only the fill value and colors are driven by the peer state.
    val localOwnsTrack = playing || positionMs > 0

    LaunchedEffect(uuid) {
        AudioPlaybackController.onRowEnteredComposition(uuid, file)
    }

    androidx.compose.runtime.DisposableEffect(uuid) {
        onDispose { AudioPlaybackController.onRowLeftComposition(uuid) }
    }

    LaunchedEffect(playing) {
        while (playing) {
            tick++
            kotlinx.coroutines.delay(250)
        }
    }

    // Spring-animated seek position — ticks land every 250ms, which without this reads as a
    // jump cut rather than smooth motion (especially obvious on short messages, and on the
    // reset to 0 after natural completion). Snap instantly while the user is actively dragging
    // so direct manipulation stays 1:1; animate the rest of the time. Animatable.animateTo
    // naturally re-targets mid-flight if ticks arrive back-to-back, so stacked updates stay
    // smooth instead of restarting the animation from scratch.
    val rawFraction =
        if (durationMs <= 0) 0f
        else if (localOwnsTrack) positionMs.toFloat() / durationMs
        else peerFraction
    val sliderInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    var isDraggingSlider by remember { mutableStateOf(false) }
    LaunchedEffect(sliderInteractionSource) {
        sliderInteractionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.DragInteraction.Start -> isDraggingSlider = true
                is androidx.compose.foundation.interaction.DragInteraction.Stop,
                is androidx.compose.foundation.interaction.DragInteraction.Cancel -> isDraggingSlider = false
            }
        }
    }
    val animatedFraction = remember(uuid) { Animatable(rawFraction) }
    LaunchedEffect(rawFraction, isDraggingSlider) {
        if (isDraggingSlider) {
            animatedFraction.snapTo(rawFraction)
        } else {
            animatedFraction.animateTo(
                rawFraction,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            )
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(232.dp)) {
        FilledIconButton(
            onClick = { AudioPlaybackController.toggle(uuid, file) },
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                painter =
                    painterResource(
                        if (playing) R.drawable.ic_pause_24dp else R.drawable.ic_play_arrow_24dp
                    ),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
        // Thumb is short while idle, taller while playing — spring-animated between the two,
        // reusing SliderDefaults.Thumb's own thumbSize param rather than a custom control.
        val thumbHeight by
            androidx.compose.animation.core.animateDpAsState(
                targetValue = if (playing) 44.dp else 20.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                label = "audioThumbHeight",
            )
        // Two-tone track: the filled left side is "what has been listened to" — white with a
        // small primary tint, whether that's local playback (incoming) or the peer's
        // extrapolated progress (outgoing). Pure white read as too high-contrast; a light touch
        // of tint softens it without going back to looking gray. UNKNOWN swaps the fill to a
        // white-with-error tint. The unfilled right side keeps the default muted inactive color
        // ("not listened").
        val listenedTint =
            androidx.compose.ui.graphics.lerp(
                Color.White, MaterialTheme.colorScheme.primary, 0.08f
            )
        val unknownTint =
            androidx.compose.ui.graphics.lerp(
                Color.White, MaterialTheme.colorScheme.error, 0.22f
            )
        val activeTrackColor by
            androidx.compose.animation.animateColorAsState(
                targetValue =
                    if (!localOwnsTrack && peer?.state == ListenStatusManager.State.UNKNOWN)
                        unknownTint
                    else listenedTint,
                animationSpec = spring(stiffness = 1600f, dampingRatio = 1.0f),
                label = "audioTrackColor",
            )
        androidx.compose.material3.Slider(
            value = animatedFraction.value,
            onValueChange = { fraction ->
                val target = (fraction * durationMs).toInt()
                AudioPlaybackController.seekTo(uuid, target)
                tick++
            },
            interactionSource = sliderInteractionSource,
            colors =
                androidx.compose.material3.SliderDefaults.colors(
                    activeTrackColor = activeTrackColor,
                ),
            thumb = { sliderState ->
                androidx.compose.material3.SliderDefaults.Thumb(
                    interactionSource = sliderInteractionSource,
                    sliderState = sliderState,
                    thumbSize = androidx.compose.ui.unit.DpSize(4.dp, thumbHeight),
                )
            },
            track = { sliderState ->
                // The default stop-indicator dot at the track's end reuses activeTrackColor,
                // which we've tinted near-white — against that, or against a light theme's
                // inactive track, the dot loses contrast and effectively disappears. Draw it
                // with a fixed, always-visible color instead, independent of listen-status tint.
                val dotColor = MaterialTheme.colorScheme.onSurfaceVariant
                val dotRadiusPx =
                    with(androidx.compose.ui.platform.LocalDensity.current) {
                        (androidx.compose.material3.SliderDefaults.TrackStopIndicatorSize / 2).toPx()
                    }
                androidx.compose.material3.SliderDefaults.Track(
                    sliderState = sliderState,
                    colors =
                        androidx.compose.material3.SliderDefaults.colors(
                            activeTrackColor = activeTrackColor,
                        ),
                    drawStopIndicator = { offset ->
                        drawCircle(color = dotColor, radius = dotRadiusPx, center = offset)
                    },
                )
            },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Text(
            text =
                formatAudioTime(
                    if (playing || positionMs > 0) positionMs else durationMs
                ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (AudioPlaybackController.failedMessages[uuid] == true) {
        Text(stringResource(R.string.audio_playback_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error, modifier = Modifier.width(232.dp))
    }
}

@Composable
private fun FileRow(iconRes: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompressingVideoPlaceholder(progress: Float) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .widthIn(max = 280.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_videocam_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.transcoding_video),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(8.dp))
            if (progress > 0f) {
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = primary,
                    trackColor = primary.copy(alpha = 0.20f),
                )
            } else {
                LinearWavyProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = primary,
                    trackColor = primary.copy(alpha = 0.20f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadingMediaPlaceholder(progress: Float, aspectRatio: Float, cropPreview: Boolean = false) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .then(if (cropPreview) Modifier.fillMaxWidth() else Modifier.widthIn(max = 280.dp))
            .aspectRatio(aspectRatio.coerceIn(if (cropPreview) 0.75f else 0.25f, 4f))
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        CircularWavyProgressIndicator(
            progress = { progress },
            modifier = Modifier.size(56.dp),
            color = primary,
            trackColor = primary.copy(alpha = 0.20f),
        )
    }
}

private enum class MediaBubblePhase { COMPRESSING, MEDIA }

/** Image/video bubble shared by the uploading and sent states — same box, same aspect ratio,
 * same [ThumbnailCache]-backed bitmap throughout, so finishing an upload never remounts a fresh
 * composable that has to redecode a thumbnail it already had a frame earlier. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaThumbnailBubble(
    message: Message,
    isVideo: Boolean,
    aspectRatio: Float,
    uploading: Boolean,
    progress: Float,
    onOpen: (() -> Unit)?,
    onLongPress: (() -> Unit)?,
) {
    val context = LocalContext.current
    val activity = context as? XmppActivity
    val fileBackend = if (message.conversation is DemoConversation) null else activity?.xmppConnectionService?.fileBackend
    val uuid = message.getUuid()

    val videoFile = if (uploading && isVideo) {
        remember(uuid) {
            try { fileBackend?.getFile(message) } catch (_: Exception) { null }
        }
    } else null

    val round = message.isRoundVideo()
    val roundFile = if (round && !uploading) remember(uuid, fileBackend) {
        runCatching { fileBackend?.getFile(message)?.takeIf { it.isFile } }.getOrNull()
    } else null
    val playingRound = uuid != null && AudioPlaybackController.roundVideoUuid == uuid
    var roundWasPlaying by remember(uuid) { mutableStateOf(false) }
    val service = activity?.xmppConnectionService
    fun reportRoundPause() {
        if (roundWasPlaying) {
            roundWasPlaying = false
            ViewStatusManager.reportVideo(service, message, ViewStatusManager.WIRE_PAUSED)
        }
    }
    LaunchedEffect(playingRound) { if (!playingRound) reportRoundPause() }
    var roundSeek by remember(uuid) { mutableStateOf<RoundVideoSeek?>(null) }
    val roundPosition = uuid?.let { AudioPlaybackController.roundVideoProgress[it] }
    val roundProgress = roundPosition ?: 0f
    if (roundFile != null && uuid != null) {
        DisposableEffect(uuid) {
            onDispose {
                reportRoundPause()
                AudioPlaybackController.pauseRoundVideo(uuid)
            }
        }
    }
    val rawRatio = aspectRatio.coerceAtLeast(0.01f)
    val cropScale = if (message.mimeType == "application/pdf") 1f else maxOf(1f, 0.75f / rawRatio)
    val sizePx = with(LocalDensity.current) { (280.dp.toPx() * cropScale).toInt().coerceAtMost(2048) }
    val thumbnailKey = uuid?.let { "$it#bubble#$sizePx" }
    val demoBitmap = if (message.conversation is DemoConversation) remember {
        android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.demo_example_photo).asImageBitmap()
    } else null
    val cachedBitmap = demoBitmap ?: ThumbnailCache.get(thumbnailKey)
    if (cachedBitmap == null && fileBackend != null) {
        // For video, this bubble draws its own animated play affordance below, so the baked-in
        // overlay FileBackend normally adds would double up — suppressed. PDFs have no Compose-
        // native overlay of their own here, so they still need the baked-in "open PDF" watermark
        // to read as a document rather than a photo; only video opts out.
        LaunchedEffect(thumbnailKey) {
            val bm = withContext(Dispatchers.IO) {
                try {
                    fileBackend.getThumbnail(message, sizePx, false, !isVideo)
                } catch (_: Exception) {
                    null
                }
            }
            if (bm != null) ThumbnailCache.put(thumbnailKey, bm.asImageBitmap())
        }
    }

    val playerRef = remember(uuid) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(uuid) {
        onDispose {
            val mp = playerRef.value
            playerRef.value = null
            mp?.release()
        }
    }

    // Liquid glass experiment: the play affordance of a video is a glass circle that bends the
    // thumbnail under it. Only the picture is recorded as what it looks through (the button is
    // beside the picture, not inside it, so it never looks at itself).
    val glassPlay = isVideo && rememberLiquidGlassEnabled() && cachedBitmap != null && videoFile == null
    val thumbBackdrop = if (glassPlay) rememberLayerBackdrop() else null
    val thumbStack = thumbBackdrop?.let { rememberGlassStack(it, adaptive = true) }

    Box(
        modifier = Modifier
            .then(when {
                round -> Modifier.fillMaxWidth().aspectRatio(1f)
                message.mimeType == "application/pdf" -> Modifier.widthIn(max = 280.dp).heightIn(max = 310.dp).aspectRatio(aspectRatio.coerceIn(0.25f, 4f))
                else -> Modifier.fillMaxWidth().aspectRatio(aspectRatio.coerceIn(0.75f, 4f))
            })
            .clip(if (round) CircleShape else RoundedCornerShape(12.dp))
            .let { base ->
                if (onOpen != null) {
                    base.combinedClickable(onClick = {
                        if (roundFile != null && uuid != null) {
                            if (playingRound) AudioPlaybackController.pauseRoundVideo(uuid)
                            else {
                                AudioPlaybackController.playRoundVideo(uuid)
                            }
                        } else onOpen()
                    }, onLongClick = onLongPress ?: {})
                } else base
            },
        contentAlignment = Alignment.Center,
    ) {
        if ((roundPosition != null || playingRound) && roundFile != null && uuid != null) {
            RoundVideoPlayback(
                roundFile, playingRound,
                onStop = { AudioPlaybackController.pauseRoundVideo(uuid) },
                onProgress = {
                    if (AudioPlaybackController.roundVideoProgress.containsKey(uuid)) {
                        AudioPlaybackController.roundVideoProgress[uuid] = it
                    }
                },
                seek = roundSeek,
                initialProgress = roundProgress,
                onStarted = {
                    roundWasPlaying = true
                    ViewStatusManager.reportVideo(service, message, ViewStatusManager.WIRE_VIEWING)
                },
                onFinished = {
                    roundWasPlaying = false
                    roundSeek = null
                    AudioPlaybackController.resetRoundVideo(uuid)
                    ViewStatusManager.reportVideo(service, message, ViewStatusManager.WIRE_VIEWED)
                    AudioPlaybackController.onCompletion?.invoke(uuid)
                },
            )
        } else if (videoFile != null) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        fun updatePreviewCrop(mp: MediaPlayer) {
                            if (width <= 0 || height <= 0 || mp.videoWidth <= 0 || mp.videoHeight <= 0) return
                            val scale = maxOf(width.toFloat() / mp.videoWidth, height.toFloat() / mp.videoHeight)
                            setTransform(android.graphics.Matrix().apply {
                                setScale(scale * mp.videoWidth / width, scale * mp.videoHeight / height,
                                    width / 2f, height / 2f)
                            })
                        }
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val mp = MediaPlayer()
                                try {
                                    mp.setDataSource(videoFile.absolutePath)
                                    mp.setSurface(Surface(st))
                                    mp.setVolume(0f, 0f)
                                    mp.isLooping = true
                                    mp.prepareAsync()
                                    mp.setOnPreparedListener { updatePreviewCrop(it); it.start() }
                                    playerRef.value = mp
                                } catch (_: Exception) {
                                    mp.release()
                                }
                            }
                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                playerRef.value?.let { updatePreviewCrop(it) }
                            }
                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                val mp = playerRef.value
                                playerRef.value = null
                                mp?.release()
                                return true
                            }
                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else if (cachedBitmap != null) {
            Image(
                bitmap = cachedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .then(if (thumbBackdrop != null) Modifier.layerBackdrop(thumbBackdrop).background(MaterialTheme.colorScheme.surfaceContainerHigh) else Modifier),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        }

        // Scrim and spinner are two separate AnimatedVisibilitys, not one: the scrim covers the
        // whole bubble, so scaling it down along with the spinner made the darkening itself
        // visibly shrink toward the center — a "zooming" darkening, not what was intended. Only
        // the spinner (the actual loading indicator) scales away; the scrim just fades.
        AnimatedVisibility(
            visible = uploading,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(200)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f)),
            )
        }
        AnimatedVisibility(
            visible = uploading,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.6f, animationSpec = tween(200)),
        ) {
            CircularWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(56.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.30f),
            )
        }

        if (roundFile != null && uuid != null && (roundPosition != null || playingRound)) {
            RoundVideoProgressRing(roundProgress, playingRound) {
                if (AudioPlaybackController.roundVideoProgress.containsKey(uuid)) {
                    AudioPlaybackController.roundVideoProgress[uuid] = it
                    roundSeek = RoundVideoSeek(it)
                }
            }
            if (!playingRound) {
                IconButton(
                    onClick = {
                        roundWasPlaying = false
                        roundSeek = null
                        AudioPlaybackController.resetRoundVideo(uuid)
                        // Clearing the live receipt reveals any previously persisted watched receipt.
                        ViewStatusManager.reportVideo(service, message, ViewStatusManager.WIRE_NOT_VIEWED)
                    },
                    modifier = Modifier.align(Alignment.Center).offset(x = 53.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_replay_24dp),
                        stringResource(R.string.round_video_restart), tint = Color.White)
                }
            }
        }

        // Play affordance for a finished video — its own beat, delayed to land only once the
        // scrim above has fully cleared, never blended with it.
        AnimatedVisibility(
            visible = !uploading && isVideo && !playingRound,
            enter = fadeIn(tween(220, delayMillis = 260)) +
                scaleIn(
                    initialScale = 0.4f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ),
            exit = fadeOut(tween(120)),
        ) {
            if (thumbStack != null) {
                // Not a button of its own: a tap on it is a tap on the thumbnail (it opens the
                // viewer), so it is a plain glass panel.
                LiquidGlassPanel(
                    glass = thumbStack,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    surfaceColor = Color.Transparent,
                    style = LiquidGlassStyle.Button,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(56.dp),
                ) {
                    eu.siacs.conversations.ui.glass.InkRegion {
                        Icon(
                            painter = painterResource(R.drawable.ic_play_arrow_24dp),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_arrow_24dp),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

/** Material 3 Expressive pill-shaped row for file/transfer affordances inside a bubble. */
@Composable
private fun FileActionRow(
    iconRes: Int,
    label: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = tint)
        }
    }
}

/** The text sent with photos, inside their bubble; a caption that could not go says why. */
@Composable
private fun CaptionBlock(
    caption: Message,
    revision: Int,
    contentColor: Color,
    onLongPress: () -> Unit,
) {
    Column(modifier = Modifier.padding(top = 6.dp)) {
        LinkifiedMessageText(
            message = caption,
            revision = revision,
            contentColor = contentColor,
            onLongPress = onLongPress,
        )
        val error = if (caption.status == Message.STATUS_SEND_FAILED &&
            caption.errorMessage != Message.ERROR_MESSAGE_CANCELLED
        ) caption.errorMessage else null
        if (!error.isNullOrBlank()) {
            Text(
                text = displayError(error),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.MessageFooter(
    message: Message,
    outgoing: Boolean,
    revision: Int,
    legacyMessageLayout: Boolean = false,
    // Drives the status icon/checkmark only — [message] itself still drives the time/size text.
    // Defaults to [message] so every single-message call site is unaffected; a grid tile passes
    // in its own "weakest link" representative instead (see groupStatusRepresentative) so the
    // tile's status reflects the whole batch rather than whichever message the footer happens to
    // be attached to.
    statusMessage: Message = message,
    // (sentCount, total) for a grouped-media tile still in flight — e.g. "2 of 3 sent" while the
    // group's weakest-link status keeps the checkmark itself pinned on "uploading". Null for every
    // single-message call site and once the whole group has finished.
    groupSentCount: Pair<Int, Int>? = null,
    // The whole batch for a grid tile (null for single messages). The status icons summarize all
    // of it -- see summarizeStatus -- instead of only the footer's own last message.
    groupMessages: List<Message>? = null,
    // The text sent with the photos (shown inside their bubble): its status is the bubble's.
    caption: Message? = null,
) {
    // Message is a mutated-in-place Java entity; reading `revision` here is what
    // makes Compose re-read message.status after an in-place status change.
    val status = remember(revision) { statusMessage.status }
    val context = LocalContext.current
    // Mirrors the legacy MessageAdapter footer, which joined the file size into the same
    // time/status line (e.g. "1.2 MiB · 14:03") instead of only showing it on the download row.
    val fileSize = remember(revision) {
        val transferable = message.transferable
        if (message.isFileOrImage || transferable != null || MessageUtils.unInitiatedButKnownSize(message)) {
            message.fileParams.size?.let { UIHelper.filesizeToString(it) }
        } else null
    }
    val timeText = DateUtils.formatDateTime(context, message.timeSent, DateUtils.FORMAT_SHOW_TIME)
    // Voice-message listen status, leftmost in the "status · size · time" line for the one state
    // that still uses text (the incoming "have I listened to this yet" case) plus a "Paused"
    // label alongside the (still-showing, just frozen) headphone badge. LISTENING/LISTENED/
    // UNKNOWN/PAUSED all render the animated headphone badge (listenIconState below) instead of a
    // checkmark — NOT_LISTENED gets neither badge nor label, falls back to the plain checkmark
    // like any other outgoing message.
    val footerUuid = message.getUuid()
    val isAudio = message.mimeType?.startsWith("audio/") == true
    val outgoingPeerState: ListenStatusManager.State? =
        if (!isAudio || footerUuid == null || !outgoing ||
            message.conversation.getMode() != Conversational.MODE_SINGLE
        ) {
            null
        } else {
            ListenStatusManager.peerStates[footerUuid]?.state
                ?: if (message.listenStatus == Message.LISTEN_STATUS_LISTENED)
                    ListenStatusManager.State.LISTENED
                else null
        }
    val listenIconState: ListenStatusManager.State? = when (outgoingPeerState) {
        ListenStatusManager.State.LISTENING,
        ListenStatusManager.State.LISTENED,
        ListenStatusManager.State.UNKNOWN,
        ListenStatusManager.State.PAUSED -> outgoingPeerState
        else -> null
    }
    // Everything the status icons show (error, eye, checkmark family) for this message or the
    // whole batch, plus the "viewed 2 of 4" counts, in one place. See summarizeStatus.
    val statusSummary =
        if (outgoing && statusMessage.type != Message.TYPE_RTP_SESSION) {
            val photos = summarizeStatus(
                groupMessages ?: listOf(statusMessage),
                if (groupMessages == null) listenIconState else null,
            )
            if (caption == null) {
                photos
            } else {
                // The caption speaks for the bubble (paused while the photos go, then its own dots
                // and checks); what is known only about the photos -- one failed, how many were
                // seen -- is kept next to it.
                val text = summarizeStatus(listOf(caption), null)
                val settled = text.phase != CheckmarkPhase.PAUSED && text.phase != CheckmarkPhase.WAITING &&
                    text.phase != CheckmarkPhase.UPLOADING
                val eye = if (settled) photos.eye else null
                StatusSummary(
                    error = text.error ?: photos.error,
                    eye = eye,
                    phase = if (eye != null) null else text.phase,
                    viewedCount = photos.viewedCount,
                    viewableCount = photos.viewableCount,
                )
            }
        } else null
    val viewProgressLabel = statusSummary?.let {
        if (it.viewableCount > 1 && it.viewedCount in 1 until it.viewableCount)
            stringResource(R.string.group_view_progress, it.viewedCount, it.viewableCount)
        else null
    }
    val listenLabel: String? =
        if (!isAudio || footerUuid == null) {
            null
        } else if (outgoing) {
            if (outgoingPeerState == ListenStatusManager.State.PAUSED)
                stringResource(R.string.listen_status_paused)
            else null
        } else {
            if (ListenStatusManager.localListened[footerUuid] == true ||
                message.listenStatus == Message.LISTEN_STATUS_LISTENED
            ) null
            else stringResource(R.string.listen_status_not_listened)
        }
    // The "whispered"/"to X" label lives only here now (not inline in the body) so it reads the
    // same way for every private message, text or file/image, without crowding the message text.
    val privateLabel = if (!message.isPrivateMessage()) {
        null
    } else if (outgoing) {
        stringResource(R.string.private_message_to, message.counterpart?.resource ?: "")
    } else {
        stringResource(R.string.private_message)
    }
    val privateLabelColor = privateLabel?.let { Color(UIHelper.getColorForName(it)) }
    // "2 of 3 sent" — the group's own weakest-link checkmark stays pinned on "uploading" until
    // *every* photo has gone through (see groupStatusRepresentative), which on its own just reads
    // as one static spinner no matter how much of the batch has actually finished. Null once done.
    val groupProgressLabel = groupSentCount?.let { (sent, total) ->
        if (sent < total) stringResource(R.string.group_upload_progress, sent, total) else null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
    ) {
        val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
        val footerText = remember(
            groupProgressLabel, viewProgressLabel, listenLabel, privateLabel, privateLabelColor, fileSize, timeText, onSurfaceVariant,
        ) {
            val segments = buildList<Pair<String, Color?>> {
                groupProgressLabel?.let { add(it to null) }
                viewProgressLabel?.let { add(it to null) }
                listenLabel?.let { add(it to null) }
                privateLabel?.let { add(it to privateLabelColor) }
                fileSize?.let { add(it to null) }
                add(timeText to null)
            }
            buildAnnotatedString {
                segments.forEachIndexed { index, (text, color) ->
                    if (index > 0) append(" · ")
                    if (color != null) {
                        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
                            append(text)
                        }
                    } else {
                        append(text)
                    }
                }
            }
        }
        Text(
            text = footerText,
            style = MaterialTheme.typography.labelSmall,
            color = if (legacyMessageLayout) onSurfaceVariant else onSurfaceVariant.copy(alpha = 0.8f),
        )
        if (message.edited()) {
            Spacer(Modifier.width(4.dp))
            Icon(
                painter = painterResource(R.drawable.ic_edit_24dp),
                contentDescription = stringResource(R.string.correct_message),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
        }
        if (message.encryption != Message.ENCRYPTION_NONE) {
            Spacer(Modifier.width(4.dp))
            Icon(
                painter = painterResource(R.drawable.ic_lock_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
        }
        if (statusSummary != null) OutgoingStatusIcons(statusSummary)
    }
}

/**
 * What an outgoing message's (or a whole batch's) status icons should show, in two independent
 * slots shown side by side at full size:
 *  - [error]: some message genuinely failed (a deliberate cancel is not an error -- it stays a
 *    checkmark-family glyph). Lower priority than anything happening live, so it sits to the LEFT.
 *  - the checkmark family, always on the RIGHT, either [eye] (view status: gray while any photo is
 *    open right now, a terminal color once every one has been seen) or [phase] (waiting/uploading/
 *    p2p/sent/delivered/read/cancelled/listening...; the batch's weakest link among the messages
 *    that did not fail). At most one of the two is non-null.
 * [viewedCount]/[viewableCount] feed the footer's "2 of 4 viewed" label.
 */
internal class StatusSummary(
    val error: Message?,
    val eye: ViewStatusManager.State?,
    val phase: CheckmarkPhase?,
    val viewedCount: Int,
    val viewableCount: Int,
    /** The message the icon stands for (the batch's least-progressed one): the legend shows when each step was reached. */
    val representative: Message? = null,
) {
    val isEmpty: Boolean get() = error == null && eye == null && phase == null
}

private fun isGenuineFailure(m: Message): Boolean =
    m.status == Message.STATUS_SEND_FAILED && m.errorMessage != Message.ERROR_MESSAGE_CANCELLED

private fun isViewableMedia(m: Message): Boolean =
    m.type == Message.TYPE_IMAGE || (m.isFileOrImage && m.mimeType?.startsWith("video/") == true)

private fun viewStateOf(m: Message): ViewStatusManager.State? {
    val uuid = m.getUuid() ?: return null
    return ViewStatusManager.peerStates[uuid]?.takeUnless {
        m.isRoundVideo() && it == ViewStatusManager.State.UNKNOWN
    } ?: if (m.viewStatus == Message.VIEW_STATUS_VIEWED) ViewStatusManager.State.VIEWED else null
}

/** [listenState] is only meaningful for a single voice message (batches never hold audio). */
internal fun summarizeStatus(
    messages: List<Message>,
    listenState: ListenStatusManager.State?,
): StatusSummary {
    val failed = messages.firstOrNull(::isGenuineFailure)
    val rest = messages.filterNot(::isGenuineFailure)
    if (rest.isEmpty()) return StatusSummary(failed, null, null, 0, 0)

    val oneToOne = rest.first().conversation.getMode() == Conversational.MODE_SINGLE
    val viewable = if (oneToOne) rest.filter(::isViewableMedia) else emptyList()
    val states = viewable.map(::viewStateOf)
    val seen = states.count {
        it == ViewStatusManager.State.VIEWED ||
            it == ViewStatusManager.State.HALF_VIEWED
    }
    val representative = groupStatusRepresentative(rest)
    val basePhase = voiceCheckmarkPhase(
        checkmarkPhaseForStatus(
            representative.status,
            representative.transferable,
            representative.errorMessage,
        ),
        listenState,
    )
    val eye: ViewStatusManager.State? = when {
        // Real time wins: someone has one of these open right now.
        states.any { it == ViewStatusManager.State.VIEWING } -> ViewStatusManager.State.VIEWING
        states.any { it == ViewStatusManager.State.PAUSED } -> ViewStatusManager.State.PAUSED
        states.any { it == ViewStatusManager.State.UNKNOWN } -> ViewStatusManager.State.UNKNOWN
        // Terminal only once EVERY message in the batch has a verdict; the color is the least
        // confident one among them.
        viewable.isNotEmpty() && viewable.size == rest.size && seen == viewable.size ->
            when {
                states.all { it == ViewStatusManager.State.VIEWED } -> ViewStatusManager.State.VIEWED
                states.any { it == ViewStatusManager.State.UNKNOWN } -> ViewStatusManager.State.UNKNOWN
                else -> ViewStatusManager.State.HALF_VIEWED
            }
        else -> null
    }
    return StatusSummary(failed, eye, if (eye == null) basePhase else null, seen, viewable.size, representative)
}

/**
 * Renders a [StatusSummary]: error glyph (left), then the checkmark-family icon (right), both full
 * size. [tappable] opens the status legend (chat footer); the media viewer turns it off since the
 * sheet lives in the chat screen. [grayColor] is the neutral tint (white-ish over the viewer).
 */
@Composable
internal fun OutgoingStatusIcons(
    summary: StatusSummary,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    grayColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tappable: Boolean = true,
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    fun iconModifier(key: StatusLegendKey?): Modifier =
        if (!tappable) Modifier.size(size)
        else Modifier.size(size).clickable(indication = null, interactionSource = interaction) {
            StatusLegendSheetState.current.value = key
            StatusLegendSheetState.message.value = summary.representative
            StatusLegendSheetState.visible.value = true
        }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        if (summary.error != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                painter = painterResource(R.drawable.ic_error_24dp),
                contentDescription = null,
                tint = grayColor,
                modifier = iconModifier(StatusLegendKey.ERROR),
            )
        }
        val eye = summary.eye
        val phase = summary.phase
        if (eye != null) {
            Spacer(Modifier.width(4.dp))
            val viewColor = when (eye) {
                ViewStatusManager.State.VIEWED -> LocalSuccessColors.current.success
                ViewStatusManager.State.UNKNOWN -> Color(0xFF42A5F5)
                else -> grayColor
            }
            AnimatedContent(
                targetState = viewColor,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = tween(180))) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.7f, animationSpec = tween(140)))
                },
                label = "view_status_icon",
            ) { tint ->
                Icon(
                    painter = painterResource(R.drawable.ic_visibility_24dp),
                    contentDescription = null,
                    tint = tint,
                    modifier = iconModifier(legendKeyFor(eye, null)),
                )
            }
        } else if (phase != null) {
            Spacer(Modifier.width(4.dp))
            MessageStatusIcon(
                phase = phase,
                grayColor = grayColor,
                successColor = LocalSuccessColors.current.success,
                listenedColor = LocalSuccessColors.current.success,
                unknownColor = MaterialTheme.colorScheme.error,
                modifier = iconModifier(legendKeyFor(null, phase)),
            )
        }
    }
}

/** One entry of the long-press context sheet. */
private class SheetAction(
    val iconRes: Int,
    val label: String,
    // True for an action that opens an in-sheet sub-screen (see MessageContextSheet's own
    // showSaveStatus) rather than acting immediately and closing — the generic tap handler below
    // only calls onDismiss() when this is false, matching every other row's existing behavior.
    val keepOpen: Boolean = false,
    val onClick: () -> Unit,
)

/** Which one-shot explainer MessageActionOnboardingSheet is showing — each maps to its own
 * OnboardingPreferences flag and its own title/body copy. */
private enum class OnboardingKind { EDIT, DELETE }

/**
 * Small explainer shown the first time a user edits or deletes a message — gated per-kind on
 * eu.siacs.conversations.utils.OnboardingPreferences so it only ever appears once per action.
 * A full-width "Got it" button is the only dismissal, deliberately more obvious than relying on
 * a swipe-down some users won't discover on their own.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionOnboardingSheet(kind: OnboardingKind, onDismiss: () -> Unit) {
    val iconRes = when (kind) {
        OnboardingKind.EDIT -> R.drawable.ic_edit_24dp
        OnboardingKind.DELETE -> R.drawable.ic_info_outline_24dp
    }
    val titleRes = when (kind) {
        OnboardingKind.EDIT -> R.string.onboarding_edit_title
        OnboardingKind.DELETE -> R.string.onboarding_delete_title
    }
    val bodyRes = when (kind) {
        OnboardingKind.EDIT -> R.string.onboarding_edit_body
        OnboardingKind.DELETE -> R.string.onboarding_delete_body
    }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            androidx.compose.material3.Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.onboarding_got_it))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The send-failure detail banner at the top of the context sheet — one per distinct error, used
 * both for a single failed message and, per distinct error, for a batch's failures. */
@Composable
private fun ErrorBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(CORNER_LARGE),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_error_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

// Mirrors the old ConversationFragment's static ackModeration field: once the user confirms the
// "this deletes for everyone" disclaimer, skip it for the next 5 minutes rather than showing it
// on every single moderation action in a row.
private var moderationDisclaimerAckedUntil: java.time.Instant = java.time.Instant.MIN

private fun isModerationDisclaimerAcked(): Boolean =
    moderationDisclaimerAckedUntil.isAfter(java.time.Instant.now())

private fun markModerationDisclaimerAcked() {
    moderationDisclaimerAckedUntil = java.time.Instant.now().plus(java.time.Duration.ofMinutes(5))
}

/**
 * Long-press message menu: an M3 Expressive bottom sheet whose actions are rendered as a
 * grouped list — large outer corners, tight inner corners — matching the bubble language.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MessageContextSheet(
    message: Message,
    groupMessages: List<Message>? = null,
    // True only when this sheet was opened by long-pressing the grid tile's "+N" overflow cell --
    // the one cell that doesn't name a specific, individually visible photo. Every other grid-cell
    // long-press (up to 4 photos, all fully visible, no overlay) already identifies exactly which
    // photo the user meant, so Delete there acts on just [message], same as a standalone message.
    groupLongPressOnOverflow: Boolean = false,
    state: ConversationScreenState,
    listener: ConversationScreenListener,
    onSelect: (Message) -> Unit,
    // Group-tile "Select" tap — shows the "All Photos" vs "Select Photos" popup instead of
    // selecting immediately, since a single tap can't disambiguate "the whole batch" from "let me
    // pick which ones."
    onSelectGroup: (List<Message>) -> Unit = {},
    // "Select to delete" — opens the picker directly (no popup first; "Delete Files" below already
    // covers "delete everything", so this item exists specifically for picking a subset).
    onSelectToDelete: (List<Message>) -> Unit = {},
    onDeleteGroup: (List<Message>) -> Unit = {},
    // Delete tapped for a grid-tile cell that names a specific, individually visible photo (never
    // the ambiguous overflow cell) -- hands off to a "This photo" vs "Delete all files" popup
    // instead of silently assuming either one. See DeleteChoicePopupSheet.
    onDeleteChoice: (Message, List<Message>) -> Unit = { _, _ -> },
    // First time editing/deleting: instead of running the action immediately, hand off to
    // ConversationScreen() to show MessageActionOnboardingSheet, then run [action] once that's
    // dismissed. Every later edit/delete for that user runs [action] straight away.
    onNeedsOnboarding: (kind: OnboardingKind, action: () -> Unit) -> Unit,
    // Performs the actual save — the sheet's own "Save file" row opens an in-sheet save-status
    // sub-screen first (see showSaveStatus below) rather than calling this immediately, so it can
    // explain what happened (or would happen) instead of silently no-oping when the file's
    // already in shared storage. Same status content the media viewer's own save button uses.
    onSaveFile: (Message) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val onboardingPrefs = remember(context) { eu.siacs.conversations.utils.OnboardingPreferences(context) }
    // "Save file" swaps the sheet's own content to this in-place sub-screen (slide + resize,
    // AnimatedContent below) instead of closing the sheet and popping a separate dialog — a
    // separate floating card was tried first and rejected: it doesn't need to cross any bounds,
    // it should feel like the sheet's own next/push navigation instead, same spirit as
    // ModalBottomSheet's own native content transitions.
    var showSaveStatus by remember { mutableStateOf(false) }
    // Every internal dismiss (an action row, the Save/OK buttons) must go through the sheet's own
    // hide() animation before actually removing the composable — calling onDismiss() directly
    // nulls out the caller's menuTarget on the next recomposition, which yanks the whole
    // ModalBottomSheet out of composition with no exit transition at all (the sheet just vanishes
    // instead of sliding down). Swipe-to-dismiss/tap-outside don't have this problem since
    // ModalBottomSheet's own gesture handling already runs hide() first internally — this mirrors
    // that same official pattern for our own buttons.
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val animatedDismiss: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
    }
    val conversation = state.conversation.value
    val deleted = message.isDeleted
    val transferable = message.transferable
    val receiving = message.status == Message.STATUS_RECEIVED
            && (transferable is eu.siacs.conversations.xmpp.jingle.JingleFileTransferConnection
                || transferable is eu.siacs.conversations.http.HttpDownloadConnection)
    val waitingOrOffered = message.status == Message.STATUS_WAITING
            || message.status == Message.STATUS_UNSEND
            || message.status == Message.STATUS_OFFERED
    val cancelable = (transferable != null && !deleted) || (waitingOrOffered && message.needsUploading())
    val fileDescription = UIHelper.getFileDescriptionString(context, message)
    // Reply/Open/Share/Forward below are tailored to [message] — the specific cell that was
    // long-pressed, per-cell long-press being how this sheet is reached for a grid tile at all.
    // Reaction/Pin have no per-photo meaning (a reaction/pin attaches to one stanza, and the tile
    // only ever renders one footer, on its last message) so those act on the group's last message
    // instead when this sheet represents a whole tile — same message whose reaction chips and pin
    // state the tile actually displays.
    val group = groupMessages
    val groupRepresentative = group?.last() ?: message
    val actions = buildList {
        // Reply
        add(
            SheetAction(R.drawable.ic_reply_24dp, stringResource(R.string.reply)) {
                state.correcting.value = null
                state.replyingTo.value = message
            }
        )
        // Enters multi-select. For a single message that's immediate (checked right away, further
        // selection happens by tapping messages directly). For a grid tile it's ambiguous whether
        // "Select" means the whole batch or just some of it, so it defers to a small popup instead.
        add(
            SheetAction(R.drawable.ic_check_circle_24dp, stringResource(R.string.select)) {
                if (groupMessages != null) onSelectGroup(groupMessages) else onSelect(message)
            }
        )
        // Message privately — reach the sender of a group/channel message directly, without
        // going through the member list (which may not even be visible to non-moderators).
        // Deliberately offered for already-private messages too: replying at all (the plain
        // "Reply" action above) does NOT put the composer into private mode by itself — that's
        // governed solely by conversation.nextCounterpart at send time — so without this, a
        // reply to a whisper you received privately would go out to the whole room by default.
        val counterpart = message.counterpart
        if (conversation != null
            && conversation.getMode() == eu.siacs.conversations.entities.Conversational.MODE_MULTI
            && message.status == Message.STATUS_RECEIVED
            && message.type != Message.TYPE_STATUS
            && message.type != Message.TYPE_RTP_SESSION
            && !deleted
            && counterpart != null
            && !counterpart.resource.isNullOrEmpty()
            && conversation.mucOptions.allowPm()
        ) {
            add(
                SheetAction(
                    R.drawable.ic_person_24dp,
                    stringResource(R.string.send_private_message),
                ) {
                    listener.onPrivateMessage(message)
                }
            )
        }
        // Copy text
        val body = message.body
        if (!body.isNullOrBlank() && !message.isFileOrImage && !deleted) {
            add(
                SheetAction(
                    R.drawable.ic_description_24dp,
                    stringResource(android.R.string.copy),
                ) {
                    val clipboard =
                        context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("message", body)
                    )
                    android.widget.Toast.makeText(
                            context,
                            R.string.message_copied_to_clipboard,
                            android.widget.Toast.LENGTH_SHORT,
                        )
                        .show()
                }
            )
            // Copy link — first URL found in body
            val firstLink = de.gultsch.common.Linkify.getLinks(body).firstOrNull()
            if (firstLink != null) {
                val copyLinkLabel = when (firstLink.scheme) {
                    "xmpp" -> stringResource(R.string.copy_jabber_id)
                    "http", "https", "gemini" -> stringResource(R.string.copy_link)
                    "geo" -> stringResource(R.string.copy_geo_uri)
                    "tel" -> stringResource(R.string.copy_telephone_number)
                    "mailto" -> stringResource(R.string.copy_email_address)
                    else -> stringResource(R.string.copy_URI)
                }
                add(SheetAction(R.drawable.ic_link_24dp, copyLinkLabel) {
                    listener.onCopyLink(message)
                })
            }
        }
        // Correct/edit — allowed on any sent text message, not just the last one
        if (message.isEditable && !message.isFileOrImage && !deleted) {
            add(
                SheetAction(R.drawable.ic_edit_24dp, stringResource(R.string.correct_message)) {
                    val startEditing = {
                        state.replyingTo.value = null
                        state.correcting.value = message
                        state.setInput(message.body ?: "")
                        listener.onEditingStarted(message)
                    }
                    if (onboardingPrefs.hasSeenEditOnboarding) {
                        startEditing()
                    } else {
                        onNeedsOnboarding(OnboardingKind.EDIT, startEditing)
                    }
                }
            )
        }
        // Open file — hidden while an incoming file is still actively downloading (transferable
        // != null && receiving): the file isn't on disk yet, so "Open" would have nothing to
        // open, and showing it next to "Cancel transmission" (below) was actively misleading.
        // Not gated on `cancelable` alone: that flag also covers an *outgoing* upload, whose
        // local file already exists and should stay openable the whole time it's uploading.
        if (message.isFileOrImage && !deleted && !(transferable != null && receiving)) {
            add(
                SheetAction(
                    R.drawable.ic_attach_file_24dp,
                    stringResource(R.string.open_x_file, fileDescription),
                ) {
                    listener.onOpenMessage(message)
                }
            )
        }
        // Download file (deleted locally but still on remote host)
        if (message.isFileOrImage && deleted && message.hasFileOnRemoteHost()) {
            add(
                SheetAction(
                    R.drawable.ic_download_24dp,
                    stringResource(R.string.download_x_file, fileDescription),
                ) {
                    listener.onDownloadMessage(message)
                }
            )
        } else if (!message.isFileOrImage && message.treatAsDownloadable() && !cancelable) {
            // `!cancelable` matters here specifically: an incoming HTTP file offer keeps
            // isFileOrImage() == false for its *entire* download, not just before it starts --
            // HttpDownloadConnection.updateImageBounds() only flips the message type to
            // TYPE_FILE/TYPE_IMAGE once the transfer finishes. Without this guard,
            // treatAsDownloadable() (which only looks at the OOB URL still sitting in the body)
            // stayed true the whole time, so "Download" and "Cancel transmission" showed
            // together throughout an active download, not just before it began.
            add(
                SheetAction(
                    R.drawable.ic_download_24dp,
                    stringResource(R.string.download_x_file, fileDescription),
                ) {
                    listener.onDownloadMessage(message)
                }
            )
        }
        // Copy URL (remote download URL for file attachments)
        if (message.encryption == Message.ENCRYPTION_NONE
            && (message.hasFileOnRemoteHost() || message.treatAsDownloadable())
        ) {
            add(SheetAction(R.drawable.ic_link_24dp, stringResource(R.string.copy_url)) {
                listener.onCopyUrl(message)
            })
        }
        // Save file to shared storage — always shown now (not hidden once already saved), same
        // as the media viewer's own save button; opens the elevated status card instead of
        // saving immediately, since silently no-oping when it's already saved was the original
        // problem this row's own hide-when-redundant gate was covering for.
        if (message.isFileOrImage && !deleted && !cancelable) {
            add(SheetAction(R.drawable.ic_save_24dp, stringResource(R.string.save_file), keepOpen = true) {
                showSaveStatus = true
            })
        }
        // Share
        val shareable = (message.isFileOrImage && !deleted && !receiving)
                || (!message.isFileOrImage && !message.treatAsDownloadable() && transferable == null && !deleted)
        if (shareable) {
            add(SheetAction(R.drawable.ic_share_24dp, stringResource(R.string.share_with)) {
                listener.onShareMessage(message)
            })
            add(SheetAction(R.drawable.ic_forward_24dp, stringResource(R.string.forward_message)) {
                listener.onForwardMessage(message)
            })
        }
        // Add reaction
        if (groupRepresentative.status != Message.STATUS_SEND_FAILED
            && !groupRepresentative.isDeleted
            && Restrictions.reactionsPerUserRemaining(groupRepresentative)
        ) {
            add(
                SheetAction(R.drawable.ic_add_reaction_24dp, stringResource(R.string.add_reaction)) {
                    listener.onAddReaction(groupRepresentative)
                }
            )
        }
        // Send again (failed outgoing message) — STATUS_SEND_FAILED covers a user-initiated
        // cancel just as much as a genuine error (both set this same status, only the error
        // message differs), so this and the P2P retry below are already available after a
        // cancel too, with no separate handling needed for that case.
        //
        // For a whole grid tile (group != null), this has to act on every failed photo in the
        // batch, not just whichever cell happened to be long-pressed — a photo can fail while its
        // neighbors succeed (each upload runs independently), so long-pressing the "+N" overflow
        // tile specifically (or any other cell in the same group) previously only offered a retry
        // when *that exact* message had failed, silently doing nothing about failures elsewhere in
        // the same batch. The single-message P2P retry option is intentionally not offered here —
        // its eligibility (peer online, upload availability) would need re-checking per photo.
        if (group != null) {
            val failedInGroup = group.filter { it.status == Message.STATUS_SEND_FAILED }
            if (failedInGroup.isNotEmpty() && !deleted) {
                add(
                    SheetAction(R.drawable.ic_refresh_24dp, stringResource(R.string.retry_failed_photos)) {
                        failedInGroup.forEach { listener.onResendMessage(it) }
                    }
                )
            }
        } else if (message.status == Message.STATUS_SEND_FAILED && !deleted) {
            add(SheetAction(R.drawable.ic_refresh_24dp, stringResource(R.string.send_again)) {
                listener.onResendMessage(message)
            })
            // Retry directly peer-to-peer instead of via the server — only offered when there's
            // an actual choice to make: the file hasn't already reached the server, the
            // conversation is 1:1 with the peer currently online, and the account can normally
            // reach an HTTP upload service (i.e. server upload was a real alternative, not the
            // only option to begin with).
            val account = conversation?.getAccount()
            val connection = account?.getXmppConnection()
            val fileNotUploaded = message.isFileOrImage && !message.hasFileOnRemoteHost()
            val isPeerOnline = conversation != null &&
                conversation.getMode() == Conversational.MODE_SINGLE &&
                conversation.getContact().getPresences().isNotEmpty()
            val httpUploadAvailable = connection != null &&
                connection.getManager(eu.siacs.conversations.xmpp.manager.HttpUploadManager::class.java)
                    .getService() != null
            if (fileNotUploaded && isPeerOnline && httpUploadAvailable) {
                add(SheetAction(R.drawable.ic_p2p_24dp, stringResource(R.string.retry_with_p2p)) {
                    listener.onRetryAsP2P(message)
                })
            }
        }
        // Cancel in-progress upload/download
        if (cancelable) {
            add(SheetAction(R.drawable.ic_cancel_24dp, stringResource(R.string.cancel_transmission)) {
                listener.onCancelTransmission(message)
            })
        }
        // Pin / Unpin
        if (groupRepresentative.type != Message.TYPE_STATUS
            && groupRepresentative.type != Message.TYPE_RTP_SESSION
            && !groupRepresentative.isDeleted
        ) {
            if (groupRepresentative.isPinned) {
                add(SheetAction(R.drawable.ic_push_pin_24dp, stringResource(R.string.unpin_message)) {
                    listener.onUnpinMessage(groupRepresentative)
                })
            } else {
                add(SheetAction(R.drawable.ic_push_pin_24dp, stringResource(R.string.pin_message)) {
                    listener.onPinMessage(groupRepresentative)
                })
            }
        }
        // Select to delete — a whole grid tile only, hands off to the picker screen directly. This
        // is how an arbitrary *subset* of a multi-photo tile gets deleted; Delete right below acts
        // on either just the long-pressed photo or the whole batch (see its own comment), never an
        // in-between selection.
        if (group != null) {
            add(
                SheetAction(R.drawable.ic_check_circle_24dp, stringResource(R.string.select_to_delete)) {
                    onSelectToDelete(group)
                }
            )
        }
        // Delete — DeleteMessageSheet itself decides, per message, whether the "everyone" button
        // is a self-retraction or (for someone else's message, when we're a moderator) a XEP-0425
        // moderation request instead. See DeleteMessageSheet for that gating.
        //
        // Only falls back to the whole grid tile when the long-press itself couldn't name a
        // specific photo -- i.e. it landed on the ambiguous "+N" overflow cell. Every other
        // grid-cell long-press (all photos fully visible, up to 4 of them) already identifies
        // exactly one photo, so this acts on just [message] there, same as a standalone message —
        // that's what "Select to delete" right above is for, picking an arbitrary subset instead.
        val deleteWholeGroup = group != null && groupLongPressOnOverflow
        val deleteLabel = when {
            deleteWholeGroup -> stringResource(R.string.delete_all_files)
            deleted -> stringResource(R.string.delete_leftover_message)
            message.isFileOrImage -> stringResource(R.string.delete_x_file, fileDescription)
            else -> stringResource(R.string.delete_message)
        }
        add(SheetAction(R.drawable.ic_delete_24dp, deleteLabel) {
            val startDelete = {
                when {
                    deleteWholeGroup -> onDeleteGroup(group!!)
                    // A specific, individually visible photo within a grid tile -- ask which was
                    // meant instead of silently assuming just this one (see DeleteChoicePopupSheet).
                    group != null -> onDeleteChoice(message, group)
                    else -> state.deleteTarget.value = message
                }
            }
            if (onboardingPrefs.hasSeenDeleteOnboarding) {
                startDelete()
            } else {
                onNeedsOnboarding(OnboardingKind.DELETE, startDelete)
            }
        })
    }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = animatedDismiss,
        sheetState = sheetState,
    ) {
        // "Push" navigation within the one sheet — content slides out to the left, the save-
        // status sub-screen slides in from the right, and the sheet's own height follows via
        // SizeTransform instead of jump-cutting. Reusing the same DefaultSpatial spring (380f/
        // 0.8f) as the rest of the app's motion language. Rejected a separate floating card/Dialog
        // for this: it doesn't need to cross any screen bounds, it should read as the sheet's own
        // next screen, not a popup on top of it.
        AnimatedContent(
            targetState = showSaveStatus,
            transitionSpec = {
                val spec = spring<androidx.compose.ui.unit.IntOffset>(stiffness = 380f, dampingRatio = 0.8f)
                val sizeSpec = spring<androidx.compose.ui.unit.IntSize>(stiffness = 380f, dampingRatio = 0.8f)
                if (targetState) {
                    (slideInHorizontally(spec) { it } + fadeIn())
                        .togetherWith(slideOutHorizontally(spec) { -it } + fadeOut())
                } else {
                    (slideInHorizontally(spec) { -it } + fadeIn())
                        .togetherWith(slideOutHorizontally(spec) { it } + fadeOut())
                }.using(SizeTransform(clip = false) { _, _ -> sizeSpec })
            },
            label = "messageContextSheetContent",
        ) { showingSaveStatus ->
            if (showingSaveStatus) {
                val alreadySaved = remember(message.getUuid()) {
                    message.getRelativeFilePath()?.sharedStorage() == true
                }
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = stringResource(R.string.save_file),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                    )
                    Text(
                        text = stringResource(
                            if (alreadySaved) R.string.save_card_already_saved
                            else R.string.save_card_not_saved,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 4.dp, bottom = 16.dp),
                    )
                    // Just the one action, bottom-right — "already saved" has nothing to commit
                    // to (OK only, no matching Cancel), and "not saved" only needs Save itself;
                    // the sheet's own dismiss (tap outside / swipe down / system back) already
                    // covers "changed my mind," so a second explicit Cancel button here would be
                    // redundant with that.
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (alreadySaved) {
                            androidx.compose.material3.Button(onClick = animatedDismiss) {
                                Text(stringResource(R.string.ok))
                            }
                        } else {
                            androidx.compose.material3.Button(
                                onClick = { onSaveFile(message); animatedDismiss() },
                            ) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            } else {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.message_options),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                    )
                    // Show send-failure error detail at the top of the sheet. For a whole grid
                    // tile this has to look at every message in the batch, not just whichever one
                    // was tapped to open the sheet — a photo can fail while its neighbors succeed
                    // (each upload runs independently; one failing never stops the rest), so the
                    // sheet groups failures by identical error text and lists which photo numbers
                    // (1-based, batch order) hit each one, rather than only ever surfacing the
                    // tapped photo's own status.
                    if (group != null) {
                        val failuresByError = group.withIndex()
                            .filter { (_, m) ->
                                m.status == Message.STATUS_SEND_FAILED &&
                                    m.errorMessage != Message.ERROR_MESSAGE_CANCELLED &&
                                    !m.errorMessage.isNullOrBlank()
                            }
                            .groupBy({ it.value.errorMessage!! }) { it.index + 1 }
                        failuresByError.forEach { (error, photoNumbers) ->
                            ErrorBanner(
                                text = stringResource(
                                    R.string.photo_n_failed,
                                    photoNumbers.joinToString(", "),
                                    displayError(error),
                                ),
                            )
                        }
                    } else {
                        val errorMessage = if (message.status == Message.STATUS_SEND_FAILED) {
                            message.errorMessage
                        } else null
                        if (!errorMessage.isNullOrBlank()) {
                            ErrorBanner(text = displayError(errorMessage))
                        }
                    }
                    actions.forEachIndexed { index, action ->
                        val top = if (index == 0) CORNER_LARGE else CORNER_SMALL
                        val bottom = if (index == actions.lastIndex) CORNER_LARGE else CORNER_SMALL
                        Surface(
                            onClick = {
                                if (!action.keepOpen) animatedDismiss()
                                action.onClick()
                            },
                            shape =
                                RoundedCornerShape(
                                    topStart = top,
                                    topEnd = top,
                                    bottomStart = bottom,
                                    bottomEnd = bottom,
                                ),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Icon(
                                    painter = painterResource(action.iconRes),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(text = action.label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// XEP-0424 retraction of a broadcast groupchat message must reference the room's own
// server-assigned stanza-id (XEP-0359) — the sender's local UUID means nothing to other
// occupants or the room's archive. That id only exists once the room has echoed this message
// back to us, which can lag a moment behind sending, or never happen at all if the room doesn't
// advertise urn:xmpp:sid:0. Offering (and silently no-op'ing) "delete for everyone" without it
// would wipe the local copy while doing nothing for anyone else — disabled until it's genuinely
// possible instead.
//
// A private message sent *within* a MUC is exempt from that requirement: it's relayed as a
// direct type='chat' stanza straight to the recipient (see MessageGenerator.generateRetraction),
// never reflected back through the room's own archive, so it never gets a serverMsgId — that
// generator already falls back to the message's own uuid for exactly this case, since nothing
// re-stamps a whisper's id in transit the way the room does for a real broadcast message. Without
// this carve-out, private messages could never be retracted at all.
internal fun isRetractable(message: Message): Boolean {
    val conversation = message.conversation as? Conversation
    val isMuc = conversation?.getMode() == Conversational.MODE_MULTI
    val isOwnMessage = message.status != Message.STATUS_RECEIVED
    return isOwnMessage && (!isMuc || message.isPrivateMessage() || message.serverMsgId != null)
}

// XEP-0425: a moderator can remove someone ELSE's message for everyone, even though they
// can't self-retract it. Applies in any MUC room the server advertises moderation support
// for — public channel or private group chat alike, since that's a real server capability
// check, not something tied to the room's privacy/anonymity settings. Owners/admins are
// supposed to always hold at least moderator role per XEP-0045, but OR in the affiliation
// directly (ranks(ADMIN) also covers OWNER) in case the client's tracked role lags.
internal fun isModeratable(message: Message): Boolean {
    val conversation = message.conversation as? Conversation
    val isMuc = conversation?.getMode() == Conversational.MODE_MULTI
    val isOwnMessage = message.status != Message.STATUS_RECEIVED
    val mucOptions = conversation?.mucOptions
    return !isOwnMessage
            && !message.isDeleted
            && message.status != Message.STATUS_SEND_FAILED
            && isMuc
            && mucOptions != null
            && mucOptions.moderation()
            && (mucOptions.self.ranks(im.conversations.android.xmpp.model.muc.Role.MODERATOR)
                || mucOptions.self.ranks(im.conversations.android.xmpp.model.muc.Affiliation.ADMIN))
            && message.serverMsgId != null
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteMessageSheet(
    message: Message,
    onDeleteForEveryone: () -> Unit,
    onDeleteForMyself: () -> Unit,
    onModerate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canRetract = isRetractable(message)
    val canModerate = isModeratable(message)
    val moderateInstead = canModerate && !canRetract
    // Same official slide-down as MessageContextSheet's own "Save file" sub-screen: every
    // internal action (Everyone/Myself/Cancel) must run the sheet's hide() animation before
    // actually invoking the caller's callback -- calling it directly nulls out the caller's
    // deleteTarget/deleteGroupTarget on the next recomposition, which yanks ModalBottomSheet out
    // of composition with no exit transition at all (the sheet just vanishes instead of sliding
    // down). Swipe-to-dismiss/tap-outside don't need this: ModalBottomSheet's own gesture
    // handling already runs hide() first internally before calling onDismissRequest.
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val animatedDismiss: (() -> Unit) -> Unit = { action ->
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) action() }
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.delete_message_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            val everyoneLabel = if (moderateInstead) {
                stringResource(R.string.moderate_delete)
            } else {
                stringResource(R.string.delete_for_everyone)
            }
            val myselfLabel = stringResource(R.string.delete_for_myself)
            val cancelLabel = stringResource(R.string.cancel)
            val everyoneInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val myselfInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val cancelInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            // alpha21: overflowIndicator overload required; old one clips.
            // ButtonShapes, animateWidth, and ButtonDefaults.ContentPadding are @Composable in
            // alpha21 — they must live inside buttonGroupContent, not the outer ButtonGroup block.
            androidx.compose.material3.ButtonGroup(
                overflowIndicator = {},
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                customItem(
                    buttonGroupContent = {
                        androidx.compose.material3.Button(
                            onClick = { animatedDismiss { if (moderateInstead) onModerate() else onDeleteForEveryone() } },
                            shapes = androidx.compose.material3.ButtonShapes(
                                shape = androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShape,
                                pressedShape = androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonPressShape,
                            ),
                            enabled = canRetract || canModerate,
                            interactionSource = everyoneInteractionSource,
                            modifier = Modifier.animateWidth(everyoneInteractionSource, androidx.compose.material3.ButtonDefaults.ContentPadding),
                        ) {
                            // The moderator label ("Delete as moderator" / "Удалить как модератор")
                            // runs longer than "Delete for everyone" in this same slim third-of-
                            // the-row button — allow it to wrap to a second line instead of
                            // truncating, rather than reflowing the whole sheet's layout for it.
                            Text(
                                text = everyoneLabel,
                                maxLines = if (moderateInstead) 2 else 1,
                                textAlign = TextAlign.Center,
                                style = if (moderateInstead) MaterialTheme.typography.labelMedium else LocalTextStyle.current,
                            )
                        }
                    },
                    menuContent = {},
                )
                customItem(
                    buttonGroupContent = {
                        androidx.compose.material3.Button(
                            onClick = { animatedDismiss(onDeleteForMyself) },
                            shapes = androidx.compose.material3.ButtonShapes(
                                shape = RoundedCornerShape(CORNER_SMALL),
                                pressedShape = androidx.compose.material3.ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            interactionSource = myselfInteractionSource,
                            modifier = Modifier.animateWidth(myselfInteractionSource, androidx.compose.material3.ButtonDefaults.ContentPadding),
                        ) { Text(text = myselfLabel, maxLines = 1) }
                    },
                    menuContent = {},
                )
                customItem(
                    buttonGroupContent = {
                        androidx.compose.material3.Button(
                            onClick = { animatedDismiss(onDismiss) },
                            shapes = androidx.compose.material3.ButtonShapes(
                                shape = androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShape,
                                pressedShape = androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonPressShape,
                            ),
                            interactionSource = cancelInteractionSource,
                            modifier = Modifier.animateWidth(cancelInteractionSource, androidx.compose.material3.ButtonDefaults.ContentPadding),
                        ) { Text(text = cancelLabel, maxLines = 1) }
                    },
                    menuContent = {},
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Same shape as [DeleteMessageSheet] but for a whole grid tile's worth of messages at once.
 * "Everyone" only lights up when every message is uniformly eligible for the same path
 * (all self-retractable, or all moderatable) — a mixed batch only gets local delete, same
 * reasoning as the multi-select batch delete.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DeleteGroupSheet(
    messages: List<Message>,
    onDeleteForEveryone: () -> Unit,
    onDeleteForMyself: () -> Unit,
    onModerate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canRetract = messages.isNotEmpty() && messages.all(::isRetractable)
    val canModerate = messages.isNotEmpty() && messages.all(::isModeratable)
    val moderateInstead = canModerate && !canRetract
    // Same official slide-down as DeleteMessageSheet/MessageContextSheet -- see that comment.
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val animatedDismiss: (() -> Unit) -> Unit = { action ->
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) action() }
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.delete_files),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            val everyoneLabel = if (moderateInstead) {
                stringResource(R.string.moderate_delete)
            } else {
                stringResource(R.string.delete_for_everyone)
            }
            val myselfLabel = stringResource(R.string.delete_for_myself)
            val cancelLabel = stringResource(R.string.cancel)
            val everyoneInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val myselfInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val cancelInteractionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            androidx.compose.material3.ButtonGroup(
                overflowIndicator = {},
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                customItem(
                    buttonGroupContent = {
                        androidx.compose.material3.Button(
                            onClick = { animatedDismiss { if (moderateInstead) onModerate() else onDeleteForEveryone() } },
                            shapes = androidx.compose.material3.ButtonShapes(
                                shape = androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShape,
                                pressedShape = androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonPressShape,
                            ),
                            enabled = canRetract || canModerate,
                            interactionSource = everyoneInteractionSource,
                            modifier = Modifier.animateWidth(everyoneInteractionSource, androidx.compose.material3.ButtonDefaults.ContentPadding),
                        ) {
                            Text(text = everyoneLabel, maxLines = if (moderateInstead) 2 else 1)
                        }
                    },
                    menuContent = {},
                )
                customItem(
                    buttonGroupContent = {
                        androidx.compose.material3.Button(
                            onClick = { animatedDismiss(onDeleteForMyself) },
                            shapes = androidx.compose.material3.ButtonShapes(
                                shape = RoundedCornerShape(CORNER_SMALL),
                                pressedShape = androidx.compose.material3.ButtonGroupDefaults.connectedMiddleButtonPressShape,
                            ),
                            interactionSource = myselfInteractionSource,
                            modifier = Modifier.animateWidth(myselfInteractionSource, androidx.compose.material3.ButtonDefaults.ContentPadding),
                        ) { Text(text = myselfLabel, maxLines = 1) }
                    },
                    menuContent = {},
                )
                customItem(
                    buttonGroupContent = {
                        androidx.compose.material3.Button(
                            onClick = { animatedDismiss(onDismiss) },
                            shapes = androidx.compose.material3.ButtonShapes(
                                shape = androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShape,
                                pressedShape = androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonPressShape,
                            ),
                            interactionSource = cancelInteractionSource,
                            modifier = Modifier.animateWidth(cancelInteractionSource, androidx.compose.material3.ButtonDefaults.ContentPadding),
                        ) { Text(text = cancelLabel, maxLines = 1) }
                    },
                    menuContent = {},
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Small popup shown before "Select" actually enters selection mode on a grid tile — "All Photos"
 * selects the whole batch right away (same as tapping the tile's leading checkmark), "Select
 * Photos" opens [MediaSelectionActivity] to hand-pick a subset instead.
 */
@Composable
private fun SelectModePopupSheet(
    onAllPhotos: () -> Unit,
    onSelectPhotos: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.select),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 10.dp),
            )
            ExpressiveMenuItem(
                iconRes = R.drawable.ic_check_circle_24dp,
                label = stringResource(R.string.all_photos),
                onClick = onAllPhotos,
            )
            ExpressiveMenuItem(
                iconRes = R.drawable.ic_image_24dp,
                label = stringResource(R.string.select_photos),
                onClick = onSelectPhotos,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Small popup shown before "Delete" actually deletes anything, when the long-press that opened
 * the context sheet named a specific, individually visible photo in a grid tile — "This Photo"
 * deletes just that one (same as a standalone message would), "Delete all files" deletes the
 * whole batch instead. Never shown for the ambiguous "+N" overflow cell, which has no specific
 * photo to offer in the first place and goes straight to "Delete all files".
 */
@Composable
private fun DeleteChoicePopupSheet(
    onThisPhoto: () -> Unit,
    onAllFiles: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.delete),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, bottom = 10.dp),
            )
            ExpressiveMenuItem(
                iconRes = R.drawable.ic_image_24dp,
                label = stringResource(R.string.delete_this_photo),
                onClick = onThisPhoto,
            )
            ExpressiveMenuItem(
                iconRes = R.drawable.ic_delete_24dp,
                label = stringResource(R.string.delete_all_files),
                onClick = onAllFiles,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** One-time (per 5-minute window) disclaimer before a moderator's delete reaches every occupant. */
@Composable
private fun ModerationDisclaimerDialog(
    onConfirm: (doNotShowAgain: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var doNotShowAgain by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_message)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.moderation_explained),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { doNotShowAgain = !doNotShowAgain }
                        .padding(top = 16.dp),
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = doNotShowAgain,
                        onCheckedChange = { doNotShowAgain = it },
                    )
                    Text(
                        text = stringResource(R.string.do_not_show_this_warning_again),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onConfirm(doNotShowAgain) }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
internal fun ComposerBanner(state: ConversationScreenState, listener: ConversationScreenListener) {
    // Revision read keeps this banner in sync with nextCounterpart changes.
    val revision = state.revision.intValue
    val conversation = state.conversation.value
    val nextCounterpart = remember(conversation, revision) { conversation?.getNextCounterpart() }
    // "Private message" is a MUC-only concept, but nextCounterpart itself isn't — selectPresence()
    // (used e.g. by the P2P retry flow) sets the exact same field on a plain 1:1 conversation just
    // to target a specific device/resource, which is a normal multi-resource-presence thing, not
    // anything resembling a private message. Showing this banner for that case claimed the app was
    // "sending a private message" inside a completely ordinary 1:1 chat — misleading, and the X
    // button offered to "cancel" something that was never really that in the first place.
    val isMuc = conversation?.getMode() == Conversational.MODE_MULTI
    if (nextCounterpart != null && isMuc) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock_open_outline_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text =
                    stringResource(
                        R.string.send_private_message_to,
                        nextCounterpart.resource ?: "",
                    ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    conversation?.setNextCounterpart(null)
                    state.revision.intValue++
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close_24dp),
                    contentDescription = stringResource(R.string.cancel),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
    val replyingTo = state.replyingTo.value
    val correcting = state.correcting.value
    if (replyingTo == null && correcting == null) return
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
    ) {
        Icon(
            painter =
                painterResource(
                    if (correcting != null) R.drawable.ic_edit_24dp else R.drawable.ic_reply_24dp
                ),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text =
                    if (correcting != null) stringResource(R.string.send_corrected_message)
                    else UIHelper.getMessageDisplayName(replyingTo!!),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = MessageUtils.replyPreview(correcting ?: replyingTo!!),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (replyingTo != null && !replyingTo.isDeleted) {
            val isVisualMedia = replyingTo.type == Message.TYPE_IMAGE ||
                ((replyingTo.type == Message.TYPE_FILE || replyingTo.type == Message.TYPE_PRIVATE_FILE) &&
                    replyingTo.getMimeType()?.startsWith("video/") == true)
            if (isVisualMedia) {
                val fileBackend = (context as? XmppActivity)?.xmppConnectionService?.fileBackend
                if (fileBackend != null) {
                    val thumb = remember(replyingTo.getUuid()) { mutableStateOf<ImageBitmap?>(null) }
                    val sizePx = with(LocalDensity.current) { 36.dp.toPx() }.toInt()
                    LaunchedEffect(replyingTo.getUuid()) {
                        val bm = withContext(Dispatchers.IO) {
                            try { fileBackend.getThumbnail(replyingTo, sizePx, false) }
                            catch (_: Exception) { null }
                        }
                        if (bm != null) thumb.value = bm.asImageBitmap()
                    }
                    val bitmap = thumb.value
                    if (bitmap != null) {
                        Spacer(Modifier.width(8.dp))
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                    }
                }
            }
        }
        IconButton(
            onClick = {
                val wasEditing = state.correcting.value
                if (wasEditing != null) {
                    state.setInput("")
                    listener.onEditingStopped(wasEditing)
                }
                state.replyingTo.value = null
                state.correcting.value = null
            }
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close_24dp),
                contentDescription = stringResource(R.string.cancel),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Staged attachments waiting for the send button, with per-item remove. */
@Composable
internal fun AttachmentPreviewStrip(state: ConversationScreenState) {
    val context = LocalContext.current
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        itemsIndexed(
            state.attachments,
            key = { _, attachment -> attachment.uuid.toString() },
        ) { _, attachment ->
            Box {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(72.dp),
                ) {
                    val isImage =
                        attachment.type == eu.siacs.conversations.ui.util.Attachment.Type.IMAGE
                    if (isImage) {
                        val thumb =
                            remember(attachment.uuid) { mutableStateOf<ImageBitmap?>(null) }
                        LaunchedEffect(attachment.uuid) {
                            val bm =
                                withContext(Dispatchers.IO) {
                                    try {
                                        // ContentResolver#loadThumbnail requires API 29 -- decode
                                        // manually (downsampled, to avoid loading a full-size
                                        // bitmap just for a 72dp preview) below that.
                                        if (android.os.Build.VERSION.SDK_INT
                                            >= android.os.Build.VERSION_CODES.Q
                                        ) {
                                            context.contentResolver.loadThumbnail(
                                                attachment.uri,
                                                android.util.Size(144, 144),
                                                null,
                                            )
                                        } else {
                                            context.contentResolver.openInputStream(attachment.uri)
                                                ?.use { input ->
                                                    val bounds =
                                                        android.graphics.BitmapFactory.Options()
                                                            .apply { inJustDecodeBounds = true }
                                                    android.graphics.BitmapFactory.decodeStream(
                                                        input, null, bounds)
                                                    var sample = 1
                                                    while ((bounds.outWidth / sample) > 288
                                                        || (bounds.outHeight / sample) > 288) {
                                                        sample *= 2
                                                    }
                                                    context.contentResolver
                                                        .openInputStream(attachment.uri)
                                                        ?.use { second ->
                                                            android.graphics.BitmapFactory
                                                                .decodeStream(
                                                                    second,
                                                                    null,
                                                                    android.graphics
                                                                        .BitmapFactory.Options()
                                                                        .apply {
                                                                            inSampleSize = sample
                                                                        },
                                                                )
                                                        }
                                                }
                                        }
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            if (bm != null) thumb.value = bm.asImageBitmap()
                        }
                        val bitmap = thumb.value
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                painter =
                                    painterResource(
                                        when (attachment.type) {
                                            eu.siacs.conversations.ui.util.Attachment.Type.RECORDING ->
                                                R.drawable.ic_mic_24dp
                                            eu.siacs.conversations.ui.util.Attachment.Type.LOCATION ->
                                                R.drawable.ic_location_pin_24dp
                                            else -> R.drawable.ic_attach_file_24dp
                                        }
                                    ),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Surface(
                    onClick = { state.attachments.remove(attachment) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close_24dp),
                        contentDescription = stringResource(R.string.cancel),
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(3.dp),
                    )
                }
            }
        }
    }
}

// ---- Message edit letter-morph ----
// A correction reassigns the message's own uuid in place (see Message.pendingMorphFromBody's own
// doc comment), so the row that renders the new text has no composition continuity with whatever
// was on screen a moment ago -- MessageRow's morphFromBody plumbing is what carries the "from"
// text across that identity change. This section is purely the diff + the character-by-character
// render/animate of it; MessageBubble decides eligibility and when to show it instead of the
// normal LinkifiedMessageText.

private sealed interface MorphOp {
    data class Keep(val codePoint: Int) : MorphOp
    data class Remove(val codePoint: Int) : MorphOp
    data class Insert(val codePoint: Int) : MorphOp
}

/** Classic LCS-based diff, one op per Unicode code point (not full grapheme clusters -- a
 * multi-codepoint emoji/ZWJ sequence can split across ops; acceptable for the common case of
 * plain-text edits, a real limitation for heavy emoji use). O(n*m) time and space, which is why
 * callers cap both strings' length before ever calling this -- see MORPH_MAX_CODEPOINTS. */
private fun computeMorphOps(old: String, new: String): List<MorphOp> {
    val a = old.codePoints().toArray()
    val b = new.codePoints().toArray()
    val n = a.size
    val m = b.size
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        for (j in m - 1 downTo 0) {
            dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
    }
    val ops = mutableListOf<MorphOp>()
    var i = 0
    var j = 0
    while (i < n && j < m) {
        when {
            a[i] == b[j] -> {
                ops.add(MorphOp.Keep(a[i]))
                i++
                j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> {
                ops.add(MorphOp.Remove(a[i]))
                i++
            }
            else -> {
                ops.add(MorphOp.Insert(b[j]))
                j++
            }
        }
    }
    while (i < n) {
        ops.add(MorphOp.Remove(a[i]))
        i++
    }
    while (j < m) {
        ops.add(MorphOp.Insert(b[j]))
        j++
    }
    return ops
}

private const val MORPH_MAX_CODEPOINTS = 400
private const val MORPH_DURATION_MS = 380
// Per-character delay between one changed letter's transition starting and the next one's --
// small enough that even a long edit's total ripple stays quick, big enough to actually read as a
// cascade rather than simultaneous.
private const val MORPH_STAGGER_STEP_MS = 30L

/** Renders [old] transitioning to [new] one code point at a time: removed characters shrink+fade
 * out, inserted characters grow+fade(+blur where available) in, survivors just sit there -- their
 * apparent sliding into place is free, not something this animates directly. FlowRow re-measures
 * every frame as each child's own animated width changes, which is what makes the surviving
 * characters look like they're organically closing/opening space around the ones that are
 * transitioning, with no separate placement-animation system needed.
 *
 * [blurStartAtDp] lets the caller start these particular children already blurred (matching
 * whatever blur radius the *bubble itself* is mid-unblur from) and resolve to sharp over the same
 * window the morph plays, instead of a separate, later blur-in -- see MessageBubble: the point is
 * for the old wording to never be seen fully sharp at any single frame, blur-clear and morph
 * overlapping rather than one waiting for the other. */
@Composable
private fun MorphingMessageText(
    old: String,
    new: String,
    contentColor: androidx.compose.ui.graphics.Color,
    blurStartAtDp: Dp,
    // Defaults are the fast pacing for a RECEIVED edit: MORPH_DURATION_MS, no delay (starts
    // concurrently with the bubble's own unblur). Your own edits pass a startDelayMs equal to the
    // unblur and a full second for durationMs instead -- see MessageBubble.
    durationMs: Int = MORPH_DURATION_MS,
    startDelayMs: Long = 0L,
    onSettled: () -> Unit,
) {
    val ops = remember(old, new) { computeMorphOps(old, new) }
    // Removed chars start visible (they're still "there" from the reader's perspective) and
    // inserted chars start invisible; each index flips independently, staggered by
    // MORPH_STAGGER_STEP_MS per position -- earlier letters in the edit start their own
    // transition first, later ones follow, a ripple across the changed positions instead of every
    // changed letter snapping into motion at the same instant.
    val revealedStates = remember(old, new) { ops.map { mutableStateOf(false) } }
    LaunchedEffect(old, new) {
        if (startDelayMs > 0) delay(startDelayMs)
        for (i in ops.indices) {
            launch {
                delay(i * MORPH_STAGGER_STEP_MS)
                revealedStates[i].value = true
            }
        }
        // Rough settle estimate: the last character starts at (ops.size-1)*stagger and takes
        // durationMs from there -- onSettled() only needs to be in the right ballpark, since all
        // it drives is switching this composable back to the plain, settled rendering.
        delay((ops.size - 1) * MORPH_STAGGER_STEP_MS + durationMs)
        onSettled()
    }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = LocalDensity.current
    androidx.compose.foundation.layout.BoxWithConstraints {
    val textStyle = androidx.compose.ui.text.TextStyle(fontSize = (16f * AppearanceState.textScale).sp, color = contentColor)
    val maxWidthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
    val textConstraints = androidx.compose.ui.unit.Constraints(maxWidth = maxWidthPx)
    val multiline = remember(old, new, textStyle, maxWidthPx) {
        textMeasurer.measure(old, style = textStyle, constraints = textConstraints).lineCount > 1 ||
            textMeasurer.measure(new, style = textStyle, constraints = textConstraints).lineCount > 1
    }
    if (multiline) {
        // Keep one paragraph so the text engine owns wrapping, shaping and explicit newlines.
        // Animate the inserted/removed spans instead of placing each character in a FlowRow.
        val progress = ops.mapIndexed { index, op ->
            when (op) {
                is MorphOp.Keep -> 1f
                else -> androidx.compose.animation.core.animateFloatAsState(
                    targetValue = when (op) {
                        is MorphOp.Insert -> if (revealedStates[index].value) 1f else 0f
                        is MorphOp.Remove -> if (revealedStates[index].value) 0f else 1f
                        else -> 1f
                    },
                    animationSpec = tween(durationMs),
                    label = "multilineEditCharacter$index",
                ).value
            }
        }
        val paragraph = androidx.compose.ui.text.buildAnnotatedString {
            ops.forEachIndexed { index, op ->
                val cp = when (op) {
                    is MorphOp.Keep -> op.codePoint
                    is MorphOp.Insert -> op.codePoint
                    is MorphOp.Remove -> op.codePoint
                }
                val fraction = progress[index].coerceIn(0f, 1f)
                if (cp != '\n'.code || op is MorphOp.Keep || fraction >= 0.5f) {
                    if (op !is MorphOp.Keep && cp != '\n'.code) {
                        pushStyle(androidx.compose.ui.text.SpanStyle(
                            fontSize = (16f * AppearanceState.textScale * fraction.coerceAtLeast(0.001f)).sp,
                            color = contentColor.copy(alpha = contentColor.alpha * fraction),
                        ))
                    }
                    append(String(Character.toChars(cp)))
                    if (op !is MorphOp.Keep && cp != '\n'.code) pop()
                }
            }
        }
        androidx.compose.foundation.text.BasicText(text = paragraph, style = textStyle)
    } else {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        for ((index, op) in ops.withIndex()) {
            when (op) {
                is MorphOp.Keep -> {
                    Text(
                        text = String(Character.toChars(op.codePoint)),
                        color = contentColor,
                        fontSize = (16f * AppearanceState.textScale).sp,
                    )
                }
                is MorphOp.Remove -> {
                    // scaleOut alongside shrinkHorizontally, not instead of it -- shrinkHorizontally
                    // alone reads as barely-there inside FlowRow (its per-frame remeasure of an
                    // animated child's width isn't as visually obvious as a plain Row's would be),
                    // leaving only the fade visible and reading as a crossfade, not a collapse.
                    // Scale is a graphicsLayer transform, not a layout-size change, so it's
                    // unmistakable regardless of how FlowRow handles the width animation.
                    //
                    // Spring, not tween: dampingRatio = NoBouncy is critically damped -- reaches
                    // the target as fast as possible with zero overshoot/oscillation, "not bouncy"
                    // as asked for, just snappy. StiffnessMediumLow keeps it quick without being
                    // instant. FlowRow re-measures every frame off the animated width regardless of
                    // which spec drives it, so surviving neighbors still reflow smoothly either way.
                    val morphSpring = androidx.compose.animation.core.spring<Float>(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                    )
                    val revealed = revealedStates[index].value
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !revealed,
                        enter = androidx.compose.animation.EnterTransition.None,
                        exit = androidx.compose.animation.shrinkHorizontally(
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                            ),
                        ) + androidx.compose.animation.scaleOut(
                            targetScale = 0.3f,
                            animationSpec = morphSpring,
                        ) + androidx.compose.animation.fadeOut(animationSpec = morphSpring),
                    ) {
                        Text(
                            text = String(Character.toChars(op.codePoint)),
                            color = contentColor,
                            fontSize = (16f * AppearanceState.textScale).sp,
                        )
                    }
                }
                is MorphOp.Insert -> {
                    val morphSpring = androidx.compose.animation.core.spring<Float>(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                    )
                    val revealed = revealedStates[index].value
                    androidx.compose.animation.AnimatedVisibility(
                        visible = revealed,
                        enter = androidx.compose.animation.expandHorizontally(
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                            ),
                        ) + androidx.compose.animation.scaleIn(
                            initialScale = 0.3f,
                            animationSpec = morphSpring,
                        ) + androidx.compose.animation.fadeIn(animationSpec = morphSpring),
                        exit = androidx.compose.animation.ExitTransition.None,
                    ) {
                        val insertBlur by androidx.compose.animation.core.animateDpAsState(
                            targetValue = if (revealed) 0.dp else blurStartAtDp,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                            ),
                            label = "morphCharBlur$index",
                        )
                        Text(
                            text = String(Character.toChars(op.codePoint)),
                            color = contentColor,
                            fontSize = (16f * AppearanceState.textScale).sp,
                            modifier = if (canBlur && insertBlur > 0.dp) Modifier.blur(insertBlur) else Modifier,
                        )
                    }
                }
            }
        }
    }
    }
    }
}

@Composable
private fun TextWithMessageStatus(
    message: Message,
    revision: Int,
    contentColor: Color,
    onLongPress: () -> Unit,
    matchBubbleWidth: Boolean,
    bodyOverride: String? = null,
    footer: @Composable () -> Unit,
) {
    // Keep the latest actual text layout without scheduling a second composition/visible jump.
    val textLayout = remember(message.getUuid()) { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    androidx.compose.ui.layout.Layout(
        modifier = if (matchBubbleWidth) Modifier.fillMaxWidth() else Modifier,
        content = {
            LinkifiedMessageText(message, revision, contentColor, onLongPress,
                onTextLayout = { textLayout.value = it }, bodyOverride = bodyOverride)
            Box { footer() }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val text = measurables[0].measure(loose)
        val status = measurables[1].measure(loose)
        val result = textLayout.value
        val last = (result?.lineCount ?: 1) - 1
        val lastRight = result?.getLineRight(last) ?: text.width.toFloat()
        val lastBottom = result?.getLineBottom(last) ?: text.height.toFloat()
        val lastTop = result?.getLineTop(last) ?: 0f
        val rtl = result?.getParagraphDirection(result.getLineStart(last)) == androidx.compose.ui.text.style.ResolvedTextDirection.Rtl
        val gap = 8.dp.roundToPx()
        val fit = fitStatusLine(text.width, text.height, lastRight, lastTop, lastBottom,
            status.width, status.height, constraints.maxWidth, gap, rtl, 2.dp.toPx())
        val width = constraints.constrainWidth(fit.width)
        val statusY = fit.statusY
        val height = constraints.constrainHeight(maxOf(text.height + fit.textY, statusY + status.height))
        layout(width, height) {
            text.placeRelative(0, fit.textY)
            status.placeRelative(width - status.width, statusY)
        }
    }
}

@Composable
internal fun LinkifiedMessageText(
    message: Message,
    revision: Int,
    contentColor: androidx.compose.ui.graphics.Color,
    onLongPress: () -> Unit,
    // Words to mark as search hits (message search results); null in a normal chat.
    highlightTerms: List<String>? = null,
    onTextLayout: (androidx.compose.ui.text.TextLayoutResult) -> Unit = {},
    bodyOverride: String? = null,
) {
    val hitBg = MaterialTheme.colorScheme.primaryFixedDim
    val hitFg = MaterialTheme.colorScheme.onPrimaryFixed
    val linkColor = MaterialTheme.colorScheme.primary
    val xmppBg = MaterialTheme.colorScheme.tertiaryContainer
    val xmppFg = MaterialTheme.colorScheme.onTertiaryContainer
    val context = LocalContext.current
    val msgKey = message.getUuid() ?: System.identityHashCode(message)
    val displayedBody = bodyOverride ?: NewsMessageText.display(context, message)
    val annotated = remember(msgKey, revision, displayedBody, contentColor.value, linkColor.value, xmppBg.value, xmppFg.value, highlightTerms) {
        buildAnnotatedBody(context, message, contentColor, linkColor, xmppBg, xmppFg, highlightTerms, hitBg, hitFg, bodyOverride)
    }
    androidx.compose.foundation.text.BasicText(
        text = annotated,
        onTextLayout = onTextLayout,
        style = androidx.compose.ui.text.TextStyle(
            fontSize = (16f * AppearanceState.textScale).sp,
            color = contentColor,
        ),
        modifier = Modifier.pointerInput(onLongPress) {
            detectTapGestures(onLongPress = { onLongPress() })
        },
    )
}

private fun buildAnnotatedBody(
    context: android.content.Context,
    message: Message,
    contentColor: androidx.compose.ui.graphics.Color,
    linkColor: androidx.compose.ui.graphics.Color,
    xmppBg: androidx.compose.ui.graphics.Color,
    xmppFg: androidx.compose.ui.graphics.Color,
    highlightTerms: List<String>? = null,
    hitBg: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    hitFg: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    bodyOverride: String? = null,
): androidx.compose.ui.text.AnnotatedString {
    val rawBody = (bodyOverride ?: NewsMessageText.display(context, message)).trim()
    return try {
        val body = android.text.SpannableStringBuilder()
        val displayName = eu.siacs.conversations.utils.UIHelper.getMessageDisplayName(message)
        if (message.hasMeCommand() && displayName != null) {
            val replaced = displayName + " " + rawBody.removePrefix(eu.siacs.conversations.entities.Message.ME_COMMAND)
            body.append(replaced)
            body.setSpan(
                android.text.style.StyleSpan(android.graphics.Typeface.BOLD_ITALIC),
                0, displayName.length,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        } else {
            // The "whispered"/"to X" label lives only in MessageFooter now — shown there for
            // every private message (text and file/image alike) instead of inline here, so it
            // doesn't crowd the message text itself.
            body.append(rawBody)
        }
        applyExtendedMessageFormatting(body, contentColor)
        val emojiMatcher = eu.siacs.conversations.utils.Emoticons.getEmojiPattern(body).matcher(body)
        while (emojiMatcher.find()) {
            if (emojiMatcher.start() < emojiMatcher.end()) {
                body.setSpan(
                    android.text.style.RelativeSizeSpan(1.2f),
                    emojiMatcher.start(), emojiMatcher.end(),
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        if (message.conversation.getMode() == eu.siacs.conversations.entities.Conversational.MODE_MULTI
            && message.status == eu.siacs.conversations.entities.Message.STATUS_RECEIVED
            && message.conversation is eu.siacs.conversations.entities.Conversation
        ) {
            val conv = message.conversation as eu.siacs.conversations.entities.Conversation
            val nick = conv.mucOptions?.getActualNick()
            if (!nick.isNullOrEmpty()) {
                val pattern = eu.siacs.conversations.services.NotificationService
                    .generateNickHighlightPattern(nick)
                val matcher = pattern.matcher(body)
                while (matcher.find()) {
                    body.setSpan(
                        android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                        matcher.start(), matcher.end(),
                        android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
        }
        eu.siacs.conversations.utils.StylingHelper.format(body, contentColor.toArgb())
        removeRenderedChatStyleMarkers(body)
        de.gultsch.common.Linkify.addLinks(body)
        if (!highlightTerms.isNullOrEmpty() && hitBg != androidx.compose.ui.graphics.Color.Unspecified) {
            val text = body.toString()
            for (needle in eu.siacs.conversations.utils.StylingHelper.filterHighlightedWords(highlightTerms)) {
                var start = text.indexOf(needle, 0, ignoreCase = true)
                while (start != -1) {
                    val end = start + needle.length
                    body.setSpan(android.text.style.BackgroundColorSpan(hitBg.toArgb()), start, end,
                        android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    body.setSpan(android.text.style.ForegroundColorSpan(hitFg.toArgb()), start, end,
                        android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    start = text.indexOf(needle, end, ignoreCase = true)
                }
            }
        }
        spannableToAnnotated(body, linkColor, xmppBg, xmppFg, context)
    } catch (_: Exception) {
        androidx.compose.ui.text.AnnotatedString(rawBody)
    }
}

private fun spannableToAnnotated(
    spannable: android.text.SpannableStringBuilder,
    linkColor: androidx.compose.ui.graphics.Color,
    xmppBg: androidx.compose.ui.graphics.Color,
    xmppFg: androidx.compose.ui.graphics.Color,
    context: android.content.Context,
): androidx.compose.ui.text.AnnotatedString {
    return androidx.compose.ui.text.buildAnnotatedString {
        append(spannable.toString())
        for (span in spannable.getSpans(0, spannable.length, Any::class.java)) {
            val start = spannable.getSpanStart(span)
            val end = spannable.getSpanEnd(span)
            if (start < 0 || end < 0 || start >= end) continue
            when (span) {
                is android.text.style.StyleSpan -> {
                    val style = when (span.style) {
                        android.graphics.Typeface.BOLD ->
                            androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        android.graphics.Typeface.ITALIC ->
                            androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic)
                        android.graphics.Typeface.BOLD_ITALIC ->
                            androidx.compose.ui.text.SpanStyle(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                            )
                        else -> null
                    }
                    if (style != null) addStyle(style, start, end)
                }
                is android.text.style.UnderlineSpan ->
                    addStyle(androidx.compose.ui.text.SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), start, end)
                is android.text.style.StrikethroughSpan ->
                    addStyle(androidx.compose.ui.text.SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough), start, end)
                is android.text.style.TypefaceSpan ->
                    if (span.family == "monospace") addStyle(
                        androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        start, end,
                    )
                is android.text.style.ForegroundColorSpan ->
                    addStyle(androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(span.foregroundColor)), start, end)
                is android.text.style.BackgroundColorSpan ->
                    addStyle(androidx.compose.ui.text.SpanStyle(background = androidx.compose.ui.graphics.Color(span.backgroundColor)), start, end)
                is android.text.style.RelativeSizeSpan ->
                    addStyle(androidx.compose.ui.text.SpanStyle(fontSize = (16f * AppearanceState.textScale * span.sizeChange).sp), start, end)
                is android.text.style.URLSpan -> {
                    val url = span.url
                    val isXmpp = url.startsWith("xmpp:")
                    val baseStyle = if (isXmpp) {
                        // XMPP URIs get chip-like styling: tertiary container background
                        // signals "this opens inside the app" vs a browser link.
                        androidx.compose.ui.text.SpanStyle(
                            color = xmppFg,
                            background = xmppBg,
                            fontWeight = FontWeight.Medium,
                        )
                    } else {
                        androidx.compose.ui.text.SpanStyle(
                            color = linkColor,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        )
                    }
                    addStyle(baseStyle, start, end)
                    addLink(
                        androidx.compose.ui.text.LinkAnnotation.Clickable(
                            tag = url,
                            styles = androidx.compose.ui.text.TextLinkStyles(style = baseStyle),
                            linkInteractionListener = { openUrl(context, url) },
                        ),
                        start, end,
                    )
                }
            }
        }
        for (underline in spannable.getSpans(0, spannable.length, android.text.style.UnderlineSpan::class.java)) {
            val from = spannable.getSpanStart(underline)
            val to = spannable.getSpanEnd(underline)
            for (strike in spannable.getSpans(from, to, android.text.style.StrikethroughSpan::class.java)) {
                val start = maxOf(from, spannable.getSpanStart(strike))
                val end = minOf(to, spannable.getSpanEnd(strike))
                if (start < end) {
                    val decorations = androidx.compose.ui.text.style.TextDecoration
                    addStyle(androidx.compose.ui.text.SpanStyle(textDecoration = decorations.combine(
                        listOf(decorations.Underline, decorations.LineThrough),
                    )), start, end)
                }
            }
        }
    }
}

private fun openUrl(context: android.content.Context, url: String) {
    val uri = try {
        de.gultsch.common.MiniUri.asMiniUri(url)
    } catch (_: Exception) {
        return
    }
    val asXmpp = when {
        uri is de.gultsch.common.MiniUri.Xmpp -> uri
        uri is de.gultsch.common.MiniUri.Transformable && uri.transform() is de.gultsch.common.MiniUri.Xmpp ->
            uri.transform() as de.gultsch.common.MiniUri.Xmpp
        else -> null
    }
    if (asXmpp != null && asXmpp.isAddress) {
        if (context is ConversationsActivity && context.onXmppUriClicked(asXmpp)) return
        try {
            context.startActivity(
                android.content.Intent(context, eu.siacs.conversations.ui.YuriLauncherActivity::class.java)
                    .apply { data = asXmpp.asUri() }
            )
        } catch (_: android.content.ActivityNotFoundException) {}
        return
    }
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
    if ("web+ap" == uri.scheme) {
        if (intent.resolveActivity(context.packageManager) == null) {
            val https = android.net.Uri.parse(
                "https://${uri.authority}/${com.google.common.base.Joiner.on('/').join(uri.pathSegments)}"
            )
            try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, https)) } catch (_: Exception) {}
            return
        }
    }
    if ("geo" == uri.scheme) intent.setClass(context, eu.siacs.conversations.ui.ShowLocationActivity::class.java)
    else intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_DOCUMENT
    try {
        context.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, eu.siacs.conversations.R.string.no_application_found_to_open_link, android.widget.Toast.LENGTH_SHORT).show()
    }
}


@Composable
private fun RecordingBar(state: ConversationScreenState, recording: RecordingUiState.Active,
    listener: ConversationScreenListener) {
    val available = !state.recordingDiscarding.value
    val video = state.roundVideoControls.takeIf { state.roundVideoOpen.value }
    val conversation = state.conversation.value
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).height(48.dp)
        .roundVideoComposer(state),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { if (video != null) video.onDiscard() else listener.onCancelRecording() },
            enabled = available) {
            Icon(painterResource(R.drawable.ic_delete_24dp), stringResource(R.string.cancel),
                tint = MaterialTheme.colorScheme.error)
        }
        RecordingTimeline(state, recording, listener, Modifier.weight(1f).padding(horizontal = 4.dp))
        RoundVideoEntry(state, available, listener::onOpenRoundVideo)
        val paused = video?.paused ?: recording.paused
        IconButton(
            onClick = { if (video != null) video.onToggle() else listener.onPauseRecording() },
            enabled = available && (video?.canToggle ?: true),
        ) {
            val icon = when {
                !paused -> R.drawable.ic_pause_24dp
                video != null -> R.drawable.ic_play_arrow_24dp
                else -> R.drawable.ic_mic_24dp
            }
            Icon(painterResource(icon), stringResource(if (paused) R.string.recording_resume else R.string.recording_pause))
        }
        // Keep the expressive send appearance active; early taps remain ignored in the handler.
        val send: @Composable (Modifier, Float) -> Unit = { gesture, alpha ->
            FilledIconButton(
                onClick = { if (video != null) video.onSend() else if (available) listener.onSendRecording() },
                enabled = video?.canSend ?: true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(48.dp).then(gesture).graphicsLayer { this.alpha = alpha }) {
                Icon(painterResource(R.drawable.ic_send_24dp), stringResource(R.string.send_message))
            }
        }
        if (video == null && available && conversation != null && state.canSchedule(conversation)) {
            SendLaterGesture(
                identity = conversation.getUuid(),
                selfChat = conversation.withSelf(),
                onSchedule = { at -> listener.onScheduleMessage(at, voice = true) },
                content = send,
                onPickerOpen = { if (!recording.paused) listener.onPauseRecording() },
            )
        } else {
            send(Modifier, 1f)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun InputBar(state: ConversationScreenState, listener: ConversationScreenListener) {
    val context = LocalContext.current
    val conversation = state.conversation.value
    val revision = state.revision.intValue

    val isReadOnlyChannel = remember(conversation, revision) {
        try {
            // A private-message target (set by "Send private message" on a received message —
            // available to any occupant the room's allowpm setting permits, independent of their
            // own participating() rank) must win over the read-only placeholder, or tapping that
            // action in a moderated/announcement channel visibly does nothing: nextCounterpart
            // gets set correctly, but this bar would still show "read only channel" and never
            // render the composer/banner that's supposed to reflect it. Mirrors the priority
            // order the old ConversationFragment.updateChatMsgHint() already used.
            conversation != null &&
                conversation.getNextCounterpart() == null &&
                conversation.getMode() == Conversational.MODE_MULTI &&
                !conversation.mucOptions.participating()
        } catch (_: Exception) {
            false
        }
    }

    if (isReadOnlyChannel) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lock_24dp),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.read_only_channel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val text = state.inputText.value
    val hasText = text.isNotBlank()
    val correcting = state.correcting.value != null
    val hasAttachments = state.attachments.isNotEmpty()
    val recording = state.recordingState.value
    // Only the coarse "are we recording at all" flag drives the transition below — using the
    // full RecordingUiState.Active (elapsedMs ticks every timer tick) as AnimatedContent's
    // targetState made it compare unequal on every tick, re-triggering the enter/exit
    // transition constantly (visible as the whole bar blinking). The live timer value is read
    // separately inside the content lambda so it recomposes normally without retriggering it.
    var lastActiveRecording by remember { mutableStateOf<RecordingUiState.Active?>(null) }
    if (recording is RecordingUiState.Active) {
        lastActiveRecording = recording
    }

    // SharedTransitionLayout wraps the whole bar so the attach (paperclip) icon can share
    // identity between its collapsed toggle position and its slot in the expanded toolbar
    // below, instead of the two independently fading in/out as unrelated icons.
    // EXPERIMENTAL_ANIMATIONS: the bar's own color bumps up slightly above its top edge, driven by
    // the shared rubber-band value (state.rubber) -- the message list does the real stretching,
    // see MessageList.
    val experimentalArch =
        AppearanceState.fullEffects
    val archColor = MaterialTheme.colorScheme.surfaceContainer
    val archModifier =
        if (!experimentalArch) Modifier
        else Modifier.drawBarArch(state.rubber, archColor)

    SharedTransitionLayout {
    Column(
        Modifier.fillMaxWidth().onSizeChanged { state.inputBarHeightPx.intValue = it.height },
    ) {
    // Keep the selected reply status visually separate from the gray draft composer. It describes
    // the sender's current status; it is not part of the unsent message being typed below.
    ReplyStatusComposerChip(state, listener)
    if (recording !is RecordingUiState.Active) FormattingCompatibilityNotice(text)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = archModifier,
    ) {
        Column {
        ComposerBanner(state, listener)
        if (hasAttachments) {
            AttachmentPreviewStrip(state)
        }
        // Mic → recording bar container transform. Fade is handled manually per-branch (see
        // below) instead of AnimatedContent's built-in fade, so the composer row's crossfade
        // can be synced to the mic icon's own rotation progress; only the width interpolation
        // stays automatic, keeping the M3E DefaultSpatial token (380f/0.8f).
        AnimatedContent(
            targetState = recording is RecordingUiState.Active,
            transitionSpec = {
                (EnterTransition.None togetherWith ExitTransition.None).using(
                    SizeTransform(clip = false) { _, _ ->
                        spring(stiffness = 380f, dampingRatio = 0.8f)
                    }
                )
            },
            label = "micToRecordingTransform",
        ) { isRecording ->
        if (isRecording) {
            // Simple fade, unrelated to any rotation.
            val barAlpha by
                this.transition.animateFloat(
                    label = "recordingBarAlpha",
                    transitionSpec = { spring(stiffness = 380f, dampingRatio = 0.8f) },
                ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
            lastActiveRecording?.let {
                Box(modifier = Modifier.graphicsLayer { alpha = barAlpha }) {
                    RecordingBar(state, it, listener)
                }
            }
        } else {
        // Captured here, before nested AnimatedContents shadow `this`. The mic icon rotates
        // away when this row exits (recording starting) and rotates into place when it enters
        // (recording ending/cancelled) — symmetric with the mic's own text-morph rotation. The
        // row's own crossfade is synced to that rotation's progress instead of a plain fade, so
        // the turn is actually visible (held opaque/hidden until ~90% done) rather than getting
        // faded out from under it.
        val recordingRowTransition = this.transition
        val recordingRotation by
            recordingRowTransition.animateFloat(
                label = "recordingRotation",
                transitionSpec = { spring(stiffness = 380f, dampingRatio = 0.8f) },
            ) { state -> if (state == EnterExitState.Visible) 0f else 90f }
        val isRowExiting = recordingRowTransition.targetState == EnterExitState.PostExit
        val recordingRotationProgress = (recordingRotation / 90f).coerceIn(0f, 1f)
        val rowHoldUntil = 0.9f
        val rowAlpha =
            if (isRowExiting) {
                // Stay visible while it spins away; only fade in the final stretch so the
                // motion isn't cut off by the disappearance.
                if (recordingRotationProgress < rowHoldUntil) 1f
                else 1f - (recordingRotationProgress - rowHoldUntil) / (1f - rowHoldUntil)
            } else {
                // Mirror image: reveal quickly at the start, then stay visible for the rest
                // of the turn so you actually watch it spin into place, instead of it staying
                // hidden until the spin is basically already done.
                val arrived = 1f - recordingRotationProgress
                val revealBy = 1f - rowHoldUntil
                (arrived / revealBy).coerceIn(0f, 1f)
            }
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier =
                Modifier.fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .graphicsLayer { alpha = rowAlpha },
        ) {
            // The paperclip: tapping it opens the attach card (AttachCard.kt), which grows out of this
            // very button. The button reports where it is, so the card knows where to grow from, and
            // hides itself while the card is out (the card carries the paperclip icon with it).
            val composerView = androidx.compose.ui.platform.LocalView.current
            IconButton(
                onClick = {
                    state.attachOverKeyboard.value = composerView.canCoverAttachmentKeyboard()
                    state.attachCardOpen.value = true
                },
                modifier =
                    Modifier.onGloballyPositioned { state.attachAnchor.value = it.attachmentBoundsOnScreen() }
                        .graphicsLayer {
                            alpha = if (state.attachProgress.value > 0.002f) 0f else 1f
                        },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_attach_file_24dp),
                    contentDescription = stringResource(R.string.attach_file),
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            ) {
                ComposerTextField(
                    state = state,
                    listener = listener,
                    text = text,
                    modifier = Modifier.onGloballyPositioned {
                        state.sendLaunches.textOrigin = it.boundsInWindow(clipBounds = false)
                    },
                    hintText =
                        if (correcting) stringResource(R.string.send_corrected_message)
                        else conversation?.let { UIHelper.getMessageHint(context, it) }
                            ?: stringResource(R.string.send_message),
                )
            }

            // Morphing send button: rounded square at rest, springs to a pill once there
            // is something to send. M3 Expressive DefaultSpatial spring (380f/0.8f).
            val corner by
                androidx.compose.animation.core.animateDpAsState(
                    targetValue = if (hasText) 24.dp else 14.dp,
                    animationSpec =
                        androidx.compose.animation.core.spring(
                            stiffness = 380f,
                            dampingRatio = 0.8f,
                        ),
                    label = "sendCorner",
                )
            val showMic = !hasText && !correcting && !hasAttachments
            val sendButton: @Composable (Modifier, Float) -> Unit = { gesture, buttonAlpha ->
            FilledIconButton(
                onClick = {
                    when {
                        hasAttachments -> listener.onCommitAttachments()
                        showMic -> listener.onStartRecording()
                        hasText -> listener.onSendTextMessage(text.trim())
                    }
                },
                enabled = showMic || hasText || hasAttachments,
                shape = RoundedCornerShape(corner),
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor =
                            if (showMic) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.primary,
                        contentColor =
                            if (showMic) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onPrimary,
                    ),
                modifier = Modifier.size(48.dp).then(gesture).graphicsLayer { alpha = buttonAlpha },
            ) {
                // Always the plain round send icon, even when the conversation is encrypted —
                // OMEMO still applies to the message, only the icon no longer changes for it.
                val iconRes = when {
                    showMic -> R.drawable.ic_mic_24dp
                    correcting -> R.drawable.ic_done_24dp
                    else -> R.drawable.ic_send_24dp
                }
                // Only the mic icon ever turns; send/done just fade, no rotation. Exiting mic
                // (typing starts) keeps the unchanged M3 Expressive DefaultSpatial spring;
                // entering mic (text cleared, i.e. send → mic) uses a slower, high-bouncy
                // preset spring so that turn is clearly visible as it settles into place.
                AnimatedContent(
                    targetState = iconRes,
                    transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                    label = "micSendIconMorph",
                ) { targetIcon ->
                    val isExiting = targetIcon != iconRes
                    val isMic = targetIcon == R.drawable.ic_mic_24dp
                    val rotation by
                        this.transition.animateFloat(
                            label = "iconRotation",
                            transitionSpec = {
                                if (isMic && !isExiting) {
                                    spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessLow,
                                    )
                                } else {
                                    spring(stiffness = 380f, dampingRatio = 0.8f)
                                }
                            },
                        ) { state ->
                            if (!isMic) {
                                0f
                            } else if (isExiting) {
                                if (state == EnterExitState.PostExit) 90f else 0f
                            } else {
                                // Starts at +90 (to the right) and decreases to 0 — rotationZ is
                                // positive-clockwise, so a decreasing value here is what actually
                                // produces counter-clockwise motion, mirroring the mic's own
                                // clockwise exit.
                                if (state == EnterExitState.PreEnter) 90f else 0f
                            }
                        }
                    // Plain, immediate fade for send/done, which never rotate.
                    val plainAlpha by
                        this.transition.animateFloat(
                            label = "iconPlainAlpha",
                            transitionSpec = { tween(durationMillis = 200) },
                        ) { state ->
                            if (isExiting) {
                                if (state == EnterExitState.PostExit) 0f else 1f
                            } else {
                                if (state == EnterExitState.PreEnter) 0f else 1f
                            }
                        }
                    // Mic's own fade is driven by its own live rotation progress rather than a
                    // guessed delay — a spring has no fixed duration, so a timer can't reliably
                    // track when it settles. Exiting: stay visible while it spins away, only
                    // fade in the final stretch. Entering: mirror image — reveal quickly at the
                    // start, then stay visible for the rest so the turn into place is actually
                    // watchable, instead of staying hidden until the spin is basically done.
                    val holdUntil = 0.9f
                    val iconAlpha =
                        if (!isMic) {
                            plainAlpha
                        } else if (isExiting) {
                            val progress = (rotation / 90f).coerceIn(0f, 1f)
                            if (progress < holdUntil) 1f
                            else 1f - (progress - holdUntil) / (1f - holdUntil)
                        } else {
                            val arrived = 1f - (rotation / 90f).coerceIn(0f, 1f)
                            val revealBy = 1f - holdUntil
                            (arrived / revealBy).coerceIn(0f, 1f)
                        }
                    Icon(
                        painter = painterResource(targetIcon),
                        contentDescription =
                            stringResource(
                                if (targetIcon == R.drawable.ic_mic_24dp)
                                    R.string.attachment_choice_recording
                                else R.string.send_message
                            ),
                        modifier =
                            Modifier.graphicsLayer {
                                rotationZ = rotation + recordingRotation
                                alpha = iconAlpha
                            },
                    )
                }
            }
            }
            if ((hasText || hasAttachments) && conversation != null && state.canSchedule(conversation)) {
                SendLaterGesture(
                    identity = conversation.getUuid(),
                    selfChat = conversation.withSelf(),
                    onSchedule = { at -> listener.onScheduleMessage(at) },
                    content = sendButton,
                )
            } else {
                sendButton(Modifier, 1f)
            }
        }
        } // end else (not recording)
        } // end AnimatedContent content
        }
    }
    }
    } // end SharedTransitionLayout
}

/**
 * The message field: the placeholder and a native EditText. Shared by the Material bar
 * ([InputBar]) and the liquid glass one (LiquidInputBar): the container around it is theirs, the
 * IME-sensitive part below is not copied. [onLayoutInfo], if given, is told how many lines the text
 * shows and how full its last line is (0..1) whenever either may have changed, for the glass bar's
 * stretch. [enabled] false stops it taking input (while a voice message is being recorded).
 */
@Composable
internal fun ComposerTextField(
    state: ConversationScreenState,
    listener: ConversationScreenListener,
    text: String,
    hintText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLayoutInfo: ((lines: Int, lastLineFill: Float) -> Unit)? = null,
) {
    var formattingSelection by remember(state.conversation.value?.getUuid()) {
        mutableStateOf<FormattingSelection?>(null)
    }
    val showFormattingDialog by rememberUpdatedState<(FormattingSelection) -> Unit>(
        { formattingSelection = it },
    )
    formattingSelection?.let { selection ->
        ComposerFormattingDialog(selection) { formattingSelection = null }
    }
    val currentLayoutInfo by androidx.compose.runtime.rememberUpdatedState(onLayoutInfo)
    fun reportLayout(editText: EditText) {
        val callback = currentLayoutInfo ?: return
        val textLayout = editText.layout ?: return
        if (textLayout.lineCount == 0) return
        val available =
            (editText.width - editText.paddingLeft - editText.paddingRight).coerceAtLeast(1)
        callback(
            textLayout.lineCount,
            (textLayout.getLineWidth(textLayout.lineCount - 1) / available).coerceIn(0f, 1f),
        )
    }
    Box(modifier) {
        // Native EditText instead of BasicTextField: autocorrect-revert on some IMEs
        // (reported: Samsung Keyboard) was landing edits in the wrong place against
        // Compose's plain-String text field, producing duplicated words. EditText's
        // Editable/InputConnection is the same mature, decades-tested implementation
        // every other Android messenger's chat input uses, so IME edit commands
        // (autocorrect, autocorrect-revert, composing regions) apply correctly.
        val onSurfaceColor = MaterialTheme.colorScheme.onSurface.toArgb()
        val primaryColor = MaterialTheme.colorScheme.primary.toArgb()
        // Placeholder text lives here instead of EditText's native hint: the hint shares
        // the field's own maxLines (6) and wraps to a second line under width pressure —
        // always a wrapping risk on its own, and it also fought the attach-button shared-
        // element transition's bounds animation when it happened mid-transition: the row
        // would grow taller, snap the paperclip out of its animated position with no
        // transition of its own, then spring back, 2-3 times in a row. Single-line +
        // ellipsis here means the field's width can never affect its height, tap or not.
        if (text.isEmpty()) {
            Text(
                text = hintText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                    .graphicsLayer { alpha = state.sendLaunches.hintAlpha() },
            )
        }
        AndroidView(
            factory = { ctx ->
                object : EditText(ctx) {
                    override fun onKeyPreIme(keyCode: Int, event: android.view.KeyEvent): Boolean {
                        // On Android 11 and 12, catch Back before it dismisses the visible IME.
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                            keyCode == android.view.KeyEvent.KEYCODE_BACK &&
                            state.attachOverKeyboard.value && state.attachCardOpen.value
                        ) {
                            if (event.action == android.view.KeyEvent.ACTION_UP && !event.isCanceled) {
                                if (state.replyStatusPickerVisible.value) state.replyStatusPickerVisible.value = false
                                else state.attachCardOpen.value = false
                            }
                            return true
                        }
                        return super.onKeyPreIme(keyCode, event)
                    }
                }.apply {
                    state.composerEditor = this
                    customSelectionActionModeCallback = formattingAction(this) { showFormattingDialog(it) }
                    background = null
                    setPadding(0, 0, 0, 0)
                    maxLines = 6
                    inputType = InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    textSize = 16f
                    // The glass bar wants to know when the number of lines changes.
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> reportLayout(v as EditText) }
                    var lastText = ""
                    var programmatic = false
                    // Index of the space we auto-inserted after a period, if the very
                    // next keystroke is still pending — lets us tell "typed a real
                    // sentence" from "typed another dot" (see below).
                    var autoSpaceIndex: Int? = null
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(
                            s: CharSequence?, start: Int, count: Int, after: Int,
                        ) = Unit
                        override fun onTextChanged(
                            s: CharSequence?, start: Int, before: Int, count: Int,
                        ) = Unit
                        override fun afterTextChanged(s: Editable?) {
                            if (programmatic || s == null) return
                            val newText = s.toString()
                            // Same "auto-space after a typed period" heuristic as
                            // before, but applied directly on the live Editable —
                            // afterTextChanged fires after IME composing regions
                            // actually settle, so this now fires reliably per
                            // keystroke regardless of keyboard/language.
                            val typedDot =
                                newText.length == lastText.length + 1 &&
                                    newText == "$lastText."
                            if (typedDot) {
                                val pendingAutoSpace = autoSpaceIndex
                                if (pendingAutoSpace != null &&
                                    pendingAutoSpace == lastText.length - 1 &&
                                    lastText.getOrNull(pendingAutoSpace) == ' '
                                ) {
                                    // A dot right after a space we just auto-inserted
                                    // means the user is typing "...", not a new sentence
                                    // — collapse the space so the dots stay together.
                                    programmatic = true
                                    s.delete(pendingAutoSpace, pendingAutoSpace + 1)
                                    programmatic = false
                                    autoSpaceIndex = null
                                } else {
                                    val charBefore = lastText.lastOrNull()
                                    if (charBefore != null && charBefore.isLetter()) {
                                        programmatic = true
                                        s.insert(newText.length, " ")
                                        programmatic = false
                                        autoSpaceIndex = newText.length
                                    } else {
                                        autoSpaceIndex = null
                                    }
                                }
                            } else {
                                autoSpaceIndex = null
                            }
                            lastText = s.toString()
                            state.setInput(lastText)
                            listener.onInputChanged(lastText)
                        }
                    })
                }
            },
            onRelease = { editor ->
                if (state.composerEditor === editor) state.composerEditor = null
            },
            update = { editText ->
                editText.isEnabled = enabled
                editText.setTextColor(onSurfaceColor)
                if (editText.text?.toString() != text) {
                    editText.setText(text)
                    editText.setSelection((editText.text?.length ?: 0))
                }
                // setTextCursorDrawable exists since API 29 -- below that, the cursor
                // just keeps its default drawable/tint instead of the custom color/width.
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    val cursorWidthPx =
                        (2 * editText.resources.displayMetrics.density).toInt()
                    editText.textCursorDrawable = GradientDrawable().apply {
                        setColor(primaryColor)
                        setSize(cursorWidthPx, -1)
                    }
                }
                // How full the last line is, for the glass bar's stretch. (This is the layout of
                // the text from just before this edit; one keystroke of lag does not matter.)
                reportLayout(editText)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** Draws the bar's share of the stretch: a slight bump above this node's top edge, the same color
 * as the node, a quarter of [progress] px (capped at 10dp) in the middle and almost nothing at the
 * corners -- enough to read as the bar being pulled along, never enough to cover messages (the
 * message list does the real rubber-banding). Negative progress (the spring's undershoot) draws
 * nothing. Drawn outside the node's bounds on purpose; nothing in the parent chain clips. */
private fun Modifier.drawBarArch(
    progress: androidx.compose.animation.core.Animatable<Float, *>,
    color: Color,
): Modifier = this.drawBehind {
    val lift = (progress.value * 0.25f).coerceAtMost(10.dp.toPx())
    if (lift > 0.5f) {
        val edge = lift * 0.15f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, 2f)
            lineTo(0f, -edge)
            quadraticTo(size.width / 2f, -2f * lift + edge, size.width, -edge)
            lineTo(size.width, 2f)
            close()
        }
        drawPath(path, color)
    }
}

/** True at animation level Full (or Automatic on a capable device); see [AppearanceState]. */
@Composable
private fun rememberExperimentalAnimations(): Boolean {
    return AppearanceState.fullEffects
}

/** Animates ANY change to this node's size -- a footer label appearing, a download placeholder
 * becoming a thumbnail, a reply card loading in, the tail toggling when a neighbour arrives, a
 * photo batch growing from 2 to 4 -- on the app's usual spatial spring (stiffness 380, damping 0.8:
 * not fast, a touch of bounce). Must come BEFORE any size modifier it should wrap. A no-op unless
 * [enabled]. */
private fun Modifier.animatedSize(enabled: Boolean): Modifier =
    if (enabled) {
        this.animateContentSize(animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f))
    } else {
        this
    }

/** The extra slide the row at [position] (0 = lowest row) adds on top of what the rows below it
 * already pushed: 100%, then 70%, then 50%, and from there it halves for every further row
 * (25%, 12.5%, ...). */
private fun rubberStep(position: Int): Float =
    when {
        position <= 0 -> 1f
        position == 1 -> 0.7f
        else -> Math.pow(0.5, (position - 1).toDouble()).toFloat()
    }

/** Total displacement factor of the row at [position]: its own step PLUS everything below it, i.e.
 * a chain where each row pushes the whole batch above it. Upper rows therefore always move at
 * least as far as lower ones, so rows never slide into each other -- the gap between neighbours
 * just opens by the upper one's step. Converges to ~2.7x the band, so the very top rows travel
 * furthest (and may leave the screen, which is intended). */
private fun rubberOffsetFactor(position: Int): Float {
    var total = 0f
    for (i in 0..position.coerceAtLeast(0)) total += rubberStep(i)
    return total
}

/** Lifts this row by the shared rubber-band value times its chained offset factor. Read inside graphicsLayer so
 * a change only redraws, never recomposes the rows. */
private fun Modifier.rubberLift(
    rubber: androidx.compose.animation.core.Animatable<Float, *>,
    position: Int,
): Modifier {
    val factor = rubberOffsetFactor(position)
    return this.graphicsLayer {
        val v = rubber.value
        translationY = if (v > 0f) -v * factor else 0f
    }
}


/**
 * Scrolls to [index] the way Telegram does for a far target: when it is more than about
 * [screens] screens away, the list first jumps (no animation, nothing in between is composed) to
 * [screens] screens before it, then the last stretch is animated. A long animated flight through
 * hundreds of messages composes and draws every one of them, and that was what stalled the frame
 * rate (it scrolled, stood still, then went on).
 */
suspend fun androidx.compose.foundation.lazy.LazyListState.flyToItem(index: Int, scrollOffset: Int = 0, screens: Int = 2) {
    val visible = layoutInfo.visibleItemsInfo
    val perScreen = visible.size.coerceAtLeast(4)
    val reach = perScreen * screens
    val from = firstVisibleItemIndex
    if (kotlin.math.abs(index - from) > reach) {
        // Land just short of the target, on the side we are coming from.
        val start = if (from > index) index + reach else (index - reach).coerceAtLeast(0)
        scrollToItem(start)
    }
    animateScrollToItem(index, scrollOffset)
}


/** The vCard behind a shared-contact file message, read once per message (null when it cannot be read). */
@Composable
private fun vcardOf(message: Message, activity: XmppActivity?): SharedContact? {
    val uuid = message.getUuid()
    return remember(uuid) {
        try {
            val file = activity?.xmppConnectionService?.fileBackend?.getFile(message)
            if (file == null) null else parseVCard(file)
        } catch (_: Exception) {
            null
        }
    }
}
