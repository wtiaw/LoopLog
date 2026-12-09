package com.wtiaw.looplog.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Corner shape tokens matching `docs/design/tokens.json` and Warm Soft geometry.
 */
@Immutable
data class LoopLogShapes(
    val card: CornerBasedShape = RoundedCornerShape(22.dp),
    val cardLarge: CornerBasedShape = RoundedCornerShape(24.dp),
    val panel: CornerBasedShape = RoundedCornerShape(18.dp),
    val input: CornerBasedShape = RoundedCornerShape(12.dp),
    val checkCell: CornerBasedShape = RoundedCornerShape(11.dp),
    val bottomBar: CornerBasedShape = RoundedCornerShape(32.dp),
    val pill: CornerBasedShape = CircleShape,
) {
    fun toMaterialShapes(): Shapes = Shapes(
        extraSmall = input,
        small = checkCell,
        medium = panel,
        large = cardLarge,
        extraLarge = bottomBar,
    )
}

/**
 * Spacing scale matching `docs/design/tokens.json`.
 */
@Immutable
data class LoopLogSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val cardPadding: Dp = 18.dp,
    val rowGap: Dp = 12.dp,
)

val DefaultLoopLogShapes = LoopLogShapes()
val DefaultLoopLogSpacing = LoopLogSpacing()

val LocalLoopLogShapes = staticCompositionLocalOf { DefaultLoopLogShapes }
val LocalLoopLogSpacing = staticCompositionLocalOf { DefaultLoopLogSpacing }
