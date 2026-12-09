package com.wtiaw.looplog.workoutcore.body

import com.opencsv.CSVReaderBuilder
import com.opencsv.RFC4180ParserBuilder
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

object VendorExportParser {
    private val vendors = setOf(
        BodyMetricSource.HUAWEI_EXPORT, BodyMetricSource.XIAOMI_EXPORT, BodyMetricSource.OPPO_EXPORT,
    )
    private val weightHeaders = setOf("weight", "bodyweight", "体重", "體重", "体质量", "體質量", "身体重量")
    private val fatHeaders = setOf("bodyfat", "bodyfatpct", "bodyfatrate", "bodyfatpercentage", "fatrate", "fatpercentage", "体脂", "體脂", "体脂率", "體脂率")
    private val dateHeaders = setOf("timestamp", "datetime", "date", "time", "recordedat", "measurementtime", "recordtime", "starttime", "时间", "時間", "日期", "记录时间", "测量时间", "称重时间")
    private val idHeaders = setOf("externalid", "recordid", "dataid", "id", "记录id", "记录编号")
    private val unitHeaders = setOf("weightunit", "bodyweightunit", "unit", "体重单位", "體重單位", "单位", "單位")
    private val numberWithUnit = Regex("""^([+-]?(?:[0-9]+(?:[.,][0-9]+)?|[.,][0-9]+))\s*(.*)$""")
    private val epochNumber = Regex("""[+-]?\d{9,13}""")
    private val compactOffset = Regex("""([+-]\d{2})(\d{2})$""")
    private val offsetSpacing = Regex("""\s+([+-]\d{2}:\d{2}|Z)$""")
    private val localDate = DateTimeFormatter.ofPattern("uuuu-M-d", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)
    private val localDateTime = DateTimeFormatter.ofPattern("uuuu-M-d H:m[:s][.SSS]", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    /**
     * The selected vendor labels records because the same columns appear in several vendors' exports.
     * [zoneId] supplies the time zone for dates without an offset. Unusable rows are skipped.
     * The caller owns [input] and can pass the results to [deduplicateRecords] before saving.
     */
    fun parseCsv(
        input: InputStream,
        source: BodyMetricSource,
        zoneId: ZoneId = ZoneOffset.UTC,
        charset: Charset = Charsets.UTF_8,
        separator: Char = ',',
    ): List<BodyMetricRecord> {
        require(source in vendors) { "Expected a Huawei, Xiaomi or OPPO export source" }
        val parser = RFC4180ParserBuilder().withSeparator(separator).build()
        val reader = CSVReaderBuilder(input.reader(charset)).withCSVParser(parser).withMultilineLimit(1000).build()

        val header = generateSequence { reader.readNext() }
            .mapNotNull(::parseHeader)
            .firstOrNull() ?: return emptyList()
        return generateSequence { reader.readNext() }
            .mapNotNull { parseRow(it, header, source, zoneId) }
            .toList()
    }

    /** Reads CSV entries directly so no files are written or extracted to disk. The caller owns [input]. */
    fun parseZip(
        input: InputStream,
        source: BodyMetricSource,
        zoneId: ZoneId = ZoneOffset.UTC,
        charset: Charset = Charsets.UTF_8,
        separator: Char = ',',
    ): List<BodyMetricRecord> {
        require(source in vendors) { "Expected a Huawei, Xiaomi or OPPO export source" }
        val callerOwnedStream = object : FilterInputStream(input) {
            override fun close() = Unit
        }
        val records = ZipInputStream(callerOwnedStream).use { zip ->
            buildList {
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".csv", ignoreCase = true)) {
                        addAll(parseCsv(zip, source, zoneId, charset, separator))
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return deduplicateRecords(emptyList(), records)
    }

    /**
     * Returns new records in input order. IDs are scoped to the source. When either record lacks an ID,
     * records from the same source in the same minute match. Existing records take precedence.
     */
    fun deduplicateRecords(
        existing: Iterable<BodyMetricRecord>,
        incoming: Iterable<BodyMetricRecord>,
    ): List<BodyMetricRecord> {
        val knownIds = mutableSetOf<Pair<BodyMetricSource, String>>()
        val minutesWithMissingId = mutableMapOf<Pair<BodyMetricSource, Long>, Boolean>()

        fun register(record: BodyMetricRecord, alreadyStored: Boolean): Boolean {
            val minute = record.source to Math.floorDiv(record.recordedAtEpochMs, 60_000L)
            val id = record.externalId?.trim()?.takeIf(String::isNotEmpty)?.let { record.source to it }
            val minuteHasMissingId = minutesWithMissingId[minute]
            val duplicate = if (id == null) {
                minuteHasMissingId != null
            } else {
                id in knownIds || minuteHasMissingId == true
            }
            if (duplicate && !alreadyStored) return false

            minutesWithMissingId[minute] = id == null || minuteHasMissingId == true
            if (id != null) knownIds.add(id)
            return true
        }

        // Index all stored records, including older records that already overlap.
        existing.forEach { register(it, alreadyStored = true) }
        return incoming.filter { register(it, alreadyStored = false) }
    }

    private data class Header(
        val weight: Int,
        val date: Int,
        val fat: Int,
        val id: Int,
        val unit: Int,
        val weightUnit: WeightUnit?,
    )

    private enum class WeightUnit(val suffixes: Set<String>, val kgFactor: Double) {
        KG(setOf("kilograms", "kilogram", "公斤", "千克", "kg"), 1.0),
        LB(setOf("pounds", "pound", "lbs", "lb", "磅"), KG_PER_POUND),
        JIN(setOf("catty", "jin", "市斤", "斤"), KG_PER_JIN),
    }

    private fun parseHeader(row: Array<String>): Header? {
        val names = row.map(::normalize)
        val date = names.indexOfFirst { it in dateHeaders }
        val weight = names.indexOfFirst { name ->
            name in weightHeaders || WeightUnit.entries.any { unit ->
                unit.suffixes.any { suffix -> name.endsWith(suffix) && name.removeSuffix(suffix) in weightHeaders }
            }
        }
        if (date < 0 || weight < 0) return null
        val unit = WeightUnit.entries.firstOrNull { unit ->
            unit.suffixes.any { suffix -> names[weight].endsWith(suffix) }
        }
        return Header(
            weight = weight,
            date = date,
            fat = names.indexOfFirst { it in fatHeaders },
            id = names.indexOfFirst { it in idHeaders },
            unit = names.indexOfFirst { it in unitHeaders },
            weightUnit = unit,
        )
    }

    private fun parseRow(
        row: Array<String>,
        header: Header,
        source: BodyMetricSource,
        zoneId: ZoneId,
    ): BodyMetricRecord? {
        val date = row.getOrNull(header.date)?.let { parseTimestamp(it, zoneId) } ?: return null
        val rawWeight = row.getOrNull(header.weight)?.let { numberWithUnit.matchEntire(it.trim()) } ?: return null
        val (value, suffix) = rawWeight.destructured
        val weightUnit = suffix.ifBlank { row.getOrNull(header.unit).orEmpty() }
        val unit = if (weightUnit.isBlank()) header.weightUnit ?: WeightUnit.KG else parseWeightUnit(weightUnit) ?: return null
        val kg = value.decimalOrNull()?.times(unit.kgFactor)?.takeIf { it.isFinite() && it > 0 } ?: return null
        val fat = row.getOrNull(header.fat)?.trim()?.trimEnd('%', '％')?.trim()
            ?.decimalOrNull()?.takeIf { it in 0.0..100.0 }
        val externalId = row.getOrNull(header.id)?.trim()?.takeIf(String::isNotEmpty)
        val recordKey = if (externalId == null) "time:$date" else "external:$externalId"
        val id = UUID.nameUUIDFromBytes("${source.name}:$recordKey".toByteArray()).toString()
        return BodyMetricRecord(id, date, kg, fat, source = source, externalId = externalId)
    }

    private fun parseTimestamp(value: String, zoneId: ZoneId): Long? {
        val timestamp = value.trim()
        if (epochNumber.matches(timestamp)) {
            val epoch = timestamp.toLong()
            return if (timestamp.trimStart('+', '-').length <= 10) epoch * 1000 else epoch
        }
        val isoDate = timestamp.replace('/', '-').replace('年', '-').replace('月', '-').replace("日", "").trim()
        val isoDateTime = isoDate.replaceFirst(' ', 'T')
            .replace(compactOffset, "$1:$2")
            .replace(offsetSpacing, "$1")
        parseDate { Instant.parse(isoDateTime).toEpochMilli() }?.let { return it }
        parseDate { LocalDateTime.parse(isoDateTime).atZone(zoneId).toInstant().toEpochMilli() }
            ?.let { return it }
        parseDate { LocalDateTime.parse(isoDate, localDateTime).atZone(zoneId).toInstant().toEpochMilli() }
            ?.let { return it }
        return parseDate { LocalDate.parse(isoDate, localDate).atStartOfDay(zoneId).toInstant().toEpochMilli() }
    }

    private inline fun parseDate(parse: () -> Long): Long? = try {
        parse()
    } catch (_: DateTimeException) {
        null
    }

    private fun parseWeightUnit(value: String): WeightUnit? {
        val normalized = normalize(value)
        return WeightUnit.entries.firstOrNull { normalized in it.suffixes }
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)

    private fun String.decimalOrNull(): Double? = replace(',', '.').toDoubleOrNull()
}
