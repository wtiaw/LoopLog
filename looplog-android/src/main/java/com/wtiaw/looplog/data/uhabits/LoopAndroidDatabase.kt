package com.wtiaw.looplog.data.uhabits

import android.database.Cursor
import android.database.sqlite.SQLiteCursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteProgram
import org.isoron.platform.io.Database
import org.isoron.platform.io.DatabaseOpener
import org.isoron.platform.io.PreparedStatement
import org.isoron.platform.io.StepResult

class LoopAndroidDatabase(private val database: SQLiteDatabase) : Database {
    private val statements = mutableSetOf<LoopPreparedStatement>()
    private var inMigration = false
    private var closed = false

    override fun prepareStatement(sql: String): PreparedStatement {
        // Migration 22 includes its own transaction. The outer migration transaction covers it.
        val command = sql.trim().trimEnd(';').uppercase()
        val skip = inMigration && (command == "BEGIN TRANSACTION" || command == "COMMIT")
        return LoopPreparedStatement(database, sql, skip) { statements.remove(it) }
            .also { statements.add(it) }
    }

    override fun close() {
        if (closed) return
        closed = true
        statements.toList().forEach { it.finalize() }
        database.close()
    }

    internal fun <T> transaction(block: () -> T): T {
        database.beginTransaction()
        try {
            return block().also { database.setTransactionSuccessful() }
        } finally {
            database.endTransaction()
        }
    }

    internal fun migrateAtomically(block: () -> Unit) {
        inMigration = true
        try {
            transaction(block)
        } finally {
            inMigration = false
        }
    }

    internal fun enableForeignKeys() = database.setForeignKeyConstraintsEnabled(true)
}

class LoopAndroidDatabaseOpener : DatabaseOpener {
    override fun open(path: String): LoopAndroidDatabase =
        open(path, SQLiteDatabase.OPEN_READWRITE)

    internal fun openOrCreate(path: String): LoopAndroidDatabase =
        open(path, SQLiteDatabase.CREATE_IF_NECESSARY)

    private fun open(path: String, flags: Int): LoopAndroidDatabase {
        val database = SQLiteDatabase.openDatabase(path, null, flags)
        return try {
            database.disableWriteAheadLogging()
            LoopAndroidDatabase(database)
        } catch (error: Throwable) {
            database.close()
            throw error
        }
    }
}

private class LoopPreparedStatement(
    private val database: SQLiteDatabase,
    private val sql: String,
    private val skip: Boolean,
    private val onFinalize: (LoopPreparedStatement) -> Unit,
) : PreparedStatement {
    private val isQuery = sql.trimStart().let {
        it.startsWith("SELECT", ignoreCase = true) || it.startsWith("PRAGMA", ignoreCase = true)
    }
    private val isPragmaAssignment = sql.trimStart().startsWith("PRAGMA", ignoreCase = true) && '=' in sql
    private val statement = if (isQuery || skip) null else database.compileStatement(sql)
    private val bindings = mutableMapOf<Int, SQLiteProgram.() -> Unit>()
    private var cursor: Cursor? = null
    private var finished = false

    override fun step(): StepResult {
        if (finished || skip) return StepResult.DONE
        if (isPragmaAssignment) {
            database.execSQL(sql)
        } else if (statement != null) {
            statement.execute()
        } else {
            val rows = cursor ?: database.rawQueryWithFactory(
                { _, driver, table, query ->
                    bindings.values.forEach { bind -> query.bind() }
                    SQLiteCursor(driver, table, query)
                },
                sql,
                null,
                "",
            ).also { cursor = it }
            if (rows.moveToNext()) return StepResult.ROW
        }
        // Core repositories keep a number of prepared SELECTs for their entire lifetime.
        cursor?.close()
        cursor = null
        finished = true
        return StepResult.DONE
    }

    private val row: Cursor get() = checkNotNull(cursor)

    override fun getInt(index: Int) = row.getInt(index)
    override fun getLong(index: Int) = row.getLong(index)
    override fun getReal(index: Int) = row.getDouble(index)
    override fun getText(index: Int) = checkNotNull(row.getString(index))
    override fun getIntOrNull(index: Int) = if (row.isNull(index)) null else getInt(index)
    override fun getLongOrNull(index: Int) = if (row.isNull(index)) null else getLong(index)
    override fun getRealOrNull(index: Int) = if (row.isNull(index)) null else getReal(index)
    override fun getTextOrNull(index: Int) = row.getString(index)

    override fun bindInt(index: Int, value: Int) = bindLong(index, value.toLong())
    override fun bindLong(index: Int, value: Long) = bind(index) { bindLong(index, value) }
    override fun bindReal(index: Int, value: Double) = bind(index) { bindDouble(index, value) }
    override fun bindText(index: Int, value: String) = bind(index) { bindString(index, value) }
    override fun bindNull(index: Int) = bind(index) { bindNull(index) }

    private fun bind(index: Int, binding: SQLiteProgram.() -> Unit) {
        if (statement == null) bindings[index] = binding else statement.binding()
    }

    override fun reset() {
        cursor?.close()
        cursor = null
        finished = false
        bindings.clear()
        statement?.clearBindings()
    }

    override fun finalize() {
        cursor?.close()
        statement?.close()
        onFinalize(this)
    }
}
