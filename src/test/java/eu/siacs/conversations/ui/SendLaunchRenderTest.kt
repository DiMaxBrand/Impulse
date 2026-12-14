package eu.siacs.conversations.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import eu.siacs.conversations.ui.glass.rememberGlassStack
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = android.app.Application::class,
    qualifiers = "w360dp-h720dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SendLaunchRenderTest {
    @Test fun expressiveDrawsOneMovingBubbleAndHandsOffToTheOrdinaryRow() = render(voice = false)
    @Test fun expressiveTimerGrowsIntoVoiceMessage() = render(voice = true)
    @Test fun glassStillHandsOffToTheOrdinaryRow() = render(voice = false, glass = true)

    private fun render(voice: Boolean, glass: Boolean = false) {
        // Robolectric normally drains all pending frame callbacks during one idle().
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        ShadowChoreographer.setPaused(true)
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val activity = controller.get()
            val state = SendLaunchState()
            var sent by mutableStateOf(false)
            var origin = Offset.Zero
            val source = if (voice) Rect(30f, 460f, 78f, 480f) else Rect(30f, 460f, 310f, 508f)
            activity.setContent {
                MaterialTheme {
                    Box(Modifier.fillMaxSize().background(Color.White).onGloballyPositioned {
                        origin = it.boundsInWindow().topLeft
                    }) {
                        val backdrop = rememberLayerBackdrop()
                        val list = rememberLazyListState()
                        TrackSendRows(state, list)
                        LazyColumn(Modifier.size(340.dp, 250.dp).layerBackdrop(backdrop),
                            state = list, reverseLayout = true, contentPadding = PaddingValues(bottom = 10.dp)) {
                            if (sent) {
                                item(key = "new") {
                                    Box(Modifier.offset(x = 180.dp).size(140.dp, 60.dp)
                                        .then(launchBubbleModifier(state, "new", first = true, last = true, alignEnd = true))
                                        .background(Color.Red))
                                }
                            }
                            item(key = "previous") {
                                Box(Modifier.size(80.dp, 30.dp).then(launchRowModifier(state, "previous"))
                                    .background(Color.Blue))
                            }
                        }
                        SendLaunchOverlay(state, glass = if (glass) rememberGlassStack(backdrop) else null)
                    }
                }
            }
            val main = shadowOf(Looper.getMainLooper())
            main.idleFor(Duration.ofMillis(80))
            val content = activity.findViewById<View>(android.R.id.content)
            val bitmap = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
            val handler = Handler(Looper.getMainLooper())
            fun draw() {
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                main.idleFor(Duration.ofMillis(16))
                // Glass uses runtime shaders. A software Canvas cannot render them.
                var result: Int? = null
                PixelCopy.request(activity.window, bitmap, { result = it }, handler)
                main.idle()
                assertEquals(PixelCopy.SUCCESS, result)
            }
            fun pixel(x: Int, y: Int) = bitmap.getPixel(x, y)
            draw()
            assertEquals(android.graphics.Color.BLUE, pixel(40, 225))
            val editor = EditText(activity).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(248, 24)
                setPadding(0, 0, 0, 0)
                setTextColor(android.graphics.Color.BLACK)
                setText("Hello")
                measure(View.MeasureSpec.makeMeasureSpec(248, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(24, View.MeasureSpec.EXACTLY))
                layout(0, 0, 248, 24)
            }
            val picture = if (voice) null else requireNotNull(editor.captureSendText())
            assertTrue(state.enqueue("new", "chat", source.translate(origin),
                if (voice) "00:04" else "Hello", voice, picture))
            editor.text.clear()
            val flight = state.flights.single()
            sent = true
            repeat(4) { draw() }
            assertNotNull(flight.layer)
            assertEquals(Rect(180f, 180f, 320f, 240f), flight.target.translate(-origin))
            if (!glass) assertNotEquals(android.graphics.Color.WHITE, pixel(source.center.x.toInt(), source.center.y.toInt()))
            if (!voice) assertTrue((46..104).any { x -> (472..495).any { y ->
                android.graphics.Color.red(pixel(x, y)) < 90
            } })
            assertEquals(android.graphics.Color.WHITE, pixel(250, 210))
            assertEquals(60f, state.offset("previous"), 0f)
            assertEquals(android.graphics.Color.BLUE, pixel(40, 225))
            flight.prepared = true
            var sawTravel = false
            repeat(if (glass) 65 else 45) {
                draw()
                if (flight.progress.value in 0.25f..0.75f) {
                    sawTravel = true
                    if (!glass) {
                        val center = SendLaunchMotion.expressiveRect(flight.source, flight.target,
                            flight.progress.value).center - origin
                        assertNotEquals(android.graphics.Color.WHITE, pixel(center.x.toInt(), center.y.toInt()))
                    }
                }
            }
            assertTrue(sawTravel)
            assertTrue(state.flights.isEmpty())
            assertEquals(android.graphics.Color.WHITE, pixel(source.center.x.toInt(), source.center.y.toInt()))
            assertEquals(android.graphics.Color.BLUE, pixel(40, 165))
            assertEquals(android.graphics.Color.RED, pixel(250, 210))
        } finally {
            controller.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64))
        }
    }
}
