package com.neogram.messenger

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.net.Uri
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Neogram v5 Luxury Backdrop & Custom Wallpaper Engine:
 *  - Theme 0 (DEFAULT): Pure Clean AMOLED Black (System Theme — disabled backdrop!)
 *  - Themes 1..5: 5 curated luxury deep Liquid-Glass gradients (Sapphire, Aurora, Amethyst, Obsidian Silk, Crimson Carbon)
 *  - Theme 6: Custom Photo from Gallery — auto-detects phone screen resolution, shows recommended WxH,
 *             and center-crops + scales smoothly to exact screen aspect ratio with zero distortion!
 */
class NeogramBackdropDrawable : Drawable() {

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val cloud0Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val cloud1Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x52000000 }
    private val drawMatrix = Matrix()

    private var lastW = -1
    private var lastH = -1
    private var lastTheme = -1

    private fun rebuildShaders(w: Int, h: Int, theme: Int) {
        lastW = w
        lastH = h
        lastTheme = theme
        val wf = w.toFloat().coerceAtLeast(1f)
        val hf = h.toFloat().coerceAtLeast(1f)
        val mx = max(wf, hf)

        when (theme) {
            1 -> { // Midnight Sapphire
                basePaint.shader = LinearGradient(
                    0f, 0f, wf, hf,
                    intArrayOf(0xFF0A1428.toInt(), 0xFF08101E.toInt(), 0xFF05080F.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x4238BDF8, 0x306366F1)
            }
            2 -> { // Aurora Emerald
                basePaint.shader = LinearGradient(
                    0f, 0f, wf, hf,
                    intArrayOf(0xFF071B1A.toInt(), 0xFF08141A.toInt(), 0xFF050A0E.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x4010B981, 0x2E0EA5E9)
            }
            3 -> { // Velvet Amethyst
                basePaint.shader = LinearGradient(
                    0f, 0f, wf, hf,
                    intArrayOf(0xFF170E28.toInt(), 0xFF100B1D.toInt(), 0xFF08060F.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x42A855F7, 0x2E6366F1)
            }
            4 -> { // Obsidian Silver Silk
                basePaint.shader = LinearGradient(
                    wf * 0.85f, 0f, wf * 0.15f, hf,
                    intArrayOf(0xFF1E222A.toInt(), 0xFF13161C.toInt(), 0xFF0A0C10.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x38E2E8F0, 0x2694A3B8)
            }
            5 -> { // Crimson Carbon
                basePaint.shader = LinearGradient(
                    0f, 0f, wf, hf,
                    intArrayOf(0xFF220C14.toInt(), 0xFF15090F.toInt(), 0xFF0A0508.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                setClouds(wf, hf, mx, 0x3CF43F5E, 0x28A855F7)
            }
            else -> { // Fallback dark slate behind custom photo
                basePaint.shader = null
                basePaint.color = 0xFF050608.toInt()
                cloud0Paint.shader = null
                cloud1Paint.shader = null
            }
        }
    }

    private fun setClouds(wf: Float, hf: Float, mx: Float, c0: Int, c1: Int) {
        cloud0Paint.shader = RadialGradient(
            wf * 0.78f, hf * 0.14f, (mx * 0.75f).coerceAtLeast(1f),
            intArrayOf(c0, c0 and 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
        cloud1Paint.shader = RadialGradient(
            wf * 0.22f, hf * 0.84f, (mx * 0.70f).coerceAtLeast(1f),
            intArrayOf(c1, c1 and 0x00FFFFFF), null, Shader.TileMode.CLAMP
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
        if (theme == 6) {
            val custom = getCustomWallpaperBitmap()
            if (custom != null && !custom.isRecycled) {
                val scale = max(w.toFloat() / custom.width, h.toFloat() / custom.height)
                val dx = (w - custom.width * scale) * 0.5f
                val dy = (h - custom.height * scale) * 0.5f
                drawMatrix.reset()
                drawMatrix.setScale(scale, scale)
                drawMatrix.postTranslate(dx, dy)
                canvas.drawBitmap(custom, drawMatrix, bmpPaint)
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrimPaint)
                canvas.restore()
                return
            }
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), basePaint)
        if (cloud0Paint.shader != null) canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), cloud0Paint)
        if (cloud1Paint.shader != null) canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), cloud1Paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        cloud0Paint.alpha = alpha
        cloud1Paint.alpha = alpha
        bmpPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        bmpPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    companion object {
        private const val CUSTOM_BG_FILE = "neogram_custom_backdrop.jpg"

        @Volatile
        private var cachedCustomBitmap: Bitmap? = null

        @JvmStatic
        fun getCustomFile(): File = File(ApplicationLoader.applicationContext.filesDir, CUSTOM_BG_FILE)

        @JvmStatic
        fun hasCustomWallpaper(): Boolean = getCustomFile().exists() && getCustomFile().length() > 100

        @JvmStatic
        fun getRecommendedResolutionLabel(context: Context?): String {
            val ctx = context ?: ApplicationLoader.applicationContext
            val dm = ctx.resources.displayMetrics
            return "${dm.widthPixels} × ${dm.heightPixels} px"
        }

        @JvmStatic
        fun getCustomWallpaperBitmap(): Bitmap? {
            cachedCustomBitmap?.let { if (!it.isRecycled) return it }
            val f = getCustomFile()
            if (!f.exists()) return null
            return try {
                val bmp = BitmapFactory.decodeFile(f.absolutePath)
                cachedCustomBitmap = bmp
                bmp
            } catch (_: Throwable) {
                null
            }
        }

        /**
         * Imports ANY user photo from gallery, auto-adjusts aspect ratio via Center-Crop
         * to the phone's exact screen resolution (capped cleanly for low RAM on weak devices),
         * and saves as fast cached wallpaper!
         */
        @JvmStatic
        fun importCustomWallpaper(context: Context, uri: Uri): Boolean {
            return try {
                val dm = context.resources.displayMetrics
                val targetW = dm.widthPixels.coerceIn(720, 1440)
                val targetH = dm.heightPixels.coerceIn(1280, 3200)

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

                var sample = 1
                while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val src = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return false

                // Center-crop & scale cleanly to phone's exact aspect ratio (no stretching!)
                val outBmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val c = Canvas(outBmp)
                val scale = max(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
                val m = Matrix()
                m.setScale(scale, scale)
                m.postTranslate(
                    ((targetW - src.width * scale) * 0.5f).roundToInt().toFloat(),
                    ((targetH - src.height * scale) * 0.5f).roundToInt().toFloat()
                )
                c.drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                if (src !== outBmp) src.recycle()

                FileOutputStream(getCustomFile()).use { fos ->
                    outBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                cachedCustomBitmap = outBmp
                NeogramConfig.backdropTheme = 6
                true
            } catch (t: Throwable) {
                FileLog.e("NeogramBackdropDrawable.importCustomWallpaper", t)
                false
            }
        }

        @JvmStatic
        fun clearCache() {
            cachedCustomBitmap = null
        }
    }
}
