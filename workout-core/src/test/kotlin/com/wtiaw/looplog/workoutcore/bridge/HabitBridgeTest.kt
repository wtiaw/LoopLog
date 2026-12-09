package com.wtiaw.looplog.workoutcore.bridge

import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HabitBridgeTest {
    @Test
    fun `completed workouts check any and matching template rules once per habit`() {
        val workout = WorkoutSession("session", "Workout", 0, "push", finishedAtEpochMs = 1)
        val rules = listOf(
            HabitWorkoutLinkRule(1),
            HabitWorkoutLinkRule(2, triggerScope = WorkoutTriggerScope.SPECIFIC_TEMPLATE, templateId = "push"),
            HabitWorkoutLinkRule(3, triggerScope = WorkoutTriggerScope.SPECIFIC_TEMPLATE, templateId = "pull"),
            HabitWorkoutLinkRule(4, triggerScope = WorkoutTriggerScope.SPECIFIC_TEMPLATE),
            HabitWorkoutLinkRule(1),
        )
        assertEquals(setOf(1L, 2L), HabitWorkoutBridge.habitsToAutoCheck(workout, rules))
        assertEquals(setOf(1L), HabitWorkoutBridge.habitsToAutoCheck(workout.copy(templateId = null), rules))
        assertTrue(HabitWorkoutBridge.habitsToAutoCheck(WorkoutSession("ongoing", "Workout", 0), rules).isEmpty())
    }

    @Test
    fun `go train bar only shows when training is enabled and habit incomplete`() {
        assertTrue(HabitWorkoutBridge.shouldShowGoTrainBar(ModuleVisibilityConfig(trainEnabled = true), false))
        assertFalse(HabitWorkoutBridge.shouldShowGoTrainBar(ModuleVisibilityConfig(trainEnabled = true), true))
        assertFalse(HabitWorkoutBridge.shouldShowGoTrainBar(ModuleVisibilityConfig(trainEnabled = false), false))
        assertFalse(HabitWorkoutBridge.shouldShowGoTrainBar(ModuleVisibilityConfig(trainEnabled = false), true))
    }

    @Test
    fun `medication counts enabled time slots once regardless of item or log count`() {
        val slots = listOf(
            MedScheduleSlot("breakfast", 1, 7, 30, MedSceneTag.BEFORE_MEAL, items = listOf(MedSlotItem("a", "breakfast", "鱼油", "2粒"), MedSlotItem("b", "breakfast", "镁", "1片"))),
            MedScheduleSlot("evening", 1, 19, 0, MedSceneTag.AFTER_MEAL),
            MedScheduleSlot("night", 1, 22, 0, MedSceneTag.BEDTIME, enabled = false),
        )
        assertEquals(0.5, MedicationMapper.dailyCompletionRate(slots, listOf("breakfast", "breakfast", "night", "unknown")))
        assertEquals(1.0, MedicationMapper.dailyCompletionRate(slots, listOf("breakfast", "evening")))
        assertEquals(0.0, MedicationMapper.dailyCompletionRate(slots.filterNot(MedScheduleSlot::enabled), listOf("night")))
    }

    @Test
    fun `medication maps percent to Loop thousandths and also whole percent`() {
        assertEquals(100_000, MedicationMapper.toLoopNumericalValue(1.0))
        assertEquals(66_667, MedicationMapper.toLoopNumericalValue(2.0 / 3))
        assertEquals(67, MedicationMapper.toCompletionPercent(2.0 / 3))
        assertEquals(0, MedicationMapper.toLoopNumericalValue(Double.NaN))
    }
}
