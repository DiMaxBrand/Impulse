package eu.siacs.conversations.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath

/** The Squircle variant for root settings pages that leave an Activity. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal class ActivitySquircleBack(
    private val activity: AppCompatActivity,
    private val content: () -> View,
) : OnBackPressedCallback(false) {
    private var animator: ValueAnimator? = null
    private var progress = 0f
    private var edge = 1f
    private var snapshot: Snapshot? = null

    private class Snapshot(val view: View, val activity: Activity) {
        private val background = activity.window.decorView.background
        private val outline = view.outlineProvider
        private val clip = view.clipToOutline
        private val pivotX = view.pivotX
        private val pivotY = view.pivotY
        private val alpha = view.alpha
        private val scaleX = view.scaleX
        private val scaleY = view.scaleY
        private val translationX = view.translationX

        fun restore() {
            view.outlineProvider = outline
            view.clipToOutline = clip
            view.pivotX = pivotX
            view.pivotY = pivotY
            view.alpha = alpha
            view.scaleX = scaleX
            view.scaleY = scaleY
            view.translationX = translationX
            activity.window.setBackgroundDrawable(background)
            activity.setTranslucent(false)
        }
    }

    init {
        activity.onBackPressedDispatcher.addCallback(activity, this)
    }

    fun updateEnabled(isExit: Boolean) {
        isEnabled = isExit && !AppearanceState.noMotion &&
            AppearanceState.predictiveBackStyle == PredictiveBackStyle.SQUIRCLE
    }

    private fun begin(direction: Float) {
        if (snapshot != null) return
        val view = content()
        snapshot = Snapshot(view, activity)
        edge = direction
        activity.window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        activity.setTranslucent(true)
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) return
                val w = view.width.toFloat()
                val h = view.height.toFloat()
                val radius = (40f * view.resources.displayMetrics.density * progress)
                    .coerceAtMost(minOf(w, h) / 2f)
                if (radius <= 0f) outline.setRect(0, 0, view.width, view.height)
                else outline.setPath(RoundedPolygon.rectangle(
                    width = w, height = h, centerX = w / 2f, centerY = h / 2f,
                    rounding = CornerRounding(radius, smoothing = 1f),
                ).toPath())
            }
        }
        view.clipToOutline = true
    }

    private fun apply(value: Float) {
        progress = value.coerceIn(0f, 1f)
        val view = snapshot?.view ?: return
        view.pivotX = if (edge > 0) 0f else view.width.toFloat()
        view.pivotY = view.height * 0.5f
        view.scaleX = 1f - 0.2f * progress
        view.scaleY = view.scaleX
        view.translationX = edge * view.width * progress
        view.invalidateOutline()
    }

    override fun handleOnBackStarted(backEvent: BackEventCompat) {
        if (animator != null) return
        begin(if (backEvent.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f)
    }

    override fun handleOnBackProgressed(backEvent: BackEventCompat) {
        if (animator == null) apply(smoothBackProgress(progress, backEvent.progress))
    }

    override fun handleOnBackCancelled() {
        if (snapshot == null || animator != null) return
        settle(0f) {
            snapshot?.restore()
            snapshot = null
        }
    }

    override fun handleOnBackPressed() {
        if (animator != null) return
        begin(1f)
        settle(1f) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            activity.finish()
        }
    }

    private fun settle(destination: Float, complete: () -> Unit) {
        animator = ValueAnimator.ofFloat(progress, destination).apply {
            duration = if (destination == 0f) 180L else (300L * (1f - progress)).toLong().coerceAtLeast(90L)
            addUpdateListener { apply(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    animator = null
                    if (!activity.isDestroyed && !activity.isFinishing) complete()
                }
            })
            start()
        }
    }
}
