package com.wtiaw.looplog.workoutcore.workout

import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object WorkoutPlanLogic {
    private const val DAYS_IN_WEEK = 7
    private const val FIRST_VERSION = "v1"
    private const val CURRENT_VERSION = "v2"
    private const val FIRST_VERSION_HEADER_SIZE = 8
    // URLEncoder escapes literal tildes, so even an empty template ID stays distinct from rest.
    private const val REST_TEMPLATE = "~"
    private val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

    fun resolveSchedule(
        plan: WorkoutPlan,
        todayIso: String,
        completedDatesIso: Set<String>,
    ): ActivePlanScheduleSnapshot {
        val today = LocalDate.parse(todayIso)
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val slots = plan.slots.associateBy(WorkoutPlanSlot::dayKey)
        val postponed = plan.postponedDatesIso.mapTo(mutableSetOf(), LocalDate::parse)
        val cycleLength = plan.slots.size.coerceAtLeast(1)
        val (scheduledSlots, validDayKeys) = when (plan.scheduleMode) {
            PlanScheduleMode.FIXED_WEEKLY ->
                weeklySchedule(monday, slots, postponed) to (1..DAYS_IN_WEEK)
            PlanScheduleMode.ROLLING_CYCLE -> {
                val anchor = LocalDate.parse(plan.startDateIso)
                val rolling = datesFrom(monday).map { date ->
                    val elapsedDays = ChronoUnit.DAYS.between(anchor, date)
                    val dayKey = Math.floorMod(elapsedDays, cycleLength.toLong()).toInt()
                    date to slots[dayKey]
                }
                rolling to (0 until cycleLength)
            }
        }
        val days = scheduledSlots.map { (date, slot) ->
            resolveDay(date, today, slot, date in postponed, completedDatesIso)
        }.iterator()
        val weekDays = List(DAYS_IN_WEEK) { days.next() }
        val todayDay = weekDays[today.dayOfWeek.value - 1]
        val nextInWeek = weekDays.firstOrNull(::isNextWorkout)
        val hasWorkouts = slots.values.any { it.dayKey in validDayKeys && it.templateId != null }
        val nextWorkout = nextInWeek ?: if (hasWorkouts) days.asSequence().firstOrNull(::isNextWorkout) else null

        return ActivePlanScheduleSnapshot(plan, weekDays, todayDay, nextWorkout?.templateId, nextWorkout?.shortLabel)
    }

    fun postponeDate(plan: WorkoutPlan, dateIso: String): WorkoutPlan {
        val date = LocalDate.parse(dateIso).toString()
        if (date in plan.postponedDatesIso) return plan
        return plan.copy(
            startDateIso = shiftRollingAnchor(plan, 1),
            postponedDatesIso = plan.postponedDatesIso + date,
        )
    }

    fun undoPostponeDate(plan: WorkoutPlan, dateIso: String): WorkoutPlan {
        val date = LocalDate.parse(dateIso).toString()
        if (date !in plan.postponedDatesIso) return plan
        return plan.copy(
            startDateIso = shiftRollingAnchor(plan, -1),
            postponedDatesIso = plan.postponedDatesIso - date,
        )
    }

    /** A versioned pipe-delimited record with URL-escaped text and comma-delimited slots. */
    fun serializePlan(plan: WorkoutPlan): String = buildList {
        add(CURRENT_VERSION)
        add(encode(plan.id))
        add(encode(plan.name))
        add(encode(plan.cadenceBadge))
        add(encode(plan.scienceSummary))
        add(plan.scheduleMode.name)
        add(encode(plan.startDateIso))
        add(plan.isCustom.toString())
        add(plan.postponedDatesIso.joinToString(",", transform = ::encode))
        for (slot in plan.slots) {
            add(listOf(slot.dayKey.toString(), slot.templateId?.let(::encode) ?: REST_TEMPLATE, encode(slot.shortLabel))
                .joinToString(","))
        }
    }.joinToString("|")

    fun parsePlan(raw: String): WorkoutPlan? = runCatching {
        val fields = raw.split('|')
        val headerSize = when (fields.first()) {
            FIRST_VERSION -> FIRST_VERSION_HEADER_SIZE
            CURRENT_VERSION -> FIRST_VERSION_HEADER_SIZE + 1
            else -> return null
        }
        require(fields.size >= headerSize)
        val scheduleMode = PlanScheduleMode.valueOf(fields[5])
        val startDateIso = decode(fields[6])
        if (scheduleMode == PlanScheduleMode.ROLLING_CYCLE) LocalDate.parse(startDateIso)
        val postponed = if (fields.first() == CURRENT_VERSION && fields[8].isNotEmpty()) {
            fields[8].split(',').map { decode(it).also(LocalDate::parse) }
        } else {
            emptyList()
        }

        WorkoutPlan(
            id = decode(fields[1]),
            name = decode(fields[2]),
            cadenceBadge = decode(fields[3]),
            scienceSummary = decode(fields[4]),
            scheduleMode = scheduleMode,
            startDateIso = startDateIso,
            slots = fields.drop(headerSize).map { rawSlot ->
                val slotFields = rawSlot.split(',')
                require(slotFields.size == 3)
                val (day, template, label) = slotFields
                WorkoutPlanSlot(day.toInt(), template.takeUnless { it == REST_TEMPLATE }?.let(::decode), decode(label))
            },
            isCustom = fields[7].toBooleanStrict(),
            postponedDatesIso = postponed,
        )
    }.getOrNull()

    private fun weeklySchedule(
        monday: LocalDate,
        slots: Map<Int, WorkoutPlanSlot>,
        postponed: Set<LocalDate>,
    ): Sequence<Pair<LocalDate, WorkoutPlanSlot?>> = sequence {
        // Deferred workouts keep their order. An occupied destination pushes its own workout forward.
        val waiting = ArrayDeque<WorkoutPlanSlot>()
        fun slotOn(date: LocalDate): WorkoutPlanSlot? {
            val original = slots[date.dayOfWeek.value]
            if (original?.templateId != null) waiting.addLast(original)
            if (date in postponed) return null
            return waiting.removeFirstOrNull() ?: original
        }

        // Carry any unfinished deferrals from earlier weeks into Monday's queue.
        var date = monday
        for (previousPostponement in postponed.filter { it < monday }.sorted()) {
            while (date < previousPostponement && waiting.isNotEmpty()) {
                slotOn(date)
                date = date.plusDays(1)
            }
            slotOn(previousPostponement)
            date = previousPostponement.plusDays(1)
        }
        while (date < monday && waiting.isNotEmpty()) {
            slotOn(date)
            date = date.plusDays(1)
        }
        for (day in datesFrom(monday)) yield(day to slotOn(day))
    }

    private fun resolveDay(
        date: LocalDate,
        today: LocalDate,
        slot: WorkoutPlanSlot?,
        isPostponed: Boolean,
        completedDatesIso: Set<String>,
    ): ResolvedScheduleDay {
        val dateIso = date.toString()
        val templateId = slot?.templateId?.takeUnless { isPostponed }
        val isToday = date == today
        val status = when {
            isPostponed -> if (isToday) ScheduleDayStatus.TODAY_REST else ScheduleDayStatus.REST
            dateIso in completedDatesIso -> ScheduleDayStatus.COMPLETED
            isToday && templateId != null -> ScheduleDayStatus.TODAY_WORKOUT
            isToday -> ScheduleDayStatus.TODAY_REST
            templateId == null -> ScheduleDayStatus.REST
            date < today -> ScheduleDayStatus.MISSED
            else -> ScheduleDayStatus.UPCOMING_WORKOUT
        }
        return ResolvedScheduleDay(
            dateIso = dateIso,
            dayLabel = if (isToday) "今" else weekdayLabels[date.dayOfWeek.value - 1],
            isToday = isToday,
            isRestDay = templateId == null,
            templateId = templateId,
            shortLabel = if (isPostponed) "顺延" else slot?.shortLabel ?: "休",
            status = status,
        )
    }

    private fun isNextWorkout(day: ResolvedScheduleDay): Boolean =
        day.status == ScheduleDayStatus.TODAY_WORKOUT || day.status == ScheduleDayStatus.UPCOMING_WORKOUT

    private fun shiftRollingAnchor(plan: WorkoutPlan, days: Long): String =
        if (plan.scheduleMode == PlanScheduleMode.ROLLING_CYCLE) {
            LocalDate.parse(plan.startDateIso).plusDays(days).toString()
        } else {
            plan.startDateIso
        }

    private fun datesFrom(date: LocalDate): Sequence<LocalDate> = generateSequence(date) { it.plusDays(1) }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun decode(value: String): String = URLDecoder.decode(value, Charsets.UTF_8.name())
}
