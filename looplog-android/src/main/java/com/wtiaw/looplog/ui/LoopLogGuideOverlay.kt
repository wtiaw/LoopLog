package com.wtiaw.looplog.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopCheckCell
import com.wtiaw.looplog.designsystem.LoopCheckState
import com.wtiaw.looplog.designsystem.LoopLogButtonStyle
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogMoreEditButton
import com.wtiaw.looplog.designsystem.LoopLogMotion
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.PillCapsuleIcon
import com.wtiaw.looplog.designsystem.WaterDropIcon
import com.wtiaw.looplog.designsystem.WaterWaveProgressBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class GuideSlideSpec(
    val tag: String,
    val title: String,
    val description: String,
    val tip: String,
)

private val GUIDE_SLIDES = listOf(
    GuideSlideSpec(
        tag = "习惯打卡与左滑编辑",
        title = "单击今日打卡 · 左滑编辑与删除",
        description = "5 日矩阵一目了然：单击最右侧「今」立刻打勾，长按过去日期补卡；在任意卡片或条目上向左滑动，立刻露出「编辑 / 删除」操作按钮。",
        tip = "提示：卡片右上角 ··· 同样可直达编辑；滑动日期标尺回看历史",
    ),
    GuideSlideSpec(
        tag = "日常组件",
        title = "喝水波浪累加 · 用药分时段打卡",
        description = "点右上角「+ 新建」即可按需添加每日喝水与定时用药组件，一键累加杯量、按饭前/饭后精准记下实际服药时间。",
        tip = "提示：点喝水进度可查今日明细，点 ··· 改目标与时段",
    ),
    GuideSlideSpec(
        tag = "训记联动",
        title = "打勾自动倒计时 · 练完同步习惯",
        description = "内置 45 个常见部位动作库与模板；每做完一组勾一下，组间休息悬浮条自动开始倒计时，结束训练自动完成「力量训练」打卡。",
        tip = "提示：支持在空模板页一键导入推 / 拉 / 腿分化模板",
    ),
    GuideSlideSpec(
        tag = "身体与轨迹",
        title = "多源体测曲线 · 纯只读全景日历",
        description = "支持蓝牙体脂秤直连、Health Connect 与华为/小米/OPPO 导出包去重导入；「轨迹」页只读汇总每日习惯、训记与体测足迹。",
        tip = "提示：可在「轨迹 → 设置」中按需开启或隐藏训记/身体模块",
    ),
)

@Composable
fun LoopLogGuideOverlay(
    isFirstLaunch: Boolean,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val pagerState = rememberPagerState(pageCount = { GUIDE_SLIDES.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == GUIDE_SLIDES.lastIndex

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        // Top bar: brand tag + Skip / Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "LoopLog 使用指引",
                style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textSecondary,
            )
            LoopLogPillButton(
                text = if (isFirstLaunch) "跳过" else "关闭",
                onClick = onFinish,
                style = LoopLogButtonStyle.MUTED,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 6.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Swipeable animated slides
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            val spec = GUIDE_SLIDES[page]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Animated visual demo stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(268.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(colors.surfaceMuted)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(26.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (page) {
                        0 -> GuideHabitDemoAnimation()
                        1 -> GuideWaterMedDemoAnimation()
                        2 -> GuideTrainRestDemoAnimation()
                        else -> GuideBodyTrackDemoAnimation()
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (page == 2) colors.workoutSoft else colors.habitSoft)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = spec.tag,
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (page == 2) colors.workout else colors.habit,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = spec.title,
                    style = typography.titleMd.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = spec.description,
                    style = typography.body,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = spec.tip,
                    style = typography.caption.copy(fontWeight = FontWeight.Bold),
                    color = colors.habit,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Bottom indicator dots + Next / Start button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(GUIDE_SLIDES.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 24.dp else 8.dp,
                        animationSpec = LoopLogMotion.bottomNavSpring(),
                        label = "GuideDotWidth",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) colors.habit else colors.borderStrong,
                        label = "GuideDotColor",
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }

            LoopLogPillButton(
                text = when {
                    isLastPage && isFirstLaunch -> "开始配置"
                    isLastPage -> "我知道了"
                    else -> "下一步"
                },
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                accentColor = colors.habit,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun GuideHabitDemoAnimation() {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var todayDone by remember { mutableStateOf(false) }
    var swipedOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            todayDone = false
            swipedOpen = false
            delay(850L)
            todayDone = true
            delay(1000L)
            swipedOpen = true
            delay(1500L)
        }
    }

    val slideOffsetDp by animateDpAsState(
        targetValue = if (swipedOpen) (-124).dp else 0.dp,
        animationSpec = LoopLogMotion.bottomNavSpring(),
        label = "GuideSwipeDemoOffset",
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        LoopLogCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "‹  ›",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("12/5", "12/6", "12/7", "12/8", "今").forEachIndexed { idx, label ->
                            Text(
                                text = label,
                                modifier = Modifier.width(26.dp),
                                textAlign = TextAlign.Center,
                                style = typography.caption.copy(fontWeight = if (idx == 4) FontWeight.ExtraBold else FontWeight.Bold),
                                color = if (idx == 4) colors.habit else colors.textMuted,
                            )
                        }
                    }
                }

                // Animated left-swipe reveal demo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    // Action buttons revealed on right
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.habit)
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "编辑",
                                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.onAccent,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.danger)
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "删除",
                                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = slideOffsetDp.toPx() }
                            .background(colors.surface)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.habitSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            HabitCheckIcon(size = 15.dp, tint = colors.habit)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "睡前阅读",
                                style = typography.body.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = if (todayDone) "连续 5 天" else "每天",
                                style = typography.caption,
                                color = colors.textSecondary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(4) {
                                LoopCheckCell(
                                    state = LoopCheckState.DONE,
                                    accentColor = colors.habit,
                                    size = 26.dp,
                                    onClick = {},
                                )
                            }
                            LoopCheckCell(
                                state = if (todayDone) LoopCheckState.DONE else LoopCheckState.TODAY_TODO,
                                accentColor = colors.habit,
                                size = 26.dp,
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = when {
                swipedOpen -> "← 左滑立刻露出「编辑 / 删除」"
                todayDone -> "✓ 单击今日格立刻打卡"
                else -> "准备打卡..."
            },
            label = "HabitDemoCaption",
        ) { caption ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = caption,
                    style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.habit,
                )
            }
        }
    }
}

@Composable
private fun GuideWaterMedDemoAnimation() {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            step = 0
            delay(900L)
            step = 1
            delay(1000L)
            step = 2
            delay(1300L)
        }
    }

    val ml = when (step) {
        0 -> 600
        1 -> 1200
        else -> 1500
    }
    val medDone = step >= 2

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LoopLogCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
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
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.waterSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            WaterDropIcon(size = 14.dp, tint = colors.water)
                        }
                        Text(
                            text = "每日喝水",
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = "$ml / 2000 ml",
                        style = typography.numericBody,
                        color = colors.water,
                    )
                }
                WaterWaveProgressBar(progress = ml / 2000f, height = 9.dp)
            }
        }

        LoopLogCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
        ) {
            val rowBg by animateColorAsState(
                targetValue = if (medDone) colors.habitSoft else colors.workoutSoft,
                label = "GuideMedBg",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(rowBg)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PillCapsuleIcon(size = 15.dp, tint = colors.med)
                    Text(
                        text = "07:30 饭前 · 护胃药 2粒",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary,
                    )
                }
                AnimatedContent(
                    targetState = medDone,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.75f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.85f) + fadeOut())
                    },
                    label = "GuideMedAction",
                ) { done ->
                    if (done) {
                        Text(
                            text = "✓ 07:34",
                            style = typography.numericBody,
                            color = colors.habit,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.workout)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "服药",
                                style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.onAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideTrainRestDemoAnimation() {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    var phase by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            phase = 0
            delay(850L)
            phase = 1
            delay(950L)
            phase = 2
            delay(1300L)
        }
    }

    val setChecked = phase >= 1
    val restSec = if (phase == 1) 90 else 88

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LoopLogCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. 杠铃卧推",
                    style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.textPrimary,
                )
                val rowBg by animateColorAsState(
                    targetValue = if (setChecked) colors.habitSoft else colors.surfaceMuted,
                    label = "GuideSetBg",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(rowBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "第 1 组 · 60 kg × 8 次",
                        style = typography.numericBody,
                        color = colors.textPrimary,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (setChecked) colors.habit else colors.surface)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "✓",
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (setChecked) colors.onAccent else colors.textMuted,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = setChecked,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF2B241F))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "⏱ 组间休息 · 杠铃卧推",
                        style = typography.caption,
                        color = Color(0xFFD6CBC1),
                    )
                    Text(
                        text = "01:${(restSec % 60).toString().padStart(2, '0')}",
                        style = typography.numericBody.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.workout)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (phase >= 2) "✓ 联动打卡" else "跳过",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideBodyTrackDemoAnimation() {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val drawProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            drawProgress.snapTo(0f)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = LinearEasing),
            )
            delay(1300L)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LoopLogCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "体重趋势",
                        style = typography.caption.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textSecondary,
                    )
                    Text(
                        text = "71.2 kg ↓0.8",
                        style = typography.numericBody,
                        color = colors.habit,
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                ) {
                    val pts = listOf(
                        Offset(size.width * 0.04f, size.height * 0.25f),
                        Offset(size.width * 0.28f, size.height * 0.42f),
                        Offset(size.width * 0.52f, size.height * 0.34f),
                        Offset(size.width * 0.76f, size.height * 0.62f),
                        Offset(size.width * 0.96f, size.height * 0.74f),
                    )
                    val full = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }
                    val trimmed = Path()
                    val measure = PathMeasure()
                    measure.setPath(full, false)
                    measure.getSegment(0f, measure.length * drawProgress.value, trimmed, true)

                    val fillPath = Path().apply {
                        addPath(trimmed)
                        val endPos = measure.getPosition(measure.length * drawProgress.value)
                        lineTo(endPos.x, size.height)
                        lineTo(pts.first().x, size.height)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(colors.habit.copy(alpha = 0.24f), Color.Transparent),
                        ),
                    )
                    drawPath(
                        path = trimmed,
                        color = colors.habit,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val tip = measure.getPosition(measure.length * drawProgress.value)
                    if (drawProgress.value > 0.05f) {
                        drawCircle(color = colors.surface, radius = 5.5.dp.toPx(), center = tip)
                        drawCircle(color = colors.habit, radius = 3.5.dp.toPx(), center = tip)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "轨迹日历聚合",
                style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GuideLegendDot("习惯", colors.habit)
                GuideLegendDot("训记", colors.workout)
                GuideLegendDot("体测", colors.med)
            }
        }
    }
}

@Composable
private fun GuideLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = LoopLogTheme.typography.caption,
            color = LoopLogTheme.colors.textSecondary,
        )
    }
}
