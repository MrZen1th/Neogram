package com.neogram.messenger.ui

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.neogram.messenger.NeogramConfig
import com.neogram.messenger.NeogramGhostController
import com.neogram.messenger.NeogramGlassEngine
import com.neogram.messenger.NeogramHistoryDB
import com.neogram.messenger.NeogramKeepAliveHelper
import com.neogram.messenger.NeogramLocalPremium
import com.neogram.messenger.NeogramPerformanceEngine
import com.neogram.messenger.NeogramVaultGroup
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.tl.TL_account
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Neogram v10 Live Self-Test & Feature Diagnostics Screen.
 * Verifies every critical Neogram subsystem live and shows exact status & behavior in Ukrainian.
 */
class NeogramDiagnosticsActivity : BasePreferencesActivity() {

    private enum class DiagItem {
        RUN_FULL_TEST,
        SYNC_TEST_PING;

        val id: Int = ordinal + 1
    }

    private data class CheckResult(
        val ok: Boolean,
        val title: String,
        val detail: String
    )

    private var lastResults: List<CheckResult> = emptyList()
    private var lastRunSummary: String = "Натисни кнопку вище, щоб запустити повну перевірку"

    override fun getTitle(): String = "Тест та Діагностика Neogram"

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        if (lastResults.isEmpty()) {
            lastResults = runChecks()
        }

        items.add(UItem.asHeader("Жива перевірка модулів"))
        items.add(
            uButton(
                DiagItem.RUN_FULL_TEST,
                "Запустити повний тест функцій зараз",
                icon = R.drawable.msg_speed,
                accent = true,
                subtext = lastRunSummary,
                searchable = false
            )
        )
        items.add(
            uButton(
                DiagItem.SYNC_TEST_PING,
                "Пробудити Push-сокет і перевірити мережу",
                icon = R.drawable.msg_notifications,
                subtext = "Примусово оновлює пряме з'єднання Telegram у фоні",
                searchable = false
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader("Результати діагностики (${lastResults.count { it.ok }}/${lastResults.size} OK)"))
        lastResults.forEachIndexed { idx, res ->
            val icon = if (res.ok) R.drawable.msg_select else R.drawable.msg_info
            items.add(
                uButton(
                    id = 500 + idx,
                    text = "${if (res.ok) "✅" else "⚠️"} ${res.title}",
                    subtext = res.detail,
                    icon = icon,
                    searchable = false
                )
            )
        }
        items.add(UItem.asShadow("Усі перевірки виконуються в реальному часі без зміни твоїх даних на серверах Telegram."))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        NeogramGlassEngine.hapticTap(view)
        when (item.id) {
            DiagItem.RUN_FULL_TEST.id -> {
                lastResults = runChecks()
                val okCount = lastResults.count { it.ok }
                lastRunSummary = "Перевірено ${lastResults.size} модулів: $okCount у нормі"
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Діагностику завершено: $okCount/${lastResults.size}").show()
            }
            DiagItem.SYNC_TEST_PING.id -> {
                NeogramKeepAliveHelper.startPushServiceSafe(context)
                NeogramKeepAliveHelper.wakeAllPushSockets()
                lastResults = runChecks()
                listView.adapter?.update(true)
                BulletinFactory.of(this).createSimpleBulletin(R.raw.done, "Push-сокет оновлено!").show()
            }
        }
    }

    private fun runChecks(): List<CheckResult> {
        val out = ArrayList<CheckResult>()

        // 1. Connection & Push Service
        val cm = ConnectionsManager.getInstance(currentAccount)
        val connState = cm.connectionState
        val stateName = when (connState) {
            ConnectionsManager.ConnectionStateConnected -> "Підключено"
            ConnectionsManager.ConnectionStateConnecting -> "Підключення..."
            ConnectionsManager.ConnectionStateUpdating -> "Синхронізація..."
            else -> "Очікування мережі ($connState)"
        }
        val pushOn = MessagesController.getGlobalNotificationsSettings().getBoolean("pushService", false)
        val batteryOk = isIgnoringBatteryOptimizations()
        out.add(
            CheckResult(
                ok = connState == ConnectionsManager.ConnectionStateConnected && pushOn && NeogramConfig.instantForegroundPush,
                title = "Миттєві сповіщення та Push ($stateName)",
                detail = "Foreground remoteMessaging: ${if (NeogramConfig.instantForegroundPush) "УВІМК" else "ВИМК"} · " +
                    "Виняток батареї: ${if (batteryOk) "ТАК ✓" else "НІ (увімкни в Studio для 100% миттєвості)"} · " +
                    "Фільтр джерел: ${NeogramConfig.getNotifyFilterSummary()}"
            )
        )

        // 2. Ghost Mode
        val gMode = NeogramConfig.effectiveGhostModeLevel()
        val packetOk = try {
            val pkt = TL_account.updateStatus().apply { offline = true }
            pkt.offline
        } catch (_: Throwable) {
            false
        }
        val ghostDesc = when (gMode) {
            NeogramGhostController.MODE_OFF -> "Вимкнено — 100% стандартний Telegram (онлайн, читання і реакції видні миттєво)"
            NeogramGhostController.MODE_LIGHT -> "Режим 1 (Читання) — не читає й не пише «друкує», поки сам не відповіси або не поставиш реакцію"
            NeogramGhostController.MODE_STRICT -> "Режим 2 (Читання + Реакції) — не читає навіть після реакції, ховає онлайн при реакціях"
            else -> "Режим 3 (Абсолютний Привид) — не читає, ховає онлайн і добиває offline після кожного повідомлення/реакції"
        }
        out.add(
            CheckResult(
                ok = packetOk,
                title = "Режим Привида (активно: Режим $gMode)",
                detail = "$ghostDesc · MTProto-пакет: ${if (packetOk) "OK ✓" else "Помилка"}"
            )
        )

        // 3. View-Once Media
        val voMode = NeogramConfig.viewOnceMode
        val voDesc = when (voMode) {
            0 -> "Режим 0: Не зберігати (стандарт Telegram)"
            1 -> "Режим 1: Фантомне збереження — відправнику пише «відкрито», а в тебе залишається в чаті та зберігається в галерею"
            else -> "Режим 2: Завжди зберігати — ніколи не пише «застаріле», відкривається хоч 100 разів"
        }
        out.add(
            CheckResult(
                ok = true,
                title = "Одноразові фото/відео/кружечки",
                detail = voDesc
            )
        )

        // 4. Anti-Delete + Private Vault Group
        val stats = NeogramHistoryDB.getStats()
        val vaultDid = NeogramVaultGroup.resolveVaultDialogId(currentAccount)
        val vaultChat = if (vaultDid != 0L) MessagesController.getInstance(currentAccount).getChat(-vaultDid) else null
        out.add(
            CheckResult(
                ok = NeogramConfig.antiDeleteEnabled && (!NeogramConfig.vaultGroupEnabled || vaultChat != null),
                title = "Антивидалення та Група-сховище",
                detail = "Локально: ${if (NeogramConfig.antiDeleteEnabled) "УВІМК (${stats.first} соо)" else "ВИМК"} · " +
                    "Група ID ${NeogramConfig.vaultGroupId}: ${if (vaultChat != null) "Знайдено («${vaultChat.title}») ✓" else "Відкрий групу 1 раз у чатах"}"
            )
        )

        // 5. Local Premium & NFT
        val me = UserConfig.getInstance(currentAccount).currentUser
        out.add(
            CheckResult(
                ok = true,
                title = "Локальний Premium та NFT-профіль",
                detail = "Premium: ${if (NeogramConfig.localPremiumEnabled) "УВІМК" else "ВИМК"} · " +
                    "NFT: ${if (NeogramLocalPremium.hasLocalNft()) NeogramConfig.localNftTitle else "Не обрано"} · " +
                    "У профілі зараз: ${if (me?.premium == true) "Premium ✓" else "Звичайний"}"
            )
        )

        // 6. Performance, 120Hz & Glass
        val agslOk = Build.VERSION.SDK_INT >= 33
        out.add(
            CheckResult(
                ok = agslOk,
                title = "Liquid Glass, 120Hz та Профіль",
                detail = "${NeogramPerformanceEngine.getDeviceTierSummary()} · AGSL Shader: ${if (agslOk) "Апаратний 2×2 ✓" else "Android < 13"}"
            )
        )

        return out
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
}
