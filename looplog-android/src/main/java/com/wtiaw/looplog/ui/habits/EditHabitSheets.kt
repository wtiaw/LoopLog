package com.wtiaw.looplog.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedManageSheet(
    med: MedCardUi,
    onAddSlot: () -> Unit,
    onDeleteSlot: (slotId: String) -> Unit,
    onRemoveWidget: () -> Unit,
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
                    text = "管理定时用药",
                    style = typography.titleSm,
                    color = colors.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoopLogPillButton(
                        text = "+ 加时段",
                        onClick = onAddSlot,
                        accentColor = colors.med,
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

            if (med.slots.isEmpty()) {
                Text(
                    text = "暂无用药时段，点击右上角「+ 加时段」添加",
                    style = typography.label,
                    color = colors.textMuted,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    med.slots.forEach { slot ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceMuted)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${slot.planTime} · ${slot.sceneLabel}",
                                    style = typography.numericBody,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = slot.itemsSummary,
                                    style = typography.caption,
                                    color = colors.textSecondary,
                                )
                            }
                            LoopLogPillButton(
                                text = "删除",
                                onClick = { onDeleteSlot(slot.id) },
                                style = LoopLogButtonStyle.SURFACE,
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRemoveWidget)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "移除定时用药组件",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.danger,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditHabitSheet(
    habit: MatrixHabitUi,
    pinnedNumerical: PinnedNumericalUi?,
    onSave: (
        habitId: Long,
        name: String,
        freqNum: Int?,
        freqDen: Int?,
        targetValue: Double?,
        unit: String?,
        pinHomeCard: Boolean?,
        quickStep: Double?,
    ) -> Unit,
    onEditWorkoutLink: () -> Unit,
    onDelete: (habitId: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isNumerical = habit.presetType == HabitPresetType.STANDARD_NUM
    val isWorkoutLink = habit.presetType == HabitPresetType.WORKOUT_LINK

    var name by remember(habit.habitId) { mutableStateOf(habit.name) }
    val freqOptions = remember {
        listOf(
            "每天" to (1 to 1),
            "每周 3 次" to (3 to 7),
            "每周 5 次" to (5 to 7),
            "每隔 1 天" to (1 to 2),
        )
    }
    var selectedFreqIdx by remember(habit.habitId) { mutableIntStateOf(-1) }
    var unitText by remember(habit.habitId, pinnedNumerical) {
        mutableStateOf(pinnedNumerical?.unit ?: "")
    }
    var targetText by remember(habit.habitId, pinnedNumerical) {
        mutableStateOf(pinnedNumerical?.targetValue?.let(::formatHabitNumber) ?: "")
    }
    var stepText by remember(habit.habitId, pinnedNumerical) {
        mutableStateOf(pinnedNumerical?.step?.let(::formatHabitNumber) ?: "")
    }
    var pinHome by remember(habit.habitId, pinnedNumerical) {
        mutableStateOf(pinnedNumerical != null)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.habit,
        unfocusedBorderColor = colors.borderStrong,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.habit,
    )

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
                    text = if (isWorkoutLink) "编辑训记联动" else "编辑习惯",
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

            if (isWorkoutLink) {
                LoopLogPillButton(
                    text = "调整每周目标与联动规则",
                    onClick = onEditWorkoutLink,
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = colors.workout,
                    contentPadding = PaddingValues(vertical = 11.dp),
                )
            } else {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("习惯名称") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!isNumerical) {
                    Text(
                        text = "修改频率（可选）",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        freqOptions.forEachIndexed { idx, (label, _) ->
                            val selected = selectedFreqIdx == idx
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) colors.habit else colors.surfaceMuted)
                                    .clickable(role = Role.RadioButton) {
                                        selectedFreqIdx = if (selected) -1 else idx
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { targetText = it },
                            label = { Text("目标值") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = unitText,
                            onValueChange = { unitText = it },
                            label = { Text("单位") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = stepText,
                            onValueChange = { stepText = it },
                            label = { Text("步进") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceMuted)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "在首页展开为快捷卡片",
                            style = typography.label,
                            color = colors.textPrimary,
                        )
                        Switch(
                            checked = pinHome,
                            onCheckedChange = { pinHome = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.habit,
                            ),
                        )
                    }
                }

                LoopLogPillButton(
                    text = "保存修改",
                    onClick = {
                        val freq = freqOptions.getOrNull(selectedFreqIdx)?.second
                        onSave(
                            habit.habitId,
                            name.trim(),
                            freq?.first,
                            freq?.second,
                            targetText.toDoubleOrNull()?.takeIf { it > 0.0 },
                            unitText.trim().takeIf { it.isNotEmpty() },
                            if (isNumerical) pinHome else null,
                            stepText.toDoubleOrNull()?.takeIf { it > 0.0 },
                        )
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = colors.habit,
                    contentPadding = PaddingValues(vertical = 11.dp),
                )
            }

            HorizontalDivider(color = colors.borderSubtle)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { onDelete(habit.habitId) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "删除此习惯",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.danger,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
