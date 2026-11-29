package com.neogram.messenger.ui

import android.view.View
import com.exteragram.messenger.TransitionAnimation
import com.exteragram.messenger.gooeyAvatarAnimation
import com.exteragram.messenger.newChatHeaderStyle
import com.exteragram.messenger.newFabStyle
import com.exteragram.messenger.newLoadingStyle
import com.exteragram.messenger.newNavigationBarStyle
import com.exteragram.messenger.newPlayerStyle
import com.exteragram.messenger.newSliderStyle
import com.exteragram.messenger.newSwitchStyle
import com.exteragram.messenger.transitionAnimation
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram 120Hz Hyper-Smooth Animations & Haptics Studio for OnePlus 12.
 */
class NeogramAnimationsActivity : BasePreferencesActivity() {

    enum class AnimItem {
        FORCE_120HZ,
        LIQUID_TEXT_ANIM,
        ANIM_PRESET,
        TRANSITION_STYLE,
        CASCADE_LIST,
        DIALOG_SPRING,
        DEPTH_PARALLAX,
        GOOEY_AVATAR,
        TOUCH_BOUNCE,
        ENHANCED_HAPTICS,
        MD3_CHAT_HEADER,
        MD3_NAV_BAR,
        MD3_FAB,
        MD3_PLAYER,
        MD3_SWITCHES;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = "Анімації 120Hz та Вібро"

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("OnePlus 12 LTPO 120Hz"))
        items.add(
            uCheck(
                AnimItem.FORCE_120HZ,
                "Примусові 120 Гц у Neogram",
                NeogramConfig.force120Hz,
                subtext = "Блокує падіння частоти до 60 Гц у чатах, скролі та анімаціях",
                icon = R.drawable.msg_speed,
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.LIQUID_TEXT_ANIM,
                "120Hz Анімація вводу, видалення та курсора",
                NeogramConfig.liquidTextAnim,
                subtext = "Пружинна поява літер, кристалічний розпад при видаленні й рідкий ртутний курсор",
                icon = R.drawable.msg_edit,
                searchable = false
            )
        )
        items.add(
            uButton(
                AnimItem.ANIM_PRESET,
                "Профіль плавності 120Hz Spring",
                icon = R.drawable.msg_speed,
                value = NeogramConfig.ANIM_PRESET_NAMES[NeogramConfig.animPreset].substringBefore(" ("),
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.CASCADE_LIST,
                "Каскадна поява скляних пунктів",
                NeogramConfig.cascadeListAnim,
                subtext = "Плавне хвильове випливання карток при відкритті екранів",
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.DIALOG_SPRING,
                "Пружна поява діалогових вікон",
                NeogramConfig.dialogSpringAnim,
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.DEPTH_PARALLAX,
                "3D глибина фону при переходах",
                NeogramConfig.depthParallaxAnim,
                searchable = false
            )
        )
        items.add(
            uButton(
                AnimItem.TRANSITION_STYLE,
                "Фізика переходів екранів",
                icon = R.drawable.msg_media,
                value = when (transitionAnimation) {
                    TransitionAnimation.SPRING -> "Spring (Пружна)"
                    TransitionAnimation.AOSP -> "AOSP Плавна"
                    TransitionAnimation.DEFAULT -> "Стандарт"
                },
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.GOOEY_AVATAR,
                "Рідка (Gooey) анімація аватара в профілі",
                gooeyAvatarAnimation,
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.TOUCH_BOUNCE,
                "Пружний відгук на дотики скла",
                NeogramConfig.glassTouchBounce,
                searchable = false
            )
        )
        items.add(
            uCheck(
                AnimItem.ENHANCED_HAPTICS,
                "Чіткий O-Haptics вібровідгук",
                NeogramConfig.enhancedHaptics,
                subtext = "Приємне тактильне клацання на перемикачах та Режимі Привида",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Сучасні анімовані елементи UI"))
        items.add(uCheck(AnimItem.MD3_CHAT_HEADER, "Нова скляна шапка чату", newChatHeaderStyle, searchable = false))
        items.add(uCheck(AnimItem.MD3_NAV_BAR, "Нова скляна нижня панель", newNavigationBarStyle, searchable = false))
        items.add(uCheck(AnimItem.MD3_FAB, "Нова плаваюча кнопка (FAB)", newFabStyle, searchable = false))
        items.add(uCheck(AnimItem.MD3_PLAYER, "Новий анімований плеєр", newPlayerStyle, searchable = false))
        items.add(uCheck(AnimItem.MD3_SWITCHES, "Плавні MD3 перемикачі та слайдери", newSwitchStyle, searchable = false))
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > AnimItem.entries.size) return
        NeogramGlassEngine.hapticTap(view)
        when (AnimItem.entries[item.id - 1]) {
            AnimItem.FORCE_120HZ -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramConfig.force120Hz = it
                    NeogramGlassEngine.applyOnePlus120Hz(parentActivity)
                }
            }
            AnimItem.LIQUID_TEXT_ANIM -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.liquidTextAnim = it }
            AnimItem.ANIM_PRESET -> {
                showListDialog(item, NeogramConfig.ANIM_PRESET_NAMES, "Профіль плавності 120Hz", NeogramConfig.animPreset) { i ->
                    NeogramConfig.animPreset = i
                }
            }
            AnimItem.CASCADE_LIST -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.cascadeListAnim = it }
            AnimItem.DIALOG_SPRING -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.dialogSpringAnim = it }
            AnimItem.DEPTH_PARALLAX -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.depthParallaxAnim = it }
            AnimItem.TRANSITION_STYLE -> {
                val opts = arrayOf<CharSequence>("Стандарт", "AOSP Плавна", "Spring (Рекомендовано)")
                showListDialog(item, opts, "Фізика переходів", transitionAnimation.ordinal) { i ->
                    transitionAnimation = TransitionAnimation.entries[i]
                }
            }
            AnimItem.GOOEY_AVATAR -> toggleBooleanSettingAndRefresh(item) { gooeyAvatarAnimation = it }
            AnimItem.TOUCH_BOUNCE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.glassTouchBounce = it }
            AnimItem.ENHANCED_HAPTICS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.enhancedHaptics = it }
            AnimItem.MD3_CHAT_HEADER -> {
                toggleBooleanSettingAndRefresh(item) { newChatHeaderStyle = it }
                parentLayout?.rebuildFragments(0)
            }
            AnimItem.MD3_NAV_BAR -> {
                toggleBooleanSettingAndRefresh(item) { newNavigationBarStyle = it }
                parentLayout?.rebuildFragments(0)
            }
            AnimItem.MD3_FAB -> {
                toggleBooleanSettingAndRefresh(item) { newFabStyle = it }
                parentLayout?.rebuildFragments(0)
            }
            AnimItem.MD3_PLAYER -> {
                toggleBooleanSettingAndRefresh(item) { newPlayerStyle = it }
            }
            AnimItem.MD3_SWITCHES -> {
                toggleBooleanSettingAndRefresh(item) {
                    newSwitchStyle = it
                    newSliderStyle = it
                    newLoadingStyle = it
                }
                parentLayout?.rebuildFragments(0)
            }
        }
    }
}
