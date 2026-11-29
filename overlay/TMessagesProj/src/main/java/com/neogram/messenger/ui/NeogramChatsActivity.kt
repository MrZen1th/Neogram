package com.neogram.messenger.ui

import android.view.View
import com.exteragram.messenger.alwaysSendInHD
import com.exteragram.messenger.centerTitle
import com.exteragram.messenger.disableNumberRounding
import com.exteragram.messenger.downloadSpeedBoost
import com.exteragram.messenger.enableAdBlock
import com.exteragram.messenger.formatTimeWithSeconds
import com.exteragram.messenger.hideFloatingButton
import com.exteragram.messenger.hidePhoneNumber
import com.exteragram.messenger.hideStories
import com.exteragram.messenger.showIdAndDc
import com.exteragram.messenger.uploadSpeedBoost
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram Power Customizations — Speed Boost, Privacy, HD Media, AdBlock & UI Density.
 */
class NeogramChatsActivity : BasePreferencesActivity() {

    enum class ChatItem {
        EXACT_SECONDS,
        HIDE_PHONE,
        SHOW_ID_DC,
        ADBLOCK,
        ALWAYS_HD,
        DOWNLOAD_BOOST,
        UPLOAD_BOOST,
        HIDE_STORIES_BAR,
        CENTER_TITLE,
        HIDE_FLOATING_BTN,
        NO_ROUNDING,
        CONFIRM_CALL;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = "Супер-кастомізація та Чати"

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("Швидкість та Якість"))
        items.add(
            UItem.asSlideView(
                ChatItem.DOWNLOAD_BOOST.id,
                arrayOf("Звичайна", "Швидка", "Ультра (Boost)"),
                downloadSpeedBoost.coerceIn(0, 2)
            ) { downloadSpeedBoost = it }
        )
        items.add(uCheck(ChatItem.UPLOAD_BOOST, "Прискорення відправки файлів", uploadSpeedBoost, searchable = false))
        items.add(uCheck(ChatItem.ALWAYS_HD, "Завжди надсилати фото в HD", alwaysSendInHD, searchable = false))
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Приватність та Інформація"))
        items.add(uCheck(ChatItem.ADBLOCK, "Приховати рекламу Telegram (AdBlock)", enableAdBlock, icon = R.drawable.msg_block, searchable = false))
        items.add(uCheck(ChatItem.HIDE_PHONE, "Приховати номер телефону в меню", hidePhoneNumber, searchable = false))
        items.add(uCheck(ChatItem.EXACT_SECONDS, "Точний час повідомлень (з секундами)", formatTimeWithSeconds, searchable = false))
        items.add(uCheck(ChatItem.SHOW_ID_DC, "Показувати ID та DC у профілях", showIdAndDc != 0, searchable = false))
        items.add(uCheck(ChatItem.NO_ROUNDING, "Точні числа переглядів (без 1.2K)", disableNumberRounding, searchable = false))
        items.add(uCheck(ChatItem.CONFIRM_CALL, "Підтвердження перед дзвінком", NeogramConfig.confirmBeforeCall, searchable = false))
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Мінімалізм та Компоновка"))
        items.add(uCheck(ChatItem.CENTER_TITLE, "Заголовок по центру", centerTitle, searchable = false))
        items.add(uCheck(ChatItem.HIDE_STORIES_BAR, "Приховати панель Історій зверху", hideStories, searchable = false))
        items.add(uCheck(ChatItem.HIDE_FLOATING_BTN, "Приховати плаваючу кнопку олівця", hideFloatingButton, searchable = false))
        items.add(UItem.asShadow("Ще десятки детальних налаштувань (іконки, папки, шрифти, реакції, AI, плагіни) доступні в розділі «База exteraGram» у Neogram Studio."))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > ChatItem.entries.size) return
        NeogramGlassEngine.hapticTap(view)
        when (ChatItem.entries[item.id - 1]) {
            ChatItem.UPLOAD_BOOST -> toggleBooleanSettingAndRefresh(item) { uploadSpeedBoost = it }
            ChatItem.ALWAYS_HD -> toggleBooleanSettingAndRefresh(item) { alwaysSendInHD = it }
            ChatItem.ADBLOCK -> toggleBooleanSettingAndRefresh(item) {
                enableAdBlock = it
                NeogramConfig.hideSponsoredMessages = it
            }
            ChatItem.HIDE_PHONE -> {
                toggleBooleanSettingAndRefresh(item) { hidePhoneNumber = it }
                parentLayout?.rebuildFragments(0)
            }
            ChatItem.EXACT_SECONDS -> {
                toggleBooleanSettingAndRefresh(item) { formatTimeWithSeconds = it }
                parentLayout?.rebuildFragments(0)
            }
            ChatItem.SHOW_ID_DC -> toggleBooleanSettingAndRefresh(item) { showIdAndDc = if (it) 1 else 0 }
            ChatItem.NO_ROUNDING -> toggleBooleanSettingAndRefresh(item) { disableNumberRounding = it }
            ChatItem.CONFIRM_CALL -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.confirmBeforeCall = it }
            ChatItem.CENTER_TITLE -> {
                toggleBooleanSettingAndRefresh(item) { centerTitle = it }
                parentLayout?.rebuildFragments(0)
            }
            ChatItem.HIDE_STORIES_BAR -> {
                toggleBooleanSettingAndRefresh(item) { hideStories = it }
                parentLayout?.rebuildFragments(0)
            }
            ChatItem.HIDE_FLOATING_BTN -> {
                toggleBooleanSettingAndRefresh(item) { hideFloatingButton = it }
                parentLayout?.rebuildFragments(0)
            }
            ChatItem.DOWNLOAD_BOOST -> Unit
        }
    }
}
