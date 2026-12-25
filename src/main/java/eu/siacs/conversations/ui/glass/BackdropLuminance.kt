package eu.siacs.conversations.ui.glass

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.sign

/*
 * Adaptive glass uses luminance from the content behind each control. The average guides
 * the glass tint and a small spatial grid lets labels choose contrast independently.
 */

/** DEBUG: the last sampling failure; the readout only shows while something is wrong. */
var lastSampleError by mutableStateOf<String?>(null)

/**
 * Whether the piece should record what is behind it on its next draw. Recording every piece on every
 * frame was a lot of GPU work for a value that is read about three times a second, so a piece only
 * records when its sampler has asked. (Not snapshot state: it is read while drawing.)
 */
internal class RecordRequest {
    @Volatile var due = true
    @Volatile var recorded = 0L
        private set
    fun take(): Boolean {
        if (GlassPerformance.lite || InkSampling.moving > 0) return false
        val requested = due
        due = false
        return requested
    }
    fun captured() { recorded++ }
}

class GlassInk internal constructor(
    /** White text when true, black when false. */
    val lightInk: Boolean,
    /** What is behind the piece, 0 black .. 1 white, animated over a second. */
    internal val level: Animatable<Float, AnimationVector1D>,
    /** Where the piece records what is behind it. */
    internal val layer: GraphicsLayer,
    internal val measured: Float?,
    internal val adaptive: Boolean,
    internal val request: RecordRequest,
    /** Delivers a new sampled grid. Fluid hosts use this after their shared atlas readback. */
    internal val deliver: (Float, LumaGrid) -> Unit,
    /** What is behind the piece as a grid of brightness cells (see [InkRegion]); null until measured. */
    internal val grid: LumaGrid? = null,
)

/** Brightness (0 black .. 1 white) of the backdrop in [cols] x [rows] cells over a piece, row by row. */
internal class LumaGrid(val cols: Int, val rows: Int, val data: FloatArray) {
    /** The mean over the part of the piece given as fractions (0..1) of its width and height. */
    fun mean(l: Float, t: Float, r: Float, b: Float): Float {
        val c0 = (l.coerceIn(0f, 1f) * cols).toInt().coerceIn(0, cols - 1)
        val c1 = (kotlin.math.ceil(r.coerceIn(0f, 1f) * cols).toInt() - 1).coerceIn(c0, cols - 1)
        val r0 = (t.coerceIn(0f, 1f) * rows).toInt().coerceIn(0, rows - 1)
        val r1 = (kotlin.math.ceil(b.coerceIn(0f, 1f) * rows).toInt() - 1).coerceIn(r0, rows - 1)
        var sum = 0f
        var n = 0
        for (y in r0..r1) for (x in c0..c1) { sum += data[y * cols + x]; n++ }
        return if (n > 0) sum / n else 0.5f
    }
}

internal const val GRID_COLS = 24
internal const val GRID_ROWS = 8

internal class GlassReadbackBudget(private val intervalMs: Long = 32L) {
    private var lastStart = Long.MIN_VALUE / 2
    fun waitMillis(now: Long): Long = (lastStart + intervalMs - now).coerceAtLeast(0L)
    fun started(now: Long) { lastStart = now }
}

internal object InkSampling {
    var moving by mutableIntStateOf(0)
    val mutex = Mutex()
    val budget = GlassReadbackBudget()
}

/** Keep GPU readbacks away from finger tracking and from the mode morph's render work. */
@Composable
internal fun pauseGlassInkWhile(moving: () -> Boolean) {
    val current by rememberUpdatedState(moving)
    LaunchedEffect(Unit) {
        snapshotFlow { current() }.collectLatest { active ->
            if (active) {
                InkSampling.moving++
                try { awaitCancellation() } finally { InkSampling.moving-- }
            }
        }
    }
}

/** Downsample on the GPU before readback, instead of copying a full-size control to the CPU. */
internal fun DrawScope.recordGlassInk(ink: GlassInk, sourceSize: Size = size, draw: DrawScope.() -> Unit) {
    if (sourceSize.width <= 0f || sourceSize.height <= 0f) return
    val capture = IntSize(GRID_COLS * 4, GRID_ROWS * 4)
    ink.layer.record(capture) {
        scale(capture.width / sourceSize.width, capture.height / sourceSize.height, Offset.Zero) { draw() }
    }
    ink.request.captured()
}

@Composable
fun rememberGlassInk(adaptive: Boolean, grouped: Boolean = false): GlassInk {
    val enabled = adaptive && GlassTuning.adaptiveInk
    val layer = rememberGraphicsLayer()
    val request = remember { RecordRequest() }
    val level = remember { Animatable(0.5f) }
    val themedLightInk = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
    var lightInk by remember { mutableStateOf(themedLightInk) }
    var measured by remember { mutableStateOf<Float?>(null) }
    var grid by remember { mutableStateOf<LumaGrid?>(null) }
    val scope = rememberCoroutineScope()
    // A transparent part of what is behind counts as the theme's background, not as black.
    val baseLuma = MaterialTheme.colorScheme.background.luminance()
    val deliver: (Float, LumaGrid) -> Unit = { l, next ->
        val old = grid
        if (old == null || !old.data.contentEquals(next.data)) grid = next
        measured = l
        if (lightInk && l > 0.54f) lightInk = false
        else if (!lightInk && l < 0.46f) lightInk = true
        if (kotlin.math.abs(level.targetValue - l) >= 0.02f) {
            scope.launch { level.animateTo(l, tween(durationMillis = 300)) }
        }
    }
    LaunchedEffect(layer, enabled, baseLuma, grouped) {
        // FluidGlassHost samples the backdrop once and delivers each control's grid.
        // Standalone controls keep a local sampler.
        if (grouped) return@LaunchedEffect
        if (!enabled) return@LaunchedEffect
        var lastRead = -1L
        while (isActive) {
            // While the list flies past nobody reads the text; skip the readback and catch up after.
            if (GlassPerformance.lite || InkSampling.moving > 0) {
                delay(300)
                continue
            }
            // Ask for a fresh recording and give a frame time to draw it.
            request.due = true
            delay(60)
            // The layer may not have drawn since the request. Re-reading it would stall on the
            // GPU and recompute an identical grid; leave the request pending for the next draw.
            if (request.recorded == lastRead || request.recorded == 0L) {
                delay(250)
                continue
            }
            val l = try {
                InkSampling.mutex.withLock {
                    val wait = InkSampling.budget.waitMillis(android.os.SystemClock.uptimeMillis())
                    if (wait > 0L) delay(wait)
                    if (GlassPerformance.lite || InkSampling.moving > 0) null else {
                        InkSampling.budget.started(android.os.SystemClock.uptimeMillis())
                        lastRead = request.recorded
                        sampleLuma(layer, baseLuma) { next ->
                            val old = grid
                            if (old == null || !old.data.contentEquals(next.data)) grid = next
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastSampleError = e.javaClass.simpleName + ": " + e.message
                null
            }
            if (l == null) {
                // Not drawn yet: try again soon.
                delay(250)
                continue
            }
            measured = l
            // Hysteresis around the middle, so the text does not flicker on a mid-grey backdrop.
            if (lightInk && l > 0.54f) lightInk = false
            else if (!lightInk && l < 0.46f) lightInk = true
            // The glass follows quickly (the demo's one second is for a still backdrop; here the list
            // scrolls under the piece); this also paces the loop, about three samples a second.
            if (kotlin.math.abs(level.targetValue - l) >= 0.02f) {
                level.animateTo(l, tween(durationMillis = 300))
            } else {
                delay(300)
            }
        }
    }
    return GlassInk(if (enabled) lightInk else themedLightInk, level, layer, measured, enabled, request, deliver, if (enabled) grid else null)
}

internal suspend fun sampleLuma(layer: GraphicsLayer, baseLuma: Float, onGrid: (LumaGrid) -> Unit): Float? {
    if (layer.size.width <= 0 || layer.size.height <= 0) return null
    // Capture on the owning context; pixel conversion and grid math run off the UI thread.
    val captured = layer.toImageBitmap().asAndroidBitmap()
    val result = withContext(Dispatchers.Default) {
        val src = if (captured.config == Bitmap.Config.HARDWARE) captured.copy(Bitmap.Config.ARGB_8888, false) else captured
        if (src == null || src.width <= 0 || src.height <= 0) return@withContext null
        val pixels = IntArray(src.width * src.height)
        src.getPixels(pixels, 0, src.width, 0, 0, src.width, src.height)
        lumaGrid(pixels, src.width, 0, src.width, src.height, baseLuma)
    } ?: return null
    onGrid(result.second)
    return result.first
}

/** Builds one existing 24 x 8 ink grid from a rectangular tile in a shared captured bitmap. */
internal fun lumaGrid(
    pixels: IntArray,
    stride: Int,
    topOffset: Int,
    width: Int,
    height: Int,
    baseLuma: Float,
    leftOffset: Int = 0,
): Pair<Float, LumaGrid> {
    val cells = FloatArray(GRID_COLS * GRID_ROWS)
    var total = 0f
    for (y in 0 until GRID_ROWS) for (x in 0 until GRID_COLS) {
        val left = x * width / GRID_COLS
        val right = ((x + 1) * width / GRID_COLS).coerceAtLeast(left + 1)
        val top = y * height / GRID_ROWS
        val bottom = ((y + 1) * height / GRID_ROWS).coerceAtLeast(top + 1)
        var sum = 0f
        var count = 0
        for (py in top until bottom) for (px in left until right) {
            val c = pixels[(topOffset + py) * stride + leftOffset + px]
            val a = ((c ushr 24) and 0xFF) / 255f
            val luminance = (0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
            sum += luminance * a + baseLuma * (1f - a)
            count++
        }
        val cell = if (count > 0) sum / count else baseLuma
        cells[y * GRID_COLS + x] = cell
        total += cell
    }
    return Pair(total / cells.size, LumaGrid(GRID_COLS, GRID_ROWS, cells))
}

/** Brightness of the glass for a backdrop of this luminance (no lift on the bright side: milky). */
internal fun glassBrightness(level: Float): Float {
    val x = level * 2f - 1f
    val l = sign(x) * x * x
    return if (l > 0f) 0.1f else 0.1f + (-0.2f - 0.1f) * (-l)
}

/** Contrast of the glass: kept whole (lowering it greyed the glass). */
@Suppress("UNUSED_PARAMETER")
internal fun glassContrast(level: Float): Float = 1f

/** The content of a glass piece with its ink; themed as usual on a screen that does not adapt. */
@Composable
fun GlassInkBox(
    modifier: Modifier,
    alignment: Alignment,
    ink: GlassInk,
    content: @Composable BoxScope.() -> Unit,
) {
    // The ink fades instead of jumping, but quickly: black to white passes through grey, which reads
    // worst, so the fade is short enough that the grey is only a flash.
    val target = onGlassColors(MaterialTheme.colorScheme, ink.lightInk)
    val onSurface by animateColorAsState(target.onSurface, tween(durationMillis = 250), label = "inkOnSurface")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, tween(durationMillis = 250), label = "inkOnSurfaceVariant")
    val scheme = if (ink.adaptive) {
        MaterialTheme.colorScheme.copy(onSurface = onSurface, onSurfaceVariant = onSurfaceVariant)
    } else {
        MaterialTheme.colorScheme
    }
    val field = remember { InkField() }
    field.grid = ink.grid
    field.lightInk = ink.lightInk
    field.adaptive = ink.adaptive
    MaterialTheme(colorScheme = scheme) {
        androidx.compose.runtime.CompositionLocalProvider(LocalInkField provides field) {
        Box(modifier.onGloballyPositioned { field.coords = it }, contentAlignment = alignment) {
            content()
        }
        }
    }
}

/** What a [GlassInkBox] knows about the backdrop behind it, for the [InkRegion]s inside. */
internal class InkField {
    var grid by mutableStateOf<LumaGrid?>(null)
    var lightInk by mutableStateOf(true)
    var adaptive by mutableStateOf(false)
    var coords: androidx.compose.ui.layout.LayoutCoordinates? = null
}

internal val LocalInkField = androidx.compose.runtime.compositionLocalOf<InkField?> { null }

/**
 * Text (or an icon) that looks at what is behind IT, not behind the whole glass piece: it takes its
 * ink from the brightness of just the cells of the piece it covers. A name over a dark message can
 * be white while the line under it, over a light part, stays dark. Outside an adaptive piece it
 * changes nothing.
 */
@Composable
fun InkRegion(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val field = LocalInkField.current
    if (field == null || !field.adaptive) {
        Box(modifier) { content() }
        return
    }
    var fractions by remember { mutableStateOf<FloatArray?>(null) }
    var light by remember { mutableStateOf(field.lightInk) }
    val g = field.grid
    val f = fractions
    if (g != null && f != null) {
        val l = g.mean(f[0], f[1], f[2], f[3])
        // The same hysteresis as the piece itself.
        if (light && l > 0.54f) light = false else if (!light && l < 0.46f) light = true
    } else if (light != field.lightInk && g == null) {
        light = field.lightInk
    }
    val target = onGlassColors(MaterialTheme.colorScheme, light)
    val onSurface by animateColorAsState(target.onSurface, tween(durationMillis = 250), label = "regionOnSurface")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, tween(durationMillis = 250), label = "regionOnSurfaceVariant")
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(onSurface = onSurface, onSurfaceVariant = onSurfaceVariant)) {
        Box(
            modifier.onGloballyPositioned { c ->
                val root = field.coords
                if (root != null && root.isAttached && c.isAttached) {
                    val b = root.localBoundingBoxOf(c)
                    val w = root.size.width.toFloat().coerceAtLeast(1f)
                    val h = root.size.height.toFloat().coerceAtLeast(1f)
                    val n = floatArrayOf(b.left / w, b.top / h, b.right / w, b.bottom / h)
                    val o = fractions
                    if (o == null || (0..3).any { kotlin.math.abs(o[it] - n[it]) > 0.01f }) fractions = n
                }
            },
        ) { content() }
    }
}

/** The ink for a glass piece's content: dark text over a bright backdrop, white over a dark one. */
fun onGlassColors(scheme: ColorScheme, underDark: Boolean): ColorScheme =
    scheme.copy(
        onSurface = if (underDark) Color.White else Color(0xFF1B1B1F),
        onSurfaceVariant = if (underDark) Color(0xFFE6E0E9) else Color(0xFF45464F),
    )
