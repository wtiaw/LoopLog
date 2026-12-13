package com.wtiaw.looplog.ui.body

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wtiaw.looplog.ui.SummarySurface
import com.wtiaw.looplog.ui.SummaryTone
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogSwipeActionContainer
import com.wtiaw.looplog.designsystem.LoopLogTheme
import kotlin.math.abs

@Composable
fun BodyScreen(
    state: BodyScreenUiState,
    callbacks: BodyScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    var selectedMetric by remember { mutableStateOf(BodyChartMetric.WEIGHT) }
    var showSyncSheet by remember { mutableStateOf(false) }
    var showManualInputSheet by remember { mutableStateOf(false) }
    var editingMetricRow by remember { mutableStateOf<BodyMetricPointUi?>(null) }
    var showCircumferenceSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header: "身体" + "↻ 同步" & "+ 记录" (unified 42dp height across all tabs)
        item(key = "body_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "身体",
                    style = typography.display,
                    color = colors.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoopLogPillButton(
                        text = "↻ 同步",
                        onClick = { showSyncSheet = true },
                        style = LoopLogButtonStyle.MUTED,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                    )
                    LoopLogPillButton(
                        text = "+ 记录",
                        onClick = { showManualInputSheet = true },
                        accentColor = if (colors.isDark) SummaryTone.Lilac.light else SummaryTone.Lilac.ink,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // Interactive Smooth Bezier Line Chart
        item(key = "body_line_chart") {
            BodySmoothLineChartCard(
                points = state.chartPoints,
                selectedMetric = selectedMetric,
                onSelectMetric = { selectedMetric = it },
            )
        }

        item(key = "body_kpi_row") {
            BodyKpiRow(state = state)
        }

        // Lower Half 1: Historical Body Metrics List
        item(key = "body_history_card") {
            BodyHistoryCard(
                rows = state.historyRows,
                onEditMetric = { editingMetricRow = it },
                onDeleteMetric = callbacks.onDeleteMetric,
            )
        }

        // Lower Half 2: Body Circumference 2x2 Card
        item(key = "body_circumference_card") {
            LoopLogSwipeActionContainer(
                onEdit = { showCircumferenceSheet = true },
            ) {
                BodyCircumferenceCard(
                    circumference = state.circumference,
                    onAddClick = { showCircumferenceSheet = true },
                )
            }
        }
    }

    if (showSyncSheet) {
        BodySyncSheet(
            isBleScanning = state.isBleScanning,
            bleStatusMessage = state.bleStatusMessage,
            healthConnectAvailable = state.healthConnectAvailable,
            onStartBleScan = callbacks.onStartBleScan,
            onStopBleScan = callbacks.onStopBleScan,
            onSyncHealthConnect = {
                callbacks.onSyncHealthConnect()
                showSyncSheet = false
            },
            onImportVendorExport = {
                callbacks.onImportVendorExport()
                showSyncSheet = false
            },
            onDismiss = { showSyncSheet = false },
        )
    }

    if (showManualInputSheet) {
        BodyManualInputSheet(
            initialWeightKg = state.latestWeightKg,
            initialBodyFatPct = state.latestBodyFatPct,
            onSave = { weight, fat ->
                callbacks.onSaveManualMetric(weight, fat)
                showManualInputSheet = false
            },
            onDismiss = { showManualInputSheet = false },
        )
    }

    editingMetricRow?.let { row ->
        BodyManualInputSheet(
            initialWeightKg = row.weightKg,
            initialBodyFatPct = row.bodyFatPct,
            titleText = "编辑 · ${row.dateLabel} 体测",
            saveButtonText = "保存修改",
            onSave = { weight, fat ->
                callbacks.onUpdateMetric(row.id, weight, fat)
                editingMetricRow = null
            },
            onDelete = {
                callbacks.onDeleteMetric(row.id)
                editingMetricRow = null
            },
            onDismiss = { editingMetricRow = null },
        )
    }

    if (showCircumferenceSheet) {
        CircumferenceInputSheet(
            initial = state.circumference,
            onSave = { waist, chest, arm, thigh ->
                callbacks.onSaveCircumference(waist, chest, arm, thigh)
                showCircumferenceSheet = false
            },
            onDismiss = { showCircumferenceSheet = false },
        )
    }
}

@Composable
private fun BodyKpiRow(state: BodyScreenUiState) {
    val colors = LoopLogTheme.colors

    val weightSub = buildList {
        state.latestBmi?.let { add("BMI ${formatOneDecimal(it)}") }
        state.weightDeltaKg?.let { add(formatSignedDelta(it)) }
    }.joinToString(" · ").ifEmpty { "待记录" }

    val fatSub = buildList {
        state.bodyFatDeltaPct?.let { add(formatSignedDelta(it, "%")) }
        state.latestSourceLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ").ifEmpty { "待记录" }

    val leanSub = when (val weight = state.latestWeightKg) {
        null -> "待记录"
        else -> {
            val diff = weight - state.targetWeightKg
            if (diff > 0.05) {
                "距目标 ${formatOneDecimal(diff)} kg"
            } else {
                "已达目标"
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BodyKpiTile(
            label = "体重",
            value = state.latestWeightKg?.let(::formatOneDecimal) ?: "--",
            unit = "kg",
            sub = weightSub,
            subColor = colors.habit,
            modifier = Modifier.weight(1f),
        )
        BodyKpiTile(
            label = "体脂率",
            value = state.latestBodyFatPct?.let(::formatOneDecimal) ?: "--",
            unit = "%",
            sub = fatSub,
            subColor = colors.workout,
            modifier = Modifier.weight(1f),
        )
        BodyKpiTile(
            label = "瘦体重",
            value = state.latestLeanMassKg?.let(::formatOneDecimal) ?: "--",
            unit = "kg",
            sub = leanSub,
            subColor = colors.med,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BodyKpiTile(
    label: String,
    value: String,
    unit: String,
    sub: String,
    subColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label,
                style = typography.caption,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = value,
                    style = typography.numericDisplay,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = unit,
                    style = typography.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Text(
                text = sub,
                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Immutable
private data class ChartPointEntry(
    val point: BodyMetricPointUi,
    val value: Double,
)

@Composable
fun BodySmoothLineChartCard(
    points: List<BodyMetricPointUi>,
    selectedMetric: BodyChartMetric,
    onSelectMetric: (BodyChartMetric) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    val validEntries = remember(points, selectedMetric) {
        points.mapNotNull { pt ->
            pt.valueFor(selectedMetric)?.let { value ->
                ChartPointEntry(point = pt, value = value)
            }
        }
    }

    var selectedIndex by remember(validEntries.size, selectedMetric) {
        mutableIntStateOf((validEntries.lastIndex).coerceAtLeast(0))
    }
    val safeIndex = selectedIndex.coerceIn(0, (validEntries.lastIndex).coerceAtLeast(0))

    val targetLineColor = when (selectedMetric) {
        BodyChartMetric.WEIGHT -> if (colors.isDark) SummaryTone.Lilac.light else SummaryTone.Lilac.ink
        BodyChartMetric.BODY_FAT -> if (colors.isDark) SummaryTone.Peach.light else SummaryTone.Peach.ink
        BodyChartMetric.LEAN_MASS -> if (colors.isDark) SummaryTone.Mint.light else SummaryTone.Mint.ink
    }
    val lineColor by animateColorAsState(
        targetValue = targetLineColor,
        label = "BodyChartLineColor",
    )

    val drawProgress = remember { Animatable(0f) }
    LaunchedEffect(selectedMetric, validEntries) {
        if (validEntries.size >= 2) {
            drawProgress.snapTo(0f)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
            )
        } else {
            drawProgress.snapTo(1f)
        }
    }

    val selectedEntry = validEntries.getOrNull(safeIndex)
    val unit = selectedMetric.unitLabel()

    SummarySurface(SummaryTone.Lilac, modifier, showWaves = false) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Metric Pill Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.surface.copy(alpha = .62f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    BodyChartMetric.entries.forEach { metric ->
                        val isSelected = metric == selectedMetric
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) lineColor else Color.Transparent,
                            label = "MetricPillBg_${metric.name}",
                        )
                        val textColor = if (isSelected) colors.onAccent else colors.textSecondary
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(bgColor)
                                .clickable(role = Role.Tab) { onSelectMetric(metric) }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = metric.displayLabel(),
                                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                color = textColor,
                                maxLines = 1,
                            )
                        }
                    }
                }

            }
            if (selectedEntry != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatOneDecimal(selectedEntry.value),
                        style = typography.numericDisplay.copy(fontSize = 34.sp, lineHeight = 39.sp),
                        color = colors.textPrimary,
                    )
                    Text(unit, style = typography.label, color = colors.textPrimary)
                    Text(
                        text = listOf(selectedEntry.point.dateLabel, selectedEntry.point.sourceLabel)
                            .filter { it.isNotBlank() }.joinToString("\n"),
                        style = typography.caption,
                        color = colors.textPrimary,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (validEntries.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface.copy(alpha = .58f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (validEntries.isEmpty()) {
                            "记录两次${selectedMetric.displayLabel()}后查看趋势"
                        } else {
                            "再记录一次${selectedMetric.displayLabel()}即可查看趋势"
                        },
                        style = typography.label,
                        color = colors.textSecondary,
                    )
                }
            } else {
                val rawMin = validEntries.minOf { it.value }
                val rawMax = validEntries.maxOf { it.value }
                val paddingVal = ((rawMax - rawMin) * 0.18).coerceAtLeast(0.4)
                val minVal = rawMin - paddingVal
                val maxVal = rawMax + paddingVal
                val valueSpan = (maxVal - minVal).coerceAtLeast(0.1)

                val curvePath = remember { Path() }
                val areaPath = remember { Path() }
                val partialPath = remember { Path() }
                val pathMeasure = remember { PathMeasure() }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .pointerInput(validEntries) {
                                detectTapGestures { tapOffset ->
                                    val padLeftPx = 36.dp.toPx()
                                    val padRightPx = 14.dp.toPx()
                                    val chartWidth = (size.width - padLeftPx - padRightPx).coerceAtLeast(1f)
                                    val count = validEntries.size
                                    var bestIdx = 0
                                    var bestDist = Float.MAX_VALUE
                                    for (i in 0 until count) {
                                        val px = padLeftPx + (i.toFloat() / (count - 1).coerceAtLeast(1)) * chartWidth
                                        val dist = abs(tapOffset.x - px)
                                        if (dist < bestDist) {
                                            bestDist = dist
                                            bestIdx = i
                                        }
                                    }
                                    selectedIndex = bestIdx
                                }
                            },
                    ) {
                        val padLeft = 36.dp.toPx()
                        val padRight = 14.dp.toPx()
                        val padTop = 14.dp.toPx()
                        val padBottom = 24.dp.toPx()
                        val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val baselineY = padTop + chartH

                        // Horizontal reference grid lines
                        val gridYPositions = listOf(padTop, padTop + chartH * 0.5f, baselineY)
                        gridYPositions.forEach { gy ->
                            drawLine(
                                color = colors.borderSubtle,
                                start = Offset(padLeft, gy),
                                end = Offset(size.width - padRight, gy),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }

                        // Compute plotted coordinates
                        val coords = validEntries.mapIndexed { idx, entry ->
                            val x = padLeft + (idx.toFloat() / (validEntries.size - 1)) * chartW
                            val ratio = ((entry.value - minVal) / valueSpan).toFloat().coerceIn(0f, 1f)
                            val y = baselineY - ratio * chartH
                            Offset(x, y)
                        }

                        curvePath.reset()
                        curvePath.moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) * 0.5f
                            curvePath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }

                        areaPath.reset()
                        areaPath.addPath(curvePath)
                        areaPath.lineTo(coords.last().x, baselineY)
                        areaPath.lineTo(coords.first().x, baselineY)
                        areaPath.close()

                        val progress = drawProgress.value.coerceIn(0f, 1f)

                        // Area fill clipped to current animated draw x
                        if (progress > 0.01f) {
                            val clipRight = padLeft + chartW * progress
                            clipRect(left = 0f, top = 0f, right = clipRight, bottom = size.height) {
                                drawPath(
                                    path = areaPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            lineColor.copy(alpha = 0.28f),
                                            lineColor.copy(alpha = 0.0f),
                                        ),
                                        startY = padTop,
                                        endY = baselineY,
                                    ),
                                )
                            }
                        }

                        // Animated Bezier stroke
                        val strokeStyle = Stroke(
                            width = 2.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        )
                        if (progress >= 0.999f) {
                            drawPath(path = curvePath, color = lineColor, style = strokeStyle)
                        } else if (progress > 0.001f) {
                            partialPath.reset()
                            pathMeasure.setPath(curvePath, false)
                            pathMeasure.getSegment(0f, pathMeasure.length * progress, partialPath, true)
                            drawPath(path = partialPath, color = lineColor, style = strokeStyle)
                        }

                        // Point markers
                        coords.forEachIndexed { idx, pt ->
                            val isSel = idx == safeIndex
                            if (isSel) {
                                drawCircle(
                                    color = colors.workout.copy(alpha = 0.20f),
                                    radius = 9.5.dp.toPx(),
                                    center = pt,
                                )
                                drawCircle(
                                    color = colors.surface,
                                    radius = 5.5.dp.toPx(),
                                    center = pt,
                                )
                                drawCircle(
                                    color = colors.workout,
                                    radius = 4.dp.toPx(),
                                    center = pt,
                                )
                            } else {
                                drawCircle(
                                    color = colors.surface,
                                    radius = 3.8.dp.toPx(),
                                    center = pt,
                                )
                                drawCircle(
                                    color = lineColor,
                                    radius = 3.8.dp.toPx(),
                                    center = pt,
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }
                    }

                    // Y-axis max / min labels overlaid cleanly on the left padding area
                    Column(
                        modifier = Modifier
                            .height(142.dp)
                            .padding(top = 6.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatOneDecimal(maxVal),
                            style = typography.caption,
                            color = colors.textPrimary.copy(alpha = .78f),
                        )
                        Text(
                            text = formatOneDecimal(minVal),
                            style = typography.caption,
                            color = colors.textPrimary.copy(alpha = .78f),
                        )
                    }

                    // Bottom date labels (sample cleanly when many points)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(start = 32.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val labelIndices = remember(validEntries.size) {
                            when {
                                validEntries.size <= 4 -> validEntries.indices.toList()
                                else -> listOf(
                                    0,
                                    validEntries.size / 3,
                                    (validEntries.size * 2) / 3,
                                    validEntries.lastIndex,
                                ).distinct()
                            }
                        }
                        labelIndices.forEach { idx ->
                            val isSel = idx == safeIndex
                            Text(
                                text = validEntries[idx].point.dateLabel,
                                style = typography.caption.copy(
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Bold,
                                ),
                                color = colors.textPrimary.copy(alpha = if (isSel) 1f else .78f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyHistoryCard(
    rows: List<BodyMetricPointUi>,
    onEditMetric: (BodyMetricPointUi) -> Unit,
    onDeleteMetric: (String) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    LoopLogCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "历史体测明细",
                style = typography.titleSm,
                color = colors.textPrimary,
            )

            if (rows.isEmpty()) {
                Text(
                    text = "暂无体测记录，可点击右上角「+ 记录」或「↻ 同步」",
                    style = typography.label,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                )
            } else {
                rows.forEachIndexed { index, row ->
                    if (index > 0) {
                        HorizontalDivider(color = colors.borderSubtle)
                    }
                    LoopLogSwipeActionContainer(
                        cornerRadius = 12.dp,
                        onEdit = { onEditMetric(row) },
                        onDelete = { onDeleteMetric(row.id) },
                    ) {
                        BodyHistoryRowItem(
                            row = row,
                            onEdit = { onEditMetric(row) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyHistoryRowItem(
    row: BodyMetricPointUi,
    onEdit: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val metricsText = buildString {
        append("${formatOneDecimal(row.weightKg)} kg")
        row.bodyFatPct?.let {
            append(" · ${formatOneDecimal(it)}%")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = row.dateLabel,
            style = typography.numericBody,
            color = colors.textSecondary,
        )
        Text(
            text = metricsText,
            style = typography.numericBody,
            color = colors.textPrimary,
        )
        if (row.sourceLabel.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = row.sourceLabel,
                    style = typography.caption,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BodyCircumferenceCard(
    circumference: BodyCircumferenceUi?,
    onAddClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    LoopLogCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        text = "身体围度",
                        style = typography.titleSm,
                        color = colors.textPrimary,
                    )
                    circumference?.updatedLabel?.takeIf { it.isNotBlank() }?.let { updated ->
                        Text(
                            text = updated,
                            style = typography.caption,
                            color = colors.textMuted,
                        )
                    }
                }
                LoopLogPillButton(
                    text = if (circumference != null) "更新围度" else "+ 记围度",
                    onClick = onAddClick,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircumferenceCell(
                    label = "腰围",
                    valueCm = circumference?.waistCm,
                    modifier = Modifier.weight(1f),
                )
                CircumferenceCell(
                    label = "胸围",
                    valueCm = circumference?.chestCm,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircumferenceCell(
                    label = "臂围",
                    valueCm = circumference?.armCm,
                    modifier = Modifier.weight(1f),
                )
                CircumferenceCell(
                    label = "大腿围",
                    valueCm = circumference?.thighCm,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CircumferenceCell(
    label: String,
    valueCm: Double?,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.canvas)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = typography.caption,
            color = colors.textSecondary,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = valueCm?.let(::formatOneDecimal) ?: "--",
                style = typography.numericBody,
                color = colors.textPrimary,
            )
            Text(
                text = "cm",
                style = typography.caption,
                color = colors.textMuted,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodySyncSheet(
    isBleScanning: Boolean,
    bleStatusMessage: String?,
    healthConnectAvailable: Boolean,
    onStartBleScan: () -> Unit,
    onStopBleScan: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onImportVendorExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "同步与导入",
                    style = typography.titleMd,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "关闭",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            if (isBleScanning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.workoutSoft)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = colors.workout,
                        )
                        Text(
                            text = bleStatusMessage?.takeIf { it.isNotBlank() } ?: "正在扫描附近蓝牙体脂秤…",
                            style = typography.label,
                            color = colors.workout,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    LoopLogPillButton(
                        text = "取消扫描",
                        onClick = onStopBleScan,
                        modifier = Modifier.fillMaxWidth(),
                        style = LoopLogButtonStyle.SOFT_OUTLINED,
                        accentColor = colors.workout,
                        softAccentColor = colors.surface,
                    )
                }
            } else {
                LoopLogPillButton(
                    text = "📡 蓝牙体脂秤直连",
                    onClick = onStartBleScan,
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = colors.workout,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                )
                bleStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
                    Text(
                        text = status,
                        style = typography.caption,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            LoopLogPillButton(
                text = "💚 Android Health Connect",
                onClick = onSyncHealthConnect,
                enabled = healthConnectAvailable,
                modifier = Modifier.fillMaxWidth(),
                accentColor = colors.habit,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            )
            if (!healthConnectAvailable) {
                Text(
                    text = "当前设备暂不可用 Health Connect",
                    style = typography.caption,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            LoopLogPillButton(
                text = "📦 导入华为 / 小米 / OPPO 导出包（ZIP / CSV）",
                onClick = onImportVendorExport,
                modifier = Modifier.fillMaxWidth(),
                style = LoopLogButtonStyle.MUTED,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyManualInputSheet(
    initialWeightKg: Double?,
    initialBodyFatPct: Double?,
    titleText: String = "记录体测数据",
    saveButtonText: String = "保存",
    onSave: (weightKg: Double, bodyFatPct: Double?) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var weightText by remember(initialWeightKg) {
        mutableStateOf(initialWeightKg?.let(::formatOneDecimal) ?: "")
    }
    var bodyFatText by remember(initialBodyFatPct) {
        mutableStateOf(initialBodyFatPct?.let(::formatOneDecimal) ?: "")
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember(initialWeightKg, initialBodyFatPct) { mutableStateOf(false) }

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
                Text(
                    text = titleText,
                    style = typography.titleMd,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = {
                        weightText = it
                        errorMessage = null
                    },
                    label = { Text("体重 (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = bodyFatText,
                    onValueChange = {
                        bodyFatText = it
                        errorMessage = null
                    },
                    label = { Text("体脂率 (%) 选填") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = typography.caption,
                    color = colors.danger,
                )
            }

            LoopLogPillButton(
                text = saveButtonText,
                onClick = {
                    val parsedWeight = weightText.trim().toDoubleOrNull()
                    if (parsedWeight == null || !parsedWeight.isFinite() || parsedWeight <= 0.0 || parsedWeight > 400.0) {
                        errorMessage = "请输入有效体重（kg）"
                        return@LoopLogPillButton
                    }
                    val trimmedFat = bodyFatText.trim()
                    val parsedFat = if (trimmedFat.isEmpty()) {
                        null
                    } else {
                        val v = trimmedFat.toDoubleOrNull()
                        if (v == null || !v.isFinite() || v !in 1.0..75.0) {
                            errorMessage = "体脂率需在 1.0% ~ 75.0% 之间"
                            return@LoopLogPillButton
                        }
                        v
                    }
                    onSave(parsedWeight, parsedFat)
                },
                modifier = Modifier.fillMaxWidth(),
                accentColor = colors.habit,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            )
            if (onDelete != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(if (confirmDelete) colors.danger.copy(alpha = 0.12f) else colors.surface)
                        .clickable(role = Role.Button) {
                            if (confirmDelete) onDelete() else confirmDelete = true
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (confirmDelete) "再次点击确认删除此记录" else "删除此记录",
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.danger,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircumferenceInputSheet(
    initial: BodyCircumferenceUi?,
    onSave: (waist: Double?, chest: Double?, arm: Double?, thigh: Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var waistText by remember(initial) { mutableStateOf(initial?.waistCm?.let(::formatOneDecimal) ?: "") }
    var chestText by remember(initial) { mutableStateOf(initial?.chestCm?.let(::formatOneDecimal) ?: "") }
    var armText by remember(initial) { mutableStateOf(initial?.armCm?.let(::formatOneDecimal) ?: "") }
    var thighText by remember(initial) { mutableStateOf(initial?.thighCm?.let(::formatOneDecimal) ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                Text(
                    text = "记录身体围度 (cm)",
                    style = typography.titleMd,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = LoopLogButtonStyle.MUTED,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = waistText,
                    onValueChange = {
                        waistText = it
                        errorMessage = null
                    },
                    label = { Text("腰围 (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = chestText,
                    onValueChange = {
                        chestText = it
                        errorMessage = null
                    },
                    label = { Text("胸围 (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = armText,
                    onValueChange = {
                        armText = it
                        errorMessage = null
                    },
                    label = { Text("臂围 (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = thighText,
                    onValueChange = {
                        thighText = it
                        errorMessage = null
                    },
                    label = { Text("大腿围 (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = typography.caption,
                    color = colors.danger,
                )
            }

            LoopLogPillButton(
                text = "保存",
                onClick = {
                    val waist = parseOptionalPositiveCm(waistText)
                    val chest = parseOptionalPositiveCm(chestText)
                    val arm = parseOptionalPositiveCm(armText)
                    val thigh = parseOptionalPositiveCm(thighText)
                    val hasInvalidInput = listOf(
                        waistText to waist,
                        chestText to chest,
                        armText to arm,
                        thighText to thigh,
                    ).any { (raw, parsed) -> raw.isNotBlank() && parsed == null }

                    if (hasInvalidInput) {
                        errorMessage = "请输入有效的正数围度（cm）"
                        return@LoopLogPillButton
                    }
                    if (waist == null && chest == null && arm == null && thigh == null) {
                        errorMessage = "请至少填写一项围度数据"
                        return@LoopLogPillButton
                    }
                    onSave(waist, chest, arm, thigh)
                },
                modifier = Modifier.fillMaxWidth(),
                accentColor = colors.habit,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun parseOptionalPositiveCm(raw: String): Double? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val value = trimmed.toDoubleOrNull() ?: return null
    return value.takeIf { it.isFinite() && it in 5.0..300.0 }
}

@Preview(showBackground = true, name = "BodyScreen - Light")
@Composable
private fun BodyScreenLightPreview() {
    LoopLogTheme(darkTheme = false) {
        BodyScreen(
            state = previewBodyState(),
            callbacks = BodyScreenCallbacks(),
            modifier = Modifier.background(LoopLogTheme.colors.canvas),
        )
    }
}

@Preview(showBackground = true, name = "BodyScreen - Dark")
@Composable
private fun BodyScreenDarkPreview() {
    LoopLogTheme(darkTheme = true) {
        BodyScreen(
            state = previewBodyState(),
            callbacks = BodyScreenCallbacks(),
            modifier = Modifier.background(LoopLogTheme.colors.canvas),
        )
    }
}

private fun previewBodyState(): BodyScreenUiState {
    val points = listOf(
        BodyMetricPointUi("1", "11/15", 72.8, 17.1, 60.4, "小米导入"),
        BodyMetricPointUi("2", "11/20", 72.5, 16.9, 60.2, "华为导入"),
        BodyMetricPointUi("3", "11/25", 72.1, 16.8, 60.0, "蓝牙秤"),
        BodyMetricPointUi("4", "12/01", 71.9, 16.5, 60.0, "蓝牙秤"),
        BodyMetricPointUi("5", "12/06", 71.7, 16.4, 59.9, "手动"),
        BodyMetricPointUi("6", "12/09", 71.4, 16.2, 59.8, "蓝牙秤"),
    )
    return BodyScreenUiState(
        latestWeightKg = 71.4,
        weightDeltaKg = -0.3,
        latestBmi = 23.1,
        latestBodyFatPct = 16.2,
        bodyFatDeltaPct = -0.2,
        latestSourceLabel = "蓝牙秤",
        latestLeanMassKg = 59.8,
        targetWeightKg = 70.0,
        chartPoints = points,
        historyRows = points.reversed(),
        circumference = BodyCircumferenceUi(
            waistCm = 78.5,
            chestCm = 99.0,
            armCm = 36.2,
            thighCm = 56.5,
            updatedLabel = "12/06",
        ),
        isBleScanning = false,
        bleStatusMessage = null,
        healthConnectAvailable = true,
    )
}
