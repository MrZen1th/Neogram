package com.neogram.messenger

import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import java.util.concurrent.ConcurrentHashMap

/**
 * Neogram v7 3-Mode Ghost Mode (Режим Привида) — 100% Protocol-Enforced MTProto Interceptor.
 *
 * Modes:
 *  0 = OFF (Звичайний режим)
 *  1 = LIGHT (Легкий — «До взаємодії»):
 *      Opening/reading a chat does NOT send read receipts, typing, online, or story views.
 *      The moment YOU send a message OR add a reaction -> marks the chat read naturally.
 *  2 = STRICT (Суворий — «Ніколи не читати»):
 *      Even after you react OR send a message -> NEVER sends read receipts (still unread for the other person!).
 *      Hides typing & story views; sends offline right after messaging.
 *  3 = TOTAL (Абсолютний Привид — «Повна невидимість»):
 *      NEVER sends read receipts, NEVER shows online, NEVER shows typing, NEVER marks Stories viewed
 *      on ANY interaction — plus double-tap forced offline=true after every interaction.
 */
object NeogramGhostController {

    const val MODE_OFF = 0
    const val MODE_LIGHT = 1
    const val MODE_STRICT = 2
    const val MODE_TOTAL = 3

    @JvmField
    val GHOST_MODE_NAMES = arrayOf(
        "Вимкнено (Звичайний)",
        "1. Легкий (До відповіді / реакції)",
        "2. Суворий (Не читати навіть після відповіді)",
        "3. Абсолютний Привид (Повна невидимість)"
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
        if (clamped != MODE_OFF) {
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
     * Return null to cleanly drop the outgoing packet; return the (possibly modified) TLObject to allow it.
     */
    @JvmStatic
    fun filterOutgoingRequest(currentAccount: Int, request: TLObject?): TLObject? {
        if (request == null) return null
        val cls = request.javaClass
        val simple = cls.simpleName
        val full = cls.name

        try {
            val mode = NeogramConfig.effectiveGhostModeLevel()

            // 1. Hide Online Status (account.updateStatus -> force offline = true)
            // Mode 1 (LIGHT): allows normal online status so it feels distinct; Modes 2 & 3 hide online!
            val blockOnline = when (mode) {
                MODE_TOTAL -> true
                MODE_STRICT -> NeogramConfig.ghostHideOnline
                else -> NeogramConfig.ghostAlwaysOffline
            }
            if (blockOnline &&
                (simple == "TL_account_updateStatus" || (simple == "updateStatus" && full.contains("TL_account")))
            ) {
                try {
                    val f = cls.getField("offline")
                    if (!f.getBoolean(request)) {
                        f.setBoolean(request, true)
                    }
                } catch (_: Throwable) {
                    return null
                }
                return request
            }

            // 2. Hide Typing / Recording / Uploading
            val blockTyping = when (mode) {
                MODE_TOTAL, MODE_STRICT -> true
                MODE_LIGHT -> NeogramConfig.ghostHideTyping
                else -> NeogramConfig.ghostAlwaysHideTyping
            }
            if (blockTyping &&
                (simple == "TL_messages_setTyping" ||
                    simple == "TL_messages_setEncryptedTyping" ||
                    (simple == "setTyping" && full.contains("messages")))
            ) {
                return null
            }

            // 3. Anonymous Story Views
            val blockStories = when (mode) {
                MODE_TOTAL, MODE_STRICT -> true
                MODE_LIGHT -> NeogramConfig.ghostHideStories
                else -> false
            }
            if (blockStories &&
                (simple == "TL_stories_readStories" ||
                    simple == "TL_stories_incrementStoryViews" ||
                    simple == "readStories" ||
                    simple == "incrementStoryViews")
            ) {
                return null
            }

            // 4. Block Read Receipts (Messages, Channels, Secret Chats, Voice/Video contents, Discussions, Reactions)
            val blockRead = when (mode) {
                MODE_TOTAL, MODE_STRICT -> true
                MODE_LIGHT -> NeogramConfig.ghostHideRead
                else -> false
            }
            if (blockRead &&
                (simple == "TL_messages_readHistory" ||
                    simple == "TL_channels_readHistory" ||
                    simple == "TL_messages_readEncryptedHistory" ||
                    simple == "TL_messages_readMessageContents" ||
                    simple == "TL_channels_readMessageContents" ||
                    simple == "TL_messages_readDiscussion" ||
                    simple == "TL_messages_readMentions" ||
                    simple == "TL_messages_readReactions")
            ) {
                // ONLY Mode 1 (LIGHT) allows read receipts after user interaction (reply / reaction)!
                if (mode == MODE_LIGHT) {
                    val dialogId = extractPeerDialogId(request)
                    if (dialogId != 0L) {
                        val until = allowReadOnceUntil[dialogId]
                        if (until != null && System.currentTimeMillis() < until) {
                            return request
                        }
                    }
                }
                // Modes 2 (STRICT) & 3 (TOTAL) NEVER allow read receipts!
                return null
            }

            // 5. Interaction Hooks: Sending a message OR adding a reaction!
            val isInteraction = simple == "TL_messages_sendMessage" ||
                simple == "TL_messages_sendMedia" ||
                simple == "TL_messages_sendMultiMedia" ||
                simple == "TL_messages_forwardMessages" ||
                simple == "TL_messages_sendInlineBotResult" ||
                simple == "TL_messages_sendReaction" ||
                simple == "TL_messages_sendPaidReaction"

            if (mode != MODE_OFF && isInteraction) {
                val dialogId = extractPeerDialogId(request)
                if (mode == MODE_LIGHT) {
                    // Mode 1 (LIGHT): Now that you interacted (replied or reacted), mark dialog read naturally!
                    if (dialogId != 0L) {
                        allowReadOnce(dialogId)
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
                } else if (mode == MODE_STRICT) {
                    // Mode 2 (STRICT): Never mark read even after reply/reaction; keep normal online behavior
                    if (NeogramConfig.ghostHideOnline) {
                        AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 600)
                    }
                } else if (mode == MODE_TOTAL) {
                    // Mode 3 (TOTAL): Never read, never online — immediate + post-callback offline=true!
                    AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 80)
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramGhostController.filterOutgoingRequest", t)
        }
        return request
    }

    /**
     * Called in ConnectionsManager.sendRequestInternal right when the server acknowledges a request!
     * In Mode 3 (TOTAL STEALTH), Telegram's server sets online=true for ~5s whenever it processes
     * sendMessage/sendMedia/sendReaction — firing offline=true right AFTER delivery kills that instantly!
     */
    @JvmStatic
    fun onRequestCompleted(currentAccount: Int, request: TLObject?) {
        if (request == null) return
        if (NeogramConfig.effectiveGhostModeLevel() != MODE_TOTAL) return
        val simple = request.javaClass.simpleName
        if (simple == "TL_messages_sendMessage" ||
            simple == "TL_messages_sendMedia" ||
            simple == "TL_messages_sendMultiMedia" ||
            simple == "TL_messages_forwardMessages" ||
            simple == "TL_messages_sendInlineBotResult" ||
            simple == "TL_messages_sendReaction" ||
            simple == "TL_messages_sendPaidReaction"
        ) {
            sendOfflineNow(currentAccount)
            AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 600)
            AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 1800)
        }
    }

    @JvmStatic
    fun sendOfflineNow(currentAccount: Int) {
        try {
            val req = createOfflineStatusRequest() ?: return
            ConnectionsManager.getInstance(currentAccount).sendRequest(req) { _, _ -> }
        } catch (t: Throwable) {
            FileLog.e("NeogramGhostController.sendOfflineNow", t)
        }
    }

    private fun createOfflineStatusRequest(): TLObject? {
        val candidates = arrayOf(
            "org.telegram.tgnet.tl.TL_account\$updateStatus",
            "org.telegram.tgnet.TLRPC\$TL_account_updateStatus"
        )
        for (name in candidates) {
            try {
                val c = Class.forName(name)
                val obj = c.getDeclaredConstructor().newInstance() as TLObject
                c.getField("offline").setBoolean(obj, true)
                return obj
            } catch (_: Throwable) {
            }
        }
        return null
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
