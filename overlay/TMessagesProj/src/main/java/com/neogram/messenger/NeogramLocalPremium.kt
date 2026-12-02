package com.neogram.messenger

import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.Vector
import org.telegram.tgnet.tl.TL_stars

/**
 * Neogram v8 Local Telegram Premium & Real Telegram NFT Collectible Studio.
 *
 * 100% LOCAL & VISUAL ONLY (visible strictly on your own device — never modifies server state!):
 *  - Visual Gift-Store catalog of 24 iconic Telegram NFTs + ANY live `t.me/nft/<Slug>-<Num>` URL
 *  - 16 Official Telegram NFT Backdrop / Rarity presets (Onyx Black 0.5%, Midnight Blue 1.0%, Sapphire, Ruby, etc.)
 *    so you can freely mix ANY NFT model with ANY Backdrop / Rarity & custom `#` number!
 *  - Cleanly restores your real server profile when Local Premium or Local NFT is turned off!
 */
object NeogramLocalPremium {

    data class NftPreset(
        val label: String,
        val slug: String,
        val emoji: String,
        val rarityLabel: String,
        val previewCenter: Int,
        val previewEdge: Int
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
    val CURATED_NFTS = arrayOf(
        NftPreset("Plush Pepe", "PlushPepe-1", "🐸", "0.5%", 0xFF1F7A52.toInt(), 0xFF0A2E1F.toInt()),
        NftPreset("Durov's Cap", "DurovsCap-1", "🧢", "0.5%", 0xFF283548.toInt(), 0xFF0D131D.toInt()),
        NftPreset("Astral Shard", "AstralShard-1", "💎", "0.8%", 0xFF4F46E5.toInt(), 0xFF1E1B4B.toInt()),
        NftPreset("Precious Peach", "PreciousPeach-1", "🍑", "1.0%", 0xFFE86A42.toInt(), 0xFF5C1D12.toInt()),
        NftPreset("Eternal Rose", "EternalRose-1", "🌹", "1.0%", 0xFFBE123C.toInt(), 0xFF4C0519.toInt()),
        NftPreset("Swiss Watch", "SwissWatch-1", "⌚", "0.8%", 0xFF85622C.toInt(), 0xFF291D0B.toInt()),
        NftPreset("Loot Bag", "LootBag-1", "💰", "1.2%", 0xFF15803D.toInt(), 0xFF052E16.toInt()),
        NftPreset("Ion Gem", "IonGem-1", "💠", "0.7%", 0xFF0284C7.toInt(), 0xFF082F49.toInt()),
        NftPreset("Crystal Ball", "CrystalBall-1", "🔮", "1.2%", 0xFF7E22CE.toInt(), 0xFF2E1065.toInt()),
        NftPreset("Scared Cat", "ScaredCat-1", "🐱", "1.5%", 0xFFD97706.toInt(), 0xFF451A03.toInt()),
        NftPreset("Signet Ring", "SignetRing-1", "💍", "1.0%", 0xFFB45309.toInt(), 0xFF3B1A06.toInt()),
        NftPreset("Mini Oscar", "MiniOscar-1", "🏆", "0.9%", 0xFFCA8A04.toInt(), 0xFF422006.toInt()),
        NftPreset("Electric Skull", "ElectricSkull-1", "💀", "0.6%", 0xFF0EA5E9.toInt(), 0xFF0F172A.toInt()),
        NftPreset("Kissed Frog", "KissedFrog-1", "👑", "1.1%", 0xFF10B981.toInt(), 0xFF064E3B.toInt()),
        NftPreset("Evil Eye", "EvilEye-1", "🧿", "1.4%", 0xFF1D4ED8.toInt(), 0xFF172554.toInt()),
        NftPreset("Vintage Cigar", "VintageCigar-1", "🚬", "1.2%", 0xFF78350F.toInt(), 0xFF271308.toInt()),
        NftPreset("Perfume Bottle", "PerfumeBottle-1", "🧴", "1.3%", 0xFFDB2777.toInt(), 0xFF500724.toInt()),
        NftPreset("Diamond Ring", "DiamondRing-1", "💎", "0.7%", 0xFF38BDF8.toInt(), 0xFF0C4A6E.toInt()),
        NftPreset("Genie Lamp", "GenieLamp-1", "🪔", "1.0%", 0xFF9333EA.toInt(), 0xFF3B0764.toInt()),
        NftPreset("Toy Bear", "ToyBear-1", "🧸", "1.5%", 0xFF9A3412.toInt(), 0xFF431407.toInt()),
        NftPreset("Magic Potion", "MagicPotion-1", "🧪", "0.9%", 0xFF059669.toInt(), 0xFF022C22.toInt()),
        NftPreset("Perfume", "LovePotion-1", "❤️‍🔥", "1.2%", 0xFFE11D48.toInt(), 0xFF4C0519.toInt()),
        NftPreset("Hex Pot", "HexPot-1", "⚗️", "1.1%", 0xFF6D28D9.toInt(), 0xFF1E1038.toInt()),
        NftPreset("Heart Locket", "HeartLocket-1", "💖", "0.8%", 0xFFEC4899.toInt(), 0xFF4A0E2E.toInt())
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
     * Fetches ANY real Telegram NFT Collectible directly from Telegram's public `getUniqueStarGift`
     * RPC and equips it 100% locally on your profile!
     */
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
                    val gift = response.gift as TL_stars.TL_starGiftUnique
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
                                is TL_stars.starGiftAttributeModel -> {
                                    if (attr.document != null) modelDocId = attr.document.id
                                }
                                is TL_stars.starGiftAttributePattern -> {
                                    if (attr.document != null) patternDocId = attr.document.id
                                }
                                is TL_stars.starGiftAttributeBackdrop -> {
                                    centerCol = attr.center_color
                                    edgeCol = attr.edge_color
                                    patternCol = attr.pattern_color
                                    textCol = attr.text_color
                                }
                            }
                        }
                    }

                    val title = if (!gift.title.isNullOrEmpty()) "${gift.title} #${gift.num}" else slug
                    NeogramConfig.localNftSlug = gift.slug ?: slug
                    NeogramConfig.localNftTitle = title
                    NeogramConfig.localNftCollectibleId = if (gift.id != 0L) gift.id else slug.hashCode().toLong()
                    NeogramConfig.localNftDocId = modelDocId
                    NeogramConfig.localNftPatternId = patternDocId
                    NeogramConfig.localNftCenterColor = centerCol
                    NeogramConfig.localNftEdgeColor = edgeCol
                    NeogramConfig.localNftPatternColor = patternCol
                    NeogramConfig.localNftTextColor = textCol
                    NeogramConfig.localPremiumEnabled = true

                    AndroidUtilities.runOnUIThread {
                        refreshSelfProfile(currentAccount)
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

    /**
     * Customize the Backdrop / Rarity colors on ANY equipped local NFT!
     */
    @JvmStatic
    fun applyCustomBackdrop(currentAccount: Int, preset: BackdropPreset) {
        NeogramConfig.localNftCenterColor = preset.centerColor
        NeogramConfig.localNftEdgeColor = preset.edgeColor
        NeogramConfig.localNftPatternColor = preset.patternColor
        NeogramConfig.localNftTextColor = preset.textColor
        refreshSelfProfile(currentAccount)
    }

    /**
     * Customize the collectible number (#1, #7, #777, etc.) on the currently equipped local NFT!
     */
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

    /**
     * Strictly LOCAL visual overlay applied ONLY to the currently logged-in user's own TLRPC.User.
     */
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

            // Refresh real user profile from Telegram server so any real Premium/status returns cleanly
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
