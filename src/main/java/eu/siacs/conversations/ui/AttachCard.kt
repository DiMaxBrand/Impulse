package eu.siacs.conversations.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import eu.siacs.conversations.R
import eu.siacs.conversations.entities.Conversational
import eu.siacs.conversations.utils.SupportAccounts
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

private class AttachTile(
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
    val action: () -> Unit,
)

private val TileHeight = 84.dp
private val Gap = 8.dp
private val Pad = 16.dp
private val HeaderHeight = 24.dp

internal fun attachmentBackFraction(progress: Float): Float =
    1f - progress * progress * (3f - 2f * progress) / 3f

/**
 * The attach card of the Material chat layout: the paperclip grows into a card above the message
 * bar, in the tertiary colour, with everything that can be attached (and, on a phone with the support
 * account, the support tools below).
 *
 * It is a container transform done by hand, with two springs of different speed (this is what M3
 * Expressive calls for when a control becomes a surface): the colour switches first, on a stiff
 * spring, and the container's position and size follow a moment later on a softer one. The paperclip
 * itself is preserved through the motion: it travels from the bar into the card's header, as the
 * shared element would. (The bar has a transition scope of its own, so a shared-bounds transform
 * could not reach a card above it; the glass layout's menu uses the same hand-made morph.)
 */
@Composable
internal fun AttachCardOverlay(
    state: ConversationScreenState,
    listener: ConversationScreenListener,
    coversKeyboard: Boolean = false,
) {
    val open = state.attachCardOpen.value
    val progress = state.attachProgress
    val tint = remember { Animatable(0f) }
    val backScope = rememberCoroutineScope()
    LaunchedEffect(open) {
        coroutineScope {
            // The background colour: fast, and first.
            launch {
                tint.animateTo(if (open) 1f else 0f, spring(dampingRatio = 1f, stiffness = 1600f))
            }
            // The expansion: the same moment, a little slower and with a bounce.
            launch {
                delay(if (open) 40 else 0)
                progress.animateTo(
                    if (open) 1f else 0f,
                    spring(dampingRatio = 0.8f, stiffness = 380f),
                )
            }
        }
    }
    // The nested picker is a distinct layer: it closes before the attachment card starts its
    // predictive collapse, matching ordinary Back behaviour.
    val statusBack = rememberOverlayBackProgress(open && state.replyStatusPickerVisible.value) {
        state.replyStatusPickerVisible.value = false
    }
    PredictiveBackHandler(enabled = open && !state.replyStatusPickerVisible.value) { backEvents ->
        try {
            var previousProgress = 0f
            backEvents.collect { event ->
                val p = smoothBackProgress(previousProgress, event.progress.coerceIn(0f, 1f))
                previousProgress = p
                // Reuse the card's actual container-transform progress: the gesture owns its
                // first third, and the existing close animation takes it the rest of the way.
                progress.snapTo(attachmentBackFraction(p))
            }
            // The system committed the gesture. Finish the same transform rather than snapping
            // the menu away at the gesture threshold.
            progress.animateTo(0f, tween(durationMillis = 150))
            state.attachCardOpen.value = false
        } catch (_: kotlinx.coroutines.CancellationException) {
            if (open) {
                backScope.launch {
                    progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f))
                }
            }
        }
    }
    LaunchedEffect(open) {
        if (!open) state.replyStatusPickerVisible.value = false
    }
    if (progress.value <= 0.002f && !open) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val conversation = state.conversation.value
    val showSupport =
        remember(conversation) {
            conversation != null &&
                conversation.getMode() == Conversational.MODE_SINGLE &&
                SupportAccounts.hasSupportAccount(context)
        }
    val close = { state.attachCardOpen.value = false; state.replyStatusPickerVisible.value = false }
    val cardScroll = rememberScrollState()
    var cardViewport by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var replyStatusBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // This is deliberately tied to the reply-status card, rather than the end of the complete
    // attachment sheet. Support-only developer tools can remain below it without being exposed.
    LaunchedEffect(state.replyStatusPickerVisible.value, replyStatusBounds, cardViewport) {
        if (!state.replyStatusPickerVisible.value || replyStatusBounds.isEmpty || cardViewport.isEmpty) return@LaunchedEffect
        val overflow = replyStatusBounds.bottom - cardViewport.bottom
        if (overflow > 1f) cardScroll.animateScrollBy(overflow)
    }
    fun act(action: () -> Unit): () -> Unit = {
        state.attachCardOpen.value = false
        action()
    }
    val tiles =
        listOf(
            AttachTile(R.drawable.ic_image_24dp, R.string.attachment_choice_gallery, act(listener::onAttachImage)),
            AttachTile(R.drawable.ic_camera_alt_24dp, R.string.attachment_choice_camera, act(listener::onTakePhoto)),
            AttachTile(R.drawable.ic_attach_file_24dp, R.string.attachment_choice_file, act(listener::onAttachFile)),
            AttachTile(R.drawable.ic_location_pin_24dp, R.string.attachment_choice_location, act(listener::onShareLocation)),
            AttachTile(R.drawable.ic_contacts_24dp, R.string.attach_phone_contact, act(listener::onSharePhoneContact)),
            AttachTile(R.drawable.ic_person_24dp, R.string.attach_impulse_contact, act(listener::onShareImpulseContact)),
        )
    val supportTiles =
        if (showSupport) {
            listOf(
                AttachTile(R.drawable.ic_report_24dp, R.string.track_menu_label) {
                    state.attachCardOpen.value = false
                    state.trackCardVisible.value = true
                },
                AttachTile(R.drawable.ic_system_update_24dp, R.string.support_check_menu_label, act(listener::onSupportCheckUpdates)),
            )
        } else emptyList()

    var origin by remember { mutableStateOf(Offset.Unspecified) }
    val statusHeight by animateDpAsState(
        targetValue = if (state.replyStatusPickerVisible.value) 340.dp else 48.dp,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f),
        label = "attachmentStatusHeight",
    )
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.localToScreen(Offset.Zero) }
            // Anything outside the card closes it while it is open.
            .then(
                if (open) {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = close,
                    )
                } else Modifier
            )
    ) {
        if (!origin.x.isFinite() || !origin.y.isFinite()) return@BoxWithConstraints
        val cardWidth = min(maxWidth.value - 16f, 360f).dp
        val tileWidth = (cardWidth - Pad * 2 - Gap * 2) / 3
        val rows = (tiles.size + 2) / 3
        val supportBlock = if (supportTiles.isEmpty()) 0.dp else 12.dp + 16.dp + Gap + TileHeight
        val desiredHeight =
            Pad * 2 + HeaderHeight + 12.dp + TileHeight * rows + Gap * (rows - 1) + supportBlock +
                if (conversation?.getMode() == Conversational.MODE_SINGLE) 8.dp + statusHeight else 0.dp
        val reserved = if (coversKeyboard) 0.dp else with(density) { state.inputBarHeightPx.intValue.toDp() }
        val availableHeight = (maxHeight - reserved - 16.dp).coerceAtLeast(1.dp)
        val cardHeight = minOf(desiredHeight, availableHeight)

        val widthPx = with(density) { cardWidth.toPx() }
        val heightPx = with(density) { cardHeight.toPx() }
        val margin = with(density) { 8.dp.toPx() }
        val barHeight = with(density) { reserved.toPx() }
        val targetLeft = margin
        val targetTop = with(density) { maxHeight.toPx() } - barHeight - margin - heightPx

        // Where the paperclip button is, in this overlay's own coordinates (or a guess at the bar's
        // left end before it has been measured).
        val anchor = state.attachAnchor.value
        val a =
            if (anchor.isEmpty) {
                androidx.compose.ui.geometry.Rect(
                    margin,
                    with(density) { maxHeight.toPx() } - barHeight,
                    margin + with(density) { 48.dp.toPx() },
                    with(density) { maxHeight.toPx() } - barHeight + with(density) { 48.dp.toPx() },
                )
            } else anchor.translate(-origin)

        val p = progress.value
        val left = lerp(a.left, targetLeft, p)
        val top = lerp(a.top, targetTop, p)
        val w = lerp(a.width, widthPx, p).coerceAtLeast(1f)
        val h = lerp(a.height, heightPx, p).coerceAtLeast(1f)
        val corner = lerp(24f, 28f, p.coerceIn(0f, 1f)).dp
        val shape = RoundedCornerShape(corner)
        val colors = MaterialTheme.colorScheme
        val dark = androidx.compose.foundation.isSystemInDarkTheme()
        // Seeded Material palettes can have a bright tertiary container in dark mode.
        // Keep its hue as an accent over the dark surface and use one matching foreground.
        val expandedContainer = if (dark) {
            lerpColor(colors.surfaceContainer, colors.tertiaryContainer, 0.20f)
        } else colors.tertiaryContainer
        val expandedContent = if (dark) colors.onSurface else colors.onTertiaryContainer
        val container = lerpColor(colors.surfaceContainer, expandedContainer, tint.value)
        val onContainer = lerpColor(colors.onSurface, expandedContent, tint.value)

        Box(
            Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                .onGloballyPositioned { state.replyStatusContainer.value = it.boundsInWindow() }
                .shadow(6.dp * p.coerceIn(0f, 1f), shape)
                .clip(shape)
                .background(container)
                // Touches inside the card must not reach the dismiss layer below.
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
        ) {
            // The content is laid out at its final size and revealed as the card grows into it.
            Column(
                Modifier.requiredSize(cardWidth, cardHeight)
                    .onGloballyPositioned { cardViewport = it.boundsInWindow() }
                    .graphicsLayer { alpha = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f) }
                    .verticalScroll(cardScroll)
                    .padding(Pad)
            ) {
                Row(Modifier.height(HeaderHeight), verticalAlignment = Alignment.CenterVertically) {
                    // The paperclip itself is drawn above, travelling into this spot.
                    Spacer(Modifier.width(HeaderHeight + 12.dp))
                    Text(
                        text = stringResource(R.string.attach_file),
                        style = MaterialTheme.typography.titleMedium,
                        color = onContainer,
                    )
                }
                Spacer(Modifier.height(12.dp))
                TileRows(tiles, tileWidth, onContainer)
                if (conversation?.getMode() == Conversational.MODE_SINGLE) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = onContainer.copy(alpha = 0.1f),
                        contentColor = onContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().height(statusHeight)
                            .then(if (state.replyStatusPickerVisible.value) {
                                Modifier.predictiveOverlayMotion(statusBack, androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f))
                            } else Modifier)
                            .onGloballyPositioned {
                                val bounds = it.boundsInWindow()
                                state.replyStatusAnchor.value = bounds
                                replyStatusBounds = bounds
                            }) {
                        Column {
                            Row(Modifier.fillMaxWidth().height(48.dp).clickable {
                                state.replyStatusPickerVisible.value = !state.replyStatusPickerVisible.value
                            }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.ic_schedule_24dp), null)
                                Spacer(Modifier.width(10.dp))
                                Text(stringResource(R.string.reply_status_title), Modifier.weight(1f))
                                Icon(painterResource(R.drawable.ic_expand_more_24dp), null)
                            }
                            if (state.replyStatusPickerVisible.value) ReplyStatusChoices(state, listener, showTitle = false)
                        }
                    }
                }
                if (supportTiles.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.attach_support_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = onContainer.copy(alpha = 0.72f),
                        modifier = Modifier.height(16.dp),
                    )
                    Spacer(Modifier.height(Gap))
                    TileRows(supportTiles, tileWidth, onContainer)
                }
            }
        }
        // The paperclip, preserved: from where the button is to the card's header.
        val iconSize = 24.dp
        val iconPx = with(density) { iconSize.toPx() }
        val fromX = a.center.x - iconPx / 2f
        val fromY = a.center.y - iconPx / 2f
        val toX = targetLeft + with(density) { Pad.toPx() }
        val toY = targetTop + with(density) { Pad.toPx() }
        Icon(
            painter = painterResource(R.drawable.ic_attach_file_24dp),
            contentDescription = null,
            tint = onContainer,
            modifier =
                Modifier.offset { IntOffset(lerp(fromX, toX, p).roundToInt(), lerp(fromY, toY, p).roundToInt()) }
                    .size(iconSize),
        )
    }
}

@Composable
private fun TileRows(tiles: List<AttachTile>, tileWidth: androidx.compose.ui.unit.Dp, content: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
        tiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Gap), modifier = Modifier.fillMaxWidth()) {
                row.forEach { tile ->
                    Surface(
                        onClick = tile.action,
                        shape = RoundedCornerShape(20.dp),
                        color = content.copy(alpha = 0.10f),
                        contentColor = content,
                        modifier = Modifier.width(tileWidth).height(TileHeight),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                        ) {
                            Icon(painter = painterResource(tile.icon), contentDescription = null)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(tile.label),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
