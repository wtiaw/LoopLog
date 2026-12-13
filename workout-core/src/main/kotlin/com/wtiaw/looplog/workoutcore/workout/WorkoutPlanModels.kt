package com.wtiaw.looplog.workoutcore.workout

enum class PlanScheduleMode {
    /** Fixed days of the week, with Monday = 1 and Sunday = 7. */
    FIXED_WEEKLY,

    /** Repeats an N-day cycle independently of the weekday. */
    ROLLING_CYCLE,
}

data class WorkoutPlanSlot(
    /** Weekday (1..7) for fixed plans or zero-based day index for rolling plans. */
    val dayKey: Int,
    /** References a WorkoutTemplate.id. A null ID represents a rest day. */
    val templateId: String?,
    val shortLabel: String,
)

data class WorkoutPlan(
    val id: String,
    val name: String,
    val cadenceBadge: String,
    val scienceSummary: String,
    val scheduleMode: PlanScheduleMode,
    /** ISO date of day zero for a rolling cycle. */
    val startDateIso: String,
    val slots: List<WorkoutPlanSlot>,
    val isCustom: Boolean = false,
    val postponedDatesIso: List<String> = emptyList(),
    val adjustments: List<WorkoutAdjustment> = emptyList(),
    val followProgress: Boolean = false,
    val progressSinceIso: String? = null,
)

/** A null slot key acknowledges a skipped workout without changing any later dates. */
data class WorkoutAdjustment(val sourceIso: String, val targetIso: String, val slotKey: Int?)

enum class ScheduleDayStatus {
    COMPLETED,
    TODAY_WORKOUT,
    TODAY_REST,
    UPCOMING_WORKOUT,
    REST,
    MISSED,
}

data class ResolvedScheduleDay(
    val dateIso: String,
    val dayLabel: String,
    val isToday: Boolean,
    val isRestDay: Boolean,
    val templateId: String?,
    val shortLabel: String,
    val status: ScheduleDayStatus,
    val slotKey: Int? = null,
)

data class ActivePlanScheduleSnapshot(
    val plan: WorkoutPlan,
    /** Monday through Sunday containing the requested date, in both schedule modes. */
    val weekDays: List<ResolvedScheduleDay>,
    val todayDay: ResolvedScheduleDay,
    /** The first uncompleted workout from today onward, including beyond the visible week. */
    val nextWorkoutTemplateId: String?,
    val nextWorkoutLabel: String?,
    val missed: ResolvedScheduleDay? = null,
    val tomorrow: ResolvedScheduleDay? = null,
)
