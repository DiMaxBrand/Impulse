package eu.siacs.conversations.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresApi
import kotlin.math.abs

/** Fallback for activities with a real previous window and no higher-priority Back handler. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal fun installDefaultActivityBack(activity: BaseActivity) {
    val fragments = activity.supportFragmentManager
    val callback = object : OnBackPressedCallback(false) {
        private var motion: ActivityBackMotion? = null

        override fun handleOnBackStarted(backEvent: BackEventCompat) {
            motion?.restore()
            if (!AppearanceState.noMotion) {
                motion = ActivityBackMotion.create(activity, backEvent)
            }
        }

        override fun handleOnBackProgressed(backEvent: BackEventCompat) {
            motion?.update(backEvent.progress, backEvent.touchY)
        }

        override fun handleOnBackCancelled() {
            motion?.cancel()
        }

        override fun handleOnBackPressed() {
            if (AppearanceState.noMotion) {
                isEnabled = false
                activity.onBackPressedDispatcher.onBackPressed()
                return
            }
            val animation = motion?.takeUnless { it.restored } ?: ActivityBackMotion.create(activity, null)?.also { motion = it }
            if (animation == null) {
                isEnabled = false
                activity.onBackPressedDispatcher.onBackPressed()
            } else {
                animation.finish()
            }
        }
    }
    fun updateEnabled() {
        callback.isEnabled = !activity.isTaskRoot && fragments.backStackEntryCount == 0
    }
    updateEnabled()
    fragments.addOnBackStackChangedListener { updateEnabled() }
    activity.onBackPressedDispatcher.addCallback(activity, callback)
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private class ActivityBackMotion(
    private val activity: Activity,
    private val page: View,
    event: BackEventCompat?,
) {
    private val window = activity.window
    private val oldBackground = window.decorView.background
    private val originalPageBackground = page.background
    private val originalOutline = page.outlineProvider
    private val originalClip = page.clipToOutline
    private val originalScaleX = page.scaleX
    private val originalScaleY = page.scaleY
    private val originalX = page.translationX
    private val originalY = page.translationY
    private val originalAlpha = page.alpha
    private val originalPivotX = page.pivotX
    private val originalPivotY = page.pivotY
    private val style = AppearanceState.predictiveBackStyle
    private val direction = if (event?.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
    private val originY = event?.touchY ?: 0f
    private var touchY = originY
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var finishing = false
    var restored = false
        private set

    init {
        if (originalPageBackground == null) {
            val background = oldBackground?.constantState?.newDrawable(page.resources)?.mutate()
            if (background != null) page.background = background
        }
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        activity.setTranslucent(true)
        val density = page.resources.displayMetrics.density
        if (style == PredictiveBackStyle.SQUIRCLE) {
            page.pivotX = if (direction > 0f) 0f else page.width.toFloat()
            page.pivotY = page.height / 2f
        }
        page.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) return
                if (style == PredictiveBackStyle.SQUIRCLE) {
                    outline.setPath(squircleBackPath(view.width.toFloat(), view.height.toFloat(), density))
                } else {
                    outline.setRoundRect(0, 0, view.width, view.height, 28f * density)
                }
            }
        }
        page.clipToOutline = true
    }

    fun update(rawProgress: Float, pointerY: Float) {
        if (restored || finishing) return
        progress = rawProgress.coerceIn(0f, 1f)
        touchY = pointerY
        if (style == PredictiveBackStyle.SQUIRCLE) {
            applySquircle(progress)
            return
        }
        val eased = progress * (2f - progress)
        val scale = 1f - 0.10f * eased
        val verticalLimit = page.height * 0.05f * eased
        page.scaleX = originalScaleX * scale
        page.scaleY = originalScaleY * scale
        page.translationX = originalX + direction * page.width * 0.04f * eased
        page.translationY = originalY + ((touchY - originY) * 0.12f).coerceIn(-verticalLimit, verticalLimit)
    }

    private fun applySquircle(amount: Float) {
        val scale = 1f - 0.20f * amount
        page.scaleX = originalScaleX * scale
        page.scaleY = originalScaleY * scale
        page.translationX = originalX + direction * page.width * amount
    }

    fun cancel() {
        if (restored || finishing) return
        animate(progress, 0f, 160L, { update(it, touchY) }, ::restore)
    }

    fun finish() {
        if (restored || finishing) return
        finishing = true
        if (style == PredictiveBackStyle.SQUIRCLE) {
            animate(progress, 1f, (300L * (1f - progress)).toLong().coerceAtLeast(90L),
                ::applySquircle, ::close)
            return
        }
        val startX = page.translationX
        val startY = page.translationY
        val startScaleX = page.scaleX
        val startScaleY = page.scaleY
        animate(0f, 1f, (180L + 120L * abs(1f - progress)).toLong(), { amount ->
            page.scaleX = startScaleX + (originalScaleX * 0.90f - startScaleX) * amount
            page.scaleY = startScaleY + (originalScaleY * 0.90f - startScaleY) * amount
            page.translationX = startX + (originalX + direction * page.width * 0.20f - startX) * amount
            page.translationY = startY + (originalY - startY) * amount
            page.alpha = originalAlpha * (1f - amount)
        }, ::close)
    }

    private fun close() {
        activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        activity.finish()
    }

    fun restore() {
        if (restored) return
        restored = true
        animator?.removeAllListeners()
        animator?.cancel()
        if (style == PredictiveBackStyle.SQUIRCLE) {
            page.pivotX = originalPivotX
            page.pivotY = originalPivotY
        }
        page.background = originalPageBackground
        page.outlineProvider = originalOutline
        page.clipToOutline = originalClip
        page.scaleX = originalScaleX
        page.scaleY = originalScaleY
        page.translationX = originalX
        page.translationY = originalY
        page.alpha = originalAlpha
        window.setBackgroundDrawable(oldBackground)
        activity.setTranslucent(false)
    }

    private fun animate(from: Float, to: Float, duration: Long, update: (Float) -> Unit, end: () -> Unit) {
        animator?.removeAllListeners()
        animator?.cancel()
        animator = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            addUpdateListener { update(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) { end() }
            })
            start()
        }
    }

    companion object {
        fun create(activity: Activity, event: BackEventCompat?): ActivityBackMotion? {
            val content = activity.findViewById<View>(android.R.id.content) ?: return null
            val page = (content.parent as? View)?.takeUnless { it === activity.window.decorView } ?: content
            if (!page.isLaidOut || page.width == 0 || page.height == 0) return null
            return ActivityBackMotion(activity, page, event)
        }
    }
}
