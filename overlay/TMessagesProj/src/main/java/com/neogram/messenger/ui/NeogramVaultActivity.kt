package com.neogram.messenger.ui

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramHistoryDB
import com.neogram.messenger.NeogramVaultGroup
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Date
import java.util.Locale

/**
 * Neogram v8 Anti-Delete, Private Forum/Topics Vault Group & Message History Vault.
 */
class NeogramVaultActivity : BasePreferencesActivity() {

    enum class VaultItem {
        // Private Forum/Topics Vault Group (default ID: 5874981276)
        VAULT_GROUP_ENABLED,
        VAULT_GROUP_ID,
        VAULT_GROUP_BY_FOLDERS,
        VAULT_GROUP_GROUPS,
        VAULT_GROUP_DMS,
        VAULT_GROUP_CHANNELS,
        VAULT_GROUP_SYNC_NOW,
        // Local Anti-Delete & Restrictions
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
        // 1. PRIVATE FORUM/TOPICS VAULT GROUP
        items.add(UItem.asHeader("Приватна група-сховище з гілками"))
        items.add(
            uCheck(
                VaultItem.VAULT_GROUP_ENABLED,
                "Авто-архів видалених у приватну групу",
                NeogramConfig.vaultGroupEnabled,
                subtext = "Автоматично пересилає видалені повідомлення у відповідні гілки (Теми) твоєї групи",
                icon = R.drawable.msg_archive,
                searchable = false
            )
        )
        items.add(
            uButton(
                VaultItem.VAULT_GROUP_ID,
                "ID приватної групи з гілками",
                icon = R.drawable.msg_groups,
                value = NeogramConfig.vaultGroupId.toString(),
                subtext = "Натисни, щоб змінити ID групи-сховища",
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.VAULT_GROUP_BY_FOLDERS,
                "Сортувати по гілках твоїх папок",
                NeogramConfig.vaultGroupByFolders,
                subtext = "Створює гілки за назвами твоїх папок Telegram (ЛС, Особисті, Plugins тощо)",
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.VAULT_GROUP_DMS,
                "Зберігати з особистих чатів (ЛС)",
                NeogramConfig.vaultGroupSaveDMs,
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.VAULT_GROUP_GROUPS,
                "Зберігати з груп",
                NeogramConfig.vaultGroupSaveGroups,
                searchable = false
            )
        )
        items.add(
            uCheck(
                VaultItem.VAULT_GROUP_CHANNELS,
                "Зберігати з каналів",
                NeogramConfig.vaultGroupSaveChannels,
                searchable = false
            )
        )
        items.add(
            uButton(
                VaultItem.VAULT_GROUP_SYNC_NOW,
                "Створити гілки папок зараз / Тест",
                icon = R.drawable.msg_folders,
                accent = true,
                subtext = "Сканує всі твої папки Telegram і створює відповідні гілки у групі ${NeogramConfig.vaultGroupId}",
                searchable = false
            )
        )
        items.add(UItem.asShadow("У кожній гілці зберігається назва чату, ім'я відправника, час, тип медіа та повний текст видаленого повідомлення."))

        // 2. LOCAL ANTI-DELETE
        items.add(UItem.asHeader("Локальне антивидалення в чатах"))
        items.add(
            uCheck(
                VaultItem.ANTI_DELETE,
                "Антивидалення повідомлень",
                NeogramConfig.antiDeleteEnabled,
                subtext = "Видалені співрозмовником соо залишаються прямо в чаті (свої видалення працюють!)",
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

        // 3. RESTRICTIONS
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
        val voLabel = when (NeogramConfig.viewOnceMode) {
            0 -> "Не зберігати"
            1 -> "Фантомне"
            else -> "Завжди"
        }
        items.add(
            uButton(
                VaultItem.SAVE_VIEW_ONCE,
                "Одноразові фото, відео та кружечки",
                icon = R.drawable.msg_gallery,
                value = voLabel,
                subtext = "0. Не зберігати · 1. Фантомне (для інших відкрите, але збережене в чаті) · 2. Завжди зберігати",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        // 4. LOCAL VAULT LOG (with real chat/user names!)
        recentDeleted = NeogramHistoryDB.getRecentDeleted(30)
        val stats = NeogramHistoryDB.getStats()
        val mc = MessagesController.getInstance(currentAccount)
        items.add(UItem.asHeader("Останні збережені видалені (${stats.first} всього)"))
        if (recentDeleted.isEmpty()) {
            items.add(UItem.asShadow("Поки що немає перехоплених видалених повідомлень. Як тільки хтось видалить соо — воно з'явиться тут, у твоїй групі-сховищі та залишиться в чаті з міткою."))
        } else {
            recentDeleted.forEachIndexed { idx, rec ->
                val preview = rec.textPreview.ifBlank { "[Медіа або повідомлення #${rec.msgId}]" }
                val chatTitle = NeogramVaultGroup.resolveChatOrUserTitle(mc, rec.dialogId)
                val sub = "$chatTitle · ${dateFmt.format(Date(rec.deletedAt))}"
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
                    "Очистити локальний лог історії",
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
            VaultItem.VAULT_GROUP_ENABLED -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.vaultGroupEnabled = it }
            VaultItem.VAULT_GROUP_ID -> showEditGroupIdDialog()
            VaultItem.VAULT_GROUP_BY_FOLDERS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.vaultGroupByFolders = it }
            VaultItem.VAULT_GROUP_GROUPS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.vaultGroupSaveGroups = it }
            VaultItem.VAULT_GROUP_DMS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.vaultGroupSaveDMs = it }
            VaultItem.VAULT_GROUP_CHANNELS -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.vaultGroupSaveChannels = it }
            VaultItem.VAULT_GROUP_SYNC_NOW -> {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.info, "Синхронізуємо гілки папок у групі...").show()
                NeogramVaultGroup.syncAllFolderTopicsNow(currentAccount) { ok, msg ->
                    if (ok) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, msg).show()
                    } else {
                        BulletinFactory.of(this).createErrorBulletin(msg).show()
                    }
                }
            }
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
            VaultItem.SAVE_VIEW_ONCE -> {
                showListDialog(
                    item,
                    NeogramConfig.VIEW_ONCE_MODE_NAMES,
                    "Режим одноразових медіа",
                    NeogramConfig.viewOnceMode
                ) { idx ->
                    NeogramConfig.viewOnceMode = idx
                    listView.adapter?.update(true)
                    BulletinFactory.of(this).createSimpleBulletin(
                        R.raw.done,
                        NeogramConfig.VIEW_ONCE_MODE_NAMES[idx]
                    ).show()
                }
            }
            VaultItem.CLEAR_VAULT -> {
                AlertDialog.Builder(context, resourceProvider)
                    .setTitle("Очистити локальний лог?")
                    .setMessage("Видалити всі локальні логи видалених та редагованих повідомлень? (Повідомлення у твоїй приватній групі залишаться!)")
                    .setPositiveButton("Очистити") { _, _ ->
                        NeogramHistoryDB.clearVault()
                        listView.adapter?.update(true)
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Локальний лог очищено").show()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
            }
        }
    }

    private fun showEditGroupIdDialog() {
        val ctx = context ?: return
        val input = EditText(ctx).apply {
            hint = "5874981276"
            setText(NeogramConfig.vaultGroupId.toString())
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider))
            setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, resourceProvider))
            setSingleLine(true)
        }
        val box = FrameLayout(ctx).apply {
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.FILL_HORIZONTAL
            ).apply {
                setMargins(dp(20f), dp(8f), dp(20f), dp(4f))
            }
            addView(input, lp)
        }
        AlertDialog.Builder(ctx, resourceProvider)
            .setTitle("ID приватної групи-сховища")
            .setMessage("Введи ID своєї приватної супергрупи з увімкненими Темами (Гілками):")
            .setView(box)
            .setPositiveButton("Зберегти") { _, _ ->
                val parsed = input.text.toString().trim().toLongOrNull()
                if (parsed != null && parsed != 0L) {
                    NeogramConfig.vaultGroupId = parsed
                    NeogramConfig.clearCachedTopics()
                    listView.adapter?.update(true)
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "ID групи збережено: $parsed").show()
                }
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }
}
