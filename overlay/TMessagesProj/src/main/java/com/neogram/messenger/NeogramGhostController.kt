package com.neogram.messenger

import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.FileLog
import org.telegram.messenger.NotificationCenter
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import java.util.concurrent.ConcurrentHashMap

/**
 * Neogram Ghost Mode (Режим Привида) — bulletproof MTProto packet interceptor.
 * Hooked directly into ConnectionsManager.sendRequestInternal.
 */
object NeogramGhostController {

    private val allowReadOnceUntil = ConcurrentHashMap<Long, Long>()

    @JvmStatic
    fun allowReadOnce(dialogId: Long) {
        allowReadOnceUntil[dialogId] = System.currentTimeMillis() + 6000L
    }

    @JvmStatic
    fun toggleGhostMode(currentAccount: Int): Boolean {
        val next = !NeogramConfig.ghostModeEnabled
        NeogramConfig.ghostModeEnabled = next
        if (next && NeogramConfig.ghostHideOnline) {
            sendOfflineNow(currentAccount)
        }
        try {
            AndroidUtilities.runOnUIThread {
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.mainUserInfoChanged)
            }
        } catch (_: Throwable) {
        }
        return next
    }

    /**
     * Called inside ConnectionsManager.sendRequestInternal before serializing any TLObject.
     * Return null to block/drop the outgoing request cleanly; return the (possibly modified)
     * TLObject to let it proceed.
     */
    @JvmStatic
    fun filterOutgoingRequest(currentAccount: Int, request: TLObject?): TLObject? {
        if (request == null) return null
        val cls = request.javaClass
        val simple = cls.simpleName
        val full = cls.name

        try {
            // 1. Hide Online Status (account.updateStatus -> force offline = true)
            if (NeogramConfig.isOnlineBlocked() &&
                (simple == "TL_account_updateStatus" || (simple == "updateStatus" && full.contains("TL_account")))
            ) {
                try {
                    val f = cls.getField("offline")
                    val wasOffline = f.getBoolean(request)
                    if (!wasOffline) {
                        f.setBoolean(request, true)
                    }
                } catch (_: Throwable) {
                    return null
                }
                return request
            }

            // 2. Hide Typing / Recording / Uploading status
            if (NeogramConfig.isTypingBlocked() &&
                (simple == "TL_messages_setTyping" ||
                    simple == "TL_messages_setEncryptedTyping" ||
                    (simple == "setTyping" && full.contains("messages")))
            ) {
                return null
            }

            // 3. Anonymous Story Views
            if (NeogramConfig.isStoriesBlocked() &&
                (simple == "TL_stories_readStories" ||
                    simple == "TL_stories_incrementStoryViews" ||
                    simple == "readStories" ||
                    simple == "incrementStoryViews")
            ) {
                return null
            }

            // 4. Don't Send Read Receipts (Messages & Channels & Secret Chats & Voice/Reaction contents)
            if (NeogramConfig.isReadBlocked() &&
                (simple == "TL_messages_readHistory" ||
                    simple == "TL_channels_readHistory" ||
                    simple == "TL_messages_readEncryptedHistory" ||
                    simple == "TL_messages_readMessageContents" ||
                    simple == "TL_channels_readMessageContents" ||
                    simple == "TL_messages_readDiscussion" ||
                    simple == "TL_messages_readMentions" ||
                    simple == "TL_messages_readReactions")
            ) {
                val dialogId = extractPeerDialogId(request)
                if (dialogId != 0L) {
                    val until = allowReadOnceUntil[dialogId]
                    if (until != null && System.currentTimeMillis() < until) {
                        return request
                    }
                }
                return null
            }

            // 5. Smart Ghost hooks when YOU send a message
            if (NeogramConfig.ghostModeEnabled &&
                (simple == "TL_messages_sendMessage" ||
                    simple == "TL_messages_sendMedia" ||
                    simple == "TL_messages_sendMultiMedia" ||
                    simple == "TL_messages_forwardMessages" ||
                    simple == "TL_messages_sendInlineBotResult")
            ) {
                if (NeogramConfig.ghostMarkReadOnSend) {
                    val dialogId = extractPeerDialogId(request)
                    if (dialogId != 0L) {
                        allowReadOnce(dialogId)
                    }
                }
                if (NeogramConfig.ghostAutoOfflineAfterSend) {
                    AndroidUtilities.runOnUIThread({ sendOfflineNow(currentAccount) }, 800)
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramGhostController.filterOutgoingRequest", t)
        }
        return request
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
