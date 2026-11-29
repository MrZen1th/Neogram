package com.neogram.messenger

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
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
 * Neogram v5 Hyper-Fluid 120Hz Spring & Cinematic Motion Blur Engine!
 * - GPU RenderEffect optical motion blur on chat open/close transitions (auto-disabled on weak devices!)
 * - Silky 120Hz Spring transitions, tactile liquid press-squish, staggered cascade & spring dialogs
 */
object NeogramMotionEngine {

    private val fluidInterpolator = PathInterpolator(0.16f, 1.0f, 0.30f, 1.0f)
    private val pressedMap = WeakHashMap<RecyclerView, WeakReference<View>>()

    @JvmStatic
    fun getTransitionStiffness(): Float = when (NeogramConfig.animPreset) {
        0 -> 340f // Ultra Fluid 120Hz
        1 -> 265f // iOS Velvet Spring
        2 -> 520f // Hyper Snappy
        3 -> 215f // Velvet Cinema
        else -> 340f
    }

    @JvmStatic
    fun getTransitionDamping(): Float = when (NeogramConfig.animPreset) {
        0 -> 0.87f
        1 -> 0.82f
        2 -> 0.94f
        3 -> 0.80f
        else -> 0.87f
    }

    @JvmStatic
    fun scaleDuration(baseMs: Float): Float {
        return (baseMs * NeogramConfig.animSpeedScale).coerceIn(120f, 750f)
    }

    /**
     * Apply silky 120Hz 3D depth scale + optional GPU cinematic motion blur on background screen
     * while entering or swiping out of a chat!
     */
    @JvmStatic
    fun applyDepthScale(backView: View?, progress: Float) {
        if (backView == null) return
        val p = progress.coerceIn(0f, 1f)
        if (NeogramConfig.depthParallaxAnim) {
            val scale = 0.955f + 0.045f * p
            backView.scaleX = scale
            backView.scaleY = scale
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && NeogramPerformanceEngine.shouldUseTransitionBlur()) {
            try {
                // Smooth bell-like depth blur: max ~7.5dp when chat covers screen, 0dp when fully visible!
                val blurDp = (1f - p) * 7.5f
                if (blurDp > 0.35f) {
                    val px = dpf2(blurDp)
                    backView.setRenderEffect(RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP))
                } else {
                    backView.setRenderEffect(null)
                }
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun resetDepthScale(view: View?) {
        if (view == null) return
        if (view.scaleX != 1f) view.scaleX = 1f
        if (view.scaleY != 1f) view.scaleY = 1f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                view.setRenderEffect(null)
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun onRecyclerTouch(rv: RecyclerView?, ev: MotionEvent?) {
        if (rv == null || ev == null || !NeogramConfig.glassTouchBounce || NeogramPerformanceEngine.isEcoActive()) return
        try {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val child = rv.findChildViewUnder(ev.x, ev.y)
                    if (child != null && child.isClickable && child.height in 40..(rv.height * 3 / 4)) {
                        releasePressed(rv)
                        pressedMap[rv] = WeakReference(child)
                        animateSpringScale(child, 0.972f, stiffness = 560f, damping = 0.82f)
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    val cur = pressedMap[rv]?.get()
                    if (cur != null) {
                        val under = rv.findChildViewUnder(ev.x, ev.y)
                        if (under !== cur) releasePressed(rv)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> releasePressed(rv)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releasePressed(rv: RecyclerView) {
        val prev = pressedMap.remove(rv)?.get() ?: return
        animateSpringScale(prev, 1.0f, stiffness = 320f, damping = 0.66f)
    }

    @JvmStatic
    fun animateSpringScale(view: View, target: Float, stiffness: Float = 360f, damping: Float = 0.70f) {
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

    @JvmStatic
    fun runCascadeEntrance(rv: RecyclerView?) {
        if (rv == null || !NeogramConfig.cascadeListAnim || NeogramPerformanceEngine.isEcoActive()) return
        rv.post {
            try {
                val count = rv.childCount.coerceAtMost(12)
                val shiftPx = dpf2(18f)
                val baseDur = (340L * NeogramConfig.animSpeedScale).toLong().coerceIn(200L, 520L)
                for (i in 0 until count) {
                    val child = rv.getChildAt(i) ?: continue
                    child.animate().cancel()
                    child.alpha = 0f
                    child.translationY = shiftPx
                    child.scaleX = 0.975f
                    child.scaleY = 0.975f
                    child.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setStartDelay((i * 18L).coerceAtMost(200L))
                        .setDuration(baseDur)
                        .setInterpolator(fluidInterpolator)
                        .start()
                }
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun animateDialogPopIn(decorView: View?) {
        if (decorView == null || !NeogramConfig.dialogSpringAnim) return
        try {
            decorView.alpha = 0f
            decorView.scaleX = 0.90f
            decorView.scaleY = 0.90f
            decorView.animate()
                .alpha(1f)
                .setDuration((200L * NeogramConfig.animSpeedScale).toLong().coerceIn(120L, 300L))
                .setInterpolator(fluidInterpolator)
                .start()
            animateSpringScale(decorView, 1.0f, stiffness = 360f, damping = 0.74f)
        } catch (_: Throwable) {
        }
    }
}
