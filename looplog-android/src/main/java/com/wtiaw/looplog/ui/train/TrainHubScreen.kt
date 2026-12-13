package com.wtiaw.looplog.ui.train

import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogSwipeActionContainer
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.StopwatchIcon
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
import com.wtiaw.looplog.workoutcore.workout.ScheduleDayStatus
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic

/**
 * Train Hub tab screen (`训记`) displaying free/resume workout hero,
 * weekly volume & muscle recovery chips, workout templates, and recent history.
 */
@Composable
fun TrainHubScreen(
    state: TrainHubUiState,
    callbacks: TrainCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    var showLibrarySheet by remember { mutableStateOf(false) }
    var showCreateTemplateSheet by remember { mutableStateOf(false) }
    var showPlanSheet by remember { mutableStateOf(false) }
    var managingTemplate by remember { mutableStateOf<TrainTemplateUi?>(null) }
    var selectedHistoryWorkout by remember { mutableStateOf<RecentWorkoutUi?>(null) }

    val availableExercises = remember(state.exercises) {
        state.exercises.ifEmpty { DefaultExerciseLibraryItems }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: "训记" + date + right "动作库" muted pill (unified 42dp height across all tabs)
        item(key = "train_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "训记",
                        style = typography.display,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = state.todayDateText,
                        style = typography.label,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LoopLogPillButton(
                    text = "动作库",
                    onClick = { showLibrarySheet = true },
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                )
            }
        }

        item(key = "train_plan") {
            TrainingAgenda(state, callbacks) { showPlanSheet = true }
        }

        // Weekly Volume & Muscle Recovery Card
        item(key = "train_recovery") {
            WeeklyRecoveryCard(
                weeklyWorkoutCount = state.weeklyWorkoutCount,
                weeklyVolumeTons = state.weeklyVolumeTons,
                recoveryChips = state.recoveryChips,
            )
        }

        // Templates Section Header
        item(key = "train_templates_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的模板",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                )
                Text(
                    text = "+ 新建",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.workout,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { showCreateTemplateSheet = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Templates List
        if (state.templates.isEmpty()) {
            item(key = "train_templates_empty") {
                LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "暂无训练模板",
                                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "一键导入 5 套科学预设（推/拉/腿 · 5×5 · 上肢增肌）或自由创建",
                                style = typography.caption,
                                color = colors.textSecondary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LoopLogPillButton(
                                text = "导入科学预设",
                                onClick = callbacks.onImportStarterTemplates,
                                style = LoopLogButtonStyle.PRIMARY,
                                accentColor = colors.workout,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            )
                            LoopLogPillButton(
                                text = "+ 新建模板",
                                onClick = { showCreateTemplateSheet = true },
                                style = LoopLogButtonStyle.SOFT_OUTLINED,
                                accentColor = colors.workout,
                                softAccentColor = colors.workoutSoft,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = state.templates,
                key = { "template_${it.id}" },
            ) { template ->
                LoopLogSwipeActionContainer(
                    onEdit = { managingTemplate = template },
                    onDelete = { callbacks.onDeleteTemplate(template.id) },
                ) {
                    TemplateCard(
                        template = template,
                        onStart = { callbacks.onStartTemplate(template.id) },
                        onManage = { managingTemplate = template },
                    )
                }
            }
        }

        // Recent Workout History Card
        item(key = "train_recent_history") {
            RecentWorkoutsCard(
                workouts = state.recentWorkouts,
                onWorkoutClick = { selectedHistoryWorkout = it },
            )
        }
    }

    if (showLibrarySheet) {
        ExerciseLibrarySheet(
            exercises = availableExercises,
            onCreateCustomExercise = callbacks.onCreateCustomExercise,
            onDismiss = { showLibrarySheet = false },
        )
    }

    if (showPlanSheet) {
        WorkoutPlanSheet(
            activePlanId = state.activePlan?.planId,
            sourcePlan = state.activePlan?.sourcePlan,
            onSaveGuidedPlan = callbacks.onSaveGuidedPlan,
            templates = state.templates,
            onActivateBuiltInPlan = callbacks.onActivateBuiltInPlan,
            onSaveCustomPlan = callbacks.onSaveCustomPlan,
            onClearActivePlan = callbacks.onClearActivePlan,
            onDismiss = { showPlanSheet = false },
        )
    }

    if (showCreateTemplateSheet) {
        CreateTemplateSheet(
            exercises = availableExercises,
            onCreateTemplate = callbacks.onCreateTemplate,
            onDismiss = { showCreateTemplateSheet = false },
        )
    }

    selectedHistoryWorkout?.let { workout ->
        WorkoutHistoryDetailSheet(
            workout = workout,
            onDismiss = { selectedHistoryWorkout = null },
        )
    }

    managingTemplate?.let { tpl ->
        CreateTemplateSheet(
            exercises = availableExercises,
            initialTemplate = tpl,
            onCreateTemplate = { name, split, templateExercises ->
                callbacks.onUpdateTemplate(tpl.id, name, split, templateExercises)
            },
            onDeleteTemplate = {
                callbacks.onDeleteTemplate(tpl.id)
            },
            onDismiss = { managingTemplate = null },
        )
    }
}

@Composable
private fun TrainingAgenda(
    state: TrainHubUiState,
    callbacks: TrainCallbacks,
    onEdit: () -> Unit,
) {
    val plan = state.activePlan
    val active = state.activeSessionTitle
    val colors = LoopLogTheme.colors
    val type = LoopLogTheme.typography
    val missed = plan?.missedTemplateName?.takeIf { active == null }
    var confirmMakeup by remember(plan?.missedDateIso, missed) { mutableStateOf(false) }
    if (confirmMakeup && plan != null && missed != null) {
        AlertDialog(
            onDismissRequest = { confirmMakeup = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("今天补练 · $missed", style = type.titleSm) },
            text = { Text(plan.makeupPreview ?: "本次训练将记录在今天。", style = type.body) },
            confirmButton = {
                LoopLogPillButton("确认并开练", {
                    confirmMakeup = false
                    callbacks.onMakeUpMissed()
                }, accentColor = colors.workout)
            },
            dismissButton = {
                TextButton(onClick = { confirmMakeup = false }) {
                    Text("返回", color = colors.textSecondary)
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (plan != null && active == null) {
            LoopLogCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            plan.planName, Modifier.weight(1f), style = type.body,
                            fontWeight = FontWeight.Bold, color = colors.textPrimary,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        LoopLogPillButton("调整课表", onEdit, style = LoopLogButtonStyle.SOFT,
                            accentColor = colors.workout, softAccentColor = colors.workoutSoft)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        plan.weekDays.forEach { day ->
                            val completed = day.status == ScheduleDayStatus.COMPLETED
                            val isMissed = day.status == ScheduleDayStatus.MISSED
                            val bg by animateColorAsState(
                                when {
                                    completed -> colors.habitSoft
                                    day.isToday -> Color(0xFF292722)
                                    isMissed -> colors.workoutSoft
                                    else -> colors.surfaceMuted
                                },
                                label = "ScheduleDay",
                            )
                            val fg = when {
                                completed -> colors.habit
                                day.isToday -> Color.White
                                isMissed -> colors.workout
                                else -> colors.textSecondary
                            }
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                                    .background(if (day.isToday) colors.workoutSoft else Color.Transparent)
                                    .then(
                                        if (day.dateIso == plan.missedDateIso && missed != null) {
                                            Modifier.clickable(role = Role.Button) { confirmMakeup = true }
                                        } else Modifier,
                                    )
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(day.dayLabel, style = type.caption, color = colors.textSecondary)
                                Text(day.dateIso.takeLast(2).trimStart('0'), style = type.label,
                                    color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                Box(
                                    Modifier.size(29.dp).background(bg, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (completed) "✓" else day.shortLabel,
                                        style = type.caption, color = fg, fontWeight = FontWeight.Bold,
                                        maxLines = 1, fontSize = 11.sp, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val todayId = plan?.todayTemplateId
        val nextId = plan?.nextWorkoutTemplateId
        val isTrainingDay = plan?.todayStatus == ScheduleDayStatus.TODAY_WORKOUT && todayId != null
        val completed = plan?.todayStatus == ScheduleDayStatus.COMPLETED
        val label = when {
            active != null -> "训练进行中"
            plan == null -> "第一次练，从这里开始"
            missed != null -> "${plan.missedDateIso?.drop(5)?.replace('-', '/') ?: ""} 漏练 · 建议补上"
            completed -> "今天的训练已完成"
            plan.isTodayPostponed -> "训练已顺延"
            isTrainingDay -> "今日训练"
            else -> "恢复日"
        }
        val headline = when {
            active != null -> active
            plan == null -> "专属训练计划"
            missed != null -> missed
            completed -> "训练完成 ✓"
            isTrainingDay -> plan.todayTemplateName ?: "按计划开练"
            else -> "今天休息"
        }
        val info = when {
            active != null -> formatElapsedMmSs(state.activeElapsedSec)
            plan == null -> "根据目标、时间和器械安排训练"
            missed != null -> if (isTrainingDay) "原计划 · ${plan.todayTemplateName.orEmpty()}" else "今天原定休息"
            isTrainingDay -> buildString {
                append("${plan.todayExerciseCount} 个动作")
                if (plan.todayVolumeKg > 0) append(" · 预计 ${formatVolumeKg(plan.todayVolumeKg)}")
            }
            else -> plan.nextWorkoutLabel?.let { "下一课 · $it" } ?: plan.cadenceBadge
        }
        val action = when {
            active != null -> "继续训练"
            plan == null -> "帮我排计划"
            missed != null -> "今天补练"
            completed -> "查看课表"
            isTrainingDay -> "开始今日训练"
            plan.isTodayPostponed -> "撤销顺延"
            nextId != null -> "提前开练下一课"
            else -> "调整课表"
        }
        val ink = Color(0xFF2A231D)
        Column(
            modifier = Modifier.fillMaxWidth().animateContentSize().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFFE3C3), Color(0xFFFFAF79))))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, style = type.caption, fontWeight = FontWeight.Bold, color = ink)
                    Text(headline, style = type.titleSm.copy(fontSize = 24.sp, lineHeight = 30.sp),
                        color = ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(info, style = type.caption, color = ink.copy(alpha = 0.84f))
                }
                FloatingDumbbell(Modifier.weight(1f).height(116.dp))
            }
            LoopLogPillButton(
                text = action,
                modifier = Modifier.fillMaxWidth(),
                style = LoopLogButtonStyle.SOFT, softAccentColor = ink, accentColor = Color.White,
                contentPadding = PaddingValues(vertical = 14.dp),
                onClick = {
                    when {
                        active != null -> callbacks.onResumeActiveWorkout()
                        plan == null -> onEdit()
                        completed -> onEdit()
                        missed != null -> confirmMakeup = true
                        isTrainingDay && todayId != null -> callbacks.onStartTemplate(todayId)
                        plan.isTodayPostponed -> callbacks.onUndoPostponeToday()
                        nextId != null -> callbacks.onStartTemplate(nextId)
                        else -> onEdit()
                    }
                },
            )
            if (active == null && plan != null && !completed) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (missed != null) {
                        if (isTrainingDay && todayId != null) {
                            TextButton(onClick = { callbacks.onStartTemplate(todayId) }) {
                                Text("按原计划练", color = ink)
                            }
                        }
                        TextButton(onClick = callbacks.onSkipMissed) { Text("跳过漏练", color = ink) }
                    } else if (isTrainingDay && plan.adjustmentLabel == null) {
                        TextButton(onClick = callbacks.onPostponeToday) { Text("今天休息 · 顺延 1 天", color = ink) }
                    } else if (plan.isTodayPostponed && nextId != null) {
                        TextButton(onClick = { callbacks.onStartTemplate(nextId) }) { Text("提前开练下一课", color = ink) }
                    }
                    if (plan.adjustmentLabel != null) {
                        TextButton(onClick = callbacks.onUndoAdjustment) { Text("撤销调整", color = ink) }
                    }
                }
            }
        }
        if (active == null) {
            LoopLogCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("自由训练", Modifier.weight(1f), style = type.titleSm, color = colors.textPrimary)
                        LoopLogPillButton("+ 开始训练", callbacks.onStartFreeWorkout,
                            style = LoopLogButtonStyle.SOFT, softAccentColor = colors.workoutSoft,
                            accentColor = colors.workout)
                    }
                    if (plan != null) {
                        HorizontalDivider(color = colors.borderSubtle)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("按训练进度", style = type.body, color = colors.textPrimary)
                                Text("漏练时，下一次接着练", style = type.caption, color = colors.textSecondary)
                            }
                            Switch(
                                checked = plan.followProgress, onCheckedChange = callbacks.onFollowProgress,
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.workout),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyRecoveryCard(
    weeklyWorkoutCount: Int,
    weeklyVolumeTons: Double,
    recoveryChips: List<MuscleRecoveryChipUi>,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "本周训练",
                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textPrimary,
                )
                Text(
                    text = "$weeklyWorkoutCount 练 · ${formatVolumeTons(weeklyVolumeTons)} 吨",
                    style = typography.numericBody,
                    color = colors.workout,
                )
            }
            if (recoveryChips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recoveryChips.forEach { chip ->
                        val (bg, fg) = when (chip.status) {
                            MuscleRecoveryStatus.READY -> colors.habitSoft to colors.habit
                            MuscleRecoveryStatus.RECOVERING -> colors.surfaceMuted to colors.textSecondary
                            MuscleRecoveryStatus.RECENT -> colors.workoutSoft to colors.workout
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(bg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${chip.muscleLabel} · ${chip.statusText}",
                                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateCard(
    template: TrainTemplateUi,
    onStart: () -> Unit,
    onManage: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onManage,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SplitTagBadge(splitShort = template.splitShort)
                    Text(
                        text = template.name,
                        style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LoopLogPillButton(
                    text = "开练",
                    onClick = onStart,
                    style = if (template.isRecommended) {
                        LoopLogButtonStyle.PRIMARY
                    } else {
                        LoopLogButtonStyle.SOFT_OUTLINED
                    },
                    accentColor = colors.workout,
                    softAccentColor = colors.workoutSoft,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            // Badges + Metrics Row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (template.isRecommended) {
                    TemplateMetaBadge(
                        text = "推荐",
                        bgColor = colors.workoutSoft,
                        textColor = colors.workout,
                    )
                }
                if (!template.progressionBadge.isNullOrBlank()) {
                    TemplateMetaBadge(
                        text = template.progressionBadge,
                        bgColor = colors.habitSoft,
                        textColor = colors.habit,
                    )
                }
                TemplateMetaBadge(
                    text = "预计容量 ${formatVolumeKg(template.prescribedVolumeKg)}",
                    bgColor = colors.surfaceMuted,
                    textColor = colors.textPrimary,
                )
                Text(
                    text = "${template.exerciseCount} 动作 · ${template.totalSets} 组",
                    style = typography.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                )
                RestDurationBadge(
                    restText = template.restText.ifBlank { WorkoutLogic.formatRestDuration(90) },
                )
                if (template.lastUsedText.isNotBlank()) {
                    Text(
                        text = "· ${template.lastUsedText}",
                        style = typography.caption,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Prescribed Exercises Preview
            if (template.exercises.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.canvas)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    template.exercises.take(3).forEach { ex ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ex.exerciseName,
                                style = typography.caption.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                            Text(
                                text = ex.summaryText,
                                style = typography.caption.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (template.exercises.size > 3) {
                        Text(
                            text = "还有 ${template.exercises.size - 3} 个动作…",
                            style = typography.caption,
                            color = colors.textMuted,
                        )
                    }
                }
            } else if (template.exerciseSummary.isNotBlank()) {
                Text(
                    text = template.exerciseSummary,
                    style = typography.label.copy(fontWeight = FontWeight.Medium),
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TemplateMetaBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
) {
    val typography = LoopLogTheme.typography
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = typography.caption.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentWorkoutsCard(
    workouts: List<RecentWorkoutUi>,
    onWorkoutClick: (RecentWorkoutUi) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "近期训练记录",
                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textPrimary,
            )

            if (workouts.isEmpty()) {
                Text(
                    text = "暂无训练记录",
                    style = typography.label,
                    color = colors.textMuted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                workouts.forEachIndexed { idx, workout ->
                    if (idx > 0) {
                        HorizontalDivider(color = colors.borderSubtle)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { onWorkoutClick(workout) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SplitTagBadge(splitShort = workout.splitShort)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = workout.title,
                                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${workout.dateText} · ${workout.exerciseCount} 动作 · ${workout.completedSets} 组 · ${formatVolumeKg(workout.totalVolumeKg)}",
                                    style = typography.caption.copy(fontFeatureSettings = "tnum"),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = "${workout.durationText} ›",
                            style = typography.caption.copy(fontFeatureSettings = "tnum"),
                            color = colors.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Train Hub - Light")
@Composable
private fun TrainHubLightPreview() {
    LoopLogTheme(darkTheme = false) {
        TrainHubScreen(
            state = sampleTrainHubUiState(),
            callbacks = TrainCallbacks(),
            modifier = Modifier.background(LoopLogTheme.colors.canvas),
        )
    }
}

@Preview(showBackground = true, name = "Train Hub - Dark")
@Composable
private fun TrainHubDarkPreview() {
    LoopLogTheme(darkTheme = true) {
        TrainHubScreen(
            state = sampleTrainHubUiState(activeTitle = "推日 · 胸 / 肩 / 三头"),
            callbacks = TrainCallbacks(),
            modifier = Modifier.background(LoopLogTheme.colors.canvas),
        )
    }
}

private fun sampleTrainHubUiState(activeTitle: String? = null) = TrainHubUiState(
    todayDateText = "12月9日 · 周三",
    activeSessionTitle = activeTitle,
    activeElapsedSec = 2058,
    weeklyWorkoutCount = 3,
    weeklyVolumeTons = 18.4,
    recoveryChips = listOf(
        MuscleRecoveryChipUi("胸", "已恢复", MuscleRecoveryStatus.READY),
        MuscleRecoveryChipUi("肩", "已恢复", MuscleRecoveryStatus.READY),
        MuscleRecoveryChipUi("背", "恢复中", MuscleRecoveryStatus.RECOVERING),
        MuscleRecoveryChipUi("腿", "2天前", MuscleRecoveryStatus.RECENT),
    ),
    templates = listOf(
        TrainTemplateUi(
            id = "push",
            name = "推日 · 胸 / 肩 / 三头",
            splitShort = "推",
            exerciseSummary = "平板杠铃卧推 · 上斜哑铃卧推 · 坐姿哑铃推肩",
            exerciseCount = 5,
            exercises = listOf(
                TemplateExerciseUi(
                    exerciseId = "barbell-bench-press",
                    exerciseName = "平板杠铃卧推",
                    muscleLabel = "胸",
                    targetSets = 5,
                    targetWeightKg = 10.0,
                    targetReps = 5,
                    restSec = 50,
                    prescribedVolumeKg = 250.0,
                    summaryText = "10kg×5 · 5组 · 休50s",
                ),
                TemplateExerciseUi(
                    exerciseId = "incline-dumbbell-press",
                    exerciseName = "上斜哑铃卧推",
                    muscleLabel = "胸",
                    targetSets = 3,
                    targetWeightKg = 10.0,
                    targetReps = 8,
                    targetRepMax = 12,
                    restSec = 90,
                    prescribedVolumeKg = 240.0,
                    summaryText = "10kg×8–12 · 3组 · 休90s",
                ),
            ),
            prescribedVolumeKg = 1250.0,
            totalSets = 14,
            progressionBadge = "线性递增",
            lastUsedText = "3 天前",
            restText = WorkoutLogic.formatRestDuration(90),
            isRecommended = true,
        ),
        TrainTemplateUi(
            id = "pull",
            name = "拉日 · 背 / 后束 / 二头",
            splitShort = "拉",
            exerciseSummary = "高位下拉 · 杠铃俯身划船 · 坐姿绳索划船 · 哑铃弯举",
            exerciseCount = 5,
            prescribedVolumeKg = 1680.0,
            totalSets = 14,
            progressionBadge = "双重渐进",
            lastUsedText = "2 天前",
            restText = WorkoutLogic.formatRestDuration(90),
            isRecommended = false,
        ),
    ),
    recentWorkouts = listOf(
        RecentWorkoutUi(
            sessionId = "s1",
            dateText = "12/07",
            splitShort = "腿",
            title = "腿日 · 下肢 / 核心",
            exerciseCount = 4,
            completedSets = 14,
            totalVolumeKg = 6420.0,
            durationText = "48 min",
            exerciseBreakdown = listOf(
                "杠铃深蹲 · 4 组 · 2,880 kg",
                "罗马尼亚硬拉 · 4 组 · 2,240 kg",
                "坐姿腿弯举 · 3 组 · 960 kg",
                "站姿提踵 · 3 组 · 340 kg",
            ),
        ),
    ),
    exercises = DefaultExerciseLibraryItems,
)
