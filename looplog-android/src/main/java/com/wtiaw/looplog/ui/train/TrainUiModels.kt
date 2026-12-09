package com.wtiaw.looplog.ui.train

import androidx.compose.runtime.Immutable
import com.wtiaw.looplog.workoutcore.workout.BuiltInExerciseSeeds
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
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
data class TrainTemplateUi(
    val id: String,
    val name: String,
    val splitShort: String,
    val exerciseSummary: String,
    val exerciseCount: Int,
    val exerciseIds: List<String> = emptyList(),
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
    val restTimer: RestTimerUi = RestTimerUi(),
    val linkedHabitName: String? = null,
    val isFreeWorkout: Boolean = false,
)

@Immutable
data class TrainCallbacks(
    val onStartFreeWorkout: () -> Unit = {},
    val onResumeActiveWorkout: () -> Unit = {},
    val onStartTemplate: (templateId: String) -> Unit = {},
    val onCreateTemplate: (name: String, splitShort: String, exerciseIds: List<String>) -> Unit = { _, _, _ -> },
    val onUpdateTemplate: (templateId: String, name: String, splitShort: String, exerciseIds: List<String>) -> Unit = { _, _, _, _ -> },
    val onDeleteTemplate: (templateId: String) -> Unit = {},
    val onImportStarterTemplates: () -> Unit = {},
    val onCreateCustomExercise: (name: String, muscleGroup: MuscleGroup, restSec: Int) -> Unit = { _, _, _ -> },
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

internal fun formatVolumeKg(kg: Double): String {
    if (!kg.isFinite() || kg <= 0.0) return "0 kg"
    val rounded = kg.roundToLong()
    val integerFormat = NumberFormat.getIntegerInstance(Locale.US)
    return if (kotlin.math.abs(kg - rounded) < 0.05) {
        "${integerFormat.format(rounded)} kg"
    } else {
        String.format(Locale.US, "%,.1f kg", kg)
    }
}

internal fun parsePrevWeightAndReps(prevText: String): Pair<String, String>? {
    val trimmed = prevText.trim()
    if (trimmed.isEmpty()) return null
    val match = Regex("""(\d+(?:\.\d+)?)\s*[×xX*]\s*(\d+)""").find(trimmed) ?: return null
    return match.groupValues[1] to match.groupValues[2]
}
