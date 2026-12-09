package com.wtiaw.looplog.data

import com.wtiaw.looplog.data.ext.SessionExerciseEntity
import com.wtiaw.looplog.data.ext.SessionExerciseWithSets
import com.wtiaw.looplog.data.ext.SessionWithExercises
import com.wtiaw.looplog.data.ext.WorkoutSessionEntity
import com.wtiaw.looplog.data.ext.WorkoutSetEntity
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutDataMappersTest {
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
