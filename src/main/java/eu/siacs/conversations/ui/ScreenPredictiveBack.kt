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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CancellationException

/** Default transition for routes with a real previous screen inside the same window. */
@Composable
internal fun <Page : Enum<Page>> ScreenPredictiveBack(
    current: Page,
    previous: Page?,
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
                val delta = event.progress - progress
                progress += if (abs(delta) < 0.02f) delta * 0.78f else delta
                vertical = event.touchY - originY
            }
            if (active) {
                animate(progress, 1f, animationSpec = spring(dampingRatio = 1f, stiffness = 700f)) { v, _ ->
                    progress = v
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
    val pages = if (active && previous != null) listOf(previous, current) else listOf(current)
    Box(Modifier.fillMaxSize()) {
        for (page in pages) {
            key(page) {
                saved.SaveableStateProvider(page.name) {
                    val outgoing = active && page == current
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            if (outgoing) {
                                val amount = progress.coerceIn(0f, 1f)
                                // Clip on the first active frame, even while progress is still zero.
                                clip = true
                                shape = RoundedCornerShape(28.dp)
                                scaleX = 1f - 0.12f * amount
                                scaleY = scaleX
                                translationX = direction * 30.dp.toPx() * amount
                                translationY = (vertical * 0.17f).coerceIn(-32.dp.toPx(), 32.dp.toPx()) * amount
                                alpha = 1f - ((amount - 0.82f) / 0.18f).coerceIn(0f, 1f)
                            }
                        }.then(if (active) Modifier.background(surface) else Modifier),
                    ) { content(page) }
                }
            }
        }
    }
}
