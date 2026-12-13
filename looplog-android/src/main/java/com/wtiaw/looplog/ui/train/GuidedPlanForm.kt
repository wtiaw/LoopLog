package com.wtiaw.looplog.ui.train

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.workoutcore.workout.BuiltInExerciseSeeds
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanBundle
import com.wtiaw.looplog.workoutcore.workout.GuidedPlan
import java.time.LocalDate

@Composable
private fun ColumnScope.PlanChoice(
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Text(title, style = LoopLogTheme.typography.label, color = LoopLogTheme.colors.textPrimary)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { index, name ->
            Choice(name, index == selected) { onSelect(index) }
        }
    }
}

@Composable
private fun RowScope.Choice(name: String, active: Boolean, onClick: () -> Unit) {
    val colors = LoopLogTheme.colors
    val background by animateColorAsState(if (active) colors.workout else colors.surfaceMuted)
    Box(
        Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(background)
            .selectable(active, role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp).padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(name, style = LoopLogTheme.typography.label,
            color = if (active) colors.onAccent else colors.textPrimary)
    }
}

@Composable
internal fun ColumnScope.GuidedPlanForm(replacing: Boolean, onUse: (BuiltInPlanBundle) -> Unit) {
    val today = remember { LocalDate.now() }
    val colors = LoopLogTheme.colors
    val type = LoopLogTheme.typography
    var experience by rememberSaveable { mutableIntStateOf(0) }
    var location by rememberSaveable { mutableIntStateOf(0) }
    var goal by rememberSaveable { mutableIntStateOf(0) }
    var time by rememberSaveable { mutableIntStateOf(1) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var days by rememberSaveable {
        mutableStateOf(listOf(0L, 2L, 4L).map { today.plusDays(it).dayOfWeek.value })
    }
    var preview by rememberSaveable { mutableStateOf(false) }
    val minutes = listOf(25, 45, 60)[time]
    val request = GuidedPlan(days.toSet(), location == 1, experience == 1, goal == 1, minutes, mode == 1)
    val bundle = remember(request) { if (days.size in 2..4) request.generate(today) else null }
    val scroll = rememberScrollState()
    LaunchedEffect(preview) { scroll.scrollTo(0) }
    Column(Modifier.weight(1f, fill = false).verticalScroll(scroll).animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (!preview || bundle == null) {
            PlanChoice("训练经验", listOf("刚开始", "有经验"), experience) { experience = it }
            PlanChoice("训练场地", listOf("健身房", "在家徒手"), location) { location = it }
            PlanChoice("主要目标", listOf("日常活动", "增强力量"), goal) { goal = it }
            PlanChoice("每次可用时间", listOf("25 分钟", "45 分钟", "60 分钟"), time) { time = it }
            PlanChoice("排期方式", listOf("固定星期", "按进度继续"), mode) { mode = it }
            Text("选择每周方便的 2–4 天 · 已选 ${days.size} 天", style = type.label, color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                "一二三四五六日".forEachIndexed { index, name ->
                    val day = index + 1
                    Choice(name.toString(), day in days) {
                        days = if (day in days) days - day else days + day
                    }
                }
            }
            Text(if (mode == 0) "固定在所选日期训练，错过时可补练。"
                else "按所选日期安排第一周，漏练后从未完成的一课继续。",
                style = type.caption, color = colors.textSecondary)
        } else {
            val plan = bundle.plan
            Text(plan.name, style = type.titleMd, color = colors.textPrimary)
            Text("${plan.cadenceBadge} · 每次约 $minutes 分钟", style = type.body, color = colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { offset ->
                    val weekday = today.plusDays(offset.toLong()).dayOfWeek.value
                    val slot = plan.slots.first { it.dayKey == if (request.flexible) offset else weekday }
                    Column(Modifier.weight(1f).background(
                        if (slot.templateId == null) colors.surfaceMuted else colors.workout.copy(alpha = .2f),
                        RoundedCornerShape(12.dp)).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (offset == 0) "今" else "一二三四五六日"[weekday - 1].toString(),
                            color = colors.textSecondary, style = type.caption)
                        Text(slot.shortLabel, color = colors.textPrimary, style = type.label)
                    }
                }
            }
            val names = remember { BuiltInExerciseSeeds.exercises.associate { it.id to it.name } }
            bundle.templates.forEach { template ->
                Column(Modifier.fillMaxWidth().background(colors.surfaceMuted, RoundedCornerShape(16.dp))
                    .padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(template.splitShort, color = colors.textPrimary, style = type.body.copy(fontWeight = FontWeight.Bold))
                    template.exercises.forEach { exercise ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(names.getValue(exercise.exerciseId), color = colors.textPrimary, style = type.label)
                            Text("${exercise.targetSets} 组 × ${exercise.targetReps} 次", color = colors.textSecondary, style = type.caption)
                        }
                    }
                }
            }
            Text("开练后可调整次数和重量。已编辑的同款模板会保留你的修改。", color = colors.textSecondary, style = type.caption)
            if (replacing) Text("启用后替换当前排期，保留历史记录。", color = colors.textPrimary, style = type.label)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (preview) LoopLogPillButton(text = "修改", style = LoopLogButtonStyle.MUTED, onClick = { preview = false })
        LoopLogPillButton(
            text = if (preview) "启用这套计划" else "预览训练计划",
            enabled = bundle != null,
            onClick = { if (preview) bundle?.let(onUse) else preview = true },
            style = LoopLogButtonStyle.PRIMARY, accentColor = colors.workout, modifier = Modifier.weight(1f),
        )
    }
}
