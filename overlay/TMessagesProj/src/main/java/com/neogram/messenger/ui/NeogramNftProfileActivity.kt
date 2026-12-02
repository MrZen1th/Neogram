package com.neogram.messenger.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramLocalPremium
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.AndroidUtilities.dpf2
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram v8 Visual Telegram NFT Gift-Store Showcase & Local Premium Studio!
 *  - 3-Column visual NFT Gift Showcase Grid (like Telegram's Send Gift / Collectibles picker!)
 *  - Mix ANY NFT model with ANY of 16 Official Telegram Backdrop/Rarity themes + custom `#` number!
 *  - Also supports ANY live `t.me/nft/<Slug>-<Num>` URL (automatically supports newly released NFTs!)
 *  - 100% local & visual-only (strictly visible on your device).
 */
class NeogramNftProfileActivity : BasePreferencesActivity() {

    enum class NftItem {
        LOCAL_PREMIUM,
        CUSTOM_NFT_LINK,
        CUSTOM_BACKDROP,
        CUSTOM_NUMBER,
        CLEAR_NFT,
        GRID_SHOWCASE;

        val id: Int = ordinal + 1
    }

    private var gridContainer: LinearLayout? = null

    override fun getTitle(): String = "Вітрина NFT та Premium"

    override fun createView(context: Context): View {
        gridContainer = buildNftShowcaseGrid(context)
        return super.createView(context)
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
        items.add(UItem.asHeader("Кастомізація активної NFT"))
        items.add(
            uButton(
                NftItem.CUSTOM_NFT_LINK,
                "Будь-яка NFT за посиланням (t.me/nft/...)",
                icon = R.drawable.msg_link,
                value = "Додати",
                subtext = "Активна: $activeTitle · підтримує навіть найновіші колекції Telegram",
                searchable = false
            )
        )
        if (hasNft) {
            items.add(
                uButton(
                    NftItem.CUSTOM_BACKDROP,
                    "Змінити фон і рідкість NFT",
                    icon = R.drawable.msg_palette,
                    value = "16 фонів",
                    subtext = "Onyx Black 0.5%, Midnight, Sapphire, Ruby, Gold, Cyber Cyan та інші",
                    searchable = false
                )
            )
            items.add(
                uButton(
                    NftItem.CUSTOM_NUMBER,
                    "Змінити номер колекційного NFT (#)",
                    icon = R.drawable.msg_edit,
                    value = "#${activeTitle.substringAfter("#", "1")}",
                    subtext = "Постав будь-який красивий номер (#1, #7, #777...)",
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
        items.add(UItem.asShadow("Натисни на будь-яку картку NFT на вітрині нижче — офіційна 3D-модель та патерн завантажаться миттєво:"))

        items.add(UItem.asHeader("Вітрина оригінальних NFT Telegram"))
        gridContainer?.let { grid ->
            refreshGridHighlight(grid)
            val rows = (NeogramLocalPremium.CURATED_NFTS.size + 2) / 3
            val totalHeightDp = rows * 134 + 16
            items.add(UItem.asCustomShadow(grid, totalHeightDp).setId(NftItem.GRID_SHOWCASE.id))
        }
        items.add(UItem.asShadow())
    }

    private fun buildNftShowcaseGrid(ctx: Context): LinearLayout {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10f), dp(6f), dp(10f), dp(10f))
        }
        val nfts = NeogramLocalPremium.CURATED_NFTS
        var i = 0
        while (i < nfts.size) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 3f
            }
            for (col in 0 until 3) {
                val idx = i + col
                if (idx < nfts.size) {
                    val preset = nfts[idx]
                    val card = NftGiftCardView(ctx, preset).apply {
                        setOnClickListener { v ->
                            NeogramGlassEngine.hapticTap(v)
                            equipSlug(preset.slug)
                        }
                    }
                    val lp = LinearLayout.LayoutParams(0, dp(124f), 1f).apply {
                        setMargins(dp(4f), dp(5f), dp(4f), dp(5f))
                    }
                    row.addView(card, lp)
                } else {
                    row.addView(View(ctx), LinearLayout.LayoutParams(0, dp(124f), 1f))
                }
            }
            root.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            i += 3
        }
        return root
    }

    private fun refreshGridHighlight(root: LinearLayout) {
        val activeSlug = NeogramConfig.localNftSlug
        for (r in 0 until root.childCount) {
            val row = root.getChildAt(r) as? LinearLayout ?: continue
            for (c in 0 until row.childCount) {
                val card = row.getChildAt(c) as? NftGiftCardView ?: continue
                card.setSelectedNft(activeSlug.equals(card.preset.slug, ignoreCase = true))
            }
        }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        NeogramGlassEngine.hapticTap(view)
        when (item.id) {
            NftItem.LOCAL_PREMIUM.id -> {
                toggleBooleanSettingAndRefresh(item) {
                    NeogramLocalPremium.setLocalPremium(currentAccount, it)
                }
            }
            NftItem.CUSTOM_NFT_LINK.id -> showCustomNftDialog()
            NftItem.CUSTOM_BACKDROP.id -> showBackdropPickerDialog()
            NftItem.CUSTOM_NUMBER.id -> showCustomNumberDialog()
            NftItem.CLEAR_NFT.id -> {
                NeogramLocalPremium.clearLocalNft(currentAccount)
                gridContainer?.let { refreshGridHighlight(it) }
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Локальну NFT знято").show()
            }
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
            gridContainer?.let { refreshGridHighlight(it) }
            listView.adapter?.update(true)
            if (ok) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, msg).show()
            } else {
                BulletinFactory.of(this).createErrorBulletin(msg).show()
            }
        }
    }

    /**
     * Visual Gift-Store Collectible Card (radial backdrop gradient + rarity badge + icon + title).
     */
    private class NftGiftCardView(
        ctx: Context,
        val preset: NeogramLocalPremium.NftPreset
    ) : FrameLayout(ctx) {

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
        private val rect = RectF()
        private var selectedNft = false

        init {
            setWillNotDraw(false)
            isClickable = true
            isFocusable = true

            val rarityView = TextView(ctx).apply {
                text = preset.rarityLabel
                textSize = 9.5f
                typeface = AndroidUtilities.bold()
                setTextColor(0xEEFFFFFF.toInt())
                setPadding(dp(6f), dp(2f), dp(6f), dp(2f))
            }
            addView(
                rarityView,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(6f)
                    rightMargin = dp(6f)
                }
            )

            val content = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6f), dp(22f), dp(6f), dp(8f))
            }
            val emojiView = TextView(ctx).apply {
                text = preset.emoji
                textSize = 34f
                gravity = Gravity.CENTER
            }
            val titleView = TextView(ctx).apply {
                text = preset.label
                textSize = 11.5f
                typeface = AndroidUtilities.bold()
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(Color.WHITE)
            }
            content.addView(emojiView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            content.addView(
                titleView,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(6f)
                }
            )
            addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        fun setSelectedNft(selected: Boolean) {
            if (selectedNft != selected) {
                selectedNft = selected
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 4f || h <= 4f) return
            val rad = dpf2(16f)
            rect.set(dpf2(1f), dpf2(1f), w - dpf2(1f), h - dpf2(1f))

            bgPaint.shader = RadialGradient(
                w * 0.5f, h * 0.42f, maxOf(w, h) * 0.72f,
                intArrayOf(preset.previewCenter, preset.previewEdge),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, rad, rad, bgPaint)

            // Rarity pill backdrop top-right
            canvas.drawRoundRect(w - dpf2(42f), dpf2(6f), w - dpf2(6f), dpf2(22f), dpf2(8f), dpf2(8f), badgePaint)

            // Active border or subtle glass rim
            if (selectedNft) {
                rimPaint.strokeWidth = dpf2(2.2f)
                rimPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(0xFF7DD3FC.toInt(), 0xFFFFFFFF.toInt(), 0xFF38BDF8.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            } else {
                rimPaint.strokeWidth = dpf2(0.85f)
                rimPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(ColorUtils.setAlphaComponent(Color.WHITE, 0x62), ColorUtils.setAlphaComponent(Color.WHITE, 0x1A)),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, rad, rad, rimPaint)
            super.onDraw(canvas)
        }
    }
}
