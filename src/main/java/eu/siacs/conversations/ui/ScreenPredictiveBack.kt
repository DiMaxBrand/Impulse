package eu.siacs.conversations.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow

internal enum class PredictiveBackStyle(val key: String, val title: Int) {
    DEFAULT("default", eu.siacs.conversations.R.string.feature_flag_option_default),
    SQUIRCLE("squircle", eu.siacs.conversations.R.string.predictive_back_squircle);

    companion object {
        const val PREF_KEY = "predictive_back_style"
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

private val DefaultBackShape = RoundedCornerShape(28.dp)
private object SquircleBackShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect.Zero)
        return Outline.Generic(squircleBackPath(size.width, size.height, density.density).asComposePath())
    }
}

internal fun squircleBackPath(width: Float, height: Float, density: Float): android.graphics.Path {
    val radius = (40f * density).coerceAtMost(minOf(width, height) / 2f)
    return RoundedPolygon.rectangle(
        width = width,
        height = height,
        centerX = width / 2f,
        centerY = height / 2f,
        rounding = CornerRounding(radius, smoothing = 1f),
    ).toPath()
}

internal fun smoothBackProgress(current: Float, target: Float): Float {
    val delta = target - current
    return current + if (abs(delta) < 0.02f) delta * 0.78f else delta
}

// Motion geometry adapted from AOSP WindowManager Shell's DefaultCrossActivityBackAnimation
// and CrossActivityBackAnimation (Copyright 2024 The Android Open Source Project, Apache-2.0).
private val AospGesture = android.view.animation.PathInterpolator(0.1f, 0.1f, 0f, 1f)
private val AospCommit = android.view.animation.PathInterpolator(android.graphics.Path().apply {
    moveTo(0f, 0f)
    cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
    cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
})
private val AospAnimator = android.view.animation.AccelerateDecelerateInterpolator()

@Composable
internal fun rememberBackWindowShape(): Shape {
    val view = androidx.compose.ui.platform.LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val radius = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        val insets = view.rootWindowInsets
        listOf(
            android.view.RoundedCorner.POSITION_TOP_LEFT, android.view.RoundedCorner.POSITION_TOP_RIGHT,
            android.view.RoundedCorner.POSITION_BOTTOM_LEFT, android.view.RoundedCorner.POSITION_BOTTOM_RIGHT,
        ).mapNotNull { insets?.getRoundedCorner(it)?.radius }.filter { it > 0 }.minOrNull()
    } else null
    return remember(radius, density) {
        radius?.let { RoundedCornerShape(with(density) { it.toDp() }) } ?: DefaultBackShape
    }
}

internal suspend fun animateToolbarBack(update: (Float) -> Unit) {
    animate(0f, 0.72f, animationSpec = tween(150)) { value, _ -> update(value) }
}

internal suspend fun finishBackPageMotion(
    style: PredictiveBackStyle,
    releasedAt: Float,
    update: (gestureProgress: Float, commitProgress: Float) -> Unit,
) {
    if (style == PredictiveBackStyle.DEFAULT) {
        animate(0f, 1f, animationSpec = tween(450, easing = LinearEasing)) { value, _ ->
            update(releasedAt, AospAnimator.getInterpolation(value))
        }
    } else {
        animate(releasedAt, 1f, animationSpec = spring(dampingRatio = 1f, stiffness = 700f)) { value, _ ->
            update(value, 0f)
        }
    }
}

internal fun GraphicsLayerScope.applyBackPageMotion(
    style: PredictiveBackStyle,
    progress: Float,
    direction: Float,
    vertical: Float,
    commit: Float,
    windowShape: Shape,
    entering: Boolean = false,
) {
    val amount = progress.coerceIn(0f, 1f)
    if (style == PredictiveBackStyle.SQUIRCLE) {
        if (entering) {
            scaleX = 0.8f + 0.2f * amount
        } else {
            clip = true
            shape = SquircleBackShape
            scaleX = 1f - 0.20f * amount
            transformOrigin = TransformOrigin(if (direction > 0f) 0f else 1f, 0.5f)
            translationX = direction * size.width * amount
        }
        scaleY = scaleX
        return
    }

    clip = true
    shape = windowShape
    val gesture = AospGesture.getInterpolation(amount)
    val movement = AospCommit.getInterpolation(commit)
    val margin = 8.dp.toPx()
    val enteringOffset = 96.dp.toPx()
    val closingShift = if (direction > 0f) (size.width * 0.05f - margin) * gesture else 0f
    val verticalRatio = (abs(vertical) / (size.height * 0.5f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val verticalShift = (size.height * 0.05f * gesture - margin).coerceAtLeast(0f) *
        (verticalRatio * (2f - verticalRatio)) * kotlin.math.sign(vertical)
    val exitShift = closingShift + size.width * 0.05f * gesture + enteringOffset
    scaleX = 1f - 0.10f * gesture * (1f - movement)
    scaleY = scaleX
    translationX = if (entering) -enteringOffset * (1f - movement)
        else closingShift + (exitShift - closingShift) * movement
    translationY = verticalShift * (1f - movement)
    alpha = if (entering) 1f else (1f - commit * 5f).coerceAtLeast(0f)
}

@Composable
internal fun AospBackScrim(commit: () -> Float) {
    val maxOpacity = if (androidx.compose.foundation.isSystemInDarkTheme()) 0.8f else 0.2f
    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(Color.Black, alpha = maxOpacity * (1f - commit()))
    })
}

/** Default transition for routes with a real previous screen inside the same window. */
@Composable
internal fun <Page : Enum<Page>> ScreenPredictiveBack(
    current: Page,
    previous: Page?,
    onBack: (Page) -> Unit,
    content: @Composable (Page, (() -> Unit)?) -> Unit,
) {
    val style = AppearanceState.predictiveBackStyle
    val scope = rememberCoroutineScope()
    val saved = rememberSaveableStateHolder()
    var active by remember(current) { mutableStateOf(false) }
    var progress by remember(current) { mutableFloatStateOf(0f) }
    var vertical by remember(current) { mutableFloatStateOf(0f) }
    var commit by remember(current) { mutableFloatStateOf(0f) }
    var direction by remember(current) { mutableFloatStateOf(1f) }

    suspend fun returnToPrevious(events: Flow<BackEventCompat>? = null) {
        val destination = previous
        if (destination == null || active) {
            events?.collect {}
            return
        }
        var originY = 0f
        try {
            if (events == null && !AppearanceState.noMotion) {
                direction = 1f
                active = true
                animateToolbarBack { progress = it }
            }
            events?.collect { event ->
                if (!active) {
                    active = true
                    originY = event.touchY
                    direction = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                }
                // Dampen tiny changes without accumulating lag when the finger moves or reverses.
                progress = smoothBackProgress(progress, event.progress)
                vertical = event.touchY - originY
            }
            if (active) {
                finishBackPageMotion(style, progress) { gesture, finish ->
                    progress = gesture
                    commit = finish
                }
            }
            onBack(destination)
        } catch (_: CancellationException) {
            if (active) {
                try {
                    animate(progress, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 650f)) { v, _ ->
                        progress = v
                    }
                } finally {
                    active = false
                    progress = 0f
                    vertical = 0f
                    commit = 0f
                }
            }
        }
    }

    PredictiveBackHandler(enabled = previous != null) { returnToPrevious(it) }
    val toolbarBack: (() -> Unit)? = if (previous == null) null else {
        { scope.launch { returnToPrevious() }; Unit }
    }
    val surface = MaterialTheme.colorScheme.surface
    val windowShape = rememberBackWindowShape()
    val pages = if (active && previous != null) listOf(previous, current) else listOf(current)
    Box(Modifier.fillMaxSize()) {
        for (page in pages) {
            if (active && page == current && style == PredictiveBackStyle.DEFAULT) {
                AospBackScrim { commit }
            }
            key(page) {
                saved.SaveableStateProvider(page.name) {
                    val outgoing = active && page == current
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (active) {
                                applyBackPageMotion(style, progress, direction, vertical, commit, windowShape,
                                    entering = !outgoing)
                            }
                        }.then(if (active) Modifier.background(surface) else Modifier),
                    ) { content(page, toolbarBack) }
                }
            }
        }
    }
}

/** Drives an in-place screen whose previous state cannot be composed concurrently. */
@Composable
internal fun rememberPredictiveBackMotion(
    enabled: Boolean,
    route: Any,
    onBack: () -> Unit,
): Pair<Modifier, () -> Unit> {
    val style = AppearanceState.predictiveBackStyle
    val scope = rememberCoroutineScope()
    var active by remember(route) { mutableStateOf(false) }
    var progress by remember(route) { mutableFloatStateOf(0f) }
    var commit by remember(route) { mutableFloatStateOf(0f) }
    var direction by remember(route) { mutableFloatStateOf(1f) }
    var vertical by remember(route) { mutableFloatStateOf(0f) }
    val shape = rememberBackWindowShape()
    val performBack by rememberUpdatedState(onBack)

    suspend fun returnToPrevious(events: Flow<BackEventCompat>? = null) {
        if (active) {
            events?.collect {}
            return
        }
        var originY = 0f
        try {
            events?.collect { event ->
                if (!active && !AppearanceState.noMotion) {
                    active = true
                    originY = event.touchY
                    direction = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                }
                progress = smoothBackProgress(progress, event.progress)
                vertical = event.touchY - originY
            }
            if (!active && !AppearanceState.noMotion) {
                active = true
                direction = 1f
                animateToolbarBack { progress = it }
            }
            if (active) {
                finishBackPageMotion(style, progress) { gesture, finish ->
                    progress = gesture
                    commit = finish
                }
            }
            performBack()
        } catch (_: CancellationException) {
            if (active) {
                animate(progress, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 650f)) { value, _ ->
                    progress = value
                }
            }
        } finally {
            active = false
            progress = 0f
            commit = 0f
            vertical = 0f
        }
    }
    PredictiveBackHandler(enabled = enabled) { returnToPrevious(it) }
    val motion = Modifier.graphicsLayer {
        if (active) applyBackPageMotion(style, progress, direction, vertical, commit, shape)
    }
    return motion to { scope.launch { returnToPrevious() }; Unit }
}

/** Previews part of the close motion, then lets the existing exit transition finish it. */
@Composable
internal fun rememberOverlayBackProgress(
    visible: Boolean,
    route: Any? = null,
    onDismiss: () -> Unit,
): State<Float> {
    val progress = remember(route) { mutableFloatStateOf(0f) }
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(visible) {
        if (visible) progress.floatValue = 0f
    }
    PredictiveBackHandler(enabled = visible) { events ->
        try {
            events.collect { event ->
                if (AppearanceState.fullEffects) {
                    progress.floatValue = smoothBackProgress(progress.floatValue, event.progress)
                }
            }
            dismiss()
        } catch (_: CancellationException) {
            try {
                animate(progress.floatValue, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 650f)) { value, _ ->
                    progress.floatValue = value
                }
            } finally {
                progress.floatValue = 0f
            }
        }
    }
    return progress
}

internal fun Modifier.predictiveOverlayMotion(
    progress: State<Float>,
    anchor: TransformOrigin = TransformOrigin.Center,
): Modifier = graphicsLayer {
    val amount = progress.value.coerceIn(0f, 1f)
    val squircle = AppearanceState.predictiveBackStyle == PredictiveBackStyle.SQUIRCLE
    transformOrigin = anchor
    if (squircle && amount > 0f) {
        shape = SquircleBackShape
        clip = true
    } else {
        clip = false
    }
    scaleX = 1f - (if (squircle) 0.20f else 0.10f) * amount
    scaleY = scaleX
    alpha = 1f - 0.15f * amount
}

internal fun Modifier.predictiveScrim(progress: State<Float>): Modifier = graphicsLayer {
    alpha = 1f - 0.55f * progress.value
}
