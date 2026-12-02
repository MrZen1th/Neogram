package com.neogram.messenger

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.graphics.ColorUtils
import org.telegram.messenger.AndroidUtilities.dpf2

/**
 * Neogram v4 Ultra-Clean Airy Light Liquid Glass Renderer!
 * Matches approved Preview v5:
 *  - Razor-thin 0.8dp hairline silver border (ZERO thick white halo, ZERO glossy plastic top band!)
 *  - Airy pure-transparent white glass fill over luminous Pearl-Silver backdrop (NEVER black/dark!)
 *  - Clean droplet-only sliding glass pill for FilterTabsView (NO ugly double outer border!)
 */
object NeogramCrystalRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val path = Path()
    private val insetRect = RectF()
    private val folderRect = RectF()
    private val radii = FloatArray(8)

    /**
     * Draw an airy light transparent Liquid Glass grouped section card inside RecyclerListView.
     */
    @JvmStatic
    fun drawCrystalSection(
        canvas: Canvas?,
        rect: RectF?,
        topRadius: Float,
        bottomRadius: Float,
        alpha: Float
    ): Boolean {
        if (canvas == null || rect == null || !NeogramConfig.crystalGlassPills) return false
        if (rect.width() < 4f || rect.height() < 4f || alpha <= 0.01f) return true

        val clampedAlpha = alpha.coerceIn(0f, 1f)
        val rTop = topRadius.coerceAtLeast(dpf2(20f))
        val rBot = bottomRadius.coerceAtLeast(dpf2(20f))

        radii[0] = rTop; radii[1] = rTop
        radii[2] = rTop; radii[3] = rTop
        radii[4] = rBot; radii[5] = rBot
        radii[6] = rBot; radii[7] = rBot

        val accent = NeogramGlassEngine.getPresetPrimaryAccent()
        val isMono = NeogramConfig.glassPreset == 0 || NeogramConfig.glassPreset == 1 || NeogramConfig.glassPreset == 5
        val baseTint = if (isMono) Color.WHITE else ColorUtils.blendARGB(Color.WHITE, accent, 0.20f)
        val rimStrength = NeogramConfig.glassRimGlow.coerceIn(0.25f, 1.4f)
        val opMul = (NeogramConfig.glassOpacity / 0.28f).coerceIn(0.50f, 1.8f)

        // 1. Sleek subtle crystal glass fill (clean on BOTH Pure Black and Custom Gradients/Photos!)
        val isPureBlack = !NeogramConfig.isStudioBackdropEnabled()
        val cTop = ColorUtils.setAlphaComponent(baseTint, ((if (isPureBlack) 0x18 else 0x24) * opMul * clampedAlpha).toInt().coerceIn(6, 62))
        val cMid = ColorUtils.setAlphaComponent(Color.WHITE, ((if (isPureBlack) 0x0E else 0x14) * opMul * clampedAlpha).toInt().coerceIn(4, 42))
        val cBot = ColorUtils.setAlphaComponent(Color.WHITE, ((if (isPureBlack) 0x12 else 0x18) * opMul * clampedAlpha).toInt().coerceIn(5, 50))

        fillPaint.shader = LinearGradient(
            rect.left, rect.top,
            rect.left, rect.bottom,
            intArrayOf(cTop, cMid, cBot),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
        canvas.drawPath(path, fillPaint)

        // 2. Razor-thin 0.75dp hairline diagonal silver edge (ZERO bulky outline!)
        val lx = if (NeogramConfig.glassGyroLight) NeogramGyroLight.lightX else -0.55f
        val startX = rect.centerX() + lx * rect.width() * 0.45f
        val endX = rect.centerX() - lx * rect.width() * 0.45f

        val rimBright = ColorUtils.setAlphaComponent(baseTint, ((if (isPureBlack) 0x48 else 0x5C) * clampedAlpha * rimStrength).toInt().coerceIn(0, 145))
        val rimMid = ColorUtils.setAlphaComponent(Color.WHITE, (0x12 * clampedAlpha * rimStrength).toInt().coerceIn(0, 44))
        val rimSoft = ColorUtils.setAlphaComponent(Color.WHITE, ((if (isPureBlack) 0x28 else 0x36) * clampedAlpha * rimStrength).toInt().coerceIn(0, 92))

        val strokeW = dpf2(0.75f)
        rimPaint.strokeWidth = strokeW
        rimPaint.shader = LinearGradient(
            startX, rect.top,
            endX, rect.bottom,
            intArrayOf(rimBright, rimMid, rimSoft),
            floatArrayOf(0f, 0.50f, 1f),
            Shader.TileMode.CLAMP
        )

        val half = strokeW * 0.5f
        insetRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
        path.reset()
        path.addRoundRect(insetRect, radii, Path.Direction.CW)
        canvas.drawPath(path, rimPaint)

        return true
    }

    /**
     * Intentionally minimal no-op: NO ugly double outer capsule around FilterTabsView!
     * Only the sleek sliding Liquid Glass droplet glides behind the active folder!
     */
    @JvmStatic
    fun drawFolderTrackGlass(canvas: Canvas?, width: Int, height: Int, alpha: Float) {
        // Clean droplet-only folder bar (matches approved Preview v5!)
    }

    /**
     * Draw ONLY a sleek, soft, borderless translucent glass droplet inside FilterTabsView
     * (matching the bottom floating dock's active tab — ZERO double white border!).
     */
    @JvmStatic
    fun drawFolderSelectorGlass(canvas: Canvas?, bounds: Rect?, alpha: Float): Boolean {
        if (canvas == null || bounds == null || !NeogramConfig.liquidGlassEverywhere) return false
        if (bounds.width() <= 4 || bounds.height() <= 4 || alpha <= 0.01f) return true

        // Clean inner breathing room & sleeker squircle corners for the fuller 44dp top folder bar
        val insetY = dpf2(1.0f)
        val insetX = dpf2(1.0f)
        folderRect.set(
            bounds.left + insetX,
            bounds.top + insetY,
            bounds.right - insetX,
            bounds.bottom - insetY
        )
        if (folderRect.height() <= 4f || folderRect.width() <= 4f) return true
        val rad = minOf(folderRect.height() * 0.5f, dpf2(12f))

        val accent = NeogramGlassEngine.getPresetPrimaryAccent()
        val isMono = NeogramConfig.glassPreset == 0 || NeogramConfig.glassPreset == 1 || NeogramConfig.glassPreset == 5
        val tint = if (isMono) 0xFF6CB4FF.toInt() else accent
        val topTint = ColorUtils.blendARGB(Color.WHITE, tint, 0.34f)
        val botTint = ColorUtils.blendARGB(Color.WHITE, tint, 0.22f)

        fillPaint.shader = LinearGradient(
            folderRect.left, folderRect.top,
            folderRect.left, folderRect.bottom,
            intArrayOf(
                ColorUtils.setAlphaComponent(topTint, (0x36 * alpha).toInt().coerceIn(0, 74)),
                ColorUtils.setAlphaComponent(botTint, (0x20 * alpha).toInt().coerceIn(0, 48))
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(folderRect, rad, rad, fillPaint)
        return true
    }

    /**
     * Machined Liquid Glass circular pill for ActionBar icon buttons (Search, 3-dots, Sort, Lock).
     * Automatically stays a crisp 38dp circle when collapsed and smoothly morphs into a pill when expanded.
     */
    @JvmStatic
    fun createGlassCircleButtonDrawable(): Drawable = object : Drawable() {
        private val pFill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        private val pRim = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf2(0.80f)
        }
        private val rf = RectF()
        private var currentAlpha = 255

        override fun draw(canvas: Canvas) {
            if (!NeogramConfig.liquidGlassEverywhere) return
            val b = bounds
            if (b.width() <= 4 || b.height() <= 4 || currentAlpha <= 2) return

            val a = currentAlpha / 255f
            val cx = b.exactCenterX()
            val cy = b.exactCenterY()
            val maxCircleW = dpf2(62f)
            val rad: Float
            if (b.width() <= maxCircleW) {
                val diameter = minOf(b.width().toFloat() - dpf2(8f), b.height().toFloat() - dpf2(8f))
                    .coerceIn(dpf2(30f), dpf2(38f))
                val r = diameter * 0.5f
                rf.set(cx - r, cy - r, cx + r, cy + r)
                rad = r
            } else {
                val h = (b.height().toFloat() - dpf2(12f)).coerceIn(dpf2(32f), dpf2(40f))
                val hr = h * 0.5f
                rf.set(b.left + dpf2(4f), cy - hr, b.right - dpf2(4f), cy + hr)
                rad = hr
            }

            val accent = NeogramGlassEngine.getPresetPrimaryAccent()
            val isMono = NeogramConfig.glassPreset == 0 || NeogramConfig.glassPreset == 1 || NeogramConfig.glassPreset == 5
            val tint = if (isMono) Color.WHITE else ColorUtils.blendARGB(Color.WHITE, accent, 0.20f)
            val rimStrength = NeogramConfig.glassRimGlow.coerceIn(0.35f, 1.3f)

            // Crisp subpixel-clean smoked obsidian glass fill (matches the bottom floating dock cleanly — zero muddy texture!)
            pFill.shader = LinearGradient(
                rf.left, rf.top, rf.left, rf.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFF141820.toInt(), tint, 0.14f), (0xC8 * a).toInt().coerceIn(0, 220)),
                    ColorUtils.setAlphaComponent(0xFF0C0F14.toInt(), (0xB8 * a).toInt().coerceIn(0, 200)),
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFF10141C.toInt(), tint, 0.08f), (0xC2 * a).toInt().coerceIn(0, 210))
                ),
                floatArrayOf(0f, 0.54f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rf, rad, rad, pFill)

            // Clean machined 0.85dp hairline silver rim
            pRim.strokeWidth = dpf2(0.85f)
            val lx = if (NeogramConfig.glassGyroLight) NeogramGyroLight.lightX else -0.55f
            val sx = rf.centerX() + lx * rf.width() * 0.45f
            val ex = rf.centerX() - lx * rf.width() * 0.45f
            pRim.shader = LinearGradient(
                sx, rf.top, ex, rf.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(tint, (0x72 * a * rimStrength).toInt().coerceIn(0, 175)),
                    ColorUtils.setAlphaComponent(Color.WHITE, (0x1C * a * rimStrength).toInt().coerceIn(0, 56)),
                    ColorUtils.setAlphaComponent(Color.WHITE, (0x46 * a * rimStrength).toInt().coerceIn(0, 118))
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
            val half = pRim.strokeWidth * 0.5f
            rf.inset(half, half)
            canvas.drawRoundRect(rf, (rad - half).coerceAtLeast(1f), (rad - half).coerceAtLeast(1f), pRim)
        }

        override fun setAlpha(alpha: Int) {
            currentAlpha = alpha.coerceIn(0, 255)
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            pFill.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Wrap an ActionBarMenuItem (Search, 3-dots, Sort, Lock) with a Liquid Glass circle
     * while preserving its native press ripple selector.
     */
    @JvmStatic
    fun applyGlassCircleButton(view: View?) {
        if (view == null || !NeogramConfig.liquidGlassEverywhere) return
        val glass = createGlassCircleButtonDrawable()
        val existing = view.background
        if (existing != null && existing !is android.graphics.drawable.LayerDrawable) {
            view.background = android.graphics.drawable.LayerDrawable(arrayOf(glass, existing))
        } else {
            view.background = glass
        }
    }

    @JvmStatic
    fun applyBackdropIfEnabled(view: View?): Boolean {
        if (view == null || !NeogramConfig.isStudioBackdropEnabled()) return false
        if (view.background !is NeogramBackdropDrawable) {
            view.background = NeogramBackdropDrawable()
        } else {
            view.background.invalidateSelf()
        }
        return true
    }

    @JvmStatic
    fun createCrystalDialogDrawable(): Drawable = object : Drawable() {
        private val pFill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpf2(0.90f)
        }
        private val rf = RectF()

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.width() <= 0 || b.height() <= 0) return
            val pad = dpf2(2f)
            rf.set(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad)
            val rad = dpf2(24f)

            val accent = NeogramGlassEngine.getPresetPrimaryAccent()
            val isMono = NeogramConfig.glassPreset == 0 || NeogramConfig.glassPreset == 1 || NeogramConfig.glassPreset == 5

            pFill.shader = LinearGradient(
                rf.left, rf.top, rf.left, rf.bottom,
                intArrayOf(
                    0xDC2A303B.toInt(),
                    0xE4212630.toInt(),
                    0xEA1A1F28.toInt()
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rf, rad, rad, pFill)

            pRim.shader = LinearGradient(
                rf.left, rf.top, rf.right, rf.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(if (isMono) Color.WHITE else ColorUtils.blendARGB(Color.WHITE, accent, 0.25f), 0x80),
                    ColorUtils.setAlphaComponent(Color.WHITE, 0x20),
                    ColorUtils.setAlphaComponent(Color.WHITE, 0x52)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rf, rad, rad, pRim)
        }

        override fun setAlpha(alpha: Int) {
            pFill.alpha = alpha
            pRim.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            pFill.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
