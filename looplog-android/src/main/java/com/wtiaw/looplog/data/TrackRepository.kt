package com.wtiaw.looplog.data

import android.content.Context
import androidx.room.withTransaction
import com.wtiaw.looplog.data.ext.BodyMetricEntity
import com.wtiaw.looplog.data.ext.HabitEntryLogEntity
import com.wtiaw.looplog.data.ext.HabitMetaExtEntity
import com.wtiaw.looplog.data.ext.LoopLogExtDatabase
import com.wtiaw.looplog.data.ext.SessionWithExercises
import com.wtiaw.looplog.data.uhabits.toLoopLocalDate
import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.MedScheduleSlot
import com.wtiaw.looplog.workoutcore.bridge.MedicationMapper
import com.wtiaw.looplog.workoutcore.bridge.ModuleVisibilityConfig
import com.wtiaw.looplog.workoutcore.bridge.TrackAggregator
import com.wtiaw.looplog.workoutcore.bridge.TrackHabitEntry
import com.wtiaw.looplog.workoutcore.bridge.TrackMonthSummary
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.isoron.uhabits.core.models.Entry
import org.isoron.uhabits.core.models.Habit

class TrackRepository internal constructor(
    private val db: LoopLogExtDatabase,
    private val habits: HabitSystemRepository,
    private val clock: Clock,
) {
    fun observeTrackMonth(month: YearMonth, modules: ModuleVisibilityConfig): Flow<TrackMonthSummary> {
        val start = month.atDay(1)
        val end = month.atEndOfMonth()
        val zone = clock.zone
        val startMs = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val habitEntries = combine(
            habits.habitChanges,
            db.invalidationTracker.createFlow("HABIT_META_EXT", "HABIT_ENTRY_LOG", "MED_SCHEDULE_SLOT"),
            todayFlow(),
        ) { _, _, today ->
            readMonthHabits(start, minOf(end, today), today)
        }
        val dao = db.trainingAndBody()
        val workouts: Flow<List<WorkoutSession>> = if (modules.trainEnabled) {
            dao.observeCompletedSessionsBetween(startMs, endMs).map { rows -> rows.map(SessionWithExercises::toDomain) }
        } else {
            flowOf(emptyList())
        }
        val metrics: Flow<List<BodyMetricRecord>> = if (modules.bodyEnabled) {
            dao.observeMetricsBetween(startMs, endMs)
                .map { rows -> rows.map(BodyMetricEntity::toDomain) }
        } else {
            flowOf(emptyList())
        }
        return combine(habitEntries, workouts, metrics) { entries, sessions, records ->
            TrackAggregator.aggregate(month, entries, sessions, records, modules, zone)
        }.distinctUntilChanged()
    }

    private suspend fun readMonthHabits(start: LocalDate, end: LocalDate, today: LocalDate): List<TrackHabitEntry> =
        habits.withHabitReadLock {
            if (end < start) return@withHabitReadLock emptyList()
            val extensions = db.withTransaction {
                TrackExtensions(
                    db.habitMeta().all().associateBy(HabitMetaExtEntity::habitId),
                    db.entryLogs().betweenDates(start.toString(), end.toString())
                        .groupBy { it.habitId to it.dateIso },
                    db.medication().allSlotsWithItems().map { it.toDomain() }.groupBy(MedScheduleSlot::habitId),
                )
            }
            val days = generateSequence(start) { date -> date.plusDays(1).takeIf { it <= end } }.toList()
            habits.loop.readActiveHabits(today) { active ->
                active.flatMap { habit ->
                    val id = checkNotNull(habit.id)
                    val metadata = extensions.meta[id]
                    val preset = metadata?.presetType ?: if (habit.isNumerical) {
                        HabitPresetType.STANDARD_NUM
                    } else {
                        HabitPresetType.STANDARD_BOOL
                    }
                    val firstEntry = habit.originalEntries.getKnown().lastOrNull()?.date
                    val courseEnd = metadata?.courseEndDateIso?.let(LocalDate::parse)
                    days.mapNotNull { day ->
                        if (courseEnd != null && day > courseEnd) return@mapNotNull null
                        val loopDay = toLoopLocalDate(day)
                        val logs = extensions.logs[id to day.toString()].orEmpty()
                        if ((firstEntry == null || firstEntry.isNewerThan(loopDay)) && day < today && logs.isEmpty()) {
                            return@mapNotNull null
                        }
                        val entry = habit.computedEntries.get(loopDay)
                        if (entry.value == Entry.SKIP || (!habit.isNumerical && entry.value == Entry.YES_AUTO)) {
                            return@mapNotNull null
                        }
                        val (completed, detail) = habit.trackStatus(preset, entry, logs, extensions.slots[id].orEmpty())
                        TrackHabitEntry(id, day, habit.name, completed, preset, detail)
                    }
                }
            }
        }

    private fun Habit.trackStatus(
        preset: HabitPresetType,
        entry: Entry,
        logs: List<HabitEntryLogEntity>,
        slots: List<MedScheduleSlot>,
    ): Pair<Boolean, String?> = when (preset) {
        HabitPresetType.HYDRATION -> {
            val ml = if (logs.isEmpty()) entry.value.coerceAtLeast(0) / 1000.0 else logs.sumOf(HabitEntryLogEntity::amount)
            (ml >= targetValue) to "${ml.displayNumber()} ml"
        }
        HabitPresetType.MEDICATION -> {
            val checked = logs.mapNotNull(HabitEntryLogEntity::slotId).distinct().size
            val enabled = slots.count(MedScheduleSlot::enabled)
            if (logs.isEmpty() || enabled == 0) {
                entry.completed to "${(entry.value.coerceAtLeast(0) / 1000.0).displayNumber()}%"
            } else {
                val rate = MedicationMapper.dailyCompletionRate(slots, logs.mapNotNull(HabitEntryLogEntity::slotId))
                (entry.completed || rate >= 1.0) to "$checked / ${maxOf(enabled, checked)}"
            }
        }
        HabitPresetType.STANDARD_NUM -> {
            val value = entry.value.coerceAtLeast(0) / 1000.0
            entry.completed to "${value.displayNumber()} $unit".trimEnd()
        }
        HabitPresetType.STANDARD_BOOL, HabitPresetType.WORKOUT_LINK -> (entry.value == Entry.YES_MANUAL) to null
    }

    private fun todayFlow(): Flow<LocalDate> = flow {
        while (true) {
            val now = clock.instant()
            val date = now.atZone(clock.zone).toLocalDate()
            emit(date)
            val tomorrow = date.plusDays(1).atStartOfDay(clock.zone).toInstant()
            delay((tomorrow.toEpochMilli() - now.toEpochMilli()).coerceAtLeast(1))
        }
    }

    private fun Double.displayNumber(): String = BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()

    private data class TrackExtensions(
        val meta: Map<Long, HabitMetaExtEntity>,
        val logs: Map<Pair<Long, String>, List<HabitEntryLogEntity>>,
        val slots: Map<Long, List<MedScheduleSlot>>,
    )

    companion object {
        @Volatile
        private var instance: TrackRepository? = null

        fun getInstance(context: Context): TrackRepository = instance ?: synchronized(this) {
            instance ?: TrackRepository(
                LoopLogExtDatabase.getInstance(context),
                HabitSystemRepository.getInstance(context),
                Clock.systemDefaultZone(),
            ).also { instance = it }
        }
    }
}
