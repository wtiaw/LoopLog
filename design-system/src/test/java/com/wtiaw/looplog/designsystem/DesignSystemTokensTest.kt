package com.wtiaw.looplog.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignSystemTokensTest {

    @Test
    fun lightColorsMatchWarmSoftSpec() {
        val c = LightLoopLogColors
        assertFalse(c.isDark)
        assertEquals(Color(0xFFFBF8F3), c.canvas)
        assertEquals(Color(0xFFFFFFFF), c.surface)
        assertEquals(Color(0xFFF4EFE6), c.surfaceMuted)
        assertEquals(Color(0xFFF8F4ED), c.surfaceRest)
        assertEquals(Color(0xFF342E2A), c.floatingBar)
        assertEquals(Color(0xFF2F2925), c.textPrimary)
        assertEquals(Color(0xFF7A7068), c.textSecondary)
        assertEquals(Color(0xFFA69B92), c.textMuted)
        assertEquals(Color(0xFFFFFFFF), c.onAccent)
        assertEquals(Color(0xFF5B9A8B), c.habit)
        assertEquals(Color(0xFFE5F2EE), c.habitSoft)
        assertEquals(Color(0xFFE8835C), c.workout)
        assertEquals(Color(0xFFFCECE5), c.workoutSoft)
        assertEquals(Color(0xFFD99B4E), c.med)
        assertEquals(Color(0xFFF9F0DD), c.medSoft)
        assertEquals(Color(0xFF5A96C8), c.water)
        assertEquals(Color(0xFFE6F1FA), c.waterSoft)
        assertEquals(Color(0xFFD96B6B), c.danger)
        assertEquals(Color(0xFFEAE2D7), c.borderSubtle)
        assertEquals(Color(0xFFD6CBBF), c.borderStrong)
        assertEquals(
            listOf(
                Color(0xFFE3F0EC),
                Color(0xFFB7DCD1),
                Color(0xFF83BCAE),
                Color(0xFF5B9A8B),
            ),
            c.heatmapLevels,
        )
    }

    @Test
    fun darkColorsMatchWarmSoftSpec() {
        val c = DarkLoopLogColors
        assertTrue(c.isDark)
        assertEquals(Color(0xFF1C1815), c.canvas)
        assertEquals(Color(0xFF27221E), c.surface)
        assertEquals(Color(0xFF332C27), c.surfaceMuted)
        assertEquals(Color(0xFF2D2722), c.surfaceRest)
        assertEquals(Color(0xFF3F3731), c.floatingBar)
        assertEquals(Color(0xFFF6F0E8), c.textPrimary)
        assertEquals(Color(0xFFB3A69B), c.textSecondary)
        assertEquals(Color(0xFF7D7269), c.textMuted)
        assertEquals(Color(0xFF1C1815), c.onAccent)
        assertEquals(Color(0xFF7AC4B2), c.habit)
        assertEquals(Color(0xFF223631), c.habitSoft)
        assertEquals(Color(0xFFF29D7A), c.workout)
        assertEquals(Color(0xFF3D2921), c.workoutSoft)
        assertEquals(Color(0xFFE8B772), c.med)
        assertEquals(Color(0xFF3B3123), c.medSoft)
        assertEquals(Color(0xFF7DB4E3), c.water)
        assertEquals(Color(0xFF22303D), c.waterSoft)
        assertEquals(Color(0xFFEA8A8A), c.danger)
        assertEquals(Color(0xFF3A332D), c.borderSubtle)
        assertEquals(Color(0xFF50463E), c.borderStrong)
        assertEquals(
            listOf(
                Color(0xFF23332F),
                Color(0xFF2F4F47),
                Color(0xFF4E8779),
                Color(0xFF7AC4B2),
            ),
            c.heatmapLevels,
        )
    }

    @Test
    fun materialColorSchemeMapsCoreRoles() {
        val lightScheme = LightLoopLogColors.toMaterialColorScheme()
        assertEquals(LightLoopLogColors.habit, lightScheme.primary)
        assertEquals(LightLoopLogColors.workout, lightScheme.secondary)
        assertEquals(LightLoopLogColors.canvas, lightScheme.background)
        assertEquals(LightLoopLogColors.surface, lightScheme.surface)

        val darkScheme = DarkLoopLogColors.toMaterialColorScheme()
        assertEquals(DarkLoopLogColors.habit, darkScheme.primary)
        assertEquals(DarkLoopLogColors.workout, darkScheme.secondary)
        assertEquals(DarkLoopLogColors.canvas, darkScheme.background)
        assertEquals(DarkLoopLogColors.surface, darkScheme.surface)
    }

    @Test
    fun typographyEnablesTabularNumeralsAndMatchesHierarchy() {
        val t = DefaultLoopLogTypography
        assertEquals(26.sp, t.display.fontSize)
        assertEquals(FontWeight.ExtraBold, t.display.fontWeight)
        assertEquals(20.sp, t.titleMd.fontSize)
        assertEquals(16.sp, t.titleSm.fontSize)
        assertEquals(14.sp, t.body.fontSize)
        assertEquals(12.sp, t.label.fontSize)
        assertEquals(11.sp, t.caption.fontSize)
        assertEquals(24.sp, t.timer.fontSize)

        assertEquals("tnum", t.numericDisplay.fontFeatureSettings)
        assertEquals("tnum", t.numericBody.fontFeatureSettings)
        assertEquals("tnum", t.timer.fontFeatureSettings)
    }

    @Test
    fun spacingMatchesTokensJson() {
        val s = DefaultLoopLogSpacing
        assertEquals(4.dp, s.xs)
        assertEquals(8.dp, s.sm)
        assertEquals(12.dp, s.md)
        assertEquals(16.dp, s.lg)
        assertEquals(20.dp, s.xl)
        assertEquals(24.dp, s.xxl)
        assertEquals(18.dp, s.cardPadding)
        assertEquals(12.dp, s.rowGap)
    }

    @Test
    fun motionConstantsAndSeamlessPulseAreClosedLoop() {
        assertEquals(0.72f, LoopLogMotion.BOTTOM_NAV_DAMPING, 0.0001f)
        assertEquals(460f, LoopLogMotion.BOTTOM_NAV_STIFFNESS, 0.0001f)
        assertEquals(0.56f, LoopLogMotion.JELLY_CHECK_DAMPING, 0.0001f)
        assertEquals(520f, LoopLogMotion.JELLY_CHECK_STIFFNESS, 0.0001f)
        assertEquals(0.78f, LoopLogMotion.WATER_FILL_DAMPING, 0.0001f)
        assertEquals(260f, LoopLogMotion.WATER_FILL_STIFFNESS, 0.0001f)
        assertEquals(0.74f, LoopLogMotion.REST_BAR_DAMPING, 0.0001f)
        assertEquals(380f, LoopLogMotion.REST_BAR_STIFFNESS, 0.0001f)

        assertEquals(0f, LoopLogMotion.seamlessPulseValue(0f), 0.0001f)
        assertEquals(1f, LoopLogMotion.seamlessPulseValue(0.5f), 0.0001f)
        assertEquals(0f, LoopLogMotion.seamlessPulseValue(1f), 0.0001f)
        assertEquals(
            LoopLogMotion.seamlessPulseValue(0.25f),
            LoopLogMotion.seamlessPulseValue(0.75f),
            0.0001f,
        )
    }

    @Test
    fun trackCalendarIconDotsAdaptToActiveModules() {
        val threeDots = computeTrackCalendarDots(showTrainDot = true, showBodyDot = true)
        assertEquals(
            listOf(TrackDotRole.HABIT, TrackDotRole.TRAIN, TrackDotRole.BODY),
            threeDots.map { it.colorRole },
        )
        assertEquals(listOf(8.5f, 12.0f, 15.5f), threeDots.map { it.x })

        val twoDotsTrain = computeTrackCalendarDots(showTrainDot = true, showBodyDot = false)
        assertEquals(
            listOf(TrackDotRole.HABIT, TrackDotRole.TRAIN),
            twoDotsTrain.map { it.colorRole },
        )
        assertEquals(listOf(10.0f, 14.0f), twoDotsTrain.map { it.x })

        val twoDotsBody = computeTrackCalendarDots(showTrainDot = false, showBodyDot = true)
        assertEquals(
            listOf(TrackDotRole.HABIT, TrackDotRole.BODY),
            twoDotsBody.map { it.colorRole },
        )
        assertEquals(listOf(10.0f, 14.0f), twoDotsBody.map { it.x })

        val oneDot = computeTrackCalendarDots(showTrainDot = false, showBodyDot = false)
        assertEquals(listOf(TrackDotRole.HABIT), oneDot.map { it.colorRole })
        assertEquals(listOf(12.0f), oneDot.map { it.x })
    }
}
