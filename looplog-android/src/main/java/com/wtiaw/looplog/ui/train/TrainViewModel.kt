package com.wtiaw.looplog.ui.train

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.data.WorkoutHubSnapshot
import com.wtiaw.looplog.data.WorkoutRepository
import com.wtiaw.looplog.service.RestTimerState
import com.wtiaw.looplog.service.WorkoutRestTimerService
import com.wtiaw.looplog.workoutcore.workout.Exercise
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
import com.wtiaw.looplog.workoutcore.workout.PrescribedSet
import com.wtiaw.looplog.workoutcore.workout.ProgressionScheme
import com.wtiaw.looplog.workoutcore.workout.TemplateExercise
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlan
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanBundle
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlanLogic
import com.wtiaw.looplog.workoutcore.workout.ActivePlanScheduleSnapshot
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import com.wtiaw.looplog.workoutcore.workout.WorkoutTemplate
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
    private val preferencesRepository: PreferencesRepository,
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

    private val settingsFlow: StateFlow<AppUserSettings> = preferencesRepository
        .settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppUserSettings(),
        )

    private val secondTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val hubUiState: StateFlow<TrainHubUiState> = combine(
        snapshotFlow,
        settingsFlow,
        secondTicker,
    ) { snapshot, settings, nowMs ->
        mapHubState(snapshot, settings.activeWorkoutPlanRaw, nowMs)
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
            snapshot = snapshot,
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

    fun replaceExercise(
        sessionExerciseId: String,
        newExerciseId: String,
        onMessage: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching { workoutRepository.replaceExerciseInSession(sessionExerciseId, newExerciseId) }
                .onFailure { onMessage("替换动作失败：${it.message}") }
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
        exercises: List<TemplateExerciseUi>,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.createTemplateWithExercises(
                    name = name,
                    splitShort = splitShort,
                    exercises = exercises.toDomainPrescriptions(),
                )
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
                    if (added > 0) onMessage("已导入 $added 套科学训练模板")
                    else onMessage("科学预设模板已存在")
                }
                .onFailure { onMessage("导入模板失败：${it.message}") }
        }
    }

    fun updateTemplate(
        templateId: String,
        name: String,
        splitShort: String,
        exercises: List<TemplateExerciseUi>,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.updateTemplateWithExercises(
                    templateId = templateId,
                    name = name,
                    splitShort = splitShort,
                    exercises = exercises.toDomainPrescriptions(),
                )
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

    fun activateBuiltInPlan(planId: String, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.activateBuiltInPlan(planId, LocalDate.now(), preferencesRepository)
            }.onSuccess { plan ->
                onMessage("已启用「${plan.name}」")
            }.onFailure {
                onMessage("启用计划失败：${it.message}")
            }
        }
    }

    fun saveGuidedPlan(bundle: BuiltInPlanBundle, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.saveGuidedPlan(bundle, preferencesRepository)
            }.onSuccess {
                onMessage("已启用「${bundle.plan.name}」")
            }.onFailure {
                onMessage("保存计划失败：${it.message}")
            }
        }
    }

    fun saveCustomPlan(plan: WorkoutPlan, onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.saveCustomPlan(plan, preferencesRepository)
            }.onSuccess {
                onMessage("已保存排期「${plan.name}」")
            }.onFailure {
                onMessage("保存排期失败：${it.message}")
            }
        }
    }

    private fun scheduleFor(plan: WorkoutPlan, today: LocalDate): ActivePlanScheduleSnapshot {
        val zone = ZoneId.systemDefault()
        val sessions = snapshotFlow.value?.recentCompletedSessions.orEmpty()
        val dates = sessions.mapTo(mutableSetOf()) { session ->
            val ts = session.finishedAtEpochMs ?: session.startedAtEpochMs
            Instant.ofEpochMilli(ts).atZone(zone).toLocalDate().toString()
        }
        val templates = sessions.groupBy(
            keySelector = { session ->
                val ts = session.finishedAtEpochMs ?: session.startedAtEpochMs
                Instant.ofEpochMilli(ts).atZone(zone).toLocalDate().toString()
            },
            valueTransform = { session: WorkoutSession -> session.templateId },
        ).mapValues { (_, ids) -> ids.toSet() }
        return WorkoutPlanLogic.resolveSchedule(plan, today.toString(), dates, templates)
    }

    private fun startMissedWorkout(today: LocalDate, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val updated = preferencesRepository.updateActiveWorkoutPlan { plan ->
                    WorkoutPlanLogic.adjustMissed(scheduleFor(plan, today), true)
                }
                val templateId = updated?.let { scheduleFor(it, today).todayDay.templateId }
                    ?: error("补练后没有可开启的训练模板")
                workoutRepository.startSessionFromTemplate(templateId)
            }.onSuccess {
                _isLiveOverlayOpen.value = true
                onMessage("已把漏练的一课安排到今天")
            }.onFailure {
                onMessage("补练失败：${it.message}")
            }
        }
    }

    fun adjustMissed(makeUp: Boolean, onMessage: (String) -> Unit = {}) {
        val today = LocalDate.now()
        if (makeUp) {
            startMissedWorkout(today, onMessage)
            return
        }
        viewModelScope.launch {
            runCatching {
                preferencesRepository.updateActiveWorkoutPlan { plan ->
                    WorkoutPlanLogic.adjustMissed(scheduleFor(plan, today), false)
                }
            }.onSuccess {
                onMessage("已跳过漏练的一课")
            }.onFailure {
                onMessage("跳过失败：${it.message}")
            }
        }
    }

    fun undoAdjustment(onMessage: (String) -> Unit = {}) {
        val today = LocalDate.now()
        viewModelScope.launch {
            runCatching {
                preferencesRepository.updateActiveWorkoutPlan { plan ->
                    WorkoutPlanLogic.undoAdjustment(plan, today.toString())
                }
            }.onSuccess {
                onMessage("已撤销今天的课表调整")
            }.onFailure {
                onMessage("撤销调整失败：${it.message}")
            }
        }
    }

    fun followProgress(enabled: Boolean, onMessage: (String) -> Unit = {}) {
        val today = LocalDate.now()
        viewModelScope.launch {
            runCatching {
                preferencesRepository.updateActiveWorkoutPlan { plan ->
                    WorkoutPlanLogic.followProgress(scheduleFor(plan, today), enabled)
                }
            }.onSuccess {
                onMessage(if (enabled) "已启用按训练进度" else "已关闭按训练进度")
            }.onFailure {
                onMessage("切换排期失败：${it.message}")
            }
        }
    }

    fun postponeToday(onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.postponeTodaySchedule(LocalDate.now(), preferencesRepository)
            }.onSuccess { updated ->
                if (updated != null) {
                    onMessage("已将今日训练顺延 1 天")
                }
            }.onFailure {
                onMessage("顺延失败：${it.message}")
            }
        }
    }

    fun undoPostponeToday(onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                workoutRepository.undoPostponeTodaySchedule(LocalDate.now(), preferencesRepository)
            }.onSuccess { updated ->
                if (updated != null) {
                    onMessage("已撤销今日顺延")
                }
            }.onFailure {
                onMessage("撤销顺延失败：${it.message}")
            }
        }
    }

    fun clearActivePlan(onMessage: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                preferencesRepository.setActiveWorkoutPlan(null)
            }.onSuccess {
                onMessage("已停用当前训练计划")
            }.onFailure {
                onMessage("停用计划失败：${it.message}")
            }
        }
    }

    private fun mapHubState(
        snapshot: WorkoutHubSnapshot?,
        activeWorkoutPlanRaw: String?,
        nowMs: Long,
    ): TrainHubUiState {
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
            val sortedItems = tpl.exercises.sortedBy { it.sortOrder }
            val recsForTemplate = snapshot.templateRecommendations[tpl.id].orEmpty()
            val templateExercisesUi = sortedItems.map { item ->
                val def = exerciseById[item.exerciseId]
                val rec = recsForTemplate[item.exerciseId]
                TemplateExerciseUi(
                    id = item.id,
                    exerciseId = item.exerciseId,
                    exerciseName = def?.name ?: item.exerciseId,
                    muscleLabel = (def?.muscleGroup ?: MuscleGroup.CHEST).toMuscleLabel(),
                    targetSets = item.targetSets,
                    targetWeightKg = item.targetWeightKg,
                    targetReps = item.targetReps,
                    targetRepMax = item.targetRepMax,
                    restSec = item.restSec,
                    progressionScheme = item.progressionScheme,
                    progressionStepKg = item.progressionStepKg,
                    targetPercent1Rm = item.targetPercent1Rm,
                    customSets = item.customSets.map { PrescribedSetUi(it.weightKg, it.reps) },
                    prescribedVolumeKg = WorkoutLogic.calculateExercisePrescribedVolumeKg(item),
                    summaryText = WorkoutLogic.formatPrescribedSummary(item),
                    recommendationHint = rec?.reasonText,
                )
            }
            val names = templateExercisesUi.map { it.exerciseName }
            val summary = when {
                names.isEmpty() -> "暂无动作"
                names.size <= 3 -> names.joinToString(" · ")
                else -> "${names.take(3).joinToString(" · ")} 等${names.size}项"
            }
            val avgRestSec = if (sortedItems.isNotEmpty()) {
                sortedItems.map { it.restSec }.average().roundToInt()
            } else {
                90
            }
            val primaryNonCustomScheme = sortedItems
                .asSequence()
                .map { it.progressionScheme }
                .filter { it != ProgressionScheme.CUSTOM }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
            TrainTemplateUi(
                id = tpl.id,
                name = tpl.name,
                splitShort = tpl.splitShort,
                exerciseSummary = summary,
                exerciseCount = sortedItems.size,
                exerciseIds = sortedItems.map { it.exerciseId },
                exercises = templateExercisesUi,
                prescribedVolumeKg = WorkoutLogic.calculateTemplatePrescribedVolumeKg(tpl),
                totalSets = sortedItems.sumOf { WorkoutLogic.effectivePrescribedSets(it).size },
                progressionBadge = primaryNonCustomScheme?.toBadgeLabel(),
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

        val completedByDate = snapshot.recentCompletedSessions.groupBy(
            keySelector = { session ->
                val ts = session.finishedAtEpochMs ?: session.startedAtEpochMs
                Instant.ofEpochMilli(ts).atZone(zone).toLocalDate().toString()
            },
            valueTransform = { session: WorkoutSession -> session.templateId },
        )
        val todayIso = today.toString()
        val activePlanUi = activeWorkoutPlanRaw
            ?.let(WorkoutPlanLogic::parsePlan)
            ?.let { plan ->
                val schedule = WorkoutPlanLogic.resolveSchedule(
                    plan = plan,
                    todayIso = todayIso,
                    completedDatesIso = completedByDate.keys,
                    completedTemplates = completedByDate.mapValues { (_, ids) -> ids.toSet() },
                )
                val todayDay = schedule.todayDay
                val todayTemplate = todayDay.templateId?.let { tid ->
                    templatesUi.firstOrNull { it.id == tid }
                }
                val missed = schedule.missed
                val missedTemplate = missed?.templateId?.let { tid -> templatesUi.firstOrNull { it.id == tid } }
                val tomorrow = schedule.tomorrow
                val adjustment = plan.adjustments.lastOrNull { it.targetIso == todayIso }
                ActivePlanUiModel(
                    planId = schedule.plan.id,
                    planName = schedule.plan.name,
                    cadenceBadge = schedule.plan.cadenceBadge,
                    scienceSummary = schedule.plan.scienceSummary,
                    isTodayPostponed = todayIso in schedule.plan.postponedDatesIso,
                    weekDays = schedule.weekDays.map { day ->
                        ScheduleDayUi(
                            dateIso = day.dateIso,
                            dayLabel = day.dayLabel,
                            isToday = day.isToday,
                            isRestDay = day.isRestDay,
                            templateId = day.templateId,
                            shortLabel = day.shortLabel,
                            status = day.status,
                        )
                    },
                    todayStatus = todayDay.status,
                    todayTemplateId = todayDay.templateId,
                    todayTemplateName = todayTemplate?.name ?: todayDay.shortLabel.takeIf { !todayDay.isRestDay },
                    todayVolumeKg = todayTemplate?.prescribedVolumeKg ?: 0.0,
                    todayExerciseCount = todayTemplate?.exerciseCount ?: 0,
                    nextWorkoutTemplateId = schedule.nextWorkoutTemplateId,
                    nextWorkoutLabel = schedule.nextWorkoutLabel,
                    sourcePlan = plan,
                    missedTemplateName = missed?.let { day ->
                        missedTemplate?.name ?: day.shortLabel.takeUnless { day.isRestDay }
                    },
                    missedDateIso = missed?.dateIso,
                    makeupPreview = missed?.let {
                        val todayName = todayTemplate?.name ?: "休息"
                        val tomorrowName = tomorrow?.shortLabel?.takeUnless { tomorrow.isRestDay } ?: "休息"
                        "今天改练「${missedTemplate?.name ?: missed.shortLabel}」，原定的「$todayName」顺延。明天安排「$tomorrowName」。"
                    },
                    adjustmentLabel = adjustment?.let {
                        if (it.slotKey == null) "今天已跳过漏练的一课" else "今天已补练漏掉的一课"
                    },
                    followProgress = plan.followProgress,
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
            activePlan = activePlanUi,
        )
    }

    private fun mapLiveState(
        session: WorkoutSession,
        snapshot: WorkoutHubSnapshot,
        nowMs: Long,
        restTimer: RestTimerState,
    ): LiveWorkoutUiState {
        val exerciseById = snapshot.exercises.associateBy(Exercise::id)
        val completedHistory = snapshot.recentCompletedSessions
        val sourceTemplate = session.templateId?.let { tid ->
            snapshot.templates.firstOrNull { it.id == tid }
        }
        val templateExercises = sourceTemplate?.exercises?.sortedBy { it.sortOrder }.orEmpty()
        val templateRecs = session.templateId?.let { snapshot.templateRecommendations[it] }.orEmpty()
        val elapsedSec = ((nowMs - session.startedAtEpochMs).coerceAtLeast(0L) / 1_000L).toInt()
        val liveExercises = session.exercises.sortedBy { it.sortOrder }.map { ex ->
            val def = exerciseById[ex.exerciseId]
            val templateEx = templateExercises.firstOrNull {
                it.exerciseId == ex.exerciseId && it.sortOrder == ex.sortOrder
            } ?: templateExercises.firstOrNull { it.exerciseId == ex.exerciseId }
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
            val completedVolumeKg = ex.sets.sumOf { set ->
                if (set.completed && set.weightKg.isFinite() && set.weightKg > 0.0 && set.reps > 0) {
                    set.weightKg * set.reps
                } else {
                    0.0
                }
            }
            val rec = if (templateEx != null) {
                templateRecs[ex.exerciseId] ?: WorkoutLogic.computeNextPrescription(templateEx, completedHistory)
            } else {
                null
            }
            val targetVolumeKg = if (rec != null) {
                rec.sets.sumOf { set ->
                    if (set.weightKg.isFinite() && set.weightKg > 0.0 && set.reps > 0) {
                        set.weightKg * set.reps
                    } else {
                        0.0
                    }
                }
            } else {
                0.0
            }
            val resolvedMuscleGroup = ex.muscleGroup ?: def?.muscleGroup
            LiveExerciseUi(
                sessionExerciseId = ex.id,
                exerciseId = ex.exerciseId,
                name = def?.name ?: ex.exerciseId,
                muscleLabel = (resolvedMuscleGroup ?: MuscleGroup.CHEST).toMuscleLabel(),
                restSec = templateEx?.restSec ?: def?.defaultRestSec ?: 90,
                sets = setsUi,
                completedVolumeKg = completedVolumeKg,
                targetVolumeKg = targetVolumeKg,
                progressionHint = if (templateEx != null) rec?.reasonText?.takeIf { it.isNotBlank() } else null,
                isDeload = rec?.isDeload ?: false,
                muscleGroup = resolvedMuscleGroup,
            )
        }

        return LiveWorkoutUiState(
            sessionId = session.id,
            title = session.title,
            splitShort = session.splitShort,
            elapsedSec = elapsedSec,
            exercises = liveExercises,
            completedVolumeKg = liveExercises.sumOf { it.completedVolumeKg },
            targetVolumeKg = liveExercises.sumOf { it.targetVolumeKg },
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

    private fun List<TemplateExerciseUi>.toDomainPrescriptions(): List<TemplateExercise> =
        mapIndexed { index, item ->
            val safeWeight = item.targetWeightKg.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val safeReps = item.targetReps.coerceAtLeast(1)
            val safeCustomSets = item.customSets.mapNotNull { set ->
                val w = set.weightKg.takeIf { it.isFinite() && it >= 0.0 } ?: return@mapNotNull null
                PrescribedSet(w, set.reps.coerceAtLeast(1))
            }
            val safeSets = if (safeCustomSets.isNotEmpty()) safeCustomSets.size else item.targetSets.coerceAtLeast(1)
            val safeRest = item.restSec.coerceAtLeast(0)
            val safeStep = item.progressionStepKg.takeIf { it.isFinite() && it > 0.0 } ?: 2.5
            val safeRepMax = if (item.progressionScheme == ProgressionScheme.DOUBLE) {
                item.targetRepMax?.coerceAtLeast(safeReps) ?: (safeReps + 4)
            } else {
                null
            }
            val safePercent = if (item.progressionScheme == ProgressionScheme.PERCENT_1RM) {
                (item.targetPercent1Rm?.takeIf { it.isFinite() } ?: 0.80).coerceIn(0.40, 1.0)
            } else {
                null
            }
            TemplateExercise(
                id = item.id,
                exerciseId = item.exerciseId,
                sortOrder = index,
                targetSets = safeSets,
                restSec = safeRest,
                targetWeightKg = safeWeight,
                targetReps = safeReps,
                targetRepMax = safeRepMax,
                progressionScheme = item.progressionScheme,
                progressionStepKg = safeStep,
                targetPercent1Rm = safePercent,
                customSets = safeCustomSets,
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
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrainViewModel(appContext, workoutRepository, preferencesRepository) as T
    }
}
