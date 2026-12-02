package com.neogram.messenger

import org.telegram.messenger.AccountInstance
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ChatObject
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.Utilities
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_forum
import org.telegram.tgnet.tl.TL_update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Neogram v8 Private Forum/Topics Deleted-Messages Vault Group Engine!
 *
 * Automatically routes intercepted deleted messages from selected Telegram Folders / Groups / DMs / Channels
 * into matching Forum Topics inside the user's private Vault Group (default ID: 5874981276):
 *  - Creates Topics automatically per Telegram Folder (e.g. "ЛС", "Особисті", "Plugins", ...) or type ("Групи", "Особисті (ЛС)", "Канали")
 *  - Reuses existing Topics by title so duplicates are never created
 *  - Deduplicates per message so nothing is ever archived twice
 *  - Uses verified exteraGram v13.2.2 TL flags (TL_inputReplyToMessage FLAG_0 = 1, forwardMessages FLAG_9 = 512)
 */
object NeogramVaultGroup {

    private val topicIdCache = ConcurrentHashMap<String, Int>()
    private val topicCreating = ConcurrentHashMap<String, Boolean>()
    private val archivedDedup = ConcurrentHashMap<String, Long>()
    private val timeFmt = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault())

    /**
     * Resolves the user's target Vault Group dialogId (negative supergroup ID) from stored config (e.g. 5874981276).
     */
    @JvmStatic
    fun resolveVaultDialogId(account: Int): Long {
        val raw = NeogramConfig.vaultGroupId
        if (raw == 0L) return 0L
        val mc = MessagesController.getInstance(account)
        val candidates = if (raw > 0L) {
            if (raw > 1_000_000_000_000L) longArrayOf(raw - 1_000_000_000_000L, raw)
            else longArrayOf(raw)
        } else {
            val pos = -raw
            if (pos > 1_000_000_000_000L) longArrayOf(pos - 1_000_000_000_000L, pos)
            else longArrayOf(pos)
        }
        for (chatId in candidates) {
            if (chatId <= 0L) continue
            val chat = mc.getChat(chatId)
            if (chat != null) return -chat.id
        }
        val first = candidates.firstOrNull { it > 0L } ?: return 0L
        return -first
    }

    /**
     * Determines whether a deleted message from `sourceDialogId` should be archived to the Vault Group
     * and returns the matching Topic Title (by Telegram folder name or chat type), or null if filtered out.
     */
    @JvmStatic
    fun resolveTopicTitleForDialog(account: Int, sourceDialogId: Long, vaultDialogId: Long): String? {
        if (sourceDialogId == 0L || sourceDialogId == vaultDialogId || sourceDialogId == -vaultDialogId) return null
        val mc = MessagesController.getInstance(account)

        val isDm = sourceDialogId > 0L
        val isChannel = if (!isDm) {
            val chat = mc.getChat(-sourceDialogId)
            chat != null && ChatObject.isChannel(chat) && !chat.megagroup
        } else false
        val isGroup = !isDm && !isChannel

        if (isDm && !NeogramConfig.vaultGroupSaveDMs) return null
        if (isGroup && !NeogramConfig.vaultGroupSaveGroups) return null
        if (isChannel && !NeogramConfig.vaultGroupSaveChannels) return null

        // Check user's real Telegram folders first (if enabled)
        if (NeogramConfig.vaultGroupByFolders) {
            try {
                val accInst = AccountInstance.getInstance(account)
                val filters = mc.dialogFilters
                if (filters != null) {
                    for (f in filters) {
                        if (f == null || f.isDefault || f.id == 0) continue
                        if (f.includesDialog(accInst, sourceDialogId)) {
                            val title = f.name?.trim()
                            if (!title.isNullOrEmpty()) return title
                        }
                    }
                }
            } catch (t: Throwable) {
                FileLog.e("NeogramVaultGroup.resolveTopicTitleForDialog", t)
            }
        }

        return when {
            isDm -> "Особисті (ЛС)"
            isGroup -> "Групи"
            else -> "Канали"
        }
    }

    /**
     * Called right when a remote deletion is intercepted in MessagesStorage BEFORE deleting anything.
     */
    @JvmStatic
    fun archiveDeletedMessageToGroup(account: Int, sourceDialogId: Long, msg: TLRPC.Message?) {
        if (msg == null || msg.id <= 0 || !NeogramConfig.vaultGroupEnabled) return
        val vaultDialogId = resolveVaultDialogId(account)
        if (vaultDialogId == 0L) return

        // Dedup so a message is never archived twice if multiple delete updates arrive
        val dedupKey = "$account:$sourceDialogId:${msg.id}"
        val now = System.currentTimeMillis()
        val prev = archivedDedup.putIfAbsent(dedupKey, now)
        if (prev != null && now - prev < 600_000L) return
        if (archivedDedup.size > 500) {
            val cutoff = now - 600_000L
            archivedDedup.entries.removeIf { it.value < cutoff }
        }

        val topicTitle = resolveTopicTitleForDialog(account, sourceDialogId, vaultDialogId) ?: return
        val mc = MessagesController.getInstance(account)
        val sourceTitle = resolveChatOrUserTitle(mc, sourceDialogId)
        val senderName = resolveSenderName(mc, msg)
        val timeStr = synchronized(timeFmt) { timeFmt.format(Date(msg.date.toLong() * 1000L)) }
        val body = msg.message?.trim().orEmpty()
        val mediaLabel = describeMedia(msg.media)

        val header = buildString {
            append("🗑 Видалено · ").append(sourceTitle)
            if (senderName.isNotEmpty() && senderName != sourceTitle) {
                append("\n👤 ").append(senderName)
            }
            append("\n🕒 ").append(timeStr)
            if (mediaLabel != null) {
                append("\n📎 ").append(mediaLabel)
            }
            if (body.isNotEmpty()) {
                append("\n\n").append(body)
            }
        }

        AndroidUtilities.runOnUIThread {
            ensureTopicAndSend(account, vaultDialogId, topicTitle, header, sourceDialogId, msg)
        }
    }

    /**
     * 1-tap action from Vault Settings: scans ALL user Telegram folders + default categories
     * and creates any missing Forum Topics inside the private Vault Group right now!
     */
    @JvmStatic
    fun syncAllFolderTopicsNow(account: Int, onResult: (Boolean, String) -> Unit) {
        val vaultDialogId = resolveVaultDialogId(account)
        if (vaultDialogId == 0L) {
            AndroidUtilities.runOnUIThread { onResult(false, "Вкажи коректний ID приватної групи") }
            return
        }
        val mc = MessagesController.getInstance(account)
        val inputPeer = mc.getInputPeer(vaultDialogId)
        if (inputPeer == null || inputPeer is TLRPC.TL_inputPeerEmpty) {
            AndroidUtilities.runOnUIThread {
                onResult(false, "Групу $vaultDialogId не знайдено в чатах. Відкрий її один раз у Telegram і повтори!")
            }
            return
        }

        val titles = LinkedHashSet<String>()
        if (NeogramConfig.vaultGroupByFolders) {
            mc.dialogFilters?.forEach { f ->
                if (f != null && !f.isDefault && f.id != 0) {
                    val t = f.name?.trim()
                    if (!t.isNullOrEmpty()) titles.add(t)
                }
            }
        }
        if (NeogramConfig.vaultGroupSaveDMs) titles.add("Особисті (ЛС)")
        if (NeogramConfig.vaultGroupSaveGroups) titles.add("Групи")
        if (NeogramConfig.vaultGroupSaveChannels) titles.add("Канали")

        if (titles.isEmpty()) {
            AndroidUtilities.runOnUIThread { onResult(false, "Немає активних папок або категорій для гілок") }
            return
        }

        val getTopics = TL_forum.TL_messages_getForumTopics().apply {
            peer = inputPeer
            limit = 100
        }
        ConnectionsManager.getInstance(account).sendRequest(getTopics) { res, err ->
            if (err != null) {
                AndroidUtilities.runOnUIThread {
                    onResult(false, "Помилка доступу до гілок: ${err.text} (перевір, чи увімкнені Теми/Гілки в групі)")
                }
                return@sendRequest
            }
            val existing = HashMap<String, Int>()
            if (res is TLRPC.TL_messages_forumTopics && res.topics != null) {
                for (t in res.topics) {
                    if (t != null && !t.title.isNullOrEmpty()) {
                        existing[t.title.lowercase()] = t.id
                        topicIdCache["$account:$vaultDialogId:${t.title}"] = t.id
                        NeogramConfig.setCachedTopicId(vaultDialogId, t.title, t.id)
                    }
                }
            }

            val missing = titles.filter { !existing.containsKey(it.lowercase()) }
            if (missing.isEmpty()) {
                AndroidUtilities.runOnUIThread {
                    onResult(true, "Усі ${titles.size} гілок уже готові у групі!")
                }
                return@sendRequest
            }

            val remaining = AtomicInteger(missing.size)
            val createdCount = AtomicInteger(0)
            missing.forEachIndexed { idx, title ->
                AndroidUtilities.runOnUIThread({
                    val cacheKey = "$account:$vaultDialogId:$title"
                    createForumTopic(account, vaultDialogId, inputPeer, title, cacheKey) { newId ->
                        if (newId > 0) createdCount.incrementAndGet()
                        if (remaining.decrementAndGet() == 0) {
                            AndroidUtilities.runOnUIThread {
                                onResult(
                                    true,
                                    "Готово! Створено ${createdCount.get()} нових гілок (всього активних: ${existing.size + createdCount.get()})"
                                )
                            }
                        }
                    }
                }, idx * 350L)
            }
        }
    }

    private fun ensureTopicAndSend(
        account: Int,
        vaultDialogId: Long,
        topicTitle: String,
        text: String,
        sourceDialogId: Long,
        origMsg: TLRPC.Message,
        retryCount: Int = 0
    ) {
        val cacheKey = "$account:$vaultDialogId:$topicTitle"
        val cachedPrefId = NeogramConfig.getCachedTopicId(vaultDialogId, topicTitle)
        val cachedMem = topicIdCache[cacheKey] ?: cachedPrefId
        if (cachedMem > 0) {
            topicIdCache[cacheKey] = cachedMem
            sendToTopic(account, vaultDialogId, cachedMem, text, sourceDialogId, origMsg)
            return
        }

        // 1. Check existing Topics in TopicsController
        val mc = MessagesController.getInstance(account)
        val existingTopics = mc.topicsController.getTopics(-vaultDialogId)
        if (existingTopics != null) {
            for (t in existingTopics) {
                if (t != null && t.title != null && t.title.equals(topicTitle, ignoreCase = true)) {
                    topicIdCache[cacheKey] = t.id
                    NeogramConfig.setCachedTopicId(vaultDialogId, topicTitle, t.id)
                    sendToTopic(account, vaultDialogId, t.id, text, sourceDialogId, origMsg)
                    return
                }
            }
        }

        // 2. Query server topics first, or create Topic automatically!
        val inputPeer = mc.getInputPeer(vaultDialogId)
        if (inputPeer == null || inputPeer is TLRPC.TL_inputPeerEmpty) return

        if (topicCreating.putIfAbsent(cacheKey, true) != null) {
            if (retryCount < 6) {
                AndroidUtilities.runOnUIThread({
                    ensureTopicAndSend(account, vaultDialogId, topicTitle, text, sourceDialogId, origMsg, retryCount + 1)
                }, 900)
            }
            return
        }

        val getTopics = TL_forum.TL_messages_getForumTopics().apply {
            peer = inputPeer
            q = topicTitle
            limit = 20
        }
        ConnectionsManager.getInstance(account).sendRequest(getTopics) { res, _ ->
            var foundId = 0
            if (res is TLRPC.TL_messages_forumTopics && res.topics != null) {
                for (t in res.topics) {
                    if (t != null && t.title != null && t.title.equals(topicTitle, ignoreCase = true)) {
                        foundId = t.id
                        break
                    }
                }
            }
            if (foundId > 0) {
                topicIdCache[cacheKey] = foundId
                NeogramConfig.setCachedTopicId(vaultDialogId, topicTitle, foundId)
                topicCreating.remove(cacheKey)
                AndroidUtilities.runOnUIThread {
                    sendToTopic(account, vaultDialogId, foundId, text, sourceDialogId, origMsg)
                }
            } else {
                createForumTopic(account, vaultDialogId, inputPeer, topicTitle, cacheKey) { newTopicId ->
                    AndroidUtilities.runOnUIThread {
                        sendToTopic(account, vaultDialogId, newTopicId, text, sourceDialogId, origMsg)
                    }
                }
            }
        }
    }

    private fun createForumTopic(
        account: Int,
        vaultDialogId: Long,
        inputPeer: TLRPC.InputPeer,
        topicTitle: String,
        cacheKey: String,
        onDone: (Int) -> Unit
    ) {
        val req = TL_forum.TL_messages_createForumTopic().apply {
            peer = inputPeer
            title = topicTitle
            random_id = Utilities.random.nextLong()
        }
        ConnectionsManager.getInstance(account).sendRequest(req) { resp, err ->
            var createdId = 0
            if (resp is TLRPC.Updates) {
                for (u in resp.updates) {
                    when (u) {
                        is TL_update.TL_updateMessageID -> createdId = u.id
                        is TL_update.TL_updateNewChannelMessage -> if (u.message != null) createdId = u.message.id
                        is TL_update.TL_updateNewMessage -> if (u.message != null) createdId = u.message.id
                    }
                    if (createdId > 0) break
                }
            }
            if (createdId <= 0) {
                FileLog.e("NeogramVaultGroup.createForumTopic failed for '$topicTitle': ${err?.text}")
            } else {
                topicIdCache[cacheKey] = createdId
                NeogramConfig.setCachedTopicId(vaultDialogId, topicTitle, createdId)
            }
            topicCreating.remove(cacheKey)
            onDone(createdId)
        }
    }

    private fun sendToTopic(
        account: Int,
        vaultDialogId: Long,
        topicId: Int,
        text: String,
        sourceDialogId: Long,
        origMsg: TLRPC.Message
    ) {
        try {
            val mc = MessagesController.getInstance(account)
            val targetPeer = mc.getInputPeer(vaultDialogId)
            if (targetPeer == null || targetPeer is TLRPC.TL_inputPeerEmpty) return

            val req = TLRPC.TL_messages_sendMessage().apply {
                peer = targetPeer
                message = text
                random_id = Utilities.random.nextLong()
                no_webpage = true
                silent = true
                background = true
                if (topicId > 0) {
                    // TL_messages_sendMessage FLAG_0 = 1 -> reply_to
                    flags = flags or 1
                    reply_to = TLRPC.TL_inputReplyToMessage().apply {
                        // TL_inputReplyToMessage FLAG_0 = 1 -> top_msg_id
                        flags = flags or 1
                        reply_to_msg_id = topicId
                        top_msg_id = topicId
                    }
                }
            }
            ConnectionsManager.getInstance(account).sendRequest(req) { _, _ -> }

            // Best-effort forward if media still exists briefly on server
            if (origMsg.media != null && origMsg.media !is TLRPC.TL_messageMediaEmpty && origMsg.id > 0) {
                val srcPeer = mc.getInputPeer(sourceDialogId)
                if (srcPeer != null && srcPeer !is TLRPC.TL_inputPeerEmpty) {
                    val fwd = TLRPC.TL_messages_forwardMessages().apply {
                        from_peer = srcPeer
                        to_peer = targetPeer
                        id.add(origMsg.id)
                        random_id.add(Utilities.random.nextLong())
                        silent = true
                        background = true
                        if (topicId > 0) {
                            // TL_messages_forwardMessages FLAG_9 = 512 -> top_msg_id
                            flags = flags or 512
                            top_msg_id = topicId
                        }
                    }
                    ConnectionsManager.getInstance(account).sendRequest(fwd) { _, _ -> }
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramVaultGroup.sendToTopic", t)
        }
    }

    private fun describeMedia(media: TLRPC.MessageMedia?): String? {
        if (media == null || media is TLRPC.TL_messageMediaEmpty) return null
        return when (media) {
            is TLRPC.TL_messageMediaPhoto -> "Фото"
            is TLRPC.TL_messageMediaDocument -> {
                val doc = media.document
                val mime = doc?.mime_type.orEmpty()
                when {
                    mime.startsWith("video/") -> "Відео"
                    mime.startsWith("audio/") || mime.contains("ogg") -> "Голосове / Аудіо"
                    mime.contains("webp") || mime.contains("tgsticker") -> "Стікер"
                    else -> "Файл / Медіа"
                }
            }
            is TLRPC.TL_messageMediaGeo, is TLRPC.TL_messageMediaGeoLive -> "Геолокація"
            is TLRPC.TL_messageMediaContact -> "Контакт"
            is TLRPC.TL_messageMediaPoll -> "Опитування"
            else -> "Медіа-вкладення"
        }
    }

    @JvmStatic
    fun resolveChatOrUserTitle(mc: MessagesController, dialogId: Long): String {
        return if (dialogId > 0L) {
            val u = mc.getUser(dialogId)
            if (u != null) listOfNotNull(u.first_name, u.last_name).joinToString(" ").trim().ifEmpty { "Користувач #$dialogId" }
            else "Чат #$dialogId"
        } else {
            val c = mc.getChat(-dialogId)
            c?.title?.takeIf { it.isNotEmpty() } ?: "Група #$dialogId"
        }
    }

    private fun resolveSenderName(mc: MessagesController, msg: TLRPC.Message): String {
        val from = msg.from_id
        return when (from) {
            is TLRPC.TL_peerUser -> {
                val u = mc.getUser(from.user_id)
                if (u != null) listOfNotNull(u.first_name, u.last_name).joinToString(" ").trim() else ""
            }
            is TLRPC.TL_peerChannel -> mc.getChat(from.channel_id)?.title ?: ""
            is TLRPC.TL_peerChat -> mc.getChat(from.chat_id)?.title ?: ""
            else -> ""
        }
    }
}
