package eu.siacs.conversations.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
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
        val radius = with(density) { 40.dp.toPx() }.coerceAtMost(size.minDimension / 2f)
        val polygon = RoundedPolygon.rectangle(
            width = size.width,
            height = size.height,
            centerX = size.width / 2f,
            centerY = size.height / 2f,
            rounding = CornerRounding(radius, smoothing = 1f),
        )
        return Outline.Generic(polygon.toPath().asComposePath())
    }
}

internal fun smoothBackProgress(current: Float, target: Float): Float {
    val delta = target - current
    return current + if (abs(delta) < 0.02f) delta * 0.78f else delta
}

internal fun GraphicsLayerScope.applyBackPageMotion(
    style: PredictiveBackStyle,
    progress: Float,
    direction: Float,
    vertical: Float,
) {
    val amount = progress.coerceIn(0f, 1f)
    val squircle = style == PredictiveBackStyle.SQUIRCLE
    clip = true
    shape = if (squircle) SquircleBackShape else DefaultBackShape
    scaleX = 1f - (if (squircle) 0.20f else 0.12f) * amount
    scaleY = scaleX
    if (squircle) {
        transformOrigin = TransformOrigin(if (direction > 0f) 0f else 1f, 0.5f)
        translationX = direction * size.width * amount
    } else {
        translationX = direction * 30.dp.toPx() * amount
        translationY = (vertical * 0.17f).coerceIn(-32.dp.toPx(), 32.dp.toPx()) * amount
        alpha = 1f - ((amount - 0.82f) / 0.18f).coerceIn(0f, 1f)
    }
}

/** Default transition for routes with a real previous screen inside the same window. */
@Composable
internal fun <Page : Enum<Page>> ScreenPredictiveBack(
    current: Page,
    previous: Page?,
    style: PredictiveBackStyle,
    onBack: (Page) -> Unit,
    content: @Composable (Page) -> Unit,
) {
    val saved = rememberSaveableStateHolder()
    var active by remember(current) { mutableStateOf(false) }
    var progress by remember(current) { mutableFloatStateOf(0f) }
    var vertical by remember(current) { mutableFloatStateOf(0f) }
    var direction by remember(current) { mutableFloatStateOf(1f) }

    PredictiveBackHandler(enabled = previous != null) { events ->
        val destination = previous ?: return@PredictiveBackHandler
        var originY = 0f
        try {
            events.collect { event ->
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
                val releasedAt = progress
                animate(0f, 1f, animationSpec = spring(dampingRatio = 1f, stiffness = 700f)) { fraction, _ ->
                    progress = releasedAt + (1f - releasedAt) * fraction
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
                }
            }
        }
    }

    val surface = MaterialTheme.colorScheme.surface
    val squircle = style == PredictiveBackStyle.SQUIRCLE
    val pages = if (active && previous != null) listOf(previous, current) else listOf(current)
    Box(Modifier.fillMaxSize()) {
        for (page in pages) {
            key(page) {
                saved.SaveableStateProvider(page.name) {
                    val outgoing = active && page == current
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (outgoing) {
                                applyBackPageMotion(style, progress, direction, vertical)
                            } else if (active && squircle) {
                                scaleX = 0.8f + 0.2f * progress.coerceIn(0f, 1f)
                                scaleY = scaleX
                            }
                        }.then(if (active) Modifier.background(surface) else Modifier),
                    ) { content(page) }
                }
            }
        }
    }
}
