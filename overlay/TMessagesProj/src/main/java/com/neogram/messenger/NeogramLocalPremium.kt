package com.neogram.messenger

import android.content.Context
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.Vector
import org.telegram.tgnet.tl.TL_stars
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Gifts.GiftSheet
import org.telegram.ui.Stars.StarGiftPreviewSheet

/**
 * Neogram v9 Local Telegram Premium & Official Telegram NFT Marketplace / Customizer Engine!
 *
 * 100% LOCAL & VISUAL ONLY (visible strictly on your own device — never modifies server state!):
 *  - Opens Telegram's REAL official `GiftSheet` Marketplace (ALL official Telegram NFTs & Resale Market!)
 *  - Hooks Telegram's REAL official `StarGiftSheet` (`⋮` menu) AND `StarGiftPreviewSheet` ("✦ На профіль" button)
 *    so you can pick ANY official 3D Model + ANY official Backdrop/Rarity + ANY official Pattern (Візерунок/Графіті)
 *    with Telegram's genuine animated 3D preview and equip it locally in 1 tap!
 *  - Live-fetches ALL official upgradeable collections directly from Telegram's `payments.getStarGifts` RPC!
 *  - Cleanly restores your real server profile when Local Premium or Local NFT is turned off!
 */
object NeogramLocalPremium {

    data class OfficialCollection(
        val giftId: Long,
        val title: String,
        val resaleCount: Long
    )

    data class BackdropPreset(
        val name: String,
        val rarity: String,
        val centerColor: Int,
        val edgeColor: Int,
        val patternColor: Int,
        val textColor: Int
    )

    @JvmField
    val BACKDROP_PRESETS = arrayOf(
        BackdropPreset("Onyx Black", "0.5% · Mythic", 0x2A2F3A, 0x0B0D12, 0x94A3B8, 0xFFFFFF),
        BackdropPreset("Midnight Obsidian", "0.5% · Mythic", 0x1B263B, 0x090D16, 0x60A5FA, 0xFFFFFF),
        BackdropPreset("Sapphire Royal", "1.0% · Ultra", 0x1D4ED8, 0x0F172A, 0x93C5FD, 0xFFFFFF),
        BackdropPreset("Emerald Matrix", "1.0% · Ultra", 0x059669, 0x042F2E, 0x6EE7B7, 0xFFFFFF),
        BackdropPreset("Crimson Ruby", "1.0% · Ultra", 0xBE123C, 0x3B0718, 0xFDA4AF, 0xFFFFFF),
        BackdropPreset("Amethyst Void", "1.2% · Rare", 0x7E22CE, 0x240A47, 0xD8B4FE, 0xFFFFFF),
        BackdropPreset("Solar Gold", "1.0% · Ultra", 0xB45309, 0x3B1A06, 0xFDE68A, 0xFFFFFF),
        BackdropPreset("Cyber Cyan", "1.2% · Rare", 0x0284C7, 0x082F49, 0x7DD3FC, 0xFFFFFF),
        BackdropPreset("Rose Quartz", "1.5% · Rare", 0xDB2777, 0x4A0E2E, 0xF9A8D4, 0xFFFFFF),
        BackdropPreset("Deep Indigo", "1.5% · Rare", 0x4338CA, 0x1E1B4B, 0xA5B4FC, 0xFFFFFF),
        BackdropPreset("Jade Mint", "1.8% · Epic", 0x0D9488, 0x042F2E, 0x5EEAD4, 0xFFFFFF),
        BackdropPreset("Sunset Coral", "1.8% · Epic", 0xEA580C, 0x431407, 0xFDBA74, 0xFFFFFF),
        BackdropPreset("Platinum Silver", "0.8% · Ultra", 0x64748B, 0x1E293B, 0xE2E8F0, 0xFFFFFF),
        BackdropPreset("Electric Violet", "1.2% · Rare", 0x9333EA, 0x2E1065, 0xE9D5FF, 0xFFFFFF),
        BackdropPreset("Blood Velvet", "0.7% · Mythic", 0x991B1B, 0x1F0609, 0xFCA5A5, 0xFFFFFF),
        BackdropPreset("Arctic Ice", "1.5% · Rare", 0x0EA5E9, 0x0C4A6E, 0xBAE6FD, 0xFFFFFF)
    )

    @JvmStatic
    fun parseSlugFromInput(raw: String?): String {
        if (raw == null) return ""
        var s = raw.trim()
        val nftIdx = s.lowercase().indexOf("/nft/")
        if (nftIdx >= 0) {
            s = s.substring(nftIdx + 5)
        }
        s = s.substringBefore("?").substringBefore("#").trim('/')
        return s
    }

    /**
     * Opens Telegram's REAL official Gift / NFT Marketplace (`GiftSheet`) for the user's own account!
     * Shows ALL official Telegram gifts, collectibles, and the full Resale Marketplace.
     */
    @JvmStatic
    fun openOfficialTelegramGiftMarket(context: Context?, currentAccount: Int): Boolean {
        if (context == null) return false
        return try {
            val selfId = UserConfig.getInstance(currentAccount).clientUserId
            if (selfId == 0L) return false
            val sheet = GiftSheet(context, currentAccount, selfId, null)
            sheet.show()
            true
        } catch (t: Throwable) {
            FileLog.e("NeogramLocalPremium.openOfficialTelegramGiftMarket", t)
            false
        }
    }

    /**
     * Opens Telegram's REAL official `StarGiftPreviewSheet` (Model + Backdrop + Pattern/Візерунок customizer)
     * for any Telegram NFT collection `giftId`! Inside the sheet, tap "✦ На профіль" to equip your exact combo!
     */
    @JvmStatic
    fun openOfficialPreviewEditor(
        context: Context?,
        resourcesProvider: Theme.ResourcesProvider?,
        currentAccount: Int,
        giftId: Long,
        collectionTitle: String,
        onError: ((String) -> Unit)? = null
    ) {
        if (context == null || giftId == 0L) {
            onError?.invoke("Спочатку обери будь-яку NFT з маркету Telegram")
            return
        }
        try {
            val req = TL_stars.getStarGiftUpgradePreview().apply {
                this.gift_id = giftId
            }
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { resp, err ->
                AndroidUtilities.runOnUIThread {
                    if (resp is TL_stars.starGiftUpgradePreview && resp.sample_attributes.isNotEmpty()) {
                        try {
                            NeogramConfig.localNftGiftId = giftId
                            val sheet = StarGiftPreviewSheet(
                                context,
                                resourcesProvider,
                                currentAccount,
                                collectionTitle.ifEmpty { "Telegram NFT" },
                                resp.sample_attributes,
                                false
                            )
                            sheet.show()
                        } catch (t: Throwable) {
                            FileLog.e("NeogramLocalPremium.openOfficialPreviewEditor.show", t)
                            onError?.invoke("Помилка відкриття редактора: ${t.message}")
                        }
                    } else {
                        onError?.invoke("Не вдалося завантажити варіації NFT (${err?.text ?: "порожньо"})")
                    }
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramLocalPremium.openOfficialPreviewEditor", t)
            AndroidUtilities.runOnUIThread { onError?.invoke("Помилка: ${t.message}") }
        }
    }

    /**
     * Live-fetches ALL official upgradeable Telegram NFT collections directly from Telegram's server!
     */
    @JvmStatic
    fun fetchAllOfficialNftCollections(
        currentAccount: Int,
        onResult: (List<OfficialCollection>) -> Unit
    ) {
        try {
            val req = TL_stars.getStarGifts().apply { hash = 0 }
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { resp, _ ->
                val list = ArrayList<OfficialCollection>()
                if (resp is TL_stars.TL_starGifts && resp.gifts != null) {
                    for (g in resp.gifts) {
                        if (g != null && (g.can_upgrade || g.availability_resale > 0 || g.limited)) {
                            val t = g.title?.takeIf { it.isNotEmpty() } ?: "Collectible #${g.id}"
                            list.add(OfficialCollection(g.id, t, g.availability_resale))
                        }
                    }
                }
                list.sortByDescending { it.resaleCount }
                AndroidUtilities.runOnUIThread { onResult(list) }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramLocalPremium.fetchAllOfficialNftCollections", t)
            AndroidUtilities.runOnUIThread { onResult(emptyList()) }
        }
    }

    /**
     * Equips ANY real `TL_stars.TL_starGiftUnique` directly (used from `StarGiftSheet` ⋮ menu & `fetchAndEquipNft`).
     */
    @JvmStatic
    fun equipFromUniqueGift(currentAccount: Int, gift: TL_stars.TL_starGiftUnique?): String {
        if (gift == null) return "NFT не знайдено"
        var modelDocId = 0L
        var patternDocId = 0L
        var centerCol = 0x1E3A5F
        var edgeCol = 0x0A1628
        var patternCol = 0x60A5FA
        var textCol = 0xFFFFFF

        val attrs = gift.attributes
        if (attrs != null) {
            for (attr in attrs) {
                when (attr) {
                    is TL_stars.starGiftAttributeModel -> if (attr.document != null) modelDocId = attr.document.id
                    is TL_stars.starGiftAttributePattern -> if (attr.document != null) patternDocId = attr.document.id
                    is TL_stars.starGiftAttributeBackdrop -> {
                        centerCol = attr.center_color
                        edgeCol = attr.edge_color
                        patternCol = attr.pattern_color
                        textCol = attr.text_color
                    }
                }
            }
        }

        val slug = gift.slug ?: "Collectible-${gift.num}"
        val title = if (!gift.title.isNullOrEmpty()) "${gift.title} #${gift.num}" else slug
        NeogramConfig.localNftSlug = slug
        NeogramConfig.localNftTitle = title
        NeogramConfig.localNftCollectibleId = if (gift.id != 0L) gift.id else slug.hashCode().toLong()
        if (gift.gift_id != 0L) {
            NeogramConfig.localNftGiftId = gift.gift_id
        }
        NeogramConfig.localNftDocId = modelDocId
        NeogramConfig.localNftPatternId = patternDocId
        NeogramConfig.localNftCenterColor = centerCol
        NeogramConfig.localNftEdgeColor = edgeCol
        NeogramConfig.localNftPatternColor = patternCol
        NeogramConfig.localNftTextColor = textCol
        NeogramConfig.localPremiumEnabled = true

        AndroidUtilities.runOnUIThread {
            refreshSelfProfile(currentAccount)
        }
        return title
    }

    /**
     * Equips an EXACT custom combination of official 3D Model + official Backdrop/Rarity + official Pattern (Візерунок/Графіті)
     * directly from Telegram's real `StarGiftPreviewSheet`!
     */
    @JvmStatic
    fun equipFromPreviewAttributes(
        currentAccount: Int,
        collectionTitle: String?,
        model: TL_stars.starGiftAttributeModel?,
        backdrop: TL_stars.starGiftAttributeBackdrop?,
        pattern: TL_stars.starGiftAttributePattern?
    ): String {
        val baseTitle = collectionTitle?.takeIf { it.isNotEmpty() } ?: "Telegram NFT"
        val cleanSlugBase = baseTitle.replace(Regex("[^A-Za-z0-9]"), "").ifEmpty { "Collectible" }
        val num = NeogramConfig.localNftTitle.substringAfter("#", "").toIntOrNull()?.takeIf { it > 0 } ?: 1
        val title = "$baseTitle #$num"

        NeogramConfig.localNftSlug = "$cleanSlugBase-$num"
        NeogramConfig.localNftTitle = title
        NeogramConfig.localNftCollectibleId = (baseTitle + (model?.name ?: "") + (backdrop?.name ?: "")).hashCode().toLong()
        if (model?.document != null) {
            NeogramConfig.localNftDocId = model.document.id
        }
        if (pattern?.document != null) {
            NeogramConfig.localNftPatternId = pattern.document.id
        }
        if (backdrop != null) {
            NeogramConfig.localNftCenterColor = backdrop.center_color
            NeogramConfig.localNftEdgeColor = backdrop.edge_color
            NeogramConfig.localNftPatternColor = backdrop.pattern_color
            NeogramConfig.localNftTextColor = backdrop.text_color
        }
        NeogramConfig.localPremiumEnabled = true

        AndroidUtilities.runOnUIThread {
            refreshSelfProfile(currentAccount)
        }

        val details = listOfNotNull(
            model?.name?.takeIf { it.isNotEmpty() },
            backdrop?.name?.takeIf { it.isNotEmpty() },
            pattern?.name?.takeIf { it.isNotEmpty() }
        ).joinToString(" · ")
        return if (details.isNotEmpty()) "$title ($details)" else title
    }

    @JvmStatic
    fun fetchAndEquipNft(
        currentAccount: Int,
        slugOrUrl: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val slug = parseSlugFromInput(slugOrUrl)
        if (slug.isEmpty() || !slug.contains("-")) {
            AndroidUtilities.runOnUIThread {
                onResult(false, "Введи коректне посилання або slug, наприклад: PlushPepe-1 або t.me/nft/DurovsCap-1")
            }
            return
        }

        try {
            val req = TL_stars.getUniqueStarGift()
            req.slug = slug
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { response, error ->
                if (response is TL_stars.TL_payments_uniqueStarGift && response.gift is TL_stars.TL_starGiftUnique) {
                    val title = equipFromUniqueGift(currentAccount, response.gift as TL_stars.TL_starGiftUnique)
                    AndroidUtilities.runOnUIThread {
                        onResult(true, "Встановлено локально: $title")
                    }
                } else {
                    val errTxt = error?.text ?: "NFT не знайдено"
                    AndroidUtilities.runOnUIThread {
                        onResult(false, "Не вдалося завантажити $slug ($errTxt)")
                    }
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramLocalPremium.fetchAndEquipNft", t)
            AndroidUtilities.runOnUIThread {
                onResult(false, "Помилка запиту NFT: ${t.message}")
            }
        }
    }

    @JvmStatic
    fun applyCustomBackdrop(currentAccount: Int, preset: BackdropPreset) {
        NeogramConfig.localNftCenterColor = preset.centerColor
        NeogramConfig.localNftEdgeColor = preset.edgeColor
        NeogramConfig.localNftPatternColor = preset.patternColor
        NeogramConfig.localNftTextColor = preset.textColor
        refreshSelfProfile(currentAccount)
    }

    @JvmStatic
    fun applyCustomNumber(currentAccount: Int, num: Int) {
        if (!hasLocalNft() || num <= 0) return
        val baseTitle = NeogramConfig.localNftTitle.substringBefore(" #").ifEmpty {
            NeogramConfig.localNftSlug.substringBefore("-")
        }
        NeogramConfig.localNftTitle = "$baseTitle #$num"
        refreshSelfProfile(currentAccount)
    }

    @JvmStatic
    fun clearLocalNft(currentAccount: Int) {
        NeogramConfig.localNftSlug = ""
        NeogramConfig.localNftTitle = ""
        NeogramConfig.localNftCollectibleId = 0L
        NeogramConfig.localNftGiftId = 0L
        NeogramConfig.localNftDocId = 0L
        NeogramConfig.localNftPatternId = 0L
        resetAndReloadRealSelf(currentAccount)
    }

    @JvmStatic
    fun setLocalPremium(currentAccount: Int, enabled: Boolean) {
        NeogramConfig.localPremiumEnabled = enabled
        if (!enabled) {
            resetAndReloadRealSelf(currentAccount)
        } else {
            refreshSelfProfile(currentAccount)
        }
    }

    @JvmStatic
    fun hasLocalNft(): Boolean = NeogramConfig.localNftSlug.isNotEmpty() && NeogramConfig.localNftDocId != 0L

    @JvmStatic
    fun applyToUser(currentAccount: Int, user: TLRPC.User?) {
        if (user == null) return
        try {
            val selfId = UserConfig.getInstance(currentAccount).clientUserId
            if (selfId == 0L || user.id != selfId) return

            if (NeogramConfig.localPremiumEnabled) {
                user.premium = true
            }

            if (hasLocalNft()) {
                val status = TLRPC.TL_emojiStatusCollectible().apply {
                    collectible_id = NeogramConfig.localNftCollectibleId
                    document_id = NeogramConfig.localNftDocId
                    title = NeogramConfig.localNftTitle
                    slug = NeogramConfig.localNftSlug
                    pattern_document_id = NeogramConfig.localNftPatternId
                    center_color = NeogramConfig.localNftCenterColor
                    edge_color = NeogramConfig.localNftEdgeColor
                    pattern_color = NeogramConfig.localNftPatternColor
                    text_color = NeogramConfig.localNftTextColor
                }
                user.emoji_status = status

                val peerCol = TLRPC.TL_peerColorCollectible().apply {
                    flags = 3
                    collectible_id = NeogramConfig.localNftCollectibleId
                    gift_emoji_id = NeogramConfig.localNftDocId
                    background_emoji_id = NeogramConfig.localNftPatternId
                    accent_color = NeogramConfig.localNftPatternColor
                    colors = arrayListOf(NeogramConfig.localNftCenterColor, NeogramConfig.localNftEdgeColor)
                    dark_accent_color = NeogramConfig.localNftPatternColor
                    dark_colors = arrayListOf(NeogramConfig.localNftCenterColor, NeogramConfig.localNftEdgeColor)
                }
                user.profile_color = peerCol
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramLocalPremium.applyToUser", t)
        }
    }

    private fun resetAndReloadRealSelf(currentAccount: Int) {
        try {
            val uc = UserConfig.getInstance(currentAccount)
            val me = uc.currentUser
            if (me != null) {
                if (!hasLocalNft()) {
                    me.emoji_status = null
                    me.profile_color = null
                }
                if (!NeogramConfig.localPremiumEnabled) {
                    me.premium = false
                }
                MessagesController.getInstance(currentAccount).putUser(me, false)
            }
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.mainUserInfoChanged)
            NotificationCenter.getInstance(currentAccount)
                .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL)

            val req = TLRPC.TL_users_getUsers().apply {
                id.add(TLRPC.TL_inputUserSelf())
            }
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { resp, _ ->
                if (resp is Vector<*> && resp.objects.isNotEmpty()) {
                    val realUser = resp.objects[0] as? TLRPC.User ?: return@sendRequest
                    AndroidUtilities.runOnUIThread {
                        applyToUser(currentAccount, realUser)
                        uc.setCurrentUser(realUser)
                        MessagesController.getInstance(currentAccount).putUser(realUser, false)
                        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.mainUserInfoChanged)
                        NotificationCenter.getInstance(currentAccount)
                            .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL)
                    }
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramLocalPremium.resetAndReloadRealSelf", t)
        }
    }

    @JvmStatic
    fun refreshSelfProfile(currentAccount: Int) {
        try {
            val uc = UserConfig.getInstance(currentAccount)
            val me = uc.currentUser
            if (me != null) {
                applyToUser(currentAccount, me)
                MessagesController.getInstance(currentAccount).putUser(me, false)
            }
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.mainUserInfoChanged)
            NotificationCenter.getInstance(currentAccount)
                .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL)
        } catch (_: Throwable) {
        }
    }
}
