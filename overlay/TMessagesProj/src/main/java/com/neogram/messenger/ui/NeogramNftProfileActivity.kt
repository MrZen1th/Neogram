package com.neogram.messenger.ui

import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramLocalPremium
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram v7 Local Telegram Premium & Real Telegram NFT Collectible Profile Studio.
 * 100% local & visual-only (visible strictly to you). Supports curated real NFTs + ANY live t.me/nft/... link!
 */
class NeogramNftProfileActivity : BasePreferencesActivity() {

    enum class NftItem {
        LOCAL_PREMIUM,
        CUSTOM_NFT_LINK,
        CLEAR_NFT;

        val id: Int = ordinal + 1
    }

    companion object {
        private const val ID_NFT_BASE = 100
    }

    override fun getTitle(): String = "Локальний Premium та NFT"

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

        val activeTitle = if (NeogramLocalPremium.hasLocalNft()) NeogramConfig.localNftTitle else "Не обрано"
        items.add(UItem.asHeader("Справжня Telegram NFT на твій профіль"))
        items.add(
            uButton(
                NftItem.CUSTOM_NFT_LINK,
                "Додати будь-яку NFT (t.me/nft/...)",
                icon = R.drawable.msg_link,
                value = "Посилання",
                subtext = "Підтримує всі існуючі й нові майбутні NFT Telegram · Активна: $activeTitle",
                searchable = false
            )
        )
        if (NeogramLocalPremium.hasLocalNft()) {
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
        items.add(UItem.asShadow("Або обери будь-яку з популярних оригінальних колекцій Telegram нижче — модель, фон і патерн підвантажаться напряму з Telegram:"))

        items.add(UItem.asHeader("Оригінальні колекції Telegram NFT"))
        NeogramLocalPremium.CURATED_NFTS.forEachIndexed { idx, preset ->
            val selected = NeogramConfig.localNftSlug.equals(preset.slug, ignoreCase = true)
            val btn = UItem.asButton(
                ID_NFT_BASE + idx,
                R.drawable.msg_gift_premium,
                preset.label,
                if (selected) "Активна ✓" else "Обрати"
            )
            btn.subtext = "t.me/nft/${preset.slug}"
            items.add(btn)
        }
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        NeogramGlassEngine.hapticTap(view)
        when {
            item.id == NftItem.LOCAL_PREMIUM.id -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramConfig.localPremiumEnabled = it
                    NeogramLocalPremium.refreshSelfProfile(currentAccount)
                }
            }
            item.id == NftItem.CUSTOM_NFT_LINK.id -> showCustomNftDialog()
            item.id == NftItem.CLEAR_NFT.id -> {
                NeogramLocalPremium.clearLocalNft(currentAccount)
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Локальну NFT знято").show()
            }
            item.id >= ID_NFT_BASE -> {
                val idx = item.id - ID_NFT_BASE
                if (idx in NeogramLocalPremium.CURATED_NFTS.indices) {
                    val preset = NeogramLocalPremium.CURATED_NFTS[idx]
                    equipSlug(preset.slug)
                }
            }
        }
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
            addView(
                input,
                LayoutHelper.createFrame(
                    LayoutHelper.MATCH_PARENT,
                    LayoutHelper.WRAP_CONTENT,
                    Gravity.FILL_HORIZONTAL,
                    20f,
                    8f,
                    20f,
                    4f
                )
            )
        }
        AlertDialog.Builder(ctx, resourceProvider)
            .setTitle("Будь-яка Telegram NFT")
            .setMessage("Встав посилання виду t.me/nft/Назва-Номер (працюють навіть найновіші NFT, які щойно вийшли в Telegram):")
            .setView(box)
            .setPositiveButton("Застосувати") { _, _ ->
                equipSlug(input.text.toString())
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun equipSlug(slugOrUrl: String) {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.info, "Завантажуємо офіційну NFT...").show()
        NeogramLocalPremium.fetchAndEquipNft(currentAccount, slugOrUrl) { ok, msg ->
            listView.adapter?.update(true)
            if (ok) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, msg).show()
            } else {
                BulletinFactory.of(this).createErrorBulletin(msg).show()
            }
        }
    }
}
