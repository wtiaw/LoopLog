package com.wtiaw.looplog.workoutcore.body

import java.time.LocalDate

enum class BodyMetricSource {
    MANUAL, BLE_SCALE, HEALTH_CONNECT, HUAWEI_EXPORT, XIAOMI_EXPORT, OPPO_EXPORT,
}

/** Health Connect adapters can supply the same normalized kg and percentage values as other sources. */
data class BodyMetricRecord(
    val id: String,
    val recordedAtEpochMs: Long,
    val weightKg: Double,
    val bodyFatPct: Double? = null,
    val reportedLeanMassKg: Double? = null,
    val skeletalMuscleKg: Double? = null,
    val source: BodyMetricSource = BodyMetricSource.MANUAL,
    val externalId: String? = null,
) {
    val leanMassKg: Double?
        get() = reportedLeanMassKg ?: BodyMetricCalculator.calculateLeanMassKg(weightKg, bodyFatPct)
}

data class BodyCircumferenceRecord(
    val id: String,
    val date: LocalDate,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
)
