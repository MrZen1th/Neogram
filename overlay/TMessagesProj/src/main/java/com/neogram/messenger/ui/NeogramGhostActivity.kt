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
                "Вимкнено (Звичайний режим)",
                cur == NeogramGhostController.MODE_OFF,
                subtext = "Стандартна поведінка Telegram",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.MODE_LIGHT,
                "1. Легкий (До відповіді або реакції)",
                cur == NeogramGhostController.MODE_LIGHT,
                subtext = "Коли заходиш у чат і читаєш — НЕ пише прочитано. Щойно поставиш реакцію або відповіси — чат природно позначиться прочитаним",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.MODE_STRICT,
                "2. Суворий (Не читати навіть після відповіді)",
                cur == NeogramGhostController.MODE_STRICT,
                subtext = "Навіть коли ти поставив реакцію чи написав повідомлення — співрозмовнику ВСЕ ОДНО НЕ пише «прочитано», набір і Stories приховані",
                searchable = false
            )
        )
        items.add(
            uCheck(
                GhostItem.MODE_TOTAL,
                "3. Абсолютний Привид (Повна невидимість)",
                cur == NeogramGhostController.MODE_TOTAL,
                subtext = "100% блокування: ніколи не пише прочитано, ніколи не пише «в мережі», ніколи не пише «друкує» і не світить Stories при будь-яких взаємодіях",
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
