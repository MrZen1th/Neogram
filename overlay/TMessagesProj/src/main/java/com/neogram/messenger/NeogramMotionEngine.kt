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
 * Neogram v8 Flagship 120Hz Spring, 3D Depth-Zoom, Message Glide & GPU Motion Blur Engine!
 *  - Noticeably richer, genuinely fluid flagship animations (NOT boring default linear Telegram slides!)
 *  - Auto-scales down to crisp zero-overhead transitions in "Легкий" or "Енергозбереження" mode!
 */
object NeogramMotionEngine {

    private val fluidInterpolator = PathInterpolator(0.16f, 1.0f, 0.28f, 1.0f)
    private val springOvershootInterpolator = PathInterpolator(0.20f, 1.08f, 0.30f, 1.0f)
    private val pressedMap = WeakHashMap<RecyclerView, WeakReference<View>>()

    @JvmStatic
    fun getTransitionStiffness(): Float {
        if (NeogramPerformanceEngine.isEcoActive()) return 560f
        return when (NeogramConfig.animPreset) {
            0 -> 285f // Ultra Fluid 120Hz (unmistakably silky flagship spring)
            1 -> 235f // iOS Velvet Spring
            2 -> 460f // Hyper Snappy
            3 -> 185f // Velvet Cinema
            else -> 285f
        }
    }

    @JvmStatic
    fun getTransitionDamping(): Float {
        if (NeogramPerformanceEngine.isEcoActive()) return 0.96f
        return when (NeogramConfig.animPreset) {
            0 -> 0.82f
            1 -> 0.76f
            2 -> 0.90f
            3 -> 0.74f
            else -> 0.82f
        }
    }

    @JvmStatic
    fun scaleDuration(baseMs: Float): Float {
        if (NeogramPerformanceEngine.isEcoActive()) return (baseMs * 0.72f).coerceIn(90f, 320f)
        return (baseMs * NeogramConfig.animSpeedScale * 1.12f).coerceIn(150f, 750f)
    }

    /**
     * Flagship 120Hz 3D Depth-Zoom + GPU Motion Blur on the background screen during chat enter/exit!
     * Also adds subtle tactile spring zoom on the entering screen when Ideal 120Hz is active.
     */
    @JvmStatic
    fun applyDepthScale(backView: View?, progress: Float) {
        if (backView == null) return
        if (NeogramPerformanceEngine.isEcoActive()) {
            resetDepthScale(backView)
            return
        }
        val p = progress.coerceIn(0f, 1f)
        if (NeogramConfig.depthParallaxAnim) {
            // Noticeable, super-fluid flagship 3D depth zoom (0.925 -> 1.0)
            val scale = 0.925f + 0.075f * p
            backView.scaleX = scale
            backView.scaleY = scale
            backView.alpha = 0.76f + 0.24f * p
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && NeogramPerformanceEngine.shouldUseTransitionBlur()) {
            try {
                val blurDp = (1f - p) * 10.0f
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

    /**
     * Subtle silky scale-in reveal on the entering chat screen (0.975 -> 1.0) for true flagship feel!
     */
    @JvmStatic
    fun applyEnteringGlide(enteringView: View?, progress: Float) {
        if (enteringView == null) return
        if (NeogramPerformanceEngine.isEcoActive() || !NeogramConfig.depthParallaxAnim) {
            resetDepthScale(enteringView)
            return
        }
        val p = progress.coerceIn(0f, 1f)
        val scale = 0.978f + 0.022f * p
        enteringView.scaleX = scale
        enteringView.scaleY = scale
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                enteringView.setRenderEffect(null)
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun resetDepthScale(view: View?) {
        if (view == null) return
        if (view.scaleX != 1f) view.scaleX = 1f
        if (view.scaleY != 1f) view.scaleY = 1f
        if (view.alpha != 1f) view.alpha = 1f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                view.setRenderEffect(null)
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Silky 120Hz spring bubble entrance for newly appearing/sent messages inside a chat!
     */
    @JvmStatic
    fun animateMessageAppear(view: View?) {
        if (view == null || NeogramPerformanceEngine.isEcoActive() || !NeogramConfig.cascadeListAnim) return
        try {
            view.animate().cancel()
            view.alpha = 0f
            view.translationY = dpf2(20f)
            view.scaleX = 0.93f
            view.scaleY = 0.93f
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration((290L * NeogramConfig.animSpeedScale).toLong().coerceIn(180L, 420L))
                .setInterpolator(springOvershootInterpolator)
                .start()
        } catch (_: Throwable) {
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
                        animateSpringScale(child, 0.968f, stiffness = 520f, damping = 0.80f)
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
        animateSpringScale(prev, 1.0f, stiffness = 300f, damping = 0.62f)
    }

    @JvmStatic
    fun animateSpringScale(view: View, target: Float, stiffness: Float = 340f, damping: Float = 0.68f) {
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
                val count = rv.childCount.coerceAtMost(14)
                val shiftPx = dpf2(24f)
                val baseDur = (360L * NeogramConfig.animSpeedScale).toLong().coerceIn(220L, 520L)
                for (i in 0 until count) {
                    val child = rv.getChildAt(i) ?: continue
                    child.animate().cancel()
                    child.alpha = 0f
                    child.translationY = shiftPx
                    child.scaleX = 0.955f
                    child.scaleY = 0.955f
                    child.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setStartDelay((i * 22L).coerceAtMost(240L))
                        .setDuration(baseDur)
                        .setInterpolator(springOvershootInterpolator)
                        .start()
                }
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun animateDialogPopIn(decorView: View?) {
        if (decorView == null || !NeogramConfig.dialogSpringAnim || NeogramPerformanceEngine.isEcoActive()) return
        try {
            decorView.alpha = 0f
            decorView.scaleX = 0.86f
            decorView.scaleY = 0.86f
            decorView.animate()
                .alpha(1f)
                .setDuration((210L * NeogramConfig.animSpeedScale).toLong().coerceIn(130L, 300L))
                .setInterpolator(fluidInterpolator)
                .start()
            animateSpringScale(decorView, 1.0f, stiffness = 330f, damping = 0.70f)
        } catch (_: Throwable) {
        }
    }
}
