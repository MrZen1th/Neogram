package com.neogram.messenger.ui

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGhostController
import com.neogram.messenger.NeogramGlassEngine
import org.telegram.messenger.R
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram Ghost Mode Studio — full MTProto-level stealth controls.
 */
class NeogramGhostActivity : BasePreferencesActivity() {

    enum class GhostItem {
        MASTER_GHOST,
        HIDE_READ,
        HIDE_STORIES,
        HIDE_TYPING,
        HIDE_ONLINE,
        MARK_READ_ON_SEND,
        AUTO_OFFLINE_AFTER_SEND,
        ALWAYS_HIDE_TYPING,
        ALWAYS_OFFLINE,
        SEND_OFFLINE_NOW;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = "Режим Привида (Ghost)"

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("Головний перемикач"))
        items.add(
            uCheck(
                GhostItem.MASTER_GHOST,
                "Увімкнути Режим Привида",
                NeogramConfig.ghostModeEnabled,
                subtext = "Активує всі обрані нижче фільтри невидимості на рівні MTProto",
                icon = R.drawable.msg_secret,
                searchable = false
            )
        )
        items.add(UItem.asShadow("У Режимі Привида ти можеш спокійно читати будь-які чати, дивитися сторіс і ніхто не побачить твою активність."))

        items.add(UItem.asHeader("Що приховувати в Режимі Привида"))
        items.add(
            uCheck(
                GhostItem.HIDE_READ,
                "Не надсилати прочитання повідомлень",
                NeogramConfig.ghostHideRead,
                subtext = "Блокує readHistory, readMessageContents та галочки прочитання",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.HIDE_STORIES,
                "Анонімний перегляд Історій (Stories)",
                NeogramConfig.ghostHideStories,
                subtext = "Автор не побачить тебе в списку переглядів",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.HIDE_TYPING,
                "Приховати «друкує...» / «записує голосове...»",
                NeogramConfig.ghostHideTyping,
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.HIDE_ONLINE,
                "Не показувати статус «в мережі»",
                NeogramConfig.ghostHideOnline,
                subtext = "Автоматично підміняє статус на offline",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Розумна автоматизація"))
        items.add(
            uCheck(
                GhostItem.MARK_READ_ON_SEND,
                "Позначати чат прочитаним при відповіді",
                NeogramConfig.ghostMarkReadOnSend,
                subtext = "Як тільки ти відповів у чат — галочка прочитання природно оновиться",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.AUTO_OFFLINE_AFTER_SEND,
                "Одразу йти в офлайн після відправки",
                NeogramConfig.ghostAutoOfflineAfterSend,
                subtext = "Через 0.8 сек після твого повідомлення надсилає статус offline",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Постійні правила (навіть без Ghost Mode)"))
        items.add(
            uCheck(
                GhostItem.ALWAYS_HIDE_TYPING,
                "Завжди приховувати «друкує...»",
                NeogramConfig.ghostAlwaysHideTyping,
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.ALWAYS_OFFLINE,
                "Завжди приховувати онлайн",
                NeogramConfig.ghostAlwaysOffline,
                searchable = false
            )
        )
        items.add(
            uButton(
                GhostItem.SEND_OFFLINE_NOW,
                "Примусово піти в офлайн зараз",
                icon = R.drawable.msg_stealth_25min,
                accent = true,
                searchable = false
            )
        )
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > GhostItem.entries.size) return
        NeogramGlassEngine.hapticTap(view)
        when (GhostItem.entries[item.id - 1]) {
            GhostItem.MASTER_GHOST -> {
                val enabled = NeogramGhostController.toggleGhostMode(currentAccount)
                item.setChecked(enabled)
                listView.adapter?.update(true)
            }
            GhostItem.HIDE_READ -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostHideRead = it }
            GhostItem.HIDE_STORIES -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostHideStories = it }
            GhostItem.HIDE_TYPING -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostHideTyping = it }
            GhostItem.HIDE_ONLINE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostHideOnline = it }
            GhostItem.MARK_READ_ON_SEND -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostMarkReadOnSend = it }
            GhostItem.AUTO_OFFLINE_AFTER_SEND -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostAutoOfflineAfterSend = it }
            GhostItem.ALWAYS_HIDE_TYPING -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostAlwaysHideTyping = it }
            GhostItem.ALWAYS_OFFLINE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostAlwaysOffline = it }
            GhostItem.SEND_OFFLINE_NOW -> {
                NeogramGhostController.sendOfflineNow(currentAccount)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Статус offline надіслано на сервер!").show()
            }
        }
    }
}
