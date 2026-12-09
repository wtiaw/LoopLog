package com.wtiaw.looplog.workoutcore.body

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

enum class ScaleSex {
    FEMALE, MALE,
}

data class ScaleUserProfile(val heightCm: Double, val ageYears: Int, val sex: ScaleSex)

data class BleScaleMeasurement(
    val weightKg: Double,
    val recordedAtEpochMs: Long,
    val impedanceOhms: Int? = null,
    val bodyFatPct: Double? = null,
    val bmi: Double? = null,
    val heightCm: Double? = null,
    val userId: Int? = null,
) {
    fun toBodyMetricRecord(id: String, externalId: String? = null): BodyMetricRecord =
        BodyMetricRecord(id, recordedAtEpochMs, weightKg, bodyFatPct, source = BodyMetricSource.BLE_SCALE, externalId = externalId)
}

object BleScaleParser {
    const val MI_BODY_COMPOSITION_SERVICE_UUID = 0x181B
    const val WEIGHT_SCALE_SERVICE_UUID = 0x181D
    const val WEIGHT_MEASUREMENT_CHARACTERISTIC_UUID = 0x2A9D

    /**
     * Pass the 13-byte Xiaomi service data or the Weight Measurement characteristic value.
     * [zoneId] interprets device-local timestamps. Missing or invalid device times use the receive time.
     */
    fun parse(
        serviceUuid: Int,
        payload: ByteArray,
        receivedAtEpochMs: Long,
        zoneId: ZoneId = ZoneOffset.UTC,
        profile: ScaleUserProfile? = null,
    ): BleScaleMeasurement? = when (serviceUuid) {
        MI_BODY_COMPOSITION_SERVICE_UUID -> parseMiComposition(payload, receivedAtEpochMs, zoneId, profile)
        WEIGHT_SCALE_SERVICE_UUID -> parseWeightMeasurement(payload, receivedAtEpochMs, zoneId)
        else -> null
    }

    // Xiaomi service data: unit byte, control byte, 7-byte date, impedance, weight.
    private fun parseMiComposition(
        payload: ByteArray,
        receivedAtEpochMs: Long,
        zoneId: ZoneId,
        profile: ScaleUserProfile?,
    ): BleScaleMeasurement? {
        if (payload.size != 13) return null
        val control = payload.u8(1)
        if (control and 0x20 == 0 || control and 0x80 != 0) return null
        val rawWeight = payload.u16(11)
        if (rawWeight == 0 || rawWeight == 0xFFFF) return null
        val weight = when (payload.u8(0) and 0x11) {
            0x00 -> rawWeight / 200.0
            0x01 -> rawWeight / 100.0 * KG_PER_POUND
            0x10 -> rawWeight / 100.0 * KG_PER_JIN
            else -> return null
        }
        val impedance = payload.u16(9).takeIf { control and 0x02 != 0 && it in 1 until 0xFFFD }
        val time = if (control and 0x40 == 0) payload.timestampAt(2, zoneId) else null
        val fat = if (profile != null && impedance != null) estimateBodyFat(weight, impedance, profile) else null
        return BleScaleMeasurement(weight, time ?: receivedAtEpochMs, impedance, fat)
    }

    // Bluetooth SIG Weight Measurement (2A9D) on the Weight Scale Service (181D).
    private fun parseWeightMeasurement(payload: ByteArray, receivedAtEpochMs: Long, zoneId: ZoneId): BleScaleMeasurement? {
        if (payload.size < 3) return null
        val flags = payload.u8(0)
        val imperial = flags and 0x01 != 0
        val hasTimestamp = flags and 0x02 != 0
        val hasUser = flags and 0x04 != 0
        val hasBmiAndHeight = flags and 0x08 != 0
        val userOffset = if (hasTimestamp) 10 else 3
        val bmiOffset = userOffset + if (hasUser) 1 else 0
        val expectedSize = bmiOffset + if (hasBmiAndHeight) 4 else 0
        if (flags and 0xF0 != 0 || payload.size != expectedSize) return null

        val rawWeight = payload.u16(1)
        if (rawWeight == 0 || rawWeight == 0xFFFF) return null
        val weight = if (imperial) rawWeight / 100.0 * KG_PER_POUND else rawWeight / 200.0
        val time = if (hasTimestamp) payload.timestampAt(3, zoneId) else null
        val heightFactor = if (imperial) 0.254 else 0.1
        return BleScaleMeasurement(
            weight, time ?: receivedAtEpochMs,
            bmi = if (hasBmiAndHeight) payload.u16(bmiOffset) / 10.0 else null,
            heightCm = if (hasBmiAndHeight) payload.u16(bmiOffset + 2) * heightFactor else null,
            userId = if (hasUser) payload.u8(userOffset).takeUnless { it == 0xFF } else null,
        )
    }

    /**
     * Mi Fit bioelectrical impedance regression recovered for the Mi Scale family.
     * https://github.com/ipanalytics/Xiaomi-Scale-Unlocked-Reverse-Engineering/blob/main/docs/body-composition.md
     */
    private fun estimateBodyFat(weight: Double, impedance: Int, profile: ScaleUserProfile): Double? {
        val (height, age, sex) = profile
        if (height !in 100.0..220.0 || age !in 5..99 || impedance !in 100..3000 || weight !in 10.0..200.0) return null

        val heightMeters = height / 100.0
        val leanCoefficient = 9.058 * heightMeters * heightMeters + 0.32 * weight + 12.226 -
            0.0068 * impedance - 0.0542 * age
        val offset = when {
            sex == ScaleSex.MALE -> 0.8
            age < 50 -> 9.25
            else -> 7.25
        }
        val heightAdjustment = if (height > 160) 1.03 else 1.0
        val adjustment = when {
            sex == ScaleSex.MALE -> if (weight < 61) 0.98 else 1.0
            weight > 60 -> 0.96 * heightAdjustment
            weight < 50 -> 1.02 * heightAdjustment
            else -> 1.0
        }
        val bodyFat = 100 * (1 - (leanCoefficient - offset) * adjustment / weight)
        return if (bodyFat > 63.0) 75.0 else bodyFat.coerceAtLeast(5.0)
    }

    private fun ByteArray.u8(offset: Int): Int = this[offset].toInt() and 0xFF

    private fun ByteArray.u16(offset: Int): Int = u8(offset) or (u8(offset + 1) shl 8)

    private fun ByteArray.timestampAt(offset: Int, zoneId: ZoneId): Long? = try {
        val year = u16(offset)
        if (year !in 1582..9999) null else LocalDateTime.of(
            year, u8(offset + 2), u8(offset + 3), u8(offset + 4), u8(offset + 5), u8(offset + 6),
        ).atZone(zoneId).toInstant().toEpochMilli()
    } catch (_: DateTimeException) {
        null
    }
}
