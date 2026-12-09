package com.wtiaw.looplog.ui.train

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wtiaw.looplog.designsystem.CheckmarkAnimatedIcon
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogMotion
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.StopwatchIcon
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import kotlin.math.roundToInt

private val TEMPLATE_SPLIT_OPTIONS = listOf("推", "拉", "腿", "上", "下", "全")
private val CUSTOM_REST_OPTIONS = listOf(60, 75, 90, 120, 150)

@Composable
internal fun SplitTagBadge(
    splitShort: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.workoutSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = splitShort.ifBlank { "练" },
            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.workout,
            maxLines = 1,
        )
    }
}

@Composable
internal fun RestDurationBadge(
    restText: String,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StopwatchIcon(size = 13.dp, tint = colors.textMuted)
        Text(
            text = restText,
            style = typography.caption.copy(fontFeatureSettings = "tnum"),
            color = colors.textSecondary,
        )
    }
}

@Composable
internal fun MuscleGroupFilterBar(
    selectedGroup: MuscleGroup?,
    onSelectGroup: (MuscleGroup?) -> Unit,
    includeAll: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (includeAll) {
            FilterChoiceChip(
                label = "全部",
                selected = selectedGroup == null,
                onClick = { onSelectGroup(null) },
                selectedColor = colors.workout,
                selectedTextColor = colors.onAccent,
            )
        }
        MuscleGroup.entries.forEach { group ->
            FilterChoiceChip(
                label = group.toMuscleLabel(),
                selected = selectedGroup == group,
                onClick = { onSelectGroup(group) },
                selectedColor = colors.workout,
                selectedTextColor = colors.onAccent,
            )
        }
    }
}

@Composable
private fun FilterChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    selectedColor: androidx.compose.ui.graphics.Color,
    selectedTextColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val bgColor = if (selected) selectedColor else colors.surfaceMuted
    val textColor = if (selected) selectedTextColor else colors.textPrimary
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun TrainOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = placeholder,
                style = typography.body,
                color = colors.textMuted,
            )
        },
        singleLine = true,
        textStyle = typography.body.copy(
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
        ),
        shape = LoopLogTheme.shapes.input,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.workout,
            unfocusedBorderColor = colors.borderSubtle,
            focusedContainerColor = colors.canvas,
            unfocusedContainerColor = colors.canvas,
            cursorColor = colors.workout,
        ),
    )
}

/**
 * Exercise library bottom sheet with muscle group filters and inline custom exercise creation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseLibrarySheet(
    exercises: List<ExerciseItemUi>,
    onCreateCustomExercise: (name: String, muscleGroup: MuscleGroup, restSec: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customGroup by remember { mutableStateOf(MuscleGroup.CHEST) }
    var customRestSec by remember { mutableIntStateOf(90) }

    val filteredExercises = remember(exercises, selectedGroup) {
        if (selectedGroup == null) {
            exercises
        } else {
            exercises.filter { it.muscleGroup == selectedGroup }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "动作库",
                        style = typography.titleSm,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${filteredExercises.size}",
                        style = typography.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.workout,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.workoutSoft)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                LoopLogPillButton(
                    text = "关闭",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            MuscleGroupFilterBar(
                selectedGroup = selectedGroup,
                onSelectGroup = { selectedGroup = it },
                includeAll = true,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = filteredExercises,
                    key = { it.id },
                ) { exercise ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.canvas)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = exercise.name,
                                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = exercise.muscleLabel,
                                style = typography.caption,
                                color = colors.workout,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.workoutSoft)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                            if (exercise.isCustom) {
                                Text(
                                    text = "自定义",
                                    style = typography.caption,
                                    color = colors.habit,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.habitSoft)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        RestDurationBadge(
                            restText = WorkoutLogic.formatRestDuration(exercise.restSec),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showCreateForm,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.canvas)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "新增自定义动作",
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                    )
                    TrainOutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        placeholder = "动作名称（如 史密斯上斜卧推）",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MuscleGroup.entries.forEach { group ->
                            FilterChoiceChip(
                                label = group.toMuscleLabel(),
                                selected = customGroup == group,
                                onClick = { customGroup = group },
                                selectedColor = colors.workout,
                                selectedTextColor = colors.onAccent,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StopwatchIcon(size = 14.dp, tint = colors.textSecondary)
                        CUSTOM_REST_OPTIONS.forEach { sec ->
                            FilterChoiceChip(
                                label = "${sec}s",
                                selected = customRestSec == sec,
                                onClick = { customRestSec = sec },
                                selectedColor = colors.workout,
                                selectedTextColor = colors.onAccent,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LoopLogPillButton(
                            text = "取消",
                            onClick = { showCreateForm = false },
                            style = LoopLogButtonStyle.MUTED,
                            modifier = Modifier.weight(1f),
                        )
                        LoopLogPillButton(
                            text = "保存动作",
                            onClick = {
                                val trimmed = customName.trim()
                                if (trimmed.isNotEmpty()) {
                                    onCreateCustomExercise(trimmed, customGroup, customRestSec)
                                    customName = ""
                                    showCreateForm = false
                                }
                            },
                            enabled = customName.isNotBlank(),
                            style = LoopLogButtonStyle.PRIMARY,
                            accentColor = colors.workout,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (!showCreateForm) {
                LoopLogPillButton(
                    text = "+ 新增自定义动作",
                    onClick = {
                        customGroup = selectedGroup ?: MuscleGroup.CHEST
                        showCreateForm = true
                    },
                    style = LoopLogButtonStyle.SOFT_OUTLINED,
                    accentColor = colors.workout,
                    softAccentColor = colors.workoutSoft,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 11.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Bottom sheet for creating a workout template from the exercise library.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTemplateSheet(
    exercises: List<ExerciseItemUi>,
    initialTemplate: TrainTemplateUi? = null,
    onCreateTemplate: (name: String, splitShort: String, exerciseIds: List<String>) -> Unit,
    onDeleteTemplate: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var templateName by remember(initialTemplate) { mutableStateOf(initialTemplate?.name ?: "") }
    var splitShort by remember(initialTemplate) { mutableStateOf(initialTemplate?.splitShort ?: "推") }
    var filterGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    val selectedIds = remember(initialTemplate) {
        mutableStateListOf<String>().apply {
            if (initialTemplate != null) addAll(initialTemplate.exerciseIds)
        }
    }
    var confirmDelete by remember(initialTemplate) { mutableStateOf(false) }

    val filteredExercises = remember(exercises, filterGroup) {
        if (filterGroup == null) {
            exercises
        } else {
            exercises.filter { it.muscleGroup == filterGroup }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (initialTemplate != null) "编辑 · ${initialTemplate.name}" else "新建训练模板",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            TrainOutlinedTextField(
                value = templateName,
                onValueChange = { templateName = it },
                placeholder = "模板名称（如 推日 · 胸 / 肩 / 三头）",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "分化",
                    style = typography.label,
                    color = colors.textSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TEMPLATE_SPLIT_OPTIONS.forEach { option ->
                        FilterChoiceChip(
                            label = option,
                            selected = splitShort == option,
                            onClick = { splitShort = option },
                            selectedColor = colors.workout,
                            selectedTextColor = colors.onAccent,
                        )
                    }
                }
            }

            MuscleGroupFilterBar(
                selectedGroup = filterGroup,
                onSelectGroup = { filterGroup = it },
                includeAll = true,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = filteredExercises,
                    key = { it.id },
                ) { exercise ->
                    val selectedIndex = selectedIds.indexOf(exercise.id)
                    val isSelected = selectedIndex >= 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) colors.workoutSoft else colors.canvas)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) colors.workout else colors.borderSubtle,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable(role = Role.Checkbox) {
                                if (isSelected) {
                                    selectedIds.remove(exercise.id)
                                } else {
                                    selectedIds.add(exercise.id)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.workout else colors.surfaceMuted),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Text(
                                        text = "${selectedIndex + 1}",
                                        style = typography.caption.copy(fontFeatureSettings = "tnum"),
                                        color = colors.onAccent,
                                    )
                                }
                            }
                            Text(
                                text = exercise.name,
                                style = typography.body.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        RestDurationBadge(
                            restText = WorkoutLogic.formatRestDuration(exercise.restSec),
                        )
                    }
                }
            }

            LoopLogPillButton(
                text = if (initialTemplate != null) {
                    "保存修改 (${selectedIds.size} 个动作)"
                } else {
                    "保存模板 (${selectedIds.size} 个动作)"
                },
                onClick = {
                    val trimmed = templateName.trim()
                    if (trimmed.isNotEmpty() && selectedIds.isNotEmpty()) {
                        onCreateTemplate(trimmed, splitShort, selectedIds.toList())
                        onDismiss()
                    }
                },
                enabled = templateName.isNotBlank() && selectedIds.isNotEmpty(),
                style = LoopLogButtonStyle.PRIMARY,
                accentColor = colors.workout,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            )
            if (initialTemplate != null && onDeleteTemplate != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(if (confirmDelete) colors.danger.copy(alpha = 0.12f) else colors.surface)
                        .clickable(role = Role.Button) {
                            if (confirmDelete) {
                                onDeleteTemplate()
                                onDismiss()
                            } else {
                                confirmDelete = true
                            }
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (confirmDelete) "再次点击确认删除此模板" else "删除此模板",
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.danger,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Read-only workout history detail sheet opened from Recent Workout History items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutHistoryDetailSheet(
    workout: RecentWorkoutUi,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SplitTagBadge(splitShort = workout.splitShort)
                    Column {
                        Text(
                            text = workout.title,
                            style = typography.titleSm,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${workout.dateText} · 时长 ${workout.durationText}",
                            style = typography.caption.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary,
                        )
                    }
                }
                LoopLogPillButton(
                    text = "关闭",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryStatTile(
                    value = "${workout.exerciseCount}",
                    label = "动作",
                    valueColor = colors.workout,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatTile(
                    value = "${workout.completedSets}",
                    label = "完成组",
                    valueColor = colors.habit,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatTile(
                    value = formatVolumeKg(workout.totalVolumeKg),
                    label = "总容量",
                    valueColor = colors.med,
                    modifier = Modifier.weight(1f),
                )
            }

            if (workout.exerciseBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    workout.exerciseBreakdown.forEachIndexed { idx, line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.canvas)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = typography.numericBody,
                                color = colors.textMuted,
                            )
                            Text(
                                text = line,
                                style = typography.body.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Exercise picker sheet used inside [LiveWorkoutScreen] when adding an extra exercise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<ExerciseItemUi>,
    onSelectExercise: (exerciseId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGroup by remember { mutableStateOf<MuscleGroup?>(null) }

    val filtered = remember(exercises, selectedGroup) {
        if (selectedGroup == null) exercises else exercises.filter { it.muscleGroup == selectedGroup }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "添加动作",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            MuscleGroupFilterBar(
                selectedGroup = selectedGroup,
                onSelectGroup = { selectedGroup = it },
                includeAll = true,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                ) { exercise ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.canvas)
                            .clickable(role = Role.Button) {
                                onSelectExercise(exercise.id)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = exercise.name,
                                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = exercise.muscleLabel,
                                style = typography.caption,
                                color = colors.workout,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.workoutSoft)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        RestDurationBadge(
                            restText = WorkoutLogic.formatRestDuration(exercise.restSec),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Workout completion summary sheet with animated stats, habit-link badge,
 * optional save-as-template field for free workouts, and discard action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutSummarySheet(
    completedSets: Int,
    totalVolumeKg: Double,
    elapsedSec: Int,
    linkedHabitName: String?,
    isFreeWorkout: Boolean,
    defaultTitle: String,
    onConfirmFinish: (saveAsTemplateName: String?) -> Unit,
    onDiscardWorkout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var animateTarget by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTarget = true }

    val animatedSets by animateIntAsState(
        targetValue = if (animateTarget) completedSets else 0,
        animationSpec = LoopLogMotion.waterFillSpring(),
        label = "SummarySetsCount",
    )
    val targetVolumeRounded = totalVolumeKg.roundToInt().coerceAtLeast(0)
    val animatedVolume by animateIntAsState(
        targetValue = if (animateTarget) targetVolumeRounded else 0,
        animationSpec = LoopLogMotion.waterFillSpring(),
        label = "SummaryVolumeKg",
    )

    var saveTemplateName by remember { mutableStateOf("") }
    var confirmDiscard by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colors.habitSoft),
                contentAlignment = Alignment.Center,
            ) {
                CheckmarkAnimatedIcon(
                    visible = animateTarget,
                    size = 24.dp,
                    tint = colors.habit,
                )
            }

            Text(
                text = "训练完成",
                style = typography.titleMd,
                color = colors.textPrimary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryStatTile(
                    value = "$animatedSets",
                    label = "完成组数",
                    valueColor = colors.workout,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatTile(
                    value = "$animatedVolume",
                    label = "总容量 kg",
                    valueColor = colors.habit,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatTile(
                    value = formatElapsedMmSs(elapsedSec),
                    label = "训练时长",
                    valueColor = colors.med,
                    modifier = Modifier.weight(1f),
                )
            }

            if (!linkedHabitName.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.habitSoft)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "✓ 同步打卡：$linkedHabitName",
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.habit,
                    )
                }
            }

            if (isFreeWorkout) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "存为训练模板",
                        style = typography.label,
                        color = colors.textSecondary,
                    )
                    TrainOutlinedTextField(
                        value = saveTemplateName,
                        onValueChange = { saveTemplateName = it },
                        placeholder = "留空则不保存（如 ${defaultTitle.ifBlank { "全身分化" }}）",
                    )
                }
            }

            LoopLogPillButton(
                text = "完成",
                onClick = {
                    val templateName = if (isFreeWorkout) {
                        saveTemplateName.trim().ifBlank { null }
                    } else {
                        null
                    }
                    onConfirmFinish(templateName)
                },
                style = LoopLogButtonStyle.PRIMARY,
                accentColor = colors.habit,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            )

            if (!confirmDiscard) {
                Text(
                    text = "放弃本次训练",
                    style = typography.label,
                    color = colors.textMuted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { confirmDiscard = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceMuted)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "放弃本次训练？",
                        style = typography.label,
                        color = colors.danger,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoopLogPillButton(
                            text = "取消",
                            onClick = { confirmDiscard = false },
                            style = LoopLogButtonStyle.MUTED,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        )
                        LoopLogPillButton(
                            text = "确认放弃",
                            onClick = onDiscardWorkout,
                            style = LoopLogButtonStyle.PRIMARY,
                            accentColor = colors.danger,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SummaryStatTile(
    value: String,
    label: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceMuted,
        border = BorderStroke(1.dp, colors.borderSubtle.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = typography.numericDisplay.copy(fontSize = 18.sp),
                color = valueColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = typography.caption,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
