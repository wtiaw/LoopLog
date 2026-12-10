package com.wtiaw.looplog.data

import com.wtiaw.looplog.data.ext.ExerciseEntity
import com.wtiaw.looplog.data.ext.SessionExerciseWithSets
import com.wtiaw.looplog.data.ext.SessionWithExercises
import com.wtiaw.looplog.data.ext.TemplateExerciseEntity
import com.wtiaw.looplog.data.ext.TemplateWithExercises
import com.wtiaw.looplog.data.ext.WorkoutSessionEntity
import com.wtiaw.looplog.data.ext.WorkoutSetEntity
import com.wtiaw.looplog.data.ext.WorkoutTemplateEntity
import com.wtiaw.looplog.workoutcore.workout.Exercise
import com.wtiaw.looplog.workoutcore.workout.PrescribedSet
import com.wtiaw.looplog.workoutcore.workout.SessionExercise
import com.wtiaw.looplog.workoutcore.workout.TemplateExercise
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import com.wtiaw.looplog.workoutcore.workout.WorkoutSet
import com.wtiaw.looplog.workoutcore.workout.WorkoutTemplate

internal fun ExerciseEntity.toDomain() = Exercise(id, name, muscleGroup, recordType, defaultRestSec, isCustom)

internal fun Exercise.toEntity() = ExerciseEntity(id, name, muscleGroup, recordType, defaultRestSec, isCustom)

internal fun TemplateWithExercises.toDomain() = WorkoutTemplate(
    template.id, template.name, template.splitShort,
    exercises.sortedBy(TemplateExerciseEntity::sortOrder).map(TemplateExerciseEntity::toDomain),
    template.lastUsedAtMs,
)

internal fun WorkoutTemplate.toEntity() = WorkoutTemplateEntity(id, name, splitShort, lastUsedAtEpochMs)

internal fun TemplateExerciseEntity.toDomain() = TemplateExercise(
    id = id,
    exerciseId = exerciseId,
    sortOrder = sortOrder,
    targetSets = targetSets,
    restSec = restSec,
    targetWeightKg = targetWeightKg,
    targetReps = targetReps,
    targetRepMax = targetRepMax,
    progressionScheme = progressionScheme,
    progressionStepKg = progressionStepKg,
    targetPercent1Rm = targetPercent1Rm,
    customSets = parseCustomSets(customSetsCsv),
)

internal fun TemplateExercise.toEntity(templateId: String) = TemplateExerciseEntity(
    id = id,
    templateId = templateId,
    exerciseId = exerciseId,
    sortOrder = sortOrder,
    targetSets = targetSets,
    restSec = restSec,
    targetWeightKg = targetWeightKg,
    targetReps = targetReps,
    targetRepMax = targetRepMax,
    progressionScheme = progressionScheme,
    progressionStepKg = progressionStepKg,
    targetPercent1Rm = targetPercent1Rm,
    customSetsCsv = customSets.joinToString(";") { "${it.weightKg}:${it.reps}" },
)

private fun parseCustomSets(csv: String): List<PrescribedSet> =
    csv.split(';').mapNotNull { token ->
        val weight = token.substringBefore(':').toDoubleOrNull() ?: return@mapNotNull null
        val reps = token.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
        PrescribedSet(weight, reps).takeIf { weight.isFinite() && weight >= 0.0 && reps > 0 }
    }

internal fun SessionWithExercises.toDomain() = WorkoutSession(
    id = session.id,
    title = session.title,
    templateId = session.templateId,
    splitShort = session.splitShort,
    startedAtEpochMs = session.startedAtMs,
    finishedAtEpochMs = session.finishedAtMs,
    exercises = exercises.sortedBy { it.exercise.sortOrder }.map(SessionExerciseWithSets::toDomain),
)

internal fun WorkoutSession.toEntity(totalVolumeKg: Double) = WorkoutSessionEntity(
    id, title, splitShort, startedAtEpochMs, templateId, finishedAtEpochMs, totalVolumeKg, status,
)

internal fun SessionExerciseWithSets.toDomain() = SessionExercise(
    exercise.id, exercise.exerciseId, exercise.sortOrder, exercise.muscleGroup,
    sets.sortedBy(WorkoutSetEntity::setIndex).map {
        WorkoutSet(it.id, it.setIndex, it.weightKg, it.reps, it.completed, it.durationSec, it.distanceMeters)
    },
)

internal fun WorkoutSet.toEntity(sessionExerciseId: String) =
    WorkoutSetEntity(id, sessionExerciseId, setIndex, weightKg, reps, completed, durationSec, distanceMeters)

internal fun WorkoutSession.completedSetCount(): Int =
    exercises.sumOf { exercise -> exercise.sets.count(WorkoutSet::completed) }
