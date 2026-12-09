package com.wtiaw.looplog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wtiaw.looplog.designsystem.LoopLogTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoopLogSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography

    val haloScale = remember { Animatable(0.72f) }
    val ringSweep = remember { Animatable(0f) }
    val checkProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }

    LaunchedEffect(Unit) {
        launch {
            haloScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch {
            ringSweep.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        }
        delay(220L)
        launch {
            checkProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        }
        launch {
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            )
        }
        launch {
            textOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        delay(820L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(bottom = 32.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        scaleX = haloScale.value
                        scaleY = haloScale.value
                    }
                    .clip(CircleShape)
                    .background(colors.habitSoft),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(72.dp)) {
                    val strokePx = 6.5.dp.toPx()
                    val inset = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    // Sage habit ring
                    drawArc(
                        color = colors.habit,
                        startAngle = -20f,
                        sweepAngle = 290f * ringSweep.value,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    // Coral train accent arc
                    drawArc(
                        color = colors.workout,
                        startAngle = -90f,
                        sweepAngle = 70f * ringSweep.value,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    // Animated checkmark path draw-in
                    if (checkProgress.value > 0.01f) {
                        val fullPath = Path().apply {
                            moveTo(size.width * 0.30f, size.height * 0.52f)
                            lineTo(size.width * 0.45f, size.height * 0.66f)
                            lineTo(size.width * 0.71f, size.height * 0.37f)
                        }
                        val trimmed = Path()
                        val measure = PathMeasure()
                        measure.setPath(fullPath, false)
                        measure.getSegment(0f, measure.length * checkProgress.value, trimmed, true)
                        drawPath(
                            path = trimmed,
                            color = colors.habit,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "LoopLog",
                style = typography.display.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                ),
                color = colors.textPrimary,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value
                },
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "习惯 · 训记 · 身体 · 轨迹",
                style = typography.label.copy(
                    letterSpacing = 1.5.sp,
                ),
                color = colors.textSecondary,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value
                },
            )
        }
    }
}
