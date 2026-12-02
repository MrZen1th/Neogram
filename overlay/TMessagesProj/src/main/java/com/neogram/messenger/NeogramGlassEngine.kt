package com.neogram.messenger

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.Display
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.DividerStyle
import com.exteragram.messenger.GlassOutlineStyle
import com.exteragram.messenger.HeaderBlurStyle
import com.exteragram.messenger.TransitionAnimation
import com.exteragram.messenger.alwaysSendInHD
import com.exteragram.messenger.customSavePath
import com.exteragram.messenger.config.FLOATING
import com.exteragram.messenger.config.setMode as setBottomBarMode
import com.exteragram.messenger.dividerStyle
import com.exteragram.messenger.downloadSpeedBoost
import com.exteragram.messenger.enableAdBlock
import com.exteragram.messenger.glassMessageMenu
import com.exteragram.messenger.glassOutlineStyle
import com.exteragram.messenger.gooeyAvatarAnimation
import com.exteragram.messenger.headerBlurStyle
import com.exteragram.messenger.hideNavigationBarLabels
import com.exteragram.messenger.newChatHeaderStyle
import com.exteragram.messenger.newFabStyle
import com.exteragram.messenger.newLoadingStyle
import com.exteragram.messenger.newNavigationBarStyle
import com.exteragram.messenger.newPlayerStyle
import com.exteragram.messenger.newProfileActionsStyle
import com.exteragram.messenger.newSliderStyle
import com.exteragram.messenger.newSwitchStyle
import com.exteragram.messenger.preferences
import com.exteragram.messenger.sectionRadius
import com.exteragram.messenger.showIdAndDc
import com.exteragram.messenger.transitionAnimation
import com.exteragram.messenger.uploadSpeedBoost
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.ui.ActionBar.Theme

/**
 * Neogram Liquid Glass & 120Hz Engine.
 * Supercharges Telegram 13.2.2's native AGSL LiquidGlassEffect, BlurredBackgroundDrawable,
 * ChatMessageCell bubbles, and OnePlus 12 120Hz LTPO display pipeline.
 */
object NeogramGlassEngine {

    private val bubbleRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = AndroidUtilities.dpf2(1.0f)
    }

    private val bubbleRect = RectF()

    @JvmStatic
    fun getPresetPrimaryAccent(preset: Int = NeogramConfig.glassPreset): Int = when (preset) {
        0 -> 0xFFE5EAF0.toInt() // Smoked Crystal Minimal (Monochrome Luxury)
        1 -> 0xFFF4F8FF.toInt() // Crystal Clear
        2 -> 0xFF00E5C3.toInt() // Crystal Aqua
        3 -> 0xFF10F5A0.toInt() // Biolume Mint
        4 -> 0xFFA855F7.toInt() // Nebula Violet
        5 -> 0xFFCBD5E1.toInt() // Smoked Titanium
        6 -> 0xFF60A5FA.toInt() // Obsidian OLED
        7 -> 0xFFF472B6.toInt() // Rose Quartz
        else -> 0xFFE5EAF0.toInt()
    }

    @JvmStatic
    fun getPresetTintRGB(preset: Int = NeogramConfig.glassPreset): FloatArray {
        val c = getPresetPrimaryAccent(preset)
        return floatArrayOf(
            Color.red(c) / 255f,
            Color.green(c) / 255f,
            Color.blue(c) / 255f
        )
    }

    @JvmStatic
    fun applyFirstBootDefaults(force: Boolean = false) {
        if (!force && NeogramConfig.initializedDefaults) return
        try {
            // Neogram v4: Clean grouped light glass cards (DividerStyle.LINE fixes glued Contacts/Settings!)
            // + Keep beloved Compact Floating Liquid Glass Bottom Pill Dock (BottomNavigationBar.FLOATING)!
            dividerStyle = DividerStyle.LINE
            sectionRadius = 22f
            glassOutlineStyle = GlassOutlineStyle.GLARE
            headerBlurStyle = HeaderBlurStyle.PROGRESSIVE
            glassMessageMenu = true
            transitionAnimation = TransitionAnimation.SPRING
            gooeyAvatarAnimation = true
            newLoadingStyle = true
            newSliderStyle = true
            newSwitchStyle = true
            newChatHeaderStyle = true
            newNavigationBarStyle = false
            hideNavigationBarLabels = true
            setBottomBarMode(FLOATING)
            preferences.edit().putInt("bottomNavigationBarMode", FLOATING).apply()
            newFabStyle = true
            newProfileActionsStyle = true
            newPlayerStyle = true
            alwaysSendInHD = true
            enableAdBlock = true
            downloadSpeedBoost = 2
            uploadSpeedBoost = true
            showIdAndDc = 1
            customSavePath = "Neogram"
            // Sync Neogram v8 defaults: Pure Black default (0), Zero-Shimmer Optical Glass,
            // Direct Background Push Socket, 2 Clean Profiles (Легкий / Ідеал 120Hz) + Private Topics Vault 5874981276
            NeogramConfig.backdropTheme = 0
            NeogramConfig.glassOpacity = 0.34f
            NeogramConfig.glassRefraction = 0.65f
            NeogramConfig.glassChromatic = 0.0f
            NeogramConfig.glassRimGlow = 0.85f
            NeogramConfig.glassBubbleAlpha = 0.62f
            NeogramConfig.liquidTextAnim = true
            NeogramConfig.transitionMotionBlur = true
            NeogramConfig.performanceMode = if (NeogramPerformanceEngine.isDeviceLowEnd()) {
                NeogramPerformanceEngine.MODE_LITE
            } else {
                NeogramPerformanceEngine.MODE_IDEAL
            }
            NeogramConfig.powerSaverEnabled = false
            NeogramConfig.vaultGroupEnabled = true
            if (NeogramConfig.vaultGroupId == 0L) {
                NeogramConfig.vaultGroupId = 5874981276L
            }
            NeogramConfig.initializedDefaults = true
            ensureDirectPushConnection()
        } catch (t: Throwable) {
            FileLog.e("NeogramGlassEngine.applyFirstBootDefaults", t)
        }
    }

    /**
     * Enables Telegram's native direct persistent MTProto push socket (NotificationsService + pushConnection)
     * so messages arrive instantly even without Firebase FCM & background deletions are captured 100%!
     */
    @JvmStatic
    fun ensureDirectPushConnection() {
        try {
            val globalNotif = MessagesController.getGlobalNotificationsSettings()
            if (!globalNotif.getBoolean("pushService", false) || !globalNotif.getBoolean("pushConnection", false)) {
                globalNotif.edit()
                    .putBoolean("pushService", true)
                    .putBoolean("pushConnection", true)
                    .apply()
            }
            for (acc in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                val mainPrefs = MessagesController.getMainSettings(acc)
                if (!mainPrefs.getBoolean("keepAliveService", false)) {
                    mainPrefs.edit().putBoolean("keepAliveService", true).apply()
                }
                if (UserConfig.getInstance(acc).isClientActivated) {
                    ConnectionsManager.getInstance(acc).setPushConnectionEnabled(true)
                }
            }
            ApplicationLoader.startPushService()
            NeogramKeepAliveHelper.startPushServiceSafe(ApplicationLoader.applicationContext)
        } catch (t: Throwable) {
            FileLog.e("NeogramGlassEngine.ensureDirectPushConnection", t)
        }
    }

    /**
     * Request peak 120Hz LTPO refresh rate on OnePlus 12 so OxygenOS keeps Neogram ultra-fluid.
     */
    @JvmStatic
    fun applyOnePlus120Hz(activity: Activity?) {
        if (activity == null) return
        try {
            val window = activity.window ?: return
            val lp = window.attributes
            if (!NeogramConfig.force120Hz || NeogramPerformanceEngine.isPowerSaverActive() || NeogramConfig.performanceMode == NeogramPerformanceEngine.MODE_LITE) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    lp.preferredDisplayModeId = 0
                }
                lp.preferredRefreshRate = 0f
                window.attributes = lp
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val display = activity.display
                if (display != null) {
                    var bestMode: Display.Mode? = null
                    for (mode in display.supportedModes) {
                        if (bestMode == null || mode.refreshRate > bestMode.refreshRate) {
                            bestMode = mode
                        }
                    }
                    if (bestMode != null && bestMode.refreshRate >= 90f) {
                        lp.preferredDisplayModeId = bestMode.modeId
                        lp.preferredRefreshRate = bestMode.refreshRate
                    }
                }
            } else {
                lp.preferredRefreshRate = 120f
            }
            window.attributes = lp
        } catch (t: Throwable) {
            FileLog.e("NeogramGlassEngine.applyOnePlus120Hz", t)
        }
    }

    /**
     * Feed Neogram optical uniforms into Telegram 13.2.2's AGSL LiquidGlassEffect shader.
     */
    @JvmStatic
    @RequiresApi(33)
    fun applyShaderUniforms(shader: RuntimeShader?) {
        if (shader == null || Build.VERSION.SDK_INT < 33) return
        try {
            val enabled = NeogramConfig.liquidGlassEverywhere
            val rgb = getPresetTintRGB()
            shader.setFloatUniform("neo_chromatic", if (enabled) NeogramPerformanceEngine.getEffectiveChromatic() else 0f)
            shader.setFloatUniform("neo_rim", if (enabled) NeogramConfig.glassRimGlow else 0f)
            shader.setFloatUniform("neo_caustic", if (enabled) NeogramConfig.glassCaustic else 0f)
            shader.setFloatUniform(
                "neo_light",
                if (NeogramConfig.glassGyroLight) NeogramGyroLight.lightX else -0.58f,
                if (NeogramConfig.glassGyroLight) NeogramGyroLight.lightY else -0.81f
            )
            shader.setFloatUniform("neo_tint", rgb[0], rgb[1], rgb[2])
        } catch (_: Throwable) {
            // Safe no-op if a shader variant does not declare a uniform
        }
    }

    @JvmStatic
    fun scaleThickness(baseThickness: Float): Float {
        if (!NeogramConfig.liquidGlassEverywhere) return baseThickness
        return (baseThickness * NeogramConfig.glassThickness).coerceAtLeast(1.5f)
    }

    @JvmStatic
    fun scaleRefractionIntensity(baseIntensity: Float): Float {
        if (!NeogramConfig.liquidGlassEverywhere) return baseIntensity
        val mult = NeogramConfig.glassRefraction
        val effectiveBase = if (baseIntensity <= 0.01f) 0.55f else baseIntensity
        return (effectiveBase * mult).coerceIn(0f, 3.0f)
    }

    @JvmStatic
    fun scaleRefractionIndex(baseIndex: Float): Float {
        if (!NeogramConfig.liquidGlassEverywhere) return baseIndex
        val base = if (baseIndex <= 1.01f) 1.38f else baseIndex
        return (1.0f + (base - 1.0f) * (0.75f + 0.35f * NeogramConfig.glassRefraction)).coerceIn(1.05f, 2.2f)
    }

    /**
     * Tune BlurredBackgroundDrawable's surface tint so glass stays genuinely translucent & crystal clear.
     */
    @JvmStatic
    fun tuneGlassBackgroundColor(originalColor: Int): Int {
        if (!NeogramConfig.liquidGlassEverywhere || originalColor == 0) return originalColor
        val origAlpha = Color.alpha(originalColor)
        if (origAlpha == 0) return originalColor

        val preset = NeogramConfig.glassPreset
        val accent = getPresetPrimaryAccent(preset)
        val isDark = ColorUtils.calculateLuminance(originalColor) < 0.35

        var tinted = if (NeogramConfig.amoledGlassTint && isDark) {
            ColorUtils.blendARGB(0xFF05080D.toInt(), accent, 0.08f)
        } else if (preset == 1) {
            // Crystal Clear: keep neutral transparency
            originalColor
        } else {
            ColorUtils.blendARGB(originalColor, accent, if (isDark) 0.12f else 0.07f)
        }

        val targetAlpha = (origAlpha * NeogramConfig.glassOpacity).toInt().coerceIn(14, 180)
        return ColorUtils.setAlphaComponent(tinted, targetAlpha)
    }

    /**
     * Tune the top Fresnel glare rim color of BlurredBackgroundDrawable.
     */
    @JvmStatic
    fun tuneGlassStrokeTop(originalStroke: Int): Int {
        if (!NeogramConfig.liquidGlassEverywhere) return originalStroke
        val glow = NeogramConfig.glassRimGlow
        if (glow <= 0.01f) return 0
        val accent = getPresetPrimaryAccent()
        val base = if (originalStroke != 0) originalStroke else 0x80FFFFFF.toInt()
        val blended = ColorUtils.blendARGB(base, accent, 0.28f)
        val a = (Color.alpha(blended).coerceAtLeast(95) * glow).toInt().coerceIn(30, 230)
        return ColorUtils.setAlphaComponent(blended, a)
    }

    @JvmStatic
    fun tuneGlassStrokeBottom(originalStroke: Int): Int {
        if (!NeogramConfig.liquidGlassEverywhere) return originalStroke
        val glow = NeogramConfig.glassRimGlow
        if (glow <= 0.01f) return 0
        val base = if (originalStroke != 0) originalStroke else 0x44FFFFFF
        val a = (Color.alpha(base).coerceAtLeast(50) * glow * 0.8f).toInt().coerceIn(18, 170)
        return ColorUtils.setAlphaComponent(base, a)
    }

    /**
     * Returns tuned bubble alpha (0..255) for Liquid Glass chat bubbles.
     */
    @JvmStatic
    fun tuneBubbleAlpha(baseAlpha: Int): Int {
        if (!NeogramConfig.glassBubbles) return baseAlpha
        return (baseAlpha * NeogramConfig.glassBubbleAlpha).toInt().coerceIn(70, 255)
    }

    /**
     * Draw a crisp Liquid Glass specular rim around chat message bubbles.
     */
    @JvmStatic
    fun drawBubbleGlassRim(canvas: Canvas?, left: Int, top: Int, right: Int, bottom: Int, cornerRadiusPx: Float, alpha: Float) {
        if (canvas == null || !NeogramConfig.glassBubbles || !NeogramConfig.glassBubbleRim) return
        if (right - left < 8 || bottom - top < 8 || alpha <= 0.05f) return
        try {
            val inset = AndroidUtilities.dpf2(0.75f)
            bubbleRect.set(left + inset, top + inset, right - inset, bottom - inset)
            val accent = getPresetPrimaryAccent()
            val topCol = ColorUtils.setAlphaComponent(
                ColorUtils.blendARGB(Color.WHITE, accent, 0.30f),
                (125 * alpha * NeogramConfig.glassRimGlow.coerceAtMost(1.2f)).toInt().coerceIn(0, 210)
            )
            val midCol = ColorUtils.setAlphaComponent(
                accent,
                (38 * alpha * NeogramConfig.glassRimGlow.coerceAtMost(1.2f)).toInt().coerceIn(0, 110)
            )
            val botCol = ColorUtils.setAlphaComponent(
                Color.WHITE,
                (52 * alpha * NeogramConfig.glassRimGlow.coerceAtMost(1.2f)).toInt().coerceIn(0, 130)
            )
            bubbleRimPaint.shader = LinearGradient(
                bubbleRect.left, bubbleRect.top,
                bubbleRect.right, bubbleRect.bottom,
                intArrayOf(topCol, midCol, botCol),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            bubbleRimPaint.strokeWidth = AndroidUtilities.dpf2(1.0f)
            canvas.drawRoundRect(bubbleRect, cornerRadiusPx, cornerRadiusPx, bubbleRimPaint)
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun hapticTap(view: View?) {
        if (view == null || !NeogramConfig.enhancedHaptics) return
        try {
            view.performHapticFeedback(
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
        } catch (_: Throwable) {
        }
    }
}
