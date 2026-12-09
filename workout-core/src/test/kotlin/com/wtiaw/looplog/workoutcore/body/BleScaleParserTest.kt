package com.wtiaw.looplog.workoutcore.body

import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BleScaleParserTest {
    @Test
    fun `Xiaomi stabilized frame decodes weight and estimates fat from impedance and profile`() {
        val reading = assertNotNull(BleScaleParser.parse(0x181B, xiaomi(0x02, 0x22, 13_000, 560), 0, ZoneOffset.UTC, ScaleUserProfile(172.0, 35, ScaleSex.FEMALE)))
        assertEquals(65.0, reading.weightKg, 0.00001)
        assertEquals(560, reading.impedanceOhms)
        assertEquals(31.7, reading.bodyFatPct!!, 0.06)
        assertEquals(timestamp, reading.recordedAtEpochMs)
        assertEquals(BodyMetricSource.BLE_SCALE, reading.toBodyMetricRecord("scale-1").source)
    }

    @Test
    fun `Xiaomi supports pounds and jin with unavailable impedance`() {
        val pounds = assertNotNull(BleScaleParser.parse(0x181B, xiaomi(0x03, 0x60, 14_000, 560), 42, ZoneOffset.UTC))
        assertEquals(63.5029318, pounds.weightKg, 0.000001)
        assertNull(pounds.impedanceOhms)
        assertNull(pounds.bodyFatPct)
        assertEquals(42L, pounds.recordedAtEpochMs)
        val jin = assertNotNull(BleScaleParser.parse(0x181B, xiaomi(0x12, 0x22, 14_000, 0xFFFD), 0, ZoneOffset.UTC))
        assertEquals(70.0, jin.weightKg)
        assertNull(jin.impedanceOhms)
    }

    @Test
    fun `Xiaomi keeps weight when profile is missing or invalid`() {
        val data = xiaomi(0x02, 0x22, 13_000, 560)
        val noProfile = assertNotNull(BleScaleParser.parse(0x181B, data, 0, ZoneOffset.UTC))
        val invalidProfile = assertNotNull(BleScaleParser.parse(0x181B, data, 0, ZoneOffset.UTC, ScaleUserProfile(0.0, 35, ScaleSex.FEMALE)))
        assertEquals(65.0, noProfile.weightKg)
        assertEquals(560, noProfile.impedanceOhms)
        assertNull(noProfile.bodyFatPct)
        assertNull(invalidProfile.bodyFatPct)
    }

    @Test
    fun `Xiaomi rejects unstable stepped-off unknown unit and truncated frames`() {
        assertNull(BleScaleParser.parse(0x181B, xiaomi(0x02, 0x02, 13_000, 560), 0))
        assertNull(BleScaleParser.parse(0x181B, xiaomi(0x02, 0xA2, 13_000, 560), 0))
        assertNull(BleScaleParser.parse(0x181B, xiaomi(0x13, 0x22, 13_000, 560), 0))
        assertNull(BleScaleParser.parse(0x181B, ByteArray(12), 0))
        assertNull(BleScaleParser.parse(0x180F, ByteArray(13), 0))
    }

    @Test
    fun `standard Weight Measurement decodes metric and imperial flags`() {
        val metric = assertNotNull(BleScaleParser.parse(0x181D, bytes(0, 0xC8, 0x37), 42))
        assertEquals(71.4, metric.weightKg, 0.00001)
        assertEquals(42L, metric.recordedAtEpochMs)
        val imperial = assertNotNull(BleScaleParser.parse(0x181D, bytes(1, 0xB0, 0x36), 0))
        assertEquals(63.5029318, imperial.weightKg, 0.000001)
        assertNull(imperial.bodyFatPct)
    }

    @Test
    fun `standard Weight Measurement reads optional timestamp user BMI and height in order`() {
        val measurement = assertNotNull(BleScaleParser.parse(0x181D, bytes(0x0E, 0xC8, 0x37, 0xEA, 0x07, 12, 9, 7, 30, 12, 3, 231, 0, 0xDF, 0x06), 0, ZoneOffset.UTC))
        assertEquals(timestamp, measurement.recordedAtEpochMs)
        assertEquals(3, measurement.userId)
        assertEquals(23.1, measurement.bmi!!, 0.00001)
        assertEquals(175.9, measurement.heightCm!!, 0.00001)
        assertNull(BleScaleParser.parse(0x181D, bytes(2, 1, 1), 0))
        assertNull(BleScaleParser.parse(0x181D, bytes(0, 0xFF, 0xFF), 0))
    }

    private val timestamp = Instant.parse("2026-12-09T07:30:12Z").toEpochMilli()

    private fun xiaomi(unit: Int, flags: Int, weight: Int, impedance: Int) =
        bytes(unit, flags, 0xEA, 0x07, 12, 9, 7, 30, 12, impedance and 0xFF, impedance shr 8, weight and 0xFF, weight shr 8)

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
}
