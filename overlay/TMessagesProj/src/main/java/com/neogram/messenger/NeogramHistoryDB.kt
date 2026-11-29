package com.neogram.messenger

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import java.util.concurrent.ConcurrentHashMap

/**
 * Neogram Anti-Delete & Message Edit History Vault (SQLite + O(1) 120Hz memory cache).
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

    // Fast O(1) caches for zero-jank 120Hz ChatMessageCell rendering
    private val deletedKeys = ConcurrentHashMap<String, Boolean>()
    private val editCountCache = ConcurrentHashMap<String, Int>()

    @Volatile
    private var cacheLoaded = false

    private fun key(account: Int, dialogId: Long, msgId: Int): String = "$account:$dialogId:$msgId"
    private fun msgOnlyKey(account: Int, msgId: Int): String = "$account:*:$msgId"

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
                        deletedKeys[key(acc, did, mid)] = true
                        if (did == 0L) {
                            deletedKeys[msgOnlyKey(acc, mid)] = true
                        }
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

    @JvmStatic
    fun markDeleted(account: Int, dialogId: Long, msgId: Int, textPreview: String?) {
        if (msgId <= 0) return
        deletedKeys[key(account, dialogId, msgId)] = true
        if (dialogId == 0L) {
            deletedKeys[msgOnlyKey(account, msgId)] = true
        }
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
        val now = System.currentTimeMillis()
        try {
            val db = getHelper().writableDatabase
            db.beginTransaction()
            try {
                for (mid in msgIds) {
                    if (mid <= 0) continue
                    deletedKeys[key(account, dialogId, mid)] = true
                    if (dialogId == 0L) {
                        deletedKeys[msgOnlyKey(account, mid)] = true
                    }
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

    @JvmStatic
    fun isDeleted(account: Int, dialogId: Long, msgId: Int): Boolean {
        if (!NeogramConfig.antiDeleteEnabled || !NeogramConfig.antiDeleteShowBadge) return false
        if (!cacheLoaded) warmCache()
        return deletedKeys.containsKey(key(account, dialogId, msgId)) ||
            deletedKeys.containsKey(msgOnlyKey(account, msgId))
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
