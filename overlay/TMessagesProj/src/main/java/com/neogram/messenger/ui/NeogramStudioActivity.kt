package com.neogram.messenger.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.enableAdBlock
import com.exteragram.messenger.plugins.PluginsController
import com.exteragram.messenger.plugins.ui.PluginsActivity
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.MainPreferencesActivity
import com.neogram.messenger.NeogramBackdropDrawable
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramFontEngine
import com.neogram.messenger.NeogramGhostController
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramHistoryDB
import com.neogram.messenger.NeogramLocalPremium
import com.neogram.messenger.NeogramPerformanceEngine
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.BuildVars
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.Cells.CheckBoxCell
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram Studio v5 — Clean, Minimalist, Effortless Control Center.
 * Streamlined so anyone can tailor Liquid Glass, Custom Wallpapers, 120Hz Motion Blur,
 * Performance Tier, Ghost Mode & Anti-Delete in seconds — without 50 confusing toggles!
 */
class NeogramStudioActivity : BasePreferencesActivity() {

    companion object {
        private const val REQ_PICK_CUSTOM_BG = 9412
    }

    enum class StudioItem {
        HERO_BANNER,
        // 1. Дизайн та Фон
        GLASS_PRESET,
        BACKDROP_THEME,
        CUSTOM_PHOTO_BG,
        CUSTOM_FONT,
        TRANSITION_BLUR,
        ADVANCED_GLASS,
        // 2. Плавність 120Hz та Оптимізація
        ANIM_PRESET,
        LIQUID_TEXT,
        PERF_MODE,
        POWER_SAVER,
        // 3. Приватність та Супер-Функції
        LOCAL_NFT_PREMIUM,
        GHOST_MODE,
        GHOST_DETAILS,
        VIEW_ONCE_CONTROL,
        ANTI_DELETE,
        VAULT_VIEW,
        INSTANT_PUSH,
        NOTIFY_SOURCES,
        DIAGNOSTICS_TEST,
        CONFIRM_CALL,
        AD_BLOCK,
        // 4. Плагіни та Система
        EXTERA_PLUGINS,
        EXTERA_ALL,
        RESET_DEFAULTS;

        val id: Int = ordinal + 1
    }

    private lateinit var heroBanner: NeogramHeroView

    override fun getTitle(): String = "Neogram Studio"

    override fun createView(context: Context): View {
        heroBanner = NeogramHeroView(context)
        return super.createView(context)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        heroBanner.refresh()
        items.add(UItem.asCustomShadow(heroBanner, 176).setId(StudioItem.HERO_BANNER.id))

        val presetName = NeogramConfig.GLASS_PRESET_NAMES[NeogramConfig.glassPreset].substringBefore(" (")
        val bgName = NeogramConfig.BACKDROP_THEME_NAMES[NeogramConfig.backdropTheme].substringBefore(" (")
        val recRes = NeogramBackdropDrawable.getRecommendedResolutionLabel(context)
        val hasCustom = NeogramBackdropDrawable.hasCustomWallpaper()

        // 1. ДИЗАЙН ТА LIQUID GLASS
        items.add(UItem.asHeader("Дизайн та Liquid Glass"))
        items.add(
            uButton(
                StudioItem.GLASS_PRESET,
                "Стиль Liquid Glass",
                icon = R.drawable.msg_theme,
                value = if (NeogramConfig.liquidGlassEverywhere) presetName else "Вимк.",
                subtext = "Відтінок скла та оптичного заломлення",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.BACKDROP_THEME,
                "Фон додатка",
                icon = R.drawable.msg_gallery,
                value = bgName,
                subtext = "За замовчуванням — чистий чорний AMOLED. Або обери преміум-градієнт",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.CUSTOM_PHOTO_BG,
                "Обрати своє фото на фон",
                icon = R.drawable.msg_gallery,
                value = if (hasCustom && NeogramConfig.backdropTheme == 6) "Активне" else "Галерея",
                subtext = "Рекомендовано для вашого екрана: $recRes (інший формат підлаштується автоматично)",
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.CUSTOM_FONT,
                "Фірмовий шрифт Neogram (Exo 2)",
                NeogramConfig.customGeometricFont,
                subtext = "Жирніший геометричний український шрифт у всьому додатку",
                icon = R.drawable.msg_edit,
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.TRANSITION_BLUR,
                "Розмиття при переходах (Motion Blur)",
                NeogramConfig.transitionMotionBlur,
                subtext = "М'яке кінематографічне розмиття фону при вході й виході з чатів",
                icon = R.drawable.msg_media,
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.ADVANCED_GLASS,
                "Тонке налаштування скла",
                icon = R.drawable.msg_settings,
                value = "${(NeogramConfig.glassOpacity * 100).toInt()}%",
                subtext = "Прозорість, заломлення, обводка та скляні бульбашки",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        // 2. ПЛАВНІСТЬ 120HZ ТА ОПТИМІЗАЦІЯ
        val animName = NeogramConfig.ANIM_PRESET_NAMES[NeogramConfig.animPreset].substringBefore(" (")
        val perfName = NeogramPerformanceEngine.PERF_MODE_NAMES[NeogramConfig.performanceMode].substringBefore(" (")
        items.add(UItem.asHeader("Плавність 120Hz та Оптимізація"))
        items.add(
            uButton(
                StudioItem.ANIM_PRESET,
                "Профіль анімацій",
                icon = R.drawable.msg_speed,
                value = animName,
                subtext = "Пружинна фізика свайпів, відкриття чатів і 120Hz",
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.LIQUID_TEXT,
                "120Hz Анімація тексту та рідкий курсор",
                NeogramConfig.liquidTextAnim,
                subtext = "Плавна поява літер, кристалічний розпад при видаленні й ртутний курсор",
                icon = R.drawable.msg_edit,
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.PERF_MODE,
                "Профіль продуктивності",
                icon = R.drawable.msg_speed,
                value = perfName,
                subtext = NeogramPerformanceEngine.getDeviceTierSummary(),
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.POWER_SAVER,
                "Енергозбереження (працює в обох профілях)",
                NeogramConfig.powerSaverEnabled,
                subtext = "Вимикає анімовані стікери, емодзі, автозапуск відео/GIF, частинки та важкий блюр",
                icon = R.drawable.msg_speed,
                searchable = false
            )
        )
        items.add(UItem.asShadow("Обери «Легкий» для слабких телефонів або «Ідеал» для флагманів 120Hz. Енергозбереження працює окремо в будь-якому з цих профілів."))

        // 3. ПРИВАТНІСТЬ ТА СУПЕР-ФУНКЦІЇ
        val stats = NeogramHistoryDB.getStats()
        val ghostLvl = NeogramConfig.effectiveGhostModeLevel()
        val ghostShort = when (ghostLvl) {
            1 -> "1. Читання"
            2 -> "2. +Реакції"
            3 -> "3. Повний"
            else -> "Вимк."
        }
        val nftVal = when {
            NeogramLocalPremium.hasLocalNft() -> NeogramConfig.localNftTitle
            NeogramConfig.localPremiumEnabled -> "Premium ON"
            else -> "Вимк."
        }
        val batteryExempt = isIgnoringBatteryOptimizations()
        items.add(UItem.asHeader("Приватність та Супер-Функції"))
        items.add(
            uButton(
                StudioItem.LOCAL_NFT_PREMIUM,
                "Локальний Premium та NFT-профіль",
                icon = R.drawable.msg_gift_premium,
                value = nftVal,
                subtext = "Справжні NFT Telegram (і нові за посиланням t.me/nft/...) + Premium локально",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.GHOST_MODE,
                "Режим Привида (3 режими)",
                icon = R.drawable.msg_secret,
                value = ghostShort,
                subtext = "1. До відповіді/реакції · 2. Не читати взагалі · 3. Абсолютний невидимка",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.GHOST_DETAILS,
                "Деталі Режиму Привида",
                icon = R.drawable.msg_secret,
                value = if (ghostLvl > 0) "ON" else "OFF",
                subtext = "Опис усіх 3 режимів і примусовий offline",
                searchable = false
            )
        )
        val voShort = when (NeogramConfig.viewOnceMode) {
            0 -> "1. Стандарт"
            1 -> "2. Фантомний"
            else -> "3. Невидимий"
        }
        items.add(
            uButton(
                StudioItem.VIEW_ONCE_CONTROL,
                "Контроль одноразових сповіщень",
                icon = R.drawable.msg_gallery,
                value = voShort,
                subtext = "1. Стандарт · 2. Фантомний (для інших відкрите, в тебе збережене) · 3. Невидимий (завжди)",
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.ANTI_DELETE,
                "Антивидалення та Історія редагувань",
                NeogramConfig.antiDeleteEnabled,
                subtext = "100% збереження видалених соо з міткою 🗑 (свої видалення працюють!)",
                icon = R.drawable.msg_delete,
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.VAULT_VIEW,
                "Сховище видалених повідомлень",
                icon = R.drawable.msg_archive,
                value = "${stats.first} соо · ${stats.second} ред.",
                subtext = "Перегляд збережених повідомлень і стиль мітки",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.INSTANT_PUSH,
                "Миттєві сповіщення (Фон без обмежень)",
                icon = R.drawable.msg_notifications,
                value = if (batteryExempt) "Активно ✓" else "Увімкнути",
                subtext = "Прямий фоновий сокет Telegram — повідомлення приходять миттєво без затримок",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.NOTIFY_SOURCES,
                "Звідки приходять сповіщення",
                icon = R.drawable.msg_folders,
                value = NeogramConfig.getNotifyFilterSummary(),
                subtext = "Налаштуй окремо: Особисті (ЛС), Групи, Канали та Боти",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.DIAGNOSTICS_TEST,
                "Тест та Діагностика функцій",
                icon = R.drawable.msg_info,
                accent = true,
                value = "Перевірити",
                subtext = "Перевіряє Привида, Push-сокет, Одноразові медіа, Сховище, 120Hz і показує, як усе працює",
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.CONFIRM_CALL,
                "Захист від випадкових дзвінків",
                NeogramConfig.confirmBeforeCall,
                subtext = "Питає підтвердження перед початком дзвінка",
                icon = R.drawable.msg_calls,
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.AD_BLOCK,
                "Приховати рекламу в каналах",
                enableAdBlock,
                subtext = "Автоматично прибирає спонсорські повідомлення",
                icon = R.drawable.msg_block,
                searchable = false
            )
        )
        items.add(UItem.asShadow("HD-медіа, прискорення завантажень, обхід заборони скріншотів і 120Hz вже увімкнені автоматично."))

        // 4. ПЛАГІНИ ТА РОЗШИРЕНЕ
        items.add(UItem.asHeader("Плагіни та Система"))
        if (PluginsController.isPluginEngineSupported()) {
            items.add(
                uButton(
                    StudioItem.EXTERA_PLUGINS,
                    "Python Плагіни (.plugin)",
                    icon = R.drawable.msg_plugins,
                    subtext = "Встановлення та керування зовнішніми плагінами",
                    searchable = false
                )
            )
        }
        items.add(
            uButton(
                StudioItem.EXTERA_ALL,
                "Усі налаштування ядра exteraGram",
                icon = R.drawable.msg_settings,
                subtext = "Іконки, загальні, чати, бекап",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.RESET_DEFAULTS,
                "Скинути до стандартних Neogram",
                icon = R.drawable.msg_reset,
                red = true,
                searchable = false
            )
        )
        items.add(UItem.asShadow("Neogram v${BuildVars.BUILD_VERSION_STRING} · Open Source Liquid Glass Telegram"))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > StudioItem.entries.size) return
        NeogramGlassEngine.hapticTap(view)
        when (StudioItem.entries[item.id - 1]) {
            StudioItem.HERO_BANNER -> {
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.info,
                    "Neogram ${BuildVars.BUILD_VERSION_STRING}",
                    NeogramPerformanceEngine.getDeviceTierSummary()
                ).show()
            }
            StudioItem.GLASS_PRESET -> {
                showListDialog(item, NeogramConfig.GLASS_PRESET_NAMES, "Стиль Liquid Glass", NeogramConfig.glassPreset) { idx ->
                    NeogramConfig.liquidGlassEverywhere = true
                    NeogramConfig.glassPreset = idx
                    heroBanner.refresh()
                    parentLayout?.rebuildFragments(0)
                }
            }
            StudioItem.BACKDROP_THEME -> {
                showListDialog(item, NeogramConfig.BACKDROP_THEME_NAMES, "Фон додатка", NeogramConfig.backdropTheme) { idx ->
                    if (idx == 6 && !NeogramBackdropDrawable.hasCustomWallpaper()) {
                        launchCustomPhotoPicker()
                    } else {
                        NeogramConfig.backdropTheme = idx
                        parentLayout?.rebuildFragments(0)
                    }
                }
            }
            StudioItem.CUSTOM_PHOTO_BG -> launchCustomPhotoPicker()
            StudioItem.CUSTOM_FONT -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramConfig.customGeometricFont = it
                    NeogramFontEngine.clearCache()
                    parentLayout?.rebuildFragments(0)
                }
            }
            StudioItem.TRANSITION_BLUR -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.transitionMotionBlur = it }
            StudioItem.ADVANCED_GLASS -> presentFragment(NeogramGlassActivity())
            StudioItem.ANIM_PRESET -> {
                showListDialog(item, NeogramConfig.ANIM_PRESET_NAMES, "Профіль плавності 120Hz", NeogramConfig.animPreset) { idx ->
                    NeogramConfig.animPreset = idx
                }
            }
            StudioItem.LIQUID_TEXT -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.liquidTextAnim = it }
            StudioItem.PERF_MODE -> {
                showListDialog(item, NeogramPerformanceEngine.PERF_MODE_NAMES, "Профіль продуктивності", NeogramConfig.performanceMode) { idx ->
                    NeogramConfig.performanceMode = idx
                    NeogramGlassEngine.applyOnePlus120Hz(parentActivity)
                    heroBanner.refresh()
                    parentLayout?.rebuildFragments(0)
                }
            }
            StudioItem.POWER_SAVER -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramPerformanceEngine.applyPowerSaverState(it)
                    NeogramGlassEngine.applyOnePlus120Hz(parentActivity)
                    heroBanner.refresh()
                    parentLayout?.rebuildFragments(0)
                }
            }
            StudioItem.LOCAL_NFT_PREMIUM -> presentFragment(NeogramNftProfileActivity())
            StudioItem.GHOST_MODE -> {
                showListDialog(
                    item,
                    NeogramGhostController.GHOST_MODE_NAMES,
                    "Режим Привида (3 режими)",
                    NeogramConfig.effectiveGhostModeLevel()
                ) { idx ->
                    NeogramGhostController.setGhostModeLevel(currentAccount, idx)
                    heroBanner.refresh()
                    listView.adapter?.update(true)
                    BulletinFactory.of(this).createSimpleBulletin(
                        R.raw.done,
                        NeogramGhostController.GHOST_MODE_NAMES[idx]
                    ).show()
                }
            }
            StudioItem.GHOST_DETAILS -> presentFragment(NeogramGhostActivity())
            StudioItem.VIEW_ONCE_CONTROL -> {
                showListDialog(
                    item,
                    NeogramConfig.VIEW_ONCE_MODE_NAMES,
                    "Контроль одноразових сповіщень",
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
            StudioItem.ANTI_DELETE -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramConfig.antiDeleteEnabled = it
                    NeogramConfig.saveEditHistory = it
                }
            }
            StudioItem.VAULT_VIEW -> presentFragment(NeogramVaultActivity())
            StudioItem.INSTANT_PUSH -> requestIgnoreBatteryOptimizations()
            StudioItem.NOTIFY_SOURCES -> showNotifySourcesDialog()
            StudioItem.DIAGNOSTICS_TEST -> presentFragment(NeogramDiagnosticsActivity())
            StudioItem.CONFIRM_CALL -> toggleBooleanSettingAndRefresh(item) { NeogramConfig.confirmBeforeCall = it }
            StudioItem.AD_BLOCK -> {
                toggleBooleanSettingAndRefresh(item) {
                    enableAdBlock = it
                    NeogramConfig.hideSponsoredMessages = it
                }
            }
            StudioItem.EXTERA_PLUGINS -> presentFragment(PluginsActivity())
            StudioItem.EXTERA_ALL -> presentFragment(MainPreferencesActivity())
            StudioItem.RESET_DEFAULTS -> {
                AlertDialog.Builder(context, resourceProvider)
                    .setTitle("Скинути налаштування Neogram?")
                    .setMessage("Повернути чистий чорний фон, стандартний Liquid Glass та 120Hz оптимізацію?")
                    .setPositiveButton("Скинути") { _, _ ->
                        NeogramConfig.resetToDefaults()
                        heroBanner.refresh()
                        listView.adapter?.update(true)
                        parentLayout?.rebuildFragments(0)
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Налаштування скинуто").show()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
            }
        }
    }

    private fun showNotifySourcesDialog() {
        val ctx = context ?: return
        val labels = arrayOf(
            "Особисті чати (ЛС)",
            "Групи",
            "Канали",
            "Боти"
        )
        val checked = booleanArrayOf(
            NeogramConfig.notifyDMs,
            NeogramConfig.notifyGroups,
            NeogramConfig.notifyChannels,
            NeogramConfig.notifyBots
        )
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4f), 0, dp(4f))
        }
        labels.forEachIndexed { idx, title ->
            val cell = CheckBoxCell(ctx, 1, resourceProvider).apply {
                setText(title, "", checked[idx], idx < labels.lastIndex)
                setOnClickListener {
                    checked[idx] = !checked[idx]
                    setChecked(checked[idx], true)
                }
            }
            box.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48))
        }
        AlertDialog.Builder(ctx, resourceProvider)
            .setTitle("Звідки приходять сповіщення")
            .setView(box)
            .setPositiveButton("Зберегти") { _, _ ->
                NeogramConfig.notifyDMs = checked[0]
                NeogramConfig.notifyGroups = checked[1]
                NeogramConfig.notifyChannels = checked[2]
                NeogramConfig.notifyBots = checked[3]
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.done,
                    "Сповіщення: ${NeogramConfig.getNotifyFilterSummary()}"
                ).show()
            }
            .setNegativeButton("Скасувати", null)
            .show()
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        return try {
            val ctx = context ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
            } else true
        } catch (_: Throwable) {
            false
        }
    }

    private fun requestIgnoreBatteryOptimizations() {
        NeogramGlassEngine.ensureDirectPushConnection()
        val ctx = context ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !isIgnoringBatteryOptimizations()) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${ctx.packageName}")
                }
                startActivityForResult(intent, 9413)
            } else {
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.done,
                    "Миттєві сповіщення вже активні",
                    "Прямий фоновий сокет Telegram працює без обмежень"
                ).show()
            }
        } catch (_: Throwable) {
            try {
                startActivityForResult(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), 9413)
            } catch (_: Throwable) {
            }
        }
    }

    private fun launchCustomPhotoPicker() {
        try {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            startActivityForResult(Intent.createChooser(intent, "Оберіть фото для фону Neogram"), REQ_PICK_CUSTOM_BG)
        } catch (_: Throwable) {
            BulletinFactory.of(this).createErrorBulletin("Не вдалося відкрити галерею").show()
        }
    }

    override fun onActivityResultFragment(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResultFragment(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_CUSTOM_BG && resultCode == Activity.RESULT_OK) {
            val uri = data?.data ?: return
            val ctx = context ?: return
            if (NeogramBackdropDrawable.importCustomWallpaper(ctx, uri)) {
                listView.adapter?.update(true)
                parentLayout?.rebuildFragments(0)
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.done,
                    "Власний фон застосовано",
                    "Підлаштовано під ${NeogramBackdropDrawable.getRecommendedResolutionLabel(ctx)}"
                ).show()
            } else {
                BulletinFactory.of(this).createErrorBulletin("Помилка обробки зображення").show()
            }
        }
    }

    private class NeogramHeroView(context: Context) : LinearLayout(context) {
        private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = AndroidUtilities.dpf2(0.95f)
        }
        private val planePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF8FFFFFF.toInt() }
        private val planeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xA094B8DC.toInt() }
        private val planePath = android.graphics.Path()
        private val foldPath = android.graphics.Path()
        private val titleView: TextView
        private val subtitleView: TextView

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setWillNotDraw(false)
            setPadding(dp(20f), dp(92f), dp(20f), dp(8f))

            titleView = TextView(context).apply {
                text = "Neogram"
                textSize = 23f
                typeface = AndroidUtilities.bold()
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            }
            addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

            subtitleView = TextView(context).apply {
                textSize = 12.5f
                gravity = Gravity.CENTER
                setTextColor(0xA8CBD5E1.toInt())
            }
            addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 4f, 0f, 4f))
            refresh()
        }

        fun refresh() {
            val lvl = NeogramConfig.effectiveGhostModeLevel()
            val ghostTxt = if (lvl > 0) "Ghost $lvl" else "Ghost OFF"
            val modeTxt = when {
                NeogramConfig.powerSaverEnabled -> "Eco Saver"
                NeogramConfig.performanceMode == NeogramPerformanceEngine.MODE_IDEAL -> "Ідеал 120Hz"
                else -> "Легкий"
            }
            subtitleView.text = "v${BuildVars.BUILD_VERSION_STRING}  ·  Liquid Glass  ·  $modeTxt  ·  $ghostTxt"
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val rad = dp(35f).toFloat()
            val cx = width * 0.5f
            val cy = dp(48f).toFloat()

            val accent = NeogramGlassEngine.getPresetPrimaryAccent()
            orbPaint.shader = LinearGradient(
                cx - rad, cy - rad, cx + rad, cy + rad,
                intArrayOf(
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFF38BDF8.toInt(), accent, 0.35f), 54),
                    0x20151C28
                ),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, rad, orbPaint)

            rimPaint.shader = LinearGradient(
                cx - rad, cy - rad, cx + rad, cy + rad,
                intArrayOf(0xAAFFFFFF.toInt(), 0x24FFFFFF, 0x58FFFFFF),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, rad, rimPaint)

            val s = rad * 1.45f
            val left = cx - s * 0.5f
            val top = cy - s * 0.5f
            planePath.reset()
            planePath.moveTo(left + s * 0.78f, top + s * 0.25f)
            planePath.lineTo(left + s * 0.20f, top + s * 0.49f)
            planePath.lineTo(left + s * 0.44f, top + s * 0.58f)
            planePath.close()
            canvas.drawPath(planePath, planePaint)

            planePath.reset()
            planePath.moveTo(left + s * 0.78f, top + s * 0.25f)
            planePath.lineTo(left + s * 0.51f, top + s * 0.62f)
            planePath.lineTo(left + s * 0.65f, top + s * 0.76f)
            planePath.close()
            canvas.drawPath(planePath, planePaint)

            foldPath.reset()
            foldPath.moveTo(left + s * 0.78f, top + s * 0.25f)
            foldPath.lineTo(left + s * 0.44f, top + s * 0.58f)
            foldPath.lineTo(left + s * 0.47f, top + s * 0.71f)
            foldPath.lineTo(left + s * 0.51f, top + s * 0.62f)
            foldPath.close()
            canvas.drawPath(foldPath, planeShadowPaint)
        }
    }
}
