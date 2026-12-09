package com.wtiaw.looplog.data.uhabits

import android.content.Context
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.isoron.platform.io.DatabaseOpener
import org.isoron.platform.io.JavaUserFile
import org.isoron.platform.io.getVersion
import org.isoron.platform.io.migrateTo
import org.isoron.platform.io.setVersion
import org.isoron.platform.time.setToday
import org.isoron.uhabits.core.DATABASE_FILENAME
import org.isoron.uhabits.core.DATABASE_VERSION
import org.isoron.uhabits.core.commands.CommandRunner
import org.isoron.uhabits.core.io.LoopDBImporter
import org.isoron.uhabits.core.io.StandardLogging
import org.isoron.uhabits.core.models.Entry
import org.isoron.uhabits.core.models.Frequency
import org.isoron.uhabits.core.models.Habit
import org.isoron.uhabits.core.models.HabitType
import org.isoron.uhabits.core.models.NumericalHabitType
import org.isoron.uhabits.core.models.PaletteColor
import org.isoron.uhabits.core.models.Reminder
import org.isoron.uhabits.core.models.WeekdayList
import org.isoron.uhabits.core.models.sqlite.SQLModelFactory
import org.isoron.uhabits.core.models.sqlite.SQLiteHabitList
import org.isoron.uhabits.core.tasks.CoroutineTaskRunner

class UHabitsStore(context: Context) {
    private val appContext = context.applicationContext
    private val databaseFile = File(appContext.filesDir, DATABASE_FILENAME)
    private val opener = LoopAndroidDatabaseOpener()
    private val files = LoopAndroidFileOpener(appContext.assets, appContext.filesDir)
    private val lock = Mutex()
    private val state by lazy {
        val db = opener.openOrCreate(databaseFile.path)
        try {
            migrate(db, allowEmpty = true)
            StoreState(db)
        } catch (error: Throwable) {
            db.close()
            throw error
        }
    }

    suspend fun getActiveHabits(): List<Habit> = readActiveHabits { it }

    internal suspend fun <T> readActiveHabits(
        today: LocalDate = LocalDate.now(),
        read: (List<Habit>) -> T,
    ): T = access(today) {
        val active = habits.filterNot(Habit::isArchived).sortedBy(Habit::position)
        if (recomputedFor != today) {
            active.forEach(Habit::recompute)
            recomputedFor = today
        }
        read(active)
    }

    suspend fun createBooleanHabit(
        name: String,
        freqNum: Int = 1,
        freqDen: Int = 1,
        colorIndex: Int = 8,
        question: String = "",
        reminderHour: Int? = null,
        reminderMin: Int? = null,
        reminderDays: Int = 127,
        uuid: String? = null,
    ): Long {
        require((reminderHour == null) == (reminderMin == null))
        val reminder = if (reminderHour == null) null else {
            require(reminderHour in 0..23 && reminderMin in 0..59 && reminderDays in 0..127)
            Reminder(reminderHour, checkNotNull(reminderMin), WeekdayList(reminderDays))
        }
        return createHabit(name, freqNum, freqDen, colorIndex) {
            this.question = question
            this.reminder = reminder
            if (uuid != null) this.uuid = uuid
        }
    }

    suspend fun createNumericalHabit(
        name: String,
        unit: String,
        targetValue: Double,
        targetType: NumericalHabitType = NumericalHabitType.AT_LEAST,
        colorIndex: Int = 8,
        freqNum: Int = 1,
        freqDen: Int = 1,
        uuid: String? = null,
    ): Long {
        toStoredValue(targetValue)
        return createHabit(name, freqNum, freqDen, colorIndex) {
            type = HabitType.NUMERICAL
            this.unit = unit
            this.targetValue = targetValue
            this.targetType = targetType
            if (uuid != null) this.uuid = uuid
        }
    }

    private suspend fun createHabit(
        name: String,
        freqNum: Int,
        freqDen: Int,
        colorIndex: Int,
        configure: Habit.() -> Unit,
    ): Long {
        require(name.isNotBlank() && colorIndex in 0..19 && freqNum in 1..freqDen)
        return access {
            write {
                val habit = factory.buildHabit().apply {
                    this.name = name.trim()
                    color = PaletteColor(colorIndex)
                    frequency = Frequency(freqNum, freqDen)
                    configure()
                }
                habits.add(habit)
                habit.recompute()
                checkNotNull(habit.id)
            }
        }
    }

    suspend fun toggleBooleanEntry(habitId: Long, date: LocalDate): Int = access {
        write {
            val habit = requireHabit(habitId)
            require(!habit.isNumerical)
            val entry = habit.originalEntries.get(toLoopLocalDate(date))
            val value = if (entry.value == Entry.YES_MANUAL) Entry.NO else Entry.YES_MANUAL
            habit.originalEntries.add(entry.copy(value = value))
            habit.recompute()
            value
        }
    }

    internal suspend fun markBooleanEntriesComplete(habitIds: Set<Long>, date: LocalDate) = access {
        write {
            val entryDate = toLoopLocalDate(date)
            for (id in habitIds) {
                val habit = habits.getById(id)?.takeUnless { it.isArchived || it.isNumerical } ?: continue
                val entry = habit.originalEntries.get(entryDate)
                if (entry.value != Entry.YES_MANUAL) {
                    habit.originalEntries.add(entry.copy(value = Entry.YES_MANUAL))
                    habit.recompute()
                }
            }
        }
    }

    suspend fun setNumericalValue(habitId: Long, date: LocalDate, value: Double) = access {
        setNumericalEntry(habitId, date) { toStoredValue(value) }
    }

    internal suspend fun bumpNumericalValue(habitId: Long, date: LocalDate, delta: Double) = access {
        require(delta.isFinite())
        setNumericalEntry(habitId, date) { entry ->
            val current = if (entry.value == Entry.SKIP) 0.0 else entry.value.coerceAtLeast(0) / 1000.0
            toStoredValue((current + delta).coerceAtLeast(0.0))
        }
    }

    internal suspend fun updateNumericalTarget(habitId: Long, value: Double) = access {
        toStoredValue(value)
        val habit = requireHabit(habitId)
        require(habit.isNumerical)
        if (habit.targetValue != value) updateHabit(habitId) { targetValue = value }
    }

    internal suspend fun updateWeeklyFrequency(habitId: Long, weeklyTarget: Int) = access {
        require(weeklyTarget in 1..7)
        val habit = requireHabit(habitId)
        require(!habit.isNumerical)
        val updated = Frequency(weeklyTarget, 7)
        if (habit.frequency != updated) updateHabit(habitId) { frequency = updated }
    }

    internal suspend fun updateBasicHabit(
        habitId: Long,
        name: String,
        freqNum: Int? = null,
        freqDen: Int? = null,
        question: String? = null,
        unit: String? = null,
        targetValue: Double? = null,
        targetType: NumericalHabitType? = null,
    ) = access {
        require(name.isNotBlank())
        updateHabit(habitId) {
            this.name = name.trim()
            if (freqNum != null && freqDen != null && freqNum in 1..freqDen) {
                this.frequency = Frequency(freqNum, freqDen)
            }
            if (question != null) {
                this.question = question.trim()
            }
            if (this.isNumerical) {
                if (unit != null && unit.isNotBlank()) this.unit = unit.trim()
                if (targetValue != null && targetValue > 0.0) {
                    toStoredValue(targetValue)
                    this.targetValue = targetValue
                }
                if (targetType != null) this.targetType = targetType
            }
        }
    }

    internal suspend fun setArchived(habitId: Long, archived: Boolean) = access {
        if (requireHabit(habitId).isArchived != archived) updateHabit(habitId) { isArchived = archived }
    }

    internal suspend fun getHabitIdByUuid(uuid: String): Long? = access { habits.getByUUID(uuid)?.id }

    internal suspend fun isArchived(habitId: Long): Boolean = access {
        habits.getById(habitId)?.isArchived == true
    }

    internal suspend fun isEmpty(): Boolean = access { habits.size() == 0 }

    suspend fun deleteHabit(habitId: Long) = access {
        write { habits.getById(habitId)?.let(habits::remove) }
        reload()
    }

    suspend fun importLoopDb(sourceFile: File) = access {
        val copy = File.createTempFile("loop-import-", ".db", appContext.cacheDir)
        try {
            sourceFile.copyTo(copy, overwrite = true)
            // An importer error can occur before the upstream importer closes its source handle.
            val sourceOpener = ImportDatabaseOpener(opener)
            try {
                val importer = LoopDBImporter(
                    habits,
                    factory,
                    sourceOpener,
                    CommandRunner(CoroutineTaskRunner(Dispatchers.IO, Dispatchers.IO)),
                    StandardLogging(),
                    files,
                )
                val file = JavaUserFile(copy.toPath())
                require(runBlocking { importer.canHandle(file) }) { "Unsupported Loop database" }
                val db = opener.open(copy.path)
                try {
                    migrate(db, allowEmpty = false)
                } finally {
                    db.close()
                }
                write { runBlocking { importer.importHabitsFromFile(file) } }
                reload()
            } finally {
                sourceOpener.close()
            }
        } finally {
            copy.delete()
        }
    }

    suspend fun exportLoopDb(destFile: File) = access {
        if (destFile.canonicalFile == databaseFile.canonicalFile) return@access
        val destination = destFile.absoluteFile
        val parent = checkNotNull(destination.parentFile)
        check(parent.isDirectory || parent.mkdirs()) { "Cannot create export directory: $parent" }
        val copy = File.createTempFile("loop-export-", ".db", parent)
        try {
            databaseFile.copyTo(copy, overwrite = true)
            try {
                Files.move(copy.toPath(), destination.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(copy.toPath(), destination.toPath(), REPLACE_EXISTING)
            }
        } finally {
            copy.delete()
        }
        Unit
    }

    private fun migrate(db: LoopAndroidDatabase, allowEmpty: Boolean) {
        val current = db.getVersion()
        require(current in 8..DATABASE_VERSION || current == 0 && allowEmpty) {
            "Unsupported Loop database version: $current"
        }
        if (current != DATABASE_VERSION) {
            db.migrateAtomically {
                if (current == 0) db.setVersion(8)
                runBlocking {
                    db.migrateTo(DATABASE_VERSION) { version ->
                        val asset = String.format(Locale.ROOT, "migrations/%02d.sql", version)
                        files.openResourceFile(asset).lines().joinToString("\n")
                    }
                }
            }
        }
        db.enableForeignKeys()
    }

    private suspend fun <T> access(
        today: LocalDate = LocalDate.now(),
        block: StoreState.() -> T,
    ): T = withContext(Dispatchers.IO) {
        lock.withLock {
            setToday(toLoopLocalDate(today))
            state.block()
        }
    }

    private class StoreState(private val database: LoopAndroidDatabase) {
        val factory = SQLModelFactory(database)
        val habits: SQLiteHabitList = factory.buildHabitList()
        var recomputedFor: LocalDate? = null

        fun requireHabit(id: Long): Habit = requireNotNull(habits.getById(id)) { "Unknown habit $id" }

        fun updateHabit(id: Long, configure: Habit.() -> Unit) = write {
            val habit = requireHabit(id).apply(configure)
            habits.update(listOf(habit))
            habit.recompute()
        }

        fun setNumericalEntry(id: Long, date: LocalDate, calculate: (Entry) -> Int) = write {
            val habit = requireHabit(id)
            require(habit.isNumerical)
            val entry = habit.originalEntries.get(toLoopLocalDate(date))
            val value = calculate(entry)
            if (value != entry.value) {
                habit.originalEntries.add(entry.copy(value = value))
                habit.recompute()
            }
        }

        fun reload() {
            habits.reload()
            recomputedFor = null
        }

        fun <T> write(block: () -> T): T = try {
            database.transaction(block).also { recomputedFor = null }
        } catch (error: Throwable) {
            reload()
            throw error
        }
    }
}

// The upstream importer owns and normally closes the handles it opens.
private class ImportDatabaseOpener(private val delegate: LoopAndroidDatabaseOpener) : DatabaseOpener {
    private val opened = mutableListOf<LoopAndroidDatabase>()

    override fun open(path: String): LoopAndroidDatabase =
        delegate.open(path).also(opened::add)

    fun close() = opened.forEach { it.close() }
}

internal fun toStoredValue(value: Double): Int {
    require(value.isFinite() && value >= 0)
    val scaled = Math.round(value * 1000.0)
    require(scaled <= Int.MAX_VALUE) { "Value exceeds Loop's numerical entry range" }
    return scaled.toInt()
}
