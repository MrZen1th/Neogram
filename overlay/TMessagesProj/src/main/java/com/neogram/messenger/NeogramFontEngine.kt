package com.neogram.messenger

import android.graphics.Typeface
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import java.util.concurrent.ConcurrentHashMap

/**
 * Neogram v6 Global Geometric Bold Ukrainian Font Engine (Exo 2 — full Cyrillic І/Ї/Є/Ґ).
 * Crisp, slightly squared, noticeably bolder & ultra-readable across the entire messenger.
 */
object NeogramFontEngine {

    private val cache = ConcurrentHashMap<String, Typeface>()

    @JvmStatic
    fun getTypeface(assetPath: String?): Typeface? {
        if (!NeogramConfig.customGeometricFont || assetPath == null) return null
        val mapped = when (assetPath) {
            AndroidUtilities.TYPEFACE_ROBOTO_MONO -> return null
            AndroidUtilities.TYPEFACE_ROBOTO_EXTRA_BOLD,
            AndroidUtilities.TYPEFACE_ROBOTO_CONDENSED_BOLD,
            AndroidUtilities.TYPEFACE_NUNITO_EXTRABOLD -> "fonts/neogram_extrabold.ttf"
            AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM,
            AndroidUtilities.TYPEFACE_MERRIWEATHER_BOLD -> "fonts/neogram_bold.ttf"
            AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM_ITALIC -> "fonts/neogram_bold_italic.ttf"
            AndroidUtilities.TYPEFACE_ROBOTO_ITALIC -> "fonts/neogram_italic.ttf"
            AndroidUtilities.TYPEFACE_ROBOTO_REGULAR -> "fonts/neogram_semibold.ttf"
            else -> {
                when {
                    assetPath.contains("mono") -> return null
                    assetPath.contains("extrabold") -> "fonts/neogram_extrabold.ttf"
                    assetPath.contains("bold") && assetPath.contains("italic") -> "fonts/neogram_bold_italic.ttf"
                    assetPath.contains("medium") && assetPath.contains("italic") -> "fonts/neogram_bold_italic.ttf"
                    assetPath.contains("italic") -> "fonts/neogram_italic.ttf"
                    assetPath.contains("bold") || assetPath.contains("medium") -> "fonts/neogram_bold.ttf"
                    else -> "fonts/neogram_semibold.ttf"
                }
            }
        }
        return cache.computeIfAbsent(mapped) { path ->
            try {
                Typeface.createFromAsset(ApplicationLoader.applicationContext.assets, path)
            } catch (_: Throwable) {
                Typeface.DEFAULT
            }
        }
    }

    @JvmStatic
    fun regular(): Typeface {
        return getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_REGULAR) ?: Typeface.DEFAULT
    }

    @JvmStatic
    fun bold(): Typeface {
        return getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM) ?: Typeface.DEFAULT_BOLD
    }

    @JvmStatic
    fun clearCache() {
        cache.clear()
        AndroidUtilities.clearTypefaceCache()
    }
}
