package eu.siacs.conversations.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** A retained chat list and an open chat can both be composed, including on tablets.
 * An idle list must never reset the other list's motion. */
object GlassPerformance {
    private val meters = mutableStateListOf<GlassScrollMeter>()
    internal fun attach(meter: GlassScrollMeter) { meters.add(meter) }
    internal fun detach(meter: GlassScrollMeter) { meters.remove(meter) }

    private var programmaticJumps by mutableIntStateOf(0)
    internal val programmaticScroll: Boolean get() = programmaticJumps > 0
    fun beginProgrammaticScroll() { programmaticJumps++ }
    fun endProgrammaticScroll() { programmaticJumps = (programmaticJumps - 1).coerceAtLeast(0) }

    /** Pause adaptive colour readbacks while the content under the lens changes rapidly. */
    val lite: Boolean get() = GlassTuning.lessOften &&
        (programmaticScroll || meters.any { it.fast || it.keyboardMoving })

    internal val scrollBlur: Float get() =
        if (GlassTuning.lessOften) meters.maxOfOrNull { it.blur.value } ?: 0f else 0f

    val FAST_SCROLL_BLUR = 26.dp
}

internal class GlassScrollMeter(private val scope: CoroutineScope) : NestedScrollConnection {
    var fast by mutableStateOf(false)
        private set
    var keyboardMoving by mutableStateOf(false)
    val blur = Animatable(0f)
    var viewport = 1
    private var distance = 0f
    private var sampling = false

    // Hysteresis avoids switching effects repeatedly near one screen per second.
    fun sample(screensPerSecond: Float) {
        if (screensPerSecond > 1f) fast = true
        else if (screensPerSecond < 0.6f) fast = false
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        distance += abs(consumed.y)
        if (!sampling && distance > 0f) {
            sampling = true
            scope.launch {
                var last = System.nanoTime()
                // Only measure while scrolling. One final quiet interval clears the fast flag.
                while (distance > 0f || fast) {
                    delay(250)
                    val now = System.nanoTime()
                    val seconds = (now - last) / 1e9f
                    sample(distance / viewport.coerceAtLeast(1) / seconds)
                    distance = 0f
                    last = now
                }
                sampling = false
            }
        }
        return Offset.Zero
    }
}

/** Attach to the parent of a list whose contents show through the glass. */
@Composable
fun rememberGlassScrollMeter(): Modifier {
    if (!GlassTuning.lessOften) return Modifier
    val scope = rememberCoroutineScope()
    val meter = remember(scope) { GlassScrollMeter(scope) }
    DisposableEffect(meter) {
        GlassPerformance.attach(meter)
        onDispose { GlassPerformance.detach(meter) }
    }
    LaunchedEffect(meter) {
        snapshotFlow { meter.fast || GlassPerformance.programmaticScroll }.collectLatest { fast ->
            val target = if (fast) 1f else 0f
            if (meter.blur.value != target) meter.blur.animateTo(target, tween(if (fast) 260 else 420))
        }
    }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(meter, ime, density) {
        meter.keyboardMoving = false
        snapshotFlow { ime.getBottom(density) }.drop(1).collectLatest {
            meter.keyboardMoving = true
            delay(350)
            meter.keyboardMoving = false
        }
    }
    return Modifier.onSizeChanged { meter.viewport = it.height }.nestedScroll(meter)
}
