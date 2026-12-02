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
 * Neogram v9 Private Forum/Topics Deleted-Messages Vault Group Engine!
 *
 * Upgrades in v9:
 *  - Re-sends REAL full-quality Photos, Videos, Voice Notes, Video Notes, GIFs & Files directly via
 *    `TL_messages_sendMedia` (`TL_inputMediaPhoto` / `TL_inputMediaDocument` using the CDN object's
 *    `id + access_hash + file_reference`, which remains alive even AFTER the original message is deleted!)
 *    -> Photos & Videos open natively and can be saved straight to Gallery!
 *  - Adds CLICKABLE links & user mentions (`TL_inputMessageEntityMentionName` + `TL_messageEntityTextUrl`
 *    + `tg://openmessage?user_id=...&message_id=...` / `https://t.me/c/<chatId>/<msgId>`) so tapping
 *    the sender or jump link takes you straight to the person or the exact deleted message!
 *  - Automatically routes into matching Forum Topics for your real Telegram Folders (`ЛС`, `Особисті`, `Plugins`...)
 *    or categories (`Особисті (ЛС)`, `Групи`, `Канали`) inside your private group (default ID: 5874981276).
 */
object NeogramVaultGroup {

    private val topicIdCache = ConcurrentHashMap<String, Int>()
    private val topicCreating = ConcurrentHashMap<String, Boolean>()
    private val archivedDedup = ConcurrentHashMap<String, Long>()
    private val timeFmt = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault())

    private data class FormattedArchive(
        val text: String,
        val entities: ArrayList<TLRPC.MessageEntity>
    )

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

    @JvmStatic
    fun archiveDeletedMessageToGroup(account: Int, sourceDialogId: Long, msg: TLRPC.Message?) {
        if (msg == null || msg.id <= 0 || !NeogramConfig.vaultGroupEnabled) return
        val vaultDialogId = resolveVaultDialogId(account)
        if (vaultDialogId == 0L) return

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
        val formatted = buildFormattedArchive(mc, sourceDialogId, msg)

        AndroidUtilities.runOnUIThread {
            ensureTopicAndSend(account, vaultDialogId, topicTitle, formatted, sourceDialogId, msg)
        }
    }

    private fun buildFormattedArchive(
        mc: MessagesController,
        sourceDialogId: Long,
        msg: TLRPC.Message
    ): FormattedArchive {
        val sb = StringBuilder()
        val entities = ArrayList<TLRPC.MessageEntity>()

        val sourceTitle = resolveChatOrUserTitle(mc, sourceDialogId)
        val senderUserId = when {
            msg.from_id is TLRPC.TL_peerUser -> (msg.from_id as TLRPC.TL_peerUser).user_id
            sourceDialogId > 0L -> sourceDialogId
            else -> 0L
        }
        val senderUser = if (senderUserId > 0L) mc.getUser(senderUserId) else null
        val senderName = if (senderUser != null) {
            listOfNotNull(senderUser.first_name, senderUser.last_name).joinToString(" ").trim()
        } else {
            resolveSenderName(mc, msg)
        }
        val senderUsername = senderUser?.username?.takeIf { it.isNotEmpty() }
        val timeStr = synchronized(timeFmt) { timeFmt.format(Date(msg.date.toLong() * 1000L)) }
        val body = msg.message?.trim().orEmpty()
        val mediaLabel = describeMedia(msg.media)

        // Line 1: Header + clickable chat/user title
        sb.append("🗑 Видалено · ")
        val titleStart = sb.length
        sb.append(sourceTitle)
        if (sourceDialogId > 0L) {
            val inputUser = mc.getInputUser(sourceDialogId)
            if (inputUser != null && inputUser !is TLRPC.TL_inputUserEmpty) {
                entities.add(TLRPC.TL_inputMessageEntityMentionName().apply {
                    offset = titleStart
                    length = sourceTitle.length
                    user_id = inputUser
                })
            }
        } else if (sourceDialogId < 0L) {
            val chat = mc.getChat(-sourceDialogId)
            val jumpUrl = if (!chat?.username.isNullOrEmpty()) {
                "https://t.me/${chat!!.username}/${msg.id}"
            } else {
                "https://t.me/c/${-sourceDialogId}/${msg.id}"
            }
            entities.add(TLRPC.TL_messageEntityTextUrl().apply {
                offset = titleStart
                length = sourceTitle.length
                url = jumpUrl
            })
        }

        // Line 2: Clickable sender profile mention (works even without @username!) + @username if present
        if (senderName.isNotEmpty()) {
            sb.append("\n👤 ")
            val nameStart = sb.length
            sb.append(senderName)
            if (senderUserId > 0L) {
                val inputUser = mc.getInputUser(senderUserId)
                if (inputUser != null && inputUser !is TLRPC.TL_inputUserEmpty) {
                    entities.add(TLRPC.TL_inputMessageEntityMentionName().apply {
                        offset = nameStart
                        length = senderName.length
                        user_id = inputUser
                    })
                }
            }
            if (senderUsername != null) {
                sb.append(" (@").append(senderUsername).append(")")
            }
        }

        // Line 3: Time & Media type
        sb.append("\n🕒 ").append(timeStr)
        if (mediaLabel != null) {
            sb.append(" · 📎 ").append(mediaLabel)
        }

        // Line 4: Direct clickable jump link to the chat / exact deleted message
        if (sourceDialogId < 0L) {
            val chat = mc.getChat(-sourceDialogId)
            val jumpUrl = if (!chat?.username.isNullOrEmpty()) {
                "https://t.me/${chat!!.username}/${msg.id}"
            } else {
                "https://t.me/c/${-sourceDialogId}/${msg.id}"
            }
            sb.append("\n↗ ")
            val linkStart = sb.length
            val linkText = "Перейти до повідомлення в чаті"
            sb.append(linkText)
            entities.add(TLRPC.TL_messageEntityTextUrl().apply {
                offset = linkStart
                length = linkText.length
                url = jumpUrl
            })
        } else if (sourceDialogId > 0L) {
            sb.append("\n↗ ")
            val linkStart = sb.length
            val linkText = "Відкрити діалог"
            sb.append(linkText)
            val inputUser = mc.getInputUser(sourceDialogId)
            if (senderUsername != null) {
                entities.add(TLRPC.TL_messageEntityTextUrl().apply {
                    offset = linkStart
                    length = linkText.length
                    url = "https://t.me/$senderUsername"
                })
            } else if (inputUser != null && inputUser !is TLRPC.TL_inputUserEmpty) {
                entities.add(TLRPC.TL_inputMessageEntityMentionName().apply {
                    offset = linkStart
                    length = linkText.length
                    user_id = inputUser
                })
            }
            // Also include native tg://openmessage deep link to jump right to the deleted message!
            sb.append("\ntg://openmessage?user_id=").append(sourceDialogId).append("&message_id=").append(msg.id)
        }

        // Body text
        if (body.isNotEmpty()) {
            sb.append("\n\n").append(body)
        }

        return FormattedArchive(sb.toString(), entities)
    }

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
        archive: FormattedArchive,
        sourceDialogId: Long,
        origMsg: TLRPC.Message,
        retryCount: Int = 0
    ) {
        val cacheKey = "$account:$vaultDialogId:$topicTitle"
        val cachedPrefId = NeogramConfig.getCachedTopicId(vaultDialogId, topicTitle)
        val cachedMem = topicIdCache[cacheKey] ?: cachedPrefId
        if (cachedMem > 0) {
            topicIdCache[cacheKey] = cachedMem
            sendToTopic(account, vaultDialogId, cachedMem, archive, origMsg)
            return
        }

        val mc = MessagesController.getInstance(account)
        val existingTopics = mc.topicsController.getTopics(-vaultDialogId)
        if (existingTopics != null) {
            for (t in existingTopics) {
                if (t != null && t.title != null && t.title.equals(topicTitle, ignoreCase = true)) {
                    topicIdCache[cacheKey] = t.id
                    NeogramConfig.setCachedTopicId(vaultDialogId, topicTitle, t.id)
                    sendToTopic(account, vaultDialogId, t.id, archive, origMsg)
                    return
                }
            }
        }

        val inputPeer = mc.getInputPeer(vaultDialogId)
        if (inputPeer == null || inputPeer is TLRPC.TL_inputPeerEmpty) return

        if (topicCreating.putIfAbsent(cacheKey, true) != null) {
            if (retryCount < 6) {
                AndroidUtilities.runOnUIThread({
                    ensureTopicAndSend(account, vaultDialogId, topicTitle, archive, sourceDialogId, origMsg, retryCount + 1)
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
                    sendToTopic(account, vaultDialogId, foundId, archive, origMsg)
                }
            } else {
                createForumTopic(account, vaultDialogId, inputPeer, topicTitle, cacheKey) { newTopicId ->
                    AndroidUtilities.runOnUIThread {
                        sendToTopic(account, vaultDialogId, newTopicId, archive, origMsg)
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

    /**
     * Builds a real server-reusable `TLRPC.InputMedia` from the deleted message's Photo or Document
     * (Video, Video Note, Voice, GIF, Sticker, File). Telegram's CDN keeps photo/document objects
     * alive even after the message itself is deleted — so this re-sends the REAL playable photo/video
     * with full Gallery save support!
     */
    private fun buildReusableInputMedia(media: TLRPC.MessageMedia?): Pair<TLRPC.InputMedia, Boolean>? {
        if (media == null || media is TLRPC.TL_messageMediaEmpty) return null
        return when (media) {
            is TLRPC.TL_messageMediaPhoto -> {
                val p = media.photo as? TLRPC.TL_photo ?: return null
                if (p.id == 0L) return null
                val inp = TLRPC.TL_inputMediaPhoto().apply {
                    id = TLRPC.TL_inputPhoto().apply {
                        id = p.id
                        access_hash = p.access_hash
                        file_reference = p.file_reference ?: ByteArray(0)
                    }
                }
                Pair(inp, true)
            }
            is TLRPC.TL_messageMediaDocument -> {
                val d = media.document as? TLRPC.TL_document ?: return null
                if (d.id == 0L) return null
                val inp = TLRPC.TL_inputMediaDocument().apply {
                    id = TLRPC.TL_inputDocument().apply {
                        id = d.id
                        access_hash = d.access_hash
                        file_reference = d.file_reference ?: ByteArray(0)
                    }
                }
                // Stickers & round video notes don't accept captions on Telegram servers
                val mime = d.mime_type.orEmpty()
                val isSticker = mime.contains("webp") || mime.contains("tgsticker") || mime.contains("webm")
                val isRound = d.attributes?.any { it is TLRPC.TL_documentAttributeVideo && it.round_message } == true
                Pair(inp, !isSticker && !isRound)
            }
            else -> null
        }
    }

    private fun sendToTopic(
        account: Int,
        vaultDialogId: Long,
        topicId: Int,
        archive: FormattedArchive,
        origMsg: TLRPC.Message
    ) {
        try {
            val mc = MessagesController.getInstance(account)
            val targetPeer = mc.getInputPeer(vaultDialogId)
            if (targetPeer == null || targetPeer is TLRPC.TL_inputPeerEmpty) return

            val reusable = buildReusableInputMedia(origMsg.media)
            if (reusable != null) {
                val (inputMedia, supportsCaption) = reusable
                val canInlineCaption = supportsCaption && archive.text.length <= 1020
                val mediaReq = TLRPC.TL_messages_sendMedia().apply {
                    peer = targetPeer
                    media = inputMedia
                    message = if (canInlineCaption) archive.text else ""
                    random_id = Utilities.random.nextLong()
                    silent = true
                    background = true
                    if (topicId > 0) {
                        flags = flags or 1
                        reply_to = TLRPC.TL_inputReplyToMessage().apply {
                            flags = flags or 1
                            reply_to_msg_id = topicId
                            top_msg_id = topicId
                        }
                    }
                    if (canInlineCaption && archive.entities.isNotEmpty()) {
                        flags = flags or 8
                        entities.addAll(archive.entities)
                    }
                }
                ConnectionsManager.getInstance(account).sendRequest(mediaReq) { _, err ->
                    if (err != null) {
                        FileLog.e("NeogramVaultGroup.sendMedia failed (${err.text}), retrying cleanly...")
                        // Retry media without caption/entities if caption was rejected, AND always send text archive!
                        if (canInlineCaption) {
                            val bareMediaReq = TLRPC.TL_messages_sendMedia().apply {
                                peer = targetPeer
                                media = inputMedia
                                message = ""
                                random_id = Utilities.random.nextLong()
                                silent = true
                                background = true
                                if (topicId > 0) {
                                    flags = flags or 1
                                    reply_to = TLRPC.TL_inputReplyToMessage().apply {
                                        flags = flags or 1
                                        reply_to_msg_id = topicId
                                        top_msg_id = topicId
                                    }
                                }
                            }
                            ConnectionsManager.getInstance(account).sendRequest(bareMediaReq) { _, _ -> }
                        }
                        sendTextToTopic(account, targetPeer, topicId, archive)
                    } else if (!canInlineCaption) {
                        // Media succeeded without caption (sticker / round video / long text) -> send metadata right after!
                        sendTextToTopic(account, targetPeer, topicId, archive)
                    }
                }
                return
            }

            // Text-only or unsupported media -> send formatted text with clickable entities
            sendTextToTopic(account, targetPeer, topicId, archive)
        } catch (t: Throwable) {
            FileLog.e("NeogramVaultGroup.sendToTopic", t)
        }
    }

    private fun sendTextToTopic(
        account: Int,
        targetPeer: TLRPC.InputPeer,
        topicId: Int,
        archive: FormattedArchive
    ) {
        val req = TLRPC.TL_messages_sendMessage().apply {
            peer = targetPeer
            message = archive.text
            random_id = Utilities.random.nextLong()
            no_webpage = true
            silent = true
            background = true
            if (topicId > 0) {
                flags = flags or 1
                reply_to = TLRPC.TL_inputReplyToMessage().apply {
                    flags = flags or 1
                    reply_to_msg_id = topicId
                    top_msg_id = topicId
                }
            }
            if (archive.entities.isNotEmpty()) {
                flags = flags or 8
                entities.addAll(archive.entities)
            }
        }
        ConnectionsManager.getInstance(account).sendRequest(req) { _, err ->
            if (err != null && archive.entities.isNotEmpty()) {
                // Fallback without entities if an entity was rejected by server
                val plainReq = TLRPC.TL_messages_sendMessage().apply {
                    peer = targetPeer
                    message = archive.text
                    random_id = Utilities.random.nextLong()
                    no_webpage = true
                    silent = true
                    background = true
                    if (topicId > 0) {
                        flags = flags or 1
                        reply_to = TLRPC.TL_inputReplyToMessage().apply {
                            flags = flags or 1
                            reply_to_msg_id = topicId
                            top_msg_id = topicId
                        }
                    }
                }
                ConnectionsManager.getInstance(account).sendRequest(plainReq) { _, _ -> }
            }
        }
    }

    private fun describeMedia(media: TLRPC.MessageMedia?): String? {
        if (media == null || media is TLRPC.TL_messageMediaEmpty) return null
        return when (media) {
            is TLRPC.TL_messageMediaPhoto -> "Фото"
            is TLRPC.TL_messageMediaDocument -> {
                val doc = media.document
                val mime = doc?.mime_type.orEmpty()
                val isRound = doc?.attributes?.any { it is TLRPC.TL_documentAttributeVideo && it.round_message } == true
                when {
                    isRound -> "Відеоповідомлення (кружечок)"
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
