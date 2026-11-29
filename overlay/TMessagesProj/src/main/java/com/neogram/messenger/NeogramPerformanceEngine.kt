package com.neogram.messenger

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.SharedConfig

/**
 * Automatic Device Performance & Optimization Engine for Neogram v5.
 * Ensures silky 120Hz flagship luxury on high-end devices (OnePlus 12, etc.)
 * AND zero-stutter fluidity even on weak / budget Android devices!
 */
object NeogramPerformanceEngine {

    const val MODE_AUTO = 0
    const val MODE_MAX = 1
    const val MODE_ECO = 2

    @JvmField
    val PERF_MODE_NAMES = arrayOf(
        "Авто (Розумна оптимізація)",
        "Максимум (120Hz Флагман)",
        "Легкий (Для слабких телефонів)"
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
    fun isEcoActive(): Boolean {
        return when (NeogramConfig.performanceMode) {
            MODE_MAX -> false
            MODE_ECO -> true
            else -> isDeviceLowEnd()
        }
    }

    /** True if GPU RenderEffect transition motion blur should run (Android 12+ and not Eco mode). */
    @JvmStatic
    fun shouldUseTransitionBlur(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            && NeogramConfig.transitionMotionBlur
            && !isEcoActive()
    }

    /** Caps particle sparks on weak devices so typing stays locked at smooth FPS. */
    @JvmStatic
    fun getMaxSparksPerDelete(): Int = if (isEcoActive()) 2 else 6

    @JvmStatic
    fun getMaxTypingSparks(): Int = if (isEcoActive()) 0 else 3

    /** Scale shader optical cost gracefully on weak devices. */
    @JvmStatic
    fun getEffectiveChromatic(): Float = if (isEcoActive()) 0f else NeogramConfig.glassChromatic

    @JvmStatic
    fun getDeviceTierSummary(): String {
        return try {
            val ctx = ApplicationLoader.applicationContext
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val gb = ((mi.totalMem / (1024.0 * 1024.0 * 1024.0)) + 0.5).toInt()
            val dm = ctx.resources.displayMetrics
            val tier = if (isDeviceLowEnd()) "Економний" else "Флагманський"
            "$tier · ${gb} ГБ ОЗП · ${dm.widthPixels}×${dm.heightPixels}"
        } catch (_: Throwable) {
            "Авто"
        }
    }
}
