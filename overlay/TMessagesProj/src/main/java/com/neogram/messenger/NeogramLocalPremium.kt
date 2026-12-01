package com.neogram.messenger

import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_stars

/**
 * Neogram v7 Local Telegram Premium & Real Telegram NFT Collectible Profile Engine.
 *
 * 100% LOCAL & VISUAL ONLY (visible strictly on your own device — never modifies server state!):
 *  - Calls Telegram's public official `payments.getUniqueStarGift(slug)` RPC (same preview RPC
 *    used when tapping any `t.me/nft/...` link) to fetch REAL official animated 3D/Lottie NFT
 *    models, official repeating SVG profile patterns, and exact official radial gradient colors.
 *  - Supports all iconic Telegram NFT collections AND ANY live `t.me/nft/<Slug>-<Num>` URL
 *    (automatically supports brand-new future Telegram NFT releases too!).
 *  - Applies real `TL_emojiStatusCollectible` + `TL_peerColorCollectible` + local `user.premium`
 *    strictly to your own `TLRPC.User` in local memory.
 */
object NeogramLocalPremium {

    data class NftPreset(val label: String, val slug: String)

    @JvmField
    val CURATED_NFTS = arrayOf(
        NftPreset("Plush Pepe #1", "PlushPepe-1"),
        NftPreset("Durov's Cap #1", "DurovsCap-1"),
        NftPreset("Astral Shard #1", "AstralShard-1"),
        NftPreset("Precious Peach #1", "PreciousPeach-1"),
        NftPreset("Eternal Rose #1", "EternalRose-1"),
        NftPreset("Swiss Watch #1", "SwissWatch-1"),
        NftPreset("Loot Bag #1", "LootBag-1"),
        NftPreset("Ion Gem #1", "IonGem-1"),
        NftPreset("Crystal Ball #1", "CrystalBall-1"),
        NftPreset("Scared Cat #1", "ScaredCat-1"),
        NftPreset("Signet Ring #1", "SignetRing-1"),
        NftPreset("Mini Oscar #1", "MiniOscar-1"),
        NftPreset("Electric Skull #1", "ElectricSkull-1"),
        NftPreset("Kissed Frog #1", "KissedFrog-1"),
        NftPreset("Evil Eye #1", "EvilEye-1"),
        NftPreset("Vintage Cigar #1", "VintageCigar-1"),
        NftPreset("Perfume Bottle #1", "PerfumeBottle-1"),
        NftPreset("Diamond Ring #1", "DiamondRing-1"),
        NftPreset("Genie Lamp #1", "GenieLamp-1"),
        NftPreset("Toy Bear #1", "ToyBear-1")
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

    @JvmStatic
    fun clearLocalNft(currentAccount: Int) {
        NeogramConfig.localNftSlug = ""
        NeogramConfig.localNftTitle = ""
        NeogramConfig.localNftCollectibleId = 0L
        NeogramConfig.localNftDocId = 0L
        NeogramConfig.localNftPatternId = 0L
        refreshSelfProfile(currentAccount)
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
