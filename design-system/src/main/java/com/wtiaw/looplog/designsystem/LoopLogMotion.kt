package com.wtiaw.looplog.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Motion choreography constants and seamless closed-loop helpers for LoopLog.
 */
object LoopLogMotion {
    const val BOTTOM_NAV_DAMPING = 0.72f
    const val BOTTOM_NAV_STIFFNESS = 460f

    const val JELLY_CHECK_DAMPING = 0.56f
    const val JELLY_CHECK_STIFFNESS = 520f

    const val WATER_FILL_DAMPING = 0.78f
    const val WATER_FILL_STIFFNESS = 260f

    const val REST_BAR_DAMPING = 0.74f
    const val REST_BAR_STIFFNESS = 380f

    fun <T> bottomNavSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = BOTTOM_NAV_DAMPING,
        stiffness = BOTTOM_NAV_STIFFNESS,
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> jellyCheckSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = JELLY_CHECK_DAMPING,
        stiffness = JELLY_CHECK_STIFFNESS,
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> waterFillSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = WATER_FILL_DAMPING,
        stiffness = WATER_FILL_STIFFNESS,
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> restBarSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = REST_BAR_DAMPING,
        stiffness = REST_BAR_STIFFNESS,
        visibilityThreshold = visibilityThreshold,
    )

    fun restBarOffsetSpring(): SpringSpec<IntOffset> = spring(
        dampingRatio = REST_BAR_DAMPING,
        stiffness = REST_BAR_STIFFNESS,
    )

    /**
     * Converts a normalized linear phase `[0f, 1f]` into a seamless sinusoidal `0 -> 1 -> 0` cycle.
     * Both value and slope match at `0f` and `1f`, avoiding any discontinuity on loop restart.
     */
    fun seamlessPulseValue(normalizedPhase: Float): Float {
        val wrapped = ((normalizedPhase % 1f) + 1f) % 1f
        return ((1f - cos(2f * PI.toFloat() * wrapped)) * 0.5f).coerceIn(0f, 1f)
    }
}

/**
 * Returns a seamless closed-loop `0f -> 1f -> 0f` sinusoidal pulse state with zero seam jump.
 */
@Composable
fun rememberSeamlessPulse(
    durationMillis: Int = 2200,
    label: String = "LoopLogSeamlessPulse",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    val linearPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "${label}_phase",
    )
    return remember {
        derivedStateOf { LoopLogMotion.seamlessPulseValue(linearPhase) }
    }
}

/**
 * Returns a seamless linear `[0f, 1f)` phase suitable for periodic `2π` wave shifts.
 */
@Composable
fun rememberSeamlessWavePhase(
    durationMillis: Int = 3000,
    label: String = "LoopLogWavePhase",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "${label}_phase",
    )
}

/**
 * Hydration/goal progress bar with spring-animated fill and a seamless repeating wave phase.
 */
@Composable
fun WaterWaveProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 11.dp,
    cornerRadius: Dp = 6.dp,
    fillColor: Color = LoopLogTheme.colors.water,
    trackColor: Color = LoopLogTheme.colors.waterSoft,
    waveColor: Color = Color.White.copy(alpha = 0.34f),
    animateWave: Boolean = true,
) {
    val clampedTarget = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = LoopLogMotion.waterFillSpring(),
        label = "WaterFillProgress",
    )
    val wavePhase by if (animateWave) {
        rememberSeamlessWavePhase(durationMillis = 3000, label = "WaterWave")
    } else {
        remember { derivedStateOf { 0f } }
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            val fillWidth = size.width * animatedProgress
            if (fillWidth <= 0.5f) return@Canvas

            val radiusPx = cornerRadius.toPx().coerceAtMost(size.height / 2f)
            val fillPath = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = 0f,
                        top = 0f,
                        right = fillWidth,
                        bottom = size.height,
                        radiusX = radiusPx,
                        radiusY = radiusPx,
                    ),
                )
            }

            drawPath(path = fillPath, color = fillColor)

            if (animateWave && fillWidth > 4f) {
                val wavePath = Path()
                val wavelength = (size.width / 3f).coerceAtLeast(36f)
                val amplitude = size.height * 0.16f
                val baseline = size.height * 0.48f
                val stepPx = 4f

                wavePath.moveTo(0f, size.height)
                var x = 0f
                while (x <= fillWidth) {
                    val angle = 2f * PI.toFloat() * ((x / wavelength) - wavePhase)
                    val y = baseline + sin(angle) * amplitude
                    wavePath.lineTo(x, y)
                    x += stepPx
                }
                val endAngle = 2f * PI.toFloat() * ((fillWidth / wavelength) - wavePhase)
                wavePath.lineTo(fillWidth, baseline + sin(endAngle) * amplitude)
                wavePath.lineTo(fillWidth, size.height)
                wavePath.close()

                drawContext.canvas.save()
                drawContext.canvas.clipPath(fillPath)
                drawPath(path = wavePath, color = waveColor)
                drawContext.canvas.restore()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WaterWaveProgressBarPreview() {
    LoopLogTheme {
        WaterWaveProgressBar(
            progress = 0.72f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
