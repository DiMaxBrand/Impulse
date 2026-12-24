package eu.siacs.conversations.ui

import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

internal fun android.view.View.canCoverAttachmentKeyboard(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == true

private fun android.view.View.windowToScreen(): Offset {
    val screen = IntArray(2).also(::getLocationOnScreen)
    val window = IntArray(2).also(::getLocationInWindow)
    return Offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
}

/** Hosts the whole dismiss layer above the IME without taking focus from the editor. */
@RequiresApi(Build.VERSION_CODES.R)
@Composable
internal fun KeyboardAttachmentWindow(
    onBack: () -> Unit,
    content: @Composable (Offset?) -> Unit,
) {
    val host = LocalView.current
    val parent = rememberCompositionContext()
    val latestContent by rememberUpdatedState(content)
    val latestBack by rememberUpdatedState(onBack)
    var useInlineFallback by remember(host) { mutableStateOf(false) }
    if (useInlineFallback) {
        content(null)
        return
    }
    DisposableEffect(host, parent) {
        val manager = host.context.getSystemService(WindowManager::class.java)
        val token = host.windowToken
        if (manager == null || token == null) {
            useInlineFallback = true
            return@DisposableEffect onDispose {}
        }
        val panel = ComposeView(host.context)
        panel.setParentCompositionContext(parent)
        panel.setViewTreeLifecycleOwner(host.findViewTreeLifecycleOwner())
        panel.setViewTreeSavedStateRegistryOwner(host.findViewTreeSavedStateRegistryOwner())
        val hostOffset = host.windowToScreen()
        panel.setContent { latestContent(hostOffset - panel.windowToScreen()) }
        val metrics = manager.currentWindowMetrics
        val bounds = metrics.bounds
        val bars = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        val params = WindowManager.LayoutParams(
            (bounds.width() - bars.left - bars.right).coerceAtLeast(1),
            (bounds.height() - bars.top - bars.bottom).coerceAtLeast(1),
            WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            // Focus stays on the chat editor. A non-focusable panel without ALT_FOCUSABLE_IM
            // is layered above the keyboard and remains touchable.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.token = token
            gravity = Gravity.TOP or Gravity.LEFT
            x = bars.left
            y = bars.top
            setFitInsetsTypes(0)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        }
        val added = try {
            manager.addView(panel, params)
            true
        } catch (_: WindowManager.BadTokenException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
        if (!added) useInlineFallback = true
        val unregisterBack =
            if (added && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerAttachmentBack(host) { latestBack() }
            } else null
        onDispose {
            unregisterBack?.invoke()
            panel.disposeComposition()
            if (added && panel.parent != null) manager.removeViewImmediate(panel)
        }
    }
}


@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun registerAttachmentBack(host: android.view.View, dismiss: () -> Unit): (() -> Unit)? {
    val dispatcher = host.findOnBackInvokedDispatcher() ?: return null
    val callback = OnBackInvokedCallback { dismiss() }
    dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
    return { dispatcher.unregisterOnBackInvokedCallback(callback) }
}
