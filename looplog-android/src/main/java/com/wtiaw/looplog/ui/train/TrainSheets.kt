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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanSeeds
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanBundle
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.PlanScheduleMode
import com.wtiaw.looplog.workoutcore.workout.ProgressionScheme
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlan
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlanSlot
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private val TEMPLATE_SPLIT_OPTIONS = listOf("推", "拉", "腿", "上", "下", "全", "力")
private val CUSTOM_REST_OPTIONS = listOf(60, 75, 90, 120, 150)
private val PROGRESSION_STEPS_ALL = listOf(1.25, 2.5, 5.0)
private val PROGRESSION_STEPS_PERCENT = listOf(1.25, 2.5)
private val PERCENT_1RM_OPTIONS = listOf(0.70, 0.75, 0.80, 0.85)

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

private data class PrescribedSetDraft(
    val weightText: String,
    val repsText: String,
)

private data class TemplateExerciseDraft(
    val key: String,
    val id: String = "",
    val exerciseId: String,
    val exerciseName: String,
    val muscleLabel: String,
    val weightText: String,
    val repsText: String,
    val setsText: String,
    val restSecText: String,
    val progressionScheme: ProgressionScheme = ProgressionScheme.CUSTOM,
    val progressionStepKg: Double = 2.5,
    val repMaxText: String = "12",
    val targetPercent1Rm: Double = 0.80,
    val isCustomSetsExpanded: Boolean = false,
    val customSets: List<PrescribedSetDraft> = emptyList(),
)

private fun TemplateExerciseDraft.effectiveSetCount(): Int =
    if (customSets.isNotEmpty()) {
        customSets.size
    } else {
        (setsText.toIntOrNull() ?: 0).coerceAtLeast(0)
    }

private fun TemplateExerciseDraft.prescribedVolumeKg(): Double {
    if (customSets.isNotEmpty()) {
        return customSets.sumOf { set ->
            val w = set.weightText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            val r = set.repsText.toIntOrNull()?.takeIf { it > 0 } ?: 0
            w * r
        }
    }
    val w = weightText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    val r = repsText.toIntOrNull()?.takeIf { it > 0 } ?: 0
    val s = setsText.toIntOrNull()?.takeIf { it > 0 } ?: 0
    return w * r * s
}

private fun TemplateExerciseDraft.toTemplateExerciseUi(): TemplateExerciseUi {
    val parsedWeight = weightText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val parsedReps = (repsText.toIntOrNull() ?: 8).coerceAtLeast(1)
    val parsedSets = (setsText.toIntOrNull() ?: 3).coerceAtLeast(1)
    val parsedRest = (restSecText.toIntOrNull() ?: 90).coerceAtLeast(0)
    val parsedCustomSets = customSets.map { set ->
        PrescribedSetUi(
            weightKg = set.weightText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
            reps = (set.repsText.toIntOrNull() ?: 1).coerceAtLeast(1),
        )
    }
    val effectiveSets = if (parsedCustomSets.isNotEmpty()) parsedCustomSets.size else parsedSets
    val effectiveWeight = parsedCustomSets.firstOrNull()?.weightKg ?: parsedWeight
    val effectiveReps = parsedCustomSets.firstOrNull()?.reps ?: parsedReps
    val parsedRepMax = if (progressionScheme == ProgressionScheme.DOUBLE) {
        (repMaxText.toIntOrNull() ?: (effectiveReps + 4)).coerceAtLeast(effectiveReps)
    } else {
        null
    }
    val parsedPercent = if (progressionScheme == ProgressionScheme.PERCENT_1RM) {
        targetPercent1Rm.coerceIn(0.40, 1.0)
    } else {
        null
    }
    return TemplateExerciseUi(
        id = id,
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        muscleLabel = muscleLabel,
        targetSets = effectiveSets,
        targetWeightKg = effectiveWeight,
        targetReps = effectiveReps,
        targetRepMax = parsedRepMax,
        restSec = parsedRest,
        progressionScheme = progressionScheme,
        progressionStepKg = progressionStepKg,
        targetPercent1Rm = parsedPercent,
        customSets = parsedCustomSets,
        prescribedVolumeKg = prescribedVolumeKg(),
    )
}

private fun TemplateExerciseUi.toDraft(key: String): TemplateExerciseDraft =
    TemplateExerciseDraft(
        key = key,
        id = id,
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        muscleLabel = muscleLabel,
        weightText = formatCompactKgValue(targetWeightKg),
        repsText = targetReps.coerceAtLeast(1).toString(),
        setsText = targetSets.coerceAtLeast(1).toString(),
        restSecText = restSec.coerceAtLeast(0).toString(),
        progressionScheme = progressionScheme,
        progressionStepKg = progressionStepKg,
        repMaxText = (targetRepMax ?: (targetReps + 4)).toString(),
        targetPercent1Rm = targetPercent1Rm ?: 0.80,
        isCustomSetsExpanded = false,
        customSets = customSets.map {
            PrescribedSetDraft(
                weightText = formatCompactKgValue(it.weightKg),
                repsText = it.reps.coerceAtLeast(1).toString(),
            )
        },
    )

/**
 * Unified bottom sheet for creating or editing a workout template with per-exercise
 * prescriptions, progressive overload strategies, optional per-set pyramid/drop-set editing,
 * and live volume math.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateTemplateSheet(
    exercises: List<ExerciseItemUi>,
    initialTemplate: TrainTemplateUi? = null,
    onCreateTemplate: (name: String, splitShort: String, exercises: List<TemplateExerciseUi>) -> Unit,
    onDeleteTemplate: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val exerciseById = remember(exercises) { exercises.associateBy(ExerciseItemUi::id) }

    var templateName by remember(initialTemplate) { mutableStateOf(initialTemplate?.name ?: "") }
    var splitShort by remember(initialTemplate) { mutableStateOf(initialTemplate?.splitShort ?: "推") }
    var filterGroup by remember { mutableStateOf<MuscleGroup?>(null) }
    var nextKeyId by remember(initialTemplate) { mutableIntStateOf(0) }
    val selectedDrafts = remember(initialTemplate) {
        mutableStateListOf<TemplateExerciseDraft>().apply {
            if (initialTemplate != null) {
                if (initialTemplate.exercises.isNotEmpty()) {
                    initialTemplate.exercises.forEachIndexed { idx, ex ->
                        add(ex.toDraft(key = "init_${idx}_${ex.exerciseId}"))
                    }
                    nextKeyId = initialTemplate.exercises.size
                } else {
                    initialTemplate.exerciseIds.forEachIndexed { idx, exId ->
                        val def = exerciseById[exId]
                        add(
                            TemplateExerciseDraft(
                                key = "init_${idx}_$exId",
                                exerciseId = exId,
                                exerciseName = def?.name ?: exId,
                                muscleLabel = def?.muscleLabel ?: "胸",
                                weightText = "",
                                repsText = "8",
                                setsText = "3",
                                restSecText = (def?.restSec ?: 90).toString(),
                            ),
                        )
                    }
                    nextKeyId = initialTemplate.exerciseIds.size
                }
            }
        }
    }
    var isPickerExpanded by remember(initialTemplate) {
        mutableStateOf(initialTemplate == null && selectedDrafts.isEmpty())
    }
    var confirmDelete by remember(initialTemplate) { mutableStateOf(false) }
    var swappingDraftIndex by remember(initialTemplate) { mutableStateOf<Int?>(null) }

    val filteredExercises = remember(exercises, filterGroup) {
        if (filterGroup == null) {
            exercises
        } else {
            exercises.filter { it.muscleGroup == filterGroup }
        }
    }

    val totalVolumeKg = selectedDrafts.sumOf { it.prescribedVolumeKg() }
    val totalSets = selectedDrafts.sumOf { it.effectiveSetCount() }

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
            // Sheet header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (initialTemplate != null) "编辑 · ${initialTemplate.name}" else "新建训练模板",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                LoopLogPillButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // Live summary pill strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.workoutSoft)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "预计总容量 ${formatVolumeKg(totalVolumeKg)}",
                    style = typography.numericBody,
                    color = colors.workout,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selectedDrafts.size} 动作",
                        style = typography.label.copy(fontFeatureSettings = "tnum"),
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "·",
                        style = typography.label,
                        color = colors.textMuted,
                    )
                    Text(
                        text = "$totalSets 组",
                        style = typography.label.copy(fontFeatureSettings = "tnum"),
                        color = colors.textPrimary,
                    )
                }
            }

            // Scrollable prescription editor + collapsible exercise picker
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "tpl_name_field") {
                    TrainOutlinedTextField(
                        value = templateName,
                        onValueChange = { templateName = it },
                        placeholder = "模板名称（如 推日 · 胸 / 肩 / 三头）",
                    )
                }

                item(key = "tpl_split_row") {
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
                }

                if (selectedDrafts.isEmpty()) {
                    item(key = "tpl_empty_prescriptions") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.canvas)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = "请从下方选择动作，即可设定重量、次数、组数、休息时间及渐进超负荷策略。",
                                style = typography.label.copy(fontWeight = FontWeight.Medium),
                                color = colors.textSecondary,
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = selectedDrafts,
                        key = { _, draft -> draft.key },
                    ) { index, draft ->
                        TemplateExercisePrescriptionCard(
                            index = index,
                            draft = draft,
                            onUpdate = { updated ->
                                selectedDrafts[index] = updated
                            },
                            onSwap = {
                                swappingDraftIndex = index
                            },
                            onRemove = {
                                swappingDraftIndex = null
                                selectedDrafts.removeAt(index)
                            },
                        )
                    }
                }

                // Collapsible Add Exercise Picker header
                item(key = "tpl_add_exercise_toggle") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isPickerExpanded) colors.workoutSoft else colors.surfaceMuted)
                            .clickable(role = Role.Button) {
                                isPickerExpanded = !isPickerExpanded
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isPickerExpanded) "+ 添加动作 ▾" else "+ 添加动作 ▸",
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.workout,
                        )
                        Text(
                            text = "动作库 ${exercises.size} 项",
                            style = typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                }

                if (isPickerExpanded) {
                    item(key = "tpl_picker_filter") {
                        MuscleGroupFilterBar(
                            selectedGroup = filterGroup,
                            onSelectGroup = { filterGroup = it },
                            includeAll = true,
                        )
                    }

                    items(
                        items = filteredExercises,
                        key = { "picker_${it.id}" },
                    ) { exercise ->
                        val selectedCount = selectedDrafts.count { it.exerciseId == exercise.id }
                        val isSelected = selectedCount > 0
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
                                .clickable(role = Role.Button) {
                                    if (isSelected) {
                                        selectedDrafts.removeAll { it.exerciseId == exercise.id }
                                    } else {
                                        val key = "ex_${nextKeyId++}_${exercise.id}"
                                        selectedDrafts.add(
                                            TemplateExerciseDraft(
                                                key = key,
                                                exerciseId = exercise.id,
                                                exerciseName = exercise.name,
                                                muscleLabel = exercise.muscleLabel,
                                                weightText = "",
                                                repsText = "8",
                                                setsText = "3",
                                                restSecText = exercise.restSec.toString(),
                                            ),
                                        )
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
                                Text(
                                    text = exercise.name,
                                    style = typography.body.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RestDurationBadge(
                                    restText = WorkoutLogic.formatRestDuration(exercise.restSec),
                                )
                                Text(
                                    text = if (isSelected) "已选 ✓" else "+ 添加",
                                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (isSelected) colors.workout else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Save button
            LoopLogPillButton(
                text = if (initialTemplate != null) {
                    "保存修改 (${selectedDrafts.size} 个动作)"
                } else {
                    "保存模板 (${selectedDrafts.size} 个动作)"
                },
                onClick = {
                    val trimmed = templateName.trim()
                    if (trimmed.isNotEmpty() && selectedDrafts.isNotEmpty()) {
                        onCreateTemplate(
                            trimmed,
                            splitShort,
                            selectedDrafts.map { it.toTemplateExerciseUi() },
                        )
                        onDismiss()
                    }
                },
                enabled = templateName.isNotBlank() && selectedDrafts.isNotEmpty(),
                style = LoopLogButtonStyle.PRIMARY,
                accentColor = colors.workout,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            )

            // 2-tap confirm delete when editing existing template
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

    swappingDraftIndex?.let { swapIdx ->
        val targetDraft = selectedDrafts.getOrNull(swapIdx)
        if (targetDraft != null) {
            val itemMuscleGroup = exerciseById[targetDraft.exerciseId]?.muscleGroup
                ?: MuscleGroup.entries.firstOrNull { it.toMuscleLabel() == targetDraft.muscleLabel }
            ExercisePickerSheet(
                exercises = exercises,
                title = "替换动作",
                preferredMuscleGroup = itemMuscleGroup,
                excludeExerciseId = targetDraft.exerciseId,
                onSelectExercise = { newExerciseId ->
                    val newExercise = exerciseById[newExerciseId] ?: return@ExercisePickerSheet
                    selectedDrafts[swapIdx] = targetDraft.copy(
                        exerciseId = newExercise.id,
                        exerciseName = newExercise.name,
                        muscleLabel = newExercise.muscleLabel,
                    )
                },
                onDismiss = { swappingDraftIndex = null },
            )
        } else {
            swappingDraftIndex = null
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateExercisePrescriptionCard(
    index: Int,
    draft: TemplateExerciseDraft,
    onUpdate: (TemplateExerciseDraft) -> Unit,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val volumeKg = draft.prescribedVolumeKg()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.canvas)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // Row 1: order badge + exercise name + single-exercise volume pill + remove (×)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.workout),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = typography.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.onAccent,
                    )
                }
                Text(
                    text = draft.exerciseName,
                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (volumeKg > 0.0) colors.workoutSoft else colors.surfaceMuted)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = formatVolumeKg(volumeKg),
                        style = typography.caption.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (volumeKg > 0.0) colors.workout else colors.textMuted,
                        maxLines = 1,
                    )
                }
                LoopLogPillButton(
                    text = "替换",
                    onClick = onSwap,
                    style = LoopLogButtonStyle.SOFT_OUTLINED,
                    accentColor = colors.workout,
                    softAccentColor = colors.workoutSoft,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceMuted)
                        .clickable(role = Role.Button, onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "×",
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // Row 2: Default unified prescription (重量 kg × 次数 × 组数 · 休秒数)
        if (draft.customSets.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                TemplatePrescriptionField(
                    label = "重量(kg)",
                    value = draft.weightText,
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = { raw ->
                        onUpdate(draft.copy(weightText = sanitizeDecimalInput(raw)))
                    },
                    modifier = Modifier.weight(1.1f),
                )
                TemplatePrescriptionField(
                    label = "次数",
                    value = draft.repsText,
                    placeholder = "8",
                    keyboardType = KeyboardType.Number,
                    onValueChange = { raw ->
                        onUpdate(draft.copy(repsText = sanitizeIntegerInput(raw)))
                    },
                    modifier = Modifier.weight(0.9f),
                )
                TemplatePrescriptionField(
                    label = "组数",
                    value = draft.setsText,
                    placeholder = "3",
                    keyboardType = KeyboardType.Number,
                    onValueChange = { raw ->
                        onUpdate(draft.copy(setsText = sanitizeIntegerInput(raw)))
                    },
                    modifier = Modifier.weight(0.9f),
                )
                TemplatePrescriptionField(
                    label = "休(秒)",
                    value = draft.restSecText,
                    placeholder = "90",
                    keyboardType = KeyboardType.Number,
                    onValueChange = { raw ->
                        onUpdate(draft.copy(restSecText = sanitizeIntegerInput(raw)))
                    },
                    modifier = Modifier.weight(0.95f),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.habitSoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "已启用每组自定义 · ${draft.customSets.size} 组",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.habit,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "休(秒)",
                        style = typography.caption,
                        color = colors.textSecondary,
                    )
                    TemplateCompactNumericInput(
                        value = draft.restSecText,
                        placeholder = "90",
                        keyboardType = KeyboardType.Number,
                        onValueChange = { raw ->
                            onUpdate(draft.copy(restSecText = sanitizeIntegerInput(raw)))
                        },
                        modifier = Modifier.width(64.dp),
                    )
                }
            }
        }

        // Row 3: 4-strategy Progressive Overload picker
        ProgressionStrategySection(
            draft = draft,
            onUpdate = onUpdate,
        )

        // Row 4: Expandable 「自定义每组」 editor
        CustomSetsEditorSection(
            draft = draft,
            onUpdate = onUpdate,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressionStrategySection(
    draft: TemplateExerciseDraft,
    onUpdate: (TemplateExerciseDraft) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val schemes = listOf(
        ProgressionScheme.CUSTOM to "自定义",
        ProgressionScheme.LINEAR to "线性递增",
        ProgressionScheme.DOUBLE to "双重渐进",
        ProgressionScheme.PERCENT_1RM to "%1RM",
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            schemes.forEach { (scheme, label) ->
                FilterChoiceChip(
                    label = label,
                    selected = draft.progressionScheme == scheme,
                    onClick = {
                        val safeStep = if (scheme == ProgressionScheme.PERCENT_1RM &&
                            draft.progressionStepKg !in PROGRESSION_STEPS_PERCENT
                        ) {
                            2.5
                        } else {
                            draft.progressionStepKg
                        }
                        onUpdate(
                            draft.copy(
                                progressionScheme = scheme,
                                progressionStepKg = safeStep,
                            ),
                        )
                    },
                    selectedColor = colors.workout,
                    selectedTextColor = colors.onAccent,
                )
            }
        }

        when (draft.progressionScheme) {
            ProgressionScheme.CUSTOM -> Unit

            ProgressionScheme.LINEAR -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "递增步长",
                        style = typography.caption,
                        color = colors.textSecondary,
                    )
                    PROGRESSION_STEPS_ALL.forEach { step ->
                        FilterChoiceChip(
                            label = "+${formatStepKgLabel(step)}kg",
                            selected = abs(draft.progressionStepKg - step) < 0.01,
                            onClick = { onUpdate(draft.copy(progressionStepKg = step)) },
                            selectedColor = colors.habit,
                            selectedTextColor = colors.onAccent,
                        )
                    }
                }
            }

            ProgressionScheme.DOUBLE -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "上限次数",
                            style = typography.caption,
                            color = colors.textSecondary,
                        )
                        TemplateCompactNumericInput(
                            value = draft.repMaxText,
                            placeholder = "12",
                            keyboardType = KeyboardType.Number,
                            onValueChange = { raw ->
                                onUpdate(draft.copy(repMaxText = sanitizeIntegerInput(raw)))
                            },
                            modifier = Modifier.width(50.dp),
                        )
                    }
                    PROGRESSION_STEPS_ALL.forEach { step ->
                        FilterChoiceChip(
                            label = "+${formatStepKgLabel(step)}kg",
                            selected = abs(draft.progressionStepKg - step) < 0.01,
                            onClick = { onUpdate(draft.copy(progressionStepKg = step)) },
                            selectedColor = colors.habit,
                            selectedTextColor = colors.onAccent,
                        )
                    }
                }
            }

            ProgressionScheme.PERCENT_1RM -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    PERCENT_1RM_OPTIONS.forEach { pct ->
                        FilterChoiceChip(
                            label = "${(pct * 100).roundToInt()}%",
                            selected = abs(draft.targetPercent1Rm - pct) < 0.01,
                            onClick = { onUpdate(draft.copy(targetPercent1Rm = pct)) },
                            selectedColor = colors.workout,
                            selectedTextColor = colors.onAccent,
                        )
                    }
                    PROGRESSION_STEPS_PERCENT.forEach { step ->
                        FilterChoiceChip(
                            label = "${formatStepKgLabel(step)}kg",
                            selected = abs(draft.progressionStepKg - step) < 0.01,
                            onClick = { onUpdate(draft.copy(progressionStepKg = step)) },
                            selectedColor = colors.habit,
                            selectedTextColor = colors.onAccent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomSetsEditorSection(
    draft: TemplateExerciseDraft,
    onUpdate: (TemplateExerciseDraft) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val toggleText = when {
                draft.isCustomSetsExpanded -> "收起每组 ▾"
                draft.customSets.isNotEmpty() -> "自定义每组 (${draft.customSets.size}组) ▸"
                else -> "自定义每组 ▸"
            }
            Text(
                text = toggleText,
                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.workout,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        if (draft.isCustomSetsExpanded) {
                            onUpdate(draft.copy(isCustomSetsExpanded = false))
                        } else {
                            val seeded = if (draft.customSets.isNotEmpty()) {
                                draft.customSets
                            } else {
                                val count = (draft.setsText.toIntOrNull() ?: 3).coerceIn(1, 20)
                                val seedReps = (draft.repsText.toIntOrNull() ?: 8).coerceAtLeast(1).toString()
                                List(count) {
                                    PrescribedSetDraft(
                                        weightText = draft.weightText,
                                        repsText = seedReps,
                                    )
                                }
                            }
                            onUpdate(draft.copy(isCustomSetsExpanded = true, customSets = seeded))
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )

            if (draft.customSets.isNotEmpty()) {
                Text(
                    text = "恢复统一处方",
                    style = typography.caption.copy(fontWeight = FontWeight.Bold),
                    color = colors.textSecondary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            val firstSet = draft.customSets.firstOrNull()
                            onUpdate(
                                draft.copy(
                                    isCustomSetsExpanded = false,
                                    customSets = emptyList(),
                                    setsText = draft.customSets.size.coerceAtLeast(1).toString(),
                                    weightText = firstSet?.weightText ?: draft.weightText,
                                    repsText = firstSet?.repsText ?: draft.repsText,
                                ),
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = draft.isCustomSetsExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                draft.customSets.forEachIndexed { setIndex, setDraft ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "第${setIndex + 1}组",
                            style = typography.caption.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary,
                            modifier = Modifier.width(40.dp),
                        )
                        TemplateCompactNumericInput(
                            value = setDraft.weightText,
                            placeholder = "kg",
                            keyboardType = KeyboardType.Decimal,
                            onValueChange = { raw ->
                                val next = draft.customSets.toMutableList()
                                next[setIndex] = setDraft.copy(weightText = sanitizeDecimalInput(raw))
                                onUpdate(draft.copy(customSets = next))
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "×",
                            style = typography.label,
                            color = colors.textMuted,
                        )
                        TemplateCompactNumericInput(
                            value = setDraft.repsText,
                            placeholder = "次",
                            keyboardType = KeyboardType.Number,
                            onValueChange = { raw ->
                                val next = draft.customSets.toMutableList()
                                next[setIndex] = setDraft.copy(repsText = sanitizeIntegerInput(raw))
                                onUpdate(draft.copy(customSets = next))
                            },
                            modifier = Modifier.weight(0.85f),
                        )
                        if (draft.customSets.size > 1) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceMuted)
                                    .clickable(role = Role.Button) {
                                        val next = draft.customSets.toMutableList().apply { removeAt(setIndex) }
                                        onUpdate(draft.copy(customSets = next))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "×",
                                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.textSecondary,
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(24.dp))
                        }
                    }
                }

                LoopLogPillButton(
                    text = "+ 加一组",
                    onClick = {
                        val last = draft.customSets.lastOrNull()
                        val added = PrescribedSetDraft(
                            weightText = last?.weightText ?: draft.weightText,
                            repsText = last?.repsText ?: draft.repsText.ifBlank { "8" },
                        )
                        onUpdate(draft.copy(customSets = draft.customSets + added))
                    },
                    style = LoopLogButtonStyle.MUTED,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun TemplatePrescriptionField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = typography.caption,
            color = colors.textMuted,
            maxLines = 1,
        )
        TemplateCompactNumericInput(
            value = value,
            placeholder = placeholder,
            keyboardType = keyboardType,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TemplateCompactNumericInput(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var isFocused by remember { mutableStateOf(false) }
    val borderColor = if (isFocused) colors.workout else colors.borderSubtle

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = typography.numericBody.copy(
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        ),
        cursorBrush = SolidColor(colors.workout),
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { isFocused = it.isFocused },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = typography.numericBody,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                    )
                }
                innerTextField()
            }
        },
    )
}

private fun formatStepKgLabel(stepKg: Double): String =
    if (abs(stepKg - stepKg.roundToInt()) < 0.01) {
        stepKg.roundToInt().toString()
    } else {
        stepKg.toString()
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
 * Exercise picker sheet used when adding or swapping an exercise in live workouts or templates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<ExerciseItemUi>,
    onSelectExercise: (exerciseId: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "添加动作",
    preferredMuscleGroup: MuscleGroup? = null,
    excludeExerciseId: String? = null,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val baseExercises = remember(exercises, excludeExerciseId) {
        if (excludeExerciseId == null) exercises else exercises.filterNot { it.id == excludeExerciseId }
    }
    val hasPreferredMatches = remember(baseExercises, preferredMuscleGroup) {
        preferredMuscleGroup != null && baseExercises.any { it.muscleGroup == preferredMuscleGroup }
    }
    var selectedGroup by remember(preferredMuscleGroup, hasPreferredMatches) {
        mutableStateOf(if (hasPreferredMatches) preferredMuscleGroup else null)
    }

    val filtered = remember(baseExercises, selectedGroup, preferredMuscleGroup) {
        val matching = if (selectedGroup == null) {
            baseExercises
        } else {
            baseExercises.filter { it.muscleGroup == selectedGroup }
        }
        if (preferredMuscleGroup == null) {
            matching
        } else {
            matching.sortedBy { if (it.muscleGroup == preferredMuscleGroup) 0 else 1 }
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
                    text = title,
                    style = typography.titleSm,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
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
                if (filtered.isEmpty()) {
                    item(key = "picker_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.canvas)
                                .padding(horizontal = 14.dp, vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "该肌群暂无其他可选动作，可切换「全部」查看",
                                style = typography.label,
                                color = colors.textSecondary,
                            )
                        }
                    }
                } else {
                    items(
                        items = filtered,
                        key = { it.id },
                    ) { exercise ->
                        val isPreferredMatch = preferredMuscleGroup != null &&
                            exercise.muscleGroup == preferredMuscleGroup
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
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = exercise.name,
                                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = exercise.muscleLabel,
                                    style = typography.caption,
                                    color = colors.workout,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.workoutSoft)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                                if (isPreferredMatch) {
                                    Text(
                                        text = "同肌群推荐",
                                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                        color = colors.habit,
                                        maxLines = 1,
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

private val WEEKDAY_FULL_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
private val WEEKDAY_SHORT_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * Bottom sheet for choosing a science-backed built-in workout plan or building
 * a custom fixed-weekly / rolling-cycle schedule.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutPlanSheet(
    activePlanId: String?,
    sourcePlan: WorkoutPlan?,
    onSaveGuidedPlan: (BuiltInPlanBundle) -> Unit,
    templates: List<TrainTemplateUi>,
    onActivateBuiltInPlan: (planId: String) -> Unit,
    onSaveCustomPlan: (WorkoutPlan) -> Unit,
    onClearActivePlan: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableIntStateOf(if (sourcePlan == null) 0 else 2) }
    var confirmClearPlan by remember { mutableStateOf(false) }

    // Custom schedule state
    var customPlanName by remember { mutableStateOf(sourcePlan?.name ?: "我的自定义计划") }
    var customMode by remember { mutableStateOf(sourcePlan?.scheduleMode ?: PlanScheduleMode.FIXED_WEEKLY) }
    val weeklyTemplateIds = remember {
        mutableStateListOf<String?>().apply {
            repeat(7) { day ->
                add(sourcePlan?.takeIf { it.scheduleMode == PlanScheduleMode.FIXED_WEEKLY }
                    ?.slots?.find { it.dayKey == day + 1 }?.templateId)
            }
        }
    }
    val cycleTemplateIds = remember {
        mutableStateListOf<String?>().apply {
            if (sourcePlan?.scheduleMode == PlanScheduleMode.ROLLING_CYCLE) {
                addAll(sourcePlan.slots.sortedBy { it.dayKey }.map { it.templateId })
            } else if (templates.isNotEmpty()) {
                add(templates.first().id)
                add(null)
            } else {
                add(null)
                add(null)
            }
        }
    }
    var expandedWeeklyIndex by remember { mutableIntStateOf(-1) }
    var expandedCycleIndex by remember { mutableIntStateOf(-1) }

    val templateById = remember(templates) { templates.associateBy(TrainTemplateUi::id) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "训练计划与排期",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "关闭",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(colors.surfaceMuted)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("帮我排", "内置计划", "自定义排期").forEachIndexed { index, title ->
                    val isSelected = selectedTab == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.workout else colors.surfaceMuted)
                            .clickable(role = Role.Tab) { selectedTab = index }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = title,
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isSelected) colors.onAccent else colors.textSecondary,
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                GuidedPlanForm(replacing = sourcePlan != null) {
                    onSaveGuidedPlan(it)
                    onDismiss()
                }
            } else if (selectedTab == 1) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = BuiltInPlanSeeds.bundles,
                        key = { it.plan.id },
                    ) { bundle ->
                        val plan = bundle.plan
                        val isActive = activePlanId == plan.id
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.canvas)
                                .border(
                                    width = if (isActive) 1.5.dp else 1.dp,
                                    color = if (isActive) colors.workout else colors.borderSubtle,
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = plan.name,
                                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isActive) {
                                        Text(
                                            text = "当前启用 ✓",
                                            style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                            color = colors.habit,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.habitSoft)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                    Text(
                                        text = plan.cadenceBadge,
                                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                        color = colors.workout,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.workoutSoft)
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }

                            // Mini 7-day / cycle slot preview chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                plan.slots.forEach { slot ->
                                    val isRest = slot.templateId == null
                                    val dayCaption = if (plan.scheduleMode == PlanScheduleMode.FIXED_WEEKLY) {
                                        WEEKDAY_SHORT_LABELS.getOrElse(slot.dayKey - 1) { "${slot.dayKey}" }
                                    } else {
                                        "D${slot.dayKey + 1}"
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isRest) colors.surfaceMuted else colors.workoutSoft)
                                            .padding(vertical = 5.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Text(
                                            text = dayCaption,
                                            style = typography.caption.copy(
                                                fontSize = 10.sp,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = colors.textMuted,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = slot.shortLabel,
                                            style = typography.caption.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            ),
                                            color = if (isRest) colors.textMuted else colors.workout,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Text(
                                text = plan.scienceSummary,
                                style = typography.caption.copy(fontWeight = FontWeight.Medium),
                                color = colors.textSecondary,
                            )

                            LoopLogPillButton(
                                text = if (isActive) "重新启用此计划" else "启用此计划",
                                onClick = {
                                    onActivateBuiltInPlan(plan.id)
                                    onDismiss()
                                },
                                style = if (isActive) LoopLogButtonStyle.SOFT_OUTLINED else LoopLogButtonStyle.PRIMARY,
                                accentColor = colors.workout,
                                softAccentColor = colors.workoutSoft,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 10.dp),
                            )
                        }
                    }

                    if (activePlanId != null) {
                        item(key = "clear_active_plan") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(if (confirmClearPlan) colors.danger.copy(alpha = 0.12f) else colors.surfaceMuted)
                                    .clickable(role = Role.Button) {
                                        if (confirmClearPlan) {
                                            onClearActivePlan()
                                            onDismiss()
                                        } else {
                                            confirmClearPlan = true
                                        }
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (confirmClearPlan) "再次点击确认停用当前计划" else "停用当前计划",
                                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (confirmClearPlan) colors.danger else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            } else {
                // Tab 2: 自定义排期
                val activeTemplateIds = if (customMode == PlanScheduleMode.FIXED_WEEKLY) {
                    weeklyTemplateIds.toList()
                } else {
                    cycleTemplateIds.toList()
                }
                val hasWorkoutSlot = activeTemplateIds.any { tid -> tid != null && templateById.containsKey(tid) }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "custom_plan_name") {
                        TrainOutlinedTextField(
                            value = customPlanName,
                            onValueChange = { customPlanName = it },
                            placeholder = "我的自定义计划",
                        )
                    }

                    item(key = "custom_mode_toggle") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChoiceChip(
                                label = "按星期排期",
                                selected = customMode == PlanScheduleMode.FIXED_WEEKLY,
                                onClick = {
                                    customMode = PlanScheduleMode.FIXED_WEEKLY
                                    expandedCycleIndex = -1
                                },
                                selectedColor = colors.workout,
                                selectedTextColor = colors.onAccent,
                                modifier = Modifier.weight(1f),
                            )
                            FilterChoiceChip(
                                label = "滚动循环",
                                selected = customMode == PlanScheduleMode.ROLLING_CYCLE,
                                onClick = {
                                    customMode = PlanScheduleMode.ROLLING_CYCLE
                                    expandedWeeklyIndex = -1
                                },
                                selectedColor = colors.workout,
                                selectedTextColor = colors.onAccent,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (templates.isEmpty()) {
                        item(key = "custom_no_templates_hint") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.medSoft)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "当前还没有可用训练模板，请先切换到「科学计划」启用一套计划，或返回主页点击「+ 新建」创建模板。",
                                    style = typography.caption.copy(fontWeight = FontWeight.Bold),
                                    color = colors.med,
                                )
                            }
                        }
                    }

                    if (customMode == PlanScheduleMode.FIXED_WEEKLY) {
                        items(count = 7, key = { "weekly_slot_$it" }) { idx ->
                            val assignedTpl = weeklyTemplateIds[idx]?.let(templateById::get)
                            ScheduleSlotPickerRow(
                                dayTitle = WEEKDAY_FULL_LABELS[idx],
                                assignedTemplate = assignedTpl,
                                templates = templates,
                                isExpanded = expandedWeeklyIndex == idx,
                                onToggleExpand = {
                                    expandedWeeklyIndex = if (expandedWeeklyIndex == idx) -1 else idx
                                },
                                onSelectTemplate = { selectedId ->
                                    weeklyTemplateIds[idx] = selectedId
                                    expandedWeeklyIndex = -1
                                },
                            )
                        }
                    } else {
                        item(key = "rolling_presets") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "快捷节律预设",
                                    style = typography.caption.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textSecondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "练一休一" to (1 to 1),
                                        "练二休一" to (2 to 1),
                                        "练三休一" to (3 to 1),
                                    ).forEach { (presetLabel, pattern) ->
                                        FilterChoiceChip(
                                            label = presetLabel,
                                            selected = false,
                                            onClick = {
                                                val (onDays, offDays) = pattern
                                                cycleTemplateIds.clear()
                                                repeat(onDays) { i ->
                                                    val tid = templates.getOrNull(i % templates.size.coerceAtLeast(1))?.id
                                                    cycleTemplateIds.add(tid)
                                                }
                                                repeat(offDays) {
                                                    cycleTemplateIds.add(null)
                                                }
                                                expandedCycleIndex = -1
                                            },
                                            selectedColor = colors.workout,
                                            selectedTextColor = colors.onAccent,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        items(count = cycleTemplateIds.size, key = { "cycle_slot_$it" }) { idx ->
                            val assignedTpl = cycleTemplateIds[idx]?.let(templateById::get)
                            ScheduleSlotPickerRow(
                                dayTitle = "第 ${idx + 1} 天",
                                assignedTemplate = assignedTpl,
                                templates = templates,
                                isExpanded = expandedCycleIndex == idx,
                                onToggleExpand = {
                                    expandedCycleIndex = if (expandedCycleIndex == idx) -1 else idx
                                },
                                onSelectTemplate = { selectedId ->
                                    cycleTemplateIds[idx] = selectedId
                                    expandedCycleIndex = -1
                                },
                                onRemoveDay = if (cycleTemplateIds.size > 2) {
                                    {
                                        cycleTemplateIds.removeAt(idx)
                                        if (expandedCycleIndex == idx) {
                                            expandedCycleIndex = -1
                                        } else if (expandedCycleIndex > idx) {
                                            expandedCycleIndex -= 1
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                        }

                        item(key = "add_cycle_day") {
                            LoopLogPillButton(
                                text = "+ 添加循环日",
                                onClick = { cycleTemplateIds.add(null) },
                                style = LoopLogButtonStyle.SOFT_OUTLINED,
                                accentColor = colors.workout,
                                softAccentColor = colors.workoutSoft,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 8.dp),
                            )
                        }
                    }
                }

                LoopLogPillButton(
                    text = if (hasWorkoutSlot) "保存并启用排期" else "保存并启用排期（请至少安排 1 个训练日）",
                    onClick = {
                        val safeName = customPlanName.trim().ifEmpty { "我的自定义计划" }
                        val slots = if (customMode == PlanScheduleMode.FIXED_WEEKLY) {
                            (0 until 7).map { idx ->
                                val tpl = weeklyTemplateIds[idx]?.let(templateById::get)
                                WorkoutPlanSlot(
                                    dayKey = idx + 1,
                                    templateId = tpl?.id,
                                    shortLabel = tpl?.splitShort?.ifBlank { tpl.name.take(2) }?.ifBlank { "练" } ?: "休",
                                )
                            }
                        } else {
                            cycleTemplateIds.mapIndexed { idx, tid ->
                                val tpl = tid?.let(templateById::get)
                                WorkoutPlanSlot(
                                    dayKey = idx,
                                    templateId = tpl?.id,
                                    shortLabel = tpl?.splitShort?.ifBlank { tpl.name.take(2) }?.ifBlank { "练" } ?: "休",
                                )
                            }
                        }
                        val workoutCount = slots.count { it.templateId != null }
                        val restCount = slots.size - workoutCount
                        val badge = if (customMode == PlanScheduleMode.FIXED_WEEKLY) {
                            "一周 $workoutCount 练"
                        } else {
                            "练${workoutCount}休${restCount}"
                        }
                        val summary = if (customMode == PlanScheduleMode.FIXED_WEEKLY) {
                            "自定义按星期排期 · 每周 $workoutCount 次训练"
                        } else {
                            "自定义 ${slots.size} 天滚动循环 · ${workoutCount} 练 ${restCount} 休"
                        }
                        onSaveCustomPlan(
                            WorkoutPlan(
                                id = "custom_${System.currentTimeMillis()}",
                                name = safeName,
                                cadenceBadge = badge,
                                scienceSummary = summary,
                                scheduleMode = customMode,
                                startDateIso = sourcePlan?.takeIf { it.scheduleMode == customMode }
                                    ?.startDateIso?.takeIf { it.isNotBlank() } ?: LocalDate.now().toString(),
                                slots = slots,
                                isCustom = true,
                                followProgress = sourcePlan?.followProgress == true &&
                                    customMode == PlanScheduleMode.ROLLING_CYCLE,
                            ),
                        )
                        onDismiss()
                    },
                    enabled = hasWorkoutSlot,
                    style = LoopLogButtonStyle.PRIMARY,
                    accentColor = colors.workout,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleSlotPickerRow(
    dayTitle: String,
    assignedTemplate: TrainTemplateUi?,
    templates: List<TrainTemplateUi>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectTemplate: (String?) -> Unit,
    onRemoveDay: (() -> Unit)? = null,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val isRest = assignedTemplate == null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.canvas)
            .border(
                width = if (isExpanded) 1.5.dp else 1.dp,
                color = if (isExpanded) colors.workout else colors.borderSubtle,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(role = Role.Button, onClick = onToggleExpand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = dayTitle,
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textSecondary,
                    modifier = Modifier.width(52.dp),
                )
                if (isRest) {
                    Text(
                        text = "休息日",
                        style = typography.body.copy(fontWeight = FontWeight.Bold),
                        color = colors.textMuted,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SplitTagBadge(splitShort = assignedTemplate.splitShort, size = 24.dp)
                        Text(
                            text = assignedTemplate.name,
                            style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isExpanded) "收起 ▾" else "选择 ▸",
                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.workout,
                )
                if (onRemoveDay != null) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceMuted)
                            .clickable(role = Role.Button, onClick = onRemoveDay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "×",
                            style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChoiceChip(
                    label = "休息日",
                    selected = assignedTemplate == null,
                    onClick = { onSelectTemplate(null) },
                    selectedColor = colors.textSecondary,
                    selectedTextColor = colors.surface,
                )
                templates.forEach { tpl ->
                    FilterChoiceChip(
                        label = "${tpl.splitShort} · ${tpl.name}",
                        selected = assignedTemplate?.id == tpl.id,
                        onClick = { onSelectTemplate(tpl.id) },
                        selectedColor = colors.workout,
                        selectedTextColor = colors.onAccent,
                    )
                }
            }
        }
    }
}
