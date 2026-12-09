package com.wtiaw.looplog.workoutcore.workout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkoutLogicTest {
    @Test
    fun `exercise seeds cover every group with stable IDs and sensible rest`() {
        val exercises = BuiltInExerciseSeeds.exercises
        assertTrue(exercises.size >= 40)
        assertEquals(exercises.size, exercises.map(Exercise::id).toSet().size)
        assertEquals(MuscleGroup.entries.toSet(), exercises.map(Exercise::muscleGroup).toSet())
        assertTrue(exercises.all { it.defaultRestSec in 60..120 && !it.isCustom })
    }

    @Test
    fun `default rotation uses Chinese split labels and references the exercise library`() {
        val templates = BuiltInTemplateSeeds.templates
        assertEquals(listOf("推", "拉", "腿"), templates.map(WorkoutTemplate::splitShort))
        val exercises = BuiltInExerciseSeeds.exercises.associateBy(Exercise::id)
        templates.forEach { template ->
            assertTrue(template.exercises.isNotEmpty())
            assertEquals(template.exercises.indices.toList(), template.exercises.map(TemplateExercise::sortOrder))
            assertTrue(template.exercises.all { it.targetSets > 0 && it.restSec == exercises.getValue(it.exerciseId).defaultRestSec })
        }
    }

    @Test
    fun `prefill uses latest finished session with completed sets in order`() {
        val sessions = listOf(
            session(20, exercises = listOf(bench(set(2, 65.0, 6), set(0, 60.0, 8), set(1, 70.0, 5, false)))),
            session(40, exercises = listOf(bench(set(0, 99.0, 8))), finished = false),
            session(10, exercises = listOf(bench(set(0, 50.0, 10)))),
            session(30, exercises = listOf(bench(set(0, 80.0, 8, false)))),
        )
        assertEquals(listOf(PreviousSet(0, 60.0, 8), PreviousSet(2, 65.0, 6)), WorkoutLogic.prefillFromLastSession("barbell-bench-press", sessions))
        assertTrue(WorkoutLogic.prefillFromLastSession("unknown", sessions).isEmpty())
    }

    @Test
    fun `volume counts only completed weighted repetitions`() {
        val workout = session(10, exercises = listOf(
            bench(set(0, 50.0, 10), set(1, 70.0, 8, false), set(2, 0.0, 12), set(3, Double.NaN, 5)),
            SessionExercise("curl", "dumbbell-curl", 1, sets = listOf(set(0, 10.0, 12))),
        ))
        assertEquals(620.0, WorkoutLogic.calculateSessionVolumeKg(workout))
    }

    @Test
    fun `rotation skips free and unfinished workouts and wraps`() {
        val rotation = listOf("push", "pull", "legs")
        assertNull(WorkoutLogic.recommendNextTemplate(emptyList(), emptyList()))
        assertEquals("push", WorkoutLogic.recommendNextTemplate(rotation, emptyList()))
        assertEquals("pull", WorkoutLogic.recommendNextTemplate(rotation, listOf(session(10, "push"), session(30), session(40, "legs", finished = false))))
        assertEquals("push", WorkoutLogic.recommendNextTemplate(rotation, listOf(session(10, "legs"))))
    }

    @Test
    fun `recovery uses completed sets and changes at 24 and 48 hours`() {
        val hour = 3_600_000L
        val sessions = listOf(
            session(hour, exercises = listOf(bench(set(0, 50.0, 8)))),
            session(25 * hour, exercises = listOf(SessionExercise("custom", "custom-row", 0, MuscleGroup.BACK, listOf(set(0, 30.0, 10))))),
            session(49 * hour, exercises = listOf(bench(set(0, 60.0, 8, false)))),
            session(50 * hour, exercises = listOf(bench(set(0, 70.0, 8)))),
        )
        assertEquals(MuscleRecoveryStatus.RECENT, WorkoutLogic.estimateMuscleRecovery(sessions, 24 * hour)[MuscleGroup.CHEST])
        assertEquals(MuscleRecoveryStatus.RECOVERING, WorkoutLogic.estimateMuscleRecovery(sessions, 25 * hour)[MuscleGroup.CHEST])
        val statuses = WorkoutLogic.estimateMuscleRecovery(sessions, 49 * hour)
        assertEquals(MuscleRecoveryStatus.READY, statuses[MuscleGroup.CHEST])
        assertEquals(MuscleRecoveryStatus.RECOVERING, statuses[MuscleGroup.BACK])
        assertEquals(MuscleRecoveryStatus.READY, statuses[MuscleGroup.LEGS])
    }

    @Test
    fun `rest duration explicitly names rest`() {
        assertEquals("休 90s", WorkoutLogic.formatRestDuration(90))
    }

    private fun session(time: Long, templateId: String? = null, finished: Boolean = true, exercises: List<SessionExercise> = emptyList()) =
        WorkoutSession("session-$time", "Workout", startedAtEpochMs = time - 1, templateId = templateId, finishedAtEpochMs = time.takeIf { finished }, exercises = exercises)

    private fun bench(vararg sets: WorkoutSet) =
        SessionExercise("bench", "barbell-bench-press", 0, sets = sets.toList())

    private fun set(index: Int, kg: Double, reps: Int, completed: Boolean = true) =
        WorkoutSet("set-$index", index, kg, reps, completed)
}
