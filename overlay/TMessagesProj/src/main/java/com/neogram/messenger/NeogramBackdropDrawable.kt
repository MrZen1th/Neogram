package com.neogram.messenger

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * Airy Luminous Pearl-Silver Studio Backdrop for Neogram v4!
 * Matches our approved Preview v5 light-slate pearl atmosphere across Chats, Contacts & Settings
 * (NEVER pitch black #000000!).
 */
class NeogramBackdropDrawable : Drawable() {

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val cloud0Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val cloud1Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val cloud2Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    private var lastW = -1
    private var lastH = -1
    private var lastTheme = -1

    private fun rebuildShaders(w: Int, h: Int, theme: Int) {
        lastW = w
        lastH = h
        lastTheme = theme
        val wf = w.toFloat().coerceAtLeast(1f)
        val hf = h.toFloat().coerceAtLeast(1f)
        val mx = maxOf(wf, hf)

        when (theme) {
            1 -> { // Obsidian Graphite
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, hf,
                    intArrayOf(0xFF171A20.toInt(), 0xFF0F1217.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x2EEBF2FF, 0x249EAEC7, 0x1A73859E)
            }
            2 -> { // Bright Silver Mist
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, hf,
                    intArrayOf(0xFF383D47.toInt(), 0xFF242931.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x52FFFFFF, 0x3CE0E7F2, 0x28C2CCDC)
            }
            3 -> { // Crystal Aqua Clouds
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, hf,
                    intArrayOf(0xFF172930.toInt(), 0xFF0F1C24.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x3E33EBD6, 0x3059C7FA, 0x24E0F7FA)
            }
            4 -> { // Nebula Pearl Clouds
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, hf,
                    intArrayOf(0xFF242136.toInt(), 0xFF171726.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x3EB885FA, 0x328FA8FA, 0x26E6EBF5)
            }
            else -> { // 0 = Approved Airy Luminous Pearl-Silver Slate (NEVER pitch black!)
                basePaint.shader = LinearGradient(
                    0f, 0f, 0f, hf,
                    intArrayOf(0xFF2A2F37.toInt(), 0xFF1C2027.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x42F2F7FF, 0x33D6E0F0, 0x26B3C2D9)
            }
        }
    }

    private fun setClouds(wf: Float, hf: Float, mx: Float, c0: Int, c1: Int, c2: Int) {
        cloud0Paint.shader = RadialGradient(
            wf * 0.34f, hf * 0.16f, (mx * 0.78f).coerceAtLeast(1f),
            intArrayOf(c0, c0 and 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
        cloud1Paint.shader = RadialGradient(
            wf * 0.78f, hf * 0.80f, (mx * 0.72f).coerceAtLeast(1f),
            intArrayOf(c1, c1 and 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
        cloud2Paint.shader = RadialGradient(
            wf * 0.52f, hf * 0.48f, (mx * 0.62f).coerceAtLeast(1f),
            intArrayOf(c2, c2 and 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val b: Rect = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return
        val theme = NeogramConfig.backdropTheme
        if (w != lastW || h != lastH || theme != lastTheme) {
            rebuildShaders(w, h, theme)
        }
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), basePaint)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), cloud0Paint)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), cloud1Paint)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), cloud2Paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        cloud0Paint.alpha = alpha
        cloud1Paint.alpha = alpha
        cloud2Paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
