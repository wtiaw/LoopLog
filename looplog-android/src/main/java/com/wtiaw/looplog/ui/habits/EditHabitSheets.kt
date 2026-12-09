package com.wtiaw.looplog.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme

/**
 * Lightweight medication overview drawer opened from the Med card header.
 * Adding or editing any slot delegates directly to the unified [HabitEditorSheet],
 * keeping create and edit 100% consistent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedManageSheet(
    med: MedCardUi,
    onAddSlot: () -> Unit,
    onEditSlot: (MedSlotUi) -> Unit,
    onDeleteSlot: (slotId: String) -> Unit,
    onRemoveWidget: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmRemoveWidget by remember { mutableStateOf(false) }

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
                    text = "管理 · 定时用药",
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .background(colors.canvas)
                                .clickable(role = Role.Button) { onEditSlot(slot) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                    text = "编辑",
                                    onClick = { onEditSlot(slot) },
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
 * Structured two-field medication items editor shared by both create and edit flows:
 * each row captures separate "药物名" (name) and "数量" (amount/dose),
 * with "+ 再加一种药" for multi-med slots.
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
        unfocusedBorderColor = colors.borderSubtle,
        focusedContainerColor = colors.canvas,
        unfocusedContainerColor = colors.canvas,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.med,
        unfocusedLabelColor = colors.textSecondary,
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
                    label = { Text("药物名", style = typography.caption) },
                    placeholder = { Text("如 维D3", style = typography.body, color = colors.textMuted) },
                    singleLine = true,
                    shape = LoopLogTheme.shapes.input,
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
                    label = { Text("数量", style = typography.caption) },
                    placeholder = { Text("如 2粒", style = typography.body, color = colors.textMuted) },
                    singleLine = true,
                    shape = LoopLogTheme.shapes.input,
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
