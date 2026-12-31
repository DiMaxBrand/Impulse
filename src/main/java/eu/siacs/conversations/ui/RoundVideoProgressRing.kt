package eu.siacs.conversations.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal class RoundVideoSeek(val fraction: Float)

@Composable
internal fun RoundVideoProgressRing(progress: Float, playing: Boolean, seek: (Float) -> Unit) {
    val currentProgress = rememberUpdatedState(progress)
    val currentSeek = rememberUpdatedState(seek)
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(center.x, center.y) - 7.dp.toPx()
            val angle = currentProgress.value * 2.0 * PI - PI / 2
            val handle = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
            if ((down.position - handle).getDistance() > 19.dp.toPx()) return@awaitEachGesture
            down.consume()
            var previous = currentProgress.value % 1f
            var target = currentProgress.value
            do {
                val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!pointer.pressed) break
                val vector = pointer.position - center
                val next = ((atan2(vector.y, vector.x) / (2 * PI) + 1.25) % 1).toFloat()
                var delta = next - previous
                if (delta > 0.5f) delta -= 1f
                if (delta < -0.5f) delta += 1f
                target = (target + delta).coerceIn(0f, 1f)
                previous = next
                pointer.consume()
                currentSeek.value(target)
            } while (true)
        }
    }) {
        val inset = 7.dp.toPx()
        val diameter = (size.minDimension - 2 * inset).coerceAtLeast(0f)
        val topLeft = center - Offset(diameter / 2, diameter / 2)
        val arcSize = Size(diameter, diameter)
        val sweep = progress.coerceIn(0f, 1f) * 360f
        drawCircle(Color.Black.copy(alpha = 0.45f), diameter / 2, style = Stroke(2.dp.toPx()))
        drawArc(Color.White, -90f, sweep, false, topLeft, arcSize, style = Stroke(2.dp.toPx()))
        val handleLength = if (playing) 5f else 9f
        drawArc(Color.White, sweep - 90f - handleLength / 2, handleLength, false,
            topLeft, arcSize, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    }
}
