package eu.siacs.conversations.ui

import android.graphics.Picture
import android.widget.EditText
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import eu.siacs.conversations.ui.glass.GlassStack
import eu.siacs.conversations.ui.glass.pauseGlassInkWhile
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.roundToInt

internal object SendLaunchMotion {
    const val DURATION_MS = 880
    val expressiveSpring = spring<Float>(dampingRatio = 0.8f, stiffness = 380f, visibilityThreshold = 0.001f)

    // The spring already supplies easing. Bound overshoot for very wide composers and tiny timers.
    fun expressiveRect(from: Rect, to: Rect, progress: Float): Rect {
        if (progress <= 0f) return from
        if (progress == 1f) return to
        val t = progress.coerceAtMost(1.02f)
        val center = from.center + (to.center - from.center) * t
        val width = (from.width + (to.width - from.width) * t).coerceAtLeast(1f)
        val height = (from.height + (to.height - from.height) * t).coerceAtLeast(1f)
        return Rect(center.x - width / 2f, center.y - height / 2f, center.x + width / 2f, center.y + height / 2f)
    }
    fun ease(value: Float): Float { val x = value.coerceIn(0f, 1f); return x * x * (3f - 2f * x) }
    fun material(progress: Float) = ease((progress - 0.40f) / 0.54f)
    fun wobble(progress: Float, amplitude: Float) =
        (sin(progress * PI * 4) * sin(progress * PI) * (1f - progress) * amplitude).toFloat()
    fun rect(from: Rect, to: Rect, progress: Float, density: Float): Rect {
        val travel = ease(progress / 0.83f)
        val size = ease(progress / 0.80f)
        val settle = (sin((progress - 0.55f).coerceAtLeast(0f) / 0.45f * PI) * (1f - progress) * 0.12f).toFloat()
        val width = (from.width + (to.width - from.width) * size) * (1f + settle)
        val height = (from.height + (to.height - from.height) * size) / (1f + settle)
        val cx = from.center.x + (to.center.x - from.center.x) * travel + wobble(progress, 22f * density)
        val cy = from.center.y + (to.center.y - from.center.y) * travel - (sin(progress * PI) * 12f * density).toFloat()
        return Rect(cx - width / 2f, cy - height / 2f, cx + width / 2f, cy + height / 2f)
    }
    fun displacement(height: Float, hasAbove: Boolean, hasBelow: Boolean): Pair<Float, Float> =
        when {
            hasAbove && hasBelow -> -height / 2f to height / 2f
            hasAbove -> -height to 0f
            hasBelow -> 0f to height
            else -> 0f to 0f
        }
}

/** Record the editor's visible lines only once, at send time. Holding the AndroidView's layer
 * would keep a live reference to the editor, which is about to show the next draft. */
internal fun EditText.captureSendText(): Picture? {
    val lines = layout ?: return null
    if (width <= 0 || height <= 0) return null
    return try {
        Picture().also { picture ->
            val canvas = picture.beginRecording(width, height)
            try {
                canvas.translate((totalPaddingLeft - scrollX).toFloat(), (totalPaddingTop - scrollY).toFloat())
                lines.draw(canvas)
            } finally {
                picture.endRecording()
            }
        }
    } catch (_: RuntimeException) {
        // An IME or custom span may require a hardware canvas. Use the submitted string instead.
        null
    }
}

internal class SendLaunchState {
    class Flight(val uuid: String, val conversation: String, val source: Rect, val sourceText: String,
        val voice: Boolean, val textPicture: Picture?) {
        val progress = Animatable(0f)
        var target by mutableStateOf(Rect.Zero)
        var layer by mutableStateOf<GraphicsLayer?>(null)
        var prepared by mutableStateOf(false)
        var firstOfGroup by mutableStateOf(true)
        var lastOfGroup by mutableStateOf(true)
        var alignEnd by mutableStateOf(true)
        var splitReserved = false
    }
    val flights = mutableStateListOf<Flight>()
    var rowTops: State<Map<Any, Float>>? = null
    var textOrigin = Rect.Zero
    var voiceOrigin = Rect.Zero
    private var before: Map<Any, Float> = emptyMap()
    private var rowDriver by mutableStateOf<Flight?>(null)

    fun contains(uuid: String) = flights.any { it.uuid == uuid }
    // Glass is translucent. Delay the empty-field hint until the submitted text moves away.
    fun hintAlpha(): Float {
        val departing = flights.lastOrNull { !it.voice } ?: return 1f
        return SendLaunchMotion.ease((departing.progress.value - 0.12f) / 0.28f)
    }

    fun enqueue(uuid: String?, conversation: String?, source: Rect, text: String, voice: Boolean,
        textPicture: Picture? = null): Boolean {
        if (uuid == null || conversation == null || source.isEmpty || contains(uuid)) return false
        before = rowTops?.value.orEmpty().mapValues { (key, top) -> top + offset(key) }
        val flight = Flight(uuid, conversation, source, text, voice, textPicture)
        rowDriver = flight
        flights += flight
        return true
    }
    fun offset(key: Any): Float {
        val driver = rowDriver ?: return 0f
        val old = before[key] ?: return 0f
        val current = rowTops?.value?.get(key) ?: return 0f
        return (old - current) * (1f - SendLaunchMotion.ease(driver.progress.value / 0.85f))
    }
    fun finish(flight: Flight) {
        flights.remove(flight)
        if (rowDriver === flight || flights.isEmpty()) { rowDriver = null; before = emptyMap() }
    }
    fun clear(keepGeometry: Boolean = false) {
        flights.clear()
        if (!keepGeometry) {
            textOrigin = Rect.Zero
            voiceOrigin = Rect.Zero
        }
        rowDriver = null; before = emptyMap()
    }
}

@Composable
internal fun TrackSendRows(state: SendLaunchState, list: LazyListState) {
    DisposableEffect(state, list) {
        // Read the list's existing layout only at send time and while animating. In this
        // reverseLayout list the offset is measured up from the padded bottom, including
        // any change to the available viewport when a multiline composer shrinks.
        val tops = derivedStateOf {
            val layout = list.layoutInfo
            layout.visibleItemsInfo.associate { item ->
                item.key to (layout.viewportEndOffset - item.offset - item.size).toFloat()
            }
        }
        state.rowTops = tops
        onDispose { if (state.rowTops === tops) state.rowTops = null }
    }
}

internal fun launchRowModifier(state: SendLaunchState, key: String): Modifier {
    if (state.flights.isEmpty()) return Modifier
    return Modifier.drawWithContent {
        // Moving only the drawing keeps the destination's measured coordinates stable.
        translate(top = state.offset(key)) { this@drawWithContent.drawContent() }
    }
}

@Composable
internal fun launchBubbleModifier(state: SendLaunchState?, item: String,
    first: Boolean, last: Boolean, alignEnd: Boolean): Modifier {
    val flight = state?.flights?.firstOrNull { it.uuid == item } ?: return Modifier
    val layer = rememberGraphicsLayer()
    SideEffect { flight.firstOfGroup = first; flight.lastOfGroup = last; flight.alignEnd = alignEnd }
    DisposableEffect(flight) { onDispose { flight.layer = null; state.finish(flight) } }
    return Modifier.onGloballyPositioned { flight.target = it.boundsInWindow(clipBounds = false) }
        .drawWithContent {
            layer.record(IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))) {
                this@drawWithContent.drawContent()
            }
            if (flight.layer !== layer) flight.layer = layer
            // The overlay draws this exact layer until the handoff to the ordinary row.
        }
}

@Composable
internal fun SendLaunchOverlay(state: SendLaunchState, glass: GlassStack?) {
    val enabled = AppearanceState.fullEffects
    LaunchedEffect(state, enabled) { if (!enabled) state.clear(keepGeometry = true) }
    DisposableEffect(state) { onDispose { state.clear() } }
    if (!enabled || state.flights.isEmpty()) return
    if (glass != null) pauseGlassInkWhile { state.flights.isNotEmpty() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // All positions are window coordinates, including in RTL and split-screen layouts.
    Box(
        Modifier.fillMaxSize().clearAndSetSemantics {}
            .onGloballyPositioned { origin = it.boundsInWindow(clipBounds = false).topLeft },
        contentAlignment = androidx.compose.ui.AbsoluteAlignment.TopLeft,
    ) {
        state.flights.toList().forEach { flight ->
            key(flight) { LaunchActor(state, flight, glass, origin) }
        }
    }
}

@Composable
private fun LaunchActor(state: SendLaunchState, flight: SendLaunchState.Flight, glass: GlassStack?, origin: Offset) {
    LaunchedEffect(flight) {
        try {
            val ready = withTimeoutOrNull(700) {
                snapshotFlow { flight.prepared && !flight.target.isEmpty && flight.layer != null }.first { it }
            }
            if (ready != null) {
                val spec = if (glass == null) SendLaunchMotion.expressiveSpring
                    else tween<Float>(SendLaunchMotion.DURATION_MS, easing = LinearEasing)
                flight.progress.animateTo(1f, spec)
            }
        } finally {
            state.finish(flight)
        }
    }
    // Keep the frozen field visible while the lazy list is measuring its new row.
    val density = LocalDensity.current
    val progress = flight.progress.value
    // A second send can still be moving the first destination as it settles.
    val destination = if (flight.target.isEmpty) flight.source
        else flight.target.translate(Offset(0f, state.offset(flight.uuid)))
    val rect = if (glass == null) SendLaunchMotion.expressiveRect(flight.source, destination, progress)
        else SendLaunchMotion.rect(flight.source, destination, progress, density.density)
    val blend = SendLaunchMotion.material(progress)
    val placement = Modifier.absoluteOffset {
        IntOffset((rect.left - origin.x).roundToInt(), (rect.top - origin.y).roundToInt())
    }.size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })

    Box(placement) {
        if (blend < 1f) {
            val surface = if (glass == null) {
                val colors = MaterialTheme.colorScheme
                val corner = 24f - 4f * blend
                val grouped = 24f - 19f * blend
                val top = if (flight.firstOfGroup) corner else grouped
                val bottom = if (flight.lastOfGroup) 24f * (1f - blend) else grouped
                val shape = if (flight.alignEnd) RoundedCornerShape(corner.dp, top.dp, bottom.dp, corner.dp)
                    else RoundedCornerShape(top.dp, corner.dp, corner.dp, bottom.dp)
                // Keep an opaque Material surface under the arriving bubble until its own
                // colour and tail take over. Only the source text crossfades throughout.
                val color = lerp(colors.surfaceContainerHighest, colors.primaryContainer, blend)
                Modifier.clip(shape).background(color.copy(alpha = 1f - SendLaunchMotion.ease((blend - 0.8f) / 0.2f)))
            } else {
                val tail = SendLaunchMotion.ease((progress - 0.30f) / 0.60f)
                val radius = minOf(rect.height, rect.width) / 2f
                val shape = with(density) {
                    bubbleTailShape(
                        flight.alignEnd,
                        groupTopCorner = minOf((if (flight.firstOfGroup) 20.dp else 5.dp).toPx(), radius),
                        largeCorner = minOf(20.dp.toPx(), radius),
                        tailWidth = if (flight.lastOfGroup) maxOf(0.01f, 8.dp.toPx() * tail) else 0.01f,
                        tailHeight = if (flight.lastOfGroup) maxOf(0.01f, 14.dp.toPx() * tail) else 0.01f,
                    )
                }
                // A generic tailed path supports blur, but the lens needs a rounded rectangle.
                Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - blend }
                    .drawBackdrop(glass.base, shape = { shape }, effects = { blur(2.dp.toPx()) }))
                Modifier.clip(shape)
            }
            Box(Modifier.matchParentSize().then(surface)) {
                val picture = flight.textPicture
                if (picture != null) {
                    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - blend }) {
                        // Keep the letters at the editor's scale as the surrounding field resizes.
                        val x = if (layoutDirection == LayoutDirection.Ltr) 16.dp.toPx()
                            else size.width - 16.dp.toPx() - picture.width
                        translate(x, (size.height - picture.height) / 2f) {
                            drawIntoCanvas { it.nativeCanvas.drawPicture(picture) }
                        }
                    }
                } else {
                    Text(
                        flight.sourceText,
                        Modifier.align(if (flight.voice) Alignment.Center else Alignment.CenterStart)
                            .padding(horizontal = if (flight.voice) 0.dp else 16.dp)
                            .graphicsLayer { alpha = 1f - blend },
                        color = MaterialTheme.colorScheme.onSurface,
                        style = if (flight.voice) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge,
                        maxLines = if (flight.voice) 1 else 6, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val layer = flight.layer
        if (layer != null && blend > 0f) {
            Canvas(Modifier.matchParentSize().graphicsLayer { alpha = blend; clip = true }) {
                if (layer.size.width > 0 && layer.size.height > 0) {
                    val sx = size.width / layer.size.width
                    val sy = size.height / layer.size.height
                    if (glass != null) {
                        scale(sx, sy, pivot = Offset.Zero) { drawLayer(layer) }
                    } else {
                        // Resize the container independently of its contents. A short message
                        // should never stretch across the width of a multiline text field.
                        val zoom = minOf(sx, sy).coerceIn(0.85f, 1f)
                        translate((size.width - layer.size.width * zoom) / 2f,
                            (size.height - layer.size.height * zoom) / 2f) {
                            scale(zoom, zoom, pivot = Offset.Zero) { drawLayer(layer) }
                        }
                    }
                }
            }
        }
    }
}
