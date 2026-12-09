package com.wtiaw.looplog.data

import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import com.wtiaw.looplog.workoutcore.body.VendorExportParser
import java.io.File
import java.time.ZoneId
import java.util.Locale

internal fun newBodyRecords(existing: List<BodyMetricRecord>, incoming: List<BodyMetricRecord>): List<BodyMetricRecord> =
    VendorExportParser.deduplicateRecords(existing, incoming)

internal fun parseVendorExport(
    file: File,
    fileName: String,
    zoneId: ZoneId,
    source: BodyMetricSource? = null,
): List<BodyMetricRecord> {
    val name = fileName.lowercase(Locale.ROOT)
    val vendor = source ?: when {
        listOf("huawei", "华为", "華為").any { it in name } -> BodyMetricSource.HUAWEI_EXPORT
        listOf("xiaomi", "小米", "mifit", "mi fit", "zepplife", "zepp life").any { it in name } -> BodyMetricSource.XIAOMI_EXPORT
        listOf("oppo", "heytap").any { it in name } -> BodyMetricSource.OPPO_EXPORT
        else -> throw IllegalArgumentException("请选择导出数据的品牌")
    }
    return file.inputStream().buffered().use { input ->
        when (name.substringAfterLast('.', "")) {
            "zip" -> VendorExportParser.parseZip(input, vendor, zoneId)
            "csv" -> VendorExportParser.parseCsv(input, vendor, zoneId)
            else -> throw IllegalArgumentException("请选择 ZIP 或 CSV 导出文件")
        }
    }
}
