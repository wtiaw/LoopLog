package com.wtiaw.looplog.ui.body

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToLong

enum class BodyChartMetric {
    WEIGHT,
    BODY_FAT,
    LEAN_MASS,
}

@Immutable
data class BodyMetricPointUi(
    val id: String,
    val dateLabel: String,
    val weightKg: Double,
    val bodyFatPct: Double?,
    val leanMassKg: Double?,
    val sourceLabel: String,
)

@Immutable
data class BodyCircumferenceUi(
    val waistCm: Double?,
    val chestCm: Double?,
    val armCm: Double?,
    val thighCm: Double?,
    val updatedLabel: String?,
)

@Immutable
data class BodyScreenUiState(
    val latestWeightKg: Double? = null,
    val weightDeltaKg: Double? = null,
    val latestBmi: Double? = null,
    val latestBodyFatPct: Double? = null,
    val bodyFatDeltaPct: Double? = null,
    val latestSourceLabel: String? = null,
    val latestLeanMassKg: Double? = null,
    val targetWeightKg: Double = 70.0,
    val chartPoints: List<BodyMetricPointUi> = emptyList(),
    val historyRows: List<BodyMetricPointUi> = emptyList(),
    val circumference: BodyCircumferenceUi? = null,
    val isBleScanning: Boolean = false,
    val bleStatusMessage: String? = null,
    val healthConnectAvailable: Boolean = true,
)

@Immutable
data class BodyScreenCallbacks(
    val onSaveManualMetric: (weightKg: Double, bodyFatPct: Double?) -> Unit = { _, _ -> },
    val onUpdateMetric: (id: String, weightKg: Double, bodyFatPct: Double?) -> Unit = { _, _, _ -> },
    val onDeleteMetric: (id: String) -> Unit = {},
    val onSaveCircumference: (waist: Double?, chest: Double?, arm: Double?, thigh: Double?) -> Unit = { _, _, _, _ -> },
    val onStartBleScan: () -> Unit = {},
    val onStopBleScan: () -> Unit = {},
    val onSyncHealthConnect: () -> Unit = {},
    val onImportVendorExport: () -> Unit = {},
)

internal fun BodyChartMetric.displayLabel(): String = when (this) {
    BodyChartMetric.WEIGHT -> "体重"
    BodyChartMetric.BODY_FAT -> "体脂"
    BodyChartMetric.LEAN_MASS -> "瘦体重"
}

internal fun BodyChartMetric.unitLabel(): String = when (this) {
    BodyChartMetric.WEIGHT, BodyChartMetric.LEAN_MASS -> "kg"
    BodyChartMetric.BODY_FAT -> "%"
}

internal fun BodyMetricPointUi.valueFor(metric: BodyChartMetric): Double? = when (metric) {
    BodyChartMetric.WEIGHT -> weightKg
    BodyChartMetric.BODY_FAT -> bodyFatPct
    BodyChartMetric.LEAN_MASS -> leanMassKg
}

internal fun formatOneDecimal(value: Double): String {
    if (!value.isFinite()) return "--"
    val tenths = (value * 10.0).roundToLong()
    val absTenths = abs(tenths)
    val whole = absTenths / 10L
    val frac = absTenths % 10L
    val sign = if (tenths < 0L) "-" else ""
    return "$sign$whole.$frac"
}

internal fun formatSignedDelta(delta: Double, suffix: String = ""): String {
    if (!delta.isFinite()) return ""
    val tenths = (delta * 10.0).roundToLong()
    val arrow = when {
        tenths < 0L -> "↓"
        tenths > 0L -> "↑"
        else -> "→"
    }
    val absValue = formatOneDecimal(abs(tenths) / 10.0)
    return "$arrow$absValue$suffix"
}
