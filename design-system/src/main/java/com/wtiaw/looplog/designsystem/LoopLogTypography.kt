package com.wtiaw.looplog.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Rounded, approachable typography scale for LoopLog.
 *
 * Numeric styles (`numericDisplay`, `numericBody`, `timer`) enable tabular numerals (`tnum`)
 * to prevent layout jitter during live timers, water counters, and trend readouts.
 */
@Immutable
data class LoopLogTypography(
    val display: TextStyle,
    val titleMd: TextStyle,
    val titleSm: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val numericDisplay: TextStyle,
    val numericBody: TextStyle,
    val timer: TextStyle,
) {
    fun toMaterialTypography(): Typography = Typography(
        displaySmall = display,
        headlineSmall = titleMd,
        titleMedium = titleSm,
        titleSmall = label.copy(fontSize = 14.sp),
        bodyLarge = body.copy(fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = body,
        bodySmall = label,
        labelLarge = label.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
        labelMedium = label,
        labelSmall = caption,
    )
}

fun createLoopLogTypography(
    fontFamily: FontFamily = FontFamily.SansSerif,
    numericFontFamily: FontFamily = fontFamily,
): LoopLogTypography = LoopLogTypography(
    display = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMd = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleSm = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    body = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    label = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    caption = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
    numericDisplay = TextStyle(
        fontFamily = numericFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum",
    ),
    numericBody = TextStyle(
        fontFamily = numericFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    timer = TextStyle(
        fontFamily = numericFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    ),
)

val DefaultLoopLogTypography = createLoopLogTypography()

val LocalLoopLogTypography = staticCompositionLocalOf { DefaultLoopLogTypography }
