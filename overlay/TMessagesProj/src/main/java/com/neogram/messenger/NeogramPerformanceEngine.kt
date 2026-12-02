package com.neogram.messenger

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.LiteMode
import org.telegram.messenger.SharedConfig

/**
 * Neogram v8 Clean 2-Profile Performance Engine + Independent Power Saver!
 *
 * Profiles:
 *  0 = Легкий (Для слабких телефонів — мінімум ОЗП та навантаження, 60fps без фризів)
 *  1 = Ідеал (120Hz Флагман — OnePlus 12 та потужні смартфони, фірмові пружинні анімації)
 *
 * Independent Power Saver (`NeogramConfig.powerSaverEnabled`):
 *  Works inside BOTH profiles — disables animated stickers/emoji, autoplay videos/GIFs,
 *  chat particles & heavy blur via Telegram's native LiteMode!
 */
object NeogramPerformanceEngine {

    const val MODE_LITE = 0
    const val MODE_IDEAL = 1

    // Backwards-compatible aliases
    const val MODE_AUTO = MODE_IDEAL
    const val MODE_MAX = MODE_IDEAL
    const val MODE_ECO = MODE_LITE

    @JvmField
    val PERF_MODE_NAMES = arrayOf(
        "Легкий (Для слабких телефонів)",
        "Ідеал (120Hz Флагман)"
    )

    @Volatile
    private var cachedIsLowEnd: Boolean? = null

    @JvmStatic
    fun isDeviceLowEnd(): Boolean {
        cachedIsLowEnd?.let { return it }
        val result = try {
            val ctx = ApplicationLoader.applicationContext
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val totalGb = mi.totalMem / (1024L * 1024L * 1024L)
            val cores = Runtime.getRuntime().availableProcessors()
            val perfClass = SharedConfig.getDevicePerformanceClass()
            (am?.isLowRamDevice == true) || totalGb < 5 || cores <= 4 || perfClass == SharedConfig.PERFORMANCE_CLASS_LOW
        } catch (_: Throwable) {
            false
        }
        cachedIsLowEnd = result
        return result
    }

    @JvmStatic
    fun isPowerSaverActive(): Boolean = NeogramConfig.powerSaverEnabled

    /** True when either the Lite profile OR the independent Power Saver is enabled. */
    @JvmStatic
    fun isEcoActive(): Boolean = NeogramConfig.performanceMode == MODE_LITE || NeogramConfig.powerSaverEnabled

    @JvmStatic
    fun isIdealActive(): Boolean = NeogramConfig.performanceMode == MODE_IDEAL && !NeogramConfig.powerSaverEnabled

    /** True if GPU RenderEffect transition motion blur should run (Android 12+, Ideal mode, Power Saver OFF). */
    @JvmStatic
    fun shouldUseTransitionBlur(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            && NeogramConfig.transitionMotionBlur
            && isIdealActive()
    }

    @JvmStatic
    fun getMaxSparksPerDelete(): Int = if (isEcoActive()) 0 else 6

    @JvmStatic
    fun getMaxTypingSparks(): Int = if (isEcoActive()) 0 else 2

    /** Chromatic dispersion kept 0.0 for zero slow-scroll color shift! */
    @JvmStatic
    fun getEffectiveChromatic(): Float = 0f

    @JvmStatic
    fun applyPowerSaverState(enabled: Boolean) {
        NeogramConfig.powerSaverEnabled = enabled
        try {
            LiteMode.savePreference()
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun getDeviceTierSummary(): String {
        return try {
            val ctx = ApplicationLoader.applicationContext
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val gb = ((mi.totalMem / (1024.0 * 1024.0 * 1024.0)) + 0.5).toInt()
            val dm = ctx.resources.displayMetrics
            val profile = if (NeogramConfig.performanceMode == MODE_IDEAL) "Ідеал 120Hz" else "Легкий"
            val saver = if (NeogramConfig.powerSaverEnabled) " · Енергозбереження ON" else ""
            "$profile$saver · ${gb} ГБ ОЗП · ${dm.widthPixels}×${dm.heightPixels}"
        } catch (_: Throwable) {
            "Neogram"
        }
    }
}
