package com.wtiaw.looplog.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Builds a Material 3 [ColorScheme] backed by [LoopLogExtendedColors].
 */
fun LoopLogExtendedColors.toMaterialColorScheme(): ColorScheme = if (isDark) {
    darkColorScheme(
        primary = habit,
        onPrimary = onAccent,
        primaryContainer = habitSoft,
        onPrimaryContainer = habit,
        secondary = workout,
        onSecondary = onAccent,
        secondaryContainer = workoutSoft,
        onSecondaryContainer = workout,
        tertiary = med,
        onTertiary = onAccent,
        tertiaryContainer = medSoft,
        onTertiaryContainer = med,
        background = canvas,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceMuted,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = surfaceRest,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceMuted,
        surfaceContainerHighest = floatingBar,
        outline = borderStrong,
        outlineVariant = borderSubtle,
        error = danger,
        onError = onAccent,
        inverseSurface = floatingBar,
        inverseOnSurface = onFloatingBar,
    )
} else {
    lightColorScheme(
        primary = habit,
        onPrimary = onAccent,
        primaryContainer = habitSoft,
        onPrimaryContainer = habit,
        secondary = workout,
        onSecondary = onAccent,
        secondaryContainer = workoutSoft,
        onSecondaryContainer = workout,
        tertiary = med,
        onTertiary = onAccent,
        tertiaryContainer = medSoft,
        onTertiaryContainer = med,
        background = canvas,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceMuted,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surfaceRest,
        surfaceContainer = canvas,
        surfaceContainerHigh = surfaceMuted,
        surfaceContainerHighest = borderSubtle,
        outline = borderStrong,
        outlineVariant = borderSubtle,
        error = danger,
        onError = onAccent,
        inverseSurface = floatingBar,
        inverseOnSurface = onFloatingBar,
    )
}

/**
 * Convenience accessor for LoopLog design tokens inside Compose UI trees.
 */
object LoopLogTheme {
    val colors: LoopLogExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLoopLogColors.current

    val typography: LoopLogTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalLoopLogTypography.current

    val shapes: LoopLogShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalLoopLogShapes.current

    val spacing: LoopLogSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalLoopLogSpacing.current
}

/**
 * Root Warm Soft theme provider for LoopLog.
 *
 * Supplies both Material 3 color/typography/shape schemes and [LocalLoopLogColors],
 * [LocalLoopLogTypography], [LocalLoopLogShapes], [LocalLoopLogSpacing].
 */
@Composable
fun LoopLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    typography: LoopLogTypography = DefaultLoopLogTypography,
    shapes: LoopLogShapes = DefaultLoopLogShapes,
    spacing: LoopLogSpacing = DefaultLoopLogSpacing,
    content: @Composable () -> Unit,
) {
    val extendedColors = if (darkTheme) DarkLoopLogColors else LightLoopLogColors
    val colorScheme = extendedColors.toMaterialColorScheme()

    CompositionLocalProvider(
        LocalLoopLogColors provides extendedColors,
        LocalLoopLogTypography provides typography,
        LocalLoopLogShapes provides shapes,
        LocalLoopLogSpacing provides spacing,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography.toMaterialTypography(),
            shapes = shapes.toMaterialShapes(),
            content = content,
        )
    }
}
