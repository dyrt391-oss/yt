package com.yt.App.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.yt.App.security.KeystoreCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupHistoryEntry(
    val id: String,
    val timestamp: Long,
    val encrypted: Boolean,
    val tableCount: Int,
    val recordCount: Int,
    val destinationLabel: String
)

data class StorageUsageOverview(
    val dbSizeBytes: Long,
    val filesSizeBytes: Long,
    val cacheSizeBytes: Long,
    val totalRecordsCount: Int
)

object BackupRestoreManager {

    private const val BACKUP_FORMAT_VERSION = 1
    private const val ENCRYPTED_PREFIX = "YT_ENC_V1:"

    private val ALL_TABLES = listOf(
        "bank_accounts",
        "email_accounts",
        "social_accounts",
        "gym_days",
        "gym_muscle_groups",
        "gym_exercises",
        "gym_sessions",
        "gym_alarms",
        "gym_settings",
        "purchase_items",
        "asbeza_items",
        "daily_schedule_slots",
        "drawplan_projects",
        "building_estimates",
        "property_valuations",
        "survey_estimations",
        "savings_months",
        "savings_records",
        "savings_alarms",
        "savings_confirmations",
        "monthly_day_records",
        "monthly_goals",
        "pdf_forms_meta",
        "zodiac_profile",
        "ethiopian_recipes",
        "cooking_history",
        "youtube_record_projects",
        "youtube_video_projects",
        "youtube_text_templates",
        "id_cards",
        "smart_daily_programs",
        "smart_daily_history",
        "savings_plans",
        "zodiac_extended_state"
    )

    suspend fun exportFullBackupString(
        context: Context,
        db: YtDatabase,
        crypto: KeystoreCryptoManager,
        passphrase: String?
    ): Pair<String, BackupHistoryEntry> = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("formatVersion", BACKUP_FORMAT_VERSION)
        root.put("package", "com.yt.App")
        root.put("exportedAt", System.currentTimeMillis())

        val tablesObj = JSONObject()
        var totalRecords = 0
        val rdb = db.readableDatabase

        ALL_TABLES.forEach { table ->
            val rows = JSONArray()
            rdb.rawQuery("SELECT * FROM `$table`", null).use { c ->
                while (c.moveToNext()) {
                    val rowObj = JSONObject()
                    for (i in 0 until c.columnCount) {
                        val col = c.getColumnName(i)
                        when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> rowObj.put(col, JSONObject.NULL)
                            Cursor.FIELD_TYPE_INTEGER -> rowObj.put(col, c.getLong(i))
                            Cursor.FIELD_TYPE_FLOAT -> rowObj.put(col, c.getDouble(i))
                            Cursor.FIELD_TYPE_STRING -> rowObj.put(col, c.getString(i))
                            Cursor.FIELD_TYPE_BLOB -> rowObj.put(col, "")
                        }
                    }
                    rows.put(rowObj)
                    totalRecords++
                }
            }
            tablesObj.put(table, rows)
        }
        root.put("tables", tablesObj)

        val plainJson = root.toString()
        val safePassphrase = passphrase?.takeIf { it.isNotBlank() }
        val encrypted = safePassphrase != null
        val payload = if (safePassphrase != null) {
            ENCRYPTED_PREFIX + crypto.encryptWithPassphrase(plainJson, safePassphrase)
        } else {
            plainJson
        }

        val entry = BackupHistoryEntry(
            id = "bak_${System.currentTimeMillis()}",
            timestamp = System.currentTimeMillis(),
            encrypted = encrypted,
            tableCount = ALL_TABLES.size,
            recordCount = totalRecords,
            destinationLabel = if (encrypted) "Encrypted (.ytbak)" else "JSON (.json)"
        )
        recordBackupHistory(context, entry)
        payload to entry
    }

    suspend fun restoreFromBackupString(
        context: Context,
        db: YtDatabase,
        crypto: KeystoreCryptoManager,
        rawContent: String,
        passphrase: String?
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val jsonText = if (rawContent.startsWith(ENCRYPTED_PREFIX)) {
                if (passphrase.isNullOrBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Passphrase required for encrypted backup"))
                }
                crypto.decryptWithPassphrase(rawContent.removePrefix(ENCRYPTED_PREFIX), passphrase)
            } else {
                rawContent
            }

            val root = JSONObject(jsonText)
            if (root.optString("package") != "com.yt.App" || !root.has("tables")) {
                return@withContext Result.failure(IllegalArgumentException("Invalid YT backup file"))
            }

            val tablesObj = root.getJSONObject("tables")
            val wdb = db.writableDatabase
            var restoredRows = 0

            wdb.beginTransaction()
            try {
                ALL_TABLES.forEach { table ->
                    if (!tablesObj.has(table)) return@forEach
                    val arr = tablesObj.getJSONArray(table)
                    val validCols = getTableColumns(wdb, table)
                    if (validCols.isEmpty()) return@forEach

                    for (idx in 0 until arr.length()) {
                        val row = arr.getJSONObject(idx)
                        val cv = ContentValues()
                        val keys = row.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            if (k !in validCols) continue
                            if (row.isNull(k)) {
                                cv.putNull(k)
                            } else {
                                val v = row.get(k)
                                when (v) {
                                    is Int -> cv.put(k, v)
                                    is Long -> cv.put(k, v)
                                    is Double -> cv.put(k, v)
                                    is Boolean -> cv.put(k, if (v) 1 else 0)
                                    else -> cv.put(k, v.toString())
                                }
                            }
                        }
                        if (cv.size() > 0) {
                            wdb.insertWithOnConflict(table, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                            restoredRows++
                        }
                    }
                }
                wdb.setTransactionSuccessful()
            } finally {
                wdb.endTransaction()
            }

            db.ytDao().notifyAllTables()
            Result.success(restoredRows)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getTableColumns(db: SQLiteDatabase, table: String): Set<String> {
        val cols = HashSet<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            val idx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (idx >= 0) cols.add(c.getString(idx))
            }
        }
        return cols
    }

    suspend fun getStorageOverview(context: Context, db: YtDatabase): StorageUsageOverview = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(YtDatabase.DATABASE_NAME)
        val dbBytes = if (dbFile.exists()) dbFile.length() else 0L
        val filesBytes = folderSize(context.filesDir)
        val cacheBytes = folderSize(context.cacheDir)
        var totalRecs = 0
        ALL_TABLES.forEach { t ->
            try {
                db.readableDatabase.rawQuery("SELECT COUNT(*) FROM `$t`", null).use { c ->
                    if (c.moveToFirst()) totalRecs += c.getInt(0)
                }
            } catch (_: Exception) {}
        }
        StorageUsageOverview(
            dbSizeBytes = dbBytes,
            filesSizeBytes = filesBytes,
            cacheSizeBytes = cacheBytes,
            totalRecordsCount = totalRecs
        )
    }

    suspend fun clearCacheOnly(context: Context): Long = withContext(Dispatchers.IO) {
        val before = folderSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        before
    }

    fun getBackupHistory(context: Context): List<BackupHistoryEntry> {
        val prefs = context.getSharedPreferences("yt_backup_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("history_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BackupHistoryEntry(
                    id = o.optString("id"),
                    timestamp = o.optLong("timestamp"),
                    encrypted = o.optBoolean("encrypted"),
                    tableCount = o.optInt("tableCount"),
                    recordCount = o.optInt("recordCount"),
                    destinationLabel = o.optString("destinationLabel")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun recordBackupHistory(context: Context, entry: BackupHistoryEntry) {
        val list = (listOf(entry) + getBackupHistory(context)).take(20)
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("timestamp", it.timestamp)
                    put("encrypted", it.encrypted)
                    put("tableCount", it.tableCount)
                    put("recordCount", it.recordCount)
                    put("destinationLabel", it.destinationLabel)
                }
            )
        }
        context.getSharedPreferences("yt_backup_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("history_json", arr.toString())
            .apply()
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var sum = 0L
        dir.walkTopDown().forEach { f -> if (f.isFile) sum += f.length() }
        return sum
    }
}
