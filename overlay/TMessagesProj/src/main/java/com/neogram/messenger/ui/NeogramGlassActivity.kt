package com.neogram.messenger.ui

import android.view.View
import com.exteragram.messenger.GlassOutlineStyle
import com.exteragram.messenger.HeaderBlurStyle
import com.exteragram.messenger.glassMessageMenu
import com.exteragram.messenger.glassOutlineStyle
import com.exteragram.messenger.headerBlurStyle
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramGyroLight
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram Liquid Glass Studio — full control over AGSL refraction,
 * RGB chromatic dispersion, translucency, specular rim, gyroscope light,
 * and Liquid Glass chat bubbles.
 */
class NeogramGlassActivity : BasePreferencesActivity() {

    enum class GlassItem {
        MASTER_GLASS,
        BACKDROP_THEME,
        CRYSTAL_PILLS,
        PRESET,
        OPACITY_SLIDE,
        REFRACTION_SLIDE,
        CHROMATIC_SLIDE,
        RIM_GLOW_SLIDE,
        CAUSTIC_SLIDE,
        THICKNESS_SLIDE,
        GYRO_LIGHT,
        GLASS_BUBBLES,
        BUBBLE_ALPHA_SLIDE,
        BUBBLE_RIM,
        AMOLED_TINT,
        FORCE_ALWAYS_ON,
        OUTLINE_STYLE,
        HEADER_BLUR,
        GLASS_MENU;

        val id: Int = ordinal + 1
    }

    private val opacitySteps = arrayOf("25%", "40%", "52%", "68%", "85%")
    private val opacityVals = floatArrayOf(0.25f, 0.40f, 0.52f, 0.68f, 0.85f)

    private val refractSteps = arrayOf("Вимк", "Легке", "Кристал", "Сильне", "Ультра")
    private val refractVals = floatArrayOf(0f, 0.75f, 1.32f, 1.65f, 2.0f)

    private val chromaticSteps = arrayOf("0%", "50%", "110%", "150%", "200%")
    private val chromaticVals = floatArrayOf(0f, 0.50f, 1.10f, 1.50f, 2.0f)

    private val rimSteps = arrayOf("Вимк", "М'яке", "Яскраве", "Неон")
    private val rimVals = floatArrayOf(0f, 0.55f, 1.0f, 1.45f)

    private val bubbleAlphaSteps = arrayOf("45%", "60%", "74%", "86%", "100%")
    private val bubbleAlphaVals = floatArrayOf(0.45f, 0.60f, 0.74f, 0.86f, 1.0f)

    override fun getTitle(): String = "Liquid Glass Studio"

    private fun closestIndex(arr: FloatArray, value: Float): Int {
        var best = 0
        var diff = Float.MAX_VALUE
        for (i in arr.indices) {
            val d = kotlin.math.abs(arr[i] - value)
            if (d < diff) {
                diff = d
                best = i
            }
        }
        return best
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("Головний рушій скла"))
        items.add(
            uCheck(
                GlassItem.MASTER_GLASS,
                "Liquid Glass повсюди (AGSL)",
                NeogramConfig.liquidGlassEverywhere,
                subtext = "Активує оптичне заломлення і прозоре скло на панелях, меню, вкладках і полях вводу",
                icon = R.drawable.msg_theme,
                searchable = false
            )
        )
        items.add(
            uButton(
                GlassItem.BACKDROP_THEME,
                "Студійний фон (Градієнт)",
                icon = R.drawable.msg_gallery,
                value = NeogramConfig.BACKDROP_THEME_NAMES[NeogramConfig.backdropTheme].substringBefore(" ("),
                searchable = false
            )
        )
        items.add(
            uCheck(
                GlassItem.CRYSTAL_PILLS,
                "Скляні капсули пунктів та діалогів",
                NeogramConfig.crystalGlassPills,
                subtext = "Чітка тонка скляна рамка без мильності для всіх списків і вікон",
                searchable = false
            )
        )
        items.add(
            uButton(
                GlassItem.PRESET,
                "Колірний пресет скла",
                icon = R.drawable.msg_palette,
                value = NeogramConfig.GLASS_PRESET_NAMES[NeogramConfig.glassPreset].substringBefore(" ("),
                searchable = false
            )
        )
        items.add(
            uCheck(
                GlassItem.GYRO_LIGHT,
                "Гіроскоп-відблиски (OnePlus 12)",
                NeogramConfig.glassGyroLight,
                subtext = "Нахиляй телефон — світловий відблиск плавно ковзає по гранях скла",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GlassItem.FORCE_ALWAYS_ON,
                "Завжди максимальний блюр (без Lite-обмежень)",
                NeogramConfig.glassForceAlwaysOn,
                searchable = false
            )
        )
        items.add(
            uCheck(
                GlassItem.AMOLED_TINT,
                "AMOLED Обсидіан-підкладка",
                NeogramConfig.amoledGlassTint,
                subtext = "Глибокий чорний фон під прозорим склом для OLED-екрана",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Прозорість скла (менше = прозоріше)"))
        items.add(
            UItem.asSlideView(
                GlassItem.OPACITY_SLIDE.id,
                opacitySteps,
                closestIndex(opacityVals, NeogramConfig.glassOpacity)
            ) { idx ->
                NeogramConfig.glassOpacity = opacityVals[idx]
                parentLayout?.rebuildFragments(0)
            }
        )

        items.add(UItem.asHeader("Сила оптичного заломлення лінзи"))
        items.add(
            UItem.asSlideView(
                GlassItem.REFRACTION_SLIDE.id,
                refractSteps,
                closestIndex(refractVals, NeogramConfig.glassRefraction)
            ) { idx ->
                NeogramConfig.glassRefraction = refractVals[idx]
                parentLayout?.rebuildFragments(0)
            }
        )

        items.add(UItem.asHeader("RGB Хроматична дисперсія (призма)"))
        items.add(
            UItem.asSlideView(
                GlassItem.CHROMATIC_SLIDE.id,
                chromaticSteps,
                closestIndex(chromaticVals, NeogramConfig.glassChromatic)
            ) { idx ->
                NeogramConfig.glassChromatic = chromaticVals[idx]
                parentLayout?.rebuildFragments(0)
            }
        )

        items.add(UItem.asHeader("Світіння скляної грані (Fresnel Rim)"))
        items.add(
            UItem.asSlideView(
                GlassItem.RIM_GLOW_SLIDE.id,
                rimSteps,
                closestIndex(rimVals, NeogramConfig.glassRimGlow)
            ) { idx ->
                NeogramConfig.glassRimGlow = rimVals[idx]
                NeogramConfig.glassCaustic = if (idx == 0) 0f else 0.85f
                parentLayout?.rebuildFragments(0)
            }
        )
        items.add(UItem.asShadow("Параметри застосовуються в реальному часі прямо в AGSL-шейдері GPU."))

        items.add(UItem.asHeader("Скляні бульбашки в чатах"))
        items.add(
            uCheck(
                GlassItem.GLASS_BUBBLES,
                "Напівпрозорі Liquid Glass повідомлення",
                NeogramConfig.glassBubbles,
                subtext = "Повідомлення пропускають шпалери чату з м'яким ефектом скла",
                searchable = false
            )
        )
        items.add(
            UItem.asSlideView(
                GlassItem.BUBBLE_ALPHA_SLIDE.id,
                bubbleAlphaSteps,
                closestIndex(bubbleAlphaVals, NeogramConfig.glassBubbleAlpha)
            ) { idx ->
                NeogramConfig.glassBubbleAlpha = bubbleAlphaVals[idx]
                parentLayout?.rebuildFragments(0)
            }
        )
        items.add(
            uCheck(
                GlassItem.BUBBLE_RIM,
                "Світлова скляна окантовка бульбашок",
                NeogramConfig.glassBubbleRim,
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Системний блюр та контури"))
        items.add(
            uCheck(
                GlassItem.GLASS_MENU,
                "Скляне контекстне меню повідомлень",
                glassMessageMenu,
                searchable = false
            )
        )
        items.add(
            uButton(
                GlassItem.OUTLINE_STYLE,
                "Стиль скляного контуру",
                value = when (glassOutlineStyle) {
                    GlassOutlineStyle.GLARE -> "Відблиск (Glare)"
                    GlassOutlineStyle.SOLID -> "Чіткий (Solid)"
                    GlassOutlineStyle.HIDDEN -> "Приховано"
                },
                searchable = false
            )
        )
        items.add(
            uButton(
                GlassItem.HEADER_BLUR,
                "Блюр верхньої шапки",
                value = when (headerBlurStyle) {
                    HeaderBlurStyle.PROGRESSIVE -> "Прогресивний"
                    HeaderBlurStyle.FADE -> "Плавне згасання"
                    HeaderBlurStyle.DEFAULT -> "Стандартний"
                },
                searchable = false
            )
        )
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > GlassItem.entries.size) return
        NeogramGlassEngine.hapticTap(view)
        when (GlassItem.entries[item.id - 1]) {
            GlassItem.MASTER_GLASS -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.liquidGlassEverywhere = it }
                parentLayout?.rebuildFragments(0)
            }
            GlassItem.BACKDROP_THEME -> {
                showListDialog(item, NeogramConfig.BACKDROP_THEME_NAMES, "Студійний фон Neogram", NeogramConfig.backdropTheme) { i ->
                    NeogramConfig.backdropTheme = i
                    parentLayout?.rebuildFragments(0)
                }
            }
            GlassItem.CRYSTAL_PILLS -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.crystalGlassPills = it }
                parentLayout?.rebuildFragments(0)
            }
            GlassItem.PRESET -> {
                showListDialog(item, NeogramConfig.GLASS_PRESET_NAMES, "Пресет Liquid Glass", NeogramConfig.glassPreset) { i ->
                    NeogramConfig.glassPreset = i
                    parentLayout?.rebuildFragments(0)
                }
            }
            GlassItem.GYRO_LIGHT -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramConfig.glassGyroLight = it
                    if (it) NeogramGyroLight.start(parentActivity) else NeogramGyroLight.stop()
                }
            }
            GlassItem.GLASS_BUBBLES -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.glassBubbles = it }
                parentLayout?.rebuildFragments(0)
            }
            GlassItem.BUBBLE_RIM -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.glassBubbleRim = it }
                parentLayout?.rebuildFragments(0)
            }
            GlassItem.AMOLED_TINT -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.amoledGlassTint = it }
                parentLayout?.rebuildFragments(0)
            }
            GlassItem.FORCE_ALWAYS_ON -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.glassForceAlwaysOn = it }
                parentLayout?.rebuildFragments(0)
            }
            GlassItem.GLASS_MENU -> {
                toggleBooleanSettingAndRefresh(item) { glassMessageMenu = it }
            }
            GlassItem.OUTLINE_STYLE -> {
                val opts = arrayOf<CharSequence>("Відблиск (Glare)", "Чіткий (Solid)", "Приховано")
                showListDialog(item, opts, "Контур скла", glassOutlineStyle.ordinal) { i ->
                    glassOutlineStyle = GlassOutlineStyle.entries[i]
                    parentLayout?.rebuildFragments(0)
                }
            }
            GlassItem.HEADER_BLUR -> {
                val opts = arrayOf<CharSequence>("Стандартний", "Прогресивний (Рекоменд.)", "Плавне згасання")
                showListDialog(item, opts, "Блюр шапки", headerBlurStyle.ordinal) { i ->
                    headerBlurStyle = HeaderBlurStyle.entries[i]
                    parentLayout?.rebuildFragments(0)
                }
            }
            else -> Unit
        }
    }
}
