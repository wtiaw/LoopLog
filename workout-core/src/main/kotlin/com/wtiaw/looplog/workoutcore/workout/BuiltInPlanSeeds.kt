package com.wtiaw.looplog.workoutcore.workout

data class BuiltInPlanBundle(val plan: WorkoutPlan, val templates: List<WorkoutTemplate>)

object BuiltInPlanSeeds {
    private val fullBodyA = template(
        "fb_a", "全身 A · 蹲/推/拉", "全A",
        prescription("barbell-back-squat", 20.0, 5),
        prescription("barbell-bench-press", 20.0, 5),
        prescription("lat-pulldown", 20.0, 8, 12, restSec = 90),
        prescription("seated-leg-curl", 15.0, 10, 14, sets = 2),
        prescription("cable-crunch", 10.0, 10, 15, sets = 2),
    )
    private val fullBodyB = template(
        "fb_b", "全身 B · 铰链/推举/划船", "全B",
        prescription("romanian-deadlift", 25.0, 6),
        prescription("barbell-overhead-press", 15.0, 5),
        prescription("seated-cable-row", 20.0, 8, 12, restSec = 90),
        prescription("leg-press", 40.0, 10, 14, sets = 2, restSec = 90),
        prescription("incline-dumbbell-press", 7.5, 8, 12, sets = 2, restSec = 90),
    )
    private val fullBodyC = template(
        "fb_c", "全身 C · 单腿/胸背/手臂", "全C",
        prescription("bulgarian-split-squat", 5.0, 8, restSec = 90, stepKg = 1.0),
        prescription("dumbbell-bench-press", 10.0, 6, restSec = 90),
        prescription("chest-supported-row", 15.0, 8, 12, restSec = 90),
        prescription("dumbbell-curl", 5.0, 10, 14, sets = 2, stepKg = 1.0),
        prescription("cable-triceps-pushdown", 10.0, 10, 14, sets = 2),
    )
    private val upperA = template(
        "ul_upper_a", "上肢 A · 水平推拉", "上A",
        prescription("barbell-bench-press", 25.0, 5),
        prescription("barbell-row", 25.0, 6),
        prescription("lat-pulldown", 25.0, 8, 12, restSec = 90),
        prescription("dumbbell-lateral-raise", 5.0, 12, 16, sets = 2, stepKg = 1.0),
        prescription("cable-triceps-pushdown", 12.5, 10, 14),
    )
    private val lowerA = template(
        "ul_lower_a", "下肢 A · 深蹲与腿后侧", "下A",
        prescription("barbell-back-squat", 25.0, 5),
        prescription("romanian-deadlift", 30.0, 6),
        prescription("leg-press", 45.0, 10, 14, restSec = 90),
        prescription("seated-leg-curl", 15.0, 10, 14),
        prescription("standing-calf-raise", 10.0, 12, 16),
    )
    private val upperB = template(
        "ul_upper_b", "上肢 B · 垂直推拉", "上B",
        prescription("barbell-overhead-press", 20.0, 5),
        prescription("lat-pulldown", 25.0, 8, 12, restSec = 90),
        prescription("incline-dumbbell-press", 10.0, 8, 12, restSec = 90),
        prescription("chest-supported-row", 15.0, 8, 12, restSec = 90),
        prescription("hammer-curl", 7.5, 10, 14, stepKg = 1.0),
    )
    private val lowerB = template(
        "ul_lower_b", "下肢 B · 臀推与单腿", "下B",
        prescription("barbell-hip-thrust", 30.0, 6),
        prescription("bulgarian-split-squat", 7.5, 8, 12, restSec = 90, stepKg = 1.0),
        prescription("leg-extension", 15.0, 10, 14),
        prescription("seated-leg-curl", 15.0, 10, 14),
        prescription("cable-crunch", 12.5, 10, 15),
    )
    private val upperLowerTemplates = listOf(upperA, lowerA, upperB, lowerB)
    private val starterTemplatesById = BuiltInTemplateSeeds.templates.associateBy(WorkoutTemplate::id)
    private val push = starterTemplatesById.getValue("push")
    private val pull = starterTemplatesById.getValue("pull")
    private val legs = starterTemplatesById.getValue("legs")

    val bundles: List<BuiltInPlanBundle> = listOf(
        BuiltInPlanBundle(
            plan = WorkoutPlan(
                id = "plan_3x_fullbody",
                name = "一周 3 练 · 全身分化",
                cadenceBadge = "一周 3 练",
                scienceSummary = "ACSM 推荐新手与时间紧凑方案：每肌群每周 3 次刺激，间隔 ≥48h 充分恢复",
                scheduleMode = PlanScheduleMode.FIXED_WEEKLY,
                startDateIso = "",
                slots = weeklySlots(fullBodyA, null, fullBodyB, null, fullBodyC, null, null),
            ),
            templates = listOf(fullBodyA, fullBodyB, fullBodyC),
        ),
        BuiltInPlanBundle(
            plan = WorkoutPlan(
                id = "plan_4x_upper_lower",
                name = "一周 4 练 · 上下肢分化",
                cadenceBadge = "一周 4 练",
                scienceSummary = "Schoenfeld 肌肥大黄金配比：每肌群每周 2 练、上下肢错开保护神经系统恢复",
                scheduleMode = PlanScheduleMode.FIXED_WEEKLY,
                startDateIso = "",
                slots = weeklySlots(upperA, lowerA, null, upperB, lowerB, null, null),
            ),
            templates = upperLowerTemplates,
        ),
        BuiltInPlanBundle(
            plan = WorkoutPlan(
                id = "plan_1on1off_ul",
                name = "练一休一 · 滚动循环",
                cadenceBadge = "练一休一",
                scienceSummary = "不绑定星期几，练一天休一天；关节与中枢神经恢复充分，适合自然健身长期坚持",
                scheduleMode = PlanScheduleMode.ROLLING_CYCLE,
                // Use a fixed Monday for previews; activation anchors the cycle to the user's date.
                startDateIso = "1970-01-05",
                slots = listOf(upperA, null, lowerA, null, upperB, null, lowerB, null)
                    .mapIndexed { day, template -> slot(day, template) },
            ),
            templates = upperLowerTemplates,
        ),
        BuiltInPlanBundle(
            plan = WorkoutPlan(
                id = "plan_5x_ppl_ul",
                name = "一周 5 练 · 推拉腿+上下肢",
                cadenceBadge = "一周 5 练",
                scienceSummary = "进阶高容量方案：每肌群每周累积 14–20 有效组，分散至 5 次 60 分钟内训练",
                scheduleMode = PlanScheduleMode.FIXED_WEEKLY,
                startDateIso = "",
                slots = weeklySlots(push, pull, legs, null, upperA, lowerA, null).map { slot ->
                    when (slot.dayKey) {
                        5 -> slot.copy(shortLabel = "上")
                        6 -> slot.copy(shortLabel = "下")
                        else -> slot
                    }
                },
            ),
            templates = listOf(push, pull, legs, upperA, lowerA),
        ),
    )

    private fun weeklySlots(vararg templates: WorkoutTemplate?): List<WorkoutPlanSlot> =
        templates.mapIndexed { index, template -> slot(index + 1, template) }

    private fun slot(dayKey: Int, template: WorkoutTemplate?) =
        WorkoutPlanSlot(dayKey, template?.id, template?.splitShort ?: "休")

    private fun template(
        id: String,
        name: String,
        splitShort: String,
        vararg exercises: TemplateExercise,
    ) = WorkoutTemplate(id, name, splitShort, exercises.mapIndexed { index, exercise ->
        exercise.copy(id = "$id-${exercise.exerciseId}", sortOrder = index)
    })

    private fun prescription(
        exerciseId: String,
        weightKg: Double,
        reps: Int,
        repMax: Int? = null,
        sets: Int = 3,
        restSec: Int = if (repMax == null) 120 else 60,
        stepKg: Double = 2.5,
    ) = TemplateExercise(
        id = "",
        exerciseId = exerciseId,
        sortOrder = 0,
        targetSets = sets,
        restSec = restSec,
        targetWeightKg = weightKg,
        targetReps = reps,
        targetRepMax = repMax,
        progressionScheme = if (repMax == null) ProgressionScheme.LINEAR else ProgressionScheme.DOUBLE,
        progressionStepKg = stepKg,
    )
}
