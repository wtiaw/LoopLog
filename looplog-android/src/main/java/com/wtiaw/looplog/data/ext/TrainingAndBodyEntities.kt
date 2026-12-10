package com.wtiaw.looplog.data.ext

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import com.wtiaw.looplog.workoutcore.workout.ExerciseRecordType
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.ProgressionScheme
import com.wtiaw.looplog.workoutcore.workout.WorkoutSessionStatus

@Entity(
    tableName = "BODY_METRIC_LOG",
    indices = [Index("dateIso"), Index(value = ["source", "externalId"], unique = true)],
)
data class BodyMetricEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val recordedAtMs: Long,
    val weightKg: Double,
    val bodyFatPct: Double? = null,
    val leanMassKg: Double? = null,
    val skeletalMuscleKg: Double? = null,
    val source: BodyMetricSource = BodyMetricSource.MANUAL,
    val externalId: String? = null,
)

@Entity(tableName = "BODY_CIRCUMFERENCE_LOG", indices = [Index("dateIso")])
data class BodyCircumferenceEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
)

@Entity(tableName = "EXERCISE")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val recordType: ExerciseRecordType = ExerciseRecordType.WEIGHT_REPS,
    val defaultRestSec: Int = 90,
    val isCustom: Boolean = false,
)

@Entity(tableName = "WORKOUT_TEMPLATE")
data class WorkoutTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val splitShort: String,
    val lastUsedAtMs: Long? = null,
)

@Entity(
    tableName = "TEMPLATE_EXERCISE",
    foreignKeys = [
        ForeignKey(WorkoutTemplateEntity::class, ["id"], ["templateId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"]),
    ],
    indices = [Index("templateId"), Index("exerciseId")],
)
data class TemplateExerciseEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val exerciseId: String,
    val sortOrder: Int,
    val targetSets: Int,
    val restSec: Int,
    @ColumnInfo(defaultValue = "0.0") val targetWeightKg: Double = 0.0,
    @ColumnInfo(defaultValue = "8") val targetReps: Int = 8,
    val targetRepMax: Int? = null,
    @ColumnInfo(defaultValue = "'CUSTOM'") val progressionScheme: ProgressionScheme = ProgressionScheme.CUSTOM,
    @ColumnInfo(defaultValue = "2.5") val progressionStepKg: Double = 2.5,
    val targetPercent1Rm: Double? = null,
    @ColumnInfo(defaultValue = "''") val customSetsCsv: String = "",
)

@Entity(tableName = "WORKOUT_SESSION", indices = [Index("templateId"), Index("finishedAtMs")])
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val splitShort: String,
    val startedAtMs: Long,
    val templateId: String? = null,
    val finishedAtMs: Long? = null,
    val totalVolumeKg: Double = 0.0,
    val status: WorkoutSessionStatus = WorkoutSessionStatus.IN_PROGRESS,
)

@Entity(
    tableName = "SESSION_EXERCISE",
    foreignKeys = [
        ForeignKey(WorkoutSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sessionId")],
)
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val sortOrder: Int,
    val muscleGroup: MuscleGroup? = null,
)

@Entity(
    tableName = "WORKOUT_SET",
    foreignKeys = [
        ForeignKey(SessionExerciseEntity::class, ["id"], ["sessionExerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["sessionExerciseId", "setIndex"], unique = true)],
)
data class WorkoutSetEntity(
    @PrimaryKey val id: String,
    val sessionExerciseId: String,
    val setIndex: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val completed: Boolean = false,
    val durationSec: Int? = null,
    val distanceMeters: Double? = null,
)

data class TemplateWithExercises(
    @Embedded val template: WorkoutTemplateEntity,
    @Relation(parentColumn = "id", entityColumn = "templateId")
    val exercises: List<TemplateExerciseEntity>,
)

data class SessionExerciseWithSets(
    @Embedded val exercise: SessionExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionExerciseId")
    val sets: List<WorkoutSetEntity>,
)

data class SessionWithExercises(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(entity = SessionExerciseEntity::class, parentColumn = "id", entityColumn = "sessionId")
    val exercises: List<SessionExerciseWithSets>,
)
