package com.wtiaw.looplog.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val VIEWBOX_SIZE = 24f
private const val DEFAULT_STROKE = 2.2f

internal data class TrackCalendarDot(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorRole: TrackDotRole,
)

internal enum class TrackDotRole {
    HABIT,
    TRAIN,
    BODY,
}

internal fun computeTrackCalendarDots(
    showTrainDot: Boolean,
    showBodyDot: Boolean,
): List<TrackCalendarDot> {
    val roles = buildList {
        add(TrackDotRole.HABIT)
        if (showTrainDot) add(TrackDotRole.TRAIN)
        if (showBodyDot) add(TrackDotRole.BODY)
    }
    val xs = when (roles.size) {
        1 -> listOf(12.0f)
        2 -> listOf(10.0f, 14.0f)
        else -> listOf(8.5f, 12.0f, 15.5f)
    }
    return roles.mapIndexed { index, role ->
        TrackCalendarDot(
            x = xs[index],
            y = 14.9f,
            radius = 1.65f,
            colorRole = role,
        )
    }
}

/**
 * Rounded-duotone circle check icon for the Habits tab.
 */
@Composable
fun HabitCheckIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.16f,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val center = Offset(12f * s, 12f * s)
        val radius = 9f * s

        drawCircle(color = tint.copy(alpha = duotoneAlpha), radius = radius, center = center)
        drawCircle(color = tint, radius = radius, center = center, style = stroke)

        val checkPath = Path().apply {
            moveTo(8.5f * s, 12.2f * s)
            lineTo(11.0f * s, 14.7f * s)
            lineTo(15.8f * s, 9.8f * s)
        }
        drawPath(path = checkPath, color = tint, style = stroke)
    }
}

/**
 * Rounded-duotone dumbbell icon for the Train (训记) tab and workout cards.
 */
@Composable
fun DumbbellIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.20f,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val plateRadius = CornerRadius(2f * s, 2f * s)
        val leftTopLeft = Offset(3f * s, 7f * s)
        val rightTopLeft = Offset(17f * s, 7f * s)
        val plateSize = Size(4f * s, 10f * s)

        drawRoundRect(
            color = tint.copy(alpha = duotoneAlpha),
            topLeft = leftTopLeft,
            size = plateSize,
            cornerRadius = plateRadius,
        )
        drawRoundRect(
            color = tint,
            topLeft = leftTopLeft,
            size = plateSize,
            cornerRadius = plateRadius,
            style = stroke,
        )

        drawRoundRect(
            color = tint.copy(alpha = duotoneAlpha),
            topLeft = rightTopLeft,
            size = plateSize,
            cornerRadius = plateRadius,
        )
        drawRoundRect(
            color = tint,
            topLeft = rightTopLeft,
            size = plateSize,
            cornerRadius = plateRadius,
            style = stroke,
        )

        drawLine(
            color = tint,
            start = Offset(7f * s, 12f * s),
            end = Offset(17f * s, 12f * s),
            strokeWidth = 2.4f * s,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Rounded-duotone smooth trend line icon for the Body (身体) tab.
 */
@Composable
fun BodyTrendIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.16f,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        val areaPath = Path().apply {
            moveTo(4f * s, 16f * s)
            lineTo(9f * s, 11f * s)
            lineTo(13f * s, 14f * s)
            lineTo(20f * s, 7f * s)
            lineTo(20f * s, 18.5f * s)
            lineTo(4f * s, 18.5f * s)
            close()
        }
        drawPath(path = areaPath, color = tint.copy(alpha = duotoneAlpha))

        val linePath = Path().apply {
            moveTo(4f * s, 16f * s)
            lineTo(9f * s, 11f * s)
            lineTo(13f * s, 14f * s)
            lineTo(20f * s, 7f * s)
        }
        drawPath(path = linePath, color = tint, style = stroke)

        drawCircle(
            color = tint.copy(alpha = 0.25f),
            radius = 3.8f * s,
            center = Offset(20f * s, 7f * s),
        )
        drawCircle(
            color = tint,
            radius = 2.2f * s,
            center = Offset(20f * s, 7f * s),
        )
    }
}

/**
 * Minimal rounded calendar grid with 1–3 dynamic module color dots for the Track (轨迹) tab.
 */
@Composable
fun TrackCalendarDotsIcon(
    showTrainDot: Boolean,
    showBodyDot: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    habitDotColor: Color = LoopLogTheme.colors.habit,
    trainDotColor: Color = LoopLogTheme.colors.workout,
    bodyDotColor: Color = LoopLogTheme.colors.med,
) {
    val dots = remember(showTrainDot, showBodyDot) {
        computeTrackCalendarDots(showTrainDot = showTrainDot, showBodyDot = showBodyDot)
    }

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = 2.0f * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val bodyTopLeft = Offset(3.5f * s, 4.5f * s)
        val bodySize = Size(17f * s, 16f * s)
        val bodyCorner = CornerRadius(4.5f * s, 4.5f * s)

        drawRoundRect(
            color = tint.copy(alpha = 0.10f),
            topLeft = bodyTopLeft,
            size = bodySize,
            cornerRadius = bodyCorner,
        )
        drawRoundRect(
            color = tint,
            topLeft = bodyTopLeft,
            size = bodySize,
            cornerRadius = bodyCorner,
            style = stroke,
        )

        drawLine(
            color = tint,
            start = Offset(8f * s, 2.8f * s),
            end = Offset(8f * s, 6f * s),
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(16f * s, 2.8f * s),
            end = Offset(16f * s, 6f * s),
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(4f * s, 9.5f * s),
            end = Offset(20f * s, 9.5f * s),
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round,
        )

        dots.forEach { dot ->
            val dotColor = when (dot.colorRole) {
                TrackDotRole.HABIT -> habitDotColor
                TrackDotRole.TRAIN -> trainDotColor
                TrackDotRole.BODY -> bodyDotColor
            }
            drawCircle(
                color = dotColor,
                radius = dot.radius * s,
                center = Offset(dot.x * s, dot.y * s),
            )
        }
    }
}

/**
 * Rounded-duotone water droplet icon for hydration cards.
 */
@Composable
fun WaterDropIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.20f,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val dropPath = Path().apply {
            moveTo(12f * s, 3.8f * s)
            cubicTo(9.4f * s, 7.2f * s, 6f * s, 11.2f * s, 6f * s, 14.5f * s)
            cubicTo(6f * s, 17.8f * s, 8.7f * s, 20.5f * s, 12f * s, 20.5f * s)
            cubicTo(15.3f * s, 20.5f * s, 18f * s, 17.8f * s, 18f * s, 14.5f * s)
            cubicTo(18f * s, 11.2f * s, 14.6f * s, 7.2f * s, 12f * s, 3.8f * s)
            close()
        }
        drawPath(path = dropPath, color = tint.copy(alpha = duotoneAlpha))
        drawPath(path = dropPath, color = tint, style = stroke)
    }
}

/**
 * Rounded-duotone pill capsule icon for medication/supplement schedule cards.
 */
@Composable
fun PillCapsuleIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.20f,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val topLeft = Offset(4f * s, 7f * s)
        val rectSize = Size(16f * s, 10f * s)
        val radius = CornerRadius(5f * s, 5f * s)

        // Duotone half-fill on the left half of the capsule
        val leftHalfPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 4f * s,
                    top = 7f * s,
                    right = 12f * s,
                    bottom = 17f * s,
                    topLeftCornerRadius = radius,
                    bottomLeftCornerRadius = radius,
                    topRightCornerRadius = CornerRadius.Zero,
                    bottomRightCornerRadius = CornerRadius.Zero,
                ),
            )
        }
        drawPath(path = leftHalfPath, color = tint.copy(alpha = duotoneAlpha))

        drawRoundRect(
            color = tint,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = radius,
            style = stroke,
        )
        drawLine(
            color = tint,
            start = Offset(12f * s, 7f * s),
            end = Offset(12f * s, 17f * s),
            strokeWidth = 2.0f * s,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Rounded-duotone settings gear icon.
 */
@Composable
fun SettingsGearIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.16f,
) {
    val baseGearPath = remember {
        PathParser().parsePathString(
            "M19.4,15 a1.65,1.65 0 0,0 0.33,1.82 l0.06,0.06 a2,2 0 1,1 -2.83,2.83 l-0.06,-0.06 " +
                "a1.65,1.65 0 0,0 -1.82,-0.33 a1.65,1.65 0 0,0 -1,1.51 V21 a2,2 0 1,1 -4,0 v-0.09 " +
                "a1.65,1.65 0 0,0 -1,-1.51 a1.65,1.65 0 0,0 -1.82,0.33 l-0.06,0.06 a2,2 0 1,1 -2.83,-2.83 " +
                "l0.06,-0.06 a1.65,1.65 0 0,0 0.33,-1.82 a1.65,1.65 0 0,0 -1.51,-1 H3 a2,2 0 1,1 0,-4 " +
                "h0.09 a1.65,1.65 0 0,0 1.51,-1 a1.65,1.65 0 0,0 -0.33,-1.82 l-0.06,-0.06 a2,2 0 1,1 2.83,-2.83 " +
                "l0.06,0.06 a1.65,1.65 0 0,0 1.82,0.33 H9 a1.65,1.65 0 0,0 1,-1.51 V3 a2,2 0 1,1 4,0 " +
                "v0.09 a1.65,1.65 0 0,0 1,1.51 a1.65,1.65 0 0,0 1.82,-0.33 l0.06,-0.06 a2,2 0 1,1 2.83,2.83 " +
                "l-0.06,0.06 a1.65,1.65 0 0,0 -0.33,1.82 V9 c0.26,0.6 0.85,1 1.51,1 H21 a2,2 0 1,1 0,4 " +
                "h-0.09 c-0.66,0 -1.25,0.4 -1.51,1 z",
        ).toPath()
    }
    val scaledPath = remember { Path() }
    val scaleMatrix = remember { Matrix() }

    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = 2.0f * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        scaledPath.reset()
        scaledPath.addPath(baseGearPath)
        scaleMatrix.reset()
        scaleMatrix.scale(s, s)
        scaledPath.transform(scaleMatrix)

        drawPath(path = scaledPath, color = tint.copy(alpha = duotoneAlpha))
        drawPath(path = scaledPath, color = tint, style = stroke)
        drawCircle(
            color = tint,
            radius = 3f * s,
            center = Offset(12f * s, 12f * s),
            style = stroke,
        )
    }
}

/**
 * Rounded-duotone stopwatch icon for rest timers (`⏱ 休 90s`).
 */
@Composable
fun StopwatchIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = LocalContentColor.current,
    duotoneAlpha: Float = 0.16f,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val center = Offset(12f * s, 13.2f * s)
        val radius = 7.6f * s

        drawCircle(color = tint.copy(alpha = duotoneAlpha), radius = radius, center = center)
        drawCircle(color = tint, radius = radius, center = center, style = stroke)

        // Top crown & stem
        drawLine(
            color = tint,
            start = Offset(9.5f * s, 2.5f * s),
            end = Offset(14.5f * s, 2.5f * s),
            strokeWidth = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(12f * s, 2.5f * s),
            end = Offset(12f * s, 5.6f * s),
            strokeWidth = DEFAULT_STROKE * s,
            cap = StrokeCap.Round,
        )

        // Hands
        val handsPath = Path().apply {
            moveTo(12f * s, 9.2f * s)
            lineTo(12f * s, 13.2f * s)
            lineTo(14.8f * s, 14.8f * s)
        }
        drawPath(path = handsPath, color = tint, style = stroke)
    }
}

/**
 * Animated checkmark icon that draws its rounded stroke path from `0f` to `1f`.
 */
@Composable
fun CheckmarkAnimatedIcon(
    visible: Boolean = true,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = LocalContentColor.current,
    strokeWidthFactor: Float = 2.8f,
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "CheckmarkDrawProgress",
    )
    CheckmarkAnimatedIcon(
        progress = progress,
        modifier = modifier,
        size = size,
        tint = tint,
        strokeWidthFactor = strokeWidthFactor,
    )
}

/**
 * Animated checkmark icon driven directly by a normalized stroke [progress] in `[0f, 1f]`.
 */
@Composable
fun CheckmarkAnimatedIcon(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = LocalContentColor.current,
    strokeWidthFactor: Float = 2.8f,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val pathMeasure = remember { PathMeasure() }
    val fullPath = remember { Path() }
    val partialPath = remember { Path() }

    Canvas(modifier = modifier.size(size)) {
        if (clampedProgress <= 0.001f) return@Canvas
        val s = this.size.minDimension / VIEWBOX_SIZE
        val stroke = Stroke(
            width = strokeWidthFactor * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        fullPath.reset()
        fullPath.moveTo(5f * s, 12.5f * s)
        fullPath.lineTo(9.5f * s, 17f * s)
        fullPath.lineTo(19f * s, 7.5f * s)

        if (clampedProgress >= 0.999f) {
            drawPath(path = fullPath, color = tint, style = stroke)
        } else {
            partialPath.reset()
            pathMeasure.setPath(fullPath, false)
            pathMeasure.getSegment(0f, pathMeasure.length * clampedProgress, partialPath, true)
            drawPath(path = partialPath, color = tint, style = stroke)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoopLogIconsPreview() {
    LoopLogTheme {
        Column(
            modifier = Modifier
                .background(LoopLogTheme.colors.canvas)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HabitCheckIcon(tint = LoopLogTheme.colors.habit)
                DumbbellIcon(tint = LoopLogTheme.colors.workout)
                BodyTrendIcon(tint = LoopLogTheme.colors.med)
                TrackCalendarDotsIcon(
                    showTrainDot = true,
                    showBodyDot = true,
                    tint = LoopLogTheme.colors.textPrimary,
                )
                TrackCalendarDotsIcon(
                    showTrainDot = true,
                    showBodyDot = false,
                    tint = LoopLogTheme.colors.textPrimary,
                )
                TrackCalendarDotsIcon(
                    showTrainDot = false,
                    showBodyDot = false,
                    tint = LoopLogTheme.colors.textPrimary,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WaterDropIcon(tint = LoopLogTheme.colors.water)
                PillCapsuleIcon(tint = LoopLogTheme.colors.med)
                SettingsGearIcon(tint = LoopLogTheme.colors.textPrimary)
                StopwatchIcon(tint = LoopLogTheme.colors.workout)
                CheckmarkAnimatedIcon(visible = true, tint = LoopLogTheme.colors.habit)
            }
            Text(
                text = "Rounded-Duotone Icons",
                style = LoopLogTheme.typography.caption,
                color = LoopLogTheme.colors.textSecondary,
            )
        }
    }
}
