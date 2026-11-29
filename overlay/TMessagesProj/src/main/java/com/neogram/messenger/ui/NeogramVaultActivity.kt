package com.neogram.messenger.ui

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramHistoryDB
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Date
import java.util.Locale

/**
 * Neogram Anti-Delete & Message History Vault.
 */
class NeogramVaultActivity : BasePreferencesActivity() {

    enum class VaultItem {
        ANTI_DELETE,
        ANTI_DELETE_CHANNELS,
        SHOW_BADGE,
        BADGE_STYLE,
        SAVE_EDIT_HISTORY,
        ALLOW_SCREENSHOTS,
        BYPASS_NO_FORWARDS,
        SAVE_VIEW_ONCE,
        CLEAR_VAULT;

        val id: Int = ordinal + 1
    }

    private var recentDeleted: List<NeogramHistoryDB.DeletedRecord> = emptyList()
    private val dateFmt = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault())

    override fun getTitle(): String = "Антивидалення та Сховище"

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("Збереження видалених соо"))
        items.add(
            uCheck(
                VaultItem.ANTI_DELETE,
                "Антивидалення повідомлень",
                NeogramConfig.antiDeleteEnabled,
                subtext = "Повідомлення, видалені співрозмовником, залишаються на твоєму OnePlus 12",
                icon = R.drawable.msg_delete,
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.ANTI_DELETE_CHANNELS,
                "Антивидалення в групах та каналах",
                NeogramConfig.antiDeleteChannels,
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.SHOW_BADGE,
                "Показувати мітку «видалено» біля часу",
                NeogramConfig.antiDeleteShowBadge,
                searchable = false
            )
        )
        items.add(
            uButton(
                VaultItem.BADGE_STYLE,
                "Стиль мітки видаленого соо",
                value = NeogramConfig.getDeletedBadgeLabel(),
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.SAVE_EDIT_HISTORY,
                "Зберігати історію редагувань",
                NeogramConfig.saveEditHistory,
                subtext = "Архівує попередні тексти повідомлень перед кожним редагуванням",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Зняття обмежень Telegram"))
        items.add(
            uCheck(
                VaultItem.ALLOW_SCREENSHOTS,
                "Дозволити скріншоти та запис екрана",
                NeogramConfig.allowScreenshots,
                subtext = "Знімає FLAG_SECURE у закритих каналах та секретних чатах",
                icon = R.drawable.msg_gallery,
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.BYPASS_NO_FORWARDS,
                "Копіювання та збереження із закритих чатів",
                NeogramConfig.bypassNoForwards,
                subtext = "Обхід заборони пересилання та копіювання контенту",
                icon = R.drawable.msg_forward,
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.SAVE_VIEW_ONCE,
                "Збереження одноразових фото/відео",
                NeogramConfig.saveViewOnceMedia,
                subtext = "Повторний перегляд та збереження медіа з таймером",
                icon = R.drawable.msg_gallery,
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        recentDeleted = NeogramHistoryDB.getRecentDeleted(30)
        val stats = NeogramHistoryDB.getStats()
        items.add(UItem.asHeader("Останні збережені видалені (${stats.first} всього)"))
        if (recentDeleted.isEmpty()) {
            items.add(UItem.asShadow("Поки що немає перехоплених видалених повідомлень. Як тільки хтось видалить соо — воно з'явиться тут і залишиться в чаті з міткою."))
        } else {
            recentDeleted.forEachIndexed { idx, rec ->
                val preview = rec.textPreview.ifBlank { "[Медіа або повідомлення #${rec.msgId}]" }
                val sub = "Чат ${rec.dialogId} · ${dateFmt.format(Date(rec.deletedAt))}"
                items.add(
                    uButton(
                        id = 1000 + idx,
                        text = preview.take(70),
                        subtext = sub,
                        icon = R.drawable.msg_delete,
                        searchable = false
                    )
                )
            }
            items.add(
                uButton(
                    VaultItem.CLEAR_VAULT,
                    "Очистити локальне сховище історії",
                    icon = R.drawable.msg_clear,
                    red = true,
                    searchable = false
                )
            )
            items.add(UItem.asShadow("Натисни на будь-який запис, щоб скопіювати збережений текст."))
        }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        NeogramGlassEngine.hapticTap(view)
        if (item.id >= 1000) {
            val idx = item.id - 1000
            recentDeleted.getOrNull(idx)?.let { rec ->
                val text = rec.textPreview.ifBlank { "Message #${rec.msgId} in dialog ${rec.dialogId}" }
                AndroidUtilities.addToClipboard(text)
                BulletinFactory.of(this).createCopyBulletin("Текст скопійовано!").show()
            }
            return
        }
        if (item.id <= 0 || item.id > VaultItem.entries.size) return
        when (VaultItem.entries[item.id - 1]) {
            VaultItem.ANTI_DELETE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.antiDeleteEnabled = it }
            VaultItem.ANTI_DELETE_CHANNELS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.antiDeleteChannels = it }
            VaultItem.SHOW_BADGE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.antiDeleteShowBadge = it }
            VaultItem.BADGE_STYLE -> {
                showListDialog(item, NeogramConfig.BADGE_STYLE_NAMES, "Стиль мітки", NeogramConfig.antiDeleteBadgeStyle) { i ->
                    NeogramConfig.antiDeleteBadgeStyle = i
                    parentLayout?.rebuildFragments(0)
                }
            }
            VaultItem.SAVE_EDIT_HISTORY -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.saveEditHistory = it }
            VaultItem.ALLOW_SCREENSHOTS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.allowScreenshots = it }
            VaultItem.BYPASS_NO_FORWARDS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.bypassNoForwards = it }
            VaultItem.SAVE_VIEW_ONCE -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.saveViewOnceMedia = it }
            VaultItem.CLEAR_VAULT -> {
                AlertDialog.Builder(context, resourceProvider)
                    .setTitle("Очистити сховище?")
                    .setMessage("Видалити всі збережені логи видалених та редагованих повідомлень?")
                    .setPositiveButton("Очистити") { _, _ ->
                        NeogramHistoryDB.clearVault()
                        listView.adapter?.update(true)
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Сховище очищено").show()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
            }
        }
    }
}
