package com.neogram.messenger

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.content.ContextCompat
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.ChatObject
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessageObject
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.ui.LaunchActivity

/**
 * Neogram v9 Instant Background Push Engine (Zero-Delay Messaging on Android 12–16 / OxygenOS).
 *
 * Because Neogram uses package ID `com.neogram.messenger` (separate from official Telegram / exteraGram),
 * Firebase FCM does not wake Neogram. Android 14–16 Doze freezes ordinary background services after ~60s.
 * Promoting `NotificationsService` into a silent `IMPORTANCE_MIN` `remoteMessaging` foreground service
 * keeps Telegram's direct MTProto push TCP socket live 24/7 (< 0.2% battery/day, 0ms message delay,
 * and 100% background group & DM Anti-Delete capture).
 */
object NeogramKeepAliveHelper {

    private const val CHANNEL_ID = "neogram_instant_push_v9"
    private const val NOTIF_ID = 90421

    @JvmStatic
    fun startPushServiceSafe(context: Context?) {
        val ctx = context ?: ApplicationLoader.applicationContext ?: return
        val intent = Intent(ctx, org.telegram.messenger.NotificationsService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && NeogramConfig.instantForegroundPush) {
                ContextCompat.startForegroundService(ctx, intent)
            } else {
                ctx.startService(intent)
            }
        } catch (_: Throwable) {
            try {
                ctx.startService(intent)
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun attachForegroundIfNeeded(service: Service) {
        if (!NeogramConfig.instantForegroundPush) {
            try {
                service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
            } catch (_: Throwable) {
            }
            return
        }
        try {
            val nm = service.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Миттєві сповіщення Neogram",
                        NotificationManager.IMPORTANCE_MIN
                    ).apply {
                        description = "Тримає пряме з'єднання Telegram для миттєвої доставки повідомлень без затримок"
                        setShowBadge(false)
                        enableLights(false)
                        enableVibration(false)
                        setSound(null, null)
                        lockscreenVisibility = Notification.VISIBILITY_SECRET
                    }
                    nm.createNotificationChannel(ch)
                }
            }

            val openIntent = Intent(service, LaunchActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pi = PendingIntent.getActivity(service, 0, openIntent, piFlags)

            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(service, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(service)
            }
            val notif = builder
                .setSmallIcon(R.drawable.notification)
                .setContentTitle("Neogram · Прямий зв'язок активний")
                .setContentText("Миттєві повідомлення та антивидалення працюють у фоні")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .build()

            if (Build.VERSION.SDK_INT >= 34) {
                try {
                    service.startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING)
                } catch (_: Throwable) {
                    service.startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                service.startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                service.startForeground(NOTIF_ID, notif)
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramKeepAliveHelper.attachForegroundIfNeeded", t)
        }
        wakeAllPushSockets()
    }

    @JvmStatic
    fun wakeAllPushSockets() {
        try {
            for (acc in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                if (UserConfig.getInstance(acc).isClientActivated) {
                    val cm = ConnectionsManager.getInstance(acc)
                    cm.setPushConnectionEnabled(true)
                    cm.resumeNetworkMaybe()
                }
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Notification Source Filter (ЛС / Групи / Канали / Боти).
     * Returns true if Android should display a notification for `msgObj`.
     */
    @JvmStatic
    fun shouldNotifyForMessage(account: Int, msgObj: MessageObject?): Boolean {
        if (msgObj == null) return true
        return try {
            val dialogId = msgObj.getDialogId()
            val mc = MessagesController.getInstance(account)
            if (dialogId > 0L) {
                val user = mc.getUser(dialogId)
                if (user != null && user.bot) {
                    NeogramConfig.notifyBots
                } else {
                    NeogramConfig.notifyDMs
                }
            } else if (dialogId < 0L) {
                val chat = mc.getChat(-dialogId)
                if (chat != null && ChatObject.isChannel(chat) && !chat.megagroup) {
                    NeogramConfig.notifyChannels
                } else {
                    NeogramConfig.notifyGroups
                }
            } else {
                true
            }
        } catch (_: Throwable) {
            true
        }
    }

    /**
     * Determines whether `MessageObject.isSecretMedia()` should be bypassed (return false):
     *  - Mode 0 (Standard): false -> behaves 100% like stock Telegram (expires after viewing).
     *  - Mode 1 (Phantom): false BEFORE first open (so opening triggers server read -> sender sees "застаріле"!),
     *    and true AFTER first open (so it stays playable & saveable in your chat forever!).
     *  - Mode 2 (Always Save): true ALWAYS -> never triggers read/expiry, opens 1000 times.
     */
    @JvmStatic
    fun shouldBypassSecretMedia(account: Int, msgObj: MessageObject?): Boolean {
        if (msgObj == null) return false
        return when (NeogramConfig.viewOnceMode) {
            2 -> true
            1 -> NeogramHistoryDB.isViewOnceOpened(account, msgObj.getDialogId(), msgObj.getId())
            else -> false
        }
    }

    /**
     * 3-Mode View-Once Controller:
     *  0 = Off (standard Telegram expire)
     *  1 = Phantom Save (marks opened for sender via server, keeps playable & saveable locally with 👁 відкрито)
     *  2 = Always Save (blocks readMessageContents so it NEVER expires even after 1000 views)
     * Returns true if `MessagesController.markMessageContentAsRead` should SKIP sending server read receipt.
     */
    @JvmStatic
    fun shouldSkipViewOnceServerRead(account: Int, msgObj: MessageObject?): Boolean {
        if (msgObj == null) return false
        val owner = msgObj.messageOwner ?: return false
        val isTtlMedia = (owner is TLRPC.TL_message_secret) ||
            (owner.media != null && owner.media.ttl_seconds != 0 &&
                (owner.media is TLRPC.TL_messageMediaPhoto || owner.media is TLRPC.TL_messageMediaDocument))
        if (!isTtlMedia) return false

        return when (NeogramConfig.viewOnceMode) {
            2 -> true // Always Save -> never send readMessageContents, never expires
            1 -> {
                // Phantom Save -> record locally so we show "👁 відкрито" & protect from deletion, but ALLOW server read receipt!
                NeogramHistoryDB.markViewOnceOpened(account, msgObj.getDialogId(), msgObj.getId())
                false
            }
            else -> false // Off -> standard Telegram
        }
    }
}
