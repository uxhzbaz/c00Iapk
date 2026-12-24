package com.example.c001apk.util

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object AppDataManager {

    var lastError: String = ""
        private set

    private val DB_VERSIONS = mapOf(
        "recent_emoji.db" to 2, "user_blacklist.db" to 2,
        "topic_blacklist.db" to 2, "search_history.db" to 2,
        "browse_history.db" to 1, "feed_favorite.db" to 2,
        "home_menu.db" to 5, "recent_at_user.db" to 2
    )

    private const val MAGIC = "C01E"
    private const val PBKDF2_ITER = 100_000
    private const val KEY_LEN = 256

    private val DB_NAMES = listOf(
        "recent_emoji.db", "user_blacklist.db", "topic_blacklist.db",
        "search_history.db", "browse_history.db", "feed_favorite.db",
        "home_menu.db", "recent_at_user.db"
    )

    private val PREF_WHITELIST = listOf(
        "app_settings.xml", "publish_drafts.xml", "compare_products.xml"
    )

    fun backup(context: Context, uri: Uri, password: String? = null): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { raw ->
            val out: OutputStream = if (password.isNullOrEmpty()) raw else {
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
                raw.write(MAGIC.toByteArray()); raw.write(salt); raw.write(iv)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
                }
                CipherOutputStream(raw, cipher)
            }
            ZipOutputStream(out).use { zip ->
                zip.setLevel(Deflater.BEST_COMPRESSION)
                val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/settings.xml")
                addPrefsFile(zip, prefsFile)

                DB_NAMES.forEach { name ->
                    addDatabaseDump(zip, context, name)
                }
                val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
                PREF_WHITELIST.forEach { name ->
                    addFile(zip, File(prefsDir, name), "shared_prefs/$name")
                }
            }
} ?: return false
    }.onFailure { lastError = it.message ?: it.javaClass.simpleName }.isSuccess

    private fun addDatabaseDump(zip: ZipOutputStream, context: Context, name: String) {
        val file = context.getDatabasePath(name)
        if (!file.exists()) return
        val dump = StringBuilder()
        runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
                .use { db ->
                    db.rawQuery(
                        "SELECT sql FROM sqlite_master " +
                            "WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' " +
                            "AND name != 'android_metadata'",
                        null
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            dump.append(cursor.getString(0)).append(";\n")
                        }
                    }
                    db.rawQuery(
                        "SELECT name FROM sqlite_master WHERE type='table' " +
                            "AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata'",
                        null
                    ).use { tables ->
                        while (tables.moveToNext()) {
                            val table = tables.getString(0)
                            dumpTableCodes(db, dump, table)
                        }
                    }
                }
        }
        if (dump.isEmpty()) return
        DB_VERSIONS[name]?.let { dump.append("PRAGMA user_version=").append(it).append(";\n") }
        zip.putNextEntry(ZipEntry("databases/$name.sql"))
        zip.write(dump.toString().toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun dumpTableCodes(db: SQLiteDatabase, dump: StringBuilder, table: String) {
        val columns = ArrayList<String>()
        db.rawQuery("PRAGMA table_info(\"$table\")", null).use { cursor ->
            while (cursor.moveToNext()) columns.add(cursor.getString(1))
        }
        val keep = when {
            table == "room_master_table" || table == "HomeMenu" -> columns
            "fid" in columns -> listOf("fid")
            "data" in columns -> listOf("data")
            "username" in columns -> listOf("username")
            else -> return
        }
        val select = keep.joinToString(",") { "\"$it\"" }
        db.rawQuery("SELECT $select FROM \"$table\"", null).use { rows ->
            var index = 0L
            while (rows.moveToNext()) {
                index++
                val values = columns.joinToString(",") { column ->
                    val keepIndex = keep.indexOf(column)
                    when {
                        keepIndex >= 0 -> sqlValue(rows, keepIndex)
                        column == "id" -> index.toString()
                        column == "isEnable" -> "1"
                        column == "position" -> index.toString()
                        column == "group" -> "'recent'"
                        column == "pubDate" -> "'0'"
                        else -> "''"
                    }
                }
                val columnList = columns.joinToString(",") { "\"$it\"" }
                dump.append("INSERT OR REPLACE INTO \"").append(table)
                    .append("\"(").append(columnList).append(") VALUES(")
                    .append(values).append(");\n")
            }
        }
    }

    private fun sqlValue(rows: android.database.Cursor, index: Int): String =
        when (rows.getType(index)) {
            android.database.Cursor.FIELD_TYPE_NULL -> "NULL"
            android.database.Cursor.FIELD_TYPE_INTEGER -> rows.getLong(index).toString()
            android.database.Cursor.FIELD_TYPE_FLOAT -> rows.getDouble(index).toString()
            android.database.Cursor.FIELD_TYPE_BLOB ->
                "X'" + rows.getBlob(index).joinToString("") { "%02x".format(it) } + "'"
            else -> "'" + rows.getString(index).replace("'", "''") + "'"
        }

    private fun checkpoint(context: Context, name: String) = runCatching {
        SQLiteDatabase.openDatabase(
            context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE
        ).use { db ->
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { c -> c.moveToFirst() }
            db.execSQL("PRAGMA optimize")
            db.execSQL("VACUUM")
        }
    }

    private fun addPrefsFile(zip: ZipOutputStream, file: File) {
        if (!file.exists()) return
        val volatileKeys = listOf(
            "lastCheck", "badge", "notificationCount"
        )
        var text = file.readText()
        volatileKeys.forEach { key ->
            text = text.replace(
                Regex("""\s*<(?:string|int|long|boolean|float) name="$key[^"]*"[^>]*(?:/>|>.*?</(?:string|int|long|boolean|float)>)"""),
                ""
            )
        }
        text = text.replace(Regex(">\\s+<"), "><").trim()
        zip.putNextEntry(ZipEntry("shared_prefs/settings.xml"))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    fun restore(
        context: Context,
        uri: Uri,
        password: String? = null,
        keepDeviceModel: Boolean = true
    ): Boolean = runCatching {
        val savedModel = PrefManager.MODEL
        val savedDevice = PrefManager.xAppDevice
        context.contentResolver.openInputStream(uri)?.use { raw ->
            val buffered = raw.buffered().apply { mark(4) }
            val magic = ByteArray(4)
            val isEncrypted = buffered.read(magic) == 4 && String(magic) == MAGIC
            val input: InputStream = if (!isEncrypted) {
                buffered.reset(); buffered
            } else {
                if (password.isNullOrEmpty()) return false
                val salt = ByteArray(16); val iv = ByteArray(12)
                buffered.read(salt); buffered.read(iv)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
                }
                CipherInputStream(buffered, cipher)
            }
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val target = when {
                        entry.name.startsWith("shared_prefs/") ->
                            File(context.applicationInfo.dataDir, entry.name)

                        entry.name.startsWith("databases/") ->
                            File(
                                context.getDatabasePath(DB_NAMES.first()).parentFile,
                                entry.name.removePrefix("databases/")
                            )

                        else -> null
                    }
                    if (entry.name.startsWith("databases/") &&
                        entry.name.endsWith(".sql")
                    ) {
                        val dbName = entry.name.removePrefix("databases/")
                            .removeSuffix(".sql")
                        val sql = zip.readBytes().toString(Charsets.UTF_8)
                        val dbFile = context.getDatabasePath(dbName)
                        dbFile.parentFile?.mkdirs()
                        listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
                            File(dbFile.path + suffix).delete()
                        }
                        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
                            db.beginTransaction()
                            try {
                                sql.split(";\n").map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .filterNot {
                                        it.contains("android_metadata", ignoreCase = true) &&
                                            it.startsWith("CREATE", ignoreCase = true)
                                    }
                                    .forEach { statement -> db.execSQL(statement) }
                                DB_VERSIONS[dbName]?.let { db.version = it }
                                db.setTransactionSuccessful()
                            } finally {
                                db.endTransaction()
                            }
                        }
                    } else {
                        target?.let {
                            it.parentFile?.mkdirs()
                            it.outputStream().use { out -> zip.copyTo(out) }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: return false
        if (keepDeviceModel) restoreDeviceModel(context, savedModel, savedDevice)
    }.onFailure { lastError = it.message ?: it.javaClass.simpleName }.isSuccess

    private fun restoreDeviceModel(context: Context, model: String, device: String) {
        val file = File(context.applicationInfo.dataDir, "shared_prefs/settings.xml")
        if (!file.exists()) return
        var text = file.readText()
        text = replacePrefString(text, "MODEL", model)
        text = replacePrefString(text, "xAppDevice", device)
        file.writeText(text)
    }

    private fun replacePrefString(xml: String, key: String, value: String): String {
        val tag = "<string name=\"$key\">"
        val regex = Regex(Regex.escape(tag) + "[^<]*</string>")
        return if (regex.containsMatchIn(xml)) regex.replace(xml, "$tag$value</string>")
        else xml.replaceFirst("</map>", "    $tag$value</string>\n</map>")
    }

    fun restartApp(context: Context) {
        PrefManager.flush()
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val restartIntent = Intent.makeRestartActivityTask(launchIntent?.component)
        context.startActivity(restartIntent)
        Runtime.getRuntime().exit(0)
    }

    private fun addFile(zip: ZipOutputStream, file: File, entryName: String) {
        if (!file.exists()) return
        zip.putNextEntry(ZipEntry(entryName))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITER, KEY_LEN)
        val secret = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
        return SecretKeySpec(secret.encoded, "AES")
    }
}
