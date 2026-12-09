package com.wtiaw.looplog.workoutcore.body

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VendorExportParserTest {
    @Test
    fun `Huawei CSV handles BOM Chinese headers pounds percentages and quoted values`() {
        val csv = "\uFEFF记录ID,时间,体重（lb）,体脂率,备注\r\n\"a,1\",2026-12-09 07:30:12,157.4,16.2%,\"含逗号, 换行\n备注\""
        val record = VendorExportParser.parseCsv(csv.byteInputStream(), BodyMetricSource.HUAWEI_EXPORT, ZoneOffset.ofHours(8)).single()
        assertEquals("a,1", record.externalId)
        assertEquals(71.395439038, record.weightKg, 0.000001)
        assertEquals(16.2, record.bodyFatPct)
        assertEquals(59.829377913844, record.leanMassKg!!, 0.000001)
        assertEquals(Instant.parse("2026-12-08T23:30:12Z").toEpochMilli(), record.recordedAtEpochMs)
        assertEquals(BodyMetricSource.HUAWEI_EXPORT, record.source)
    }

    @Test
    fun `Xiaomi CSV supports epoch seconds and a separate jin unit`() {
        val csv = "recordId,timestamp,weight,weightUnit,bodyFat\n1,1796799600,142.8,jin,16.2"
        val record = VendorExportParser.parseCsv(csv.byteInputStream(), BodyMetricSource.XIAOMI_EXPORT, ZoneOffset.UTC).single()
        assertEquals(71.4, record.weightKg)
        assertEquals(1796799600000L, record.recordedAtEpochMs)
        assertEquals(BodyMetricSource.XIAOMI_EXPORT, record.source)
    }

    @Test
    fun `OPPO CSV supports row suffixes and skips unusable rows while retaining weight only`() {
        val csv = "date,weight,fatRate\n2026/12/9 7:30,71.4kg,16.2\n2026-12-10T07:00:00+08:00,72公斤,101\ninvalid,72,15\n2026-12-10,0,16"
        val records = VendorExportParser.parseCsv(csv.byteInputStream(), BodyMetricSource.OPPO_EXPORT, ZoneOffset.UTC)
        assertEquals(listOf(71.4, 72.0), records.map(BodyMetricRecord::weightKg))
        assertEquals(16.2, records.first().bodyFatPct)
        assertNull(records.last().bodyFatPct)
        assertEquals(Instant.parse("2026-12-09T23:00:00Z").toEpochMilli(), records.last().recordedAtEpochMs)
        assertTrue(VendorExportParser.parseCsv("date,steps\n2026-12-01,2000".byteInputStream(), BodyMetricSource.OPPO_EXPORT).isEmpty())
    }

    @Test
    fun `ZIP reads multiple CSV entries skips other files and deduplicates rows`() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            mapOf(
                "notes.txt" to "plain text",
                "first/weight.CSV" to "date,weight\n2026-12-09T07:30:03Z,71.4",
                "first/steps.csv" to "date,steps\n2026-12-09,1000",
                "second/weight.csv" to "date,weight\n2026-12-09T07:30:43Z,71.4\n2026-12-09T07:31:03Z,71.5",
            ).forEach { (name, contents) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents.toByteArray())
                zip.closeEntry()
            }
        }
        for (source in listOf(BodyMetricSource.HUAWEI_EXPORT, BodyMetricSource.XIAOMI_EXPORT, BodyMetricSource.OPPO_EXPORT)) {
            val records = VendorExportParser.parseZip(output.toByteArray().inputStream(), source, ZoneOffset.UTC)
            assertEquals(listOf(71.4, 71.5), records.map(BodyMetricRecord::weightKg))
            assertTrue(records.all { it.source == source })
        }
    }

    @Test
    fun `export parses metric units and spaced offsets with an explicit CSV separator`() {
        val csv = "Weight (kg);Time;Body Fat %\n71,4;2026-12-09 07:30:12.125 +0800;16,2%"
        val result = VendorExportParser.parseCsv(
            csv.byteInputStream(), BodyMetricSource.HUAWEI_EXPORT, ZoneOffset.UTC, separator = ';',
        ).single()
        assertEquals(71.4, result.weightKg)
        assertEquals(16.2, result.bodyFatPct)
        assertEquals(Instant.parse("2026-12-08T23:30:12.125Z").toEpochMilli(), result.recordedAtEpochMs)
    }

    @Test
    fun `dedup checks same source ID first and falls back to minute for missing IDs`() {
        val existing = listOf(record(60_001, "a"), record(120_000))
        val differentId = record(60_002, "b")
        val differentSource = record(60_020, "a", BodyMetricSource.OPPO_EXPORT)
        val newMinute = record(180_000)
        val incoming = listOf(record(600_000, "a"), record(60_050, " "), record(120_012, "c"), differentId, differentSource, newMinute, record(180_024))
        assertEquals(listOf(differentId, differentSource, newMinute), VendorExportParser.deduplicateRecords(existing, incoming))
    }

    private fun record(time: Long, id: String? = null, source: BodyMetricSource = BodyMetricSource.XIAOMI_EXPORT) =
        BodyMetricRecord("test-$time", time, 70.0, source = source, externalId = id)
}
