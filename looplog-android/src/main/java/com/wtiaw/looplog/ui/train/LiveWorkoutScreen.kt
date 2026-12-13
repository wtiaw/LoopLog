package com.wtiaw.looplog.ui.train

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.CheckmarkAnimatedIcon
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogMotion
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.StopwatchIcon
import com.wtiaw.looplog.designsystem.rememberSeamlessPulse
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic

private val COL_SET_INDEX_WIDTH = 28.dp
private val COL_PREV_WIDTH = 66.dp
private val COL_CHECK_WIDTH = 48.dp

/**
 * Full-screen immersive live workout recording screen with elapsed timer,
 * 5-column aligned set tables, jelly check pills, exercise picker,
 * sliding floating rest countdown bar, and completion summary sheet.
 */
@Composable
fun LiveWorkoutScreen(
    state: LiveWorkoutUiState,
    callbacks: LiveWorkoutCallbacks,
    availableExercises: List<ExerciseItemUi> = DefaultExerciseLibraryItems,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    var showExercisePicker by remember { mutableStateOf(false) }
    var replacingExercise by remember { mutableStateOf<LiveExerciseUi?>(null) }
    var showSummarySheet by remember { mutableStateOf(false) }

    BackHandler(enabled = !showExercisePicker && replacingExercise == null && !showSummarySheet) {
        callbacks.onCollapse()
    }

    val summaryStats = remember(state.exercises) {
        var completedSets = 0
        var totalVolume = 0.0
        for (exercise in state.exercises) {
            for (set in exercise.sets) {
                if (!set.completed) continue
                completedSets++
                val weight = set.weightText.toDoubleOrNull() ?: 0.0
                val reps = set.repsText.toIntOrNull() ?: 0
                if (weight > 0.0 && reps > 0) {
                    totalVolume += weight * reps
                }
            }
        }
        completedSets to totalVolume
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiveWorkoutTopBar(
                title = state.title,
                elapsedSec = state.elapsedSec,
                completedSets = summaryStats.first,
                totalSets = state.exercises.sumOf { it.sets.size },
                completedVolumeKg = state.completedVolumeKg,
                targetVolumeKg = state.targetVolumeKg,
                isFreeWorkout = state.isFreeWorkout,
                onCollapse = callbacks.onCollapse,
                onOpenSummary = { showSummarySheet = true },
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = if (state.restTimer.isRunning) 128.dp else 40.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = state.exercises,
                    key = { _, ex -> ex.sessionExerciseId },
                ) { index, exercise ->
                    LiveExerciseCard(
                        index = index,
                        exercise = exercise,
                        onUpdateSet = { setId, weightKg, reps, completed, triggerRestSec ->
                            callbacks.onUpdateSet(
                                setId,
                                weightKg,
                                reps,
                                completed,
                                triggerRestSec,
                                exercise.name,
                            )
                        },
                        onAddSet = { callbacks.onAddSet(exercise.sessionExerciseId) },
                        onReplaceExercise = { replacingExercise = exercise },
                    )
                }

                item(key = "live_add_exercise") {
                    LoopLogPillButton(
                        text = "+ 添加动作",
                        onClick = { showExercisePicker = true },
                        style = LoopLogButtonStyle.SOFT_OUTLINED,
                        accentColor = colors.workout,
                        softAccentColor = colors.workoutSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                    )
                }
            }
        }

        // Floating Rest Countdown Bar
        AnimatedVisibility(
            visible = state.restTimer.isRunning,
            enter = slideInVertically(
                animationSpec = LoopLogMotion.restBarOffsetSpring(),
                initialOffsetY = { fullHeight -> fullHeight + 48 },
            ) + fadeIn(animationSpec = LoopLogMotion.restBarSpring()),
            exit = slideOutVertically(
                animationSpec = LoopLogMotion.restBarOffsetSpring(),
                targetOffsetY = { fullHeight -> fullHeight + 48 },
            ) + fadeOut(animationSpec = LoopLogMotion.restBarSpring()),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            FloatingRestTimerBar(
                restTimer = state.restTimer,
                onAdjustRest = callbacks.onAdjustRest,
                onSkipRest = callbacks.onSkipRest,
            )
        }
    }

    if (showExercisePicker) {
        ExercisePickerSheet(
            exercises = availableExercises.ifEmpty { DefaultExerciseLibraryItems },
            onSelectExercise = { exerciseId -> callbacks.onAddExercise(exerciseId) },
            onDismiss = { showExercisePicker = false },
        )
    }

    replacingExercise?.let { target ->
        val exercises = availableExercises.ifEmpty { DefaultExerciseLibraryItems }
        val resolvedGroup = target.muscleGroup
            ?: exercises.firstOrNull { it.id == target.exerciseId }?.muscleGroup
        ExercisePickerSheet(
            exercises = exercises,
            title = "替换动作 · ${target.name}",
            preferredMuscleGroup = resolvedGroup,
            excludeExerciseId = target.exerciseId,
            onSelectExercise = { newExerciseId ->
                callbacks.onReplaceExercise(target.sessionExerciseId, newExerciseId)
            },
            onDismiss = { replacingExercise = null },
        )
    }

    if (showSummarySheet) {
        WorkoutSummarySheet(
            completedSets = summaryStats.first,
            totalVolumeKg = summaryStats.second,
            elapsedSec = state.elapsedSec,
            linkedHabitName = state.linkedHabitName,
            isFreeWorkout = state.isFreeWorkout,
            defaultTitle = state.title,
            onConfirmFinish = { templateName ->
                showSummarySheet = false
                callbacks.onFinishWorkout(templateName)
            },
            onDiscardWorkout = {
                showSummarySheet = false
                callbacks.onDiscardWorkout()
            },
            onDismiss = { showSummarySheet = false },
        )
    }
}

@Composable
private fun LiveWorkoutTopBar(
    title: String,
    elapsedSec: Int,
    completedSets: Int,
    totalSets: Int,
    completedVolumeKg: Double,
    targetVolumeKg: Double,
    isFreeWorkout: Boolean,
    onCollapse: () -> Unit,
    onOpenSummary: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val pulse by rememberSeamlessPulse(label = "LiveElapsedPulse")
    val hasTarget = !isFreeWorkout && targetVolumeKg > 0.0
    val targetProgress = if (hasTarget) {
        (completedVolumeKg / targetVolumeKg).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = if (totalSets > 0) completedSets.toFloat() / totalSets else targetProgress,
        animationSpec = LoopLogMotion.waterFillSpring(),
        label = "LiveTopSetProgress",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LoopLogPillButton(
                    text = "收起",
                    onClick = onCollapse,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = typography.titleSm,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .graphicsLayer {
                                    val s = 0.85f + pulse * 0.28f
                                    scaleX = s
                                    scaleY = s
                                    alpha = 0.55f + pulse * 0.45f
                                }
                                .clip(CircleShape)
                                .background(colors.workout),
                        )
                        Text(
                            text = formatElapsedMmSs(elapsedSec),
                            style = typography.numericBody.copy(fontSize = typography.label.fontSize),
                            color = colors.workout,
                        )
                    }
                }
            }

            LoopLogPillButton(
                text = "完成",
                onClick = onOpenSummary,
                style = LoopLogButtonStyle.PRIMARY,
                accentColor = colors.habit,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // Live Volume Summary Strip (Completed / Target Volume)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (totalSets > 0) "$completedSets / $totalSets 组" else "已完成容量",
                    style = typography.caption.copy(fontWeight = FontWeight.Bold),
                    color = colors.textSecondary,
                )
                if (hasTarget) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = formatVolumeNumber(completedVolumeKg),
                            style = typography.numericBody,
                            color = if (targetProgress >= 1f) colors.habit else colors.workout,
                        )
                        Text(
                            text = "/ ${formatVolumeKg(targetVolumeKg)}",
                            style = typography.caption.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary,
                        )
                    }
                } else {
                    Text(
                        text = formatVolumeKg(completedVolumeKg),
                        style = typography.numericBody,
                        color = colors.workout,
                    )
                }
            }
            if (totalSets > 0 || hasTarget) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceMuted),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (totalSets > 0 && completedSets == totalSets) colors.habit else colors.workout),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveExerciseCard(
    index: Int,
    exercise: LiveExerciseUi,
    onUpdateSet: (
        setId: String,
        weightKg: Double,
        reps: Int,
        completed: Boolean,
        triggerRestSec: Int?,
    ) -> Unit,
    onAddSet: () -> Unit,
    onReplaceExercise: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        shape = LoopLogTheme.shapes.cardLarge,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Exercise header: Numbered title + muscle badge + StopwatchIcon + 休 XXs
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
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = "${index + 1}. ${exercise.name}",
                        style = typography.titleSm,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (exercise.muscleLabel.isNotBlank()) {
                        Text(
                            text = exercise.muscleLabel,
                            style = typography.caption,
                            color = colors.workout,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.workoutSoft)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RestDurationBadge(
                        restText = WorkoutLogic.formatRestDuration(exercise.restSec),
                    )
                    LoopLogPillButton(
                        text = "替换",
                        onClick = onReplaceExercise,
                        style = LoopLogButtonStyle.SOFT_OUTLINED,
                        accentColor = colors.workout,
                        softAccentColor = colors.workoutSoft,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Live exercise volume pill + Progressive Overload recommendation banner
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (exercise.completedVolumeKg > 0.0) colors.workoutSoft else colors.surfaceMuted,
                        )
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "本动作 ${formatVolumeKg(exercise.completedVolumeKg)}",
                        style = typography.caption.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (exercise.completedVolumeKg > 0.0) colors.workout else colors.textSecondary,
                        maxLines = 1,
                    )
                }

                if (!exercise.progressionHint.isNullOrBlank()) {
                    val hintBg = if (exercise.isDeload) {
                        colors.danger.copy(alpha = 0.12f)
                    } else {
                        colors.habitSoft
                    }
                    val hintFg = if (exercise.isDeload) {
                        colors.danger
                    } else {
                        colors.habit
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(hintBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = exercise.progressionHint,
                            style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                            color = hintFg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 5-column header row: 组 | 上次 | 重量 kg | 次数 | ✓
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SetColumnHeader(text = "组", modifier = Modifier.width(COL_SET_INDEX_WIDTH))
                SetColumnHeader(text = "上次", modifier = Modifier.width(COL_PREV_WIDTH))
                SetColumnHeader(text = "重量 kg", modifier = Modifier.weight(1f))
                SetColumnHeader(text = "次数", modifier = Modifier.weight(0.85f))
                SetColumnHeader(text = "✓", modifier = Modifier.width(COL_CHECK_WIDTH))
            }

            // Set rows
            exercise.sets.forEach { set ->
                LiveSetRow(
                    set = set,
                    restSec = exercise.restSec,
                    onUpdateSet = onUpdateSet,
                )
            }

            // Add Set button
            LoopLogPillButton(
                text = "+ 添加一组",
                onClick = onAddSet,
                style = LoopLogButtonStyle.MUTED,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SetColumnHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Text(
        text = text,
        modifier = modifier,
        textAlign = TextAlign.Center,
        style = typography.caption,
        color = colors.textMuted,
        maxLines = 1,
    )
}

@Composable
private fun LiveSetRow(
    set: LiveSetUi,
    restSec: Int,
    onUpdateSet: (
        setId: String,
        weightKg: Double,
        reps: Int,
        completed: Boolean,
        triggerRestSec: Int?,
    ) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    var weightInput by remember(set.id) { mutableStateOf(set.weightText) }
    var repsInput by remember(set.id) { mutableStateOf(set.repsText) }
    var weightFocused by remember(set.id) { mutableStateOf(false) }
    var repsFocused by remember(set.id) { mutableStateOf(false) }

    LaunchedEffect(set.weightText, weightFocused) {
        if (!weightFocused && set.weightText != weightInput) {
            weightInput = set.weightText
        }
    }
    LaunchedEffect(set.repsText, repsFocused) {
        if (!repsFocused && set.repsText != repsInput) {
            repsInput = set.repsText
        }
    }

    val rowBackground by animateColorAsState(
        targetValue = if (set.completed) {
            colors.habitSoft
        } else if (colors.isDark) {
            colors.surfaceMuted
        } else {
            colors.canvas
        },
        label = "SetRowBackground_${set.id}",
    )

    val parsedPrev = remember(set.prevText) { parsePrevWeightAndReps(set.prevText) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBackground)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Col 1: Set index
        Text(
            text = "${set.setIndex}",
            modifier = Modifier.width(COL_SET_INDEX_WIDTH),
            textAlign = TextAlign.Center,
            style = typography.numericBody,
            color = if (set.completed) colors.habit else colors.textSecondary,
        )

        // Col 2: Previous performance (tappable to pre-fill weight & reps)
        Box(
            modifier = Modifier
                .width(COL_PREV_WIDTH)
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (parsedPrev != null) {
                        Modifier.clickable(role = Role.Button) {
                            val (pw, pr) = parsedPrev
                            weightInput = pw
                            repsInput = pr
                            onUpdateSet(
                                set.id,
                                pw.toDoubleOrNull() ?: 0.0,
                                pr.toIntOrNull() ?: 0,
                                set.completed,
                                null,
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(vertical = 4.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = set.prevText.ifBlank { "—" },
                textAlign = TextAlign.Center,
                style = typography.caption.copy(fontFeatureSettings = "tnum"),
                color = if (set.completed) colors.habit.copy(alpha = 0.85f) else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Col 3: Weight kg input
        CompactNumericInput(
            value = weightInput,
            onValueChange = { raw ->
                val clean = sanitizeDecimalInput(raw)
                weightInput = clean
                onUpdateSet(
                    set.id,
                    clean.toDoubleOrNull() ?: 0.0,
                    repsInput.toIntOrNull() ?: 0,
                    set.completed,
                    null,
                )
            },
            isFocused = weightFocused,
            onFocusChange = { weightFocused = it },
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1f),
        )

        // Col 4: Reps input
        CompactNumericInput(
            value = repsInput,
            onValueChange = { raw ->
                val clean = sanitizeIntegerInput(raw)
                repsInput = clean
                onUpdateSet(
                    set.id,
                    weightInput.toDoubleOrNull() ?: 0.0,
                    clean.toIntOrNull() ?: 0,
                    set.completed,
                    null,
                )
            },
            isFocused = repsFocused,
            onFocusChange = { repsFocused = it },
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(0.85f),
        )

        // Col 5: Jelly completion check pill
        SetCheckPill(
            completed = set.completed,
            onToggle = {
                val nextCompleted = !set.completed
                onUpdateSet(
                    set.id,
                    weightInput.toDoubleOrNull() ?: 0.0,
                    repsInput.toIntOrNull() ?: 0,
                    nextCompleted,
                    if (nextCompleted) restSec else null,
                )
            },
            modifier = Modifier.width(COL_CHECK_WIDTH),
        )
    }
}

@Composable
private fun CompactNumericInput(
    value: String,
    onValueChange: (String) -> Unit,
    isFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) colors.workout else colors.borderSubtle,
        label = "NumericInputBorder",
    )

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
            .background(if (colors.isDark) colors.canvas else colors.surface)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { onFocusChange(it.isFocused) },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "0",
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

@Composable
private fun SetCheckPill(
    completed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1f,
        animationSpec = LoopLogMotion.jellyCheckSpring(),
        label = "SetCheckPressScale",
    )

    val jellyScale = remember { Animatable(1f) }
    var previousCompleted by remember { mutableStateOf(completed) }
    val checkDrawProgress = remember { Animatable(if (completed) 1f else 0f) }

    LaunchedEffect(completed) {
        if (completed && !previousCompleted) {
            jellyScale.snapTo(0.86f)
            checkDrawProgress.snapTo(0f)
            checkDrawProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 220),
            )
            jellyScale.animateTo(
                targetValue = 1.08f,
                animationSpec = LoopLogMotion.jellyCheckSpring(),
            )
            jellyScale.animateTo(
                targetValue = 1f,
                animationSpec = LoopLogMotion.jellyCheckSpring(),
            )
        } else if (completed) {
            checkDrawProgress.snapTo(1f)
        } else {
            checkDrawProgress.snapTo(0f)
        }
        previousCompleted = completed
    }

    val containerColor by animateColorAsState(
        targetValue = if (completed) {
            colors.habit
        } else if (colors.isDark) {
            colors.floatingBar
        } else {
            colors.surfaceMuted
        },
        label = "SetCheckContainerColor",
    )

    val combinedScale = pressScale * jellyScale.value

    Box(
        modifier = modifier
            .height(30.dp)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Checkbox,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (completed) {
            CheckmarkAnimatedIcon(
                progress = checkDrawProgress.value,
                size = 15.dp,
                tint = colors.onAccent,
            )
        } else {
            CheckmarkAnimatedIcon(
                progress = 1f,
                size = 14.dp,
                tint = colors.textMuted.copy(alpha = 0.7f),
                strokeWidthFactor = 2.4f,
            )
        }
    }
}

@Composable
private fun FloatingRestTimerBar(
    restTimer: RestTimerUi,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val pulse by rememberSeamlessPulse(label = "RestBarPulse")
    val restInk = Color(0xFF382719)
    val panel = Color(0xFFFFDFC1)
    val restAccent = Color(0xFFAE4218)

    val targetFraction = if (restTimer.totalSec > 0) {
        (restTimer.remainingSec.toFloat() / restTimer.totalSec.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = LoopLogMotion.restBarSpring(),
        label = "RestProgressFraction",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(26.dp),
                ambientColor = colors.cardShadow,
                spotColor = colors.cardShadow,
            ),
        shape = RoundedCornerShape(26.dp),
        color = panel,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Horizontal rest progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.7f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(restAccent),
                )
            }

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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .graphicsLayer {
                                val s = 0.85f + pulse * 0.28f
                                scaleX = s
                                scaleY = s
                                alpha = 0.55f + pulse * 0.45f
                            }
                            .clip(CircleShape)
                            .background(restAccent),
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StopwatchIcon(
                                size = 12.dp,
                                tint = restInk.copy(alpha = 0.78f),
                            )
                            Text(
                                text = if (restTimer.exerciseName.isNotBlank()) {
                                    "组间休息 · ${restTimer.exerciseName}"
                                } else {
                                    "组间休息"
                                },
                                style = typography.caption,
                                color = restInk.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = formatElapsedMmSs(restTimer.remainingSec),
                            style = typography.timer,
                            color = restInk,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RestBarActionPill(
                        text = "−15 秒",
                        containerColor = Color.White.copy(alpha = 0.7f),
                        contentColor = restInk,
                        onClick = { onAdjustRest(-15) },
                    )
                    RestBarActionPill(
                        text = "+15 秒",
                        containerColor = Color.White.copy(alpha = 0.7f),
                        contentColor = restInk,
                        onClick = { onAdjustRest(15) },
                    )
                    RestBarActionPill(
                        text = "跳过",
                        containerColor = restAccent,
                        contentColor = Color.White,
                        onClick = onSkipRest,
                    )
                }
            }
        }
    }
}

@Composable
private fun RestBarActionPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val typography = LoopLogTheme.typography
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = typography.label.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, name = "Live Workout - Light")
@Composable
private fun LiveWorkoutLightPreview() {
    LoopLogTheme(darkTheme = false) {
        LiveWorkoutScreen(
            state = sampleLiveWorkoutUiState(),
            callbacks = LiveWorkoutCallbacks(),
        )
    }
}

@Preview(showBackground = true, name = "Live Workout - Dark")
@Composable
private fun LiveWorkoutDarkPreview() {
    LoopLogTheme(darkTheme = true) {
        LiveWorkoutScreen(
            state = sampleLiveWorkoutUiState(),
            callbacks = LiveWorkoutCallbacks(),
        )
    }
}

private fun sampleLiveWorkoutUiState() = LiveWorkoutUiState(
    sessionId = "session-1",
    title = "推日 · 胸 / 肩 / 三头",
    splitShort = "推",
    elapsedSec = 2058,
    completedVolumeKg = 1390.0,
    targetVolumeKg = 2550.0,
    exercises = listOf(
        LiveExerciseUi(
            sessionExerciseId = "se-1",
            exerciseId = "barbell-bench-press",
            name = "平板杠铃卧推",
            muscleLabel = "胸",
            restSec = 50,
            sets = listOf(
                LiveSetUi("s1", 1, "75 × 10", "75", "10", true),
                LiveSetUi("s2", 2, "80 × 8", "80", "8", true),
                LiveSetUi("s3", 3, "80 × 8", "80", "8", false),
            ),
            completedVolumeKg = 1390.0,
            targetVolumeKg = 2030.0,
            progressionHint = "线性递增 +2.5kg（上次全组达标）",
            isDeload = false,
        ),
        LiveExerciseUi(
            sessionExerciseId = "se-2",
            exerciseId = "incline-dumbbell-press",
            name = "上斜哑铃卧推",
            muscleLabel = "胸",
            restSec = 75,
            sets = listOf(
                LiveSetUi("s4", 1, "26 × 10", "26", "10", false),
            ),
            completedVolumeKg = 0.0,
            targetVolumeKg = 520.0,
            progressionHint = "连续2次未达标 · 建议减载 -10% 恢复",
            isDeload = true,
        ),
    ),
    restTimer = RestTimerUi(
        isRunning = true,
        remainingSec = 62,
        totalSec = 90,
        exerciseName = "平板杠铃卧推",
    ),
    linkedHabitName = "力量训练",
    isFreeWorkout = false,
)
