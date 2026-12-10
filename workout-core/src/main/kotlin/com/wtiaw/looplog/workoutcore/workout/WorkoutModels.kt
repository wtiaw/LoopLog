package com.wtiaw.looplog.workoutcore.workout

enum class MuscleGroup {
    CHEST, BACK, LEGS, SHOULDERS, ARMS, CORE, CARDIO,
}

enum class ExerciseRecordType {
    WEIGHT_REPS, REPS_ONLY, DURATION, DISTANCE_DURATION,
}

data class Exercise(
    val id: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val recordType: ExerciseRecordType = ExerciseRecordType.WEIGHT_REPS,
    val defaultRestSec: Int = 90,
    val isCustom: Boolean = false,
)

data class WorkoutTemplate(
    val id: String,
    val name: String,
    val splitShort: String,
    val exercises: List<TemplateExercise> = emptyList(),
    val lastUsedAtEpochMs: Long? = null,
)

enum class ProgressionScheme {
    CUSTOM, LINEAR, DOUBLE, PERCENT_1RM,
}

data class PrescribedSet(
    val weightKg: Double,
    val reps: Int,
)

data class ProgressionRecommendation(
    val sets: List<PrescribedSet>,
    val reasonText: String,
    val estimated1RmKg: Double? = null,
    val isDeload: Boolean = false,
)

data class TemplateExercise(
    val id: String,
    val exerciseId: String,
    val sortOrder: Int,
    val targetSets: Int,
    val restSec: Int,
    val targetWeightKg: Double = 0.0,
    val targetReps: Int = 8,
    val targetRepMax: Int? = null,
    val progressionScheme: ProgressionScheme = ProgressionScheme.CUSTOM,
    val progressionStepKg: Double = 2.5,
    val targetPercent1Rm: Double? = null,
    val customSets: List<PrescribedSet> = emptyList(),
)

enum class WorkoutSessionStatus {
    IN_PROGRESS, COMPLETED,
}

data class WorkoutSession(
    val id: String,
    val title: String,
    val startedAtEpochMs: Long,
    val templateId: String? = null,
    val splitShort: String = "自由",
    val finishedAtEpochMs: Long? = null,
    val exercises: List<SessionExercise> = emptyList(),
) {
    val status: WorkoutSessionStatus
        get() = if (finishedAtEpochMs == null) WorkoutSessionStatus.IN_PROGRESS else WorkoutSessionStatus.COMPLETED
}

data class SessionExercise(
    val id: String,
    val exerciseId: String,
    val sortOrder: Int,
    /** Snapshot the group here for custom exercises. Built-in IDs can resolve it from the library. */
    val muscleGroup: MuscleGroup? = null,
    val sets: List<WorkoutSet> = emptyList(),
)

data class WorkoutSet(
    val id: String,
    val setIndex: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val completed: Boolean = false,
    val durationSec: Int? = null,
    val distanceMeters: Double? = null,
)

data class PreviousSet(
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val durationSec: Int? = null,
    val distanceMeters: Double? = null,
)

enum class MuscleRecoveryStatus {
    READY, RECOVERING, RECENT,
}
