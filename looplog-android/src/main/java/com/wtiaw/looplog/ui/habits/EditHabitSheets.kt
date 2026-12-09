package com.wtiaw.looplog.ui.habits

import androidx.compose.animation.AnimatedVisibility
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
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedManageSheet(
    med: MedCardUi,
    onAddSlot: () -> Unit,
    onUpdateSlot: (slotId: String, hour: Int, minute: Int, sceneTag: MedSceneTag, items: List<MedItemInput>) -> Unit,
    onDeleteSlot: (slotId: String) -> Unit,
    onRemoveWidget: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingSlotId by remember { mutableStateOf<String?>(null) }
    var confirmRemoveWidget by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.med,
        unfocusedBorderColor = colors.borderStrong,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.med,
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
                    text = "编辑 · 定时用药",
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
                        text = "完成",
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
                        val isEditing = editingSlotId == slot.id
                        var hourText by remember(slot.id, isEditing) {
                            mutableStateOf(slot.hour.toString().padStart(2, '0'))
                        }
                        var minText by remember(slot.id, isEditing) {
                            mutableStateOf(slot.minute.toString().padStart(2, '0'))
                        }
                        var scene by remember(slot.id, isEditing) { mutableStateOf(slot.sceneTag) }
                        var draftItems by remember(slot.id, isEditing) {
                            mutableStateOf(
                                slot.items.ifEmpty { listOf(MedItemInput(slot.itemsSummary, "")) },
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .background(colors.surfaceMuted)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LoopLogPillButton(
                                        text = if (isEditing) "收起" else "修改",
                                        onClick = { editingSlotId = if (isEditing) null else slot.id },
                                        style = LoopLogButtonStyle.SURFACE,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                    LoopLogPillButton(
                                        text = "删除",
                                        onClick = { onDeleteSlot(slot.id) },
                                        style = LoopLogButtonStyle.SURFACE,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isEditing) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HorizontalDivider(color = colors.borderSubtle)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = hourText,
                                            onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                                            label = { Text("时") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = minText,
                                            onValueChange = { minText = it.filter(Char::isDigit).take(2) },
                                            label = { Text("分") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = fieldColors,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        MedSceneTag.entries.forEach { tag ->
                                            val sel = scene == tag
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (sel) colors.med else colors.surface)
                                                    .clickable(role = Role.RadioButton) { scene = tag }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    text = tag.toDisplayLabel(),
                                                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                                )
                                            }
                                        }
                                    }
                                    MedItemsTwoFieldEditor(
                                        items = draftItems,
                                        onItemsChange = { draftItems = it },
                                    )
                                    val validDrafts = draftItems.filter { it.name.isNotBlank() }
                                    LoopLogPillButton(
                                        text = "保存此时段",
                                        onClick = {
                                            val h = (hourText.toIntOrNull() ?: slot.hour).coerceIn(0, 23)
                                            val m = (minText.toIntOrNull() ?: slot.minute).coerceIn(0, 59)
                                            onUpdateSlot(slot.id, h, m, scene, validDrafts)
                                            editingSlotId = null
                                        },
                                        enabled = validDrafts.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth(),
                                        accentColor = colors.med,
                                        contentPadding = PaddingValues(vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(if (confirmRemoveWidget) colors.danger.copy(alpha = 0.12f) else colors.surface)
                    .clickable(role = Role.Button) {
                        if (confirmRemoveWidget) onRemoveWidget() else confirmRemoveWidget = true
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (confirmRemoveWidget) "再次点击确认移除定时用药" else "移除定时用药组件",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.danger,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Structured two-field medication items editor: each row captures separate
 * "药物名" (name) and "数量" (amount/dose), with "+ 再加一种药" for multi-med slots.
 */
@Composable
internal fun MedItemsTwoFieldEditor(
    items: List<MedItemInput>,
    onItemsChange: (List<MedItemInput>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.med,
        unfocusedBorderColor = colors.borderStrong,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.med,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { newName ->
                        onItemsChange(
                            items.mapIndexed { i, cur -> if (i == index) cur.copy(name = newName) else cur },
                        )
                    },
                    label = { Text("药物名") },
                    placeholder = { Text("如 维D3", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1.35f),
                )
                OutlinedTextField(
                    value = item.amount,
                    onValueChange = { newAmt ->
                        onItemsChange(
                            items.mapIndexed { i, cur -> if (i == index) cur.copy(amount = newAmt) else cur },
                        )
                    },
                    label = { Text("数量") },
                    placeholder = { Text("如 2粒", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                if (items.size > 1) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surfaceMuted)
                            .clickable(role = Role.Button) {
                                onItemsChange(items.filterIndexed { i, _ -> i != index })
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "×",
                            style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }

        LoopLogPillButton(
            text = "+ 再加一种药",
            onClick = { onItemsChange(items + MedItemInput()) },
            style = LoopLogButtonStyle.SOFT,
            accentColor = colors.med,
            softAccentColor = colors.medSoft,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditHabitSheet(
    habit: MatrixHabitUi,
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
    val initialFreqIdx = remember(habit.habitId, habit.freqNum, habit.freqDen) {
        freqOptions.indexOfFirst { (_, pair) -> pair.first == habit.freqNum && pair.second == habit.freqDen }
    }
    var selectedFreqIdx by remember(habit.habitId, initialFreqIdx) { mutableIntStateOf(initialFreqIdx) }
    var unitText by remember(habit.habitId, habit.unit) { mutableStateOf(habit.unit) }
    var targetText by remember(habit.habitId, habit.targetValue) {
        mutableStateOf(formatHabitNumber(habit.targetValue))
    }
    var stepText by remember(habit.habitId, habit.quickStep) {
        mutableStateOf(formatHabitNumber(habit.quickStep))
    }
    var pinHome by remember(habit.habitId, habit.pinHomeCard) { mutableStateOf(habit.pinHomeCard) }
    var confirmDelete by remember(habit.habitId) { mutableStateOf(false) }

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
                    text = "编辑 · ${habit.name}",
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
                        text = "打卡频率",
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
                                    .clickable(role = Role.RadioButton) { selectedFreqIdx = idx }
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
                    .background(if (confirmDelete) colors.danger.copy(alpha = 0.12f) else colors.surface)
                    .clickable(role = Role.Button) {
                        if (confirmDelete) onDelete(habit.habitId) else confirmDelete = true
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (confirmDelete) "再次点击确认删除" else "删除此习惯",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.danger,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
