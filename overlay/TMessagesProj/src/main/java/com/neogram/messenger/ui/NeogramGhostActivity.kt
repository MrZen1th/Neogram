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
 * Neogram v7 — 3-Mode Ghost Mode Control Center (100% MTProto-enforced in ConnectionsManager).
 */
class NeogramGhostActivity : BasePreferencesActivity() {

    enum class GhostItem {
        MODE_OFF,
        MODE_LIGHT,
        MODE_STRICT,
        MODE_TOTAL,
        ALWAYS_HIDE_TYPING,
        ALWAYS_OFFLINE,
        SEND_OFFLINE_NOW;

        val id: Int = ordinal + 1
    }

    override fun getTitle(): String = "Режим Привида (3 режими)"

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val cur = NeogramConfig.effectiveGhostModeLevel()
        items.add(UItem.asHeader("Обери рівень невидимості"))
        items.add(
            uCheck(
                GhostItem.MODE_OFF,
                "Вимкнено (100% Звичайний Telegram)",
                cur == NeogramGhostController.MODE_OFF,
                subtext = "Стандартна поведінка: миттєво пише «в мережі», «прочитано» та показує реакції в ту ж секунду",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.MODE_LIGHT,
                "1. Привид: Читання",
                cur == NeogramGhostController.MODE_LIGHT,
                subtext = "Поки просто читаєш чат чи Stories — НЕ видно прочитання. Щойно поставиш реакцію або напишеш — чат позначиться прочитаним",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.MODE_STRICT,
                "2. Привид: Читання + Реакції",
                cur == NeogramGhostController.MODE_STRICT,
                subtext = "Не видно, коли ти просто читаєш І коли ставиш реакції (онлайн та прочитання приховані!). Якщо напишеш повідомлення — чат позначиться прочитаним",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.MODE_TOTAL,
                "3. Абсолютний Привид (Навіть коли пишеш)",
                cur == NeogramGhostController.MODE_TOTAL,
                subtext = "Повна невидимість: навіть коли читаєш, ставиш реакції АБО пишеш повідомлення — НЕ показує «прочитано», «в мережі» та «друкує»",
                searchable = false
            )
        )
        items.add(UItem.asShadow("Усі 3 режими працюють на рівні протоколу ConnectionsManager — жоден пакет прочитання чи статусу не просочиться на сервер."))

        items.add(UItem.asHeader("Постійні фільтри (навіть коли Привид вимкнений)"))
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
                "Завжди приховувати «в мережі»",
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
            GhostItem.MODE_OFF -> selectMode(NeogramGhostController.MODE_OFF)
            GhostItem.MODE_LIGHT -> selectMode(NeogramGhostController.MODE_LIGHT)
            GhostItem.MODE_STRICT -> selectMode(NeogramGhostController.MODE_STRICT)
            GhostItem.MODE_TOTAL -> selectMode(NeogramGhostController.MODE_TOTAL)
            GhostItem.ALWAYS_HIDE_TYPING -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostAlwaysHideTyping = it }
            GhostItem.ALWAYS_OFFLINE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.ghostAlwaysOffline = it }
            GhostItem.SEND_OFFLINE_NOW -> {
                NeogramGhostController.sendOfflineNow(currentAccount)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Статус offline надіслано на сервер!").show()
            }
        }
    }

    private fun selectMode(mode: Int) {
        NeogramGhostController.setGhostModeLevel(currentAccount, mode)
        listView.adapter?.update(true)
        BulletinFactory.of(this).createSimpleBulletin(
            R.raw.done,
            NeogramGhostController.GHOST_MODE_NAMES[mode]
        ).show()
    }
}
