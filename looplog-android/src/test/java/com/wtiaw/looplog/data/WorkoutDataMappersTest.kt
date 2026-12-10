package com.wtiaw.looplog.data

import com.wtiaw.looplog.data.ext.SessionExerciseEntity
import com.wtiaw.looplog.data.ext.SessionExerciseWithSets
import com.wtiaw.looplog.data.ext.SessionWithExercises
import com.wtiaw.looplog.data.ext.TemplateExerciseEntity
import com.wtiaw.looplog.data.ext.TemplateWithExercises
import com.wtiaw.looplog.data.ext.WorkoutSessionEntity
import com.wtiaw.looplog.data.ext.WorkoutSetEntity
import com.wtiaw.looplog.data.ext.WorkoutTemplateEntity
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.PrescribedSet
import com.wtiaw.looplog.workoutcore.workout.ProgressionScheme
import com.wtiaw.looplog.workoutcore.workout.TemplateExercise
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutDataMappersTest {
    @Test fun templatePrescriptionRoundTripsAndRetainsExerciseOrder() {
        val custom = TemplateExercise(
            "custom", "bench", 0, 3, 90, targetWeightKg = 10.0, targetReps = 8,
            customSets = listOf(PrescribedSet(10.0, 10), PrescribedSet(15.5, 8), PrescribedSet(0.0, 5)),
        )
        val percentage = TemplateExercise(
            "percentage", "row", 1, 2, 120, targetWeightKg = 40.0, targetReps = 6, targetRepMax = 10,
            progressionScheme = ProgressionScheme.PERCENT_1RM, progressionStepKg = 1.25, targetPercent1Rm = 0.75,
        )
        val customRow = custom.toEntity("template")
        val percentageRow = percentage.toEntity("template")
        assertEquals("10.0:10;15.5:8;0.0:5", customRow.customSetsCsv)
        assertEquals("", percentageRow.customSetsCsv)
        val row = TemplateWithExercises(
            WorkoutTemplateEntity("template", "Upper", "上", 123L),
            listOf(percentageRow, customRow),
        )
        assertEquals(listOf(custom, percentage), row.toDomain().exercises)
        assertEquals(row.template, row.toDomain().toEntity())
    }

    @Test fun legacyDefaultsAndMalformedCustomSetDataStillMap() {
        val legacy = TemplateExerciseEntity("legacy", "template", "bench", 0, 3, 60)
        assertEquals(TemplateExercise("legacy", "bench", 0, 3, 60), legacy.toDomain())
        val stored = legacy.copy(customSetsCsv = "bad;10:10;NaN:4;4:0;5:3:2;15.25:6;")
        assertEquals(listOf(PrescribedSet(10.0, 10), PrescribedSet(15.25, 6)), stored.toDomain().customSets)
    }

    @Test fun sessionMapsOrderedExercisesAndPreservesSetFields() {
        val session = WorkoutSessionEntity("s", "Pull", "拉", 100, "pull", 200, 100.0, WorkoutSessionStatus.COMPLETED)
        val row = SessionWithExercises(
            session,
            listOf(
                SessionExerciseWithSets(SessionExerciseEntity("second", "s", "cardio", 1), emptyList()),
                SessionExerciseWithSets(
                    SessionExerciseEntity("first", "s", "pullup", 0, MuscleGroup.BACK),
                    listOf(
                        WorkoutSetEntity("b", "first", 1, 25.0, 4, durationSec = 20, distanceMeters = 10.0),
                        WorkoutSetEntity("a", "first", 0, 20.0, 5, completed = true),
                    ),
                ),
            ),
        )

        val domain = row.toDomain()
        assertEquals(listOf("first", "second"), domain.exercises.map { it.id })
        assertEquals(listOf("a", "b"), domain.exercises.first().sets.map { it.id })
        assertEquals(MuscleGroup.BACK, domain.exercises.first().muscleGroup)
        assertEquals(20, domain.exercises.first().sets.last().durationSec)
        assertEquals(10.0, domain.exercises.first().sets.last().distanceMeters)
        assertEquals(1, domain.completedSetCount())
        assertEquals(100.0, WorkoutLogic.calculateSessionVolumeKg(domain), 0.0)
        assertEquals(session, domain.toEntity(100.0))
        assertEquals(row.exercises.last().sets.last(), domain.exercises.first().sets.first().toEntity("first"))
    }
}
