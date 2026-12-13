package com.wtiaw.looplog.workoutcore.workout

import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object WorkoutPlanLogic {
    private const val DAYS_IN_WEEK = 7
    private const val FIRST_VERSION = "v1"
    private const val POSTPONE_VERSION = "v2"
    private const val CURRENT_VERSION = "v3"
    private const val FIRST_VERSION_HEADER_SIZE = 8
    // URLEncoder escapes literal tildes, so even an empty template ID stays distinct from rest.
    private const val REST_TEMPLATE = "~"
    private val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

    fun resolveSchedule(
        plan: WorkoutPlan,
        todayIso: String,
        completedDatesIso: Set<String>,
        /** Real sessions must match the scheduled template. Null preserves date-only callers. */
        completedTemplates: Map<String, Set<String?>>? = null,
    ): ActivePlanScheduleSnapshot {
        val today = LocalDate.parse(todayIso)
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val earliestMiss = today.minusDays(7)
        val rolling = plan.scheduleMode == PlanScheduleMode.ROLLING_CYCLE
        val postponed = plan.postponedDatesIso.mapTo(mutableSetOf(), LocalDate::parse)
        // Older rolling plans advanced the saved anchor for each postponement. Reconstruct day
        // zero and replay pauses on their actual dates so future changes never rewrite earlier days.
        val activated = plan.startDateIso.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
            ?.minusDays(if (rolling) postponed.size.toLong() else 0L)
        val progressStart = if (plan.followProgress) {
            plan.progressSinceIso?.let(LocalDate::parse) ?: activated ?: today
        } else null
        val adjustments = plan.adjustments.associateBy { LocalDate.parse(it.targetIso) }
        val slots = plan.slots.associateBy(WorkoutPlanSlot::dayKey)
        val cycle = plan.slots.size.coerceAtLeast(1)
        val keys = if (rolling) 0 until cycle else 1..DAYS_IN_WEEK
        val hasWorkouts = slots.values.any { it.dayKey in keys && it.templateId != null }
        val start = listOfNotNull(earliestMiss, progressStart, postponed.minOrNull(), adjustments.keys.minOrNull()).min()
        val waiting = ArrayDeque<WorkoutPlanSlot>()
        var cursor = start
        var pending: WorkoutPlanSlot? = null
        fun nextSlot(day: LocalDate): WorkoutPlanSlot? {
            val progress = progressStart != null && day >= progressStart
            if (day in postponed && (rolling || progress)) return null
            pending?.let { return it }
            val key = if (rolling) {
                Math.floorMod(ChronoUnit.DAYS.between(activated, cursor), cycle.toLong()).toInt()
            } else cursor.dayOfWeek.value
            cursor = cursor.plusDays(1)
            val original = slots[key]
            if (original?.templateId != null) waiting.addLast(original)
            adjustments[day]?.slotKey?.let { slots[it] }?.let(waiting::addFirst)
            if (day in postponed) return null
            return waiting.removeFirstOrNull() ?: original
        }
        val days = datesFrom(start).map { date ->
            val slot = nextSlot(date)
            val iso = date.toString()
            val completed = iso in completedDatesIso && (completedTemplates == null ||
                slot?.templateId == null || completedTemplates[iso]?.contains(slot.templateId) == true)
            val day = resolveDay(date, today, slot, date in postponed, completed)
            if (date !in postponed) {
                pending = slot.takeIf { progressStart != null && date >= progressStart &&
                    day.status == ScheduleDayStatus.MISSED }
            }
            day
        }.iterator()
        val upcoming = mutableListOf<ResolvedScheduleDay>()
        var missed: ResolvedScheduleDay? = null
        val handledThrough = plan.adjustments.maxOfOrNull { it.sourceIso }
        while (true) {
            val day = days.next()
            if (day.dateIso >= monday.toString()) upcoming += day
            if (day.dateIso >= todayIso) break
            if (day.status == ScheduleDayStatus.COMPLETED && day.templateId != null) missed = null
            if (day.status == ScheduleDayStatus.MISSED && day.dateIso >= earliestMiss.toString() &&
                (activated == null || day.dateIso >= activated.toString()) &&
                (handledThrough == null || day.dateIso > handledThrough)) missed = day
        }
        val todayDay = upcoming.last()
        while (upcoming.size < maxOf(DAYS_IN_WEEK, today.dayOfWeek.value + 1)) upcoming += days.next()
        val nextWorkout = upcoming.firstOrNull(::isNextWorkout)
            ?: if (hasWorkouts) days.asSequence().firstOrNull(::isNextWorkout) else null
        val offer = missed.takeIf {
            !plan.followProgress && today !in adjustments && today !in postponed &&
                todayDay.status != ScheduleDayStatus.COMPLETED
        }
        return ActivePlanScheduleSnapshot(
            plan, upcoming.take(DAYS_IN_WEEK), todayDay, nextWorkout?.templateId, nextWorkout?.shortLabel,
            offer, upcoming[today.dayOfWeek.value],
        )
    }

    fun adjustMissed(schedule: ActivePlanScheduleSnapshot, makeUp: Boolean): WorkoutPlan {
        val missed = requireNotNull(schedule.missed) { "没有待处理的漏练" }
        val adjustment = WorkoutAdjustment(
            missed.dateIso, schedule.todayDay.dateIso, if (makeUp) requireNotNull(missed.slotKey) else null,
        )
        return schedule.plan.copy(adjustments = schedule.plan.adjustments + adjustment)
    }

    fun undoAdjustment(plan: WorkoutPlan, todayIso: String): WorkoutPlan =
        plan.copy(adjustments = plan.adjustments.filterNot { it.targetIso == todayIso })

    fun followProgress(schedule: ActivePlanScheduleSnapshot, enabled: Boolean): WorkoutPlan {
        if (schedule.plan.followProgress == enabled) return schedule.plan
        return schedule.plan.copy(
            followProgress = enabled,
            progressSinceIso = if (enabled) schedule.missed?.dateIso ?: schedule.todayDay.dateIso else null,
        )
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
        val extended = plan.adjustments.isNotEmpty() || plan.followProgress || plan.progressSinceIso != null
        add(if (extended) CURRENT_VERSION else POSTPONE_VERSION)
        add(encode(plan.id))
        add(encode(plan.name))
        add(encode(plan.cadenceBadge))
        add(encode(plan.scienceSummary))
        add(plan.scheduleMode.name)
        add(encode(plan.startDateIso))
        add(plan.isCustom.toString())
        add(plan.postponedDatesIso.joinToString(",", transform = ::encode))
        if (extended) {
            add(plan.followProgress.toString())
            add(plan.progressSinceIso.orEmpty())
            add(plan.adjustments.joinToString(";") { change ->
                listOf(change.sourceIso, change.targetIso, change.slotKey ?: "~").joinToString(",")
            })
        }
        for (slot in plan.slots) {
            add(listOf(slot.dayKey.toString(), slot.templateId?.let(::encode) ?: REST_TEMPLATE, encode(slot.shortLabel))
                .joinToString(","))
        }
    }.joinToString("|")

    fun parsePlan(raw: String): WorkoutPlan? = runCatching {
        val fields = raw.split('|')
        val headerSize = when (fields.first()) {
            FIRST_VERSION -> FIRST_VERSION_HEADER_SIZE
            POSTPONE_VERSION -> FIRST_VERSION_HEADER_SIZE + 1
            CURRENT_VERSION -> FIRST_VERSION_HEADER_SIZE + 4
            else -> return null
        }
        require(fields.size >= headerSize)
        val scheduleMode = PlanScheduleMode.valueOf(fields[5])
        val startDateIso = decode(fields[6])
        if (scheduleMode == PlanScheduleMode.ROLLING_CYCLE || startDateIso.isNotEmpty()) LocalDate.parse(startDateIso)
        val extended = fields.first() == CURRENT_VERSION
        val postponed = if (fields.first() != FIRST_VERSION && fields[8].isNotEmpty()) {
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
            followProgress = extended && fields[9].toBooleanStrict(),
            progressSinceIso = if (extended && fields[10].isNotEmpty()) fields[10].also(LocalDate::parse) else null,
            adjustments = if (extended && fields[11].isNotEmpty()) {
                fields[11].split(';').map { change ->
                    val parts = change.split(',')
                    require(parts.size == 3 && LocalDate.parse(parts[0]) < LocalDate.parse(parts[1]))
                    WorkoutAdjustment(parts[0], parts[1], parts[2].takeUnless { it == "~" }?.toInt())
                }
            } else emptyList(),
        )
    }.getOrNull()

    private fun resolveDay(
        date: LocalDate,
        today: LocalDate,
        slot: WorkoutPlanSlot?,
        isPostponed: Boolean,
        completed: Boolean,
    ): ResolvedScheduleDay {
        val dateIso = date.toString()
        val templateId = slot?.templateId?.takeUnless { isPostponed }
        val isToday = date == today
        val status = when {
            isPostponed -> if (isToday) ScheduleDayStatus.TODAY_REST else ScheduleDayStatus.REST
            completed -> ScheduleDayStatus.COMPLETED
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
            slotKey = slot?.dayKey,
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
