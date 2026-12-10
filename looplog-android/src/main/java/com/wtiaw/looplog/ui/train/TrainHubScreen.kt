package com.wtiaw.looplog.ui.train

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogSwipeActionContainer
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.StopwatchIcon
import com.wtiaw.looplog.designsystem.rememberSeamlessPulse
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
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

        // Compact Hero Card (Free workout or Active session resume)
        item(key = "train_hero") {
            TrainHeroCard(
                activeSessionTitle = state.activeSessionTitle,
                activeElapsedSec = state.activeElapsedSec,
                onStartFreeWorkout = callbacks.onStartFreeWorkout,
                onResumeActiveWorkout = callbacks.onResumeActiveWorkout,
            )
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
private fun TrainHeroCard(
    activeSessionTitle: String?,
    activeElapsedSec: Int,
    onStartFreeWorkout: () -> Unit,
    onResumeActiveWorkout: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val isActive = activeSessionTitle != null
    val cardContainer = if (colors.isDark) colors.workoutSoft else colors.workout
    val primaryTextColor = if (colors.isDark) colors.workout else Color.White

    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = cardContainer,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        onClick = if (isActive) onResumeActiveWorkout else onStartFreeWorkout,
    ) {
        if (!isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "自由训练",
                    style = typography.titleSm,
                    color = primaryTextColor,
                )
                LoopLogPillButton(
                    text = "+ 开始训练",
                    onClick = onStartFreeWorkout,
                    style = if (colors.isDark) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.SOFT_OUTLINED,
                    accentColor = colors.workout,
                    softAccentColor = Color.White,
                )
            }
        } else {
            val pulse by rememberSeamlessPulse(label = "HeroActivePulse")
            val dotColor = if (colors.isDark) colors.workout else Color.White
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .graphicsLayer {
                                    val s = 0.86f + pulse * 0.28f
                                    scaleX = s
                                    scaleY = s
                                    alpha = 0.55f + pulse * 0.45f
                                }
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = "继续训练 · $activeSessionTitle",
                            style = typography.titleSm,
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = formatElapsedMmSs(activeElapsedSec),
                        style = typography.numericBody,
                        color = primaryTextColor.copy(alpha = 0.9f),
                    )
                }
                LoopLogPillButton(
                    text = "继续",
                    onClick = onResumeActiveWorkout,
                    style = if (colors.isDark) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.SOFT_OUTLINED,
                    accentColor = colors.workout,
                    softAccentColor = Color.White,
                )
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
