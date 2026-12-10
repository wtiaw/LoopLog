package com.wtiaw.looplog.workoutcore.workout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkoutPlanLogicTest {
    private fun builtIn(id: String) = BuiltInPlanSeeds.bundles.single { it.plan.id == id }.plan

    @Test
    fun `all four plans have complete templates with valid exercises and positive prescriptions`() {
        val expectedTemplates = mapOf(
            "plan_3x_fullbody" to listOf("fb_a", "fb_b", "fb_c"),
            "plan_4x_upper_lower" to listOf("ul_upper_a", "ul_lower_a", "ul_upper_b", "ul_lower_b"),
            "plan_1on1off_ul" to listOf("ul_upper_a", "ul_lower_a", "ul_upper_b", "ul_lower_b"),
            "plan_5x_ppl_ul" to listOf("push", "pull", "legs", "ul_upper_a", "ul_lower_a"),
        )
        assertEquals(expectedTemplates.keys, BuiltInPlanSeeds.bundles.map { it.plan.id }.toSet())
        assertEquals(4, BuiltInPlanSeeds.bundles.size)
        for ((plan, templates) in BuiltInPlanSeeds.bundles) {
            assertEquals(expectedTemplates.getValue(plan.id), plan.slots.mapNotNull(WorkoutPlanSlot::templateId))
            assertEquals(expectedTemplates.getValue(plan.id), templates.map(WorkoutTemplate::id))
            for (template in templates) {
                assertTrue(template.exercises.size in 4..5, template.id)
                assertTrue(WorkoutLogic.calculateTemplatePrescribedVolumeKg(template) > 0)
                assertEquals(template.exercises.indices.toList(), template.exercises.map(TemplateExercise::sortOrder))
                for (exercise in template.exercises) {
                    assertTrue(exercise.exerciseId in BuiltInExerciseSeeds.byId)
                    assertTrue(exercise.targetSets > 0 && exercise.targetReps > 0 && exercise.restSec > 0)
                    assertTrue(WorkoutLogic.calculateExercisePrescribedVolumeKg(exercise) > 0)
                    assertTrue(exercise.progressionScheme in setOf(ProgressionScheme.LINEAR, ProgressionScheme.DOUBLE))
                    if (exercise.progressionScheme == ProgressionScheme.DOUBLE) {
                        assertTrue(checkNotNull(exercise.targetRepMax) > exercise.targetReps)
                    }
                }
            }
        }
    }

    @Test
    fun `fixed weekly displays Monday through Sunday and matches dates with completion history`() {
        val plan = builtIn("plan_3x_fullbody")
        val schedule = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-09", setOf("2026-12-07"))
        assertEquals(listOf("一", "二", "今", "四", "五", "六", "日"), schedule.weekDays.map(ResolvedScheduleDay::dayLabel))
        assertEquals(listOf("fb_a", null, "fb_b", null, "fb_c", null, null), schedule.weekDays.map(ResolvedScheduleDay::templateId))
        assertEquals(
            listOf(
                ScheduleDayStatus.COMPLETED, ScheduleDayStatus.REST, ScheduleDayStatus.TODAY_WORKOUT,
                ScheduleDayStatus.REST, ScheduleDayStatus.UPCOMING_WORKOUT, ScheduleDayStatus.REST, ScheduleDayStatus.REST,
            ),
            schedule.weekDays.map(ResolvedScheduleDay::status),
        )
        assertEquals(schedule.weekDays[2], schedule.todayDay)
        assertEquals("fb_b", schedule.nextWorkoutTemplateId)
        assertEquals("全B", schedule.nextWorkoutLabel)

        val afterCompletion = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-09", setOf("2026-12-09"))
        assertEquals(ScheduleDayStatus.MISSED, afterCompletion.weekDays.first().status)
        assertEquals(ScheduleDayStatus.COMPLETED, afterCompletion.todayDay.status)
        assertEquals("fb_c", afterCompletion.nextWorkoutTemplateId)

        val sunday = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-13", emptySet())
        assertEquals(ScheduleDayStatus.TODAY_REST, sunday.todayDay.status)
        assertEquals("fb_a", sunday.nextWorkoutTemplateId)
    }

    @Test
    fun `rolling cycle wraps before its anchor and across calendar weeks`() {
        val plan = builtIn("plan_1on1off_ul").copy(startDateIso = "2026-12-09")
        val anchored = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-09", emptySet())
        assertEquals(
            listOf("ul_lower_b", null, "ul_upper_a", null, "ul_lower_a", null, "ul_upper_b"),
            anchored.weekDays.map(ResolvedScheduleDay::templateId),
        )
        assertEquals("2026-12-07", anchored.weekDays.first().dateIso)
        assertEquals("2026-12-13", anchored.weekDays.last().dateIso)
        assertEquals(ScheduleDayStatus.MISSED, anchored.weekDays.first().status)

        val beforeAnchor = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-08", emptySet())
        assertEquals(ScheduleDayStatus.TODAY_REST, beforeAnchor.todayDay.status)
        assertEquals("ul_upper_a", beforeAnchor.nextWorkoutTemplateId)

        val later = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-27", setOf("2026-12-27"))
        assertEquals("ul_lower_a", later.todayDay.templateId)
        assertEquals("ul_upper_b", later.nextWorkoutTemplateId)
    }

    @Test
    fun `next workout can fall outside the visible week and an all rest plan has no next workout`() {
        val plan = builtIn("plan_1on1off_ul").copy(
            startDateIso = "2026-12-07",
            slots = List(12) { index ->
                WorkoutPlanSlot(index, "long_cycle".takeIf { index == 0 }, if (index == 0) "全" else "休")
            },
            isCustom = true,
        )
        val schedule = WorkoutPlanLogic.resolveSchedule(plan, "2026-12-13", emptySet())
        assertNull(schedule.weekDays.drop(1).firstNotNullOfOrNull(ResolvedScheduleDay::templateId))
        assertEquals("long_cycle", schedule.nextWorkoutTemplateId)
        val allRest = WorkoutPlanLogic.resolveSchedule(plan.copy(slots = emptyList()), "2026-12-13", emptySet())
        assertNull(allRest.nextWorkoutTemplateId)
        assertNull(allRest.nextWorkoutLabel)
    }

    @Test
    fun `postponing a weekly workout shifts it onto the next date and undo restores it`() {
        val plan = builtIn("plan_3x_fullbody")
        val date = "2026-12-09"
        val postponed = WorkoutPlanLogic.postponeDate(plan, date)
        assertEquals(listOf(date), postponed.postponedDatesIso)
        val schedule = WorkoutPlanLogic.resolveSchedule(postponed, date, emptySet())
        assertEquals("顺延", schedule.todayDay.shortLabel)
        assertEquals(ScheduleDayStatus.TODAY_REST, schedule.todayDay.status)
        assertTrue(schedule.todayDay.isRestDay)
        assertEquals("fb_b", schedule.weekDays[3].templateId)
        assertEquals("全B", schedule.nextWorkoutLabel)
        assertEquals("fb_b", schedule.nextWorkoutTemplateId)
        val tomorrow = WorkoutPlanLogic.resolveSchedule(postponed, "2026-12-10", emptySet())
        assertEquals(ScheduleDayStatus.REST, tomorrow.weekDays[2].status)
        assertFalse(tomorrow.todayDay.isRestDay)
        assertEquals(plan, WorkoutPlanLogic.undoPostponeDate(postponed, date))
    }

    @Test
    fun `consecutive weekly deferrals preserve both workouts when the destination already has one`() {
        val plan = builtIn("plan_4x_upper_lower")
        val monday = WorkoutPlanLogic.postponeDate(plan, "2026-12-07")
        val mondaySchedule = WorkoutPlanLogic.resolveSchedule(monday, "2026-12-07", emptySet())
        assertEquals("ul_upper_a", mondaySchedule.weekDays[1].templateId)
        assertEquals("ul_lower_a", mondaySchedule.weekDays[2].templateId)

        val mondayAndTuesday = WorkoutPlanLogic.postponeDate(monday, "2026-12-08")
        val tuesdaySchedule = WorkoutPlanLogic.resolveSchedule(mondayAndTuesday, "2026-12-08", emptySet())
        assertEquals(
            listOf(null, null, "ul_upper_a", "ul_lower_a", "ul_upper_b", "ul_lower_b", null),
            tuesdaySchedule.weekDays.map(ResolvedScheduleDay::templateId),
        )
    }

    @Test
    fun `a deferred Sunday workout appears in the following week`() {
        val plan = builtIn("plan_3x_fullbody").copy(slots = listOf(WorkoutPlanSlot(7, "sunday", "末")))
        val postponed = WorkoutPlanLogic.postponeDate(plan, "2026-12-13")
        val sunday = WorkoutPlanLogic.resolveSchedule(postponed, "2026-12-13", emptySet())
        assertEquals("sunday", sunday.nextWorkoutTemplateId)
        val monday = WorkoutPlanLogic.resolveSchedule(postponed, "2026-12-14", emptySet())
        assertEquals("sunday", monday.todayDay.templateId)
    }

    @Test
    fun `rolling deferral moves the anchor once and undo restores it once`() {
        val date = "2026-12-09"
        val plan = builtIn("plan_1on1off_ul").copy(startDateIso = date)
        val postponed = WorkoutPlanLogic.postponeDate(plan, date)
        assertEquals("2026-12-10", postponed.startDateIso)
        assertEquals(postponed, WorkoutPlanLogic.postponeDate(postponed, date))
        val schedule = WorkoutPlanLogic.resolveSchedule(postponed, date, emptySet())
        assertEquals(listOf(date), postponed.postponedDatesIso)
        assertEquals("顺延", schedule.todayDay.shortLabel)
        assertEquals(ScheduleDayStatus.TODAY_REST, schedule.todayDay.status)
        assertEquals("ul_upper_a", schedule.weekDays[3].templateId)
        assertEquals("ul_upper_a", schedule.nextWorkoutTemplateId)
        assertEquals(plan, WorkoutPlanLogic.undoPostponeDate(postponed, date))
        assertEquals(plan, WorkoutPlanLogic.undoPostponeDate(plan, date))
    }

    @Test
    fun `built in and custom plans round trip including arbitrary text and postponed dates`() {
        val custom = WorkoutPlan(
            id = "自定|%+,id",
            name = "我的计划\n周末 + 力量",
            cadenceBadge = "",
            scienceSummary = "先练两天，休一天。|下一轮🎯",
            scheduleMode = PlanScheduleMode.ROLLING_CYCLE,
            startDateIso = "2026-12-09",
            slots = listOf(
                WorkoutPlanSlot(0, "模板,|~", "全\nA"),
                WorkoutPlanSlot(1, "", "空引用"),
                WorkoutPlanSlot(2, null, "休"),
            ),
            isCustom = true,
            postponedDatesIso = listOf("2026-12-07", "2026-12-08"),
        )
        for (plan in BuiltInPlanSeeds.bundles.map(BuiltInPlanBundle::plan) + custom) {
            assertEquals(plan, WorkoutPlanLogic.parsePlan(WorkoutPlanLogic.serializePlan(plan)))
        }
    }

    @Test
    fun `the original storage format restores with no postponements and malformed strings are rejected`() {
        val raw = "v1|old|Old+plan|2x||FIXED_WEEKLY|2026-12-07|true|1,first,A|2,~,Rest"
        val plan = WorkoutPlanLogic.parsePlan(raw) ?: error("Expected the v1 plan to load")
        assertEquals("Old plan", plan.name)
        assertEquals(listOf(WorkoutPlanSlot(1, "first", "A"), WorkoutPlanSlot(2, null, "Rest")), plan.slots)
        assertTrue(plan.postponedDatesIso.isEmpty())
        assertNull(WorkoutPlanLogic.parsePlan(""))
        assertNull(WorkoutPlanLogic.parsePlan(raw.replace("FIXED_WEEKLY", "UNKNOWN")))
        assertNull(WorkoutPlanLogic.parsePlan(raw.replace("old", "%ZZ")))
        assertNull(WorkoutPlanLogic.parsePlan("v2|old|Old|2x||ROLLING_CYCLE||true|"))
    }
}
