package com.wtiaw.looplog.ui.train

import androidx.compose.runtime.Immutable
import com.wtiaw.looplog.workoutcore.workout.BuiltInExerciseSeeds
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
import com.wtiaw.looplog.workoutcore.workout.ProgressionScheme
import com.wtiaw.looplog.workoutcore.workout.ScheduleDayStatus
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlan
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanBundle
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

@Immutable
data class MuscleRecoveryChipUi(
    val muscleLabel: String,
    val statusText: String,
    val status: MuscleRecoveryStatus,
)

@Immutable
data class PrescribedSetUi(
    val weightKg: Double,
    val reps: Int,
)

@Immutable
data class TemplateExerciseUi(
    val exerciseId: String,
    val exerciseName: String,
    val muscleLabel: String,
    val targetSets: Int = 3,
    val targetWeightKg: Double = 0.0,
    val targetReps: Int = 8,
    val targetRepMax: Int? = null,
    val restSec: Int = 90,
    val progressionScheme: ProgressionScheme = ProgressionScheme.CUSTOM,
    val progressionStepKg: Double = 2.5,
    val targetPercent1Rm: Double? = null,
    val customSets: List<PrescribedSetUi> = emptyList(),
    val prescribedVolumeKg: Double = 0.0,
    val summaryText: String = "",
    val recommendationHint: String? = null,
    val id: String = "",
)

@Immutable
data class TrainTemplateUi(
    val id: String,
    val name: String,
    val splitShort: String,
    val exerciseSummary: String,
    val exerciseCount: Int,
    val exerciseIds: List<String> = emptyList(),
    val exercises: List<TemplateExerciseUi> = emptyList(),
    val prescribedVolumeKg: Double = 0.0,
    val totalSets: Int = 0,
    val progressionBadge: String? = null,
    val lastUsedText: String,
    val restText: String,
    val isRecommended: Boolean,
)

@Immutable
data class RecentWorkoutUi(
    val sessionId: String,
    val dateText: String,
    val splitShort: String,
    val title: String,
    val exerciseCount: Int,
    val completedSets: Int,
    val totalVolumeKg: Double,
    val durationText: String,
    val exerciseBreakdown: List<String>,
)

@Immutable
data class ExerciseItemUi(
    val id: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val muscleLabel: String,
    val restSec: Int,
    val isCustom: Boolean,
)

@Immutable
data class ScheduleDayUi(
    val dateIso: String,
    val dayLabel: String,
    val isToday: Boolean,
    val isRestDay: Boolean,
    val templateId: String?,
    val shortLabel: String,
    val status: ScheduleDayStatus,
)

@Immutable
data class ActivePlanUiModel(
    val planId: String,
    val planName: String,
    val cadenceBadge: String,
    val scienceSummary: String,
    val isTodayPostponed: Boolean,
    val weekDays: List<ScheduleDayUi>,
    val todayStatus: ScheduleDayStatus,
    val todayTemplateId: String?,
    val todayTemplateName: String?,
    val todayVolumeKg: Double,
    val todayExerciseCount: Int,
    val nextWorkoutTemplateId: String?,
    val nextWorkoutLabel: String?,
    val sourcePlan: WorkoutPlan? = null,
    val missedTemplateName: String? = null,
    val missedDateIso: String? = null,
    val makeupPreview: String? = null,
    val adjustmentLabel: String? = null,
    val followProgress: Boolean = false,
)

@Immutable
data class TrainHubUiState(
    val todayDateText: String,
    val activeSessionTitle: String? = null,
    val activeElapsedSec: Int = 0,
    val weeklyWorkoutCount: Int = 0,
    val weeklyVolumeTons: Double = 0.0,
    val recoveryChips: List<MuscleRecoveryChipUi> = emptyList(),
    val templates: List<TrainTemplateUi> = emptyList(),
    val recentWorkouts: List<RecentWorkoutUi> = emptyList(),
    val exercises: List<ExerciseItemUi> = emptyList(),
    val activePlan: ActivePlanUiModel? = null,
)

@Immutable
data class LiveSetUi(
    val id: String,
    val setIndex: Int,
    val prevText: String,
    val weightText: String,
    val repsText: String,
    val completed: Boolean,
)

@Immutable
data class LiveExerciseUi(
    val sessionExerciseId: String,
    val exerciseId: String,
    val name: String,
    val muscleLabel: String,
    val restSec: Int,
    val sets: List<LiveSetUi>,
    val completedVolumeKg: Double = 0.0,
    val targetVolumeKg: Double = 0.0,
    val progressionHint: String? = null,
    val isDeload: Boolean = false,
    val muscleGroup: MuscleGroup? = null,
)

@Immutable
data class RestTimerUi(
    val isRunning: Boolean = false,
    val remainingSec: Int = 0,
    val totalSec: Int = 0,
    val exerciseName: String = "",
)

@Immutable
data class LiveWorkoutUiState(
    val sessionId: String,
    val title: String,
    val splitShort: String,
    val elapsedSec: Int,
    val exercises: List<LiveExerciseUi>,
    val completedVolumeKg: Double = 0.0,
    val targetVolumeKg: Double = 0.0,
    val restTimer: RestTimerUi = RestTimerUi(),
    val linkedHabitName: String? = null,
    val isFreeWorkout: Boolean = false,
)

@Immutable
data class TrainCallbacks(
    val onStartFreeWorkout: () -> Unit = {},
    val onResumeActiveWorkout: () -> Unit = {},
    val onStartTemplate: (templateId: String) -> Unit = {},
    val onCreateTemplate: (name: String, splitShort: String, exercises: List<TemplateExerciseUi>) -> Unit = { _, _, _ -> },
    val onUpdateTemplate: (templateId: String, name: String, splitShort: String, exercises: List<TemplateExerciseUi>) -> Unit = { _, _, _, _ -> },
    val onDeleteTemplate: (templateId: String) -> Unit = {},
    val onImportStarterTemplates: () -> Unit = {},
    val onCreateCustomExercise: (name: String, muscleGroup: MuscleGroup, restSec: Int) -> Unit = { _, _, _ -> },
    val onActivateBuiltInPlan: (planId: String) -> Unit = {},
    val onSaveCustomPlan: (plan: WorkoutPlan) -> Unit = {},
    val onSaveGuidedPlan: (BuiltInPlanBundle) -> Unit = {},
    val onPostponeToday: () -> Unit = {},
    val onMakeUpMissed: () -> Unit = {},
    val onSkipMissed: () -> Unit = {},
    val onUndoAdjustment: () -> Unit = {},
    val onFollowProgress: (Boolean) -> Unit = {},
    val onUndoPostponeToday: () -> Unit = {},
    val onClearActivePlan: () -> Unit = {},
)

@Immutable
data class LiveWorkoutCallbacks(
    val onCollapse: () -> Unit = {},
    val onUpdateSet: (
        setId: String,
        weightKg: Double,
        reps: Int,
        completed: Boolean,
        triggerRestSec: Int?,
        exerciseName: String,
    ) -> Unit = { _, _, _, _, _, _ -> },
    val onAddSet: (sessionExerciseId: String) -> Unit = {},
    val onAddExercise: (exerciseId: String) -> Unit = {},
    val onReplaceExercise: (sessionExerciseId: String, newExerciseId: String) -> Unit = { _, _ -> },
    val onAdjustRest: (deltaSec: Int) -> Unit = {},
    val onSkipRest: () -> Unit = {},
    val onFinishWorkout: (saveAsTemplateName: String?) -> Unit = {},
    val onDiscardWorkout: () -> Unit = {},
)

fun MuscleGroup.toMuscleLabel(): String = when (this) {
    MuscleGroup.CHEST -> "胸"
    MuscleGroup.BACK -> "背"
    MuscleGroup.LEGS -> "腿"
    MuscleGroup.SHOULDERS -> "肩"
    MuscleGroup.ARMS -> "臂"
    MuscleGroup.CORE -> "核心"
    MuscleGroup.CARDIO -> "有氧"
}

val DefaultExerciseLibraryItems: List<ExerciseItemUi> by lazy {
    BuiltInExerciseSeeds.exercises.map { ex ->
        ExerciseItemUi(
            id = ex.id,
            name = ex.name,
            muscleGroup = ex.muscleGroup,
            muscleLabel = ex.muscleGroup.toMuscleLabel(),
            restSec = ex.defaultRestSec,
            isCustom = ex.isCustom,
        )
    }
}

internal fun formatElapsedMmSs(totalSec: Int): String {
    val safeSec = totalSec.coerceAtLeast(0)
    val minutes = safeSec / 60
    val seconds = safeSec % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

internal fun formatVolumeTons(tons: Double): String {
    if (!tons.isFinite() || tons <= 0.0) return "0.0"
    return String.format(Locale.US, "%.1f", tons)
}

fun ProgressionScheme.toBadgeLabel(): String? = when (this) {
    ProgressionScheme.CUSTOM -> null
    ProgressionScheme.LINEAR -> "线性递增"
    ProgressionScheme.DOUBLE -> "双重渐进"
    ProgressionScheme.PERCENT_1RM -> "%1RM"
}

internal fun formatCompactKgValue(kg: Double): String {
    if (!kg.isFinite() || kg <= 0.0) return ""
    return String.format(Locale.US, "%.2f", kg).trimEnd('0').trimEnd('.')
}

internal fun formatVolumeNumber(kg: Double): String {
    if (!kg.isFinite() || kg <= 0.0) return "0"
    val rounded = kg.roundToLong()
    val integerFormat = NumberFormat.getIntegerInstance(Locale.US)
    return if (kotlin.math.abs(kg - rounded) < 0.05) {
        integerFormat.format(rounded)
    } else {
        String.format(Locale.US, "%,.1f", kg)
    }
}

internal fun formatVolumeKg(kg: Double): String = "${formatVolumeNumber(kg)} kg"

internal fun parsePrevWeightAndReps(prevText: String): Pair<String, String>? {
    val trimmed = prevText.trim()
    if (trimmed.isEmpty()) return null
    val match = Regex("""(\d+(?:\.\d+)?)\s*[×xX*]\s*(\d+)""").find(trimmed) ?: return null
    return match.groupValues[1] to match.groupValues[2]
}

internal fun sanitizeDecimalInput(raw: String): String {
    val builder = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            builder.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            if (builder.isEmpty()) builder.append('0')
            builder.append('.')
        }
        if (builder.length >= 6) break
    }
    return builder.toString()
}

internal fun sanitizeIntegerInput(raw: String): String =
    raw.filter { it.isDigit() }.take(4)
