package com.wtiaw.looplog.ui.habits

import androidx.compose.runtime.Immutable
import com.wtiaw.looplog.designsystem.LoopCheckState
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToLong

@Immutable
data class WaterLogUi(
    val id: String,
    val timeText: String,
    val ml: Int,
)

@Immutable
data class WaterCardUi(
    val habitId: Long,
    val todayMl: Int,
    val targetMl: Int,
    val steps: List<Int>,
    val logs: List<WaterLogUi>,
)

@Immutable
data class MedItemInput(
    val name: String = "",
    val amount: String = "",
)

@Immutable
data class MedSlotUi(
    val id: String,
    val planTime: String,
    val sceneLabel: String,
    val itemsSummary: String,
    val done: Boolean,
    val actualTime: String?,
    val isDue: Boolean,
    val hour: Int = 8,
    val minute: Int = 0,
    val sceneTag: MedSceneTag = MedSceneTag.AFTER_MEAL,
    val items: List<MedItemInput> = emptyList(),
)

@Immutable
data class MedCardUi(
    val habitId: Long,
    val slots: List<MedSlotUi>,
)

@Immutable
data class PinnedNumericalUi(
    val habitId: Long,
    val name: String,
    val unit: String,
    val todayValue: Double,
    val targetValue: Double,
    val direction: HabitTargetDirection,
    val step: Double,
)

@Immutable
data class MatrixHabitUi(
    val habitId: Long,
    val name: String,
    val meta: String,
    val presetType: HabitPresetType,
    val accentColorHex: Long?,
    val cellStates: List<LoopCheckState>,
    val todayDone: Boolean,
    val recommendedTemplateName: String?,
    val freqNum: Int = 1,
    val freqDen: Int = 1,
    val unit: String = "",
    val targetValue: Double = 1.0,
    val targetDirection: HabitTargetDirection = HabitTargetDirection.AT_LEAST,
    val quickStep: Double = 1.0,
    val pinHomeCard: Boolean = false,
)

@Immutable
data class HabitsScreenUiState(
    val todayDate: LocalDate,
    val windowEndDate: LocalDate,
    val dateLabels: List<String>,
    val dates: List<LocalDate>,
    val trainEnabled: Boolean,
    val userWeightKg: Double?,
    val waterCard: WaterCardUi?,
    val medCard: MedCardUi?,
    val pinnedNumericals: List<PinnedNumericalUi>,
    val matrixHabits: List<MatrixHabitUi>,
    val hasWaterWidget: Boolean,
    val hasMedWidget: Boolean,
    val hasWorkoutLink: Boolean,
)

@Immutable
sealed interface CreateHabitPayload {
    @Immutable
    data class CreateBoolHabit(
        val name: String,
        val freqNum: Int,
        val freqDen: Int,
        val reminderCopy: String,
    ) : CreateHabitPayload

    @Immutable
    data class CreateNumHabit(
        val name: String,
        val unit: String,
        val direction: HabitTargetDirection,
        val target: Double,
        val quickStep: Double,
        val pinHomeCard: Boolean,
    ) : CreateHabitPayload

    @Immutable
    data class SaveWaterWidget(
        val targetMl: Int,
        val steps: List<Int>,
    ) : CreateHabitPayload

    @Immutable
    data class AddMedSlot(
        val hour: Int,
        val minute: Int,
        val sceneTag: MedSceneTag,
        val items: List<MedItemInput>,
        val courseDays: Int?,
    ) : CreateHabitPayload

    @Immutable
    data class SaveWorkoutLink(
        val weeklyTarget: Int,
        val triggerScope: WorkoutTriggerScope,
        val rotateTemplates: Boolean,
    ) : CreateHabitPayload
}

enum class CreateHabitType {
    BOOL,
    NUM,
    WATER,
    MED,
    WORKOUT_LINK,
}

@Immutable
data class HabitsScreenCallbacks(
    val onAddWater: (ml: Int) -> Unit = {},
    val onUndoWater: () -> Unit = {},
    val onDeleteWaterLog: (logId: String) -> Unit = {},
    val onToggleMedSlot: (slotId: String) -> Unit = {},
    val onUpdateMedSlot: (
        slotId: String,
        hour: Int,
        minute: Int,
        sceneTag: MedSceneTag,
        items: List<MedItemInput>,
    ) -> Unit = { _, _, _, _, _ -> },
    val onDeleteMedSlot: (slotId: String) -> Unit = {},
    val onBumpNumerical: (habitId: Long, delta: Double) -> Unit = { _, _ -> },
    val onShiftWindow: (deltaDays: Int) -> Unit = {},
    val onResetWindowToToday: () -> Unit = {},
    val onToggleHabitDay: (habitId: Long, date: LocalDate) -> Unit = { _, _ -> },
    val onQuickStartWorkout: (templateName: String?) -> Unit = {},
    val onCreateOrUpdateHabit: (payload: CreateHabitPayload) -> Unit = {},
    val onUpdateBasicHabit: (
        habitId: Long,
        name: String,
        freqNum: Int?,
        freqDen: Int?,
        targetValue: Double?,
        unit: String?,
        pinHomeCard: Boolean?,
        quickStep: Double?,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onDeleteHabit: (habitId: Long) -> Unit = {},
    val onShowHint: (message: String) -> Unit = {},
)

internal fun MedSceneTag.toDisplayLabel(): String = when (this) {
    MedSceneTag.BEFORE_MEAL -> "饭前"
    MedSceneTag.AFTER_MEAL -> "饭后"
    MedSceneTag.WITH_MEAL -> "随餐"
    MedSceneTag.BEDTIME -> "睡前"
}

internal fun WorkoutTriggerScope.toDisplayLabel(): String = when (this) {
    WorkoutTriggerScope.ANY_WORKOUT -> "任意训练"
    WorkoutTriggerScope.SPECIFIC_TEMPLATE -> "指定模板"
}

internal fun formatHabitNumber(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = value.roundToLong()
    return if (kotlin.math.abs(value - rounded) < 1e-6) {
        rounded.toString()
    } else {
        val oneDecimal = (value * 10.0).roundToLong() / 10.0
        if (kotlin.math.abs(oneDecimal - oneDecimal.roundToLong()) < 1e-6) {
            oneDecimal.roundToLong().toString()
        } else {
            oneDecimal.toString()
        }
    }
}

internal fun formatHabitHeaderDate(date: LocalDate): String {
    val weekName = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    return "${date.monthValue}月${date.dayOfMonth}日 · $weekName"
}
