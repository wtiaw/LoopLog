package com.wtiaw.looplog.ui.train

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wtiaw.looplog.data.WorkoutHubSnapshot
import com.wtiaw.looplog.data.WorkoutRepository
import com.wtiaw.looplog.service.RestTimerState
import com.wtiaw.looplog.service.WorkoutRestTimerService
import com.wtiaw.looplog.workoutcore.workout.Exercise
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrainViewModel(
    private val appContext: Context,
    private val workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val _isLiveOverlayOpen = MutableStateFlow(false)
    val isLiveOverlayOpen: StateFlow<Boolean> = _isLiveOverlayOpen.asStateFlow()

    private val snapshotFlow: StateFlow<WorkoutHubSnapshot?> = workoutRepository
        .observeWorkoutHubSnapshot()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private val secondTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val hubUiState: StateFlow<TrainHubUiState> = combine(
        snapshotFlow,
        secondTicker,
    ) { snapshot, nowMs ->
        mapHubState(snapshot, nowMs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrainHubUiState(
            todayDateText = formatTrainTodayDate(LocalDate.now()),
            exercises = DefaultExerciseLibraryItems,
        ),
    )

    val liveUiState: StateFlow<LiveWorkoutUiState?> = combine(
        snapshotFlow,
        secondTicker,
        WorkoutRestTimerService.state,
    ) { snapshot, nowMs, timerState ->
        val active = snapshot?.activeSession ?: return@combine null
        mapLiveState(
            session = active,
            exercises = snapshot.exercises,
            completedHistory = snapshot.recentCompletedSessions,
            nowMs = nowMs,
            restTimer = timerState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    init {
        viewModelScope.launch {
            runCatching { workoutRepository.ensureWorkoutSeedsIfEmpty() }
        }
    }

    fun startFreeWorkout(onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { workoutRepository.startFreeSession("自由训练") }
                .onSuccess { _isLiveOverlayOpen.value = true }
                .onFailure { onMessage("开启自由训练失败：${it.message}") }
        }
    }

    fun startTemplate(templateId: String, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { workoutRepository.startSessionFromTemplate(templateId) }
                .onSuccess { _isLiveOverlayOpen.value = true }
                .onFailure { onMessage("开启模板训练失败：${it.message}") }
        }
    }

    fun startRecommendedOrNamedTemplate(nameHint: String?, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.ensureWorkoutSeedsIfEmpty()
                val snapshot = snapshotFlow.value
                val targetId = snapshot?.let { snap ->
                    val byName = nameHint?.takeIf { it.isNotBlank() }?.let { hint ->
                        snap.templates.firstOrNull { it.name.contains(hint) || hint.contains(it.name) }?.id
                    }
                    byName ?: snap.recommendedTemplateId ?: snap.templates.firstOrNull()?.id
                }
                if (targetId != null) {
                    workoutRepository.startSessionFromTemplate(targetId)
                } else {
                    workoutRepository.startFreeSession(nameHint?.ifBlank { "自由训练" } ?: "自由训练")
                }
            }.onSuccess {
                _isLiveOverlayOpen.value = true
            }.onFailure {
                onMessage("无法开始训练：${it.message}")
            }
        }
    }

    fun openActiveWorkout() {
        if (snapshotFlow.value?.activeSession != null) {
            _isLiveOverlayOpen.value = true
        }
    }

    fun collapseLiveWorkout() {
        _isLiveOverlayOpen.value = false
    }

    fun updateSet(
        setId: String,
        weightKg: Double,
        reps: Int,
        completed: Boolean,
        triggerRestSec: Int?,
        exerciseName: String,
        onMessage: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.updateSet(setId, weightKg, reps, completed)
            }.onSuccess {
                if (completed && triggerRestSec != null && triggerRestSec > 0) {
                    WorkoutRestTimerService.startTimer(appContext, triggerRestSec, exerciseName)
                }
            }.onFailure {
                onMessage("更新组记录失败：${it.message}")
            }
        }
    }

    fun addSet(sessionExerciseId: String, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { workoutRepository.addSet(sessionExerciseId) }
                .onFailure { onMessage("添加组失败：${it.message}") }
        }
    }

    fun addExercise(exerciseId: String, onMessage: (String) -> Unit = {}) {
        val activeId = snapshotFlow.value?.activeSession?.id ?: return
        viewModelScope.launch {
            runCatching { workoutRepository.addExerciseToSession(activeId, exerciseId) }
                .onFailure { onMessage("添加动作失败：${it.message}") }
        }
    }

    fun adjustRest(deltaSec: Int) {
        WorkoutRestTimerService.adjustTimer(appContext, deltaSec)
    }

    fun skipRest() {
        WorkoutRestTimerService.stopTimer(appContext)
    }

    fun finishWorkout(saveAsTemplateName: String?, onMessage: (String) -> Unit) {
        val activeId = snapshotFlow.value?.activeSession?.id ?: return
        viewModelScope.launch {
            runCatching {
                workoutRepository.finishSession(activeId, saveAsTemplateName)
            }.onSuccess { result ->
                WorkoutRestTimerService.stopTimer(appContext)
                _isLiveOverlayOpen.value = false
                val volText = formatVolumeKg(result.totalVolumeKg)
                val autoMsg = if (result.autoCheckedHabitIds.isNotEmpty()) {
                    " · 已同步习惯打卡 ✓"
                } else {
                    ""
                }
                val tplMsg = if (result.savedTemplateId != null) " · 已存为模板" else ""
                onMessage("完成训练：${result.completedSetCount} 组 · $volText$autoMsg$tplMsg")
            }.onFailure {
                onMessage("结算训练失败：${it.message}")
            }
        }
    }

    fun discardWorkout(onMessage: (String) -> Unit) {
        val activeId = snapshotFlow.value?.activeSession?.id ?: return
        viewModelScope.launch {
            runCatching {
                workoutRepository.discardSession(activeId)
            }.onSuccess {
                WorkoutRestTimerService.stopTimer(appContext)
                _isLiveOverlayOpen.value = false
                onMessage("已放弃本次训练")
            }.onFailure {
                onMessage("放弃训练失败：${it.message}")
            }
        }
    }

    fun createTemplate(
        name: String,
        splitShort: String,
        exerciseIds: List<String>,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.createTemplate(name, splitShort, exerciseIds)
            }.onSuccess {
                onMessage("已新建模板「$name」")
            }.onFailure {
                onMessage("新建模板失败：${it.message}")
            }
        }
    }

    fun importStarterTemplates(onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { workoutRepository.importBuiltInTemplates() }
                .onSuccess { added ->
                    if (added > 0) onMessage("已导入 $added 套推/拉/腿模板")
                    else onMessage("推荐模板已存在")
                }
                .onFailure { onMessage("导入模板失败：${it.message}") }
        }
    }

    fun updateTemplate(
        templateId: String,
        name: String,
        splitShort: String,
        exerciseIds: List<String>,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.updateTemplate(templateId, name, splitShort, exerciseIds)
            }.onSuccess {
                onMessage("已更新模板「$name」")
            }.onFailure {
                onMessage("更新模板失败：${it.message}")
            }
        }
    }

    fun deleteTemplate(templateId: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { workoutRepository.deleteTemplate(templateId) }
                .onSuccess { onMessage("已删除该模板") }
                .onFailure { onMessage("删除模板失败：${it.message}") }
        }
    }

    fun createCustomExercise(
        name: String,
        muscleGroup: MuscleGroup,
        restSec: Int,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.createCustomExercise(name, muscleGroup, restSec)
            }.onSuccess {
                onMessage("已添加动作「$name」")
            }.onFailure {
                onMessage("添加动作失败：${it.message}")
            }
        }
    }

    private fun mapHubState(snapshot: WorkoutHubSnapshot?, nowMs: Long): TrainHubUiState {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        if (snapshot == null) {
            return TrainHubUiState(
                todayDateText = formatTrainTodayDate(today),
                exercises = DefaultExerciseLibraryItems,
            )
        }
        val exerciseById = snapshot.exercises.associateBy(Exercise::id)
        val active = snapshot.activeSession
        val activeElapsed = active?.let {
            ((nowMs - it.startedAtEpochMs).coerceAtLeast(0L) / 1_000L).toInt()
        } ?: 0

        val recoveryOrder = listOf(
            MuscleGroup.CHEST,
            MuscleGroup.BACK,
            MuscleGroup.LEGS,
            MuscleGroup.SHOULDERS,
            MuscleGroup.ARMS,
            MuscleGroup.CORE,
        )
        val recoveryChips = recoveryOrder.map { group ->
            val status = snapshot.muscleRecovery[group] ?: MuscleRecoveryStatus.READY
            val label = when (status) {
                MuscleRecoveryStatus.READY -> "已恢复"
                MuscleRecoveryStatus.RECOVERING -> "恢复中"
                MuscleRecoveryStatus.RECENT -> "刚练过"
            }
            MuscleRecoveryChipUi(
                muscleLabel = group.toMuscleLabel(),
                statusText = label,
                status = status,
            )
        }

        val templatesUi = snapshot.templates.map { tpl ->
            val names = tpl.exercises.mapNotNull { exerciseById[it.exerciseId]?.name }
            val summary = when {
                names.isEmpty() -> "暂无动作"
                names.size <= 3 -> names.joinToString(" · ")
                else -> "${names.take(3).joinToString(" · ")} 等${names.size}项"
            }
            val avgRestSec = tpl.exercises.firstOrNull()?.restSec ?: 90
            TrainTemplateUi(
                id = tpl.id,
                name = tpl.name,
                splitShort = tpl.splitShort,
                exerciseSummary = summary,
                exerciseCount = tpl.exercises.size,
                exerciseIds = tpl.exercises.sortedBy { it.sortOrder }.map { it.exerciseId },
                lastUsedText = formatRelativeDays(tpl.lastUsedAtEpochMs, today, zone),
                restText = WorkoutLogic.formatRestDuration(avgRestSec),
                isRecommended = tpl.id == snapshot.recommendedTemplateId,
            )
        }

        val recentUi = snapshot.recentCompletedSessions.map { session ->
            val stats = snapshot.recentSessionStats[session.id]
            val finishedMs = session.finishedAtEpochMs ?: session.startedAtEpochMs
            val date = Instant.ofEpochMilli(finishedMs).atZone(zone).toLocalDate()
            val durationMin = ((finishedMs - session.startedAtEpochMs).coerceAtLeast(60_000L) / 60_000L).toInt()
            val breakdown = session.exercises.map { ex ->
                val exName = exerciseById[ex.exerciseId]?.name ?: ex.exerciseId
                val doneSets = ex.sets.filter { it.completed }
                val best = doneSets.maxByOrNull { it.weightKg * it.reps } ?: ex.sets.firstOrNull()
                if (best != null && best.reps > 0) {
                    "$exName · ${doneSets.size}组 · ${formatWeightCompact(best.weightKg)}×${best.reps}"
                } else {
                    "$exName · ${doneSets.size}/${ex.sets.size}组"
                }
            }
            RecentWorkoutUi(
                sessionId = session.id,
                dateText = "${date.monthValue}/${date.dayOfMonth}",
                splitShort = session.splitShort,
                title = session.title,
                exerciseCount = session.exercises.size,
                completedSets = stats?.completedSetCount ?: session.exercises.sumOf { e -> e.sets.count { it.completed } },
                totalVolumeKg = stats?.totalVolumeKg ?: WorkoutLogic.calculateSessionVolumeKg(session),
                durationText = "${durationMin}分钟",
                exerciseBreakdown = breakdown,
            )
        }

        val exercisesUi = snapshot.exercises.map { ex ->
            ExerciseItemUi(
                id = ex.id,
                name = ex.name,
                muscleGroup = ex.muscleGroup,
                muscleLabel = ex.muscleGroup.toMuscleLabel(),
                restSec = ex.defaultRestSec,
                isCustom = ex.isCustom,
            )
        }

        return TrainHubUiState(
            todayDateText = formatTrainTodayDate(today),
            activeSessionTitle = active?.title,
            activeElapsedSec = activeElapsed,
            weeklyWorkoutCount = snapshot.weeklyWorkoutCount,
            weeklyVolumeTons = snapshot.weeklyTotalVolumeKg / 1000.0,
            recoveryChips = recoveryChips,
            templates = templatesUi,
            recentWorkouts = recentUi,
            exercises = exercisesUi,
        )
    }

    private fun mapLiveState(
        session: WorkoutSession,
        exercises: List<Exercise>,
        completedHistory: List<WorkoutSession>,
        nowMs: Long,
        restTimer: RestTimerState,
    ): LiveWorkoutUiState {
        val exerciseById = exercises.associateBy(Exercise::id)
        val elapsedSec = ((nowMs - session.startedAtEpochMs).coerceAtLeast(0L) / 1_000L).toInt()
        val liveExercises = session.exercises.sortedBy { it.sortOrder }.map { ex ->
            val def = exerciseById[ex.exerciseId]
            val prevSets = WorkoutLogic.prefillFromLastSession(ex.exerciseId, completedHistory)
            val setsUi = ex.sets.sortedBy { it.setIndex }.map { set ->
                val prior = prevSets.getOrNull(set.setIndex)
                val prevText = if (prior != null && (prior.weightKg > 0 || prior.reps > 0)) {
                    "${formatWeightCompact(prior.weightKg)}×${prior.reps}"
                } else {
                    "--"
                }
                LiveSetUi(
                    id = set.id,
                    setIndex = set.setIndex + 1,
                    prevText = prevText,
                    weightText = if (set.weightKg > 0.0) formatWeightCompact(set.weightKg) else "",
                    repsText = if (set.reps > 0) set.reps.toString() else "",
                    completed = set.completed,
                )
            }
            LiveExerciseUi(
                sessionExerciseId = ex.id,
                exerciseId = ex.exerciseId,
                name = def?.name ?: ex.exerciseId,
                muscleLabel = (ex.muscleGroup ?: def?.muscleGroup ?: MuscleGroup.CHEST).toMuscleLabel(),
                restSec = def?.defaultRestSec ?: 90,
                sets = setsUi,
            )
        }

        return LiveWorkoutUiState(
            sessionId = session.id,
            title = session.title,
            splitShort = session.splitShort,
            elapsedSec = elapsedSec,
            exercises = liveExercises,
            restTimer = RestTimerUi(
                isRunning = restTimer.isRunning,
                remainingSec = restTimer.remainingSec,
                totalSec = restTimer.totalSec,
                exerciseName = restTimer.exerciseName,
            ),
            linkedHabitName = "力量训练",
            isFreeWorkout = session.templateId == null,
        )
    }

    private fun formatRelativeDays(lastUsedMs: Long?, today: LocalDate, zone: ZoneId): String {
        if (lastUsedMs == null) return "未练过"
        val date = Instant.ofEpochMilli(lastUsedMs).atZone(zone).toLocalDate()
        val diff = ChronoUnit.DAYS.between(date, today)
        return when {
            diff <= 0L -> "今天练过"
            diff == 1L -> "昨天练过"
            diff <= 30L -> "${diff}天前"
            else -> "${date.monthValue}/${date.dayOfMonth}"
        }
    }

    private fun formatWeightCompact(kg: Double): String {
        val rounded = (kg * 10.0).roundToLong()
        return if (rounded % 10L == 0L) (rounded / 10L).toString() else "${rounded / 10L}.${abs(rounded % 10L)}"
    }

    private fun formatVolumeKg(kg: Double): String = if (kg >= 1000.0) {
        val tenths = (kg / 100.0).roundToInt()
        "${tenths / 10}.${tenths % 10} t"
    } else {
        "${kg.roundToInt()} kg"
    }

    private fun formatTrainTodayDate(date: LocalDate): String {
        val weekday = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }
        return "${date.monthValue}月${date.dayOfMonth}日 · $weekday"
    }

    class Factory(
        private val appContext: Context,
        private val workoutRepository: WorkoutRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrainViewModel(appContext, workoutRepository) as T
    }
}
