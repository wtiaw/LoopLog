package com.wtiaw.looplog.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Extended Warm Soft ("和蔼圆润") color tokens for LoopLog.
 *
 * Covers semantic surface roles, module accents (habit, workout, medication/body, water),
 * borders, floating surfaces, shadows, and 4-level habit heatmap intensities.
 */
@Immutable
data class LoopLogExtendedColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceRest: Color,
    val floatingBar: Color,
    val onFloatingBar: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color,
    val habit: Color,
    val habitSoft: Color,
    val workout: Color,
    val workoutSoft: Color,
    val med: Color,
    val medSoft: Color,
    val water: Color,
    val waterSoft: Color,
    val danger: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val cardShadow: Color,
    val heatmapLevels: List<Color>,
)

val LightLoopLogColors = LoopLogExtendedColors(
    isDark = false,
    canvas = Color(0xFFFBF8F3),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF4EFE6),
    surfaceRest = Color(0xFFF8F4ED),
    floatingBar = Color(0xFF342E2A),
    onFloatingBar = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF2F2925),
    textSecondary = Color(0xFF7A7068),
    textMuted = Color(0xFFA69B92),
    onAccent = Color(0xFFFFFFFF),
    habit = Color(0xFF5B9A8B),
    habitSoft = Color(0xFFE5F2EE),
    workout = Color(0xFFE8835C),
    workoutSoft = Color(0xFFFCECE5),
    med = Color(0xFFD99B4E),
    medSoft = Color(0xFFF9F0DD),
    water = Color(0xFF5A96C8),
    waterSoft = Color(0xFFE6F1FA),
    danger = Color(0xFFD96B6B),
    borderSubtle = Color(0xFFEAE2D7),
    borderStrong = Color(0xFFD6CBBF),
    cardShadow = Color(0x144A3A2A),
    heatmapLevels = listOf(
        Color(0xFFE3F0EC),
        Color(0xFFB7DCD1),
        Color(0xFF83BCAE),
        Color(0xFF5B9A8B),
    ),
)

val DarkLoopLogColors = LoopLogExtendedColors(
    isDark = true,
    canvas = Color(0xFF1C1815),
    surface = Color(0xFF27221E),
    surfaceMuted = Color(0xFF332C27),
    surfaceRest = Color(0xFF2D2722),
    floatingBar = Color(0xFF3F3731),
    onFloatingBar = Color(0xFFF6F0E8),
    textPrimary = Color(0xFFF6F0E8),
    textSecondary = Color(0xFFB3A69B),
    textMuted = Color(0xFF7D7269),
    onAccent = Color(0xFF1C1815),
    habit = Color(0xFF7AC4B2),
    habitSoft = Color(0xFF223631),
    workout = Color(0xFFF29D7A),
    workoutSoft = Color(0xFF3D2921),
    med = Color(0xFFE8B772),
    medSoft = Color(0xFF3B3123),
    water = Color(0xFF7DB4E3),
    waterSoft = Color(0xFF22303D),
    danger = Color(0xFFEA8A8A),
    borderSubtle = Color(0xFF3A332D),
    borderStrong = Color(0xFF50463E),
    cardShadow = Color(0x59000000),
    heatmapLevels = listOf(
        Color(0xFF23332F),
        Color(0xFF2F4F47),
        Color(0xFF4E8779),
        Color(0xFF7AC4B2),
    ),
)

val LocalLoopLogColors = staticCompositionLocalOf { LightLoopLogColors }
