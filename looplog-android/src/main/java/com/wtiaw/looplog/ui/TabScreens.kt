package com.wtiaw.looplog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopCheckCell
import com.wtiaw.looplog.designsystem.LoopCheckState
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.PillCapsuleIcon
import com.wtiaw.looplog.designsystem.SettingsGearIcon
import com.wtiaw.looplog.designsystem.StopwatchIcon
import com.wtiaw.looplog.designsystem.WaterDropIcon
import com.wtiaw.looplog.designsystem.WaterWaveProgressBar
import com.wtiaw.looplog.workoutcore.body.BodyMetricCalculator
import com.wtiaw.looplog.workoutcore.workout.BuiltInExerciseSeeds
import com.wtiaw.looplog.workoutcore.workout.BuiltInTemplateSeeds
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun todayHeaderDate(): String {
    val today = LocalDate.now()
    val formatter = DateTimeFormatter.ofPattern("M月d日 · E", Locale.CHINA)
    return today.format(formatter)
}

@Composable
fun HabitsTabScreen(
    trainEnabled: Boolean,
    onQuickStartTrain: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val today = remember { LocalDate.now() }
    val dateLabels = remember(today) {
        (4 downTo 1).map { d ->
            val target = today.minusDays(d.toLong())
            "${target.monthValue}/${target.dayOfMonth}"
        } + "今"
    }

    var waterMl by remember { mutableIntStateOf(1450) }
    val waterTarget = 2000
    var medDone1 by remember { mutableStateOf(true) }
    var medDone2 by remember { mutableStateOf(false) }

    val workoutDays = remember {
        mutableStateMapOf(
            0 to LoopCheckState.REST,
            1 to LoopCheckState.REST,
            2 to LoopCheckState.DONE,
            3 to LoopCheckState.REST,
            4 to LoopCheckState.TODAY_TODO,
        )
    }
    val readingDays = remember {
        mutableStateMapOf(
            0 to LoopCheckState.DONE,
            1 to LoopCheckState.DONE,
            2 to LoopCheckState.DONE,
            3 to LoopCheckState.DONE,
            4 to LoopCheckState.DONE,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("习惯", style = typography.display, color = colors.textPrimary)
                    Text(
                        text = todayHeaderDate(),
                        style = typography.label,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LoopLogPillButton(
                    text = "+ 新建",
                    onClick = { onShowMessage("Phase 2 接入完整 + 新建两步流") },
                    accentColor = colors.habit,
                )
            }
        }

        // Upper Zone 1: Slim 2-row Water Card
        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.waterSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            WaterDropIcon(size = 18.dp, tint = colors.water)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("每日喝水", style = typography.body.copy(fontWeight = FontWeight.ExtraBold))
                                Text(
                                    text = "$waterMl / $waterTarget ml",
                                    style = typography.numericBody,
                                    color = colors.water,
                                )
                            }
                            WaterWaveProgressBar(
                                progress = (waterMl.toFloat() / waterTarget).coerceIn(0f, 1f),
                                height = 11.dp,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LoopLogPillButton(
                            text = "+200",
                            onClick = { waterMl += 200 },
                            modifier = Modifier.weight(1f),
                            style = LoopLogButtonStyle.SOFT_OUTLINED,
                            accentColor = colors.water,
                            softAccentColor = colors.waterSoft,
                        )
                        LoopLogPillButton(
                            text = "+300 ml",
                            onClick = { waterMl += 300 },
                            modifier = Modifier.weight(1f),
                            style = LoopLogButtonStyle.PRIMARY,
                            accentColor = colors.water,
                        )
                        LoopLogPillButton(
                            text = "+500",
                            onClick = { waterMl += 500 },
                            modifier = Modifier.weight(1f),
                            style = LoopLogButtonStyle.MUTED,
                        )
                    }
                }
            }
        }

        // Upper Zone 2: Slim Med Card (no left hollow circle, unique right action)
        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            Text("定时用药", style = typography.body.copy(fontWeight = FontWeight.ExtraBold))
                        }
                        val doneCnt = listOf(medDone1, medDone2).count { it }
                        Text(
                            text = "$doneCnt / 2",
                            style = typography.numericBody,
                            color = colors.med,
                        )
                    }

                    MedSlotRow(
                        planTime = "07:30",
                        scene = "饭前",
                        items = "护胃药 2粒",
                        done = medDone1,
                        actualTime = "07:34",
                        isDue = false,
                        onToggle = { medDone1 = !medDone1 },
                    )
                    MedSlotRow(
                        planTime = "12:30",
                        scene = "饭后",
                        items = "维D3 2粒",
                        done = medDone2,
                        actualTime = "12:32",
                        isDue = !medDone2,
                        onToggle = { medDone2 = !medDone2 },
                    )
                }
            }
        }

        // Lower Zone: Loop 5-Day Aligned Matrix
        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dateLabels.forEachIndexed { idx, lbl ->
                                Text(
                                    text = lbl,
                                    modifier = Modifier.width(30.dp),
                                    textAlign = TextAlign.Center,
                                    style = typography.caption.copy(
                                        fontWeight = if (idx == 4) FontWeight.ExtraBold else FontWeight.Bold,
                                    ),
                                    color = if (idx == 4) colors.habit else colors.textMuted,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.borderSubtle)

                    if (trainEnabled) {
                        val todayWorkoutDone = workoutDays[4] == LoopCheckState.DONE
                        HabitMatrixRow(
                            title = "力量训练",
                            meta = "每周 3 次",
                            accentColor = colors.workout,
                            softColor = colors.workoutSoft,
                            icon = { DumbbellIcon(size = 16.dp, tint = colors.workout) },
                            states = (0..4).map { workoutDays[it] ?: LoopCheckState.MISSED },
                            onTodayClick = {
                                workoutDays[4] = if (todayWorkoutDone) LoopCheckState.TODAY_TODO else LoopCheckState.DONE
                            },
                            onPastClick = { onShowMessage("长按过去日期可补卡") },
                            onPastLongClick = { col ->
                                val cur = workoutDays[col]
                                workoutDays[col] = if (cur == LoopCheckState.DONE) LoopCheckState.MISSED else LoopCheckState.DONE
                            },
                        )
                        if (!todayWorkoutDone) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.workoutSoft)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "推荐 · 推日 · 胸 / 肩 / 三头",
                                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.workout,
                                )
                                LoopLogPillButton(
                                    text = "▶ 去开练",
                                    onClick = onQuickStartTrain,
                                    accentColor = colors.workout,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = colors.borderSubtle)
                    }

                    HabitMatrixRow(
                        title = "睡前阅读",
                        meta = "每天 · 连续 8 天",
                        accentColor = colors.habit,
                        softColor = colors.habitSoft,
                        icon = { HabitCheckIcon(size = 16.dp, tint = colors.habit) },
                        states = (0..4).map { readingDays[it] ?: LoopCheckState.MISSED },
                        onTodayClick = {
                            readingDays[4] = if (readingDays[4] == LoopCheckState.DONE) {
                                LoopCheckState.TODAY_TODO
                            } else {
                                LoopCheckState.DONE
                            }
                        },
                        onPastClick = { onShowMessage("长按过去日期可补卡") },
                        onPastLongClick = { col ->
                            val cur = readingDays[col]
                            readingDays[col] = if (cur == LoopCheckState.DONE) LoopCheckState.MISSED else LoopCheckState.DONE
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MedSlotRow(
    planTime: String,
    scene: String,
    items: String,
    done: Boolean,
    actualTime: String,
    isDue: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val rowBg = when {
        done -> colors.habitSoft
        isDue -> colors.workoutSoft
        else -> colors.surfaceMuted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(planTime, style = typography.numericBody, color = colors.textPrimary)
            Text(
                text = scene,
                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textSecondary,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.7f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Text(items, style = typography.label, color = colors.textPrimary)
        }
        if (done) {
            Text(
                text = "✓ $actualTime",
                style = typography.numericBody,
                color = colors.habit,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        } else {
            LoopLogPillButton(
                text = "服药",
                onClick = onToggle,
                style = if (isDue) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.MUTED,
                accentColor = colors.workout,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun HabitMatrixRow(
    title: String,
    meta: String,
    accentColor: Color,
    softColor: Color,
    icon: @Composable () -> Unit,
    states: List<LoopCheckState>,
    onTodayClick: () -> Unit,
    onPastClick: () -> Unit,
    onPastLongClick: (Int) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(softColor),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = typography.body.copy(fontWeight = FontWeight.ExtraBold), color = colors.textPrimary)
            Text(meta, style = typography.caption, color = colors.textSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            states.forEachIndexed { idx, cellState ->
                val isToday = idx == states.lastIndex
                LoopCheckCell(
                    state = cellState,
                    accentColor = accentColor,
                    onClick = { if (isToday) onTodayClick() else onPastClick() },
                    onLongClick = if (!isToday) { { onPastLongClick(idx) } } else null,
                )
            }
        }
    }
}

@Composable
fun TrainTabScreen(onShowMessage: (String) -> Unit) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val templates = remember { BuiltInTemplateSeeds.templates }
    val exerciseMap = remember { BuiltInExerciseSeeds.exercises.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("训记", style = typography.display, color = colors.textPrimary)
                    Text(
                        text = todayHeaderDate(),
                        style = typography.label,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LoopLogPillButton(
                    text = "动作库 (${BuiltInExerciseSeeds.exercises.size})",
                    onClick = { onShowMessage("内置 ${BuiltInExerciseSeeds.exercises.size} 个动作，Phase 3 接入抽屉") },
                    style = LoopLogButtonStyle.MUTED,
                )
            }
        }

        item {
            LoopLogCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (colors.isDark) colors.workoutSoft else colors.workout,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "自由训练",
                        style = typography.titleSm,
                        color = if (colors.isDark) colors.workout else Color.White,
                    )
                    LoopLogPillButton(
                        text = "+ 开始训练",
                        onClick = { onShowMessage("Phase 3 接入实时训练与前台倒计时") },
                        style = if (colors.isDark) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.SOFT_OUTLINED,
                        accentColor = colors.workout,
                        softAccentColor = Color.White,
                    )
                }
            }
        }

        item {
            Text("我的模板", style = typography.titleSm, color = colors.textPrimary)
        }

        templates.forEachIndexed { idx, tpl ->
            item(key = tpl.id) {
                val names = tpl.exercises.mapNotNull { exerciseMap[it.exerciseId]?.name }.joinToString(" · ")
                val firstRest = tpl.exercises.firstOrNull()?.restSec ?: 90
                LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.workoutSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = tpl.splitShort,
                                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                                        color = colors.workout,
                                    )
                                }
                                Text(tpl.name, style = typography.body.copy(fontWeight = FontWeight.ExtraBold))
                            }
                            LoopLogPillButton(
                                text = "开练",
                                onClick = { onShowMessage("启动：${tpl.name}") },
                                style = if (idx == 0) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.SOFT_OUTLINED,
                                accentColor = colors.workout,
                                softAccentColor = colors.workoutSoft,
                            )
                        }
                        Text(names, style = typography.caption, color = colors.textSecondary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StopwatchIcon(size = 13.dp, tint = colors.textMuted)
                            Text(
                                text = "${tpl.exercises.size} 个动作 · ${WorkoutLogic.formatRestDuration(firstRest)}",
                                style = typography.caption,
                                color = colors.textMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BodyTabScreen(
    settings: AppUserSettings,
    onShowMessage: (String) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val weightKg = 71.4
    val fatPct = 16.2
    val bmi = BodyMetricCalculator.calculateBmi(weightKg, settings.profileHeightCm.toDouble())
    val leanKg = BodyMetricCalculator.calculateLeanMassKg(weightKg, fatPct)
    val diffTarget = (weightKg - settings.profileTargetWeightKg).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("身体", style = typography.display, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoopLogPillButton(
                        text = "↻ 同步",
                        onClick = { onShowMessage("支持 BLE 蓝牙秤 / Health Connect / 导出包导入") },
                        style = LoopLogButtonStyle.MUTED,
                    )
                    LoopLogPillButton(
                        text = "+ 记录",
                        onClick = { onShowMessage("手动录入体测数据") },
                        accentColor = colors.habit,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BodyKpiTile(
                    label = "体重",
                    value = "$weightKg",
                    unit = "kg",
                    sub = "BMI ${bmi ?: "--"}",
                    subColor = colors.habit,
                    modifier = Modifier.weight(1f),
                )
                BodyKpiTile(
                    label = "体脂率",
                    value = "$fatPct",
                    unit = "%",
                    sub = "蓝牙秤",
                    subColor = colors.workout,
                    modifier = Modifier.weight(1f),
                )
                BodyKpiTile(
                    label = "瘦体重",
                    value = "${leanKg ?: "--"}",
                    unit = "kg",
                    sub = "距目标 ${"%.1f".format(diffTarget)}kg",
                    subColor = colors.med,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("身体围度", style = typography.titleSm)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircChip("腰围", "78.5 cm", Modifier.weight(1f))
                        CircChip("胸围", "99.0 cm", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircChip("臂围", "36.2 cm", Modifier.weight(1f))
                        CircChip("大腿围", "56.5 cm", Modifier.weight(1f))
                    }
                }
            }
        }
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
            Text(label, style = typography.caption, color = colors.textSecondary)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(value, style = typography.numericDisplay, color = colors.textPrimary)
                Text(unit, style = typography.caption, color = colors.textSecondary)
            }
            Text(sub, style = typography.caption.copy(fontWeight = FontWeight.ExtraBold), color = subColor)
        }
    }
}

@Composable
private fun CircChip(label: String, value: String, modifier: Modifier = Modifier) {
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
        Text(label, style = typography.caption, color = colors.textSecondary)
        Text(value, style = typography.numericBody, color = colors.textPrimary)
    }
}

@Composable
fun TrackTabScreen(
    settings: AppUserSettings,
    onOpenSettings: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var filter by remember { mutableStateOf("all") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("轨迹", style = typography.display, color = colors.textPrimary)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    SettingsGearIcon(size = 19.dp, tint = colors.textPrimary)
                }
            }
        }

        // Top Monthly Summary Strip
        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    SummaryMetric("86%", "本月习惯", colors.habit)
                    if (settings.modules.trainEnabled) SummaryMetric("8 次", "本月训记", colors.workout)
                    if (settings.modules.bodyEnabled) SummaryMetric("6 次", "本月体测", colors.med)
                }
            }
        }

        // Filterable Calendar Header Card
        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${LocalDate.now().year} 年 ${LocalDate.now().monthValue} 月",
                            style = typography.titleSm,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterPill("习惯", filter == "habit", colors.habit) {
                                filter = if (filter == "habit") "all" else "habit"
                            }
                            if (settings.modules.trainEnabled) {
                                FilterPill("训记", filter == "train", colors.workout) {
                                    filter = if (filter == "train") "all" else "train"
                                }
                            }
                            if (settings.modules.bodyEnabled) {
                                FilterPill("体测", filter == "body", colors.med) {
                                    filter = if (filter == "body") "all" else "body"
                                }
                            }
                        }
                    }
                    Text(
                        text = when (filter) {
                            "habit" -> "单维度视图：习惯热力图"
                            "train" -> "单维度视图：推 / 拉 / 腿分化标签"
                            "body" -> "单维度视图：体测体重微标"
                            else -> "全维度聚合月历（Phase 3 接入完整 31 日网格）"
                        },
                        style = typography.caption,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // Read-Only Day Snapshot
        item {
            LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(todayHeaderDate(), style = typography.titleSm)
                    Text(
                        text = "这一天还没有留下记录",
                        style = typography.body,
                        color = colors.textMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(value: String, label: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = LoopLogTheme.typography.numericDisplay, color = accent)
        Text(label, style = LoopLogTheme.typography.caption, color = LoopLogTheme.colors.textSecondary)
    }
}

@Composable
private fun FilterPill(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    LoopLogPillButton(
        text = label,
        onClick = onClick,
        style = if (active) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.MUTED,
        accentColor = accent,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    )
}
