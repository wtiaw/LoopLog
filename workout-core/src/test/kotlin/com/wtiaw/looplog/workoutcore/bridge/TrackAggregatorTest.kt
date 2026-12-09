package com.wtiaw.looplog.workoutcore.bridge

import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.workout.SessionExercise
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import com.wtiaw.looplog.workoutcore.workout.WorkoutSet
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrackAggregatorTest {
    private val month = YearMonth.of(2026, 12)
    private val first = month.atDay(1)
    private val timezone = ZoneOffset.ofHours(8)
    private val start = Instant.parse("2026-11-30T15:50:00Z").toEpochMilli()
    private val finish = Instant.parse("2026-11-30T16:10:00Z").toEpochMilli()
    private val habits = listOf(
        TrackHabitEntry(1, first, "Drink", true, HabitPresetType.HYDRATION, "2000 ml"),
        TrackHabitEntry(2, first, "Read", false),
        TrackHabitEntry(3, first, "Workout", true, HabitPresetType.WORKOUT_LINK),
        TrackHabitEntry(2, first.plusDays(1), "Read", true),
        TrackHabitEntry(1, first.minusDays(1), "Drink", true),
    )
    private val workouts = listOf(
        WorkoutSession("done", "Push", start, "push", "推", finish, exercises = listOf(SessionExercise("bench", "barbell-bench-press", 0, sets = listOf(WorkoutSet("1", 0, 50.0, 8, true))))),
        WorkoutSession("still", "Still training", finish + 1),
    )
    private val body = listOf(
        BodyMetricRecord("old", start, 70.0),
        BodyMetricRecord("first", finish, 71.0),
        BodyMetricRecord("latest", finish + 1, 71.4),
    )

    @Test
    fun `month merges scheduled habits finished workouts and body data on local dates`() {
        val summary = TrackAggregator.aggregate(month, habits, workouts, body, ModuleVisibilityConfig(true, true), timezone)
        assertEquals(31, summary.days.size)
        assertEquals(0.75, summary.habitCompletionRate)
        assertEquals(1, summary.workoutCount)
        assertEquals(2, summary.bodyMetricCount)
        val day = summary.days.first()
        assertEquals(LocalDate.of(2026, 12, 1), day.date)
        assertEquals(2.0 / 3, day.habitCompletionRate)
        assertEquals(listOf("推"), day.workouts.map(TrackWorkoutSummary::splitShort))
        assertEquals(400.0, day.workouts.single().totalVolumeKg)
        assertEquals(71.4, day.latestWeightKg)
        assertFalse(day.isEmpty)
        assertTrue(summary.days.last().isEmpty)
        assertNull(summary.days.last().habitCompletionRate)
    }

    @Test
    fun `module settings hide workouts body and linked habits without losing input`() {
        val hidden = TrackAggregator.aggregate(month, habits, workouts, body, ModuleVisibilityConfig(false, false), timezone)
        assertNull(hidden.workoutCount)
        assertNull(hidden.bodyMetricCount)
        assertEquals(2.0 / 3, hidden.habitCompletionRate)
        assertTrue(hidden.days.first().workouts.isEmpty())
        assertTrue(hidden.days.first().bodyMetrics.isEmpty())
        assertNull(hidden.days.first().latestWeightKg)
        val restored = TrackAggregator.aggregate(month, habits, workouts, body, ModuleVisibilityConfig(true, true), timezone)
        assertEquals(1, restored.workoutCount)
        assertEquals(2, restored.bodyMetricCount)
        assertEquals(listOf(1L, 2L, 3L), restored.days.first().habits.map(TrackHabitEntry::habitId))
    }

    @Test
    fun `calendar maps free training to the full workout label when only training is shown`() {
        val freeWorkout = WorkoutSession("free", "Free workout", start, finishedAtEpochMs = finish)
        assertEquals("自由", freeWorkout.splitShort)
        val summary = TrackAggregator.aggregate(month, habits, listOf(freeWorkout), body, ModuleVisibilityConfig(true, false), timezone)
        assertEquals("全", summary.days.first().workouts.single().splitShort)
        assertEquals(1, summary.workoutCount)
        assertNull(summary.bodyMetricCount)
    }
}
