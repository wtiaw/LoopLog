package com.wtiaw.looplog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.ThemeMode
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.platform.DeviceOsFamily
import com.wtiaw.looplog.platform.DevicePlatform
import com.wtiaw.looplog.widget.LoopLogWidgetKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingModuleSheet(
    initialTrainEnabled: Boolean,
    initialBodyEnabled: Boolean,
    onConfirm: (trainEnabled: Boolean, bodyEnabled: Boolean) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var trainEnabled by remember { mutableStateOf(initialTrainEnabled) }
    var bodyEnabled by remember { mutableStateOf(initialBodyEnabled) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { onConfirm(trainEnabled, bodyEnabled) },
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
            Text(
                text = "选择需要记录的模块",
                style = typography.titleMd,
                color = colors.textPrimary,
            )

            ModuleToggleRow(
                title = "日常习惯",
                subtitle = "核心必选",
                checked = true,
                enabled = false,
                onCheckedChange = {},
            )
            ModuleToggleRow(
                title = "力量训练（训记）",
                subtitle = "分化模板、动作库与组间计时",
                checked = trainEnabled,
                enabled = true,
                onCheckedChange = { trainEnabled = it },
            )
            ModuleToggleRow(
                title = "身体数据",
                subtitle = "体重、体脂趋势与身体围度",
                checked = bodyEnabled,
                enabled = true,
                onCheckedChange = { bodyEnabled = it },
            )

            Spacer(modifier = Modifier.height(4.dp))
            LoopLogPillButton(
                text = "进入 LoopLog",
                onClick = { onConfirm(trainEnabled, bodyEnabled) },
                modifier = Modifier.fillMaxWidth(),
                accentColor = colors.habit,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    settings: AppUserSettings,
    deviceOsFamily: DeviceOsFamily,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onTrainToggle: (Boolean) -> Unit,
    onBodyToggle: (Boolean) -> Unit,
    onProfileSave: (heightCm: Float, targetWeightKg: Float) -> Unit,
    onImportLoopDb: () -> Unit,
    onExportLoopDb: () -> Unit,
    onOpenBackgroundKeepAliveSettings: () -> Unit,
    onPinWidget: (LoopLogWidgetKind) -> Unit = {},
    onOpenGuide: () -> Unit = {},
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var heightInput by remember(settings.profileHeightCm) {
        mutableStateOf(settings.profileHeightCm.toInt().toString())
    }
    var targetWeightInput by remember(settings.profileTargetWeightKg) {
        mutableStateOf(settings.profileTargetWeightKg.toString())
    }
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
                    text = "设置",
                    style = typography.titleMd,
                    color = colors.textPrimary,
                )
                LoopLogPillButton(
                    text = "完成",
                    onClick = {
                        val h = heightInput.toFloatOrNull() ?: settings.profileHeightCm
                        val w = targetWeightInput.toFloatOrNull() ?: settings.profileTargetWeightKg
                        onProfileSave(h, w)
                        onDismiss()
                    },
                    style = LoopLogButtonStyle.MUTED,
                )
            }

            SectionLabel("外观")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val options = listOf(
                    ThemeMode.LIGHT to "暖浅色",
                    ThemeMode.DARK to "暖深色",
                    ThemeMode.SYSTEM to "跟随系统",
                )
                options.forEach { (mode, label) ->
                    val selected = settings.themeMode == mode
                    LoopLogPillButton(
                        text = label,
                        onClick = { onThemeModeChange(mode) },
                        modifier = Modifier.weight(1f),
                        style = if (selected) LoopLogButtonStyle.PRIMARY else LoopLogButtonStyle.MUTED,
                        accentColor = colors.habit,
                    )
                }
            }

            SectionLabel("模块按需开关")
            ModuleToggleRow(
                title = "日常习惯",
                subtitle = "核心必选",
                checked = true,
                enabled = false,
                onCheckedChange = {},
            )
            ModuleToggleRow(
                title = "力量训练（训记）",
                subtitle = "关闭仅隐藏，本地记录保留",
                checked = settings.modules.trainEnabled,
                enabled = true,
                onCheckedChange = onTrainToggle,
            )
            ModuleToggleRow(
                title = "身体数据",
                subtitle = "关闭仅隐藏，本地记录保留",
                checked = settings.modules.bodyEnabled,
                enabled = true,
                onCheckedChange = onBodyToggle,
            )

            SectionLabel("个人档案")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = heightInput,
                    onValueChange = { heightInput = it },
                    label = { Text("身高 (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = targetWeightInput,
                    onValueChange = { targetWeightInput = it },
                    label = { Text("目标体重 (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }

            SectionLabel(DevicePlatform.widgetSectionTitle(deviceOsFamily))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LoopLogWidgetKind.entries.forEach { kind ->
                    val accent = when (kind) {
                        LoopLogWidgetKind.TODAY -> colors.habit
                        LoopLogWidgetKind.WATER -> colors.water
                        LoopLogWidgetKind.MED -> colors.med
                    }
                    val soft = when (kind) {
                        LoopLogWidgetKind.TODAY -> colors.habitSoft
                        LoopLogWidgetKind.WATER -> colors.waterSoft
                        LoopLogWidgetKind.MED -> colors.medSoft
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(soft)
                            .border(BorderStroke(1.dp, accent.copy(alpha = 0.28f)), RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { onPinWidget(kind) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = kind.title,
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = accent,
                            maxLines = 1,
                        )
                        Text(
                            text = "${kind.sizeBadge} · 添加",
                            style = typography.caption,
                            color = colors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
            LoopLogPillButton(
                text = DevicePlatform.keepAliveButtonLabel(deviceOsFamily),
                onClick = onOpenBackgroundKeepAliveSettings,
                style = LoopLogButtonStyle.MUTED,
            )

            SectionLabel("数据与备份")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LoopLogPillButton(
                    text = "导入 Loop (.db)",
                    onClick = onImportLoopDb,
                    modifier = Modifier.weight(1f),
                    style = LoopLogButtonStyle.SOFT_OUTLINED,
                    accentColor = colors.habit,
                    softAccentColor = colors.habitSoft,
                )
                LoopLogPillButton(
                    text = "导出备份 (.db)",
                    onClick = onExportLoopDb,
                    modifier = Modifier.weight(1f),
                    style = LoopLogButtonStyle.MUTED,
                )
            }

            SectionLabel("使用帮助")
            LoopLogPillButton(
                text = "查看功能与操作指引",
                onClick = onOpenGuide,
                modifier = Modifier.fillMaxWidth(),
                style = LoopLogButtonStyle.MUTED,
                contentPadding = PaddingValues(vertical = 10.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = LoopLogTheme.typography.caption.copy(fontWeight = FontWeight.ExtraBold),
        color = LoopLogTheme.colors.textMuted,
    )
}

@Composable
private fun ModuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.canvas)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = typography.caption,
                color = colors.textSecondary,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.habit,
                disabledCheckedThumbColor = colors.onAccent.copy(alpha = 0.92f),
                disabledCheckedTrackColor = colors.habit.copy(alpha = 0.45f),
                disabledCheckedBorderColor = colors.habit.copy(alpha = 0.25f),
            ),
        )
    }
}
