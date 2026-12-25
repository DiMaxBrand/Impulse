package eu.siacs.conversations.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.roundToInt
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import eu.siacs.conversations.R
import eu.siacs.conversations.ui.glass.LiquidGlassButton
import eu.siacs.conversations.ui.glass.rememberGlassStack
import eu.siacs.conversations.ui.util.Attachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

/*
 * The contact screen, in Compose. A head that is the contact's picture (see ProfileHeader.kt), a row of actions
 * (Material 3 Expressive button group: pressing one widens it and squeezes the others; the ones that do not fit
 * go into its overflow menu), then Expressive cards: who the person is, what they share with you, the recent media,
 * and at the very bottom the encryption keys. In the glass style the picture is glassy and the two buttons on it are
 * glass; the cards below stay Material.
 */

@Composable
fun ContactDetailsScreen(state: ContactDetailsState, actions: ContactDetailsActions) {
    val ui = state.ui
    ProfileDetailsLayout(
        name = ui?.name,
        avatarKey = ui?.avatarKey,
        loadAvatar = { actions.avatar(1024) },
        onAvatar = actions::onAvatar,
        onBack = actions::onBack,
        presence = ui?.presenceLabel,
    ) { titleAlpha, nameModifier, presenceModifier ->
        if (ui != null) DetailsBody(ui, state, actions, titleAlpha, nameModifier, presenceModifier)
    }
}

@Composable
internal fun ProfileDetailsLayout(
    name: String?,
    avatarKey: Any?,
    loadAvatar: () -> Bitmap?,
    onAvatar: () -> Unit,
    onBack: () -> Unit,
    allowPredictive: Boolean = true,
    presence: String? = null,
    body: @Composable (Float, Modifier, Modifier) -> Unit,
) {
    val glass = rememberLiquidGlassEnabled()
    val density = LocalDensity.current
    val view = LocalView.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    val activity = LocalContext.current as? Activity
    val target = remember(activity) {
        @Suppress("DEPRECATION")
        val rect = activity?.intent?.getParcelableExtra<RectF>("profile_back_avatar")
        rect?.takeUnless { it.isEmpty }?.let { Rect(it.left, it.top, it.right, it.bottom) }
    }
    val nameTarget = remember(activity) {
        @Suppress("DEPRECATION")
        activity?.intent?.getParcelableExtra<RectF>("profile_back_name")?.takeUnless { it.isEmpty }
            ?.let { Rect(it.left, it.top, it.right, it.bottom) }
    }
    val returnTicket = remember(activity) { ProfileReturnMotion.ticket.takeIf { target != null && nameTarget != null } }
    androidx.compose.runtime.DisposableEffect(returnTicket) {
        onDispose {
            if (returnTicket != null) ProfileReturnMotion.clear(returnTicket)
        }
    }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var bodyName by remember { mutableStateOf<Rect?>(null) }
    var bodyPresence by remember { mutableStateOf<Rect?>(null) }
    var toolbarPresence by remember { mutableStateOf<Rect?>(null) }
    var flightPresence by remember { mutableStateOf<Rect?>(null) }
    var toolbarName by remember { mutableStateOf<Rect?>(null) }
    var flightName by remember { mutableStateOf<Rect?>(null) }
    var flightStartsInToolbar by remember { mutableStateOf(false) }
    val window = activity?.window
    var backActive by remember { mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backDirection by remember { mutableFloatStateOf(1f) }
    var backVertical by remember { mutableFloatStateOf(0f) }
    var backScroll by remember { mutableFloatStateOf(0f) }
    var openProgress by remember {
        mutableFloatStateOf(if (returnTicket?.opening == true && !AppearanceState.noMotion) 1f else 0f)
    }
    val opening = openProgress > 0f && !backActive
    LaunchedEffect(returnTicket, name, bodyName != null, presence == null || bodyPresence != null) {
        if (opening && name != null && bodyName != null && (presence == null || bodyPresence != null)) {
            returnTicket?.opening = false
            animate(1f, 0f, animationSpec = androidx.compose.animation.core.tween(
                420, easing = androidx.compose.animation.core.FastOutSlowInEasing,
            )) { value, _ -> if (!backActive) openProgress = value }
        }
    }
    val backStyle = AppearanceState.predictiveBackStyle
    val backWindowShape = rememberBackWindowShape()
    var backCommit by remember { mutableFloatStateOf(0f) }

    val canAnimateBack = allowPredictive && target != null && window != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !AppearanceState.noMotion

    suspend fun returnToChat(events: kotlinx.coroutines.flow.Flow<BackEventCompat>? = null) {
        if (backActive) {
            // AndroidX still requires collection if this callback was already dispatched.
            events?.collect {}
            return
        }
        var originY = 0f
        var committed = false
        var sawGesture = false
        val oldBackground = window?.decorView?.background
        fun begin(direction: Float) {
            openProgress = 0f
            returnTicket?.opening = false
            window?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            activity?.setTranslucent(true)
            backScroll = scroll.value.toFloat()
            flightStartsInToolbar = toolbarName?.let { toolbar ->
                bodyName?.let { body -> body.isEmpty || body.top <= toolbar.bottom } ?: true
            } ?: false
            flightName = if (flightStartsInToolbar) toolbarName else bodyName
            flightPresence = if (flightStartsInToolbar) toolbarPresence else bodyPresence
            backDirection = direction
            backActive = true
        }
        try {
            if (events == null) {
                begin(1f)
            } else {
                events.collect { event ->
                    sawGesture = true
                    if (!backActive) {
                        originY = event.touchY
                        begin(if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f)
                    }
                    backProgress = smoothBackProgress(backProgress, event.progress)
                    backVertical = event.touchY - originY
                }
            }
            if (!backActive) begin(1f)
            // Once Back commits, keep rendering this window while letting touches reach chat.
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            if (backActive) {
                if (sawGesture) {
                    finishBackPageMotion(backStyle, backProgress) { gesture, finish ->
                        backProgress = gesture
                        backCommit = finish
                    }
                } else {
                    // Keep the window, avatar and name on one clock for the arrow.
                    animate(0f, 1f, animationSpec = spring(
                        dampingRatio = 1f, stiffness = 16f, visibilityThreshold = 0.002f,
                    )) { value, _ ->
                        val progress = value.coerceIn(0f, 1f)
                        if (backStyle == PredictiveBackStyle.DEFAULT) {
                            val remaining = 1f - progress
                            backProgress = 0.72f * (1f - remaining * remaining)
                            backCommit = progress * progress
                        } else {
                            backProgress = progress
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    activity?.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                }
            }
            committed = true
            activity?.finish() ?: onBack()
        } catch (_: CancellationException) {
            if (backActive) {
                animate(backProgress, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 650f)) { value, _ ->
                    backProgress = value
                }
            }
        } finally {
            if (backActive && !committed) {
                returnTicket?.hideStatus = false
                returnTicket?.hideIdentity = false
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                backActive = false
                backProgress = 0f
                backVertical = 0f
                backCommit = 0f
                window?.setBackgroundDrawable(oldBackground)
                activity?.setTranslucent(false)
            }
        }
    }

    PredictiveBackHandler(enabled = canAnimateBack) { returnToChat(it) }
    val toolbarBack: () -> Unit = {
        if (canAnimateBack) scope.launch { returnToChat() }
        else onBack()
    }

    // The picture.
    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(avatarKey, name) {
        if (name == null) return@LaunchedEffect
        avatarBitmap = withContext(Dispatchers.IO) { loadAvatar() }
    }
    val avatarImage: ImageBitmap? = remember(avatarBitmap) { avatarBitmap?.asImageBitmap() }
    val tint = remember(avatarBitmap) { averageColor(avatarBitmap) }

    // Pulling down at the top: the big picture stretches and springs back.
    val pull = remember { Animatable(0f) }
    val connection = remember(scroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull.value > 0f && available.y < 0f) {
                    val use = min(pull.value, -available.y)
                    scope.launch { pull.snapTo(pull.value - use) }
                    return Offset(0f, -use)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && scroll.value == 0 && source == NestedScrollSource.UserInput) {
                    // A rubber band: the further it is pulled, the less it gives.
                    val cap = with(density) { 160.dp.toPx() }
                    val next = pull.value + available.y * (1f - pull.value / cap).coerceIn(0.1f, 1f) * 0.6f
                    scope.launch { pull.snapTo(next.coerceAtMost(cap)) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (pull.value > 0f) pull.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 260f))
                return Velocity.Zero
            }
        }
    }

    val backdrop = rememberLayerBackdrop()
    val glassStack = rememberGlassStack(backdrop, adaptive = true)
    val tilt = rememberTilt(glass)

    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.positionInWindow() }.nestedScroll(connection),
    ) {
        val width = with(density) { maxWidth.toPx() }
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
        val bigHeight = min(width, with(density) { 440.dp.toPx() })
        val circle = with(density) { 124.dp.toPx() }
        val circleTop = statusTop + with(density) { 64.dp.toPx() }
        // The name sits right under the picture; when the picture is a circle the name is just below it.
        val toCircle = (bigHeight - (circleTop + circle) - with(density) { 8.dp.toPx() }).coerceAtLeast(with(density) { 90.dp.toPx() })
        // Where the camera is (the hole in the screen); none on a screen without one.
        val detectedCamera = remember(view, width, statusTop) { cameraSpot(view) }
        val camera = detectedCamera.takeUnless { AppearanceState.profileForceTopEdge }
        val metrics = HeaderMetrics(
            width = width,
            bigHeight = bigHeight,
            toCircle = toCircle,
            toCamera = toCircle + with(density) { 150.dp.toPx() },
            circle = circle,
            circleTop = circleTop,
            camX = camera?.centerX ?: width / 2f,
            camY = camera?.centerY ?: 0f,
            camR = camera?.radius ?: with(density) { if (glass) 26.dp.toPx() else 22.dp.toPx() },
            hasCamera = camera != null,
            bigCorner = with(density) { 36.dp.toPx() },
        )
        val s = scroll.value.toFloat()

        // The status bar's icons: light over the picture, dark once the bar has its own light background.
        val activity = LocalContext.current as? android.app.Activity
        val dark = androidx.compose.foundation.isSystemInDarkTheme()
        val barSolid = ((s - metrics.toCircle) / (metrics.toCamera - metrics.toCircle)).coerceIn(0f, 1f) > 0.5f
        if (!backActive) androidx.compose.runtime.SideEffect {
            activity?.window?.let {
                androidx.core.view.WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars = !dark && barSolid
            }
        }

        var avatarDragX by remember { mutableFloatStateOf(0f) }
        var draggingAvatar by remember { mutableStateOf(false) }
        if (glass) eu.siacs.conversations.ui.glass.pauseGlassInkWhile {
            scroll.isScrollInProgress || draggingAvatar || backActive || opening
        }
        val avatarStops = listOf(0, metrics.toCircle.toInt(), metrics.toCamera.toInt())
        LaunchedEffect(draggingAvatar) {
            if (!draggingAvatar) {
                launch {
                    if (avatarDragX != 0f) {
                        animate(avatarDragX, 0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 440f)) { x, _ ->
                            avatarDragX = x
                        }
                    }
                }
            }
        }
        val avatarDrag = Modifier.pointerInput(scroll, metrics.toCircle, metrics.toCamera, metrics.camR, glass) {
            detectDragGestures(
                onDragStart = { draggingAvatar = true },
                onDragEnd = {
                    draggingAvatar = false
                    if (scroll.value in 1 until avatarStops.last()) scope.launch {
                        val stop = avatarStops.minBy { kotlin.math.abs(it - scroll.value) }
                        scroll.animateScrollTo(stop, spring(dampingRatio = 0.9f, stiffness = 260f))
                    }
                },
                onDragCancel = { draggingAvatar = false },
            ) { change, delta ->
                change.consume()
                val distance = avatarStops.minOf { kotlin.math.abs(scroll.value - it) }.toFloat()
                val resistance = 0.42f + 0.58f * (distance / 25.dp.toPx()).coerceIn(0f, 1f)
                val vertical = (-delta.y * resistance).coerceAtMost(
                    (metrics.toCamera.toInt() - scroll.value).coerceAtLeast(0).toFloat(),
                )
                scroll.dispatchRawDelta(vertical)
                val atCamera = scroll.value >= metrics.toCamera - 1f
                val pullResistance = if (atCamera && kotlin.math.abs(avatarDragX) < 36.dp.toPx()) {
                    if (glass) 0.42f else 0.57f
                } else 0.85f
                val limit = (metrics.width / 2f - metrics.camR).coerceAtLeast(0f)
                avatarDragX = (avatarDragX + delta.x * pullResistance).coerceIn(-limit, limit)
            }
        }

        var pickupCenter by remember { mutableStateOf(Offset.Zero) }
        var pickupDetached by remember { mutableStateOf(false) }
        val pickupAmount by androidx.compose.animation.core.animateFloatAsState(
            if (pickupDetached) 1f else 0f,
            animationSpec = spring(dampingRatio = 1f, stiffness = 440f),
            label = "profileAvatarPickup",
        )
        val pickupWidth = 80.dp
        val pickupLeft = (metrics.camX - with(density) { pickupWidth.toPx() } / 2f).roundToInt()
        val pickupTop = maxOf(statusTop, metrics.camY + metrics.camR).roundToInt()
        val collapsedPickup = Modifier.pointerInput(pickupLeft, pickupTop, metrics.bigHeight, metrics.circleTop, metrics.camR) {
            val padOrigin = Offset(pickupLeft.toFloat(), pickupTop.toFloat())
            val cutoutCenter = Offset(metrics.camX, metrics.camY)
            val latchDistance = metrics.camR + 22.dp.toPx()
            val breakawayDistance = latchDistance + 24.dp.toPx()
            val freeReach = maxOf(metrics.bigHeight / 2f, 136.dp.toPx())
            val rubberBand = 48.dp.toPx()
            var previousDistance = Float.POSITIVE_INFINITY

            fun distanceToAnchor(point: Offset): Float =
                if (metrics.hasCamera) (point - cutoutCenter).getDistance() else point.y.coerceAtLeast(0f)

            fun constrainPull(point: Offset): Offset {
                val anchor = if (metrics.hasCamera) cutoutCenter else Offset(metrics.camX, 0f)
                val pull = point - anchor
                val length = pull.getDistance()
                val excess = length - freeReach
                if (excess <= 0f) return point
                val stretched = freeReach + rubberBand * (excess / (excess + rubberBand))
                return anchor + pull * (stretched / length)
            }

            detectDragGestures(
                onDragStart = { position ->
                    val point = padOrigin + position
                    previousDistance = distanceToAnchor(point)
                    pickupCenter = constrainPull(point)
                    pickupDetached = true
                    draggingAvatar = true
                },
                onDragEnd = {
                    if (pickupDetached) {
                        val centerX = metrics.width / 2f
                        val cameraCenter = if (metrics.hasCamera) cutoutCenter else Offset(pickupCenter.x, 0f)
                        val standardCenter = Offset(centerX, metrics.circleTop + metrics.circle / 2f)
                        val expandedCenter = Offset(centerX, metrics.bigHeight / 2f)
                        val nearest = listOf(
                            avatarStops[2] to cameraCenter,
                            avatarStops[1] to standardCenter,
                            avatarStops[0] to expandedCenter,
                        ).minBy { (_, center) -> (pickupCenter - center).getDistanceSquared() }.first
                        if (nearest != avatarStops.last()) scope.launch {
                            scroll.animateScrollTo(nearest, spring(dampingRatio = 1f, stiffness = 440f))
                        }
                    }
                    pickupDetached = false
                    draggingAvatar = false
                },
                onDragCancel = {
                    pickupDetached = false
                    draggingAvatar = false
                },
            ) { change, _ ->
                change.consume()
                val point = padOrigin + change.position
                val distance = distanceToAnchor(point)
                if (pickupDetached && distance <= latchDistance && distance < previousDistance) {
                    pickupDetached = false
                } else if (!pickupDetached && distance >= breakawayDistance) {
                    pickupDetached = true
                }
                if (pickupDetached) pickupCenter = constrainPull(point)
                previousDistance = distance
            }
        }

        // Observe idle without keying the effect on isScrollInProgress. animateScrollTo
        // itself sets that flag, so using it as a key cancels the settle as soon as it starts.
        LaunchedEffect(scroll, metrics.toCircle, metrics.toCamera) {
            val stops = listOf(0, metrics.toCircle.toInt(), metrics.toCamera.toInt())
            snapshotFlow { scroll.isScrollInProgress }.collect { scrolling ->
                if (scrolling || draggingAvatar || AppearanceState.noMotion) return@collect
                val position = scroll.value
                if (position !in 1 until stops.last()) return@collect
                val nearest = stops.minByOrNull { kotlin.math.abs(it - position) } ?: position
                if (nearest == position) return@collect
                // A new drag can cancel the scroll mutation without stopping this observer.
                coroutineScope {
                    launch {
                        scroll.animateScrollTo(
                            nearest,
                            spring(dampingRatio = 1f, stiffness = 22f, visibilityThreshold = 0.5f),
                        )
                    }.join()
                }
            }
        }

        val initial = if (backActive) backScroll.coerceAtMost(metrics.toCamera) else s
        val inCamera = initial > metrics.toCircle
        val threshold = if (inCamera) 0.15f else 0f
        val avatarProgress = if (opening) openProgress else backProgress + (1f - backProgress) * backCommit
        val afterThreshold = ((avatarProgress - threshold) / (1f - threshold)).coerceIn(0f, 1f)
        // Ease the emergence while keeping the endpoint and total Back duration fixed.
        val release = if (inCamera) {
            afterThreshold - 0.45f * afterThreshold * (1f - afterThreshold) * (1f - afterThreshold)
        } else afterThreshold
        val form = (release / (if (inCamera) 0.50f else 0.55f)).coerceIn(0f, 1f)
        val easedForm = form * form * (3f - 2f * form)
        val avatarScroll = if (backActive || opening) initial + (metrics.toCircle - initial) * easedForm else s
        // Let the avatar clear the camera before the flight pulls it toward the chat.
        val flight = if (inCamera) ((release - 0.36f) / 0.64f).coerceIn(0f, 1f) else release
        val travel = if (backActive || opening) flight * flight * (3f - 2f * flight) else 0f
        val bodyShift = if (backActive && inCamera) {
            (initial - metrics.toCircle).coerceAtMost(with(density) { 84.dp.toPx() }) * easedForm
        } else 0f

        if (backActive && backStyle == PredictiveBackStyle.DEFAULT) {
            AospBackScrim { backCommit }
        }
        val detailsLayer = Modifier.fillMaxSize().graphicsLayer {
            if (backActive) applyBackPageMotion(backStyle, backProgress, backDirection, backVertical, backCommit, backWindowShape)
        }
        val nameFrom = if (opening) bodyName else flightName
        val movingName = (backActive || opening) && nameTarget != null && nameFrom?.isEmpty == false
        val presenceFrom = if (opening) bodyPresence else flightPresence
        val presenceTarget = returnTicket?.statusBounds
        val movingPresence = (opening || backActive) && presence != null &&
            presence == returnTicket?.identity?.status && presenceFrom?.isEmpty == false && presenceTarget?.isEmpty == false
        androidx.compose.runtime.SideEffect {
            returnTicket?.hideStatus = backActive && movingPresence
        }
        Box(detailsLayer) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(MaterialTheme.colorScheme.surface)) {
                if (name != null) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll, enabled = !backActive && !opening)
                        .graphicsLayer { translationY = bodyShift; alpha = 1f - openProgress }) {
                        Spacer(Modifier.height(with(density) { bigHeight.toDp() }))
                        val mergeProgress = ((s - metrics.toCircle) / (metrics.toCamera - metrics.toCircle)).coerceIn(0f, 1f)
                        body(
                            if (movingName || opening) 0f else profileTitleAlphas(mergeProgress).first,
                            Modifier.onGloballyPositioned { if (!backActive) bodyName = it.boundsInWindow() },
                            Modifier.onGloballyPositioned { if (!backActive) bodyPresence = it.boundsInWindow() }
                                .graphicsAlpha(if (movingPresence) 0f else 1f),
                        )
                        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(40.dp))
                    }
                    val barProgress = ((s - metrics.toCircle) / (metrics.toCamera - metrics.toCircle)).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(110.dp).background(Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f * barProgress), Color.Transparent),
                    )))
                    if (!backActive && !opening) {
                        ProfileHeader(
                            avatarImage, tint, s, pull.value, metrics, glass, tilt,
                            avatarScrollState = scroll,
                            dragModifier = if (glass || !metrics.hasCamera) avatarDrag else null,
                            dragX = avatarDragX,
                            pickupCenter = pickupCenter,
                            pickupAmount = pickupAmount,
                            onClick = onAvatar,
                        )
                    }
                }
            }
            TopBar(name.orEmpty(), s, metrics, glass, glassStack, toolbarBack, movingName,
                Modifier.onGloballyPositioned { if (!backActive) toolbarName = it.boundsInWindow() },
                presence,
                Modifier.onGloballyPositioned { if (!backActive) toolbarPresence = it.boundsInWindow() }
                    .graphicsAlpha(if (movingPresence) 0f else 1f),
            )
        }
        if ((glass || !metrics.hasCamera) && !backActive && !opening &&
            (s >= metrics.toCamera.toInt() || draggingAvatar)
        ) {
            // Start below the system gesture area so pulling from the cutout reaches the app.
            Box(
                Modifier.offset {
                    IntOffset(
                        pickupLeft,
                        pickupTop,
                    )
                }.size(pickupWidth, 64.dp).then(collapsedPickup),
            )
        }

        if ((backActive || opening) && name != null) {
            ProfileHeader(
                bitmap = if (opening && openProgress > 0.5f) returnTicket?.identity?.avatar ?: avatarImage
                    else avatarImage ?: returnTicket?.identity?.avatar,
                tint = tint,
                scroll = avatarScroll,
                pull = pull.value * (1f - travel),
                metrics = metrics,
                glass = glass,
                tilt = tilt,
                destination = target?.translate(-rootOrigin),
                travel = travel,
                onClick = {},
            )
        }
        if (movingName && name != null) {
            val from = requireNotNull(nameFrom).translate(-rootOrigin)
            val to = requireNotNull(nameTarget).translate(-rootOrigin)
            val textProgress = avatarProgress
            if (backActive && returnTicket != null) androidx.compose.runtime.SideEffect {
                returnTicket.hideIdentity = true
            }
            val typography = MaterialTheme.typography
            val sourceStyle = if (!opening && flightStartsInToolbar) typography.titleLarge else typography.headlineMedium
            val destinationStyle = typography.titleMedium
            val measurer = rememberTextMeasurer()
            val source = measurer.measure(
                name,
                style = sourceStyle,
                maxLines = if (!opening && flightStartsInToolbar) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = from.width.roundToInt().coerceAtLeast(1)),
            )
            val destination = measurer.measure(
                name,
                style = destinationStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = to.width.roundToInt().coerceAtLeast(1)),
            )
            val color = MaterialTheme.colorScheme.onSurface
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                val p = textProgress.coerceIn(0f, 1f)
                val origin = Offset(from.left + (to.left - from.left) * p, from.top + (to.top - from.top) * p)
                val width = from.width + (to.width - from.width) * p
                val startSize = sourceStyle.fontSize.value
                val endSize = destinationStyle.fontSize.value
                val size = startSize + (endSize - startSize) * p
                val blend = ((p - 0.65f) / 0.30f).coerceIn(0f, 1f)
                val destinationAlpha = blend * blend * (3f - 2f * blend)
                // Each endpoint is shaped once. The moving bounds only clip the drawings.
                clipRect(left = origin.x, right = origin.x + width) {
                    if (destinationAlpha < 1f) {
                        scale(size / startSize, pivot = origin) {
                            drawText(source, color = color, topLeft = origin, alpha = 1f - destinationAlpha)
                        }
                    }
                    if (destinationAlpha > 0f) {
                        scale(size / endSize, pivot = origin) {
                            drawText(destination, color = color, topLeft = origin, alpha = destinationAlpha)
                        }
                    }
                }
            }
        }
        if (movingPresence && presence != null) {
            val from = requireNotNull(presenceFrom).translate(-rootOrigin)
            val to = requireNotNull(presenceTarget).translate(-rootOrigin)
            val p = avatarProgress.coerceIn(0f, 1f)
            val width = (from.width + (to.width - from.width) * p).coerceAtLeast(1f)
            val sourceSize = if (!opening && flightStartsInToolbar) {
                MaterialTheme.typography.labelMedium.fontSize.value
            } else MaterialTheme.typography.bodyLarge.fontSize.value
            val destinationStyle = MaterialTheme.typography.labelMedium
            val fontSize = sourceSize + (destinationStyle.fontSize.value - sourceSize) * p
            Text(
                presence,
                modifier = Modifier.offset {
                    IntOffset(
                        (from.left + (to.left - from.left) * p).roundToInt(),
                        (from.top + (to.top - from.top) * p).roundToInt(),
                    )
                }.width(with(density) { width.toDp() }).clearAndSetSemantics {},
                style = destinationStyle.copy(fontSize = fontSize.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = returnTicket?.identity?.statusLines ?: 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

private class CameraSpot(val centerX: Float, val centerY: Float, val radius: Float)

/**
 * The camera hole at the top of the screen; null when the phone has none. The cut-out's bounding box is
 * padded by the maker and runs two or three times wider than the lens, so the real outline is used where
 * the system hands it out (Android 14+), and the box is shrunk to roughly the lens otherwise.
 */
private fun cameraSpot(view: android.view.View): CameraSpot? {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P) return null
    val cutout = view.rootWindowInsets?.displayCutout ?: return null
    val box = cutout.boundingRects.firstOrNull { it.top <= 8 && it.width() > 0 && it.height() > 0 } ?: return null
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val path = cutout.cutoutPath
        if (path != null) {
            val b = android.graphics.RectF()
            path.computeBounds(b, true)
            if (b.width() > 0f && b.height() > 0f) {
                return CameraSpot(b.centerX(), b.centerY(), min(b.width(), b.height()) / 2f)
            }
        }
    }
    return CameraSpot(box.exactCenterX(), box.exactCenterY(), min(box.width(), box.height()) * 0.2f)
}

@Composable
private fun TopBar(
    title: String,
    scroll: Float,
    metrics: HeaderMetrics,
    glass: Boolean,
    glassStack: eu.siacs.conversations.ui.glass.GlassStack,
    onBack: () -> Unit,
    hideTitle: Boolean,
    nameModifier: Modifier,
    presence: String?,
    presenceModifier: Modifier,
) {
    val p = ((scroll - metrics.toCircle) / (metrics.toCamera - metrics.toCircle)).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val back: @Composable () -> Unit = {
                Icon(painterResource(R.drawable.ic_arrow_back_24dp), contentDescription = stringResource(R.string.back))
            }
            if (glass) {
                LiquidGlassButton(onClick = onBack, glass = glassStack, modifier = Modifier.size(48.dp)) { back() }
            } else {
                FilledTonalIconButton(
                    onClick = onBack,
                    colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                    ),
                ) { back() }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).graphicsAlpha(if (hideTitle) 0f else profileTitleAlphas(p).second)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = nameModifier,
                )
                if (presence != null) Text(
                    presence, modifier = presenceModifier, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun Modifier.graphicsAlpha(alpha: Float): Modifier = this.alpha(alpha)

// ─── Body ────────────────────────────────────────────────────────────────────────

@Composable
private fun DetailsBody(ui: ContactDetailsUi, state: ContactDetailsState, actions: ContactDetailsActions, titleAlpha: Float, nameModifier: Modifier, presenceModifier: Modifier) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The name, right under the picture (and in the top bar once it has scrolled away).
        Column(Modifier.fillMaxWidth().padding(top = 4.dp).graphicsAlpha(titleAlpha), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                ui.name,
                modifier = nameModifier,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (ui.presenceLabel != null) {
                Text(ui.presenceLabel, modifier = presenceModifier, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (ui.tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ui.tags.forEach { TagChip(it, onClick = {}) }
            }
        }
        ActionRow(ui, actions)
        if (ui.statusMessages.isNotEmpty()) StatusCard(ui)
        AboutCard(ui, actions)
        if (ui.inRoster && ui.send != null && ui.receive != null) PresenceCard(ui, actions)
        if (state.mediaAllowed && state.media.isNotEmpty()) MediaCard(state.media, actions)
        KeysSection(ui, actions)
    }
}

private class ActionItem(
    val icon: Int,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
private fun ActionRow(ui: ContactDetailsUi, actions: ContactDetailsActions) {
    val items = buildList {
        if (!ui.inRoster) add(ActionItem(R.drawable.ic_person_add_24dp, stringResource(R.string.add_contact), actions::onAddToRoster))
        add(ActionItem(R.drawable.ic_chat_24dp, stringResource(R.string.contact_action_message), actions::onMessage))
        ui.addressBookLabel?.let { add(ActionItem(R.drawable.ic_contacts_24dp, stringResource(it), actions::onAddressBook)) }
        add(ActionItem(R.drawable.ic_share_24dp, stringResource(R.string.share_invitation)) { actions.onShareLink(true) })
        add(ActionItem(R.drawable.ic_qr_code_scanner_24dp, stringResource(R.string.share_as_uri)) { actions.onShareLink(false) })
        if (ui.canEditDelete) add(ActionItem(R.drawable.ic_edit_24dp, stringResource(R.string.action_edit_contact), actions::onEdit))
        if (ui.customNotifications) add(ActionItem(R.drawable.ic_notifications_24dp, stringResource(R.string.custom_notifications), actions::onCustomNotifications))
        if (ui.canBlock) add(
            ActionItem(
                R.drawable.ic_cancel_24dp,
                stringResource(if (ui.blocked) R.string.action_unblock_contact else R.string.action_block_contact),
                actions::onBlock,
            ),
        )
        if (ui.canEditDelete) add(ActionItem(R.drawable.ic_delete_24dp, stringResource(R.string.action_delete_contact), actions::onDelete))
    }
    // The buttons that fit sit in a row; the rest are behind the last one ("More"). (The button group of the
    // Material library measures itself with a negative width when its labels do not fit, and crashes; this row
    // works out how many fit by itself.)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val slots = (maxWidth / 92.dp).toInt().coerceAtLeast(2)
        val overflow = items.size > slots
        val shown = if (overflow) items.take(slots - 1) else items
        val rest = if (overflow) items.drop(slots - 1) else emptyList()
        var menu by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.forEach { item -> ActionButton(item.icon, item.label, item.onClick, Modifier.weight(1f)) }
            if (overflow) {
                Box(Modifier.weight(1f)) {
                    ActionButton(R.drawable.ic_more_vert_24dp, stringResource(R.string.contact_action_more), { menu = true }, Modifier.fillMaxWidth())
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        rest.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label) },
                                leadingIcon = { Icon(painterResource(item.icon), contentDescription = null) },
                                onClick = { menu = false; item.onClick() },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** An icon over a label in a tonal tile: pressed, it swells and rounds off (like the library's button group does). */
@Composable
private fun ActionButton(icon: Int, label: String, onClick: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 30.dp else 18.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "actionCorner")
    val scale by animateFloatAsState(if (pressed) 1.08f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "actionScale")
    androidx.compose.material3.Surface(
        onClick = onClick,
        interactionSource = source,
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Column(
            Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 14.dp, top = 6.dp),
    )
}

@Composable
private fun DetailRow(
    position: GroupPosition,
    icon: Int,
    title: String,
    summary: String?,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    ExpressiveGroupRow(position) {
        ListItem(
            leadingContent = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(title) },
            supportingContent = summary?.let { { Text(it) } },
            trailingContent = trailing,
            modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun StatusCard(ui: ContactDetailsUi) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ui.statusMessages.forEachIndexed { i, message ->
            val position = when {
                ui.statusMessages.size == 1 -> GroupPosition.SINGLE
                i == 0 -> GroupPosition.TOP
                i == ui.statusMessages.lastIndex -> GroupPosition.BOTTOM
                else -> GroupPosition.MIDDLE
            }
            ExpressiveGroupRow(position) {
                Text(
                    message,
                    style = if (eu.siacs.conversations.utils.Emoticons.isOnlyEmoji(message)) MaterialTheme.typography.displaySmall else MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun AboutCard(ui: ContactDetailsUi, actions: ContactDetailsActions) {
    data class Row(val icon: Int, val title: String, val summary: String?, val click: (() -> Unit)?)
    val rows = buildList {
        add(Row(R.drawable.ic_person_24dp, ui.address, stringResource(R.string.contact_card_address_hint), actions::onCopyAddress))
        add(Row(R.drawable.ic_contacts_24dp, stringResource(R.string.using_account, ui.account), null, actions::onAccount))
        ui.birthdayText?.let { add(Row(R.drawable.ic_info_outline_24dp, (if (ui.birthdayToday) "🎂 " else "") + it, null, null)) }
        add(Row(R.drawable.ic_info_outline_24dp, ui.genderText, null, actions::onGender))
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, r ->
            val position = when {
                rows.size == 1 -> GroupPosition.SINGLE
                i == 0 -> GroupPosition.TOP
                i == rows.lastIndex -> GroupPosition.BOTTOM
                else -> GroupPosition.MIDDLE
            }
            DetailRow(position, r.icon, r.title, r.summary, r.click)
        }
    }
}

@Composable
private fun PresenceCard(ui: ContactDetailsUi, actions: ContactDetailsActions) {
    val send = ui.send ?: return
    val receive = ui.receive ?: return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        DetailRow(
            GroupPosition.TOP, R.drawable.ic_visibility_24dp, send.label, null,
            onClick = if (send.enabled) ({ actions.onSendPresence(!send.checked) }) else null,
            trailing = { Switch(checked = send.checked, onCheckedChange = if (send.enabled) actions::onSendPresence else null, enabled = send.enabled) },
        )
        DetailRow(
            GroupPosition.BOTTOM, R.drawable.ic_visibility_24dp, receive.label, null,
            onClick = if (receive.enabled) ({ actions.onReceivePresence(!receive.checked) }) else null,
            trailing = { Switch(checked = receive.checked, onCheckedChange = if (receive.enabled) actions::onReceivePresence else null, enabled = receive.enabled) },
        )
    }
}

@Composable
private fun MediaCard(media: List<Attachment>, actions: ContactDetailsActions) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.contact_details_media))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = actions::onViewMedia) { Text(stringResource(R.string.view_media)) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(media.take(12), key = { it.uuid }) { attachment ->
                val density = LocalDensity.current
                val sizePx = with(density) { 96.dp.toPx() }.toInt()
                var preview by remember(attachment) { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(attachment) {
                    preview = withContext(Dispatchers.IO) { actions.preview(attachment, sizePx) }?.asImageBitmap()
                }
                Box(
                    Modifier.size(96.dp).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { actions.onOpenAttachment(attachment) },
                    contentAlignment = Alignment.Center,
                ) {
                    val p = preview
                    if (p != null) {
                        Image(bitmap = p, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(
                            painterResource(eu.siacs.conversations.ui.adapter.MediaAdapter.getImageDrawable(attachment)),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
    }
}

// ─── Keys (the bottom of the screen) ─────────────────────────────────────────────

@Composable
private fun KeysSection(ui: ContactDetailsUi, actions: ContactDetailsActions) {
    if (ui.keys.isEmpty() && ui.pgpKeyHex == null && ui.inactiveToggleLabel == null) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(stringResource(R.string.contact_details_keys))
        if (ui.unverifiedWarning) {
            ExpressiveGroupRow(GroupPosition.SINGLE) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_warning_24dp), contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(R.string.unverified_devices), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val total = ui.keys.size + (if (ui.pgpKeyHex != null) 1 else 0)
            ui.keys.forEachIndexed { i, key ->
                val position = when {
                    total == 1 -> GroupPosition.SINGLE
                    i == 0 -> GroupPosition.TOP
                    i == total - 1 -> GroupPosition.BOTTOM
                    else -> GroupPosition.MIDDLE
                }
                FingerprintItem(position, key, actions)
            }
            if (ui.pgpKeyHex != null) {
                DetailRow(
                    if (total == 1) GroupPosition.SINGLE else GroupPosition.BOTTOM,
                    R.drawable.ic_lock_24dp,
                    ui.pgpKeyHex,
                    stringResource(R.string.openpgp_key_id),
                    onClick = actions::onPgpKey,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ui.inactiveToggleLabel?.let { label ->
                TextButton(onClick = actions::onToggleInactive) { Text(stringResource(label)) }
            }
            Spacer(Modifier.weight(1f))
            if (ui.canScan) {
                FilledTonalButton(onClick = actions::onScan) {
                    Icon(painterResource(R.drawable.ic_qr_code_scanner_24dp), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.scan_qr_code))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FingerprintItem(position: GroupPosition, key: FingerprintRowUi, actions: ContactDetailsActions) {
    var menu by remember { mutableStateOf(false) }
    Box {
        ExpressiveGroupRow(position) {
            Row(
                Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { menu = true }).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            key.highlighted -> stringResource(if (key.x509) R.string.omemo_fingerprint_x509_selected_message else R.string.omemo_fingerprint_selected_message)
                            else -> stringResource(if (key.x509) R.string.omemo_fingerprint_x509 else R.string.omemo_fingerprint)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (key.highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    SelectionContainer {
                        Text(
                            key.pretty,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = if (key.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!key.active) {
                        Text(stringResource(R.string.this_device_is_no_longer_in_use), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(10.dp))
                when {
                    key.verified -> Icon(
                        painterResource(R.drawable.ic_verified_user_24dp),
                        contentDescription = stringResource(R.string.this_device_has_been_verified),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.graphicsAlpha(if (key.active) 1f else 0.45f),
                    )
                    key.active && key.undecided -> TextButton(onClick = { actions.onEnableDevice(key) }) { Text(stringResource(R.string.contact_enable_device)) }
                    else -> Switch(checked = key.trusted, onCheckedChange = if (key.active) { v -> actions.onTrust(key, v) } else null, enabled = key.active)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (key.active && !key.verified) {
                DropdownMenuItem(text = { Text(stringResource(R.string.scan_qr_code)) }, onClick = { menu = false; actions.onScan() })
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.copy_fingerprint)) }, onClick = { menu = false; actions.onCopyKey(key) })
            if (key.verified || (!key.active && key.trusted)) {
                DropdownMenuItem(text = { Text(stringResource(R.string.distrust_omemo_key)) }, onClick = { menu = false; actions.onDistrust(key) })
            }
        }
    }
}
