package com.wtiaw.looplog.data

import android.content.Context
import androidx.room.withTransaction
import com.wtiaw.looplog.data.ext.BodyCircumferenceEntity
import com.wtiaw.looplog.data.ext.BodyMetricEntity
import com.wtiaw.looplog.data.ext.LoopLogExtDatabase
import com.wtiaw.looplog.workoutcore.body.BodyCircumferenceRecord
import com.wtiaw.looplog.workoutcore.body.BodyMetricCalculator
import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

data class BodySnapshot(
    val records: List<BodyMetricRecord>,
    val latestWeightKg: Double?,
    val latestBmi: Double?,
    val latestBodyFatPct: Double?,
    val latestLeanMassKg: Double?,
    val targetDiffKg: Double?,
    val latestCircumference: BodyCircumferenceRecord?,
    val previousCircumference: BodyCircumferenceRecord?,
)

data class ImportBodyResult(val importedCount: Int, val skippedCount: Int, val latestHeightCm: Double? = null)

class BodyRepository internal constructor(
    private val db: LoopLogExtDatabase,
    private val clock: Clock,
) {
    private val dao = db.trainingAndBody()

    fun observeBodySnapshot(heightCm: Double, targetWeightKg: Double): Flow<BodySnapshot> =
        combine(dao.observeAllMetricsDesc(), dao.observeAllCircumferencesDesc()) { metrics, measurements ->
            val records = metrics.map(BodyMetricEntity::toDomain)
            val latestWeight = records.firstOrNull()?.weightKg
            BodySnapshot(
                records = records,
                latestWeightKg = latestWeight,
                latestBmi = BodyMetricCalculator.calculateBmi(latestWeight, heightCm),
                latestBodyFatPct = records.firstNotNullOfOrNull(BodyMetricRecord::bodyFatPct),
                latestLeanMassKg = records.firstNotNullOfOrNull(BodyMetricRecord::leanMassKg),
                targetDiffKg = targetWeightKg.takeIf { it.isFinite() && it > 0 }?.let { latestWeight?.minus(it) },
                latestCircumference = measurements.firstOrNull()?.toDomain(),
                previousCircumference = measurements.getOrNull(1)?.toDomain(),
            )
        }.distinctUntilChanged()

    suspend fun saveManualMetric(
        weightKg: Double,
        bodyFatPct: Double?,
        date: LocalDate = LocalDate.now(clock),
    ) {
        require(weightKg.isFinite() && weightKg > 0)
        require(bodyFatPct == null || bodyFatPct in 0.0..100.0)
        val now = ZonedDateTime.now(clock)
        val measurementTime = if (date == now.toLocalDate()) now else date.atTime(now.toLocalTime()).atZone(clock.zone)
        val recordedAt = measurementTime.toInstant().toEpochMilli()
        val record = BodyMetricRecord(newId(), recordedAt, weightKg, bodyFatPct)
        dao.upsertMetric(record.toEntity(clock.zone))
    }

    suspend fun updateMetric(id: String, weightKg: Double, bodyFatPct: Double?) = db.withTransaction {
        require(weightKg.isFinite() && weightKg > 0)
        require(bodyFatPct == null || bodyFatPct in 0.0..100.0)
        val existing = dao.allMetricsDesc().firstOrNull { it.id == id } ?: return@withTransaction
        val updated = existing.copy(
            weightKg = weightKg,
            bodyFatPct = bodyFatPct,
            leanMassKg = BodyMetricCalculator.calculateLeanMassKg(weightKg, bodyFatPct),
        )
        dao.upsertMetric(updated)
    }

    suspend fun deleteMetric(id: String) = dao.deleteMetricById(id)

    suspend fun saveCircumference(
        waistCm: Double?,
        chestCm: Double?,
        armCm: Double?,
        thighCm: Double?,
        date: LocalDate = LocalDate.now(clock),
    ) {
        val values = listOfNotNull(waistCm, chestCm, armCm, thighCm)
        require(values.isNotEmpty() && values.all { it.isFinite() && it > 0 })
        dao.upsertCircumference(BodyCircumferenceEntity(newId(), date.toString(), waistCm, chestCm, armCm, thighCm))
    }

    suspend fun importRecords(records: List<BodyMetricRecord>): ImportBodyResult = db.withTransaction {
        val existing = dao.allMetricsDesc().map(BodyMetricEntity::toDomain)
        val fresh = newBodyRecords(existing, records)
        if (fresh.isNotEmpty()) dao.upsertMetrics(fresh.map { it.toEntity(clock.zone) })
        ImportBodyResult(importedCount = fresh.size, skippedCount = records.size - fresh.size)
    }

    suspend fun importVendorExportFile(file: File, fileName: String): ImportBodyResult =
        importVendorExport(file, fileName, null)

    suspend fun importVendorExportFile(file: File, fileName: String, source: BodyMetricSource): ImportBodyResult =
        importVendorExport(file, fileName, source)

    private suspend fun importVendorExport(file: File, fileName: String, source: BodyMetricSource?): ImportBodyResult {
        val records = withContext(Dispatchers.IO) { parseVendorExport(file, fileName, clock.zone, source) }
        return importRecords(records)
    }

    private fun newId(): String = UUID.randomUUID().toString()

    companion object {
        @Volatile
        private var instance: BodyRepository? = null

        fun getInstance(context: Context): BodyRepository = instance ?: synchronized(this) {
            instance ?: BodyRepository(LoopLogExtDatabase.getInstance(context), Clock.systemDefaultZone())
                .also { instance = it }
        }
    }
}

internal fun BodyMetricEntity.toDomain(): BodyMetricRecord =
    BodyMetricRecord(id, recordedAtMs, weightKg, bodyFatPct, leanMassKg, skeletalMuscleKg, source, externalId)

private fun BodyMetricRecord.toEntity(zoneId: ZoneId) = BodyMetricEntity(
    id, Instant.ofEpochMilli(recordedAtEpochMs).atZone(zoneId).toLocalDate().toString(),
    recordedAtEpochMs, weightKg, bodyFatPct, reportedLeanMassKg, skeletalMuscleKg, source, externalId,
)

private fun BodyCircumferenceEntity.toDomain() =
    BodyCircumferenceRecord(id, LocalDate.parse(dateIso), waistCm, chestCm, armCm, thighCm)
