package com.wtiaw.looplog.workoutcore.workout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    fun `starter templates use Chinese split labels and reference the exercise library`() {
        val templates = BuiltInTemplateSeeds.templates
        assertEquals(listOf("推", "拉", "腿", "力", "上"), templates.map(WorkoutTemplate::splitShort))
        val exercises = BuiltInExerciseSeeds.exercises.associateBy(Exercise::id)
        templates.forEach { template ->
            assertTrue(template.exercises.isNotEmpty())
            assertEquals(template.exercises.indices.toList(), template.exercises.map(TemplateExercise::sortOrder))
            assertTrue(template.exercises.all { it.exerciseId in exercises && it.targetSets > 0 && it.restSec in 60..120 })
        }
        val strength = templates.single { it.id == "sl5x5_a" }
        assertTrue(strength.exercises.all {
            it.progressionScheme == ProgressionScheme.LINEAR && it.progressionStepKg == 2.5 &&
                it.targetSets == 5 && it.targetReps == 5 && it.restSec in 90..120
        })
        val hypertrophy = templates.single { it.id == "upper_hypertrophy" }
        assertTrue(hypertrophy.exercises.all {
            it.progressionScheme == ProgressionScheme.DOUBLE && it.progressionStepKg == 2.5 &&
                it.targetReps == 8 && it.targetRepMax == 12 && it.restSec in 60..90
        })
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
    fun `custom prescriptions calculate volume from uniform or per set targets`() {
        val uniform = prescription()
        val sets = listOf(PrescribedSet(42.5, 8), PrescribedSet(45.0, 6), PrescribedSet(0.0, 8))
        val custom = uniform.copy(customSets = sets + listOf(PrescribedSet(Double.NaN, 4), PrescribedSet(50.0, -1)))
        val template = WorkoutTemplate("template", "Test", "推", listOf(uniform, custom))
        assertEquals(listOf(PrescribedSet(40.0, 8), PrescribedSet(40.0, 8)), WorkoutLogic.effectivePrescribedSets(uniform))
        assertEquals(custom.customSets, WorkoutLogic.effectivePrescribedSets(custom))
        assertEquals(640.0, WorkoutLogic.calculateExercisePrescribedVolumeKg(uniform))
        assertEquals(610.0, WorkoutLogic.calculateExercisePrescribedVolumeKg(custom))
        assertEquals(1250.0, WorkoutLogic.calculateTemplatePrescribedVolumeKg(template))
        assertEquals("40kg×8 · 2组 · 休90s", WorkoutLogic.formatPrescribedSummary(uniform))
        assertEquals("自定义3组 · 休90s", WorkoutLogic.formatPrescribedSummary(uniform.copy(customSets = sets)))
    }

    @Test
    fun `custom follows explicit targets or fills from the latest completed session`() {
        val free = prescription().copy(targetWeightKg = 0.0, targetSets = 3)
        val history = listOf(
            session(12, exercises = listOf(bench(set(0, 55.0, 8, completed = false)))),
            session(11, exercises = listOf(bench(set(1, 42.5, 7), set(0, 40.0, 9)))),
            session(10, exercises = listOf(bench(set(0, 35.0, 8)))),
        )
        val custom = free.copy(customSets = listOf(PrescribedSet(25.0, 10)))
        assertEquals(custom.customSets, WorkoutLogic.computeNextPrescription(custom, history).sets)
        val uniform = prescription()
        assertEquals(WorkoutLogic.effectivePrescribedSets(uniform), WorkoutLogic.computeNextPrescription(uniform, history).sets)
        assertEquals("自由记录重量与次数", WorkoutLogic.computeNextPrescription(free, emptyList()).reasonText)
        val result = WorkoutLogic.computeNextPrescription(free, history)
        assertEquals("沿用上次完成记录", result.reasonText)
        assertEquals(listOf(PrescribedSet(40.0, 9), PrescribedSet(42.5, 7), PrescribedSet(42.5, 7)), result.sets)
    }

    @Test
    fun `every progression starts with the template when there is no usable history`() {
        val otherExercise = SessionExercise("row", "barbell-row", 0, sets = listOf(set(0, 45.0, 8)))
        val history = listOf(session(10, exercises = listOf(otherExercise)))
        for (scheme in ProgressionScheme.entries) {
            val item = prescription(scheme)
            val result = WorkoutLogic.computeNextPrescription(item, history)
            assertEquals(WorkoutLogic.effectivePrescribedSets(item), result.sets, scheme.name)
            assertNull(result.estimated1RmKg)
            assertFalse(result.isDeload)
        }
    }

    @Test
    fun `linear raises load after all completed sets meet the target`() {
        val item = prescription(ProgressionScheme.LINEAR)
        val history = listOf(
            session(20, exercises = listOf(bench(set(0, 39.0, 9), set(1, 40.0, 8)))),
            session(30, finished = false, exercises = listOf(bench(set(0, 100.0, 8)))),
            session(10, exercises = listOf(bench(set(0, 80.0, 7)))),
        )
        val result = WorkoutLogic.computeNextPrescription(item, history)
        assertEquals(List(2) { PrescribedSet(42.5, 8) }, result.sets)
        assertFalse(result.isDeload)
    }

    @Test
    fun `linear holds after one failure and deloads after two consecutive failures`() {
        val item = prescription(ProgressionScheme.LINEAR)
        val latest = session(30, exercises = listOf(bench(set(0, 50.0, 8), set(1, 50.0, 7))))
        val success = session(20, exercises = listOf(bench(set(0, 50.0, 8), set(1, 50.0, 8))))
        val incomplete = session(10, exercises = listOf(bench(set(0, 50.0, 8), set(1, 50.0, 8, completed = false))))
        val hold = WorkoutLogic.computeNextPrescription(item, listOf(incomplete, latest, success))
        assertEquals(List(2) { PrescribedSet(50.0, 8) }, hold.sets)
        assertFalse(hold.isDeload)
        val deload = WorkoutLogic.computeNextPrescription(item, listOf(incomplete, latest))
        assertEquals(List(2) { PrescribedSet(45.0, 8) }, deload.sets)
        assertTrue(deload.isDeload)
    }

    @Test
    fun `double progression raises reps within the range then resets reps when adding weight`() {
        val item = prescription(ProgressionScheme.DOUBLE).copy(targetRepMax = 12, targetSets = 3)
        val stillClimbing = session(20, exercises = listOf(bench(set(1, 40.0, 12), set(0, 37.5, 9))))
        val climb = WorkoutLogic.computeNextPrescription(item, listOf(stillClimbing))
        assertEquals(listOf(PrescribedSet(40.0, 10), PrescribedSet(40.0, 12), PrescribedSet(40.0, 9)), climb.sets)
        val atCeiling = session(30, exercises = listOf(bench(*Array(3) { index -> set(index, 40.0, 12) })))
        val bump = WorkoutLogic.computeNextPrescription(item, listOf(stillClimbing, atCeiling))
        assertEquals(List(3) { PrescribedSet(42.5, 8) }, bump.sets)
    }

    @Test
    fun `percentage progression uses the best Epley estimate in the latest eight exercise sessions`() {
        val item = prescription(ProgressionScheme.PERCENT_1RM).copy(targetPercent1Rm = 0.75)
        val history = (1L..9L).map { time ->
            val weight = when (time) {
                1L -> 200.0
                2L -> 90.0
                else -> 60.0
            }
            session(time, exercises = listOf(bench(set(0, weight, 5), set(1, 500.0, 5, completed = false))))
        }
        val result = WorkoutLogic.computeNextPrescription(item, history)
        assertEquals(105.0, result.estimated1RmKg!!, 0.0001)
        assertEquals(List(2) { PrescribedSet(80.0, 8) }, result.sets)
        assertEquals(90.0, WorkoutLogic.estimateOneRmKg(90.0, 1))
        assertEquals(0.0, WorkoutLogic.estimateOneRmKg(Double.POSITIVE_INFINITY, 5))
        assertEquals(80.0, WorkoutLogic.roundToPlateIncrement(78.75, 0.0))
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

    private fun prescription(scheme: ProgressionScheme = ProgressionScheme.CUSTOM) =
        TemplateExercise("item", "barbell-bench-press", 0, 2, 90, targetWeightKg = 40.0, progressionScheme = scheme)

    private fun set(index: Int, kg: Double, reps: Int, completed: Boolean = true) =
        WorkoutSet("set-$index", index, kg, reps, completed)
}
