package com.wtiaw.looplog.workoutcore.workout

import java.time.LocalDate

/** Weekdays use ISO numbering. Training order starts at the next selected day. */
data class GuidedPlan(
    val weekdays: Set<Int>,
    val home: Boolean = false,
    val experienced: Boolean = false,
    val strength: Boolean = false,
    val minutes: Int = 45,
    val flexible: Boolean = false,
) {
    fun generate(today: LocalDate): BuiltInPlanBundle {
        require(weekdays.size in 2..4 && weekdays.all { it in 1..7 })
        require(minutes in listOf(25, 45, 60))
        val offsets = (0..6).filter { today.plusDays(it.toLong()).dayOfWeek.value in weekdays }
        val routines = if (home) {
            listOf(
                listOf("air-squat", "push-up", "dead-bug", "floor-bridge", "prone-y"),
                listOf("floor-bridge", "prone-y", "knee-push-up", "air-squat", "dead-bug"),
            )
        } else {
            listOf(
                listOf("leg-press", "machine-chest-press", "lat-pulldown", "dead-bug", "seated-leg-curl"),
                listOf("goblet-squat", "seated-cable-row", "dumbbell-bench-press", "floor-bridge", "standing-calf-raise"),
            )
        }
        val size = when (minutes) { 25 -> 3; 45 -> 4; else -> 5 }
        val sets = if (experienced) 3 else 2
        val reps = if (strength) 6 else 10
        val location = if (home) "徒手" else "健身房"
        val focus = if (strength) "力量" else "日常"
        val templates = routines.mapIndexed { index, ids ->
            val letter = "AB"[index]
            val id = "guided_v1_${if (home) "home" else "gym"}_${size}_${sets}_${reps}_$letter"
            WorkoutTemplate(id, "$location · $focus $letter · ${minutes}分钟 · ${sets}组", "全$letter",
                ids.take(size).mapIndexed { order, exercise ->
                    TemplateExercise(
                        id = "$id-$exercise", exerciseId = exercise, sortOrder = order,
                        targetSets = sets, restSec = if (strength) 90 else 60, targetReps = reps,
                    )
                },
            )
        }
        val slots = (0..6).map { offset ->
            val index = offsets.indexOf(offset)
            val template = if (index < 0) null else templates[index % templates.size]
            val day = if (flexible) offset else today.plusDays(offset.toLong()).dayOfWeek.value
            WorkoutPlanSlot(day, template?.id, template?.splitShort ?: "休")
        }.sortedBy { it.dayKey }
        val plan = WorkoutPlan(
            id = "plan_${templates.first().id}_${weekdays.sorted().joinToString("")}_$flexible",
            name = "$location · 全身$focus", cadenceBadge = "每周 ${weekdays.size} 练",
            scienceSummary = "每课 $size 个动作，每个动作 $sets 组。可按实际情况调整次数和重量。",
            scheduleMode = if (flexible) PlanScheduleMode.ROLLING_CYCLE else PlanScheduleMode.FIXED_WEEKLY,
            startDateIso = today.toString(), slots = slots, isCustom = true, followProgress = flexible,
        )
        return BuiltInPlanBundle(plan, templates)
    }
}
