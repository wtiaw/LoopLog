package com.wtiaw.looplog.ui.habits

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.BodyTrendIcon
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopCheckCell
import com.wtiaw.looplog.designsystem.LoopCheckState
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.PillCapsuleIcon
import com.wtiaw.looplog.designsystem.WaterDropIcon
import com.wtiaw.looplog.designsystem.WaterWaveProgressBar
import com.wtiaw.looplog.workoutcore.body.BodyMetricCalculator
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope

private data class BoolFrequencyOption(
    val label: String,
    val freqNum: Int,
    val freqDen: Int,
)

private val BOOL_FREQUENCY_OPTIONS = listOf(
    BoolFrequencyOption(label = "每天", freqNum = 1, freqDen = 1),
    BoolFrequencyOption(label = "每周 3 次", freqNum = 3, freqDen = 7),
    BoolFrequencyOption(label = "每周 5 次", freqNum = 5, freqDen = 7),
    BoolFrequencyOption(label = "每隔 2 天", freqNum = 1, freqDen = 2),
)

private data class MedCourseOption(
    val label: String,
    val days: Int?,
)

private val MED_COURSE_OPTIONS = listOf(
    MedCourseOption(label = "长期每日", days = null),
    MedCourseOption(label = "7天疗程", days = 7),
    MedCourseOption(label = "14天疗程", days = 14),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateHabitTypeSheet(
    trainEnabled: Boolean,
    hasWaterWidget: Boolean,
    hasMedWidget: Boolean,
    hasWorkoutLink: Boolean,
    onSelectType: (CreateHabitType) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "新建习惯",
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

            SheetSectionHeader("基础习惯")
            HabitTypeOptionRow(
                title = "是非打卡",
                accentColor = colors.habit,
                softColor = colors.habitSoft,
                icon = { HabitCheckIcon(size = 18.dp, tint = colors.habit) },
                trailingBadgeText = null,
                onClick = { onSelectType(CreateHabitType.BOOL) },
            )
            HabitTypeOptionRow(
                title = "数值目标",
                accentColor = colors.med,
                softColor = colors.medSoft,
                icon = { BodyTrendIcon(size = 18.dp, tint = colors.med) },
                trailingBadgeText = null,
                onClick = { onSelectType(CreateHabitType.NUM) },
            )

            Spacer(modifier = Modifier.height(2.dp))
            SheetSectionHeader("专属组件")
            HabitTypeOptionRow(
                title = "每日喝水",
                accentColor = colors.water,
                softColor = colors.waterSoft,
                icon = { WaterDropIcon(size = 18.dp, tint = colors.water) },
                trailingBadgeText = if (hasWaterWidget) "已添加 · 编辑" else "添加",
                onClick = { onSelectType(CreateHabitType.WATER) },
            )
            HabitTypeOptionRow(
                title = "定时用药 / 补剂",
                accentColor = colors.med,
                softColor = colors.medSoft,
                icon = { PillCapsuleIcon(size = 18.dp, tint = colors.med) },
                trailingBadgeText = if (hasMedWidget) "已添加 · 加时段" else "添加",
                onClick = { onSelectType(CreateHabitType.MED) },
            )
            if (trainEnabled) {
                HabitTypeOptionRow(
                    title = "训记联动",
                    accentColor = colors.workout,
                    softColor = colors.workoutSoft,
                    icon = { DumbbellIcon(size = 18.dp, tint = colors.workout) },
                    trailingBadgeText = if (hasWorkoutLink) "已添加 · 编辑" else "添加",
                    onClick = { onSelectType(CreateHabitType.WORKOUT_LINK) },
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitEditorSheet(
    request: HabitEditorRequest,
    userWeightKg: Double?,
    onSave: (CreateHabitPayload) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val type = request.type

    val isEdit = when (request) {
        is HabitEditorRequest.Bool -> request.existing != null
        is HabitEditorRequest.Num -> request.existing != null
        is HabitEditorRequest.Water -> request.existing != null
        is HabitEditorRequest.MedSlot -> request.existingSlot != null
        is HabitEditorRequest.WorkoutLink -> request.existing != null
    }

    val recommendedWaterMl = remember(userWeightKg) {
        BodyMetricCalculator.recommendedDailyWaterMl(userWeightKg)
    }

    // Unified form state initialized from request (prefilled for edit, defaults for create)
    val existingBool = (request as? HabitEditorRequest.Bool)?.existing
    var boolName by remember(request) { mutableStateOf(existingBool?.name.orEmpty()) }
    var boolFreqIndex by remember(request) {
        val idx = if (existingBool != null) {
            BOOL_FREQUENCY_OPTIONS.indexOfFirst {
                it.freqNum == existingBool.freqNum && it.freqDen == existingBool.freqDen
            }
        } else {
            0
        }
        mutableIntStateOf(idx)
    }
    var boolReminderCopy by remember(request) { mutableStateOf(existingBool?.reminderCopy.orEmpty()) }

    val existingNum = (request as? HabitEditorRequest.Num)?.existing
    var numName by remember(request) { mutableStateOf(existingNum?.name.orEmpty()) }
    var numUnit by remember(request) { mutableStateOf(existingNum?.unit?.ifBlank { "次" } ?: "次") }
    var numDirection by remember(request) {
        mutableStateOf(existingNum?.targetDirection ?: HabitTargetDirection.AT_LEAST)
    }
    var numTargetText by remember(request) {
        mutableStateOf(existingNum?.let { formatHabitNumber(it.targetValue) } ?: "30")
    }
    var numStepText by remember(request) {
        mutableStateOf(existingNum?.let { formatHabitNumber(it.quickStep) } ?: "10")
    }
    var numPinHome by remember(request) { mutableStateOf(existingNum?.pinHomeCard ?: true) }

    val existingWater = (request as? HabitEditorRequest.Water)?.existing
    val initialWaterTarget = existingWater?.targetMl ?: recommendedWaterMl
    val initialSteps = existingWater?.steps?.takeIf { it.size >= 3 } ?: listOf(200, 300, 500)
    var waterTargetText by remember(request) { mutableStateOf(initialWaterTarget.toString()) }
    var waterStep0Text by remember(request) { mutableStateOf(initialSteps[0].toString()) }
    var waterStep1Text by remember(request) { mutableStateOf(initialSteps[1].toString()) }
    var waterStep2Text by remember(request) { mutableStateOf(initialSteps[2].toString()) }

    val medRequest = request as? HabitEditorRequest.MedSlot
    val existingSlot = medRequest?.existingSlot
    val existingCourseEndDateIso = medRequest?.existingCourseEndDateIso
    var medSceneTag by remember(request) { mutableStateOf(existingSlot?.sceneTag ?: MedSceneTag.AFTER_MEAL) }
    var medHourText by remember(request) {
        mutableStateOf(existingSlot?.hour?.toString()?.padStart(2, '0') ?: "21")
    }
    var medMinuteText by remember(request) {
        mutableStateOf(existingSlot?.minute?.toString()?.padStart(2, '0') ?: "30")
    }
    var medDraftItems by remember(request) {
        val initialItem = existingSlot?.items?.firstOrNull()
            ?: existingSlot?.itemsSummary?.takeIf { it.isNotBlank() }?.let { MedItemInput(it, "") }
            ?: MedItemInput()
        mutableStateOf(listOf(initialItem))
    }
    // null = 长期每日, >0 = N天疗程, -1 = 保持当前疗程截止日期
    var medCourseSelection by remember(request) {
        mutableStateOf<Int?>(if (existingCourseEndDateIso != null) -1 else null)
    }

    val existingWorkout = (request as? HabitEditorRequest.WorkoutLink)?.existing
    var workoutWeeklyTarget by remember(request) {
        mutableIntStateOf((existingWorkout?.workoutWeeklyTarget ?: 3).coerceIn(2, 5))
    }
    var workoutScope by remember(request) {
        mutableStateOf(existingWorkout?.workoutTriggerScope ?: WorkoutTriggerScope.ANY_WORKOUT)
    }
    var workoutRotate by remember(request) {
        mutableStateOf(existingWorkout?.workoutRotateTemplates ?: true)
    }

    var confirmDelete by remember(request) { mutableStateOf(false) }

    val parsedNumTarget = numTargetText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
    val parsedNumStep = numStepText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
    val parsedWaterTarget = waterTargetText.toIntOrNull()?.takeIf { it > 0 } ?: 0
    val parsedWaterSteps = listOf(
        waterStep0Text.toIntOrNull()?.takeIf { it > 0 } ?: 0,
        waterStep1Text.toIntOrNull()?.takeIf { it > 0 } ?: 0,
        waterStep2Text.toIntOrNull()?.takeIf { it > 0 } ?: 0,
    )
    val parsedMedHour = (medHourText.toIntOrNull() ?: (existingSlot?.hour ?: 21)).coerceIn(0, 23)
    val parsedMedMinute = (medMinuteText.toIntOrNull() ?: (existingSlot?.minute ?: 30)).coerceIn(0, 59)

    val singleMedItem = medDraftItems.firstOrNull()
        ?.takeIf { it.name.isNotBlank() }
        ?.let { MedItemInput(name = it.name.trim(), amount = it.amount.trim()) }
    val medPreviewSummary = singleMedItem?.let { item ->
        if (item.amount.isNotBlank()) "${item.name} × ${item.amount}" else item.name
    }.orEmpty()

    val canSave = when (type) {
        CreateHabitType.BOOL -> boolName.isNotBlank()
        CreateHabitType.NUM -> numName.isNotBlank() && numUnit.isNotBlank() && parsedNumTarget > 0.0 && parsedNumStep > 0.0
        CreateHabitType.WATER -> parsedWaterTarget > 0 && parsedWaterSteps.all { it > 0 }
        CreateHabitType.MED -> singleMedItem != null
        CreateHabitType.WORKOUT_LINK -> true
    }

    val title = when (type) {
        CreateHabitType.BOOL -> if (isEdit) "编辑是非打卡" else "新建是非打卡"
        CreateHabitType.NUM -> if (isEdit) "编辑数值目标" else "新建数值目标"
        CreateHabitType.WATER -> if (isEdit) "编辑每日喝水" else "配置每日喝水"
        CreateHabitType.MED -> if (isEdit) "编辑用药时段" else "添加用药时段"
        CreateHabitType.WORKOUT_LINK -> if (isEdit) "编辑训记联动" else "配置训记联动"
    }

    val deleteLabel = when (type) {
        CreateHabitType.BOOL, CreateHabitType.NUM -> "删除此习惯"
        CreateHabitType.WATER -> "移除每日喝水"
        CreateHabitType.MED -> "删除此时段"
        CreateHabitType.WORKOUT_LINK -> "移除训记联动"
    }

    val saveAccent = when (type) {
        CreateHabitType.WATER -> colors.water
        CreateHabitType.MED -> colors.med
        CreateHabitType.WORKOUT_LINK -> colors.workout
        else -> colors.habit
    }

    val boolPreviewFreqLabel = BOOL_FREQUENCY_OPTIONS.getOrNull(boolFreqIndex)?.label
        ?: existingBool?.meta?.ifBlank { "自定义频率" }
        ?: "每天"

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
                    text = title,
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

            // Live Mini-Card Preview Stage (shared by both Create & Edit)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.canvas)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
                    .padding(10.dp),
            ) {
                when (type) {
                    CreateHabitType.BOOL -> BoolPreviewCard(
                        name = boolName.ifBlank { "新习惯" },
                        freqLabel = boolPreviewFreqLabel,
                    )
                    CreateHabitType.NUM -> NumPreviewCard(
                        name = numName.ifBlank { "数值目标" },
                        unit = numUnit.ifBlank { "次" },
                        direction = numDirection,
                        target = if (parsedNumTarget > 0.0) parsedNumTarget else 30.0,
                        step = if (parsedNumStep > 0.0) parsedNumStep else 10.0,
                        pinHomeCard = numPinHome,
                    )
                    CreateHabitType.WATER -> WaterPreviewCard(
                        targetMl = if (parsedWaterTarget > 0) parsedWaterTarget else recommendedWaterMl,
                        steps = parsedWaterSteps.mapIndexed { i, v ->
                            if (v > 0) v else listOf(200, 300, 500)[i]
                        },
                    )
                    CreateHabitType.MED -> MedPreviewCard(
                        hour = parsedMedHour,
                        minute = parsedMedMinute,
                        sceneTag = medSceneTag,
                        itemsText = medPreviewSummary.ifBlank { "鱼油 × 2粒" },
                    )
                    CreateHabitType.WORKOUT_LINK -> WorkoutLinkPreviewCard(
                        weeklyTarget = workoutWeeklyTarget,
                        triggerScope = workoutScope,
                        rotateTemplates = workoutRotate,
                    )
                }
            }

            // Tailored Minimal Form
            when (type) {
                CreateHabitType.BOOL -> {
                    WarmTextField(
                        value = boolName,
                        onValueChange = { boolName = it },
                        label = "习惯名称",
                        placeholder = "例如：睡前阅读",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("打卡频率")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BOOL_FREQUENCY_OPTIONS.forEachIndexed { idx, opt ->
                                SelectableChip(
                                    text = opt.label,
                                    selected = boolFreqIndex == idx,
                                    activeColor = colors.habit,
                                    onClick = { boolFreqIndex = idx },
                                )
                            }
                        }
                    }
                    WarmTextField(
                        value = boolReminderCopy,
                        onValueChange = { boolReminderCopy = it },
                        label = "自定义提醒文案",
                        placeholder = "例如：深呼吸，放松 10 分钟",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                CreateHabitType.NUM -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WarmTextField(
                            value = numName,
                            onValueChange = { numName = it },
                            label = "习惯名称",
                            placeholder = "例如：背单词",
                            modifier = Modifier.weight(1.4f),
                        )
                        WarmTextField(
                            value = numUnit,
                            onValueChange = { numUnit = it },
                            label = "单位",
                            placeholder = "个",
                            modifier = Modifier.weight(0.6f),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("目标方向")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectableChip(
                                text = "至少达到",
                                selected = numDirection == HabitTargetDirection.AT_LEAST,
                                activeColor = colors.habit,
                                onClick = { numDirection = HabitTargetDirection.AT_LEAST },
                            )
                            SelectableChip(
                                text = "不超过",
                                selected = numDirection == HabitTargetDirection.AT_MOST,
                                activeColor = colors.workout,
                                onClick = { numDirection = HabitTargetDirection.AT_MOST },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WarmTextField(
                            value = numTargetText,
                            onValueChange = { numTargetText = it },
                            label = "目标值",
                            placeholder = "30",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                        WarmTextField(
                            value = numStepText,
                            onValueChange = { numStepText = it },
                            label = "快捷步进",
                            placeholder = "10",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    SwitchRow(
                        label = "在首页展开为快捷卡片",
                        checked = numPinHome,
                        onCheckedChange = { numPinHome = it },
                    )
                }

                CreateHabitType.WATER -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "每日目标 (ml)",
                                style = typography.label,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "体重参考 $recommendedWaterMl ml",
                                style = typography.caption,
                                color = colors.water,
                            )
                        }
                        WarmTextField(
                            value = waterTargetText,
                            onValueChange = { waterTargetText = it.filter(Char::isDigit) },
                            label = "目标 ml",
                            placeholder = recommendedWaterMl.toString(),
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.width(120.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WarmTextField(
                            value = waterStep0Text,
                            onValueChange = { waterStep0Text = it.filter(Char::isDigit) },
                            label = "杯量 1 (ml)",
                            placeholder = "200",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                        WarmTextField(
                            value = waterStep1Text,
                            onValueChange = { waterStep1Text = it.filter(Char::isDigit) },
                            label = "杯量 2 (ml)",
                            placeholder = "300",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                        WarmTextField(
                            value = waterStep2Text,
                            onValueChange = { waterStep2Text = it.filter(Char::isDigit) },
                            label = "杯量 3 (ml)",
                            placeholder = "500",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                CreateHabitType.MED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("服药场景")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MedSceneTag.entries.forEach { tag ->
                                SelectableChip(
                                    text = tag.toDisplayLabel(),
                                    selected = medSceneTag == tag,
                                    activeColor = colors.workout,
                                    onClick = { medSceneTag = tag },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("计划时间")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WarmTextField(
                                value = medHourText,
                                onValueChange = { input ->
                                    val digits = input.filter(Char::isDigit).take(2)
                                    val num = digits.toIntOrNull()
                                    medHourText = if (num != null && num > 23) "23" else digits
                                },
                                label = "小时 (0-23)",
                                placeholder = "21",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = ":",
                                style = typography.titleMd,
                                color = colors.textSecondary,
                            )
                            WarmTextField(
                                value = medMinuteText,
                                onValueChange = { input ->
                                    val digits = input.filter(Char::isDigit).take(2)
                                    val num = digits.toIntOrNull()
                                    medMinuteText = if (num != null && num > 59) "59" else digits
                                },
                                label = "分钟 (0-59)",
                                placeholder = "30",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetFieldLabel("药物与数量")
                        MedItemsTwoFieldEditor(
                            items = medDraftItems,
                            onItemsChange = { updated ->
                                medDraftItems = listOf(updated.firstOrNull() ?: MedItemInput())
                            },
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("服药周期")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (existingCourseEndDateIso != null) {
                                SelectableChip(
                                    text = "保持当前 (至 $existingCourseEndDateIso)",
                                    selected = medCourseSelection == -1,
                                    activeColor = colors.habit,
                                    onClick = { medCourseSelection = -1 },
                                )
                            }
                            MED_COURSE_OPTIONS.forEach { opt ->
                                SelectableChip(
                                    text = opt.label,
                                    selected = medCourseSelection == opt.days,
                                    activeColor = colors.habit,
                                    onClick = { medCourseSelection = opt.days },
                                )
                            }
                        }
                    }
                }

                CreateHabitType.WORKOUT_LINK -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("每周频次")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(2, 3, 4, 5).forEach { count ->
                                SelectableChip(
                                    text = "每周 $count 次",
                                    selected = workoutWeeklyTarget == count,
                                    activeColor = colors.workout,
                                    onClick = { workoutWeeklyTarget = count },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetFieldLabel("触发条件")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WorkoutTriggerScope.entries.forEach { scope ->
                                SelectableChip(
                                    text = scope.toDisplayLabel(),
                                    selected = workoutScope == scope,
                                    activeColor = colors.habit,
                                    onClick = { workoutScope = scope },
                                )
                            }
                        }
                    }

                    SwitchRow(
                        label = "轮换推荐模板",
                        checked = workoutRotate,
                        onCheckedChange = { workoutRotate = it },
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            LoopLogPillButton(
                text = if (isEdit) "保存修改" else "保存",
                enabled = canSave,
                onClick = {
                    val payload = when (type) {
                        CreateHabitType.BOOL -> {
                            val freq = BOOL_FREQUENCY_OPTIONS.getOrNull(boolFreqIndex)
                            val fNum = freq?.freqNum ?: (existingBool?.freqNum ?: 1)
                            val fDen = freq?.freqDen ?: (existingBool?.freqDen ?: 1)
                            CreateHabitPayload.CreateBoolHabit(
                                name = boolName.trim(),
                                freqNum = fNum,
                                freqDen = fDen,
                                reminderCopy = boolReminderCopy.trim(),
                                editingHabitId = existingBool?.habitId,
                            )
                        }
                        CreateHabitType.NUM -> CreateHabitPayload.CreateNumHabit(
                            name = numName.trim(),
                            unit = numUnit.trim(),
                            direction = numDirection,
                            target = parsedNumTarget,
                            quickStep = parsedNumStep,
                            pinHomeCard = numPinHome,
                            editingHabitId = existingNum?.habitId,
                        )
                        CreateHabitType.WATER -> CreateHabitPayload.SaveWaterWidget(
                            targetMl = parsedWaterTarget,
                            steps = parsedWaterSteps,
                        )
                        CreateHabitType.MED -> {
                            val item = requireNotNull(singleMedItem)
                            CreateHabitPayload.AddMedSlot(
                                hour = parsedMedHour,
                                minute = parsedMedMinute,
                                sceneTag = medSceneTag,
                                items = listOf(item),
                                courseDays = if (medCourseSelection == -1) null else medCourseSelection,
                                editingSlotId = existingSlot?.id,
                                preserveCourseEndDateIso = if (medCourseSelection == -1) existingCourseEndDateIso else null,
                            )
                        }
                        CreateHabitType.WORKOUT_LINK -> CreateHabitPayload.SaveWorkoutLink(
                            weeklyTarget = workoutWeeklyTarget,
                            triggerScope = workoutScope,
                            rotateTemplates = workoutRotate,
                        )
                    }
                    onSave(payload)
                },
                modifier = Modifier.fillMaxWidth(),
                accentColor = saveAccent,
                contentPadding = PaddingValues(vertical = 11.dp),
            )
            if (isEdit && onDelete != null) {
                HorizontalDivider(color = colors.borderSubtle)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(if (confirmDelete) colors.danger.copy(alpha = 0.12f) else colors.surface)
                        .clickable(role = Role.Button) {
                            if (confirmDelete) onDelete() else confirmDelete = true
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (confirmDelete) "再次点击确认$deleteLabel" else deleteLabel,
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.danger,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SheetSectionHeader(text: String) {
    Text(
        text = text,
        style = LoopLogTheme.typography.caption.copy(fontWeight = FontWeight.ExtraBold),
        color = LoopLogTheme.colors.textMuted,
    )
}

@Composable
private fun SheetFieldLabel(text: String) {
    Text(
        text = text,
        style = LoopLogTheme.typography.caption,
        color = LoopLogTheme.colors.textSecondary,
    )
}

@Composable
private fun HabitTypeOptionRow(
    title: String,
    accentColor: Color,
    softColor: Color,
    icon: @Composable () -> Unit,
    trailingBadgeText: String?,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.canvas)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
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
                    .background(softColor),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Text(
                text = title,
                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textPrimary,
            )
        }

        if (trailingBadgeText != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceMuted)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = trailingBadgeText,
                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                    color = accentColor,
                )
            }
        } else {
            Text(
                text = "›",
                style = typography.titleSm,
                color = accentColor,
            )
        }
    }
}

@Composable
private fun SelectableChip(
    text: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) activeColor else colors.surfaceMuted)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
            color = if (selected) colors.onAccent else colors.textPrimary,
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.canvas)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.textPrimary,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.habit,
            ),
        )
    }
}

@Composable
private fun WarmTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = typography.caption) },
        placeholder = { Text(placeholder, style = typography.body, color = colors.textMuted) },
        singleLine = true,
        shape = LoopLogTheme.shapes.input,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.habit,
            unfocusedBorderColor = colors.borderSubtle,
            focusedContainerColor = colors.canvas,
            unfocusedContainerColor = colors.canvas,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedLabelColor = colors.habit,
            unfocusedLabelColor = colors.textSecondary,
        ),
        modifier = modifier,
    )
}

// ==================== Live Mini-Card Previews ====================

@Composable
private fun BoolPreviewCard(
    name: String,
    freqLabel: String,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        elevation = 2.dp,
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
                        .background(colors.habitSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    HabitCheckIcon(size = 15.dp, tint = colors.habit)
                }
                Column {
                    Text(
                        text = name,
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = freqLabel,
                        style = typography.caption,
                        color = colors.textSecondary,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LoopCheckCell(state = LoopCheckState.DONE, accentColor = colors.habit, size = 24.dp)
                LoopCheckCell(state = LoopCheckState.TODAY_TODO, accentColor = colors.habit, size = 24.dp)
            }
        }
    }
}

@Composable
private fun NumPreviewCard(
    name: String,
    unit: String,
    direction: HabitTargetDirection,
    target: Double,
    step: Double,
    pinHomeCard: Boolean,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val targetStr = formatHabitNumber(target)
    val stepStr = formatHabitNumber(step)
    val dirShort = if (direction == HabitTargetDirection.AT_MOST) "不超过" else "至少"

    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        elevation = 2.dp,
    ) {
        if (pinHomeCard) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = name,
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "0 / $targetStr $unit ($dirShort)",
                        style = typography.numericBody,
                        color = colors.habit,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WaterWaveProgressBar(
                        progress = 0.25f,
                        modifier = Modifier.weight(1f),
                        height = 8.dp,
                        fillColor = colors.habit,
                        trackColor = colors.habitSoft,
                        animateWave = false,
                    )
                    LoopLogPillButton(
                        text = "+$stepStr $unit",
                        onClick = {},
                        accentColor = colors.habit,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$dirShort $targetStr $unit",
                        style = typography.caption,
                        color = colors.textSecondary,
                    )
                }
                LoopCheckCell(
                    state = LoopCheckState.TODAY_TODO,
                    accentColor = colors.med,
                    size = 26.dp,
                )
            }
        }
    }
}

@Composable
private fun WaterPreviewCard(
    targetMl: Int,
    steps: List<Int>,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        elevation = 2.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.waterSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    WaterDropIcon(size = 15.dp, tint = colors.water)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "每日喝水",
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "0 / $targetMl ml",
                            style = typography.numericBody,
                            color = colors.water,
                        )
                    }
                    WaterWaveProgressBar(
                        progress = 0.32f,
                        height = 8.dp,
                        animateWave = false,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PreviewWaterChip(
                    text = "+${steps[0]}",
                    bg = colors.waterSoft,
                    fg = colors.water,
                    modifier = Modifier.weight(1f),
                )
                PreviewWaterChip(
                    text = "+${steps[1]} ml",
                    bg = colors.water,
                    fg = colors.onAccent,
                    modifier = Modifier.weight(1f),
                )
                PreviewWaterChip(
                    text = "+${steps[2]}",
                    bg = colors.surfaceMuted,
                    fg = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PreviewWaterChip(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = LoopLogTheme.typography.caption.copy(fontWeight = FontWeight.ExtraBold),
            color = fg,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MedPreviewCard(
    hour: Int,
    minute: Int,
    sceneTag: MedSceneTag,
    itemsText: String,
) {
    val planTime = "%02d:%02d".format(hour, minute)
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        elevation = 2.dp,
    ) {
        MedSlotRow(
            planTime = planTime,
            sceneLabel = sceneTag.toDisplayLabel(),
            itemsSummary = itemsText,
            done = false,
            actualTime = null,
            isDue = true,
            onToggle = {},
        )
    }
}

@Composable
private fun WorkoutLinkPreviewCard(
    weeklyTarget: Int,
    triggerScope: WorkoutTriggerScope,
    rotateTemplates: Boolean,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    LoopLogCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        elevation = 2.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.workoutSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        DumbbellIcon(size = 15.dp, tint = colors.workout)
                    }
                    Column {
                        Text(
                            text = "力量训练",
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "每周 $weeklyTarget 次 · ${triggerScope.toDisplayLabel()}",
                            style = typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
                LoopCheckCell(
                    state = LoopCheckState.TODAY_TODO,
                    accentColor = colors.workout,
                    size = 26.dp,
                )
            }
            if (rotateTemplates) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.workoutSoft)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "推荐 · 推日 · 胸 / 肩 / 三头",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.workout,
                    )
                    Text(
                        text = "▶ 去开练",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.workout,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateHabitFlowPreview() {
    LoopLogTheme {
        Column(
            modifier = Modifier
                .background(LoopLogTheme.colors.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BoolPreviewCard(name = "睡前阅读", freqLabel = "每天")
            WaterPreviewCard(targetMl = 2350, steps = listOf(200, 300, 500))
            MedPreviewCard(hour = 21, minute = 30, sceneTag = MedSceneTag.BEDTIME, itemsText = "镁 1片")
            WorkoutLinkPreviewCard(
                weeklyTarget = 3,
                triggerScope = WorkoutTriggerScope.ANY_WORKOUT,
                rotateTemplates = true,
            )
        }
    }
}
