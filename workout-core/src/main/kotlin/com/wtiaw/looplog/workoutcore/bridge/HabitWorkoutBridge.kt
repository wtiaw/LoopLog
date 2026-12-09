package com.wtiaw.looplog.workoutcore.bridge

import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import com.wtiaw.looplog.workoutcore.workout.WorkoutSessionStatus

object HabitWorkoutBridge {
    /** Returns the habit IDs the caller should mark complete on the session's finish date. */
    fun habitsToAutoCheck(session: WorkoutSession, rules: Iterable<HabitWorkoutLinkRule>): Set<Long> {
        if (session.status != WorkoutSessionStatus.COMPLETED) return emptySet()
        return rules.asSequence().filter { rule ->
            when (rule.triggerScope) {
                WorkoutTriggerScope.ANY_WORKOUT -> true
                WorkoutTriggerScope.SPECIFIC_TEMPLATE -> rule.templateId != null && rule.templateId == session.templateId
            }
        }.map(HabitWorkoutLinkRule::habitId).toSet()
    }

    fun shouldShowGoTrainBar(modules: ModuleVisibilityConfig, isHabitCompletedToday: Boolean): Boolean =
        modules.trainEnabled && !isHabitCompletedToday
}
