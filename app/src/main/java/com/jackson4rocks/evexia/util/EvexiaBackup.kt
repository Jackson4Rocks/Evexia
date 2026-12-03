package com.jackson4rocks.evexia.util

import android.content.Context
import android.net.Uri
import android.database.Cursor
import android.util.Base64
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteStatement
import com.jackson4rocks.evexia.data.PreferencesRepository
import com.jackson4rocks.evexia.ui.FlowAiHistoryStore
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object EvexiaBackup {
    const val MIME_TYPE = "application/vnd.evexia.backup+zip"
    const val FILE_NAME = "Evexia Backup.evexia"

    private const val FORMAT = "evexia-backup"
    private const val FORMAT_VERSION = 1
    private const val MAX_ENTRIES = 10_000
    private const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
    private const val MAX_DATABASE_JSON_BYTES = 256L * 1024 * 1024
    private const val MIN_BACKUP_DATABASE_VERSION = 2
    private val backupFileDirectories = setOf("documents", "images", "profile", "exports")
    private val discardOutputStream = object : OutputStream() {
        override fun write(value: Int) = Unit
        override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
    }

    private fun JSONObject.appendBackupTable(tableName: String, columns: List<String>) {
        val tables = getJSONArray("tables")
        require((0 until tables.length()).none { tables.getJSONObject(it).optString("name") == tableName }) {
            "This backup unexpectedly contains the $tableName table."
        }
        tables.put(
            JSONObject()
                .put("name", tableName)
                .put("columns", JSONArray(columns))
                .put("rows", JSONArray()),
        )
    }

    private fun upgradeDatabaseSnapshot(json: JSONObject, fromVersion: Int, toVersion: Int) {
        require(json.optInt("version") == fromVersion) {
            "The backup's database version doesn't match its manifest."
        }
        var version = fromVersion
        while (version < toVersion) {
            when (version) {
                2 -> {
                    json.appendBackupColumn("flashcards", "nextReviewAt") { JSONObject.NULL }
                    json.appendBackupColumn("flashcards", "intervalDays") { 0 }
                    json.appendBackupColumn("flashcards", "easeFactor") { 2.5 }
                    json.appendBackupColumn("flashcards", "repetitions") { 0 }
                    json.appendBackupColumn("flashcards", "lastReviewedAt") { JSONObject.NULL }
                    json.appendBackupColumn("exam_portions", "importance") { 1 }
                    val doneIndex = json.tableColumns("exam_portions").indexOf("done")
                    json.appendBackupColumn("exam_portions", "status") { row ->
                        if (doneIndex >= 0 && row.optInt(doneIndex) != 0) "COMPLETED" else "NOT_STARTED"
                    }
                    json.appendBackupColumn("exam_portions", "noteId") { JSONObject.NULL }
                    json.appendBackupColumn("exam_portions", "flashcardSetId") { JSONObject.NULL }
                }
                3 -> {
                    json.appendBackupColumn("tasks", "generatedForPortionId") { JSONObject.NULL }
                }
                4 -> {
                    json.appendBackupTable(
                        "focus_sessions",
                        listOf(
                            "id", "subjectId", "taskId", "startedAt", "endedAt",
                            "plannedMinutes", "breakMinutes", "completed", "mode",
                        ),
                    )
                    json.appendBackupTable(
                        "attendance_records",
                        listOf("id", "subjectId", "dateEpochDay", "attended", "note"),
                    )
                    json.appendBackupTable(
                        "assessments",
                        listOf("id", "subjectId", "title", "assessmentDate", "score", "maxScore", "note"),
                    )
                }
                else -> error("This backup's database version isn't supported.")
            }
            version++
        }
        json.put("version", toVersion)
    }

    private fun JSONObject.appendBackupColumn(
        tableName: String,
        columnName: String,
        valueForRow: (JSONArray) -> Any,
    ) {
        val table = getJSONArray("tables")
            .let { tables -> (0 until tables.length()).map(tables::getJSONObject) }
            .singleOrNull { it.optString("name") == tableName }
            ?: error("This backup is missing the $tableName table.")
        val columns = table.getJSONArray("columns")
        require((0 until columns.length()).none { columns.getString(it) == columnName }) {
            "This backup has an unexpected $tableName schema."
        }
        columns.put(columnName)
        val rows = table.getJSONArray("rows")
        for (index in 0 until rows.length()) {
            val row = rows.getJSONArray(index)
            row.put(valueForRow(row))
        }
    }

    private fun JSONObject.tableColumns(tableName: String): List<String> {
        val table = getJSONArray("tables")
            .let { tables -> (0 until tables.length()).map(tables::getJSONObject) }
            .singleOrNull { it.optString("name") == tableName }
            ?: error("This backup is missing the $tableName table.")
        val columns = table.getJSONArray("columns")
        return (0 until columns.length()).map(columns::getString)
    }
    private val tableOrder = listOf(
        "subjects",
        "timetable",
        "exams",
        "notes",
        "flashcard_sets",
        "exam_portions",
        "tasks",
        "flashcards",
        "library",
        "focus_sessions",
        "attendance_records",
        "assessments",
    )

    suspend fun export(
        context: Context,
        uri: Uri,
        database: RoomDatabase,
        preferences: PreferencesRepository,
        history: FlowAiHistoryStore,
    ) = withContext(Dispatchers.IO) {
        val snapshot = databaseSnapshot(database)
        val settings = preferences.exportBackupJson()
        val aiHistory = history.exportBackupJson()
        val output = context.contentResolver.openOutputStream(uri)
            ?: error("Couldn't create the backup file.")
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            zip.putText(
                "manifest.json",
                JSONObject()
                    .put("format", FORMAT)
                    .put("version", FORMAT_VERSION)
                    .put("databaseVersion", database.openHelper.writableDatabase.version)
                    .put("filesRoot", context.filesDir.absolutePath)
                    .toString(),
            )
            zip.putText("database.json", snapshot)
            zip.putText("preferences.json", settings)
            zip.putText("ai-history.json", aiHistory)
            val root = context.filesDir.canonicalFile
            root.walkTopDown()
                .filter {
                    it.isFile &&
                        it.relativeTo(root).invariantSeparatorsPath.substringBefore('/') in backupFileDirectories
                }
                .forEach { file ->
                    val canonical = file.canonicalFile
                    require(canonical.toPath().startsWith(root.toPath())) {
                        "A stored file points outside Evexia's private storage."
                    }
                    val relative = canonical.relativeTo(root).invariantSeparatorsPath
                    if (relative.substringBefore('/') == "evexia-models") return@forEach
                    zip.putNextEntry(ZipEntry("files/$relative"))
                    canonical.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            zip.finish()
        }
    }

    suspend fun import(
        context: Context,
        uri: Uri,
        database: RoomDatabase,
        preferences: PreferencesRepository,
        history: FlowAiHistoryStore,
    ) = withContext(Dispatchers.IO) {
        val stage = File(context.cacheDir, "evexia-backup-${UUID.randomUUID()}").apply {
            check(mkdirs()) { "Couldn't prepare the backup import." }
        }
        try {
            val imported = extract(context, uri, stage)
            val manifest = JSONObject(imported.manifest)
            require(manifest.optString("format") == FORMAT) { "This isn't an Evexia backup." }
            require(manifest.optInt("version") == FORMAT_VERSION) {
                "This Evexia backup format isn't supported."
            }
            val currentDatabaseVersion = database.openHelper.writableDatabase.version
            val backupDatabaseVersion = manifest.optInt("databaseVersion")
            require(backupDatabaseVersion in MIN_BACKUP_DATABASE_VERSION..currentDatabaseVersion) {
                "This backup was made with a different Evexia database version."
            }

            val previousFilesPath = manifest.optString("filesRoot")
            require(previousFilesPath.startsWith('/')) { "This backup is missing its file-storage root." }
            val databaseJson = JSONObject(imported.database)
            upgradeDatabaseSnapshot(databaseJson, backupDatabaseVersion, currentDatabaseVersion)
            rebaseDatabasePaths(databaseJson, previousFilesPath, context.filesDir.absolutePath)
            preferences.validateBackupJson(imported.preferences)
            history.validateBackupJson(imported.aiHistory)
            restoreDatabase(database, databaseJson)
            database.invalidationTracker.refreshVersionsAsync()
            installFiles(stage, context.filesDir)
            preferences.importBackupJson(imported.preferences, previousFilesPath)
            history.importBackupJson(imported.aiHistory)
        } finally {
            stage.deleteRecursively()
        }
    }

    private data class ExtractedBackup(
        val manifest: String,
        val database: String,
        val preferences: String,
        val aiHistory: String,
    )

    private fun extract(context: Context, uri: Uri, stage: File): ExtractedBackup {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Couldn't open that backup file.")
        var manifest: String? = null
        var database: String? = null
        var preferences: String? = null
        var aiHistory: String? = null
        var totalBytes = 0L
        var entries = 0
        val seen = mutableSetOf<String>()
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                require(entries <= MAX_ENTRIES) { "This backup contains too many files." }
                val name = entry.name
                require(isSafeEntryName(name)) { "This backup contains an unsafe file path." }
                if (!entry.isDirectory) {
                    require(seen.add(name)) { "This backup contains duplicate files." }
                    when (name) {
                        "manifest.json" -> manifest = zip.readTextLimited(32 * 1024, MAX_TOTAL_BYTES, totalBytes)
                            .also { totalBytes += it.toByteArray().size }
                        "database.json" -> database = zip.readTextLimited(
                            MAX_DATABASE_JSON_BYTES,
                            MAX_TOTAL_BYTES,
                            totalBytes,
                        ).also { totalBytes += it.toByteArray().size }
                        "preferences.json" -> preferences = zip.readTextLimited(
                            2 * 1024 * 1024,
                            MAX_TOTAL_BYTES,
                            totalBytes,
                        ).also { totalBytes += it.toByteArray().size }
                        "ai-history.json" -> aiHistory = zip.readTextLimited(
                            64 * 1024 * 1024,
                            MAX_TOTAL_BYTES,
                            totalBytes,
                        ).also { totalBytes += it.toByteArray().size }
                        else -> {
                            require(name.startsWith("files/")) {
                                "This backup contains an unknown data section."
                            }
                            require(!name.startsWith("files/evexia-models/")) {
                                "Evexia model files aren't accepted in portable backups."
                            }
                            val relative = name.removePrefix("files/")
                            if (relative.substringBefore('/') in backupFileDirectories) {
                                val target = File(stage, name).canonicalFile
                                require(target.toPath().startsWith(stage.canonicalFile.toPath())) {
                                    "This backup contains an unsafe file path."
                                }
                                target.parentFile?.let { parent ->
                                    require(parent.isDirectory || parent.mkdirs()) {
                                        "Couldn't unpack a backup file."
                                    }
                                }
                                target.outputStream().buffered().use { output ->
                                    val copied = zip.copyLimitedTo(output, MAX_TOTAL_BYTES - totalBytes)
                                    totalBytes += copied
                                }
                            } else {
                                totalBytes += zip.copyLimitedTo(discardOutputStream, MAX_TOTAL_BYTES - totalBytes)
                            }
                        }
                    }
                }
                zip.closeEntry()
            }
        }
        return ExtractedBackup(
            manifest = requireNotNull(manifest) { "This backup is missing its manifest." },
            database = requireNotNull(database) { "This backup is missing its database." },
            preferences = requireNotNull(preferences) { "This backup is missing its settings." },
            aiHistory = requireNotNull(aiHistory) { "This backup is missing its AI chat history." },
        )
    }

    private fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.startsWith('/') || '\\' in name) return false
        val normalized = name.removeSuffix("/")
        return normalized.split('/').all { it.isNotBlank() && it != "." && it != ".." }
    }

    private fun ZipInputStream.readTextLimited(maxBytes: Long, totalLimit: Long, alreadyRead: Long): String {
        val bytes = ByteArrayOutputStream()
        val copied = copyLimitedTo(bytes, minOf(maxBytes, totalLimit - alreadyRead))
        require(copied <= maxBytes) { "A section of this backup is too large." }
        return bytes.toByteArray().toString(Charsets.UTF_8)
    }

    private fun ZipInputStream.copyLimitedTo(output: java.io.OutputStream, remaining: Long): Long {
        require(remaining >= 0) { "This backup is too large." }
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var copied = 0L
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            copied += count
            require(copied <= remaining) { "This backup is too large." }
            output.write(buffer, 0, count)
        }
        return copied
    }

    private fun ZipOutputStream.putText(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun databaseSnapshot(database: RoomDatabase): String {
        val sqlite = database.openHelper.writableDatabase
        sqlite.beginTransaction()
        try {
            val tables = JSONArray()
            tableOrder.forEach { table ->
                val rows = JSONArray()
                sqlite.query("SELECT * FROM `${table}`").use { cursor ->
                    while (cursor.moveToNext()) {
                        val values = JSONArray()
                        for (column in cursor.columnIndices()) values.put(cursor.toJsonValue(column))
                        rows.put(values)
                    }
                    tables.put(
                        JSONObject()
                            .put("name", table)
                            .put("columns", JSONArray(cursor.columnNames.toList()))
                            .put("rows", rows),
                    )
                }
            }
            val snapshot = JSONObject()
                .put("version", sqlite.version)
                .put("tables", tables)
            sqlite.setTransactionSuccessful()
            return snapshot.toString()
        } finally {
            sqlite.endTransaction()
        }
    }

    private fun Cursor.columnIndices(): IntRange = 0 until columnCount

    private fun Cursor.toJsonValue(column: Int): Any = when (getType(column)) {
        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
        Cursor.FIELD_TYPE_INTEGER -> getLong(column)
        Cursor.FIELD_TYPE_FLOAT -> getDouble(column)
        Cursor.FIELD_TYPE_STRING -> getString(column)
        Cursor.FIELD_TYPE_BLOB -> JSONObject().put(
            "binary",
            Base64.encodeToString(getBlob(column), Base64.NO_WRAP),
        )
        else -> error("The database contains an unsupported field type.")
    }

    private fun rebaseDatabasePaths(json: JSONObject, previousRoot: String, currentRoot: String) {
        val tables = json.getJSONArray("tables")
        for (tableIndex in 0 until tables.length()) {
            val table = tables.getJSONObject(tableIndex)
            if (table.getString("name") != "library") continue
            val columns = table.getJSONArray("columns")
            val locationIndex = (0 until columns.length()).firstOrNull {
                columns.getString(it) == "location"
            } ?: continue
            val rows = table.getJSONArray("rows")
            for (rowIndex in 0 until rows.length()) {
                val row = rows.getJSONArray(rowIndex)
                val value = row.opt(locationIndex)
                if (value is String && value.startsWith('/')) {
                    row.put(locationIndex, rebaseFilesPath(value, previousRoot, currentRoot))
                }
            }
        }
    }

    private fun rebaseFilesPath(value: String, previousRoot: String, currentRoot: String): String {
        val source = File(previousRoot).canonicalFile
        val stored = File(value).canonicalFile
        require(stored.toPath().startsWith(source.toPath())) {
            "The backup contains a library file outside Evexia's private storage."
        }
        val relative = stored.relativeTo(source)
        require(relative.invariantSeparatorsPath.substringBefore('/') in backupFileDirectories) {
            "The backup contains a library file outside Evexia's document storage."
        }
        val destination = File(currentRoot).canonicalFile
        val restored = File(destination, relative.path).canonicalFile
        require(restored.toPath().startsWith(destination.toPath())) {
            "The backup contains an unsafe library file path."
        }
        return restored.absolutePath
    }

    private fun restoreDatabase(database: RoomDatabase, json: JSONObject) {
        val sqlite = database.openHelper.writableDatabase
        require(json.getInt("version") == sqlite.version) { "This backup's database version is unsupported." }
        val tables = json.getJSONArray("tables")
        require(tables.length() == tableOrder.size) { "This backup is missing database tables." }
        val tableData = tableOrder.associateWith { name ->
            (0 until tables.length())
                .map { tables.getJSONObject(it) }
                .singleOrNull { it.optString("name") == name }
                ?: error("This backup is missing the $name table.")
        }
        tableData.forEach { (table, data) ->
            val actualColumns = mutableListOf<String>()
            sqlite.query("PRAGMA table_info(`$table`)").use { cursor ->
                while (cursor.moveToNext()) actualColumns += cursor.getString(1)
            }
            val backupColumns = data.getJSONArray("columns").toStringList()
            require(backupColumns == actualColumns) { "The $table table doesn't match this app version." }
            val rows = data.getJSONArray("rows")
            for (index in 0 until rows.length()) {
                require(rows.getJSONArray(index).length() == actualColumns.size) {
                    "A row in the $table table is incomplete."
                }
            }
        }

        sqlite.beginTransaction()
        try {
            tableOrder.asReversed().forEach { table ->
                sqlite.execSQL("DELETE FROM `$table`")
            }
            tableOrder.forEach { table ->
                val data = tableData.getValue(table)
                val columns = data.getJSONArray("columns").toStringList()
                val insert = "INSERT INTO `$table` (${columns.joinToString(",") { "`$it`" }}) " +
                    "VALUES (${columns.joinToString(",") { "?" }})"
                val rows = data.getJSONArray("rows")
                val statement = sqlite.compileStatement(insert)
                try {
                    for (rowIndex in 0 until rows.length()) {
                        val row = rows.getJSONArray(rowIndex)
                        statement.clearBindings()
                        for (columnIndex in 0 until row.length()) {
                            statement.bindBackupValue(columnIndex + 1, row.toSqlValue(columnIndex))
                        }
                        statement.executeInsert()
                    }
                } finally {
                    statement.close()
                }
            }
            sqlite.setTransactionSuccessful()
        } finally {
            sqlite.endTransaction()
        }
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).map { getString(it) }

    private fun JSONArray.toSqlValue(index: Int): Any? {
        val value = get(index)
        if (value === JSONObject.NULL) return null
        if (value is JSONObject) {
            require(value.length() == 1 && value.has("binary")) { "A backup contains an invalid binary value." }
            return Base64.decode(value.getString("binary"), Base64.DEFAULT)
        }
        return when (value) {
            is Boolean -> if (value) 1 else 0
            is Number, is String -> value
            else -> error("A backup contains an unsupported database value.")
        }
    }

    private fun SupportSQLiteStatement.bindBackupValue(index: Int, value: Any?) {
        when (value) {
            null -> bindNull(index)
            is ByteArray -> bindBlob(index, value)
            is Double -> bindDouble(index, value)
            is Float -> bindDouble(index, value.toDouble())
            is Int -> bindLong(index, value.toLong())
            is Long -> bindLong(index, value)
            is String -> bindString(index, value)
            else -> error("The backup contains an unsupported database value.")
        }
    }

    private fun installFiles(stage: File, filesRoot: File) {
        val stagedFiles = File(stage, "files").canonicalFile
        val destinationRoot = filesRoot.canonicalFile
        backupFileDirectories.forEach { directory ->
            val destinationDirectory = File(destinationRoot, directory).canonicalFile
            require(destinationDirectory.toPath().startsWith(destinationRoot.toPath())) {
                "A backup directory points outside Evexia's private storage."
            }
            if (destinationDirectory.exists()) {
                check(destinationDirectory.deleteRecursively()) { "Couldn't replace Evexia's stored files." }
            }

            val sourceDirectory = File(stagedFiles, directory).canonicalFile
            require(sourceDirectory.toPath().startsWith(stagedFiles.toPath())) {
                "A backup directory points outside the staged import."
            }
            if (sourceDirectory.exists()) {
                sourceDirectory.walkTopDown()
                    .filter { it.isFile }
                    .forEach { source ->
                        val relative = source.relativeTo(sourceDirectory).invariantSeparatorsPath
                        val destination = File(destinationDirectory, relative).canonicalFile
                        require(destination.toPath().startsWith(destinationDirectory.toPath())) {
                            "A backup file points outside Evexia's private storage."
                        }
                        destination.parentFile?.let { parent ->
                            require(parent.isDirectory || parent.mkdirs()) {
                                "Couldn't restore a stored file."
                            }
                        }
                        source.copyTo(destination, overwrite = true)
                    }
                }
        }
    }
}
