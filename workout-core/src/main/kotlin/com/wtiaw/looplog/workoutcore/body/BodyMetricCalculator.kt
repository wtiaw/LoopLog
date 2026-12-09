package com.wtiaw.looplog.workoutcore.body

import kotlin.math.roundToInt

object BodyMetricCalculator {
    private const val WATER_ML_PER_KG = 33.0
    private const val WATER_STEP_ML = 50
    private const val DEFAULT_WATER_ML = 2000

    fun calculateBmi(weightKg: Double?, heightCm: Double?): Double? {
        val weight = weightKg?.takeIf { it.isFinite() && it > 0 } ?: return null
        val heightMeters = heightCm?.takeIf { it.isFinite() && it > 0 }?.div(100) ?: return null
        return (weight / (heightMeters * heightMeters)).takeIf { it.isFinite() && it > 0 }
    }

    fun calculateLeanMassKg(weightKg: Double?, bodyFatPct: Double?): Double? {
        val weight = weightKg?.takeIf { it.isFinite() && it > 0 } ?: return null
        val fat = bodyFatPct?.takeIf { it in 0.0..100.0 } ?: return null
        return weight * (1 - fat / 100)
    }

    fun recommendedDailyWaterMl(weightKg: Double?): Int {
        val steps = (weightKg ?: return DEFAULT_WATER_ML) * WATER_ML_PER_KG / WATER_STEP_ML
        if (steps !in 0.5..(Int.MAX_VALUE / WATER_STEP_ML).toDouble()) return DEFAULT_WATER_ML
        return steps.roundToInt() * WATER_STEP_ML
    }
}

internal const val KG_PER_POUND = 0.45359237
internal const val KG_PER_JIN = 0.5
