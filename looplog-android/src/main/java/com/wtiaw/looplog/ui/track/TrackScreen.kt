package com.wtiaw.looplog.ui.track

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wtiaw.looplog.designsystem.BodyTrendIcon
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.SettingsGearIcon
import com.wtiaw.looplog.designsystem.WaterDropIcon
import com.wtiaw.looplog.ui.SummarySurface
import com.wtiaw.looplog.ui.SummaryTone
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

private val WEEKDAY_HEADERS = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun TrackScreen(
    state: TrackScreenUiState,
    callbacks: TrackScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    var filterMode by remember { mutableStateOf(TrackFilterMode.ALL) }
    var inspectingItem by remember { mutableStateOf<TrackSnapshotItemUi?>(null) }

    LaunchedEffect(state.trainEnabled, state.bodyEnabled) {
        if (filterMode == TrackFilterMode.TRAIN && !state.trainEnabled) {
            filterMode = TrackFilterMode.ALL
        } else if (filterMode == TrackFilterMode.BODY && !state.bodyEnabled) {
            filterMode = TrackFilterMode.ALL
        }
    }

    val dayByNumber = remember(state.days) {
        state.days.associateBy { it.dayOfMonth }
    }
    val selectedDayCell = remember(state.days, state.selectedDate) {
        state.days.firstOrNull { it.date == state.selectedDate }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: "轨迹" + right circular SettingsGearIcon button (unified 42dp height across all tabs)
        item(key = "track_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "轨迹",
                    style = typography.display,
                    color = colors.textPrimary,
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .border(1.dp, colors.borderSubtle, CircleShape)
                        .clickable(role = Role.Button, onClick = callbacks.onOpenSettings)
                        .semantics { contentDescription = "打开设置" },
                    contentAlignment = Alignment.Center,
                ) {
                    SettingsGearIcon(size = 19.dp, tint = colors.textPrimary)
                }
            }
        }

        // Top Monthly Summary Strip
        item(key = "track_month_summary") {
            TrackMonthSummaryStrip(state = state)
        }

        // Middle Aggregated Monthly Calendar Card
        item(key = "track_calendar_card") {
            TrackAggregatedCalendarCard(
                month = state.month,
                selectedDate = state.selectedDate,
                filterMode = filterMode,
                trainEnabled = state.trainEnabled,
                bodyEnabled = state.bodyEnabled,
                dayByNumber = dayByNumber,
                onSelectDate = callbacks.onSelectDate,
                onPreviousMonth = callbacks.onPreviousMonth,
                onNextMonth = callbacks.onNextMonth,
                onToggleFilter = { target ->
                    filterMode = if (filterMode == target) TrackFilterMode.ALL else target
                },
            )
        }

        // Bottom Pure Read-Only Day Snapshot Card
        item(key = "track_snapshot_card") {
            AnimatedContent(
                targetState = state.selectedDate to selectedDayCell,
                contentKey = { it.first },
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(230)) { it / 10 }) togetherWith
                        fadeOut(tween(100))
                },
                label = "TrackDaySnapshot",
            ) { (date, cell) ->
                TrackDaySnapshotCard(
                    date = date,
                    dayCell = cell,
                    trainEnabled = state.trainEnabled,
                    bodyEnabled = state.bodyEnabled,
                    onInspectItem = { inspectingItem = it },
                )
            }
        }
    }

    inspectingItem?.let { item ->
        TrackReadOnlyDetailSheet(
            date = state.selectedDate,
            item = item,
            onDismiss = { inspectingItem = null },
        )
    }
}

@Composable
private fun TrackMonthSummaryStrip(state: TrackScreenUiState) {
    SummarySurface(SummaryTone.Honey) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SummaryMetricColumn(
                value = state.monthHabitRatePct?.let { "$it%" } ?: "--",
                label = "本月习惯",
            )
            if (state.trainEnabled) {
                SummaryMetricColumn(
                    value = state.monthWorkoutCount?.let { "$it 次" } ?: "0 次",
                    label = "本月训记",
                )
            }
            if (state.bodyEnabled) {
                SummaryMetricColumn(
                    value = state.monthBodyCount?.let { "$it 次" } ?: "0 次",
                    label = "本月体测",
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricColumn(
    value: String,
    label: String,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = typography.numericDisplay.copy(fontSize = 22.sp, lineHeight = 30.sp),
            color = colors.textPrimary,
        )
        Text(
            text = label,
            style = typography.caption,
            color = colors.textPrimary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackAggregatedCalendarCard(
    month: YearMonth,
    selectedDate: LocalDate,
    filterMode: TrackFilterMode,
    trainEnabled: Boolean,
    bodyEnabled: Boolean,
    dayByNumber: Map<Int, TrackDayCellUi>,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleFilter: (TrackFilterMode) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    val leadingBlanks = remember(month) { month.atDay(1).dayOfWeek.value - 1 }
    val daysInMonth = remember(month) { month.lengthOfMonth() }
    val gridRows = remember(month, leadingBlanks, daysInMonth) {
        val totalSlots = leadingBlanks + daysInMonth
        val cells = List<Int?>(totalSlots) { index ->
            if (index < leadingBlanks) null else (index - leadingBlanks + 1)
        }
        cells.chunked(7)
    }

    LoopLogCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Month navigation + clickable filter pills
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MonthNavButton(
                        symbol = "‹",
                        description = "上个月",
                        onClick = onPreviousMonth,
                    )
                    Text(
                        text = "${month.year} 年 ${month.monthValue} 月",
                        style = typography.titleSm,
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    MonthNavButton(
                        symbol = "›",
                        description = "下个月",
                        onClick = onNextMonth,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TrackFilterPill(
                        label = "习惯",
                        active = filterMode == TrackFilterMode.HABIT,
                        accentColor = colors.habit,
                        onClick = { onToggleFilter(TrackFilterMode.HABIT) },
                    )
                    if (trainEnabled) {
                        TrackFilterPill(
                            label = "训记",
                            active = filterMode == TrackFilterMode.TRAIN,
                            accentColor = colors.workout,
                            onClick = { onToggleFilter(TrackFilterMode.TRAIN) },
                        )
                    }
                    if (bodyEnabled) {
                        TrackFilterPill(
                            label = "体测",
                            active = filterMode == TrackFilterMode.BODY,
                            accentColor = colors.med,
                            onClick = { onToggleFilter(TrackFilterMode.BODY) },
                        )
                    }
                }
            }

            // Monday-first weekday header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WEEKDAY_HEADERS.forEach { wd ->
                    Text(
                        text = wd,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = typography.caption,
                        color = colors.textMuted,
                    )
                }
            }

            // 7-column calendar grid
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                gridRows.forEach { rowDays ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (colIndex in 0 until 7) {
                            val dayNum = rowDays.getOrNull(colIndex)
                            if (dayNum == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                )
                            } else {
                                val cellDate = month.atDay(dayNum)
                                val cell = dayByNumber[dayNum] ?: TrackDayCellUi(
                                    date = cellDate,
                                    dayOfMonth = dayNum,
                                    isFuture = false,
                                    habitRatio = null,
                                    workoutSplitShort = null,
                                    latestWeightKg = null,
                                    hasHabit = false,
                                    hasWorkout = false,
                                    hasBody = false,
                                    snapshotItems = emptyList(),
                                )
                                TrackCalendarDayCell(
                                    cell = cell,
                                    isSelected = cell.date == selectedDate,
                                    filterMode = filterMode,
                                    trainEnabled = trainEnabled,
                                    bodyEnabled = bodyEnabled,
                                    onClick = { onSelectDate(cell.date) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthNavButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(colors.surfaceMuted)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun TrackFilterPill(
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    val bgColor by animateColorAsState(
        targetValue = if (active) accentColor else colors.canvas,
        label = "TrackFilterBg_$label",
    )
    val contentColor = if (active) colors.onAccent else colors.textSecondary
    val dotColor = if (active) colors.onAccent else accentColor
    val borderColor = if (active) accentColor else colors.borderSubtle

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun TrackCalendarDayCell(
    cell: TrackDayCellUi,
    isSelected: Boolean,
    filterMode: TrackFilterMode,
    trainEnabled: Boolean,
    bodyEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val shape = RoundedCornerShape(13.dp)

    val heatLevelIndex = if (!cell.isFuture && filterMode == TrackFilterMode.HABIT) {
        val ratio = cell.habitRatio ?: 0.0
        when {
            ratio >= 0.90 -> 3
            ratio >= 0.65 -> 2
            ratio >= 0.35 -> 1
            ratio > 0.0 -> 0
            else -> null
        }
    } else {
        null
    }

    val selection = if (colors.isDark) SummaryTone.Honey.dark else SummaryTone.Honey.light
    val scale = animateFloatAsState(if (isSelected) 1f else .94f, label = "TrackDaySize")
    val cellBgColor by animateColorAsState(when {
        heatLevelIndex != null -> colors.heatmapLevels.getOrElse(heatLevelIndex) { colors.habitSoft }
        isSelected -> selection
        else -> Color.Transparent
    }, label = "TrackDayHighlight")

    val border = if (isSelected && heatLevelIndex != null) {
        BorderStroke(1.5.dp, if (colors.isDark) SummaryTone.Honey.light else SummaryTone.Honey.ink)
    } else {
        null
    }

    val dayTextColor = when {
        cell.isFuture -> colors.textMuted
        heatLevelIndex != null && heatLevelIndex >= 2 -> colors.onAccent
        heatLevelIndex != null -> colors.textPrimary
        else -> colors.textPrimary
    }

    Column(
        modifier = modifier
            .height(46.dp)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .alpha(if (cell.isFuture) 0.45f else 1f)
            .clip(shape)
            .background(cellBgColor, shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = cell.dayOfMonth.toString(),
            style = typography.label.copy(
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
            ),
            color = dayTextColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))

        if (!cell.isFuture) {
            when (filterMode) {
                TrackFilterMode.ALL -> {
                    val showHabitDot = cell.hasHabit
                    val showTrainDot = trainEnabled && cell.hasWorkout
                    val showBodyDot = bodyEnabled && cell.hasBody
                    Row(
                        modifier = Modifier.height(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showHabitDot) {
                            Box(
                                modifier = Modifier
                                    .size(4.5.dp)
                                    .clip(CircleShape)
                                    .background(colors.habit),
                            )
                        }
                        if (showTrainDot) {
                            Box(
                                modifier = Modifier
                                    .size(4.5.dp)
                                    .clip(CircleShape)
                                    .background(colors.workout),
                            )
                        }
                        if (showBodyDot) {
                            Box(
                                modifier = Modifier
                                    .size(4.5.dp)
                                    .clip(CircleShape)
                                    .background(colors.med),
                            )
                        }
                    }
                }

                TrackFilterMode.HABIT -> {
                    val ratio = cell.habitRatio ?: 0.0
                    if (ratio > 0.0) {
                        Text(
                            text = "${(ratio * 100).roundToInt().coerceIn(1, 100)}%",
                            style = typography.caption.copy(fontSize = 8.5.sp, lineHeight = 10.sp),
                            color = dayTextColor.copy(alpha = 0.9f),
                            maxLines = 1,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                TrackFilterMode.TRAIN -> {
                    val split = cell.workoutSplitShort?.takeIf { it.isNotBlank() }
                    if (cell.hasWorkout && split != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.workoutSoft)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = split,
                                style = typography.caption.copy(
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = colors.workout,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                TrackFilterMode.BODY -> {
                    val weight = cell.latestWeightKg
                    if (cell.hasBody && weight != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.medSoft)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = formatTrackWeightTag(weight),
                                style = typography.caption.copy(
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = colors.med,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TrackDaySnapshotCard(
    date: LocalDate,
    dayCell: TrackDayCellUi?,
    trainEnabled: Boolean,
    bodyEnabled: Boolean,
    onInspectItem: (TrackSnapshotItemUi) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    val visibleItems = remember(dayCell, trainEnabled, bodyEnabled) {
        dayCell?.snapshotItems.orEmpty().filter { item ->
            when (item.accentRole) {
                TrackAccentRole.TRAIN -> trainEnabled
                TrackAccentRole.BODY -> bodyEnabled
                TrackAccentRole.HABIT, TrackAccentRole.WATER -> true
            }
        }
    }

    LoopLogCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = formatTrackSnapshotTitle(date),
                style = typography.titleSm,
                color = colors.textPrimary,
            )

            if (visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "这一天还没有留下记录",
                        style = typography.label,
                        color = colors.textMuted,
                    )
                }
            } else {
                visibleItems.forEach { item ->
                    TrackSnapshotRow(
                        item = item,
                        onClick = { onInspectItem(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackSnapshotRow(
    item: TrackSnapshotItemUi,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val (accentColor, softColor) = accentPairFor(item.accentRole)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.canvas)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(softColor),
                contentAlignment = Alignment.Center,
            ) {
                when (item.accentRole) {
                    TrackAccentRole.HABIT -> HabitCheckIcon(size = 16.dp, tint = accentColor)
                    TrackAccentRole.WATER -> WaterDropIcon(size = 16.dp, tint = accentColor)
                    TrackAccentRole.TRAIN -> DumbbellIcon(size = 16.dp, tint = accentColor)
                    TrackAccentRole.BODY -> BodyTrendIcon(size = 16.dp, tint = accentColor)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                item.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                    Text(
                        text = sub,
                        style = typography.caption,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            text = "›",
            style = typography.titleSm,
            color = colors.textMuted,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun accentPairFor(role: TrackAccentRole): Pair<Color, Color> {
    val colors = LoopLogTheme.colors
    return when (role) {
        TrackAccentRole.HABIT -> colors.habit to colors.habitSoft
        TrackAccentRole.WATER -> colors.water to colors.waterSoft
        TrackAccentRole.TRAIN -> colors.workout to colors.workoutSoft
        TrackAccentRole.BODY -> colors.med to colors.medSoft
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackReadOnlyDetailSheet(
    date: LocalDate,
    item: TrackSnapshotItemUi,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (accentColor, softColor) = accentPairFor(item.accentRole)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(softColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (item.accentRole) {
                            TrackAccentRole.HABIT -> HabitCheckIcon(size = 15.dp, tint = accentColor)
                            TrackAccentRole.WATER -> WaterDropIcon(size = 15.dp, tint = accentColor)
                            TrackAccentRole.TRAIN -> DumbbellIcon(size = 15.dp, tint = accentColor)
                            TrackAccentRole.BODY -> BodyTrendIcon(size = 15.dp, tint = accentColor)
                        }
                    }
                    Text(
                        text = "${date.monthValue} 月 ${date.dayOfMonth} 日 · ${item.title}",
                        style = typography.titleSm,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LoopLogPillButton(
                    text = "关闭",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.canvas)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                    Text(
                        text = sub,
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = accentColor,
                    )
                }
                Text(
                    text = item.detailText,
                    style = typography.body,
                    color = colors.textPrimary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Preview(showBackground = true, name = "TrackScreen - Light")
@Composable
private fun TrackScreenLightPreview() {
    LoopLogTheme(darkTheme = false) {
        TrackScreen(
            state = previewTrackState(),
            callbacks = TrackScreenCallbacks(),
            modifier = Modifier.background(LoopLogTheme.colors.canvas),
        )
    }
}

@Preview(showBackground = true, name = "TrackScreen - Dark")
@Composable
private fun TrackScreenDarkPreview() {
    LoopLogTheme(darkTheme = true) {
        TrackScreen(
            state = previewTrackState(),
            callbacks = TrackScreenCallbacks(),
            modifier = Modifier.background(LoopLogTheme.colors.canvas),
        )
    }
}

private fun previewTrackState(): TrackScreenUiState {
    val month = YearMonth.of(2026, 12)
    val days = (1..month.lengthOfMonth()).map { day ->
        val date = month.atDay(day)
        val isFuture = day > 9
        when (day) {
            1 -> TrackDayCellUi(
                date = date,
                dayOfMonth = day,
                isFuture = false,
                habitRatio = 1.0,
                workoutSplitShort = "推",
                latestWeightKg = 71.9,
                hasHabit = true,
                hasWorkout = true,
                hasBody = true,
                snapshotItems = listOf(
                    TrackSnapshotItemUi("h1", "完成习惯 3 项", "力量训练 · 睡前阅读 · 控糖", "当日已完成：力量训练、睡前阅读、控糖", TrackAccentRole.HABIT),
                    TrackSnapshotItemUi("t1", "推日 · 胸 / 肩 / 三头", "4 动作 · 16 组 · 6,180 kg", "推日 · 胸 / 肩 / 三头（4 动作 · 16 组 · 6,180 kg）", TrackAccentRole.TRAIN),
                    TrackSnapshotItemUi("b1", "体重 71.9 kg · 体脂 16.5%", "蓝牙秤", "体重 71.9 kg，体脂率 16.5%，瘦体重 60.0 kg（来源：蓝牙秤）", TrackAccentRole.BODY),
                ),
            )
            4 -> TrackDayCellUi(
                date = date,
                dayOfMonth = day,
                isFuture = false,
                habitRatio = 0.85,
                workoutSplitShort = "拉",
                latestWeightKg = null,
                hasHabit = true,
                hasWorkout = true,
                hasBody = false,
                snapshotItems = listOf(
                    TrackSnapshotItemUi("h4", "完成习惯 3 项", "力量训练 · 睡前阅读 · 控糖", "当日已完成：力量训练、睡前阅读、控糖", TrackAccentRole.HABIT),
                    TrackSnapshotItemUi("t4", "拉日 · 背 / 后束 / 二头", "4 动作 · 15 组 · 5,840 kg", "拉日 · 背 / 后束 / 二头（4 动作 · 15 组 · 5,840 kg）", TrackAccentRole.TRAIN),
                ),
            )
            9 -> TrackDayCellUi(
                date = date,
                dayOfMonth = day,
                isFuture = false,
                habitRatio = 0.90,
                workoutSplitShort = "腿",
                latestWeightKg = 71.4,
                hasHabit = true,
                hasWorkout = true,
                hasBody = true,
                snapshotItems = listOf(
                    TrackSnapshotItemUi("h9", "完成习惯 3 项", "力量训练 · 睡前阅读 · 控糖", "当日已完成：力量训练、睡前阅读、控糖", TrackAccentRole.HABIT),
                    TrackSnapshotItemUi("w9", "饮水 2000 ml", "用药 3/3", "累计饮水 2000 ml；定时用药已完成 3/3", TrackAccentRole.WATER),
                    TrackSnapshotItemUi("t9", "腿日 · 下肢 / 核心", "4 动作 · 14 组 · 6,420 kg", "腿日 · 下肢 / 核心（4 动作 · 14 组 · 6,420 kg）", TrackAccentRole.TRAIN),
                    TrackSnapshotItemUi("b9", "体重 71.4 kg · 体脂 16.2%", "蓝牙秤", "体重 71.4 kg，体脂率 16.2%，瘦体重 59.8 kg（来源：蓝牙秤）", TrackAccentRole.BODY),
                ),
            )
            else -> TrackDayCellUi(
                date = date,
                dayOfMonth = day,
                isFuture = isFuture,
                habitRatio = if (!isFuture && day % 2 == 1) 0.7 else null,
                workoutSplitShort = null,
                latestWeightKg = null,
                hasHabit = !isFuture && day % 2 == 1,
                hasWorkout = false,
                hasBody = false,
                snapshotItems = emptyList(),
            )
        }
    }
    return TrackScreenUiState(
        month = month,
        monthHabitRatePct = 86,
        monthWorkoutCount = 3,
        monthBodyCount = 2,
        trainEnabled = true,
        bodyEnabled = true,
        days = days,
        selectedDate = month.atDay(9),
    )
}
