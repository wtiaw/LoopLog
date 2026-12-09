package com.wtiaw.looplog.workoutcore.bridge

import kotlin.math.roundToInt

object MedicationMapper {
    private const val PERCENT_SCALE = 100
    private const val LOOP_NUMERICAL_SCALE = 1000

    /** Logs are slot IDs for one habit and one day. Multiple doses recorded for a slot count once. */
    fun dailyCompletionRate(slots: Iterable<MedScheduleSlot>, completedSlotIds: Iterable<String>): Double {
        val enabled = slots.asSequence().filter(MedScheduleSlot::enabled).map(MedScheduleSlot::id).toSet()
        if (enabled.isEmpty()) return 0.0
        val completed = completedSlotIds.toSet()
        return enabled.count { it in completed }.toDouble() / enabled.size
    }

    /** For a Loop numerical habit with unit % and target 100, a complete day has entry value 100000. */
    fun toLoopNumericalValue(completionRate: Double): Int = scaledPercent(completionRate, LOOP_NUMERICAL_SCALE)

    fun toCompletionPercent(completionRate: Double): Int = scaledPercent(completionRate, 1)

    private fun scaledPercent(completionRate: Double, scale: Int): Int {
        if (!completionRate.isFinite()) return 0
        return (completionRate.coerceIn(0.0, 1.0) * PERCENT_SCALE * scale).roundToInt()
    }
}
