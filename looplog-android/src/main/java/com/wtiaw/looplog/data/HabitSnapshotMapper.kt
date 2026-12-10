package com.wtiaw.looplog.data

import com.wtiaw.looplog.data.ext.HabitEntryLogEntity
import com.wtiaw.looplog.data.ext.HabitMetaExtEntity
import com.wtiaw.looplog.data.ext.HabitWorkoutLinkEntity
import com.wtiaw.looplog.data.ext.MedSlotWithItems
import com.wtiaw.looplog.data.uhabits.mapEntryToCellStatus
import com.wtiaw.looplog.data.uhabits.toLoopLocalDate
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import com.wtiaw.looplog.workoutcore.bridge.MedScheduleSlot
import com.wtiaw.looplog.workoutcore.bridge.MedSlotItem
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope
import com.wtiaw.looplog.workoutcore.workout.BuiltInTemplateSeeds
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import org.isoron.uhabits.core.models.Entry
import org.isoron.uhabits.core.models.Habit
import org.isoron.uhabits.core.models.NumericalHabitType

internal val defaultWaterSteps = listOf(200, 300, 500)
internal val defaultWorkoutRotation = BuiltInTemplateSeeds.templates.map { it.id }
private val builtInTemplateNames = BuiltInTemplateSeeds.templates.associate { it.id to it.name }
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

internal data class HabitExtensions(
    val meta: Map<Long, HabitMetaExtEntity>,
    val medSlots: List<MedSlotWithItems>,
    val todayLogs: Map<Long, List<HabitEntryLogEntity>>,
    val workoutLinks: Map<Long, HabitWorkoutLinkEntity>,
    val templateNames: Map<String, String>,
    val completedSessions: List<WorkoutSession>,
)

internal fun buildHabitsSnapshot(
    habits: List<Habit>,
    extensions: HabitExtensions,
    today: LocalDate,
    windowEndDate: LocalDate,
    now: ZonedDateTime,
): HabitsDataSnapshot {
    val dates = (4L downTo 0L).map { windowEndDate.minusDays(it) }
    val matrix = mutableListOf<MatrixHabitData>()
    val pinned = mutableListOf<PinnedNumericalData>()
    var water: WaterWidgetData? = null
    var med: MedWidgetData? = null

    for (habit in habits) {
        val id = checkNotNull(habit.id)
        val meta = extensions.meta[id]
        val preset = meta?.presetType ?: if (habit.isNumerical) {
            HabitPresetType.STANDARD_NUM
        } else {
            HabitPresetType.STANDARD_BOOL
        }
        val logs = extensions.todayLogs[id].orEmpty()
        when (preset) {
            HabitPresetType.HYDRATION -> {
                val steps = parseQuickStepsCsv(meta?.quickStepsCsv).map { it.roundToInt() }
                water = WaterWidgetData(
                    habitId = id,
                    todayMl = habit.valueOn(today).roundToInt(),
                    targetMl = habit.targetValue.roundToInt(),
                    steps = steps.ifEmpty { defaultWaterSteps },
                    todayLogs = logs.map { WaterLogItem(it.id, it.amount.roundToInt(), it.actualLoggedAtMs) },
                )
            }
            HabitPresetType.MEDICATION -> {
                val logsBySlot = logs.associateBy(HabitEntryLogEntity::slotId)
                val slots = extensions.medSlots.filter { it.slot.habitId == id && it.slot.enabled }
                med = MedWidgetData(
                    habitId = id,
                    slots = slots.map { relation ->
                        val slot = relation.toDomain()
                        val log = logsBySlot[slot.id]
                        val plan = LocalTime.of(slot.hour, slot.minute)
                        val actual = log?.let { Instant.ofEpochMilli(it.actualLoggedAtMs).atZone(now.zone) }
                        MedSlotStatus(
                            slotId = slot.id,
                            planTime = plan.format(timeFormat),
                            hour = slot.hour,
                            minute = slot.minute,
                            sceneTag = slot.sceneTag,
                            itemsSummary = slot.items.summary(),
                            items = slot.items,
                            done = log != null,
                            actualTime = actual?.format(timeFormat),
                            isDue = log == null && !now.toLocalDateTime().isBefore(today.atTime(plan)),
                        )
                    },
                    courseEndDateIso = meta?.courseEndDateIso,
                )
            }
            else -> {
                if (habit.isNumerical && meta?.pinHomeCard == true) {
                    pinned += PinnedNumericalData(
                        habitId = id,
                        name = habit.name,
                        unit = habit.unit,
                        todayVal = habit.valueOn(today),
                        targetVal = habit.targetValue,
                        direction = habit.targetType.toTargetDirection(),
                        step = parseQuickStepsCsv(meta.quickStepsCsv).firstOrNull() ?: 1.0,
                    )
                }
                val link = extensions.workoutLinks[id]
                val todayDone = habit.statusOn(today, today) == HabitCellStatus.DONE
                matrix += MatrixHabitData(
                    habitId = id,
                    name = habit.name,
                    meta = habit.matrixSubtitle(link),
                    presetType = preset,
                    colorIndex = habit.color.paletteIndex,
                    cellStates = dates.associateWith { habit.statusOn(it, today) },
                    todayDone = todayDone,
                    recommendedTemplateName = if (todayDone) null else extensions.recommendedName(link),
                    freqNum = habit.frequency.numerator,
                    freqDen = habit.frequency.denominator,
                    reminderCopy = habit.question,
                    unit = habit.unit,
                    targetValue = habit.targetValue,
                    targetDirection = habit.targetType.toTargetDirection(),
                    quickStep = parseQuickStepsCsv(meta?.quickStepsCsv).firstOrNull() ?: 1.0,
                    pinHomeCard = meta?.pinHomeCard == true,
                    workoutWeeklyTarget = link?.weeklyTarget ?: 3,
                    workoutTriggerScope = link?.triggerScope ?: WorkoutTriggerScope.ANY_WORKOUT,
                    workoutRotateTemplates = link?.rotationTemplateIdsCsv?.isNotBlank() ?: true,
                )
            }
        }
    }
    return HabitsDataSnapshot(water, med, pinned, matrix)
}

private fun Habit.valueOn(date: LocalDate): Double {
    val entry = computedEntries.get(toLoopLocalDate(date))
    return if (entry.value == Entry.SKIP) 0.0 else entry.value.coerceAtLeast(0) / 1000.0
}

private fun Habit.statusOn(date: LocalDate, today: LocalDate): HabitCellStatus {
    val entry = computedEntries.get(toLoopLocalDate(date))
    return when {
        !isNumerical -> mapEntryToCellStatus(entry, date == today)
        entry.value == Entry.SKIP -> HabitCellStatus.REST
        entry.completed -> HabitCellStatus.DONE
        date == today -> HabitCellStatus.TODAY_TODO
        else -> HabitCellStatus.MISSED
    }
}

private fun Habit.matrixSubtitle(link: HabitWorkoutLinkEntity?): String {
    if (link != null) return "每周 ${link.weeklyTarget} 次"
    if (isNumerical) {
        val direction = if (targetType == NumericalHabitType.AT_MOST) "不超过" else "至少"
        val target = targetValue.toString().removeSuffix(".0")
        return "$direction $target $unit".trimEnd()
    }
    return when (frequency.denominator) {
        1 -> "每天"
        7 -> "每周 ${frequency.numerator} 次"
        else -> "每 ${frequency.denominator} 天 ${frequency.numerator} 次"
    }
}

private fun HabitExtensions.recommendedName(link: HabitWorkoutLinkEntity?): String? {
    if (link == null) return null
    val rotation = link.rotationTemplateIdsCsv.split(',').map(String::trim).filter(String::isNotEmpty)
    val id = WorkoutLogic.recommendNextTemplate(rotation, completedSessions) ?: link.templateId ?: return null
    return templateNames[id] ?: builtInTemplateNames[id]
}

internal fun MedSlotWithItems.toDomain(): MedScheduleSlot = MedScheduleSlot(
    id = slot.id,
    habitId = slot.habitId,
    hour = slot.hour,
    minute = slot.minute,
    sceneTag = slot.sceneTag,
    enabled = slot.enabled,
    items = items.sortedBy { it.sortOrder }.map {
        MedSlotItem(it.id, it.slotId, it.medName, it.doseText)
    },
)

internal fun List<MedSlotItem>.summary(): String =
    joinToString(" + ") { item ->
        val name = item.medName.trim()
        val dose = item.doseText.trim()
        if (dose.isNotEmpty()) "$name × $dose" else name
    }

internal fun HabitTargetDirection.toLoopTarget() = when (this) {
    HabitTargetDirection.AT_LEAST -> NumericalHabitType.AT_LEAST
    HabitTargetDirection.AT_MOST -> NumericalHabitType.AT_MOST
}

private fun NumericalHabitType.toTargetDirection() = when (this) {
    NumericalHabitType.AT_LEAST -> HabitTargetDirection.AT_LEAST
    NumericalHabitType.AT_MOST -> HabitTargetDirection.AT_MOST
}
