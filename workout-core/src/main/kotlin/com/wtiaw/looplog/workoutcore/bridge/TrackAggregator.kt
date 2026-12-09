package com.wtiaw.looplog.workoutcore.bridge

import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One applicable habit occurrence for the day, including occurrences with no check-in. */
data class TrackHabitEntry(
    val habitId: Long,
    val date: LocalDate,
    val name: String,
    val completed: Boolean,
    val presetType: HabitPresetType = HabitPresetType.STANDARD_BOOL,
    val detail: String? = null,
)

data class TrackWorkoutSummary(
    val sessionId: String,
    val title: String,
    val splitShort: String,
    val finishedAtEpochMs: Long,
    val totalVolumeKg: Double,
)

data class TrackDaySummary(
    val date: LocalDate,
    val habits: List<TrackHabitEntry>,
    val workouts: List<TrackWorkoutSummary>,
    val bodyMetrics: List<BodyMetricRecord>,
) {
    val habitCompletionRate: Double? get() = completionRate(habits.count(TrackHabitEntry::completed), habits.size)
    val latestWeightKg: Double? get() = bodyMetrics.maxByOrNull(BodyMetricRecord::recordedAtEpochMs)?.weightKg
    val isEmpty: Boolean get() = habits.isEmpty() && workouts.isEmpty() && bodyMetrics.isEmpty()
}

data class TrackMonthSummary(
    val month: YearMonth,
    val days: List<TrackDaySummary>,
    val habitCompletionRate: Double?,
    /** A null count indicates a module hidden by module settings. */
    val workoutCount: Int?,
    val bodyMetricCount: Int?,
)

object TrackAggregator {
    fun aggregate(
        month: YearMonth,
        habitEntries: Iterable<TrackHabitEntry>,
        workoutSessions: Iterable<WorkoutSession>,
        bodyMetrics: Iterable<BodyMetricRecord>,
        modules: ModuleVisibilityConfig,
        zoneId: ZoneId,
    ): TrackMonthSummary {
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        val habits = habitEntries.asSequence()
            .filter { it.date in monthStart..monthEnd && (modules.trainEnabled || it.presetType != HabitPresetType.WORKOUT_LINK) }
            .groupBy(TrackHabitEntry::date)

        val workouts = if (modules.trainEnabled) workoutSessions.asSequence().mapNotNull { session ->
            val finishedAt = session.finishedAtEpochMs ?: return@mapNotNull null
            val day = finishedAt.localDate(zoneId)
            if (day !in monthStart..monthEnd) return@mapNotNull null
            val splitShort = if (session.splitShort == "自由") "全" else session.splitShort
            day to TrackWorkoutSummary(
                session.id, session.title, splitShort, finishedAt, WorkoutLogic.calculateSessionVolumeKg(session),
            )
        }.groupBy({ it.first }, { it.second }) else emptyMap()

        val metrics = if (modules.bodyEnabled) bodyMetrics.asSequence().mapNotNull { record ->
            val day = record.recordedAtEpochMs.localDate(zoneId)
            (day to record).takeIf { day in monthStart..monthEnd }
        }.groupBy({ it.first }, { it.second }) else emptyMap()

        val days = (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            TrackDaySummary(
                date,
                habits[date].orEmpty(),
                workouts[date].orEmpty().sortedByDescending(TrackWorkoutSummary::finishedAtEpochMs),
                metrics[date].orEmpty().sortedByDescending(BodyMetricRecord::recordedAtEpochMs),
            )
        }
        return TrackMonthSummary(
            month,
            days,
            completionRate(
                days.sumOf { day -> day.habits.count(TrackHabitEntry::completed) },
                days.sumOf { it.habits.size },
            ),
            workoutCount = if (modules.trainEnabled) days.sumOf { it.workouts.size } else null,
            bodyMetricCount = if (modules.bodyEnabled) days.sumOf { it.bodyMetrics.size } else null,
        )
    }

    private fun Long.localDate(zoneId: ZoneId): LocalDate = Instant.ofEpochMilli(this).atZone(zoneId).toLocalDate()
}

private fun completionRate(completed: Int, total: Int): Double? =
    if (total == 0) null else completed.toDouble() / total
