package com.neogram.messenger

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Neogram v7 Bulletproof Anti-Delete & Message Edit History Vault:
 *  - Distinguishes YOUR own manual deletions (including re-deleting already-deleted 🗑 messages!)
 *    from REMOTE deletions by other people!
 *  - Normalizes dialogId / -dialogId for DMs, Groups, and Channels so 🗑 badge ALWAYS shows reliably.
 *  - Triggers live UI refresh so the 🗑 badge appears instantly in open chats.
 */
object NeogramHistoryDB {

    data class DeletedRecord(
        val account: Int,
        val dialogId: Long,
        val msgId: Int,
        val deletedAt: Long,
        val textPreview: String
    )

    data class EditRecord(
        val id: Long,
        val account: Int,
        val dialogId: Long,
        val msgId: Int,
        val editedAt: Long,
        val oldText: String
    )

    private class DbHelper(context: Context) : SQLiteOpenHelper(context, "neogram_vault.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS deleted_messages (" +
                    "account INTEGER NOT NULL," +
                    "dialog_id INTEGER NOT NULL," +
                    "msg_id INTEGER NOT NULL," +
                    "deleted_at INTEGER NOT NULL," +
                    "text_preview TEXT," +
                    "PRIMARY KEY (account, dialog_id, msg_id)" +
                    ")"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS edit_history (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "account INTEGER NOT NULL," +
                    "dialog_id INTEGER NOT NULL," +
                    "msg_id INTEGER NOT NULL," +
                    "edited_at INTEGER NOT NULL," +
                    "old_text TEXT NOT NULL" +
                    ")"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_edit_lookup ON edit_history(account, dialog_id, msg_id)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    @Volatile
    private var helper: DbHelper? = null

    private val deletedKeys = ConcurrentHashMap<String, Boolean>()
    private val viewOnceOpenedKeys = ConcurrentHashMap<String, Boolean>()
    private val editCountCache = ConcurrentHashMap<String, Int>()
    // Short-lived allowlist for YOUR manual Delete clicks (so you can ALWAYS delete any message, including 🗑 ones!)
    private val userAllowedDeletes = ConcurrentHashMap<String, Long>()

    @Volatile
    private var cacheLoaded = false

    private fun key(account: Int, dialogId: Long, msgId: Int): String = "$account:$dialogId:$msgId"
    private fun msgOnlyKey(account: Int, msgId: Int): String = "$account:*:$msgId"
    private fun allowKey(account: Int, msgId: Int): String = "$account:$msgId"

    private fun getHelper(): DbHelper {
        var h = helper
        if (h == null) {
            synchronized(this) {
                h = helper
                if (h == null) {
                    h = DbHelper(ApplicationLoader.applicationContext)
                    helper = h
                }
            }
        }
        return h!!
    }

    @JvmStatic
    fun warmCache() {
        if (cacheLoaded) return
        synchronized(this) {
            if (cacheLoaded) return
            try {
                val db = getHelper().readableDatabase
                db.rawQuery("SELECT account, dialog_id, msg_id FROM deleted_messages", null).use { c ->
                    while (c.moveToNext()) {
                        val acc = c.getInt(0)
                        val did = c.getLong(1)
                        val mid = c.getInt(2)
                        putKeyVariants(acc, did, mid)
                    }
                }
                db.rawQuery(
                    "SELECT account, dialog_id, msg_id, COUNT(*) FROM edit_history GROUP BY account, dialog_id, msg_id",
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        editCountCache[key(c.getInt(0), c.getLong(1), c.getInt(2))] = c.getInt(3)
                    }
                }
                cacheLoaded = true
            } catch (t: Throwable) {
                FileLog.e("NeogramHistoryDB.warmCache", t)
            }
        }
    }

    private fun putKeyVariants(account: Int, dialogId: Long, msgId: Int) {
        deletedKeys[key(account, dialogId, msgId)] = true
        if (dialogId != 0L) {
            deletedKeys[key(account, -dialogId, msgId)] = true
        } else {
            deletedKeys[msgOnlyKey(account, msgId)] = true
        }
    }

    private fun removeKeyVariants(account: Int, dialogId: Long, msgId: Int) {
        deletedKeys.remove(key(account, dialogId, msgId))
        if (dialogId != 0L) {
            deletedKeys.remove(key(account, -dialogId, msgId))
        }
        deletedKeys.remove(msgOnlyKey(account, msgId))
    }

    /**
     * Called when YOU explicitly tap Delete in MessagesController.deleteMessages(...).
     * Lets your manual deletion go through cleanly — even on messages already marked 🗑 видалено!
     */
    @JvmStatic
    fun allowUserDelete(account: Int, dialogId: Long, msgIds: List<Int>?) {
        if (msgIds == null || msgIds.isEmpty()) return
        val expires = System.currentTimeMillis() + 12_000L
        for (mid in msgIds) {
            userAllowedDeletes[allowKey(account, mid)] = expires
        }
    }

    /**
     * Returns true if this deletion batch was initiated by the USER (not a remote sender).
     * Also permanently removes those records from NeogramHistoryDB so they are genuinely deleted.
     */
    @JvmStatic
    fun consumeUserAllowedDelete(account: Int, dialogId: Long, msgIds: List<Int>?): Boolean {
        if (msgIds == null || msgIds.isEmpty()) return false
        val now = System.currentTimeMillis()
        var anyAllowed = false
        for (mid in msgIds) {
            val exp = userAllowedDeletes[allowKey(account, mid)]
            if (exp != null && now < exp) {
                anyAllowed = true
                userAllowedDeletes.remove(allowKey(account, mid))
            }
        }
        if (!anyAllowed) return false

        // Clean up from local vault & memory cache so user's manual delete is permanent
        try {
            val db = getHelper().writableDatabase
            val absDid = abs(dialogId)
            for (mid in msgIds) {
                removeKeyVariants(account, dialogId, mid)
                db.delete(
                    "deleted_messages",
                    "account=? AND msg_id=? AND (dialog_id=? OR dialog_id=? OR dialog_id=0)",
                    arrayOf(account.toString(), mid.toString(), absDid.toString(), (-absDid).toString())
                )
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.consumeUserAllowedDelete", t)
        }
        return true
    }

    @JvmStatic
    fun markDeleted(account: Int, dialogId: Long, msgId: Int, textPreview: String?) {
        if (msgId <= 0) return
        if (!cacheLoaded) warmCache()
        putKeyVariants(account, dialogId, msgId)
        try {
            val cv = ContentValues().apply {
                put("account", account)
                put("dialog_id", dialogId)
                put("msg_id", msgId)
                put("deleted_at", System.currentTimeMillis())
                put("text_preview", (textPreview ?: "").take(400))
            }
            getHelper().writableDatabase.insertWithOnConflict(
                "deleted_messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE
            )
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.markDeleted", t)
        }
    }

    @JvmStatic
    fun markDeletedBatch(account: Int, dialogId: Long, msgIds: List<Int>?) {
        if (msgIds == null || msgIds.isEmpty()) return
        if (!cacheLoaded) warmCache()
        val now = System.currentTimeMillis()
        try {
            val db = getHelper().writableDatabase
            db.beginTransaction()
            try {
                for (mid in msgIds) {
                    if (mid <= 0) continue
                    putKeyVariants(account, dialogId, mid)
                    val cv = ContentValues().apply {
                        put("account", account)
                        put("dialog_id", dialogId)
                        put("msg_id", mid)
                        put("deleted_at", now)
                        put("text_preview", "")
                    }
                    db.insertWithOnConflict("deleted_messages", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.markDeletedBatch", t)
        }
    }

    /**
     * Instantly refreshes open chat & dialog list cells so the 🗑 badge appears live with zero delay.
     */
    @JvmStatic
    fun notifyDeletedUiRefresh(account: Int) {
        try {
            AndroidUtilities.runOnUIThread {
                NotificationCenter.getInstance(account)
                    .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL)
            }
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun isDeleted(account: Int, dialogId: Long, msgId: Int): Boolean {
        if (!NeogramConfig.antiDeleteEnabled || !NeogramConfig.antiDeleteShowBadge) return false
        if (!cacheLoaded) warmCache()
        return deletedKeys.containsKey(key(account, dialogId, msgId)) ||
            (dialogId != 0L && deletedKeys.containsKey(key(account, -dialogId, msgId))) ||
            deletedKeys.containsKey(msgOnlyKey(account, msgId))
    }

    @JvmStatic
    fun markViewOnceOpened(account: Int, dialogId: Long, msgId: Int) {
        if (msgId <= 0) return
        viewOnceOpenedKeys[key(account, dialogId, msgId)] = true
        notifyDeletedUiRefresh(account)
    }

    @JvmStatic
    fun isViewOnceOpened(account: Int, dialogId: Long, msgId: Int): Boolean {
        return viewOnceOpenedKeys.containsKey(key(account, dialogId, msgId))
    }

    @JvmStatic
    fun recordEdit(account: Int, dialogId: Long, msgId: Int, oldText: String?, newText: String?) {
        if (!NeogramConfig.saveEditHistory || msgId <= 0) return
        val oldTrim = oldText?.trim() ?: ""
        val newTrim = newText?.trim() ?: ""
        if (oldTrim.isEmpty() || oldTrim == newTrim) return
        try {
            val cv = ContentValues().apply {
                put("account", account)
                put("dialog_id", dialogId)
                put("msg_id", msgId)
                put("edited_at", System.currentTimeMillis())
                put("old_text", oldTrim)
            }
            getHelper().writableDatabase.insert("edit_history", null, cv)
            val k = key(account, dialogId, msgId)
            editCountCache[k] = (editCountCache[k] ?: 0) + 1
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.recordEdit", t)
        }
    }

    @JvmStatic
    fun getEditCount(account: Int, dialogId: Long, msgId: Int): Int {
        if (!NeogramConfig.saveEditHistory) return 0
        if (!cacheLoaded) warmCache()
        return editCountCache[key(account, dialogId, msgId)] ?: 0
    }

    @JvmStatic
    fun getEditHistory(account: Int, dialogId: Long, msgId: Int): List<EditRecord> {
        val list = ArrayList<EditRecord>()
        try {
            getHelper().readableDatabase.rawQuery(
                "SELECT id, edited_at, old_text FROM edit_history WHERE account=? AND dialog_id=? AND msg_id=? ORDER BY edited_at DESC LIMIT 50",
                arrayOf(account.toString(), dialogId.toString(), msgId.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(EditRecord(c.getLong(0), account, dialogId, msgId, c.getLong(1), c.getString(2)))
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.getEditHistory", t)
        }
        return list
    }

    @JvmStatic
    fun getRecentDeleted(limit: Int = 80): List<DeletedRecord> {
        val list = ArrayList<DeletedRecord>()
        try {
            getHelper().readableDatabase.rawQuery(
                "SELECT account, dialog_id, msg_id, deleted_at, text_preview FROM deleted_messages ORDER BY deleted_at DESC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        DeletedRecord(
                            c.getInt(0),
                            c.getLong(1),
                            c.getInt(2),
                            c.getLong(3),
                            c.getString(4) ?: ""
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.getRecentDeleted", t)
        }
        return list
    }

    @JvmStatic
    fun getStats(): Pair<Int, Int> {
        var delCount = 0
        var editCount = 0
        try {
            val db = getHelper().readableDatabase
            db.rawQuery("SELECT COUNT(*) FROM deleted_messages", null).use { c ->
                if (c.moveToFirst()) delCount = c.getInt(0)
            }
            db.rawQuery("SELECT COUNT(*) FROM edit_history", null).use { c ->
                if (c.moveToFirst()) editCount = c.getInt(0)
            }
        } catch (_: Throwable) {
        }
        return Pair(delCount, editCount)
    }

    @JvmStatic
    fun clearVault() {
        try {
            val db = getHelper().writableDatabase
            db.delete("deleted_messages", null, null)
            db.delete("edit_history", null, null)
            deletedKeys.clear()
            editCountCache.clear()
        } catch (t: Throwable) {
            FileLog.e("NeogramHistoryDB.clearVault", t)
        }
    }
}
