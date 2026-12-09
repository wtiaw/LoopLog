package com.wtiaw.looplog.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.abs
import kotlin.reflect.KClass

class HealthConnectBodyReader(
    context: Context,
    private val bodyRepository: BodyRepository = BodyRepository.getInstance(context),
) {
    private val appContext = context.applicationContext

    fun getSdkStatus(): Int = HealthConnectClient.getSdkStatus(appContext)

    fun createPermissionRequestContract() = PermissionController.createRequestPermissionResultContract()

    fun permissionsToRequest(): Set<String> {
        val client = availableClient() ?: return emptySet()
        return if (
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        ) {
            requiredPermissions + HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
        } else {
            requiredPermissions
        }
    }

    suspend fun getGrantedPermissions(): Set<String> =
        availableClient()?.permissionController?.getGrantedPermissions().orEmpty()

    suspend fun syncLast90Days(): ImportBodyResult {
        val client = checkNotNull(availableClient()) { "Health Connect 当前不可用" }
        val granted = client.permissionController.getGrantedPermissions()
        if (weightPermission !in granted) throw SecurityException("请授权读取体重")

        val now = Instant.now()
        val batch = try {
            readBatch(client, granted, TimeRangeFilter.between(now.minus(90, ChronoUnit.DAYS), now))
        } catch (error: SecurityException) {
            if (HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted) throw error
            readBatch(client, granted, TimeRangeFilter.between(now.minus(30, ChronoUnit.DAYS), now))
        } catch (error: IllegalArgumentException) {
            if (HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted) throw error
            readBatch(client, granted, TimeRangeFilter.between(now.minus(30, ChronoUnit.DAYS), now))
        }
        return bodyRepository.importRecords(batch.records).copy(latestHeightCm = batch.latestHeightCm)
    }

    private fun availableClient(): HealthConnectClient? =
        if (getSdkStatus() == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(appContext) else null

    private suspend fun readBatch(
        client: HealthConnectClient,
        granted: Set<String>,
        range: TimeRangeFilter,
    ): BodyBatch {
        val weights = client.readAll(WeightRecord::class, range)
        val fat = if (fatPermission in granted) client.readAll(BodyFatRecord::class, range) else emptyList()
        val height = if (heightPermission in granted) {
            client.readAll(HeightRecord::class, range).maxByOrNull(HeightRecord::time)?.height?.inMeters?.times(100)
        } else {
            null
        }
        val fatByMinuteAndOrigin = fat.groupBy { it.time.epochSecond / 60 to it.metadata.dataOrigin }
        val records = weights.map { record ->
            val minute = record.time.epochSecond / 60
            val recordedAt = record.time.toEpochMilli()
            val origin = record.metadata.dataOrigin
            val paired = (minute - 1..minute + 1).asSequence()
                .flatMap { fatByMinuteAndOrigin[it to origin].orEmpty().asSequence() }
                .filter { abs(it.time.toEpochMilli() - recordedAt) < 60_000 }
                .minByOrNull { abs(it.time.toEpochMilli() - recordedAt) }
            val externalId = record.metadata.id.takeIf(String::isNotBlank)
            val key = externalId ?: "${origin.packageName}:$recordedAt:${record.weight.inKilograms}"
            BodyMetricRecord(
                id = UUID.nameUUIDFromBytes("health-connect:$key".toByteArray()).toString(),
                recordedAtEpochMs = recordedAt,
                weightKg = record.weight.inKilograms,
                bodyFatPct = paired?.percentage?.value,
                source = BodyMetricSource.HEALTH_CONNECT,
                externalId = externalId,
            )
        }
        return BodyBatch(records, height)
    }

    private suspend fun <T : Record> HealthConnectClient.readAll(type: KClass<T>, range: TimeRangeFilter): List<T> =
        buildList {
            var token: String? = null
            do {
                val response = readRecords(ReadRecordsRequest(type, range, pageToken = token))
                addAll(response.records)
                token = response.pageToken
            } while (!token.isNullOrEmpty())
        }

    private data class BodyBatch(val records: List<BodyMetricRecord>, val latestHeightCm: Double?)

    companion object {
        private val weightPermission = HealthPermission.getReadPermission(WeightRecord::class)
        private val fatPermission = HealthPermission.getReadPermission(BodyFatRecord::class)
        private val heightPermission = HealthPermission.getReadPermission(HeightRecord::class)
        val requiredPermissions: Set<String> = setOf(weightPermission, fatPermission, heightPermission)
    }
}
