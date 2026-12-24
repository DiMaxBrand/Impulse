package eu.siacs.conversations.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Only the profile and its originating chat may own the moving identity. */
internal object ProfileReturnMotion {
    class Ticket(val chat: String) {
        var preview by mutableStateOf<Frame?>(null)
        var landing by mutableStateOf<Frame?>(null)
    }

    data class Frame(
        val avatar: Rect,
        val name: Rect,
        val from: Rect,
        val nameFrom: Rect,
        val photo: ImageBitmap?,
        val tint: Color,
        val title: String,
        val titleSize: Float,
        val corner: Float,
        val toolbar: Boolean,
    )

    var ticket by mutableStateOf<Ticket?>(null)
        private set

    fun prepare(chat: String) { ticket = Ticket(chat) }
    fun clear(expected: Ticket) { if (ticket === expected) ticket = null }

    fun interruptLanding(chat: String?) {
        ticket?.takeIf { it.chat == chat && it.landing != null }?.let(::clear)
    }
}

@Composable
internal fun ProfileReturnLanding(
    ticket: ProfileReturnMotion.Ticket,
    frame: ProfileReturnMotion.Frame,
    origin: Offset,
) {
    val motion = remember(frame) { Animatable(0f) }
    LaunchedEffect(ticket, frame) {
        try {
            motion.animateTo(1f, spring(
                dampingRatio = 1f,
                stiffness = if (frame.toolbar) 16f else 650f,
                visibilityThreshold = 0.002f,
            ))
        } finally {
            ProfileReturnMotion.clear(ticket)
        }
    }
    DisposableEffect(ticket, frame) { onDispose { ProfileReturnMotion.clear(ticket) } }
    val density = LocalDensity.current
    val t = motion.value.coerceIn(0f, 1f)
    fun interpolate(start: Rect, end: Rect) = Rect(
        start.left + (end.left - start.left) * t,
        start.top + (end.top - start.top) * t,
        start.right + (end.right - start.right) * t,
        start.bottom + (end.bottom - start.bottom) * t,
    ).translate(-origin)
    val avatar = interpolate(frame.from, frame.avatar)
    val name = interpolate(frame.nameFrom, frame.name)
    val corner = frame.corner + (minOf(avatar.width, avatar.height) / 2 - frame.corner) * t
    val imageModifier = with(density) {
        Modifier.absoluteOffset(avatar.left.toDp(), avatar.top.toDp())
            .size(avatar.width.toDp(), avatar.height.toDp())
            .clip(RoundedCornerShape(corner.coerceAtLeast(0f).toDp()))
            .background(lerp(frame.tint, MaterialTheme.colorScheme.primaryContainer, t))
            .clearAndSetSemantics {}
    }
    if (frame.photo != null) {
        Image(frame.photo, contentDescription = null, modifier = imageModifier, contentScale = ContentScale.Crop)
    } else Box(imageModifier)
    val fontSize = (frame.titleSize + (16f - frame.titleSize) * t).sp
    Text(
        frame.title,
        modifier = with(density) {
            Modifier.absoluteOffset(name.left.toDp(), name.top.toDp())
                .width(name.width.coerceAtLeast(1f).toDp())
                .clearAndSetSemantics {}
        },
        style = MaterialTheme.typography.titleMedium.copy(fontSize = fontSize, lineHeight = fontSize * 1.2f),
        maxLines = if (t > 0.5f) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}
