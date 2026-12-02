package com.neogram.messenger.ui

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramLocalPremium
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram v9 Official Telegram NFT Marketplace & Model/Backdrop/Pattern Customizer Hub!
 *  - Launches Telegram's REAL official `GiftSheet` Marketplace (ALL 100+ official Telegram gifts & Resale Market!)
 *  - Opens Telegram's REAL official `StarGiftPreviewSheet` (full animated 3D Model + Backdrop/Rarity + Pattern/Візерунок editor!)
 *  - Live-fetches ALL official Telegram collectible collections directly from Telegram's servers (`getStarGifts`)!
 *  - Inside ANY official Telegram `StarGiftSheet` (⋮ menu) or `StarGiftPreviewSheet` ("✦ На профіль" button),
 *    tap once to equip that exact NFT + custom Model/Backdrop/Pattern locally on your profile!
 */
class NeogramNftProfileActivity : BasePreferencesActivity() {

    enum class NftItem {
        LOCAL_PREMIUM,
        OPEN_OFFICIAL_MARKET,
        OPEN_PREVIEW_EDITOR,
        CUSTOM_NFT_LINK,
        CUSTOM_BACKDROP,
        CUSTOM_NUMBER,
        CLEAR_NFT;

        val id: Int = ordinal + 1
    }

    companion object {
        private const val ID_COLLECTION_BASE = 200
    }

    private var liveCollections: List<NeogramLocalPremium.OfficialCollection> = emptyList()
    private var loadingCollections = false

    override fun getTitle(): String = "Офіційний маркет NFT та Premium"

    override fun createView(context: Context): View {
        val v = super.createView(context)
        loadLiveCollections()
        return v
    }

    private fun loadLiveCollections() {
        if (loadingCollections) return
        loadingCollections = true
        NeogramLocalPremium.fetchAllOfficialNftCollections(currentAccount) { list ->
            loadingCollections = false
            liveCollections = list
            listView?.adapter?.update(true)
        }
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asHeader("Локальний Telegram Premium"))
        items.add(
            uCheck(
                NftItem.LOCAL_PREMIUM,
                "Увімкнути локальний Premium",
                NeogramConfig.localPremiumEnabled,
                subtext = "Візуальна зірочка Premium та оформлення профілю — видно тільки тобі",
                icon = R.drawable.msg_gift_premium,
                searchable = false
            )
        )
        items.add(UItem.asShadow("Усі зміни локальні — сервери Telegram не змінюються, усе повністю безпечно й легально."))

        val hasNft = NeogramLocalPremium.hasLocalNft()
        val activeTitle = if (hasNft) NeogramConfig.localNftTitle else "Не обрано"

        items.add(UItem.asHeader("Оригінальний маркет Telegram NFT"))
        items.add(
            uButton(
                NftItem.OPEN_OFFICIAL_MARKET,
                "Відкрити оригінальний маркет Telegram (Усі NFT)",
                icon = R.drawable.msg_gift_premium,
                accent = true,
                value = "Відкрити",
                subtext = "Повноцінний маркет Telegram з усіма колекціями та Resale. У будь-якій NFT натисни ⋮ → «Поставити на профіль» або «Налаштувати»!",
                searchable = false
            )
        )
        if (hasNft && NeogramConfig.localNftGiftId != 0L) {
            items.add(
                uButton(
                    NftItem.OPEN_PREVIEW_EDITOR,
                    "Редактор Модель / Фон / Візерунок (Оригінал)",
                    icon = R.drawable.msg_palette,
                    accent = true,
                    value = "Налаштувати",
                    subtext = "Відкриває оригінальний 3D-редактор Telegram для «$activeTitle» з усіма моделями, фонами, рідкістю та візерунками!",
                    searchable = false
                )
            )
        }
        items.add(
            uButton(
                NftItem.CUSTOM_NFT_LINK,
                "Будь-яка NFT за посиланням (t.me/nft/...)",
                icon = R.drawable.msg_link,
                value = "Додати",
                subtext = "Активна: $activeTitle",
                searchable = false
            )
        )
        if (hasNft) {
            items.add(
                uButton(
                    NftItem.CUSTOM_BACKDROP,
                    "Швидка зміна фону / рідкості (16 фонів)",
                    icon = R.drawable.msg_palette,
                    value = "Обрати",
                    searchable = false
                )
            )
            items.add(
                uButton(
                    NftItem.CUSTOM_NUMBER,
                    "Змінити номер колекційного NFT (#)",
                    icon = R.drawable.msg_edit,
                    value = "#${activeTitle.substringAfter("#", "1")}",
                    searchable = false
                )
            )
            items.add(
                uButton(
                    NftItem.CLEAR_NFT,
                    "Зняти локальну NFT ($activeTitle)",
                    icon = R.drawable.msg_delete,
                    red = true,
                    searchable = false
                )
            )
        }
        items.add(UItem.asShadow("Натисни на будь-яку колекцію нижче — відкриється оригінальний 3D-конструктор Telegram, де можна обрати будь-яку модель, фон, рідкість і візерунок (графіті) та натиснути «✦ На профіль»:"))

        items.add(UItem.asHeader("Усі колекції Telegram NFT (${liveCollections.size} з сервера)"))
        if (liveCollections.isEmpty()) {
            items.add(UItem.asShadow(if (loadingCollections) "Завантажуємо повний список колекцій напряму з серверів Telegram..." else "Відкрий оригінальний маркет вище, щоб переглянути всі NFT."))
        } else {
            liveCollections.forEachIndexed { idx, col ->
                val btn = UItem.asButton(
                    ID_COLLECTION_BASE + idx,
                    R.drawable.msg_gift_premium,
                    col.title,
                    "3D-Редактор"
                )
                btn.subtext = if (col.resaleCount > 0) "Колекційна NFT · ${col.resaleCount} на маркеті" else "Оригінальна колекція Telegram"
                items.add(btn)
            }
        }
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        NeogramGlassEngine.hapticTap(view)
        if (item.id >= ID_COLLECTION_BASE) {
            val idx = item.id - ID_COLLECTION_BASE
            liveCollections.getOrNull(idx)?.let { col ->
                openPreviewForCollection(col.giftId, col.title)
            }
            return
        }
        when (item.id) {
            NftItem.LOCAL_PREMIUM.id -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramLocalPremium.setLocalPremium(currentAccount, it)
                }
            }
            NftItem.OPEN_OFFICIAL_MARKET.id -> {
                if (!NeogramLocalPremium.openOfficialTelegramGiftMarket(context, currentAccount)) {
                    BulletinFactory.of(this).createErrorBulletin("Не вдалося відкрити маркет Telegram").show()
                }
            }
            NftItem.OPEN_PREVIEW_EDITOR.id -> {
                openPreviewForCollection(
                    NeogramConfig.localNftGiftId,
                    NeogramConfig.localNftTitle.substringBefore(" #")
                )
            }
            NftItem.CUSTOM_NFT_LINK.id -> showCustomNftDialog()
            NftItem.CUSTOM_BACKDROP.id -> showBackdropPickerDialog()
            NftItem.CUSTOM_NUMBER.id -> showCustomNumberDialog()
            NftItem.CLEAR_NFT.id -> {
                NeogramLocalPremium.clearLocalNft(currentAccount)
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Локальну NFT знято").show()
            }
        }
    }

    private fun openPreviewForCollection(giftId: Long, title: String) {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.info, "Завантажуємо 3D-редактор «$title»...").show()
        NeogramLocalPremium.openOfficialPreviewEditor(context, resourceProvider, currentAccount, giftId, title) { err ->
            BulletinFactory.of(this).createErrorBulletin(err).show()
        }
    }

    private fun showBackdropPickerDialog() {
        val ctx = context ?: return
        val labels = NeogramLocalPremium.BACKDROP_PRESETS.map { "${it.name}  (${it.rarity})" }.toTypedArray<CharSequence>()
        AlertDialog.Builder(ctx, resourceProvider)
            .setTitle("Фон і рідкість NFT")
            .setItems(labels) { _, which ->
                val preset = NeogramLocalPremium.BACKDROP_PRESETS[which]
                NeogramLocalPremium.applyCustomBackdrop(currentAccount, preset)
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Фон змінено: ${preset.name} (${preset.rarity})").show()
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun showCustomNumberDialog() {
        val ctx = context ?: return
        val input = EditText(ctx).apply {
            hint = "Наприклад: 1, 7, 777"
            inputType = InputType.TYPE_CLASS_NUMBER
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
            .setTitle("Номер NFT (#)")
            .setMessage("Введи бажаний номер для твоєї локальної NFT (наприклад 1 або 777):")
            .setView(box)
            .setPositiveButton("Застосувати") { _, _ ->
                val num = input.text.toString().trim().toIntOrNull()
                if (num != null && num > 0) {
                    NeogramLocalPremium.applyCustomNumber(currentAccount, num)
                    listView.adapter?.update(true)
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Номер оновлено: #$num").show()
                }
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun showCustomNftDialog() {
        val ctx = context ?: return
        val input = EditText(ctx).apply {
            hint = "https://t.me/nft/PlushPepe-1 або DurovsCap-7"
            setText(NeogramConfig.localNftSlug)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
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
            .setTitle("Будь-яка Telegram NFT")
            .setMessage("Встав посилання виду t.me/nft/Назва-Номер (працюють навіть найновіші NFT):")
            .setView(box)
            .setPositiveButton("Застосувати") { _, _ ->
                BulletinFactory.of(this).createSimpleBulletin(R.raw.info, "Завантажуємо офіційну NFT...").show()
                NeogramLocalPremium.fetchAndEquipNft(currentAccount, input.text.toString()) { ok, msg ->
                    listView.adapter?.update(true)
                    if (ok) {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, msg).show()
                    } else {
                        BulletinFactory.of(this).createErrorBulletin(msg).show()
                    }
                }
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }
}
