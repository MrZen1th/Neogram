package com.neogram.messenger.ui

import android.content.ClipboardManager
import android.content.Context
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
import com.exteragram.messenger.plugins.PluginsController
import com.exteragram.messenger.plugins.ui.PluginsActivity
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.preferences.GeneralPreferencesActivity
import com.exteragram.messenger.preferences.appearance.AppearancePreferencesActivity
import com.exteragram.messenger.preferences.chats.ChatsPreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGhostController
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramHistoryDB
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.BuildVars
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram Studio — Central command hub for Liquid Glass, Ghost Mode,
 * Anti-Delete Vault, 120Hz Animations, and Full Customization.
 */
class NeogramStudioActivity : BasePreferencesActivity() {

    enum class StudioItem {
        HERO_BANNER,
        QUICK_GHOST,
        QUICK_LIQUID_GLASS,
        QUICK_ANTIDELETE,
        CAT_GLASS,
        CAT_GHOST,
        CAT_VAULT,
        CAT_ANIMATIONS,
        CAT_CHATS,
        EXTERA_APPEARANCE,
        EXTERA_GENERAL,
        EXTERA_CHATS,
        EXTERA_PLUGINS,
        BACKUP_EXPORT,
        BACKUP_IMPORT,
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
        items.add(UItem.asCustomShadow(heroBanner, 186).setId(StudioItem.HERO_BANNER.id))

        items.add(UItem.asHeader("Швидке керування"))
        items.add(
            uCheck(
                StudioItem.QUICK_GHOST,
                "Режим Привида (Ghost Mode)",
                NeogramConfig.ghostModeEnabled,
                subtext = if (NeogramConfig.ghostModeEnabled) "Активний — ти повністю невидимий" else "Читання, сторіс, набір тексту та онлайн приховані",
                icon = R.drawable.msg_secret,
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.QUICK_LIQUID_GLASS,
                "Liquid Glass повсюди",
                NeogramConfig.liquidGlassEverywhere,
                subtext = "AGSL оптичне заломлення, RGB-дисперсія та прозоре скло",
                icon = R.drawable.msg_theme,
                searchable = false
            )
        )
        items.add(
            uCheck(
                StudioItem.QUICK_ANTIDELETE,
                "Антивидалення повідомлень",
                NeogramConfig.antiDeleteEnabled,
                subtext = "Зберігає всі видалені соо та історію редагувань",
                icon = R.drawable.msg_delete,
                searchable = false
            )
        )
        items.add(UItem.asShadow("Усі перемикачі застосовуються миттєво. На OnePlus 12 працює нативний 120Hz AGSL рендер."))

        val stats = NeogramHistoryDB.getStats()
        val presetName = NeogramConfig.GLASS_PRESET_NAMES[NeogramConfig.glassPreset].substringBefore(" (")

        items.add(UItem.asHeader("Студія Neogram"))
        items.add(
            uButton(
                StudioItem.CAT_GLASS,
                "Liquid Glass & Скло",
                icon = R.drawable.msg_theme,
                value = presetName,
                subtext = "Прозорість, заломлення, хроматика, гіро-відблиск, скляні бульбашки",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.CAT_GHOST,
                "Режим Привида (Детально)",
                icon = R.drawable.msg_secret,
                value = if (NeogramConfig.ghostModeEnabled) "ON" else "OFF",
                subtext = "Не читати чати, анонімні сторіс, прихований онлайн і набір",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.CAT_VAULT,
                "Сховище видалених та Антивидалення",
                icon = R.drawable.msg_archive,
                value = "${stats.first} соо · ${stats.second} ред.",
                subtext = "Перегляд збережених видалених соо, скріншоти, одноразові медіа",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.CAT_ANIMATIONS,
                "Анімації 120Hz та Вібро",
                icon = R.drawable.msg_speed,
                value = if (NeogramConfig.force120Hz) "120 Hz" else "Auto",
                subtext = "Spring-фізика, OnePlus 12 LTPO 120Hz, пружні переходи",
                searchable = false
            )
        )
        items.add(
            uButton(
                StudioItem.CAT_CHATS,
                "Супер-кастомізація та Чати",
                icon = R.drawable.msg_discussion,
                value = "Neogram+",
                subtext = "Заголовок, секунди, швидкість завантаження, AdBlock, HD медіа",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("База exteraGram 13.2.2"))
        items.add(uButton(StudioItem.EXTERA_APPEARANCE, "Зовнішній вигляд та Іконки", icon = R.drawable.msg_gallery, searchable = false))
        items.add(uButton(StudioItem.EXTERA_GENERAL, "Загальні налаштування", icon = R.drawable.msg_settings, searchable = false))
        items.add(uButton(StudioItem.EXTERA_CHATS, "Розширені чати", icon = R.drawable.msg_msgbubble3, searchable = false))
        if (PluginsController.isPluginEngineSupported()) {
            items.add(uButton(StudioItem.EXTERA_PLUGINS, "Python Плагіни", icon = R.drawable.msg_plugins, searchable = false))
        }
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Профіль та Бекап"))
        items.add(uButton(StudioItem.BACKUP_EXPORT, "Скопіювати конфіг Neogram (JSON)", icon = R.drawable.msg_copy, searchable = false))
        items.add(uButton(StudioItem.BACKUP_IMPORT, "Імпортувати конфіг з буфера", icon = R.drawable.msg_download, searchable = false))
        items.add(uButton(StudioItem.RESET_DEFAULTS, "Скинути до ідеальних Neogram", icon = R.drawable.msg_reset, red = true, searchable = false))
        items.add(UItem.asShadow("Neogram v${BuildVars.BUILD_VERSION_STRING} (exteraGram 13.2.2 Core) · Побудовано спеціально для OnePlus 12"))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id <= 0 || item.id > StudioItem.entries.size) return
        NeogramGlassEngine.hapticTap(view)
        when (StudioItem.entries[item.id - 1]) {
            StudioItem.HERO_BANNER -> {
                val stats = NeogramHistoryDB.getStats()
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.info,
                    "Neogram v${BuildVars.BUILD_VERSION_STRING}",
                    "Liquid Glass AGSL · 120Hz · Збережено ${stats.first} видалених соо"
                ).show()
            }
            StudioItem.QUICK_GHOST -> {
                val enabled = NeogramGhostController.toggleGhostMode(currentAccount)
                item.setChecked(enabled)
                heroBanner.refresh()
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.info,
                    if (enabled) "Режим Привида увімкнено" else "Режим Привида вимкнено",
                    if (enabled) "Ти повністю невидимий в чатах і сторіс" else "Звичайний режим активності"
                ).show()
            }
            StudioItem.QUICK_LIQUID_GLASS -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.liquidGlassEverywhere = it }
                heroBanner.refresh()
                parentLayout?.rebuildFragments(0)
            }
            StudioItem.QUICK_ANTIDELETE -> {
                toggleBooleanSettingAndRefresh(item) { NeogramConfig.antiDeleteEnabled = it }
            }
            StudioItem.CAT_GLASS -> presentFragment(NeogramGlassActivity())
            StudioItem.CAT_GHOST -> presentFragment(NeogramGhostActivity())
            StudioItem.CAT_VAULT -> presentFragment(NeogramVaultActivity())
            StudioItem.CAT_ANIMATIONS -> presentFragment(NeogramAnimationsActivity())
            StudioItem.CAT_CHATS -> presentFragment(NeogramChatsActivity())
            StudioItem.EXTERA_APPEARANCE -> presentFragment(AppearancePreferencesActivity())
            StudioItem.EXTERA_GENERAL -> presentFragment(GeneralPreferencesActivity())
            StudioItem.EXTERA_CHATS -> presentFragment(ChatsPreferencesActivity())
            StudioItem.EXTERA_PLUGINS -> presentFragment(PluginsActivity())
            StudioItem.BACKUP_EXPORT -> {
                val json = NeogramConfig.exportJson()
                AndroidUtilities.addToClipboard(json)
                BulletinFactory.of(this).createCopyBulletin("Конфіг Neogram скопійовано в буфер!").show()
            }
            StudioItem.BACKUP_IMPORT -> {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = cm?.primaryClip?.getItemAt(0)?.text?.toString()
                if (clip != null && NeogramConfig.importJson(clip)) {
                    heroBanner.refresh()
                    listView.adapter?.update(true)
                    parentLayout?.rebuildFragments(0)
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Конфіг Neogram успішно імпортовано!").show()
                } else {
                    BulletinFactory.of(this).createErrorBulletin("У буфері обміну немає валідного JSON Neogram").show()
                }
            }
            StudioItem.RESET_DEFAULTS -> {
                AlertDialog.Builder(context, resourceProvider)
                    .setTitle("Скинути налаштування Neogram?")
                    .setMessage("Повернути всі параметри Liquid Glass, Привида та 120Hz до початкових?")
                    .setPositiveButton("Скинути") { _, _ ->
                        NeogramConfig.resetToDefaults()
                        heroBanner.refresh()
                        listView.adapter?.update(true)
                        parentLayout?.rebuildFragments(0)
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Налаштування Neogram скинуто").show()
                    }
                    .setNegativeButton("Скасувати", null)
                    .show()
            }
        }
    }

    /**
     * Ultra-Minimalist Floating Crystal Glass Icon Header for Neogram Studio
     * (Crisp machined crystal look — zero muddy/soapy clutter).
     */
    private class NeogramHeroView(context: Context) : LinearLayout(context) {
        private val iconBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val iconRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = AndroidUtilities.dpf2(1.0f)
        }
        private val planePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xF5FFFFFF.toInt()
            style = Paint.Style.FILL
        }
        private val planeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x90CBD5E1.toInt()
            style = Paint.Style.FILL
        }
        private val iconRect = RectF()
        private val planePath = android.graphics.Path()
        private val foldPath = android.graphics.Path()
        private val titleView: TextView
        private val subtitleView: TextView
        private val statusView: TextView

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setWillNotDraw(false)
            setPadding(dp(20f), dp(94f), dp(20f), dp(8f))

            titleView = TextView(context).apply {
                text = "Neogram"
                textSize = 23f
                typeface = AndroidUtilities.bold()
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            }
            addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

            subtitleView = TextView(context).apply {
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(0x99E2E8F0.toInt())
            }
            addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 3f, 0f, 6f))

            statusView = TextView(context).apply {
                textSize = 11.5f
                gravity = Gravity.CENTER
                setTextColor(0xCCE2E8F0.toInt())
            }
            addView(statusView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
            refresh()
        }

        fun refresh() {
            val ghostTxt = if (NeogramConfig.ghostModeEnabled) "Ghost ON" else "Ghost OFF"
            val glassTxt = if (NeogramConfig.liquidGlassEverywhere) "Crystal Glass" else "Standard"
            val hzTxt = if (NeogramConfig.force120Hz) "120Hz Spring" else "Auto Hz"
            subtitleView.text = "${BuildVars.BUILD_VERSION_STRING} · OnePlus 12 Edition"
            statusView.text = "$glassTxt  ·  $ghostTxt  ·  $hzTxt"
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val boxSize = dp(72f).toFloat()
            val left = (width - boxSize) * 0.5f
            val top = dp(12f).toFloat()
            iconRect.set(left, top, left + boxSize, top + boxSize)
            val rad = dp(20f).toFloat()

            val accent = NeogramGlassEngine.getPresetPrimaryAccent()
            iconBoxPaint.shader = LinearGradient(
                iconRect.left, iconRect.top, iconRect.right, iconRect.bottom,
                intArrayOf(
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(Color.WHITE, accent, 0.16f), 58),
                    0x20181C22,
                    0x380E1116
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(iconRect, rad, rad, iconBoxPaint)

            iconRimPaint.shader = LinearGradient(
                iconRect.left, iconRect.top, iconRect.right, iconRect.bottom,
                intArrayOf(
                    0xCCFFFFFF.toInt(),
                    ColorUtils.setAlphaComponent(accent, 90),
                    0x44FFFFFF
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(iconRect, rad, rad, iconRimPaint)

            // Crisp minimalist paper-plane glyph centered inside crystal icon
            val s = boxSize
            planePath.reset()
            planePath.moveTo(left + s * 0.76f, top + s * 0.27f)
            planePath.lineTo(left + s * 0.22f, top + s * 0.49f)
            planePath.lineTo(left + s * 0.44f, top + s * 0.57f)
            planePath.close()
            canvas.drawPath(planePath, planePaint)

            planePath.reset()
            planePath.moveTo(left + s * 0.76f, top + s * 0.27f)
            planePath.lineTo(left + s * 0.50f, top + s * 0.61f)
            planePath.lineTo(left + s * 0.64f, top + s * 0.75f)
            planePath.close()
            canvas.drawPath(planePath, planePaint)

            foldPath.reset()
            foldPath.moveTo(left + s * 0.76f, top + s * 0.27f)
            foldPath.lineTo(left + s * 0.44f, top + s * 0.57f)
            foldPath.lineTo(left + s * 0.47f, top + s * 0.71f)
            foldPath.lineTo(left + s * 0.50f, top + s * 0.61f)
            foldPath.close()
            canvas.drawPath(foldPath, planeShadowPaint)
        }
    }
}
