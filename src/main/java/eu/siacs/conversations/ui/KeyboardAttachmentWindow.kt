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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import kotlin.math.roundToInt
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

internal fun LayoutCoordinates.attachmentBoundsOnScreen(): Rect {
    val topLeft = localToScreen(Offset.Zero)
    if (!topLeft.x.isFinite() || !topLeft.y.isFinite()) return Rect.Zero
    val bottomRight = localToScreen(Offset(size.width.toFloat(), size.height.toFloat()))
    return Rect(topLeft, bottomRight)
}

/** Hosts the whole dismiss layer above the IME without taking focus from the editor. */
@RequiresApi(Build.VERSION_CODES.R)
@Composable
internal fun KeyboardAttachmentWindow(
    onBack: () -> Unit,
    blurBehind: Boolean = false,
    blurProgress: () -> Float,
    content: @Composable (Boolean) -> Unit,
) {
    val host = LocalView.current
    val parent = rememberCompositionContext()
    val latestContent by rememberUpdatedState(content)
    val latestBack by rememberUpdatedState(onBack)
    val latestBlurProgress by rememberUpdatedState(blurProgress)
    var useInlineFallback by remember(host) { mutableStateOf(false) }
    if (useInlineFallback) {
        content(false)
        return
    }
    DisposableEffect(host, parent, blurBehind) {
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
            if (blurBehind && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            }
        }
        panel.setContent {
            latestContent(true)
            if (blurBehind && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AttachmentWindowBlur(manager, panel, params) { latestBlurProgress() }
            }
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


@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun AttachmentWindowBlur(
    manager: WindowManager,
    panel: ComposeView,
    params: WindowManager.LayoutParams,
    progress: () -> Float,
) {
    var enabled by remember(manager) { mutableStateOf(manager.isCrossWindowBlurEnabled) }
    DisposableEffect(manager, panel) {
        val listener = java.util.function.Consumer<Boolean> { enabled = it }
        manager.addCrossWindowBlurEnabledListener(panel.context.mainExecutor, listener)
        onDispose { manager.removeCrossWindowBlurEnabledListener(listener) }
    }
    LaunchedEffect(panel) {
        val maxRadius = 24f * panel.resources.displayMetrics.density
        snapshotFlow {
            if (enabled) (maxRadius * progress().coerceIn(0f, 1f)).roundToInt() else 0
        }.collect { radius ->
            if (panel.isAttachedToWindow) {
                params.setBlurBehindRadius(radius)
                manager.updateViewLayout(panel, params)
            }
        }
    }
}
