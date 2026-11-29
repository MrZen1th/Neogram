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

        // 1. Airy light translucent crystal fill (ZERO black fill, ZERO plastic top glare bar!)
        val cTop = ColorUtils.setAlphaComponent(baseTint, (0x28 * opMul * clampedAlpha).toInt().coerceIn(10, 76))
        val cMid = ColorUtils.setAlphaComponent(Color.WHITE, (0x16 * opMul * clampedAlpha).toInt().coerceIn(6, 48))
        val cBot = ColorUtils.setAlphaComponent(Color.WHITE, (0x1C * opMul * clampedAlpha).toInt().coerceIn(8, 58))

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

        // 2. Razor-thin 0.8dp hairline diagonal silver Fresnel edge (ZERO bulky/thick outline!)
        val lx = if (NeogramConfig.glassGyroLight) NeogramGyroLight.lightX else -0.55f
        val startX = rect.centerX() + lx * rect.width() * 0.45f
        val endX = rect.centerX() - lx * rect.width() * 0.45f

        val rimBright = ColorUtils.setAlphaComponent(baseTint, (0x62 * clampedAlpha * rimStrength).toInt().coerceIn(0, 175))
        val rimMid = ColorUtils.setAlphaComponent(Color.WHITE, (0x16 * clampedAlpha * rimStrength).toInt().coerceIn(0, 56))
        val rimSoft = ColorUtils.setAlphaComponent(Color.WHITE, (0x3A * clampedAlpha * rimStrength).toInt().coerceIn(0, 110))

        val strokeW = dpf2(0.80f)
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
     * Draw ONLY the sleek sliding active Liquid Glass crystal droplet pill inside FilterTabsView!
     */
    @JvmStatic
    fun drawFolderSelectorGlass(canvas: Canvas?, bounds: Rect?, alpha: Float): Boolean {
        if (canvas == null || bounds == null || !NeogramConfig.liquidGlassEverywhere) return false
        if (bounds.width() <= 4 || bounds.height() <= 4 || alpha <= 0.01f) return true

        folderRect.set(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
        val rad = folderRect.height() * 0.5f
        val rimStrength = NeogramConfig.glassRimGlow.coerceIn(0.3f, 1.4f)
        val accent = NeogramGlassEngine.getPresetPrimaryAccent()
        val isMono = NeogramConfig.glassPreset == 0 || NeogramConfig.glassPreset == 1 || NeogramConfig.glassPreset == 5
        val tint = if (isMono) Color.WHITE else ColorUtils.blendARGB(Color.WHITE, accent, 0.24f)

        fillPaint.shader = LinearGradient(
            folderRect.left, folderRect.top,
            folderRect.left, folderRect.bottom,
            intArrayOf(
                ColorUtils.setAlphaComponent(tint, (0x38 * alpha).toInt().coerceIn(0, 82)),
                ColorUtils.setAlphaComponent(Color.WHITE, (0x1A * alpha).toInt().coerceIn(0, 44))
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(folderRect, rad, rad, fillPaint)

        // Razor-thin 0.85dp hairline crystal edge (NO thick double ring!)
        val sw = dpf2(0.85f)
        rimPaint.strokeWidth = sw
        rimPaint.shader = LinearGradient(
            folderRect.left, folderRect.top,
            folderRect.right, folderRect.bottom,
            intArrayOf(
                ColorUtils.setAlphaComponent(tint, (0x88 * alpha * rimStrength).toInt().coerceIn(0, 195)),
                ColorUtils.setAlphaComponent(Color.WHITE, (0x1E * alpha * rimStrength).toInt().coerceIn(0, 64)),
                ColorUtils.setAlphaComponent(Color.WHITE, (0x4E * alpha * rimStrength).toInt().coerceIn(0, 125))
            ),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        val hs = sw * 0.5f
        insetRect.set(folderRect.left + hs, folderRect.top + hs, folderRect.right - hs, folderRect.bottom - hs)
        canvas.drawRoundRect(insetRect, (rad - hs).coerceAtLeast(1f), (rad - hs).coerceAtLeast(1f), rimPaint)
        return true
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
