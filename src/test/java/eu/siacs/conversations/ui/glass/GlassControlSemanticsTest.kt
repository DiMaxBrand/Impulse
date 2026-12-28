package eu.siacs.conversations.ui.glass

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.state.ToggleableState
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlassControlSemanticsTest {
    @Test fun switchAndSliderAreReadableAndAdjustableWithoutDragging() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            var checked by mutableStateOf(false)
            var scale by mutableFloatStateOf(1f)
            lateinit var owner: SemanticsOwner
            controller.get().setContent {
                owner = (LocalView.current as ViewRootForTest).semanticsOwner
                MaterialTheme {
                    val backdrop = rememberLayerBackdrop()
                    Column {
                        LiquidToggle({ checked }, { checked = it }, backdrop)
                        LiquidSlider({ scale }, { scale = it }, 0.85f..1.6f, 0.001f, backdrop, steps = 14)
                    }
                }
            }
            fun settle() {
                Snapshot.sendApplyNotifications()
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            }
            fun toggle() = owner.getAllSemanticsNodes(true).single {
                SemanticsProperties.ToggleableState in it.config
            }.config
            fun slider() = owner.getAllSemanticsNodes(true).single {
                SemanticsActions.SetProgress in it.config
            }.config
            settle()
            assertEquals(Role.Switch, toggle()[SemanticsProperties.Role])
            assertEquals(ToggleableState.Off, toggle()[SemanticsProperties.ToggleableState])
            assertTrue(toggle()[SemanticsActions.OnClick].action!!.invoke())
            val info = slider()[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(0.85f..1.6f, info.range)
            assertEquals(14, info.steps)
            assertTrue(slider()[SemanticsActions.SetProgress].action!!.invoke(1.39f))
            settle()
            assertEquals(ToggleableState.On, toggle()[SemanticsProperties.ToggleableState])
            assertEquals(1.4f, slider()[SemanticsProperties.ProgressBarRangeInfo].current, 0.0001f)
        } finally {
            controller.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64))
        }
    }
}
