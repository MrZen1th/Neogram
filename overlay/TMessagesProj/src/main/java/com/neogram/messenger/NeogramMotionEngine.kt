package com.neogram.messenger

import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.RecyclerView
import org.telegram.messenger.AndroidUtilities.dpf2
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * Neogram 120Hz Hyper-Fluid Spring Motion Engine.
 * Drives silky OnePlus 12 120Hz spring fragment transitions, tactile liquid press-squish
 * on every chat/settings pill, staggered cascade entrances, and spring dialog pop-ins.
 */
object NeogramMotionEngine {

    private val fluidInterpolator = PathInterpolator(0.16f, 1.0f, 0.30f, 1.0f)

    // Track currently pressed child view per RecyclerView without leaking views
    private val pressedMap = WeakHashMap<RecyclerView, WeakReference<View>>()

    /**
     * Tuned Spring stiffness for ActionBarLayout screen push/pop transitions.
     * Stock exteraGram uses 900f (too abrupt); 310-420f feels like 120Hz liquid silk.
     */
    @JvmStatic
    fun getTransitionStiffness(): Float = when (NeogramConfig.animPreset) {
        0 -> 340f // Ultra Fluid 120Hz (OnePlus 12 Sweet Spot)
        1 -> 265f // iOS Velvet Spring (Extra silky glide)
        2 -> 520f // Hyper Snappy
        3 -> 210f // Velvet Cinema
        else -> 340f
    }

    /**
     * Tuned Spring damping ratio for ActionBarLayout transitions.
     */
    @JvmStatic
    fun getTransitionDamping(): Float = when (NeogramConfig.animPreset) {
        0 -> 0.87f // Ultra Fluid: smooth soft landing
        1 -> 0.82f // iOS Velvet: subtle organic cushion
        2 -> 0.94f // Hyper Snappy: crisp no-overshoot
        3 -> 0.80f // Velvet Cinema
        else -> 0.87f
    }

    /**
     * Duration multiplier for WindowTransitionAnimationHelper & dialogs.
     */
    @JvmStatic
    fun scaleDuration(baseMs: Float): Float {
        return (baseMs * NeogramConfig.animSpeedScale).coerceIn(120f, 750f)
    }

    /**
     * Apply subtle 120Hz 3D depth parallax scale on background screen during slide transitions.
     */
    @JvmStatic
    fun applyDepthScale(backView: View?, progress: Float) {
        if (backView == null || !NeogramConfig.depthParallaxAnim) return
        val p = progress.coerceIn(0f, 1f)
        val scale = 0.955f + 0.045f * p
        backView.scaleX = scale
        backView.scaleY = scale
    }

    @JvmStatic
    fun resetDepthScale(view: View?) {
        if (view == null) return
        if (view.scaleX != 1f) view.scaleX = 1f
        if (view.scaleY != 1f) view.scaleY = 1f
    }

    /**
     * Tactile 120Hz Liquid Spring press-squish & elastic rebound on ANY RecyclerListView item.
     */
    @JvmStatic
    fun onRecyclerTouch(rv: RecyclerView?, ev: MotionEvent?) {
        if (rv == null || ev == null || !NeogramConfig.glassTouchBounce) return
        try {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val child = rv.findChildViewUnder(ev.x, ev.y)
                    if (child != null && child.isClickable && child.height in 40..(rv.height * 3 / 4)) {
                        releasePressed(rv)
                        pressedMap[rv] = WeakReference(child)
                        animateSpringScale(child, 0.968f, stiffness = 560f, damping = 0.80f)
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    val cur = pressedMap[rv]?.get()
                    if (cur != null) {
                        val under = rv.findChildViewUnder(ev.x, ev.y)
                        if (under !== cur) {
                            releasePressed(rv)
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    releasePressed(rv)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun releasePressed(rv: RecyclerView) {
        val prev = pressedMap.remove(rv)?.get() ?: return
        animateSpringScale(prev, 1.0f, stiffness = 310f, damping = 0.62f)
    }

    @JvmStatic
    fun animateSpringScale(view: View, target: Float, stiffness: Float = 360f, damping: Float = 0.68f) {
        try {
            val sx = SpringAnimation(view, DynamicAnimation.SCALE_X, target).apply {
                spring = SpringForce(target).setStiffness(stiffness).setDampingRatio(damping)
            }
            val sy = SpringAnimation(view, DynamicAnimation.SCALE_Y, target).apply {
                spring = SpringForce(target).setStiffness(stiffness).setDampingRatio(damping)
            }
            sx.start()
            sy.start()
        } catch (_: Throwable) {
            view.scaleX = target
            view.scaleY = target
        }
    }

    /**
     * Silky 120Hz staggered upward cascade entrance for Settings & Neogram Studio lists.
     */
    @JvmStatic
    fun runCascadeEntrance(rv: RecyclerView?) {
        if (rv == null || !NeogramConfig.cascadeListAnim) return
        rv.post {
            try {
                val count = rv.childCount.coerceAtMost(14)
                val shiftPx = dpf2(22f)
                val baseDur = (380L * NeogramConfig.animSpeedScale).toLong().coerceIn(220L, 560L)
                for (i in 0 until count) {
                    val child = rv.getChildAt(i) ?: continue
                    child.animate().cancel()
                    child.alpha = 0f
                    child.translationY = shiftPx
                    child.scaleX = 0.965f
                    child.scaleY = 0.965f
                    child.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setStartDelay((i * 22L).coerceAtMost(240L))
                        .setDuration(baseDur)
                        .setInterpolator(fluidInterpolator)
                        .start()
                }
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Silky 120Hz Spring pop-in animation for AlertDialogs & Crystal Popups.
     */
    @JvmStatic
    fun animateDialogPopIn(decorView: View?) {
        if (decorView == null || !NeogramConfig.dialogSpringAnim) return
        try {
            decorView.alpha = 0f
            decorView.scaleX = 0.89f
            decorView.scaleY = 0.89f
            decorView.animate()
                .alpha(1f)
                .setDuration((210L * NeogramConfig.animSpeedScale).toLong().coerceIn(130L, 320L))
                .setInterpolator(fluidInterpolator)
                .start()
            animateSpringScale(decorView, 1.0f, stiffness = 360f, damping = 0.72f)
        } catch (_: Throwable) {
        }
    }
}
