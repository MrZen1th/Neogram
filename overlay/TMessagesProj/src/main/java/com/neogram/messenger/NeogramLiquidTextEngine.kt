package com.neogram.messenger

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.text.Spannable
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan
import android.widget.EditText
import androidx.core.graphics.ColorUtils
import org.telegram.messenger.AndroidUtilities.dpf2
import java.util.Random
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * NATIVE 120HZ LIQUID GLASS TEXT TYPING, DELETION & MERCURY CURSOR ENGINE!
 * Hooked directly into Telegram's EditTextBoldCursor (chat message inputs & search bars):
 *  - Per-character 120Hz spring overshoot materialization + optical blur-in + pearl light flash + micro crystal sparks
 *  - Deletion: vaporizing floating ghost glyph + glowing diamond crystal shards & starlight motes
 *  - True 120Hz Spring Liquid Mercury Cursor with volume-preserving stretch & glowing cyan-white halo
 * Zero Python overhead, zero 60Hz throttling, completely leak-safe via WeakHashMap!
 */
object NeogramLiquidTextEngine {

    private const val CHAR_DURATION_NS = 285_000_000L

    private class AnimChar(
        val index: Int,
        val ch: String,
        val startNs: Long,
        val startOffsetY: Float,
        val startAngle: Float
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
        val animChars = ArrayList<AnimChar>()
        val ghostGlyphs = ArrayList<GhostGlyph>()
        val sparks = ArrayList<CrystalSpark>()
        val hiddenSpans = ArrayList<ForegroundColorSpan>()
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

    @JvmStatic
    fun beforeDraw(view: EditText?) {
        if (view == null || !NeogramConfig.liquidTextAnim) return
        try {
            val editable = view.text ?: return
            val curText = editable.toString()
            val st = getState(view)
            val layout = view.layout
            val lineStart = if (layout != null && layout.lineCount > 0) {
                layout.getLineStart(layout.lineCount - 1)
            } else 0

            if (lineStart != st.prevLineStart) {
                st.animChars.clear()
                clearHiddenSpans(editable, st)
                st.prevLineStart = lineStart
                st.prevText = curText
                return
            }

            if (curText == st.prevText) return

            val prev = st.prevText
            var common = 0
            val lim = min(curText.length, prev.length)
            while (common < lim && curText[common] == prev[common]) {
                common++
            }

            val now = System.nanoTime()

            // Deletion detected
            if (common < prev.length) {
                if (common == curText.length) {
                    val deleted = prev.substring(common)
                    spawnDeletionEffect(view, st, common, deleted)
                }
                st.animChars.removeAll { it.index >= common }
            }

            // Insertion detected
            if (common < curText.length) {
                var i = common
                val maxAdd = min(curText.length, common + 18)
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
                        st.animChars.add(
                            AnimChar(
                                index = i,
                                ch = glyph,
                                startNs = now + ((i - common) * 16_000_000L),
                                startOffsetY = dpf2(10.5f),
                                startAngle = (rng.nextFloat() - 0.5f) * 13f
                            )
                        )
                        spawnTypingMicroSpark(view, st, i, glyph)
                    }
                    i += clen
                }
            }

            refreshHiddenSpans(editable, st, lineStart)
            st.prevText = curText
            st.prevLineStart = lineStart
            if (st.animChars.isNotEmpty() || st.ghostGlyphs.isNotEmpty() || st.sparks.isNotEmpty()) {
                st.lastFrameNs = 0L
                view.postInvalidateOnAnimation()
            }
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun afterDraw(view: EditText?, canvas: Canvas?) {
        if (view == null || canvas == null || !NeogramConfig.liquidTextAnim) return
        val st = states[view] ?: return
        try {
            val now = System.nanoTime()
            val dt = if (st.lastFrameNs == 0L) 0.0083f else ((now - st.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
            st.lastFrameNs = now

            var needMore = false
            if (st.animChars.isNotEmpty()) {
                drawAnimatedChars(view, canvas, st, now)
                needMore = needMore || st.animChars.isNotEmpty()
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
     * Draws our 120Hz Spring Liquid Mercury Cursor instead of stock rigid cursor.
     * Returns true if drawn so EditTextBoldCursor skips the stock static cursor.
     */
    @JvmStatic
    fun drawLiquidCursor(view: EditText?, canvas: Canvas?): Boolean {
        if (view == null || canvas == null || !NeogramConfig.liquidTextAnim) return false
        try {
            val layout = view.layout ?: return false
            val st = getState(view)
            val now = System.nanoTime()
            val dt = if (st.lastFrameNs == 0L) 0.0083f else ((now - st.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)

            val sel = view.selectionStart.coerceIn(0, layout.text.length)
            val line = layout.getLineForOffset(sel)
            val tx = layout.getPrimaryHorizontal(sel)
            val ty = (layout.getLineTop(line) + layout.getLineBottom(line)) * 0.5f

            if (st.cursorX < 0f) {
                st.cursorX = tx
                st.cursorY = ty
                st.cursorVx = 0f
                st.cursorVy = 0f
            } else {
                // 120Hz Semi-Implicit Euler damped spring (stiffness=520, damping=0.78)
                val stiffness = 520f
                val c = (2.0 * 0.78 * sqrt(stiffness.toDouble())).toFloat()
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

            val ts = view.paint.textSize
            val speedX = kotlin.math.abs(st.cursorVx)
            val moving = speedX > 12f || kotlin.math.abs(st.cursorVy) > 12f

            val baseW = dpf2(2.3f)
            val baseH = ts * 1.24f
            val stretch = min(dpf2(9.0f), speedX * 0.0082f)
            val curW = baseW + stretch
            val curH = max(baseH * 0.72f, baseH - stretch * 0.34f)

            val drawCx = view.totalPaddingLeft + st.cursorX + baseW * 0.5f
            val drawCy = view.totalPaddingTop + st.cursorY

            val pulse = if (moving) 1f else (0.34f + 0.66f * ((sin(now / 150_000_000.0) + 1.0) * 0.5).toFloat())
            val alpha = (255f * pulse).toInt().coerceIn(0, 255)

            cursorRect.set(drawCx - curW * 0.5f, drawCy - curH * 0.5f, drawCx + curW * 0.5f, drawCy + curH * 0.5f)
            val rad = curW * 0.5f

            val accent = NeogramGlassEngine.getPresetPrimaryAccent()
            val glowAccent = if (NeogramConfig.glassPreset <= 1) 0xFF7DD3FC.toInt() else accent

            cursorGlowPaint.maskFilter = BlurMaskFilter(dpf2(4.2f), BlurMaskFilter.Blur.NORMAL)
            cursorGlowPaint.color = ColorUtils.setAlphaComponent(glowAccent, (alpha * 0.60f).toInt())
            canvas.drawRoundRect(cursorRect, rad, rad, cursorGlowPaint)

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
                view.postInvalidateOnAnimation()
            }
            return true
        } catch (_: Throwable) {
            return false
        }
    }

    private fun clearHiddenSpans(editable: Spannable, st: ViewState) {
        for (sp in st.hiddenSpans) {
            try { editable.removeSpan(sp) } catch (_: Throwable) {}
        }
        st.hiddenSpans.clear()
    }

    private fun refreshHiddenSpans(editable: Spannable, st: ViewState, lineStart: Int) {
        clearHiddenSpans(editable, st)
        val len = editable.length
        for (ac in st.animChars) {
            if (ac.index >= lineStart && ac.index < len) {
                val end = min(len, ac.index + ac.ch.length)
                if (end > ac.index) {
                    val sp = ForegroundColorSpan(Color.TRANSPARENT)
                    try {
                        editable.setSpan(sp, ac.index, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        st.hiddenSpans.add(sp)
                    } catch (_: Throwable) {}
                }
            }
        }
    }

    private fun spawnTypingMicroSpark(view: EditText, st: ViewState, offset: Int, glyph: String) {
        val layout = view.layout ?: return
        if (glyph.trim().isEmpty()) return
        try {
            val safeOff = offset.coerceIn(0, layout.text.length)
            val line = layout.getLineForOffset(safeOff)
            val x = view.totalPaddingLeft + layout.getPrimaryHorizontal(safeOff) + view.paint.measureText(glyph) * 0.5f
            val y = view.totalPaddingTop + layout.getLineBaseline(line) - view.paint.textSize * 0.35f
            val cols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFBAE6FD.toInt(), 0xFFE2E8F0.toInt())
            for (k in 0 until 3) {
                st.sparks.add(
                    CrystalSpark(
                        x = x + (rng.nextFloat() - 0.5f) * dpf2(6f),
                        y = y + (rng.nextFloat() - 0.5f) * dpf2(6f),
                        vx = (rng.nextFloat() - 0.5f) * dpf2(34f),
                        vy = -dpf2(18f + rng.nextFloat() * 26f),
                        size = dpf2(2.1f + rng.nextFloat() * 2.0f),
                        rot = rng.nextFloat() * 360f,
                        vrot = (rng.nextFloat() - 0.5f) * 260f,
                        decay = 2.5f + rng.nextFloat() * 1.1f,
                        color = cols[rng.nextInt(cols.size)],
                        diamond = true
                    )
                )
            }
        } catch (_: Throwable) {}
    }

    private fun spawnDeletionEffect(view: EditText, st: ViewState, startOffset: Int, deleted: String) {
        val layout = view.layout ?: return
        if (deleted.isEmpty()) return
        try {
            val p = view.paint
            val ts = p.textSize
            val safeOff = startOffset.coerceIn(0, layout.text.length)
            val line = layout.getLineForOffset(safeOff)
            var x = view.totalPaddingLeft + layout.getPrimaryHorizontal(safeOff)
            val baseY = (view.totalPaddingTop + layout.getLineBaseline(line)).toFloat()

            val shardCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFF7DD3FC.toInt(), 0xFFE0F2FE.toInt(), 0xFFC4B5FD.toInt())
            var i = 0
            val maxAnim = min(deleted.length, 14)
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
                            vx = (rng.nextFloat() - 0.5f) * dpf2(26f),
                            vy = -dpf2(34f + rng.nextFloat() * 30f),
                            rot = 0f,
                            vrot = (rng.nextFloat() - 0.5f) * 90f
                        )
                    )
                }

                val count = if (g.trim().isEmpty()) 3 else 7
                for (k in 0 until count) {
                    st.sparks.add(
                        CrystalSpark(
                            x = x + rng.nextFloat() * gw,
                            y = baseY - rng.nextFloat() * ts * 0.72f,
                            vx = (rng.nextFloat() - 0.42f) * dpf2(74f),
                            vy = -dpf2(24f + rng.nextFloat() * 60f),
                            size = dpf2(2.3f + rng.nextFloat() * 3.1f),
                            rot = rng.nextFloat() * 360f,
                            vrot = (rng.nextFloat() - 0.5f) * 360f,
                            decay = 1.7f + rng.nextFloat() * 1.1f,
                            color = shardCols[rng.nextInt(shardCols.size)],
                            diamond = (k % 2 == 0)
                        )
                    )
                }
                x += gw
                i += clen
            }
        } catch (_: Throwable) {}
    }

    private fun drawAnimatedChars(view: EditText, canvas: Canvas, st: ViewState, now: Long) {
        val layout = view.layout ?: return
        val ed = view.text ?: return
        val baseP = view.paint
        charPaint.set(baseP)
        val ts = baseP.textSize
        val baseColor = view.currentTextColor
        val br = Color.red(baseColor)
        val bg = Color.green(baseColor)
        val bb = Color.blue(baseColor)

        var removedAny = false
        val it = st.animChars.iterator()
        while (it.hasNext()) {
            val ac = it.next()
            val elapsed = now - ac.startNs
            if (elapsed < 0L) continue
            val t = min(1f, elapsed.toFloat() / CHAR_DURATION_NS)
            if (t >= 1f || ac.index < 0 || ac.index >= ed.length) {
                it.remove()
                removedAny = true
                continue
            }

            val ease = 1f - (1f - t).toDouble().pow(4.0).toFloat()
            val overshoot = (1.0 - exp(-7.2 * t) * cos(10.5 * t)).toFloat()
            val scale = 0.56f + 0.44f * overshoot
            val offsetY = ac.startOffsetY * (1f - ease)
            val angle = ac.startAngle * (1f - ease)
            val alpha = (255f * min(1f, t * 2.4f)).toInt().coerceIn(0, 255)

            try {
                val line = layout.getLineForOffset(ac.index)
                val x = view.totalPaddingLeft + layout.getPrimaryHorizontal(ac.index)
                val y = (view.totalPaddingTop + layout.getLineBaseline(line)).toFloat()
                val gw = baseP.measureText(ac.ch)

                val flash = (sin(t * Math.PI) * (1.0 - t)).toFloat()
                if (flash > 0.02f) {
                    glowPaint.color = ColorUtils.setAlphaComponent(0xFFBAE6FD.toInt(), (flash * 135f).toInt())
                    glowPaint.maskFilter = BlurMaskFilter(dpf2(6.5f), BlurMaskFilter.Blur.NORMAL)
                    canvas.drawCircle(x + gw * 0.5f, y - ts * 0.34f + offsetY, ts * 0.44f, glowPaint)
                }

                val blurPx = dpf2(4.0f) * (1f - ease) * (1f - ease)
                charPaint.maskFilter = if (blurPx > 0.4f) BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL) else null
                charPaint.setARGB(alpha, br, bg, bb)

                canvas.save()
                canvas.translate(x + gw * 0.5f, y - ts * 0.32f + offsetY)
                canvas.rotate(angle)
                canvas.scale(scale, scale)
                canvas.drawText(ac.ch, -gw * 0.5f, ts * 0.32f, charPaint)
                canvas.restore()
            } catch (_: Throwable) {}
        }
        charPaint.maskFilter = null
        if (removedAny) {
            refreshHiddenSpans(ed, st, st.prevLineStart)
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

        val it = st.ghostGlyphs.iterator()
        while (it.hasNext()) {
            val gg = it.next()
            gg.life -= dt * 3.1f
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
            val sc = 0.55f + 0.45f * p
            val alpha = (p * p * 225f).toInt().coerceIn(0, 255)
            val blurPx = dpf2(5.2f) * (1f - p)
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
        val it = st.sparks.iterator()
        while (it.hasNext()) {
            val sp = it.next()
            sp.life -= dt * sp.decay
            if (sp.life <= 0f) {
                it.remove()
                continue
            }
            sp.vx *= exp(-3.5 * dt).toFloat()
            sp.vy = sp.vy * exp(-2.4 * dt).toFloat() - dpf2(14f) * dt
            sp.x += sp.vx * dt
            sp.y += sp.vy * dt
            sp.rot += sp.vrot * dt

            val p = sp.life
            val a = (p * p * 240f).toInt().coerceIn(0, 255)
            val sz = sp.size * (0.35f + 0.65f * p)

            glowPaint.color = ColorUtils.setAlphaComponent(sp.color, (a * 0.42f).toInt())
            glowPaint.maskFilter = BlurMaskFilter(max(1f, sz * 1.35f), BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(sp.x, sp.y, sz * 0.85f, glowPaint)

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
                canvas.drawCircle(sp.x, sp.y, sz * 0.55f, sparkPaint)
            }
        }
    }
}
