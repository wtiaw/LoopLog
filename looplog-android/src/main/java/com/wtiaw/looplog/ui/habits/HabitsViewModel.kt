package com.wtiaw.looplog.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.HabitCellStatus
import com.wtiaw.looplog.data.HabitSystemRepository
import com.wtiaw.looplog.data.HabitsDataSnapshot
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.designsystem.LoopCheckState
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class HabitsViewModel(
    private val repository: HabitSystemRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val todayDate: LocalDate get() = LocalDate.now(zoneId)
    private val windowEndDateFlow = MutableStateFlow(todayDate)

    val uiState: StateFlow<HabitsScreenUiState> = combine(
        windowEndDateFlow,
        preferencesRepository.settingsFlow,
    ) { endDate, settings ->
        endDate to settings
    }.flatMapLatest { (endDate, settings) ->
        val today = todayDate
        val clampedEnd = if (endDate.isAfter(today)) today else endDate
        combine(
            repository.observeHabitsSnapshot(today = today, windowEndDate = clampedEnd),
            MutableStateFlow(Triple(today, clampedEnd, settings)),
        ) { snapshot, (t, end, cfg) ->
            mapSnapshotToUiState(snapshot, t, end, cfg)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyUiState(todayDate),
    )

    fun addWater(ml: Int, onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.addWater(ml, todayDate) }
                .onFailure { onResult(it.message ?: "记录饮水失败") }
        }
    }

    fun undoWater(onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.undoLastWater(todayDate) }
                .onFailure { onResult(it.message ?: "撤销失败") }
        }
    }

    fun deleteWaterLog(logId: String, onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.deleteWaterLog(logId, todayDate) }
                .onFailure { onResult(it.message ?: "删除记录失败") }
        }
    }

    fun toggleMedSlot(slotId: String, onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.toggleMedSlot(slotId, todayDate) }
                .onFailure { onResult(it.message ?: "更新用药状态失败") }
        }
    }

    fun deleteMedSlot(slotId: String, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.deleteMedSlot(slotId, todayDate) }
                .onSuccess { onMessage("已删除该用药时段") }
                .onFailure { onMessage("删除时段失败：${it.message}") }
        }
    }

    fun deleteHabit(habitId: Long, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.deleteHabit(habitId) }
                .onSuccess { onMessage("已删除该项") }
                .onFailure { onMessage("删除失败：${it.message}") }
        }
    }

    fun bumpNumerical(habitId: Long, delta: Double, onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.bumpPinnedNumerical(habitId, delta, todayDate) }
                .onFailure { onResult(it.message ?: "更新数值失败") }
        }
    }

    fun shiftWindow(deltaDays: Int) {
        val today = todayDate
        val next = windowEndDateFlow.value.plusDays(deltaDays.toLong())
        windowEndDateFlow.value = if (next.isAfter(today)) today else next
    }

    fun resetWindowToToday() {
        windowEndDateFlow.value = todayDate
    }

    fun toggleHabitDay(habitId: Long, date: LocalDate, onResult: (String?) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.toggleMatrixDay(habitId, date) }
                .onFailure { onResult(it.message ?: "打卡更新失败") }
        }
    }

    fun createOrUpdateHabit(payload: CreateHabitPayload, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            var isEdit = false
            val result = runCatching {
                when (payload) {
                    is CreateHabitPayload.CreateBoolHabit -> {
                        if (payload.editingHabitId != null) {
                            isEdit = true
                            repository.updateBasicHabit(
                                habitId = payload.editingHabitId,
                                name = payload.name.trim(),
                                freqNum = payload.freqNum,
                                freqDen = payload.freqDen,
                                reminderCopy = payload.reminderCopy.trim(),
                            )
                        } else {
                            repository.createBooleanHabit(
                                name = payload.name.trim(),
                                freqNum = payload.freqNum,
                                freqDen = payload.freqDen,
                                customReminderCopy = payload.reminderCopy.trim().ifEmpty { null },
                            )
                        }
                    }
                    is CreateHabitPayload.CreateNumHabit -> {
                        if (payload.editingHabitId != null) {
                            isEdit = true
                            repository.updateBasicHabit(
                                habitId = payload.editingHabitId,
                                name = payload.name.trim(),
                                unit = payload.unit.trim().ifEmpty { "次" },
                                targetValue = payload.target,
                                targetType = payload.direction,
                                pinHomeCard = payload.pinHomeCard,
                                quickStep = payload.quickStep,
                            )
                        } else {
                            repository.createNumericalHabit(
                                name = payload.name.trim(),
                                unit = payload.unit.trim().ifEmpty { "次" },
                                targetValue = payload.target,
                                targetType = payload.direction,
                                pinHomeCard = payload.pinHomeCard,
                                quickStep = payload.quickStep,
                            )
                        }
                    }
                    is CreateHabitPayload.SaveWaterWidget -> {
                        repository.saveOrUpdateWaterWidget(
                            targetMl = payload.targetMl,
                            steps = payload.steps,
                        )
                    }
                    is CreateHabitPayload.AddMedSlot -> {
                        isEdit = payload.editingSlotId != null
                        val courseEnd = payload.preserveCourseEndDateIso ?: payload.courseDays
                            ?.takeIf { it > 0 }
                            ?.let { days -> todayDate.plusDays((days - 1).toLong()).toString() }
                        repository.addOrUpdateMedSlot(
                            hour = payload.hour,
                            minute = payload.minute,
                            sceneTag = payload.sceneTag,
                            items = payload.items.map { it.name to it.amount },
                            courseEndDateIso = courseEnd,
                            slotId = payload.editingSlotId,
                        )
                    }
                    is CreateHabitPayload.SaveWorkoutLink -> {
                        repository.saveOrUpdateWorkoutLink(
                            weeklyTarget = payload.weeklyTarget,
                            triggerScope = payload.triggerScope,
                            templateId = if (payload.triggerScope == WorkoutTriggerScope.SPECIFIC_TEMPLATE) "push" else null,
                            rotate = payload.rotateTemplates,
                        )
                    }
                }
            }
            result.onSuccess { onMessage(if (isEdit) "已保存修改" else "已保存") }
                .onFailure { onMessage(it.message ?: "保存失败") }
        }
    }

    fun importLoopDatabase(sourceFile: File, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.importLoopDatabase(sourceFile) }
                .onSuccess { onResult(true, "已成功导入原版 Loop (.db) 数据") }
                .onFailure { onResult(false, "导入失败：${it.message ?: "文件格式不兼容"}") }
        }
    }

    fun exportLoopDatabase(destFile: File, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.exportLoopDatabase(destFile) }
                .onSuccess { onResult(true, "已导出 Loop 兼容备份 (.db)") }
                .onFailure { onResult(false, "导出失败：${it.message ?: "写入失败"}") }
        }
    }

    private fun mapSnapshotToUiState(
        snapshot: HabitsDataSnapshot,
        today: LocalDate,
        windowEndDate: LocalDate,
        settings: AppUserSettings,
    ): HabitsScreenUiState {
        val dates = (4L downTo 0L).map { offset -> windowEndDate.minusDays(offset) }
        val dateLabels = dates.map { d ->
            if (d == today) "今" else "${d.monthValue}/${d.dayOfMonth}"
        }

        val waterCard = snapshot.waterWidget?.let { w ->
            WaterCardUi(
                habitId = w.habitId,
                todayMl = w.todayMl,
                targetMl = w.targetMl,
                steps = w.steps.ifEmpty { listOf(200, 300, 500) },
                logs = w.todayLogs.map { log ->
                    WaterLogUi(
                        id = log.id,
                        timeText = Instant.ofEpochMilli(log.actualLoggedAtMs)
                            .atZone(zoneId)
                            .toLocalTime()
                            .format(timeFormatter),
                        ml = log.amountMl,
                    )
                },
            )
        }

        val medCard = snapshot.medWidget?.let { m ->
            MedCardUi(
                habitId = m.habitId,
                courseEndDateIso = m.courseEndDateIso,
                slots = m.slots.map { slot ->
                    MedSlotUi(
                        id = slot.slotId,
                        planTime = slot.planTime,
                        hour = slot.hour,
                        minute = slot.minute,
                        sceneTag = slot.sceneTag,
                        sceneLabel = slot.sceneTag.toDisplayLabel(),
                        itemsSummary = slot.itemsSummary,
                        items = slot.items.map { MedItemInput(it.medName, it.doseText) },
                        done = slot.done,
                        actualTime = slot.actualTime,
                        isDue = slot.isDue,
                    )
                },
            )
        }

        val pinned = snapshot.pinnedNumericalHabits.map { p ->
            PinnedNumericalUi(
                habitId = p.habitId,
                name = p.name,
                unit = p.unit,
                todayValue = p.todayVal,
                targetValue = p.targetVal,
                direction = p.direction,
                step = p.step,
            )
        }

        val matrix = snapshot.matrixHabits.map { h ->
            MatrixHabitUi(
                habitId = h.habitId,
                name = h.name,
                meta = h.meta,
                presetType = h.presetType,
                accentColorHex = when (h.presetType) {
                    HabitPresetType.WORKOUT_LINK -> 0xFFE8835CL
                    HabitPresetType.STANDARD_NUM -> 0xFFD99B4EL
                    else -> null
                },
                cellStates = dates.map { d ->
                    val status = h.cellStates[d] ?: if (d == today) HabitCellStatus.TODAY_TODO else HabitCellStatus.MISSED
                    status.toLoopCheckState()
                },
                todayDone = h.todayDone,
                recommendedTemplateName = h.recommendedTemplateName,
                freqNum = h.freqNum,
                freqDen = h.freqDen,
                reminderCopy = h.reminderCopy,
                unit = h.unit,
                targetValue = h.targetValue,
                targetDirection = h.targetDirection,
                quickStep = h.quickStep,
                pinHomeCard = h.pinHomeCard,
                workoutWeeklyTarget = h.workoutWeeklyTarget,
                workoutTriggerScope = h.workoutTriggerScope,
                workoutRotateTemplates = h.workoutRotateTemplates,
            )
        }

        return HabitsScreenUiState(
            todayDate = today,
            windowEndDate = windowEndDate,
            dateLabels = dateLabels,
            dates = dates,
            trainEnabled = settings.modules.trainEnabled,
            userWeightKg = settings.profileTargetWeightKg.toDouble(),
            waterCard = waterCard,
            medCard = medCard,
            pinnedNumericals = pinned,
            matrixHabits = matrix,
            hasWaterWidget = snapshot.hasWaterWidget,
            hasMedWidget = snapshot.hasMedWidget,
            hasWorkoutLink = snapshot.hasWorkoutLink,
        )
    }

    private fun HabitCellStatus.toLoopCheckState(): LoopCheckState = when (this) {
        HabitCellStatus.DONE -> LoopCheckState.DONE
        HabitCellStatus.TODAY_TODO -> LoopCheckState.TODAY_TODO
        HabitCellStatus.MISSED -> LoopCheckState.MISSED
        HabitCellStatus.REST -> LoopCheckState.REST
    }

    private fun emptyUiState(today: LocalDate): HabitsScreenUiState {
        val dates = (4L downTo 0L).map { today.minusDays(it) }
        return HabitsScreenUiState(
            todayDate = today,
            windowEndDate = today,
            dateLabels = dates.map { if (it == today) "今" else "${it.monthValue}/${it.dayOfMonth}" },
            dates = dates,
            trainEnabled = true,
            userWeightKg = 70.0,
            waterCard = null,
            medCard = null,
            pinnedNumericals = emptyList(),
            matrixHabits = emptyList(),
            hasWaterWidget = false,
            hasMedWidget = false,
            hasWorkoutLink = false,
        )
    }

    class Factory(
        private val repository: HabitSystemRepository,
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HabitsViewModel(repository, preferencesRepository) as T
        }
    }
}
