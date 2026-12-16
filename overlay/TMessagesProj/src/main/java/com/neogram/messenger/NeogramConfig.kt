package com.neogram.messenger

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import org.telegram.messenger.ApplicationLoader

/**
 * Central configuration store for Neogram — 50+ Liquid Glass, Ghost Mode,
 * Anti-Delete Vault, 120Hz Animation, and Power Customization settings.
 */
object NeogramConfig {
    private const val PREFS_NAME = "neogram_config"

    @Volatile
    private var prefs: SharedPreferences? = null

    @JvmStatic
    fun getPrefs(): SharedPreferences {
        var p = prefs
        if (p == null) {
            synchronized(this) {
                p = prefs
                if (p == null) {
                    p = ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    prefs = p
                }
            }
        }
        return p!!
    }

    // --- Preset names ---
    @JvmField
    val GLASS_PRESET_NAMES = arrayOf(
        "MusicFlow Crystal (Чисте прозоре скло)",
        "Crystal Clear (Кришталева вода)",
        "Crystal Aqua (Аква-кристал)",
        "Biolume Mint (Неонова м'ята)",
        "Nebula Violet (Космічний фіолет)",
        "Smoked Titanium (Холодний титан)",
        "Obsidian OLED (Обсидіан)",
        "Rose Quartz (Рожевий кварц)"
    )

    @JvmField
    val BACKDROP_THEME_NAMES = arrayOf(
        "Чистий чорний (За замовчуванням)",
        "Midnight Sapphire (Сапфіровий)",
        "Aurora Emerald (Смарагдове сяйво)",
        "Velvet Amethyst (Глибокий аметист)",
        "Obsidian Silver (Срібний обсидіан)",
        "Crimson Carbon (Рубіновий карбон)",
        "Своє фото з галереї"
    )

    @JvmField
    val BADGE_STYLE_NAMES = arrayOf(
        "🗑 видалено",
        "deleted",
        "👻 стерто",
        "✦ збережено",
        "🗑"
    )

    @JvmField
    val ANIM_PRESET_NAMES = arrayOf(
        "Ultra Fluid 120Hz (Ідеал OP12)",
        "iOS Velvet Spring (Супер-плавний)",
        "Hyper Snappy (Блискавичний)",
        "Velvet Cinema (М'який кінематограф)"
    )

    @JvmField
    val CUSTOM_TITLE_MODES = arrayOf(
        "Neogram",
        "Neogram ✦",
        "Ім'я профілю",
        "@username",
        "Власний текст"
    )

    // --- First boot defaults (v9 = Instant RemoteMessaging Push + Photo/Video Vault + Official Telegram NFT Market & Preview Customizer + Zero-Shimmer Blur3 + Real Spring Animations) ---
    @JvmStatic
    var initializedDefaults: Boolean
        get() = getPrefs().getBoolean("initialized_defaults_v9", false)
        set(v) = getPrefs().edit().putBoolean("initialized_defaults_v9", v).apply()

    /** Keep silent Android 14–16 remoteMessaging foreground service active for 0ms instant notifications & background Anti-Delete */
    @JvmStatic
    var instantForegroundPush: Boolean
        get() = getPrefs().getBoolean("instant_foreground_push", true)
        set(v) = getPrefs().edit().putBoolean("instant_foreground_push", v).apply()

    /** Global Neogram geometric bold Ukrainian font (Exo 2 SemiBold / Bold) across entire app */
    @JvmStatic
    var customGeometricFont: Boolean
        get() = getPrefs().getBoolean("custom_geometric_font", true)
        set(v) = getPrefs().edit().putBoolean("custom_geometric_font", v).apply()

    // =========================================================================
    // 1. LIQUID GLASS ENGINE (Повсюди прозоре скло)
    // =========================================================================
    @JvmStatic
    var liquidGlassEverywhere: Boolean
        get() = getPrefs().getBoolean("liquid_glass_everywhere", true)
        set(v) = getPrefs().edit().putBoolean("liquid_glass_everywhere", v).apply()

    @JvmStatic
    var backdropTheme: Int
        get() = getPrefs().getInt("backdrop_theme", 0)
        set(v) = getPrefs().edit().putInt("backdrop_theme", v.coerceIn(0, BACKDROP_THEME_NAMES.lastIndex)).apply()

    @JvmStatic
    fun isStudioBackdropEnabled(): Boolean = backdropTheme in 1..6

    @JvmStatic
    var crystalGlassPills: Boolean
        get() = getPrefs().getBoolean("crystal_glass_pills", true)
        set(v) = getPrefs().edit().putBoolean("crystal_glass_pills", v).apply()

    @JvmStatic
    var glassPreset: Int
        get() = getPrefs().getInt("glass_preset", 0)
        set(v) = getPrefs().edit().putInt("glass_preset", v.coerceIn(0, GLASS_PRESET_NAMES.lastIndex)).apply()

    /** Surface tint opacity multiplier: lower = clearer glass (0.15 .. 1.00) */
    @JvmStatic
    var glassOpacity: Float
        get() = getPrefs().getFloat("glass_opacity", 0.28f)
        set(v) = getPrefs().edit().putFloat("glass_opacity", v.coerceIn(0.15f, 1.0f)).apply()

    /** Optical lens refraction multiplier (0.0 .. 2.0) — exact MusicFlowPrism crystal lens */
    @JvmStatic
    var glassRefraction: Float
        get() = getPrefs().getFloat("glass_refraction", 1.05f)
        set(v) = getPrefs().edit().putFloat("glass_refraction", v.coerceIn(0f, 2.0f)).apply()

    /** Chromatic RGB prism dispersion along glass meniscus (0.0 .. 2.0) */
    @JvmStatic
    var glassChromatic: Float
        get() = getPrefs().getFloat("glass_chromatic", 0.72f)
        set(v) = getPrefs().edit().putFloat("glass_chromatic", v.coerceIn(0f, 2.0f)).apply()

    /** Fresnel specular border glare (0.0 .. 1.6) */
    @JvmStatic
    var glassRimGlow: Float
        get() = getPrefs().getFloat("glass_rim_glow", 1.00f)
        set(v) = getPrefs().edit().putFloat("glass_rim_glow", v.coerceIn(0f, 1.6f)).apply()

    /** Soft upper internal sheen intensity (0.0 .. 1.5) */
    @JvmStatic
    var glassCaustic: Float
        get() = getPrefs().getFloat("glass_caustic", 0.75f)
        set(v) = getPrefs().edit().putFloat("glass_caustic", v.coerceIn(0f, 1.5f)).apply()

    /** Glass lens bevel thickness multiplier (0.6 .. 2.0) */
    @JvmStatic
    var glassThickness: Float
        get() = getPrefs().getFloat("glass_thickness", 1.05f)
        set(v) = getPrefs().edit().putFloat("glass_thickness", v.coerceIn(0.6f, 2.0f)).apply()

    /** Tilt-reactive gyroscope specular highlight */
    @JvmStatic
    var glassGyroLight: Boolean
        get() = getPrefs().getBoolean("glass_gyro_light", true)
        set(v) = getPrefs().edit().putBoolean("glass_gyro_light", v).apply()

    /** Translucent frosted Liquid Glass chat bubbles */
    @JvmStatic
    var glassBubbles: Boolean
        get() = getPrefs().getBoolean("glass_bubbles", true)
        set(v) = getPrefs().edit().putBoolean("glass_bubbles", v).apply()

    /** Chat bubble opacity when glassBubbles is enabled (0.35 .. 1.0) */
    @JvmStatic
    var glassBubbleAlpha: Float
        get() = getPrefs().getFloat("glass_bubble_alpha", 0.54f)
        set(v) = getPrefs().edit().putFloat("glass_bubble_alpha", v.coerceIn(0.35f, 1.0f)).apply()

    /** Crisp luminous border around Liquid Glass bubbles */
    @JvmStatic
    var glassBubbleRim: Boolean
        get() = getPrefs().getBoolean("glass_bubble_rim", true)
        set(v) = getPrefs().edit().putBoolean("glass_bubble_rim", v).apply()

    /** Force glass blur even in power-saving / LiteMode */
    @JvmStatic
    var glassForceAlwaysOn: Boolean
        get() = getPrefs().getBoolean("glass_force_always_on", true)
        set(v) = getPrefs().edit().putBoolean("glass_force_always_on", v).apply()

    /** Deep AMOLED obsidian tint behind crystal glass */
    @JvmStatic
    var amoledGlassTint: Boolean
        get() = getPrefs().getBoolean("amoled_glass_tint", false)
        set(v) = getPrefs().edit().putBoolean("amoled_glass_tint", v).apply()

    // =========================================================================
    // 2. GHOST MODE (3-Mode Режим Привида: 0=Off, 1=Light, 2=Strict, 3=Total)
    // =========================================================================
    @JvmStatic
    var ghostModeLevel: Int
        get() {
            val p = getPrefs()
            if (p.contains("ghost_mode_level")) return p.getInt("ghost_mode_level", 0).coerceIn(0, 3)
            return if (p.getBoolean("ghost_mode_enabled", false)) 3 else 0
        }
        set(v) {
            val c = v.coerceIn(0, 3)
            getPrefs().edit()
                .putInt("ghost_mode_level", c)
                .putBoolean("ghost_mode_enabled", c != 0)
                .apply()
        }

    @JvmStatic
    fun effectiveGhostModeLevel(): Int = ghostModeLevel

    @JvmStatic
    var ghostModeEnabled: Boolean
        get() = ghostModeLevel != 0
        set(v) {
            if (!v) ghostModeLevel = 0 else if (ghostModeLevel == 0) ghostModeLevel = 3
        }

    @JvmStatic
    var ghostHideRead: Boolean
        get() = getPrefs().getBoolean("ghost_hide_read", true)
        set(v) = getPrefs().edit().putBoolean("ghost_hide_read", v).apply()

    @JvmStatic
    var ghostHideStories: Boolean
        get() = getPrefs().getBoolean("ghost_hide_stories", true)
        set(v) = getPrefs().edit().putBoolean("ghost_hide_stories", v).apply()

    @JvmStatic
    var ghostHideTyping: Boolean
        get() = getPrefs().getBoolean("ghost_hide_typing", true)
        set(v) = getPrefs().edit().putBoolean("ghost_hide_typing", v).apply()

    @JvmStatic
    var ghostHideOnline: Boolean
        get() = getPrefs().getBoolean("ghost_hide_online", true)
        set(v) = getPrefs().edit().putBoolean("ghost_hide_online", v).apply()

    @JvmStatic
    var ghostMarkReadOnSend: Boolean
        get() = getPrefs().getBoolean("ghost_mark_read_on_send", true)
        set(v) = getPrefs().edit().putBoolean("ghost_mark_read_on_send", v).apply()

    @JvmStatic
    var ghostAutoOfflineAfterSend: Boolean
        get() = getPrefs().getBoolean("ghost_auto_offline_after_send", true)
        set(v) = getPrefs().edit().putBoolean("ghost_auto_offline_after_send", v).apply()

    @JvmStatic
    var ghostAlwaysHideTyping: Boolean
        get() = getPrefs().getBoolean("ghost_always_hide_typing", false)
        set(v) = getPrefs().edit().putBoolean("ghost_always_hide_typing", v).apply()

    @JvmStatic
    var ghostAlwaysOffline: Boolean
        get() = getPrefs().getBoolean("ghost_always_offline", false)
        set(v) = getPrefs().edit().putBoolean("ghost_always_offline", v).apply()

    @JvmStatic
    fun isReadBlocked(): Boolean = ghostModeEnabled && ghostHideRead

    @JvmStatic
    fun isStoriesBlocked(): Boolean = ghostModeEnabled && ghostHideStories

    @JvmStatic
    fun isTypingBlocked(): Boolean = ghostAlwaysHideTyping || (ghostModeEnabled && ghostHideTyping)

    @JvmStatic
    fun isOnlineBlocked(): Boolean = ghostAlwaysOffline || (ghostModeEnabled && ghostHideOnline)

    // =========================================================================
    // 3. ANTI-DELETE & MESSAGE VAULT (Збереження видалених та редагованих)
    // =========================================================================
    @JvmStatic
    var antiDeleteEnabled: Boolean
        get() = getPrefs().getBoolean("anti_delete_enabled", true)
        set(v) = getPrefs().edit().putBoolean("anti_delete_enabled", v).apply()

    @JvmStatic
    var antiDeleteChannels: Boolean
        get() = getPrefs().getBoolean("anti_delete_channels", true)
        set(v) = getPrefs().edit().putBoolean("anti_delete_channels", v).apply()

    @JvmStatic
    var antiDeleteShowBadge: Boolean
        get() = getPrefs().getBoolean("anti_delete_show_badge", true)
        set(v) = getPrefs().edit().putBoolean("anti_delete_show_badge", v).apply()

    @JvmStatic
    var antiDeleteBadgeStyle: Int
        get() = getPrefs().getInt("anti_delete_badge_style", 0)
        set(v) = getPrefs().edit().putInt("anti_delete_badge_style", v.coerceIn(0, BADGE_STYLE_NAMES.lastIndex)).apply()

    @JvmStatic
    fun getDeletedBadgeLabel(): String = BADGE_STYLE_NAMES[antiDeleteBadgeStyle.coerceIn(0, BADGE_STYLE_NAMES.lastIndex)]

    @JvmStatic
    var saveEditHistory: Boolean
        get() = getPrefs().getBoolean("save_edit_history", true)
        set(v) = getPrefs().edit().putBoolean("save_edit_history", v).apply()

    @JvmStatic
    var allowScreenshots: Boolean
        get() = getPrefs().getBoolean("allow_screenshots", true)
        set(v) = getPrefs().edit().putBoolean("allow_screenshots", v).apply()

    @JvmStatic
    var bypassNoForwards: Boolean
        get() = getPrefs().getBoolean("bypass_no_forwards", true)
        set(v) = getPrefs().edit().putBoolean("bypass_no_forwards", v).apply()

    @JvmField
    val VIEW_ONCE_MODE_NAMES = arrayOf(
        "1. Стандартний (Не зберігати — як у звичайному ТГ)",
        "2. Фантомний (Для інших відкрите/застаріле, у тебе збережене)",
        "3. Невидимий (Відкривай хоч 1000 разів — ніколи не застаріє)"
    )

    /** 0 = Off (standard), 1 = Phantom (marks opened for sender, keeps playable & saveable locally), 2 = Always save (never expires) */
    @JvmStatic
    var viewOnceMode: Int
        get() {
            val p = getPrefs()
            if (p.contains("view_once_mode")) return p.getInt("view_once_mode", 2).coerceIn(0, 2)
            return if (p.getBoolean("save_view_once_media", true)) 2 else 0
        }
        set(v) {
            val c = v.coerceIn(0, 2)
            getPrefs().edit()
                .putInt("view_once_mode", c)
                .putBoolean("save_view_once_media", c != 0)
                .apply()
        }

    @JvmStatic
    var saveViewOnceMedia: Boolean
        get() = viewOnceMode != 0
        set(v) {
            viewOnceMode = if (v) 2 else 0
        }

    // =========================================================================
    // 3C. NOTIFICATION SOURCE FILTERS (Звідки приходять сповіщення)
    // =========================================================================
    @JvmStatic
    var notifyDMs: Boolean
        get() = getPrefs().getBoolean("notify_dms", true)
        set(v) = getPrefs().edit().putBoolean("notify_dms", v).apply()

    @JvmStatic
    var notifyGroups: Boolean
        get() = getPrefs().getBoolean("notify_groups", false)
        set(v) = getPrefs().edit().putBoolean("notify_groups", v).apply()

    @JvmStatic
    var notifyChannels: Boolean
        get() = getPrefs().getBoolean("notify_channels", false)
        set(v) = getPrefs().edit().putBoolean("notify_channels", v).apply()

    @JvmStatic
    var notifyBots: Boolean
        get() = getPrefs().getBoolean("notify_bots", false)
        set(v) = getPrefs().edit().putBoolean("notify_bots", v).apply()

    @JvmStatic
    fun getNotifyFilterSummary(): String {
        val parts = ArrayList<String>()
        if (notifyDMs) parts.add("ЛС")
        if (notifyGroups) parts.add("Групи")
        if (notifyChannels) parts.add("Канали")
        if (notifyBots) parts.add("Боти")
        return if (parts.isEmpty()) "Усі вимкнено" else parts.joinToString(" · ")
    }

    // =========================================================================
    // 4. 120HZ ANIMATIONS & HAPTICS (OnePlus 12 LTPO 120Hz)
    // =========================================================================
    @JvmStatic
    var force120Hz: Boolean
        get() = getPrefs().getBoolean("force_120hz", true)
        set(v) = getPrefs().edit().putBoolean("force_120hz", v).apply()

    @JvmStatic
    var animPreset: Int
        get() = getPrefs().getInt("anim_preset", 0)
        set(v) = getPrefs().edit().putInt("anim_preset", v.coerceIn(0, ANIM_PRESET_NAMES.lastIndex)).apply()

    @JvmStatic
    var animSpeedScale: Float
        get() = getPrefs().getFloat("anim_speed_scale", 0.90f)
        set(v) = getPrefs().edit().putFloat("anim_speed_scale", v.coerceIn(0.50f, 1.80f)).apply()

    @JvmStatic
    var enhancedHaptics: Boolean
        get() = getPrefs().getBoolean("enhanced_haptics", true)
        set(v) = getPrefs().edit().putBoolean("enhanced_haptics", v).apply()

    @JvmStatic
    var glassTouchBounce: Boolean
        get() = getPrefs().getBoolean("glass_touch_bounce", true)
        set(v) = getPrefs().edit().putBoolean("glass_touch_bounce", v).apply()

    @JvmStatic
    var cascadeListAnim: Boolean
        get() = getPrefs().getBoolean("cascade_list_anim", true)
        set(v) = getPrefs().edit().putBoolean("cascade_list_anim", v).apply()

    @JvmStatic
    var dialogSpringAnim: Boolean
        get() = getPrefs().getBoolean("dialog_spring_anim", true)
        set(v) = getPrefs().edit().putBoolean("dialog_spring_anim", v).apply()

    @JvmStatic
    var depthParallaxAnim: Boolean
        get() = getPrefs().getBoolean("depth_parallax_anim", true)
        set(v) = getPrefs().edit().putBoolean("depth_parallax_anim", v).apply()

    /** Native 120Hz Liquid Glass Typing, Ghost-Glyph Deletion & Mercury Cursor */
    @JvmStatic
    var liquidTextAnim: Boolean
        get() = getPrefs().getBoolean("liquid_text_anim", true)
        set(v) = getPrefs().edit().putBoolean("liquid_text_anim", v).apply()

    /** Cinematic GPU Motion Blur on chat enter/exit transitions (Android 12+) */
    @JvmStatic
    var transitionMotionBlur: Boolean
        get() = getPrefs().getBoolean("transition_motion_blur", true)
        set(v) = getPrefs().edit().putBoolean("transition_motion_blur", v).apply()

    /** Performance profile: 0=Легкий (weak devices), 1=Ідеал (120Hz flagship) */
    @JvmStatic
    var performanceMode: Int
        get() = getPrefs().getInt("performance_mode_v8", if (NeogramPerformanceEngine.isDeviceLowEnd()) 0 else 1).coerceIn(0, 1)
        set(v) = getPrefs().edit().putInt("performance_mode_v8", v.coerceIn(0, 1)).apply()

    /** Independent Power Saver (works inside BOTH Легкий & Ідеал profiles — disables stickers/emoji/video autoplay!) */
    @JvmStatic
    var powerSaverEnabled: Boolean
        get() = getPrefs().getBoolean("power_saver_enabled", false)
        set(v) = getPrefs().edit().putBoolean("power_saver_enabled", v).apply()

    // =========================================================================
    // 3B. PRIVATE FORUM/TOPICS VAULT GROUP (Auto-forward deleted messages by Folder!)
    // =========================================================================
    @JvmStatic
    var vaultGroupEnabled: Boolean
        get() = getPrefs().getBoolean("vault_group_enabled", true)
        set(v) = getPrefs().edit().putBoolean("vault_group_enabled", v).apply()

    @JvmStatic
    var vaultGroupId: Long
        get() = getPrefs().getLong("vault_group_id", 5874981276L)
        set(v) = getPrefs().edit().putLong("vault_group_id", v).apply()

    @JvmStatic
    var vaultGroupByFolders: Boolean
        get() = getPrefs().getBoolean("vault_group_by_folders", true)
        set(v) = getPrefs().edit().putBoolean("vault_group_by_folders", v).apply()

    @JvmStatic
    var vaultGroupSaveGroups: Boolean
        get() = getPrefs().getBoolean("vault_group_save_groups", true)
        set(v) = getPrefs().edit().putBoolean("vault_group_save_groups", v).apply()

    @JvmStatic
    var vaultGroupSaveDMs: Boolean
        get() = getPrefs().getBoolean("vault_group_save_dms", true)
        set(v) = getPrefs().edit().putBoolean("vault_group_save_dms", v).apply()

    @JvmStatic
    var vaultGroupSaveChannels: Boolean
        get() = getPrefs().getBoolean("vault_group_save_channels", false)
        set(v) = getPrefs().edit().putBoolean("vault_group_save_channels", v).apply()

    @JvmStatic
    fun getCachedTopicId(vaultDialogId: Long, title: String): Int {
        return getPrefs().getInt("vault_topic_${vaultDialogId}_${title.lowercase()}", 0)
    }

    @JvmStatic
    fun setCachedTopicId(vaultDialogId: Long, title: String, topicId: Int) {
        if (topicId > 0) {
            getPrefs().edit().putInt("vault_topic_${vaultDialogId}_${title.lowercase()}", topicId).apply()
        }
    }

    @JvmStatic
    fun clearCachedTopics() {
        val ed = getPrefs().edit()
        for (k in getPrefs().all.keys) {
            if (k.startsWith("vault_topic_")) ed.remove(k)
        }
        ed.apply()
    }

    // =========================================================================
    // 5. CHAT & POWER CUSTOMIZATIONS
    // =========================================================================
    @JvmStatic
    var customTitleMode: Int
        get() = getPrefs().getInt("custom_title_mode", 0)
        set(v) = getPrefs().edit().putInt("custom_title_mode", v.coerceIn(0, CUSTOM_TITLE_MODES.lastIndex)).apply()

    @JvmStatic
    var customTitleText: String
        get() = getPrefs().getString("custom_title_text", "Neogram") ?: "Neogram"
        set(v) = getPrefs().edit().putString("custom_title_text", v).apply()

    @JvmStatic
    var hideSponsoredMessages: Boolean
        get() = getPrefs().getBoolean("hide_sponsored_messages", true)
        set(v) = getPrefs().edit().putBoolean("hide_sponsored_messages", v).apply()

    @JvmStatic
    var confirmBeforeCall: Boolean
        get() = getPrefs().getBoolean("confirm_before_call", true)
        set(v) = getPrefs().edit().putBoolean("confirm_before_call", v).apply()

    @JvmStatic
    var showDeletedInDialogPreview: Boolean
        get() = getPrefs().getBoolean("show_deleted_preview", true)
        set(v) = getPrefs().edit().putBoolean("show_deleted_preview", v).apply()

    @JvmStatic
    var keepOriginalTimestamp: Boolean
        get() = getPrefs().getBoolean("keep_original_timestamp", true)
        set(v) = getPrefs().edit().putBoolean("keep_original_timestamp", v).apply()

    // =========================================================================
    // 6. LOCAL TELEGRAM PREMIUM & REAL TELEGRAM NFT COLLECTIBLES (100% Local)
    // =========================================================================
    @JvmStatic
    var localPremiumEnabled: Boolean
        get() = getPrefs().getBoolean("local_premium_enabled", false)
        set(v) = getPrefs().edit().putBoolean("local_premium_enabled", v).apply()

    @JvmStatic
    var localNftSlug: String
        get() = getPrefs().getString("local_nft_slug", "") ?: ""
        set(v) = getPrefs().edit().putString("local_nft_slug", v).apply()

    @JvmStatic
    var localNftTitle: String
        get() = getPrefs().getString("local_nft_title", "") ?: ""
        set(v) = getPrefs().edit().putString("local_nft_title", v).apply()

    @JvmStatic
    var localNftCollectibleId: Long
        get() = getPrefs().getLong("local_nft_collectible_id", 0L)
        set(v) = getPrefs().edit().putLong("local_nft_collectible_id", v).apply()

    @JvmStatic
    var localNftGiftId: Long
        get() = getPrefs().getLong("local_nft_gift_id", 0L)
        set(v) = getPrefs().edit().putLong("local_nft_gift_id", v).apply()

    @JvmStatic
    var localNftDocId: Long
        get() = getPrefs().getLong("local_nft_doc_id", 0L)
        set(v) = getPrefs().edit().putLong("local_nft_doc_id", v).apply()

    @JvmStatic
    var localNftPatternId: Long
        get() = getPrefs().getLong("local_nft_pattern_id", 0L)
        set(v) = getPrefs().edit().putLong("local_nft_pattern_id", v).apply()

    @JvmStatic
    var localNftCenterColor: Int
        get() = getPrefs().getInt("local_nft_center_color", 0x1E3A5F)
        set(v) = getPrefs().edit().putInt("local_nft_center_color", v).apply()

    @JvmStatic
    var localNftEdgeColor: Int
        get() = getPrefs().getInt("local_nft_edge_color", 0x0A1628)
        set(v) = getPrefs().edit().putInt("local_nft_edge_color", v).apply()

    @JvmStatic
    var localNftPatternColor: Int
        get() = getPrefs().getInt("local_nft_pattern_color", 0x60A5FA)
        set(v) = getPrefs().edit().putInt("local_nft_pattern_color", v).apply()

    @JvmStatic
    var localNftTextColor: Int
        get() = getPrefs().getInt("local_nft_text_color", 0xFFFFFF)
        set(v) = getPrefs().edit().putInt("local_nft_text_color", v).apply()

    // --- Backup / Export / Reset ---
    @JvmStatic
    fun exportJson(): String {
        val obj = JSONObject()
        for ((k, v) in getPrefs().all) {
            obj.put(k, v)
        }
        return obj.toString(2)
    }

    @JvmStatic
    fun importJson(json: String): Boolean {
        return try {
            val obj = JSONObject(json)
            val ed = getPrefs().edit()
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                when (val v = obj.get(k)) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Double -> ed.putFloat(k, v.toFloat())
                    is String -> ed.putString(k, v)
                }
            }
            ed.apply()
            true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun resetToDefaults() {
        getPrefs().edit().clear().apply()
        NeogramGlassEngine.applyFirstBootDefaults(force = true)
    }
}
