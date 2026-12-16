package com.neogram.messenger

import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_account
import java.util.concurrent.ConcurrentHashMap

/**
 * Neogram v10 4-State Ghost Mode (Режим Привида) — 100% Protocol-Enforced MTProto Interceptor!
 *
 * Modes:
 *  0 = Вимкнено (Звичайний режим):
 *      100% stock Telegram: immediately marks online, sends read receipts, typing & reactions in 0ms!
 *  1 = 1. Лише читання:
 *      When you just read chats/stories -> NOT marked read & typing hidden.
 *      As soon as you react OR send a message -> marks read & behaves naturally.
 *  2 = 2. Читання + Реакції:
 *      When you read chats/stories OR add a reaction -> STILL NOT marked read, STILL hidden online!
 *      (Sending a message marks read normally.)
 *  3 = 3. Абсолютний Привид:
 *      Even when you read, react, OR send a message -> NEVER marked read, NEVER online
 *      (blocks online + fires offline=true after server ack), NEVER typing, NEVER story views!
 */
object NeogramGhostController {

    const val MODE_OFF = 0
    const val MODE_LIGHT = 1
    const val MODE_STRICT = 2
    const val MODE_TOTAL = 3

    @JvmField
    val GHOST_MODE_NAMES = arrayOf(
        "Вимкнено (Звичайний Telegram)",
        "1. Привид: Читання (Не видно, поки просто читаєш)",
        "2. Привид: Читання + Реакції (Не видно навіть при реакціях)",
        "3. Абсолютний Привид (Не видно навіть коли пишеш)"
    )

    private val allowReadOnceUntil = ConcurrentHashMap<Long, Long>()

    @JvmStatic
    fun allowReadOnce(dialogId: Long) {
        if (dialogId != 0L) {
            allowReadOnceUntil[dialogId] = System.currentTimeMillis() + 8000L
        }
    }

    @JvmStatic
    fun setGhostModeLevel(currentAccount: Int, level: Int) {
        val clamped = level.coerceIn(MODE_OFF, MODE_TOTAL)
        NeogramConfig.ghostModeLevel = clamped
        NeogramConfig.ghostModeEnabled = clamped != MODE_OFF
        if (clamped == MODE_OFF) {
            // Reset persistent overrides so "OFF" truly behaves 100% like stock Telegram right away!
            NeogramConfig.ghostAlwaysHideTyping = false
            NeogramConfig.ghostAlwaysOffline = false
            allowReadOnceUntil.clear()
            sendOnlineNow(currentAccount)
        } else {
            sendOfflineNow(currentAccount)
        }
        try {
            AndroidUtilities.runOnUIThread {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainUserInfoChanged)
            }
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun toggleGhostMode(currentAccount: Int): Boolean {
        val next = if (NeogramConfig.ghostModeLevel == MODE_OFF) MODE_TOTAL else MODE_OFF
        setGhostModeLevel(currentAccount, next)
        return next != MODE_OFF
    }

    /**
     * Called inside ConnectionsManager.sendRequestInternal BEFORE serializing any TLObject.
     * Return null to cleanly drop the outgoing packet; return the TLObject to allow it.
     */
    @JvmStatic
    fun filterOutgoingRequest(currentAccount: Int, request: TLObject?): TLObject? {
        if (request == null) return null
        val mode = NeogramConfig.effectiveGhostModeLevel()

        // Mode 0 (OFF) with no persistent overrides -> 100% stock Telegram with ZERO delay/interference!
        if (mode == MODE_OFF && !NeogramConfig.ghostAlwaysHideTyping && !NeogramConfig.ghostAlwaysOffline) {
            return request
        }

        val simple = request.javaClass.simpleName
        val full = request.javaClass.name

        try {
            // 1. Hide Online Status (TL_account.updateStatus -> force offline = true)
            val blockOnline = when (mode) {
                MODE_TOTAL -> true
                MODE_STRICT -> NeogramConfig.ghostHideOnline
                else -> NeogramConfig.ghostAlwaysOffline
            }
            if (blockOnline && request is TL_account.updateStatus) {
                request.offline = true
                return request
            }
            if (blockOnline && (simple == "TL_account_updateStatus" || (simple == "updateStatus" && full.contains("TL_account")))) {
                try {
                    val f = request.javaClass.getField("offline")
                    f.setBoolean(request, true)
                } catch (_: Throwable) {
                    return null
                }
                return request
            }

            // 2. Hide Typing / Recording / Uploading
            val blockTyping = when (mode) {
                MODE_TOTAL, MODE_STRICT, MODE_LIGHT -> true
                else -> NeogramConfig.ghostAlwaysHideTyping
            }
            if (blockTyping &&
                (simple == "TL_messages_setTyping" ||
                    simple == "TL_messages_setEncryptedTyping" ||
                    (simple == "setTyping" && full.contains("messages")))
            ) {
                return null
            }

            if (mode == MODE_OFF) return request

            // 3. Anonymous Story Views
            if (simple == "TL_stories_readStories" ||
                simple == "TL_stories_incrementStoryViews" ||
                simple == "readStories" ||
                simple == "incrementStoryViews"
            ) {
                return null
            }

            // 4. Block Read Receipts (Messages, Channels, Secret Chats, Discussions, Mentions, Reactions)
            // Note: View-Once readMessageContents is handled by ViewOnce mode when Mode != TOTAL
            val isReadPacket = simple == "TL_messages_readHistory" ||
                simple == "TL_channels_readHistory" ||
                simple == "TL_messages_readEncryptedHistory" ||
                simple == "TL_messages_readDiscussion" ||
                simple == "TL_messages_readMentions" ||
                simple == "TL_messages_readReactions" ||
                (mode == MODE_TOTAL && (simple == "TL_messages_readMessageContents" || simple == "TL_channels_readMessageContents"))

            if (isReadPacket) {
                if (mode == MODE_LIGHT || mode == MODE_STRICT) {
                    val dialogId = extractPeerDialogId(request)
                    if (dialogId != 0L) {
                        val until = allowReadOnceUntil[dialogId]
                        if (until != null && System.currentTimeMillis() < until) {
                            return request
                        }
                    }
                }
                return null
            }

            // 5. Distinguish Reactions vs Sending/Editing Messages!
            val isReaction = simple == "TL_messages_sendReaction" || simple == "TL_messages_sendPaidReaction"
            val isMessageSend = simple == "TL_messages_sendMessage" ||
                simple == "TL_messages_sendMedia" ||
                simple == "TL_messages_sendMultiMedia" ||
                simple == "TL_messages_forwardMessages" ||
                simple == "TL_messages_sendInlineBotResult" ||
                simple == "TL_messages_editMessage"

            val dialogId = if (isReaction || isMessageSend) extractPeerDialogId(request) else 0L

            if (mode == MODE_LIGHT && (isReaction || isMessageSend)) {
                // Mode 1 (Light): reacting OR messaging naturally marks the chat read
                if (dialogId != 0L) {
                    allowReadOnce(dialogId)
                    markReadDelayed(currentAccount, dialogId)
                }
            } else if (mode == MODE_STRICT) {
                if (isReaction) {
                    // Mode 2 (Strict): reacting STILL does NOT mark read AND keeps you offline!
                    AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 60)
                } else if (isMessageSend) {
                    // Sending a full message in Mode 2 marks read normally
                    if (dialogId != 0L) {
                        allowReadOnce(dialogId)
                        markReadDelayed(currentAccount, dialogId)
                    }
                }
            } else if (mode == MODE_TOTAL && (isReaction || isMessageSend)) {
                // Mode 3 (Total Stealth): NEVER read + set background=true (like replying from notification!) + forced offline!
                forceBackgroundFlag(request)
                sendOfflineNow(currentAccount)
                AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 60)
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramGhostController.filterOutgoingRequest", t)
        }
        return request
    }

    private fun forceBackgroundFlag(request: TLObject) {
        try {
            when (request) {
                is TLRPC.TL_messages_sendMessage -> request.background = true
                is TLRPC.TL_messages_sendMedia -> request.background = true
                is TLRPC.TL_messages_sendMultiMedia -> request.background = true
                is TLRPC.TL_messages_forwardMessages -> request.background = true
                else -> {
                    val f = request.javaClass.getField("background")
                    f.setBoolean(request, true)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun markReadDelayed(currentAccount: Int, dialogId: Long) {
        AndroidUtilities.runOnUIThread({
            try {
                val mc = MessagesController.getInstance(currentAccount)
                val d = mc.dialogs_dict.get(dialogId)
                if (d != null && d.top_message > 0) {
                    mc.markDialogAsRead(dialogId, d.top_message, d.top_message, 0, false, 0, 0, true, 0)
                }
            } catch (_: Throwable) {
            }
        }, 120)
    }

    /**
     * Called in ConnectionsManager.sendRequestInternal right when the server acknowledges a request!
     * Kills Telegram's server-side ~5s online flash immediately after sending a message/reaction.
     */
    @JvmStatic
    fun onRequestCompleted(currentAccount: Int, request: TLObject?) {
        if (request == null) return
        val mode = NeogramConfig.effectiveGhostModeLevel()
        if (mode != MODE_TOTAL && mode != MODE_STRICT) return

        val simple = request.javaClass.simpleName
        val isReaction = simple == "TL_messages_sendReaction" || simple == "TL_messages_sendPaidReaction"
        val isMessageSend = simple == "TL_messages_sendMessage" ||
            simple == "TL_messages_sendMedia" ||
            simple == "TL_messages_sendMultiMedia" ||
            simple == "TL_messages_forwardMessages" ||
            simple == "TL_messages_sendInlineBotResult" ||
            simple == "TL_messages_editMessage"

        if (mode == MODE_TOTAL && (isReaction || isMessageSend)) {
            sendOfflineNow(currentAccount)
            AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 450)
            AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 1200)
            AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 2500)
        } else if (mode == MODE_STRICT && isReaction) {
            sendOfflineNow(currentAccount)
            AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 650)
        }
    }

    @JvmStatic
    fun sendOfflineNow(currentAccount: Int) {
        try {
            val req = TL_account.updateStatus().apply { offline = true }
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { _, _ -> }
        } catch (t: Throwable) {
            FileLog.e("NeogramGhostController.sendOfflineNow", t)
        }
    }

    @JvmStatic
    fun sendOnlineNow(currentAccount: Int) {
        try {
            val req = TL_account.updateStatus().apply { offline = false }
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { _, _ -> }
        } catch (t: Throwable) {
            FileLog.e("NeogramGhostController.sendOnlineNow", t)
        }
    }

    private fun extractPeerDialogId(request: TLObject): Long {
        try {
            val cls = request.javaClass
            val peerObj = try {
                cls.getField("peer").get(request)
            } catch (_: Throwable) {
                try {
                    cls.getField("channel").get(request)
                } catch (_: Throwable) {
                    null
                }
            } ?: return 0L

            return when (peerObj) {
                is TLRPC.InputPeer -> {
                    when {
                        peerObj.user_id != 0L -> peerObj.user_id
                        peerObj.chat_id != 0L -> -peerObj.chat_id
                        peerObj.channel_id != 0L -> -peerObj.channel_id
                        else -> 0L
                    }
                }
                is TLRPC.InputChannel -> if (peerObj.channel_id != 0L) -peerObj.channel_id else 0L
                else -> 0L
            }
        } catch (_: Throwable) {
            return 0L
        }
    }
}
