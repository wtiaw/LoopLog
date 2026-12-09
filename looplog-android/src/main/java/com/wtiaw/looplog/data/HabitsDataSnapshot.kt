package com.wtiaw.looplog.data

import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag
import com.wtiaw.looplog.workoutcore.bridge.MedSlotItem
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope
import java.time.LocalDate

enum class HabitCellStatus { DONE, TODAY_TODO, MISSED, REST }

data class HabitsDataSnapshot(
    val waterWidget: WaterWidgetData? = null,
    val medWidget: MedWidgetData? = null,
    val pinnedNumericalHabits: List<PinnedNumericalData> = emptyList(),
    val matrixHabits: List<MatrixHabitData> = emptyList(),
) {
    val hasWaterWidget: Boolean get() = waterWidget != null
    val hasMedWidget: Boolean get() = medWidget != null
    val hasWorkoutLink: Boolean get() = matrixHabits.any { it.presetType == HabitPresetType.WORKOUT_LINK }
}

data class WaterWidgetData(
    val habitId: Long,
    val todayMl: Int,
    val targetMl: Int,
    val steps: List<Int>,
    val todayLogs: List<WaterLogItem>,
)

data class WaterLogItem(val id: String, val amountMl: Int, val actualLoggedAtMs: Long)

data class MedWidgetData(
    val habitId: Long,
    val slots: List<MedSlotStatus>,
    val courseEndDateIso: String? = null,
)

data class MedSlotStatus(
    val slotId: String,
    val planTime: String,
    val hour: Int = 8,
    val minute: Int = 0,
    val sceneTag: MedSceneTag,
    val itemsSummary: String,
    val items: List<MedSlotItem>,
    val done: Boolean,
    val actualTime: String?,
    val isDue: Boolean,
)

data class PinnedNumericalData(
    val habitId: Long,
    val name: String,
    val unit: String,
    val todayVal: Double,
    val targetVal: Double,
    val direction: HabitTargetDirection,
    val step: Double,
)

data class MatrixHabitData(
    val habitId: Long,
    val name: String,
    val meta: String,
    val presetType: HabitPresetType,
    val colorIndex: Int,
    val cellStates: Map<LocalDate, HabitCellStatus>,
    val todayDone: Boolean,
    val recommendedTemplateName: String?,
    val freqNum: Int = 1,
    val freqDen: Int = 1,
    val reminderCopy: String = "",
    val unit: String = "",
    val targetValue: Double = 1.0,
    val targetDirection: HabitTargetDirection = HabitTargetDirection.AT_LEAST,
    val quickStep: Double = 1.0,
    val pinHomeCard: Boolean = false,
    val workoutWeeklyTarget: Int = 3,
    val workoutTriggerScope: WorkoutTriggerScope = WorkoutTriggerScope.ANY_WORKOUT,
    val workoutRotateTemplates: Boolean = true,
)
