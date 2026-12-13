package com.wtiaw.looplog.ui.habits

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wtiaw.looplog.ui.SummarySurface
import com.wtiaw.looplog.ui.SummaryTone
import kotlin.math.roundToInt
import com.wtiaw.looplog.designsystem.CheckmarkAnimatedIcon
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopCheckCell
import com.wtiaw.looplog.designsystem.LoopCheckState
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogMotion
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogSwipeActionContainer
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.PillCapsuleIcon
import com.wtiaw.looplog.designsystem.WaterDropIcon
import com.wtiaw.looplog.designsystem.WaterWaveProgressBar
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private val MATRIX_CELL_SIZE = 30.dp
private val MATRIX_CELL_GAP = 6.dp
private const val PAST_CELL_HINT = "长按过去日期可补卡或撤销"

@Composable
fun HabitsHomeScreen(
    state: HabitsScreenUiState,
    callbacks: HabitsScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    var showWaterLogDrawer by remember { mutableStateOf(false) }
    var showMedManageSheet by remember { mutableStateOf(false) }
    var showCreateTypeSheet by remember { mutableStateOf(false) }
    var editorRequest by remember { mutableStateOf<HabitEditorRequest?>(null) }

    val openHabitEditor: (MatrixHabitUi) -> Unit = { habit ->
        editorRequest = when (habit.presetType) {
            HabitPresetType.STANDARD_NUM -> HabitEditorRequest.Num(habit)
            HabitPresetType.WORKOUT_LINK -> HabitEditorRequest.WorkoutLink(habit)
            else -> HabitEditorRequest.Bool(habit)
        }
    }

    val visibleMatrixHabits = remember(state.matrixHabits, state.trainEnabled) {
        state.matrixHabits.filter { habit ->
            !(habit.presetType == HabitPresetType.WORKOUT_LINK && !state.trainEnabled)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: Title + Today Date + "+ 新建" (unified 42dp height across all tabs)
        item(key = "habits_header") {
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
                        text = "习惯",
                        style = typography.display,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = formatHabitHeaderDate(state.todayDate),
                        style = typography.label,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LoopLogPillButton(
                    text = "+ 新建",
                    onClick = { showCreateTypeSheet = true },
                    accentColor = colors.habit,
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                )
            }
        }

        // Pinned numerical widgets are already represented in the matrix.
        val planned = visibleMatrixHabits.size +
            listOfNotNull(state.waterCard, state.medCard?.takeIf { it.slots.isNotEmpty() }).size
        if (planned > 0) {
            item(key = "today_progress") {
                val waterDone = state.waterCard?.let { it.targetMl > 0 && it.todayMl >= it.targetMl } == true
                val medDone = state.medCard?.slots?.let { slots -> slots.isNotEmpty() && slots.all { it.done } } == true
                DailyProgress(
                    completed = visibleMatrixHabits.count { it.todayDone } + listOf(waterDone, medDone).count { it },
                    total = planned,
                )
            }
        }

        // Upper Zone 1: Slim 2-Row Water Card
        state.waterCard?.let { water ->
            item(key = "widget_water_${water.habitId}") {
                LoopLogSwipeActionContainer(
                    onEdit = { editorRequest = HabitEditorRequest.Water(water) },
                    onDelete = { callbacks.onDeleteHabit(water.habitId) },
                ) {
                    WaterWidgetCard(
                        water = water,
                        onOpenLogs = { showWaterLogDrawer = true },
                        onAddWater = callbacks.onAddWater,
                        onUndoWater = callbacks.onUndoWater,
                    )
                }
            }
        }

        // Upper Zone 2: Slim Medication Card
        state.medCard?.let { med ->
            item(key = "widget_med_${med.habitId}") {
                LoopLogSwipeActionContainer(
                    onEdit = { showMedManageSheet = true },
                    onDelete = { callbacks.onDeleteHabit(med.habitId) },
                ) {
                    MedWidgetCard(
                        med = med,
                        onToggleSlot = callbacks.onToggleMedSlot,
                        onManageClick = { showMedManageSheet = true },
                        onEditSlot = { slot ->
                            editorRequest = HabitEditorRequest.MedSlot(
                                existingSlot = slot,
                                existingCourseEndDateIso = med.courseEndDateIso,
                            )
                        },
                        onDeleteSlot = callbacks.onDeleteMedSlot,
                    )
                }
            }
        }

        // Upper Zone 3: Pinned Numerical Cards
        items(
            items = state.pinnedNumericals,
            key = { item -> "widget_num_${item.habitId}" },
        ) { item ->
            val editAction: () -> Unit = {
                state.matrixHabits.firstOrNull { it.habitId == item.habitId }?.let(openHabitEditor)
            }
            LoopLogSwipeActionContainer(
                onEdit = editAction,
                onDelete = { callbacks.onDeleteHabit(item.habitId) },
            ) {
                PinnedNumericalCard(
                    item = item,
                    onBump = { callbacks.onBumpNumerical(item.habitId, item.step) },
                    onEditClick = editAction,
                )
            }
        }

        val isCompletelyEmpty = state.waterCard == null &&
            state.medCard == null &&
            state.pinnedNumericals.isEmpty() &&
            visibleMatrixHabits.isEmpty()

        if (isCompletelyEmpty) {
            item(key = "habits_empty_state") {
                LoopLogCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 30.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.habitSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            HabitCheckIcon(size = 26.dp, tint = colors.habit)
                        }
                        Text(
                            text = "还没有习惯",
                            style = typography.titleSm,
                            color = colors.textPrimary,
                        )
                        LoopLogPillButton(
                            text = "+ 新建习惯",
                            onClick = { showCreateTypeSheet = true },
                            accentColor = colors.habit,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        } else {
            // Lower Zone: Shared 5-Day Date Ruler + Loop Matrix
            item(key = "habits_matrix_card") {
                HabitMatrixCard(
                    state = state,
                    visibleHabits = visibleMatrixHabits,
                    callbacks = callbacks,
                    onEditHabit = openHabitEditor,
                )
            }
        }
    }

    if (showWaterLogDrawer && state.waterCard != null) {
        WaterLogDrawerSheet(
            water = state.waterCard,
            onDeleteLog = callbacks.onDeleteWaterLog,
            onEditWater = {
                showWaterLogDrawer = false
                editorRequest = HabitEditorRequest.Water(state.waterCard)
            },
            onRemoveWater = {
                showWaterLogDrawer = false
                callbacks.onDeleteHabit(state.waterCard.habitId)
            },
            onDismiss = { showWaterLogDrawer = false },
        )
    }

    if (showMedManageSheet && state.medCard != null) {
        val med = state.medCard
        MedManageSheet(
            med = med,
            onAddSlot = {
                showMedManageSheet = false
                editorRequest = HabitEditorRequest.MedSlot(
                    existingSlot = null,
                    existingCourseEndDateIso = med.courseEndDateIso,
                )
            },
            onEditSlot = { slot ->
                showMedManageSheet = false
                editorRequest = HabitEditorRequest.MedSlot(
                    existingSlot = slot,
                    existingCourseEndDateIso = med.courseEndDateIso,
                )
            },
            onDeleteSlot = callbacks.onDeleteMedSlot,
            onRemoveWidget = {
                showMedManageSheet = false
                callbacks.onDeleteHabit(med.habitId)
            },
            onDismiss = { showMedManageSheet = false },
        )
    }

    if (showCreateTypeSheet) {
        CreateHabitTypeSheet(
            trainEnabled = state.trainEnabled,
            hasWaterWidget = state.hasWaterWidget,
            hasMedWidget = state.hasMedWidget,
            hasWorkoutLink = state.hasWorkoutLink,
            onSelectType = { type ->
                showCreateTypeSheet = false
                editorRequest = when (type) {
                    CreateHabitType.BOOL -> HabitEditorRequest.Bool(null)
                    CreateHabitType.NUM -> HabitEditorRequest.Num(null)
                    CreateHabitType.WATER -> HabitEditorRequest.Water(state.waterCard)
                    CreateHabitType.MED -> HabitEditorRequest.MedSlot(
                        existingSlot = null,
                        existingCourseEndDateIso = state.medCard?.courseEndDateIso,
                    )
                    CreateHabitType.WORKOUT_LINK -> HabitEditorRequest.WorkoutLink(
                        state.matrixHabits.firstOrNull { it.presetType == HabitPresetType.WORKOUT_LINK },
                    )
                }
            },
            onDismiss = { showCreateTypeSheet = false },
        )
    }

    editorRequest?.let { request ->
        val deleteAction: (() -> Unit)? = when (request) {
            is HabitEditorRequest.Bool -> request.existing?.let { h ->
                {
                    editorRequest = null
                    callbacks.onDeleteHabit(h.habitId)
                }
            }
            is HabitEditorRequest.Num -> request.existing?.let { h ->
                {
                    editorRequest = null
                    callbacks.onDeleteHabit(h.habitId)
                }
            }
            is HabitEditorRequest.Water -> request.existing?.let { w ->
                {
                    editorRequest = null
                    callbacks.onDeleteHabit(w.habitId)
                }
            }
            is HabitEditorRequest.MedSlot -> request.existingSlot?.let { slot ->
                {
                    editorRequest = null
                    callbacks.onDeleteMedSlot(slot.id)
                }
            }
            is HabitEditorRequest.WorkoutLink -> request.existing?.let { h ->
                {
                    editorRequest = null
                    callbacks.onDeleteHabit(h.habitId)
                }
            }
        }
        HabitEditorSheet(
            request = request,
            userWeightKg = state.userWeightKg,
            onSave = { payload ->
                callbacks.onCreateOrUpdateHabit(payload)
                editorRequest = null
            },
            onDelete = deleteAction,
            onDismiss = { editorRequest = null },
        )
    }
}

private data class WaterBurstParticle(
    val fromIcon: Boolean,
    val barFractionX: Float,
    val angleRad: Float,
    val distanceDp: Float,
    val radiusDp: Float,
    val colorSlot: Int,
    val isSparkle: Boolean,
    val delayFraction: Float,
)

private val WATER_BURST_PARTICLES = listOf(
    WaterBurstParticle(true, 0f, -2.55f, 24f, 3.0f, 0, false, 0.00f),
    WaterBurstParticle(true, 0f, -1.95f, 30f, 2.6f, 1, true, 0.03f),
    WaterBurstParticle(true, 0f, -1.20f, 26f, 3.2f, 2, false, 0.02f),
    WaterBurstParticle(true, 0f, -0.45f, 32f, 2.8f, 3, true, 0.05f),
    WaterBurstParticle(true, 0f, 0.35f, 28f, 2.5f, 0, false, 0.04f),
    WaterBurstParticle(true, 0f, 1.15f, 25f, 3.0f, 1, true, 0.01f),
    WaterBurstParticle(true, 0f, 2.05f, 27f, 2.4f, 2, false, 0.06f),
    WaterBurstParticle(true, 0f, 2.85f, 23f, 2.6f, 3, true, 0.03f),
    WaterBurstParticle(false, 0.25f, -2.10f, 26f, 2.8f, 0, true, 0.04f),
    WaterBurstParticle(false, 0.42f, -1.55f, 30f, 3.2f, 2, false, 0.07f),
    WaterBurstParticle(false, 0.58f, -1.15f, 28f, 2.7f, 1, true, 0.05f),
    WaterBurstParticle(false, 0.72f, -0.75f, 31f, 3.0f, 3, false, 0.08f),
    WaterBurstParticle(false, 0.85f, -0.45f, 25f, 2.6f, 0, true, 0.06f),
    WaterBurstParticle(false, 0.94f, -1.35f, 24f, 2.9f, 2, false, 0.09f),
)

@Composable
private fun DailyProgress(completed: Int, total: Int) {
    val palette = LoopLogTheme.colors
    val type = LoopLogTheme.typography
    val accent = if (palette.isDark) SummaryTone.Mint.light else SummaryTone.Mint.ink
    val progress = remember { Animatable(0f) }
    LaunchedEffect(completed, total) {
        progress.animateTo(completed.toFloat() / total, tween(560, easing = LinearOutSlowInEasing))
    }
    SummarySurface(SummaryTone.Mint) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("今日进度", style = type.label, color = palette.textPrimary)
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedContent(
                        targetState = completed,
                        label = "CompletedCount",
                        transitionSpec = {
                            val direction = if (targetState > initialState) 1 else -1
                            (slideInVertically { it * direction / 2 } + fadeIn()) togetherWith
                                (slideOutVertically { -it * direction / 2 } + fadeOut())
                        },
                    ) {
                        Text(
                            it.toString(), color = palette.textPrimary,
                            style = type.numericDisplay.copy(fontSize = 36.sp, lineHeight = 42.sp),
                        )
                    }
                    Text(
                        " / $total 项", style = type.label, color = palette.textPrimary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text(
                    if (completed == total) "今天全部完成" else "今日已打卡 $completed 项",
                    style = type.caption, color = accent,
                )
            }
            Box(Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                    val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(Color.White.copy(alpha = if (palette.isDark) .14f else .58f), style = stroke)
                    drawArc(accent, -90f, 360f * progress.value, false, style = stroke)
                }
                Text(
                    "${(completed * 100f / total).roundToInt()}%",
                    style = type.numericDisplay.copy(fontSize = 19.sp, lineHeight = 23.sp),
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun WaterWidgetCard(
    water: WaterCardUi,
    onOpenLogs: () -> Unit,
    onAddWater: (Int) -> Unit,
    onUndoWater: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val haptic = LocalHapticFeedback.current
    val isGoalReached = water.targetMl > 0 && water.todayMl >= water.targetMl

    val celebrationProgress = remember(water.habitId) { Animatable(0f) }
    val cardPulseScale = remember(water.habitId) { Animatable(1f) }
    var previousGoalReached by remember(water.habitId) { mutableStateOf(isGoalReached) }

    LaunchedEffect(isGoalReached) {
        if (isGoalReached && !previousGoalReached) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            launch {
                celebrationProgress.snapTo(0f)
                celebrationProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 850, easing = LinearOutSlowInEasing),
                )
            }
            launch {
                cardPulseScale.snapTo(1f)
                cardPulseScale.animateTo(1.028f, animationSpec = LoopLogMotion.jellyCheckSpring())
                cardPulseScale.animateTo(1f, animationSpec = LoopLogMotion.jellyCheckSpring())
            }
        }
        previousGoalReached = isGoalReached
    }

    val iconBoxBg by animateColorAsState(
        targetValue = if (isGoalReached) colors.habitSoft else colors.waterSoft,
        label = "WaterIconBg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isGoalReached) colors.habit else colors.water,
        label = "WaterIconTint",
    )
    val mlTextColor by animateColorAsState(
        targetValue = if (isGoalReached) colors.habit else colors.water,
        label = "WaterMlTextColor",
    )
    val barFillColor by animateColorAsState(
        targetValue = if (isGoalReached) colors.habit else colors.water,
        label = "WaterBarFillColor",
    )
    val barTrackColor by animateColorAsState(
        targetValue = if (isGoalReached) colors.habitSoft else colors.waterSoft,
        label = "WaterBarTrackColor",
    )
    val defaultBorderColor = if (colors.isDark) colors.borderSubtle else colors.habit.copy(alpha = 0f)
    val cardBorderColor by animateColorAsState(
        targetValue = if (isGoalReached) colors.habit.copy(alpha = 0.28f) else defaultBorderColor,
        label = "WaterCardBorderColor",
    )
    val cardBorder = if (cardBorderColor.alpha > 0.005f) {
        BorderStroke(if (isGoalReached) 1.25.dp else 1.dp, cardBorderColor)
    } else {
        null
    }

    val animatedMl by animateIntAsState(
        targetValue = water.todayMl,
        animationSpec = LoopLogMotion.waterFillSpring(),
        label = "WaterMlCount",
    )
    val progress = if (water.targetMl > 0) {
        (water.todayMl.toFloat() / water.targetMl.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val steps = remember(water.steps) {
        val base = water.steps.filter { it > 0 }
        when {
            base.size >= 3 -> base.take(3)
            base.size == 2 -> base + 500
            base.size == 1 -> base + listOf(300, 500)
            else -> listOf(200, 300, 500)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardPulseScale.value
                scaleY = cardPulseScale.value
            },
    ) {
        LoopLogCard(
            modifier = Modifier.fillMaxWidth(),
            border = cardBorder,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Row 1: Clickable header opening WaterLogDrawerSheet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenLogs)
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBoxBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            WaterDropIcon(size = 17.dp, tint = iconTint)
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isGoalReached,
                            enter = scaleIn(
                                initialScale = 0.5f,
                                animationSpec = LoopLogMotion.jellyCheckSpring(),
                            ) + fadeIn(),
                            exit = scaleOut(targetScale = 0.5f) + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 3.dp, y = 3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(colors.habit)
                                    .border(1.5.dp, colors.surface, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                CheckmarkAnimatedIcon(
                                    visible = true,
                                    size = 8.dp,
                                    tint = colors.onAccent,
                                    strokeWidthFactor = 3.4f,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "每日喝水",
                                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                )
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isGoalReached,
                                    enter = scaleIn(
                                        initialScale = 0.78f,
                                        animationSpec = LoopLogMotion.jellyCheckSpring(),
                                    ) + fadeIn(),
                                    exit = scaleOut(targetScale = 0.82f) + fadeOut(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.habitSoft)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "✓ 已达标",
                                            style = typography.caption.copy(
                                                fontSize = 10.spCompat(),
                                                fontWeight = FontWeight.ExtraBold,
                                            ),
                                            color = colors.habit,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$animatedMl / ${water.targetMl} ml ›",
                                style = typography.numericBody,
                                color = mlTextColor,
                                maxLines = 1,
                            )
                        }
                        WaterWaveProgressBar(
                            progress = progress,
                            height = 9.dp,
                            fillColor = barFillColor,
                            trackColor = barTrackColor,
                        )
                    }
                }

                // Row 2: 3 uniform customizable step pills + circular undo button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    steps.forEach { stepMl ->
                        LoopLogPillButton(
                            text = "+${stepMl}ml",
                            onClick = { onAddWater(stepMl) },
                            modifier = Modifier.weight(1f),
                            style = LoopLogButtonStyle.SOFT,
                            accentColor = barFillColor,
                            softAccentColor = barTrackColor,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .alpha(if (water.logs.isNotEmpty()) 1f else 0.45f)
                            .clip(CircleShape)
                            .background(colors.surfaceMuted)
                            .clickable(
                                enabled = water.logs.isNotEmpty(),
                                role = Role.Button,
                                onClick = onUndoWater,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "↺",
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }

        val burst = celebrationProgress.value
        if (burst > 0f && burst < 1f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val iconCenter = Offset(30.dp.toPx(), 29.dp.toPx())
                val barStartX = 56.dp.toPx()
                val barEndX = (size.width - 14.dp.toPx()).coerceAtLeast(barStartX + 1f)
                val barY = 39.dp.toPx()
                val gravityPx = 6.dp.toPx()
                val sparkleStroke = 1.6.dp.toPx()

                WATER_BURST_PARTICLES.forEach { p ->
                    val span = 1f - p.delayFraction
                    if (span <= 0f) return@forEach
                    val localT = ((burst - p.delayFraction) / span).coerceIn(0f, 1f)
                    if (localT <= 0f || localT >= 1f) return@forEach

                    val inv = 1f - localT
                    val easeOut = 1f - inv * inv * inv
                    val fadeIn = (localT / 0.12f).coerceIn(0f, 1f)
                    val alpha = (fadeIn * inv * 1.15f).coerceIn(0f, 0.95f)
                    if (alpha <= 0.01f) return@forEach

                    val origin = if (p.fromIcon) {
                        iconCenter
                    } else {
                        Offset(barStartX + (barEndX - barStartX) * p.barFractionX, barY)
                    }
                    val dist = p.distanceDp.dp.toPx() * easeOut
                    val cx = origin.x + cos(p.angleRad) * dist
                    val cy = origin.y + sin(p.angleRad) * dist + gravityPx * localT * localT

                    val baseColor = when (p.colorSlot) {
                        0 -> colors.habit
                        1 -> colors.water
                        2 -> colors.med
                        else -> colors.workout
                    }.copy(alpha = alpha)

                    val radiusPx = p.radiusDp.dp.toPx() * (0.65f + 0.35f * inv)
                    if (p.isSparkle) {
                        val arm = radiusPx * 1.45f
                        drawLine(
                            color = baseColor,
                            start = Offset(cx - arm, cy),
                            end = Offset(cx + arm, cy),
                            strokeWidth = sparkleStroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = baseColor,
                            start = Offset(cx, cy - arm),
                            end = Offset(cx, cy + arm),
                            strokeWidth = sparkleStroke,
                            cap = StrokeCap.Round,
                        )
                    } else {
                        drawCircle(
                            color = baseColor,
                            radius = radiusPx,
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MedWidgetCard(
    med: MedCardUi,
    onToggleSlot: (String) -> Unit,
    onManageClick: () -> Unit,
    onEditSlot: (MedSlotUi) -> Unit,
    onDeleteSlot: (String) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val doneCount = remember(med.slots) { med.slots.count { it.done } }

    val badgeBg by animateColorAsState(
        targetValue = if (med.slots.isNotEmpty() && doneCount == med.slots.size) colors.habitSoft else colors.medSoft,
        label = "MedBadgeBg",
    )
    val badgeText by animateColorAsState(
        targetValue = if (med.slots.isNotEmpty() && doneCount == med.slots.size) colors.habit else colors.med,
        label = "MedBadgeText",
    )
    val badgeScale = remember { Animatable(1f) }
    var lastDoneCount by remember { mutableStateOf(doneCount) }
    LaunchedEffect(doneCount) {
        if (doneCount != lastDoneCount) {
            lastDoneCount = doneCount
            badgeScale.snapTo(1.16f)
            badgeScale.animateTo(1f, animationSpec = LoopLogMotion.jellyCheckSpring())
        }
    }

    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onManageClick)
                    .padding(vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.medSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        PillCapsuleIcon(size = 18.dp, tint = colors.med)
                    }
                    Text(
                        text = "定时用药",
                        style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = badgeScale.value
                                scaleY = badgeScale.value
                            }
                            .clip(CircleShape)
                            .background(badgeBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        AnimatedContent(
                            targetState = doneCount,
                            transitionSpec = {
                                if (targetState > initialState) {
                                    (slideInVertically { it / 2 } + fadeIn()) togetherWith
                                        (slideOutVertically { -it / 2 } + fadeOut())
                                } else {
                                    (slideInVertically { -it / 2 } + fadeIn()) togetherWith
                                        (slideOutVertically { it / 2 } + fadeOut())
                                }
                            },
                            label = "MedDoneCounter",
                        ) { count ->
                            Text(
                                text = "$count / ${med.slots.size}",
                                style = typography.numericBody.copy(fontSize = 12.spCompat()),
                                color = badgeText,
                            )
                        }
                    }
                }
            }

            if (med.slots.isEmpty()) {
                Text(
                    text = "暂无用药时段",
                    style = typography.caption,
                    color = colors.textMuted,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            } else {
                med.slots.forEach { slot ->
                    LoopLogSwipeActionContainer(
                        cornerRadius = 13.dp,
                        onEdit = { onEditSlot(slot) },
                        onDelete = { onDeleteSlot(slot.id) },
                    ) {
                        MedSlotRow(
                            planTime = slot.planTime,
                            sceneLabel = slot.sceneLabel,
                            itemsSummary = slot.itemsSummary,
                            done = slot.done,
                            actualTime = slot.actualTime,
                            isDue = slot.isDue,
                            onToggle = { onToggleSlot(slot.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MedSlotRow(
    planTime: String,
    sceneLabel: String,
    itemsSummary: String,
    done: Boolean,
    actualTime: String?,
    isDue: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val haptic = LocalHapticFeedback.current
    val targetBg = when {
        done -> colors.habitSoft
        isDue -> colors.workoutSoft
        else -> colors.surfaceMuted
    }
    val rowBg by animateColorAsState(targetValue = targetBg, label = "MedSlotBg")
    val rowScale = remember { Animatable(1f) }
    var previousDone by remember { mutableStateOf(done) }
    LaunchedEffect(done) {
        if (done != previousDone) {
            previousDone = done
            if (done) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                rowScale.snapTo(0.965f)
                rowScale.animateTo(1.015f, animationSpec = LoopLogMotion.jellyCheckSpring())
                rowScale.animateTo(1f, animationSpec = LoopLogMotion.jellyCheckSpring())
            } else {
                rowScale.snapTo(0.98f)
                rowScale.animateTo(1f, animationSpec = LoopLogMotion.jellyCheckSpring())
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale.value
                scaleY = rowScale.value
            }
            .clip(RoundedCornerShape(13.dp))
            .background(rowBg)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = planTime,
                style = typography.numericBody.copy(fontSize = 12.spCompat()),
                color = colors.textPrimary,
            )
            Text(
                text = sceneLabel,
                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textSecondary,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
            Text(
                text = itemsSummary,
                style = typography.label,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        AnimatedContent(
            targetState = done,
            transitionSpec = {
                (scaleIn(initialScale = 0.75f, animationSpec = LoopLogMotion.jellyCheckSpring()) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.82f) + fadeOut())
            },
            label = "MedSlotAction",
        ) { isDone ->
            if (isDone) {
                Text(
                    text = "✓ ${actualTime?.takeIf { it.isNotBlank() } ?: planTime}",
                    style = typography.numericBody.copy(fontSize = 12.spCompat()),
                    color = colors.habit,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onToggle)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            } else {
                LoopLogPillButton(
                    text = "服药",
                    onClick = onToggle,
                    style = if (isDue) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.SURFACE,
                    accentColor = colors.workout,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PinnedNumericalCard(
    item: PinnedNumericalUi,
    onBump: () -> Unit,
    onEditClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val isExceededAtMost = item.direction == HabitTargetDirection.AT_MOST &&
        item.todayValue > item.targetValue
    val accent = if (isExceededAtMost) colors.danger else colors.habit
    val track = if (isExceededAtMost) colors.workoutSoft else colors.habitSoft
    val progress = if (item.targetValue > 0.0) {
        (item.todayValue / item.targetValue).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val dirLabel = if (item.direction == HabitTargetDirection.AT_MOST) "上限" else "目标"

    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        onClick = onEditClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.name,
                    style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${formatHabitNumber(item.todayValue)} / ${formatHabitNumber(item.targetValue)} ${item.unit} ($dirLabel)",
                    style = typography.numericBody.copy(fontSize = 12.spCompat()),
                    color = accent,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WaterWaveProgressBar(
                    progress = progress,
                    modifier = Modifier.weight(1f),
                    height = 9.dp,
                    fillColor = accent,
                    trackColor = track,
                    animateWave = false,
                )
                LoopLogPillButton(
                    text = "+${formatHabitNumber(item.step)} ${item.unit}",
                    onClick = onBump,
                    accentColor = colors.habit,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun HabitMatrixCard(
    state: HabitsScreenUiState,
    visibleHabits: List<MatrixHabitUi>,
    callbacks: HabitsScreenCallbacks,
    onEditHabit: (MatrixHabitUi) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val canShiftForward = state.windowEndDate < state.todayDate
    val swipeThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Column {
            // Shared 5-Day Date Ruler (horizontal drag scoped here so rows swipe left cleanly!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(state.windowEndDate, state.todayDate) {
                        detectHorizontalDragGestures(
                            onDragStart = { accumulatedDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                accumulatedDrag += dragAmount
                            },
                            onDragCancel = { accumulatedDrag = 0f },
                            onDragEnd = {
                                when {
                                    accumulatedDrag > swipeThresholdPx -> callbacks.onShiftWindow(-1)
                                    accumulatedDrag < -swipeThresholdPx && canShiftForward -> {
                                        callbacks.onShiftWindow(1)
                                    }
                                }
                                accumulatedDrag = 0f
                            },
                        )
                    }
                    .padding(bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RulerNavButton(
                        symbol = "‹",
                        enabled = true,
                        onClick = { callbacks.onShiftWindow(-1) },
                    )
                    RulerNavButton(
                        symbol = "›",
                        enabled = canShiftForward,
                        onClick = { callbacks.onShiftWindow(1) },
                    )
                    AnimatedVisibility(
                        visible = canShiftForward,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.habitSoft)
                                .clickable(role = Role.Button, onClick = callbacks.onResetWindowToToday)
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "回今日",
                                style = typography.caption.copy(
                                    fontSize = 10.spCompat(),
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = colors.habit,
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(MATRIX_CELL_GAP)) {
                    for (idx in 0 until 5) {
                        val cellDate = state.dates.getOrNull(idx)
                        val isToday = cellDate != null && cellDate == state.todayDate
                        val label = state.dateLabels.getOrNull(idx) ?: when {
                            isToday -> "今"
                            cellDate != null -> "${cellDate.monthValue}/${cellDate.dayOfMonth}"
                            else -> ""
                        }
                        Text(
                            text = label,
                            modifier = Modifier.width(MATRIX_CELL_SIZE),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            style = typography.caption.copy(
                                fontSize = 10.spCompat(),
                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                            ),
                            color = if (isToday) colors.habit else colors.textMuted,
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            if (visibleHabits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无习惯，点击右上角 + 新建",
                        style = typography.label,
                        color = colors.textMuted,
                    )
                }
            } else {
                visibleHabits.forEachIndexed { rowIndex, habit ->
                    LoopLogSwipeActionContainer(
                        cornerRadius = 14.dp,
                        onEdit = { onEditHabit(habit) },
                        onDelete = { callbacks.onDeleteHabit(habit.habitId) },
                    ) {
                        HabitMatrixRowItem(
                            habit = habit,
                            dates = state.dates,
                            todayDate = state.todayDate,
                            trainEnabled = state.trainEnabled,
                            onToggleDay = callbacks.onToggleHabitDay,
                            onShowHint = callbacks.onShowHint,
                            onQuickStartWorkout = callbacks.onQuickStartWorkout,
                            onEditClick = { onEditHabit(habit) },
                        )
                    }
                    if (rowIndex < visibleHabits.lastIndex) {
                        HorizontalDivider(color = colors.borderSubtle)
                    }
                }
            }
        }
    }
}

@Composable
private fun RulerNavButton(
    symbol: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    Box(
        modifier = Modifier
            .size(22.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(colors.surfaceMuted)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = LoopLogTheme.typography.caption.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun HabitMatrixRowItem(
    habit: MatrixHabitUi,
    dates: List<LocalDate>,
    todayDate: LocalDate,
    trainEnabled: Boolean,
    onToggleDay: (Long, LocalDate) -> Unit,
    onShowHint: (String) -> Unit,
    onQuickStartWorkout: (String?) -> Unit,
    onEditClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    val accentColor = remember(habit.accentColorHex, habit.presetType, colors) {
        habit.accentColorHex?.let { Color(it) } ?: when (habit.presetType) {
            HabitPresetType.WORKOUT_LINK -> colors.workout
            HabitPresetType.STANDARD_NUM -> colors.med
            HabitPresetType.HYDRATION -> colors.water
            HabitPresetType.MEDICATION -> colors.med
            HabitPresetType.STANDARD_BOOL -> colors.habit
        }
    }
    val badgeBg = remember(habit.accentColorHex, habit.presetType, colors) {
        if (habit.accentColorHex != null) {
            accentColor.copy(alpha = 0.14f)
        } else {
            when (habit.presetType) {
                HabitPresetType.WORKOUT_LINK -> colors.workoutSoft
                HabitPresetType.STANDARD_NUM -> colors.medSoft
                HabitPresetType.HYDRATION -> colors.waterSoft
                HabitPresetType.MEDICATION -> colors.medSoft
                HabitPresetType.STANDARD_BOOL -> colors.habitSoft
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onEditClick)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    when (habit.presetType) {
                        HabitPresetType.WORKOUT_LINK -> DumbbellIcon(size = 16.dp, tint = accentColor)
                        HabitPresetType.HYDRATION -> WaterDropIcon(size = 16.dp, tint = accentColor)
                        HabitPresetType.MEDICATION -> PillCapsuleIcon(size = 16.dp, tint = accentColor)
                        else -> HabitCheckIcon(size = 16.dp, tint = accentColor)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.name,
                        style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = habit.meta,
                        style = typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(MATRIX_CELL_GAP)) {
                for (idx in 0 until 5) {
                    val cellDate = dates.getOrNull(idx)
                    val isToday = cellDate != null && cellDate == todayDate
                    val cellState = habit.cellStates.getOrElse(idx) {
                        if (isToday) LoopCheckState.TODAY_TODO else LoopCheckState.MISSED
                    }
                    LoopCheckCell(
                        state = cellState,
                        accentColor = accentColor,
                        size = MATRIX_CELL_SIZE,
                        onClick = {
                            if (cellDate != null && cellDate == todayDate) {
                                onToggleDay(habit.habitId, cellDate)
                            } else if (cellDate != null) {
                                onShowHint(PAST_CELL_HINT)
                            }
                        },
                        onLongClick = if (cellDate != null && cellDate != todayDate) {
                            { onToggleDay(habit.habitId, cellDate) }
                        } else {
                            null
                        },
                        contentDescription = "${habit.name} ${cellDate ?: ""}",
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = habit.presetType == HabitPresetType.WORKOUT_LINK &&
                trainEnabled &&
                !habit.todayDone,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.workoutSoft)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "推荐 · ${habit.recommendedTemplateName ?: "自由训练"}",
                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.workout,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                LoopLogPillButton(
                    text = "▶ 去开练",
                    onClick = { onQuickStartWorkout(habit.recommendedTemplateName) },
                    accentColor = colors.workout,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterLogDrawerSheet(
    water: WaterCardUi,
    onDeleteLog: (logId: String) -> Unit,
    onEditWater: () -> Unit = {},
    onRemoveWater: () -> Unit = {},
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
                Text(
                    text = "今日饮水明细",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoopLogPillButton(
                        text = "编辑目标",
                        onClick = onEditWater,
                        style = LoopLogButtonStyle.SOFT,
                        accentColor = colors.water,
                        softAccentColor = colors.waterSoft,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    )
                    LoopLogPillButton(
                        text = "关闭",
                        onClick = onDismiss,
                        style = LoopLogButtonStyle.MUTED,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.waterSoft)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "累计 ${water.todayMl} ml",
                    style = typography.numericBody,
                    color = colors.water,
                )
                Text(
                    text = "目标 ${water.targetMl} ml",
                    style = typography.numericBody,
                    color = colors.water,
                )
            }

            if (water.logs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "今天还没有喝水记录",
                        style = typography.label,
                        color = colors.textMuted,
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    water.logs.forEachIndexed { idx, log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = log.timeText,
                                style = typography.numericBody,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "+${log.ml} ml",
                                style = typography.numericBody,
                                color = colors.water,
                            )
                            LoopLogPillButton(
                                text = "删除",
                                onClick = { onDeleteLog(log.id) },
                                style = LoopLogButtonStyle.MUTED,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        if (idx < water.logs.lastIndex) {
                            HorizontalDivider(color = colors.borderSubtle)
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRemoveWater)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "移除每日喝水组件",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.danger,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

private fun Int.spCompat() = androidx.compose.ui.unit.TextUnit(
    value = this.toFloat(),
    type = androidx.compose.ui.unit.TextUnitType.Sp,
)

@Preview(showBackground = true, name = "Habits Home - Light")
@Composable
private fun HabitsHomeScreenLightPreview() {
    LoopLogTheme(darkTheme = false) {
        Box(modifier = Modifier.background(LoopLogTheme.colors.canvas)) {
            HabitsHomeScreen(
                state = sampleHabitsScreenState(),
                callbacks = HabitsScreenCallbacks(),
            )
        }
    }
}

@Preview(showBackground = true, name = "Habits Home - Dark")
@Composable
private fun HabitsHomeScreenDarkPreview() {
    LoopLogTheme(darkTheme = true) {
        Box(modifier = Modifier.background(LoopLogTheme.colors.canvas)) {
            HabitsHomeScreen(
                state = sampleHabitsScreenState(),
                callbacks = HabitsScreenCallbacks(),
            )
        }
    }
}

private fun sampleHabitsScreenState(): HabitsScreenUiState {
    val today = LocalDate.of(2026, 12, 9)
    val dates = (4L downTo 0L).map { today.minusDays(it) }
    return HabitsScreenUiState(
        todayDate = today,
        windowEndDate = today,
        dateLabels = dates.map { d -> if (d == today) "今" else "${d.monthValue}/${d.dayOfMonth}" },
        dates = dates,
        trainEnabled = true,
        userWeightKg = 71.4,
        waterCard = WaterCardUi(
            habitId = 1L,
            todayMl = 1450,
            targetMl = 2350,
            steps = listOf(200, 300, 500),
            logs = listOf(
                WaterLogUi("1", "08:10", 350),
                WaterLogUi("2", "09:15", 300),
                WaterLogUi("3", "10:40", 500),
                WaterLogUi("4", "11:30", 300),
            ),
        ),
        medCard = MedCardUi(
            habitId = 2L,
            slots = listOf(
                MedSlotUi("m1", "07:30", "饭前", "护胃药 2粒", done = true, actualTime = "07:34", isDue = false),
                MedSlotUi("m2", "12:30", "饭后", "维D3 2粒", done = false, actualTime = null, isDue = true),
                MedSlotUi("m3", "19:00", "饭后", "鱼油 2粒 + 镁 1片", done = false, actualTime = null, isDue = false),
            ),
        ),
        pinnedNumericals = listOf(
            PinnedNumericalUi(
                habitId = 3L,
                name = "背单词",
                unit = "个",
                todayValue = 20.0,
                targetValue = 30.0,
                direction = HabitTargetDirection.AT_LEAST,
                step = 10.0,
            ),
        ),
        matrixHabits = listOf(
            MatrixHabitUi(
                habitId = 4L,
                name = "力量训练",
                meta = "每周 3 次",
                presetType = HabitPresetType.WORKOUT_LINK,
                accentColorHex = null,
                cellStates = listOf(
                    LoopCheckState.REST,
                    LoopCheckState.REST,
                    LoopCheckState.DONE,
                    LoopCheckState.REST,
                    LoopCheckState.TODAY_TODO,
                ),
                todayDone = false,
                recommendedTemplateName = "推日 · 胸 / 肩 / 三头",
            ),
            MatrixHabitUi(
                habitId = 5L,
                name = "睡前阅读",
                meta = "每天 · 连续 8 天",
                presetType = HabitPresetType.STANDARD_BOOL,
                accentColorHex = null,
                cellStates = List(5) { LoopCheckState.DONE },
                todayDone = true,
                recommendedTemplateName = null,
            ),
        ),
        hasWaterWidget = true,
        hasMedWidget = true,
        hasWorkoutLink = true,
    )
}
