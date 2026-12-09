package com.wtiaw.looplog.data

import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import java.io.File
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BodyImportTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun csvAndZipDispatchByOriginalFileName() {
        val csv = temp.newFile("download")
        csv.writeText(CSV)
        val zip = temp.newFile("archive")
        ZipOutputStream(zip.outputStream()).use { stream ->
            stream.putNextEntry(ZipEntry("weight.csv"))
            stream.write(CSV.toByteArray())
            stream.closeEntry()
        }

        assertEquals(BodyMetricSource.HUAWEI_EXPORT, parseVendorExport(csv, "Huawei.CSV", ZoneOffset.UTC).single().source)
        assertEquals(BodyMetricSource.XIAOMI_EXPORT, parseVendorExport(zip, "小米.zip", ZoneOffset.UTC).single().source)
        assertEquals(72.4, parseVendorExport(csv, "OPPO.csv", ZoneOffset.UTC).single().weightKg, 0.0)
    }

    @Test fun reimportSkipsStoredAndRepeatedRows() {
        val first = temp.newFile().withCsv("one", "2026-01-01T10:00:00Z")
        val second = temp.newFile().withCsv("two", "2026-01-02T10:00:00Z")
        assertEquals(listOf(second), newBodyRecords(listOf(first), listOf(first, second, second)))
    }

    private fun File.withCsv(externalId: String, timestamp: String) =
        apply { writeText("Record ID,Timestamp,Weight (kg)\n$externalId,$timestamp,72.4") }
            .let { parseVendorExport(it, "Huawei.csv", ZoneOffset.UTC).single() }

    companion object {
        private const val CSV = "Record ID,Timestamp,Weight (kg)\none,2026-01-01T10:00:00Z,72.4"
    }
}
