package com.wtiaw.looplog.workoutcore.bridge

enum class HabitPresetType {
    STANDARD_BOOL, STANDARD_NUM, HYDRATION, MEDICATION, WORKOUT_LINK,
}

enum class HabitTargetDirection {
    AT_LEAST, AT_MOST,
}

enum class MedSceneTag {
    BEFORE_MEAL, AFTER_MEAL, WITH_MEAL, BEDTIME,
}

data class MedScheduleSlot(
    val id: String,
    val habitId: Long,
    val hour: Int,
    val minute: Int,
    val sceneTag: MedSceneTag,
    val enabled: Boolean = true,
    val items: List<MedSlotItem> = emptyList(),
)

data class MedSlotItem(
    val id: String,
    val slotId: String,
    val medName: String,
    val doseText: String,
)

enum class WorkoutTriggerScope {
    ANY_WORKOUT, SPECIFIC_TEMPLATE,
}

data class HabitWorkoutLinkRule(
    val habitId: Long,
    val weeklyTarget: Int = 3,
    val triggerScope: WorkoutTriggerScope = WorkoutTriggerScope.ANY_WORKOUT,
    val templateId: String? = null,
    val rotationTemplateIds: List<String> = emptyList(),
)

data class ModuleVisibilityConfig(
    val trainEnabled: Boolean = false,
    val bodyEnabled: Boolean = false,
)
