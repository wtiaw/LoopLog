package com.wtiaw.looplog.workoutcore.body

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BodyMetricCalculatorTest {
    @Test
    fun `BMI converts centimeters to meters`() {
        assertEquals(23.3142857, BodyMetricCalculator.calculateBmi(71.4, 175.0)!!, 0.00001)
        assertNull(BodyMetricCalculator.calculateBmi(71.4, 0.0))
        assertNull(BodyMetricCalculator.calculateBmi(Double.NaN, 175.0))
    }

    @Test
    fun `lean mass subtracts the fat fraction`() {
        assertEquals(59.8332, BodyMetricCalculator.calculateLeanMassKg(71.4, 16.2)!!, 0.00001)
        assertNull(BodyMetricCalculator.calculateLeanMassKg(71.4, 101.0))
        assertNull(BodyMetricCalculator.calculateLeanMassKg(71.4, null))
    }

    @Test
    fun `derived lean mass follows an edited body metric`() {
        val record = BodyMetricRecord("manual", 0, 60.0, 20.0)
        assertEquals(48.0, record.leanMassKg)
        assertEquals(56.0, record.copy(weightKg = 70.0).leanMassKg)
        assertNull(record.copy(bodyFatPct = null).leanMassKg)
    }

    @Test
    fun `water uses 33 ml per kilogram rounded to 50 ml`() {
        assertEquals(2350, BodyMetricCalculator.recommendedDailyWaterMl(71.4))
        listOf(null, -1.0, 0.0, Double.NaN, Double.POSITIVE_INFINITY, Double.MAX_VALUE).forEach {
            assertEquals(2000, BodyMetricCalculator.recommendedDailyWaterMl(it))
        }
    }
}
