package com.neogram.messenger

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.text.style.ReplacementSpan
import android.view.Gravity
import android.widget.EditText
import androidx.core.graphics.ColorUtils
import org.telegram.messenger.AndroidUtilities.dpf2
import java.util.Random
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * NATIVE 120HZ ZERO-FLICKER LIQUID GLASS TEXT, DELETION & MERCURY CURSOR ENGINE (v6).
 *  - ZERO Spannable/ForegroundColorSpan mutations during onDraw -> 0.0% text flicker!
 *  - Newly typed letters receive a soft 120Hz cyan-pearl liquid arrival bloom + micro-crystal sparks!
 *  - Deleted characters burst into smooth 120Hz Ghost-Glyphs + crystal diamond shards!
 *  - Spring Mercury Cursor reads Telegram's exact ground-truth Drawable bounds (pixel-perfect on multiline!).
 */
object NeogramLiquidTextEngine {

    private const val PULSE_DURATION_NS = 230_000_000L

    private class TypedPulse(
        val index: Int,
        val ch: String,
        val startNs: Long
    )

    private class GhostGlyph(
        val ch: String,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var rot: Float,
        val vrot: Float,
        var life: Float = 1f
    )

    private class CrystalSpark(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val size: Float,
        var rot: Float,
        val vrot: Float,
        val decay: Float,
        val color: Int,
        val diamond: Boolean,
        var life: Float = 1f
    )

    private class ViewState {
        var prevText: String = ""
        var prevLineStart: Int = 0
        var lastFrameNs: Long = 0L
        var cursorX: Float = -1f
        var cursorY: Float = -1f
        var cursorVx: Float = 0f
        var cursorVy: Float = 0f
        val pulses = ArrayList<TypedPulse>()
        val ghostGlyphs = ArrayList<GhostGlyph>()
        val sparks = ArrayList<CrystalSpark>()
    }

    private val states = WeakHashMap<EditText, ViewState>()
    private val rng = Random()

    private val charPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cursorCorePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cursorGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cursorRect = RectF()
    private val diamondPath = Path()

    private fun getState(view: EditText): ViewState {
        return states[view] ?: ViewState().also { states[view] = it }
    }

    private fun contentOriginX(view: EditText): Float = view.compoundPaddingLeft.toFloat()

    private fun contentOriginY(view: EditText): Float {
        val topPad = view.extendedPaddingTop
        val gravity = view.gravity and Gravity.VERTICAL_GRAVITY_MASK
        if (gravity != Gravity.TOP) {
            val layout = view.layout
            if (layout != null) {
                val availH = view.height - view.extendedPaddingTop - view.extendedPaddingBottom
                val textH = layout.height
                if (availH > textH) {
                    val vOff = if (gravity == Gravity.BOTTOM) availH - textH else (availH - textH) / 2
                    return (topPad + vOff).toFloat()
                }
            }
        }
        return topPad.toFloat()
    }

    @JvmStatic
    fun beforeDraw(view: EditText?) {
        if (view == null || !NeogramConfig.liquidTextAnim || NeogramPerformanceEngine.isEcoActive()) return
        try {
            val editable = view.text ?: return
            val curText = editable.toString()
            val st = getState(view)
            val layout = view.layout
            val lineStart = if (layout != null && layout.lineCount > 0) {
                layout.getLineStart(layout.lineCount - 1)
            } else 0

            if (curText == st.prevText) return

            val prev = st.prevText
            var common = 0
            val lim = min(curText.length, prev.length)
            while (common < lim && curText[common] == prev[common]) {
                common++
            }

            val now = System.nanoTime()

            // Deletion -> full Ghost-Glyph + Crystal Shards (zero flicker because text is already removed!)
            if (common < prev.length) {
                if (common == curText.length) {
                    val deleted = prev.substring(common)
                    spawnDeletionEffect(view, st, common, deleted)
                }
                st.pulses.removeAll { it.index >= common }
            }

            // Typing -> pure non-mutating optical arrival pulse + subtle micro-spark (ZERO span flicker!)
            if (common < curText.length) {
                var i = common
                val maxAdd = min(curText.length, common + 8)
                while (i < maxAdd) {
                    val cp = Character.codePointAt(curText, i)
                    val clen = Character.charCount(cp)
                    val end = min(curText.length, i + clen)
                    val hasReplacement = try {
                        editable.getSpans(i, end, ReplacementSpan::class.java).isNotEmpty()
                    } catch (_: Throwable) {
                        false
                    }
                    if (!hasReplacement && i >= lineStart) {
                        val glyph = curText.substring(i, end)
                        if (glyph.trim().isNotEmpty()) {
                            st.pulses.add(
                                TypedPulse(
                                    index = i,
                                    ch = glyph,
                                    startNs = now
                                )
                            )
                            spawnTypingMicroSpark(view, st, i, glyph)
                        }
                    }
                    i += clen
                }
            }

            st.prevText = curText
            st.prevLineStart = lineStart
            if (st.pulses.isNotEmpty() || st.ghostGlyphs.isNotEmpty() || st.sparks.isNotEmpty()) {
                st.lastFrameNs = 0L
                view.postInvalidateOnAnimation()
            }
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun afterDraw(view: EditText?, canvas: Canvas?) {
        if (view == null || canvas == null || !NeogramConfig.liquidTextAnim || NeogramPerformanceEngine.isEcoActive()) return
        val st = states[view] ?: return
        try {
            val now = System.nanoTime()
            val dt = if (st.lastFrameNs == 0L) 0.0083f else ((now - st.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
            st.lastFrameNs = now

            var needMore = false
            if (st.pulses.isNotEmpty()) {
                drawTypedPulses(view, canvas, st, now)
                needMore = needMore || st.pulses.isNotEmpty()
            }
            if (st.ghostGlyphs.isNotEmpty()) {
                drawGhostGlyphs(view, canvas, st, dt)
                needMore = needMore || st.ghostGlyphs.isNotEmpty()
            }
            if (st.sparks.isNotEmpty()) {
                drawSparks(canvas, st, dt)
                needMore = needMore || st.sparks.isNotEmpty()
            }
            if (needMore) {
                view.postInvalidateOnAnimation()
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * PIXEL-EXACT 120Hz Spring Liquid Mercury Cursor!
     * Uses Telegram's exact pre-computed `drawable.bounds` as ground-truth target.
     */
    @JvmStatic
    fun drawLiquidCursor(view: EditText?, canvas: Canvas?, stockDrawable: Drawable?): Boolean {
        if (view == null || canvas == null || stockDrawable == null || !NeogramConfig.liquidTextAnim || NeogramPerformanceEngine.isEcoActive()) return false
        try {
            val b = stockDrawable.bounds
            if (b.height() <= 2) return false

            val st = getState(view)
            val now = System.nanoTime()
            val dt = if (st.lastFrameNs == 0L) 0.0083f else ((now - st.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)

            val tx = b.exactCenterX()
            val ty = b.exactCenterY()
            val baseH = b.height().toFloat().coerceIn(dpf2(14f), dpf2(36f))

            if (st.cursorX < 0f || abs(st.cursorY - ty) > dpf2(120f)) {
                st.cursorX = tx
                st.cursorY = ty
                st.cursorVx = 0f
                st.cursorVy = 0f
            } else {
                val stiffness = 560f
                val c = (2.0 * 0.82 * sqrt(stiffness.toDouble())).toFloat()
                val h = dt * 0.5f
                for (step in 0 until 2) {
                    val fx = -stiffness * (st.cursorX - tx) - c * st.cursorVx
                    st.cursorVx += fx * h
                    st.cursorX += st.cursorVx * h

                    val fy = -stiffness * (st.cursorY - ty) - c * st.cursorVy
                    st.cursorVy += fy * h
                    st.cursorY += st.cursorVy * h
                }
            }

            val speedX = abs(st.cursorVx)
            val moving = speedX > 14f || abs(st.cursorVy) > 14f

            val baseW = dpf2(2.2f)
            val stretch = min(dpf2(8.0f), speedX * 0.0075f)
            val curW = baseW + stretch
            val curH = max(baseH * 0.76f, baseH - stretch * 0.28f)

            val pulse = if (moving) 1f else (0.35f + 0.65f * ((sin(now / 155_000_000.0) + 1.0) * 0.5).toFloat())
            val alpha = (255f * pulse).toInt().coerceIn(0, 255)

            cursorRect.set(
                st.cursorX - curW * 0.5f,
                st.cursorY - curH * 0.5f,
                st.cursorX + curW * 0.5f,
                st.cursorY + curH * 0.5f
            )
            val rad = curW * 0.5f

            val accent = NeogramGlassEngine.getPresetPrimaryAccent()
            val glowAccent = if (NeogramConfig.glassPreset <= 1) 0xFF7DD3FC.toInt() else accent

            if (!NeogramPerformanceEngine.isEcoActive()) {
                cursorGlowPaint.maskFilter = BlurMaskFilter(dpf2(3.4f), BlurMaskFilter.Blur.NORMAL)
                cursorGlowPaint.color = ColorUtils.setAlphaComponent(glowAccent, (alpha * 0.50f).toInt())
                canvas.drawRoundRect(cursorRect, rad, rad, cursorGlowPaint)
            }

            cursorCorePaint.shader = LinearGradient(
                cursorRect.left, cursorRect.top,
                cursorRect.left, cursorRect.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(Color.WHITE, alpha),
                    ColorUtils.setAlphaComponent(glowAccent, alpha)
                ),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(cursorRect, rad, rad, cursorCorePaint)

            if (view.isFocused) {
                if (moving) {
                    view.postInvalidateOnAnimation()
                } else {
                    view.postInvalidateDelayed(50)
                }
            }
            return true
        } catch (_: Throwable) {
            return false
        }
    }

    private fun drawTypedPulses(view: EditText, canvas: Canvas, st: ViewState, now: Long) {
        val layout = view.layout ?: return
        val ed = view.text ?: return
        if (NeogramPerformanceEngine.isEcoActive()) {
            st.pulses.clear()
            return
        }
        val baseP = view.paint
        val ts = baseP.textSize
        val ox = contentOriginX(view)
        val oy = contentOriginY(view)
        val accent = if (NeogramConfig.glassPreset <= 1) 0xFFBAE6FD.toInt() else NeogramGlassEngine.getPresetPrimaryAccent()

        val it = st.pulses.iterator()
        while (it.hasNext()) {
            val tp = it.next()
            val elapsed = now - tp.startNs
            if (elapsed < 0L) continue
            val t = min(1f, elapsed.toFloat() / PULSE_DURATION_NS)
            if (t >= 1f || tp.index < 0 || tp.index >= ed.length) {
                it.remove()
                continue
            }
            try {
                val line = layout.getLineForOffset(tp.index)
                val x = ox + layout.getPrimaryHorizontal(tp.index)
                val y = oy + layout.getLineBaseline(line)
                val gw = baseP.measureText(tp.ch)
                val fade = (1f - t).toDouble().pow(2.2).toFloat()
                if (fade > 0.02f) {
                    glowPaint.color = ColorUtils.setAlphaComponent(accent, (fade * 88f).toInt().coerceIn(0, 110))
                    glowPaint.maskFilter = BlurMaskFilter(dpf2(4.8f), BlurMaskFilter.Blur.NORMAL)
                    val radius = ts * (0.34f + 0.16f * t)
                    canvas.drawCircle(x + gw * 0.5f, y - ts * 0.34f, radius, glowPaint)
                }
            } catch (_: Throwable) {
            }
        }
        glowPaint.maskFilter = null
    }

    private fun spawnTypingMicroSpark(view: EditText, st: ViewState, offset: Int, glyph: String) {
        val maxSparks = NeogramPerformanceEngine.getMaxTypingSparks()
        if (maxSparks <= 0) return
        val layout = view.layout ?: return
        if (glyph.trim().isEmpty()) return
        try {
            val safeOff = offset.coerceIn(0, layout.text.length)
            val line = layout.getLineForOffset(safeOff)
            val x = contentOriginX(view) + layout.getPrimaryHorizontal(safeOff) + view.paint.measureText(glyph) * 0.5f
            val y = contentOriginY(view) + layout.getLineBaseline(line) - view.paint.textSize * 0.35f
            val cols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFBAE6FD.toInt(), 0xFFE2E8F0.toInt())
            for (k in 0 until min(2, maxSparks)) {
                st.sparks.add(
                    CrystalSpark(
                        x = x + (rng.nextFloat() - 0.5f) * dpf2(4f),
                        y = y + (rng.nextFloat() - 0.5f) * dpf2(4f),
                        vx = (rng.nextFloat() - 0.5f) * dpf2(28f),
                        vy = -dpf2(15f + rng.nextFloat() * 22f),
                        size = dpf2(1.8f + rng.nextFloat() * 1.6f),
                        rot = rng.nextFloat() * 360f,
                        vrot = (rng.nextFloat() - 0.5f) * 220f,
                        decay = 2.8f + rng.nextFloat() * 1.1f,
                        color = cols[rng.nextInt(cols.size)],
                        diamond = true
                    )
                )
            }
        } catch (_: Throwable) {
        }
    }

    private fun spawnDeletionEffect(view: EditText, st: ViewState, startOffset: Int, deleted: String) {
        val layout = view.layout ?: return
        if (deleted.isEmpty()) return
        try {
            val p = view.paint
            val ts = p.textSize
            val safeOff = startOffset.coerceIn(0, layout.text.length)
            val line = layout.getLineForOffset(safeOff)
            var x = contentOriginX(view) + layout.getPrimaryHorizontal(safeOff)
            val baseY = contentOriginY(view) + layout.getLineBaseline(line)

            val shardCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFF7DD3FC.toInt(), 0xFFE0F2FE.toInt(), 0xFFC4B5FD.toInt())
            val maxSparks = NeogramPerformanceEngine.getMaxSparksPerDelete()
            var i = 0
            val maxAnim = min(deleted.length, 10)
            while (i < maxAnim) {
                val cp = Character.codePointAt(deleted, i)
                val clen = Character.charCount(cp)
                val g = deleted.substring(i, min(deleted.length, i + clen))
                val gw = max(dpf2(6f), p.measureText(g))

                if (g.trim().isNotEmpty()) {
                    st.ghostGlyphs.add(
                        GhostGlyph(
                            ch = g,
                            x = x,
                            y = baseY,
                            vx = (rng.nextFloat() - 0.5f) * dpf2(24f),
                            vy = -dpf2(30f + rng.nextFloat() * 26f),
                            rot = 0f,
                            vrot = (rng.nextFloat() - 0.5f) * 85f
                        )
                    )
                }

                val count = if (g.trim().isEmpty()) min(2, maxSparks) else maxSparks
                for (k in 0 until count) {
                    st.sparks.add(
                        CrystalSpark(
                            x = x + rng.nextFloat() * gw,
                            y = baseY - rng.nextFloat() * ts * 0.72f,
                            vx = (rng.nextFloat() - 0.42f) * dpf2(68f),
                            vy = -dpf2(22f + rng.nextFloat() * 54f),
                            size = dpf2(2.1f + rng.nextFloat() * 2.8f),
                            rot = rng.nextFloat() * 360f,
                            vrot = (rng.nextFloat() - 0.5f) * 340f,
                            decay = 1.8f + rng.nextFloat() * 1.1f,
                            color = shardCols[rng.nextInt(shardCols.size)],
                            diamond = (k % 2 == 0)
                        )
                    )
                }
                x += gw
                i += clen
            }
        } catch (_: Throwable) {
        }
    }

    private fun drawGhostGlyphs(view: EditText, canvas: Canvas, st: ViewState, dt: Float) {
        val baseP = view.paint
        charPaint.set(baseP)
        val ts = baseP.textSize
        val baseColor = view.currentTextColor
        val br = Color.red(baseColor)
        val bg = Color.green(baseColor)
        val bb = Color.blue(baseColor)
        val eco = NeogramPerformanceEngine.isEcoActive()

        val it = st.ghostGlyphs.iterator()
        while (it.hasNext()) {
            val gg = it.next()
            gg.life -= dt * 3.2f
            if (gg.life <= 0f) {
                it.remove()
                continue
            }
            gg.vx *= exp(-3.2 * dt).toFloat()
            gg.vy *= exp(-2.0 * dt).toFloat()
            gg.x += gg.vx * dt
            gg.y += gg.vy * dt
            gg.rot += gg.vrot * dt

            val p = gg.life
            val sc = 0.58f + 0.42f * p
            val alpha = (p * p * 220f).toInt().coerceIn(0, 255)
            val blurPx = if (eco) 0f else dpf2(4.6f) * (1f - p)
            charPaint.maskFilter = if (blurPx > 0.5f) BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL) else null
            charPaint.setARGB(alpha, br, bg, bb)

            val gw = baseP.measureText(gg.ch)
            canvas.save()
            canvas.translate(gg.x + gw * 0.5f, gg.y - ts * 0.32f)
            canvas.rotate(gg.rot)
            canvas.scale(sc, sc)
            canvas.drawText(gg.ch, -gw * 0.5f, ts * 0.32f, charPaint)
            canvas.restore()
        }
        charPaint.maskFilter = null
    }

    private fun drawSparks(canvas: Canvas, st: ViewState, dt: Float) {
        val eco = NeogramPerformanceEngine.isEcoActive()
        val it = st.sparks.iterator()
        while (it.hasNext()) {
            val sp = it.next()
            sp.life -= dt * sp.decay
            if (sp.life <= 0f) {
                it.remove()
                continue
            }
            sp.vx *= exp(-3.5 * dt).toFloat()
            sp.vy = sp.vy * exp(-2.4 * dt).toFloat() - dpf2(12f) * dt
            sp.x += sp.vx * dt
            sp.y += sp.vy * dt
            sp.rot += sp.vrot * dt

            val p = sp.life
            val a = (p * p * 235f).toInt().coerceIn(0, 255)
            val sz = sp.size * (0.35f + 0.65f * p)

            if (!eco) {
                glowPaint.color = ColorUtils.setAlphaComponent(sp.color, (a * 0.38f).toInt())
                glowPaint.maskFilter = BlurMaskFilter(max(1f, sz * 1.25f), BlurMaskFilter.Blur.NORMAL)
                canvas.drawCircle(sp.x, sp.y, sz * 0.80f, glowPaint)
            }

            sparkPaint.color = ColorUtils.setAlphaComponent(sp.color, a)
            if (sp.diamond) {
                canvas.save()
                canvas.translate(sp.x, sp.y)
                canvas.rotate(sp.rot)
                diamondPath.reset()
                diamondPath.moveTo(0f, -sz)
                diamondPath.lineTo(sz * 0.62f, 0f)
                diamondPath.lineTo(0f, sz)
                diamondPath.lineTo(-sz * 0.62f, 0f)
                diamondPath.close()
                canvas.drawPath(diamondPath, sparkPaint)
                canvas.restore()
            } else {
                canvas.drawCircle(sp.x, sp.y, sz * 0.52f, sparkPaint)
            }
        }
        glowPaint.maskFilter = null
    }
}
