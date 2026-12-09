package com.wtiaw.looplog.ui.body

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.BleScaleScanResult
import com.wtiaw.looplog.data.BleScaleScanner
import com.wtiaw.looplog.data.BodyRepository
import com.wtiaw.looplog.data.BodySnapshot
import com.wtiaw.looplog.data.HealthConnectBodyReader
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.workoutcore.body.BodyMetricRecord
import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import com.wtiaw.looplog.workoutcore.body.ScaleSex
import com.wtiaw.looplog.workoutcore.body.ScaleUserProfile
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class BodyViewModel(
    appContext: Context,
    private val bodyRepository: BodyRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val bleScanner = BleScaleScanner(appContext, bodyRepository)
    val healthConnectReader = HealthConnectBodyReader(appContext, bodyRepository)

    private val isBleScanning = MutableStateFlow(false)
    private val bleStatusMessage = MutableStateFlow<String?>(null)
    private val latestSettings = MutableStateFlow(AppUserSettings())
    private var bleScanJob: Job? = null

    private val snapshotFlow = preferencesRepository.settingsFlow.flatMapLatest { settings ->
        latestSettings.value = settings
        bodyRepository.observeBodySnapshot(
            settings.profileHeightCm.toDouble(),
            settings.profileTargetWeightKg.toDouble(),
        )
    }

    val uiState: StateFlow<BodyScreenUiState> = combine(
        snapshotFlow,
        preferencesRepository.settingsFlow,
        isBleScanning,
        bleStatusMessage,
    ) { snapshot, settings, scanning, bleMsg ->
        mapToUiState(
            snapshot = snapshot,
            settings = settings,
            scanning = scanning,
            bleMsg = bleMsg,
            healthConnectAvailable = healthConnectReader.getSdkStatus() == HealthConnectClient.SDK_AVAILABLE,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BodyScreenUiState(
            healthConnectAvailable = healthConnectReader.getSdkStatus() == HealthConnectClient.SDK_AVAILABLE,
        ),
    )

    fun saveManualMetric(weightKg: Double, bodyFatPct: Double?, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { bodyRepository.saveManualMetric(weightKg, bodyFatPct) }
                .onSuccess { onMessage("已记录体重 ${formatOneDecimal(weightKg)} kg") }
                .onFailure { onMessage("保存体测失败：${it.message}") }
        }
    }

    fun updateMetric(id: String, weightKg: Double, bodyFatPct: Double?, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { bodyRepository.updateMetric(id, weightKg, bodyFatPct) }
                .onSuccess { onMessage("已更新体测记录") }
                .onFailure { onMessage("更新体测失败：${it.message}") }
        }
    }

    fun deleteMetric(id: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { bodyRepository.deleteMetric(id) }
                .onSuccess { onMessage("已删除体测记录") }
                .onFailure { onMessage("删除失败：${it.message}") }
        }
    }

    fun saveCircumference(
        waist: Double?,
        chest: Double?,
        arm: Double?,
        thigh: Double?,
        onMessage: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching { bodyRepository.saveCircumference(waist, chest, arm, thigh) }
                .onSuccess { onMessage("已更新身体围度") }
                .onFailure { onMessage("保存围度失败：${it.message}") }
        }
    }

    fun startBleScan(onMessage: (String) -> Unit) {
        bleScanJob?.cancel()
        isBleScanning.value = true
        bleStatusMessage.value = "正在扫描附近小米/华为蓝牙体脂秤，请赤脚上秤..."
        bleScanJob = viewModelScope.launch {
            val profile = ScaleUserProfile(
                heightCm = latestSettings.value.profileHeightCm.toDouble(),
                ageYears = 28,
                sex = ScaleSex.MALE,
            )
            when (val result = bleScanner.scanAndImport(timeoutMs = 20_000L, profile = profile)) {
                is BleScaleScanResult.Imported -> {
                    val kg = formatOneDecimal(result.measurement.weightKg)
                    val fatText = result.measurement.bodyFatPct?.let { " · 体脂 ${formatOneDecimal(it)}%" }.orEmpty()
                    val msg = "已读取蓝牙秤：$kg kg$fatText"
                    bleStatusMessage.value = msg
                    onMessage(msg)
                }
                BleScaleScanResult.MissingPermissions -> {
                    bleStatusMessage.value = "缺少蓝牙扫描权限"
                    onMessage("请先授予附近蓝牙设备权限")
                }
                BleScaleScanResult.BluetoothDisabled -> {
                    bleStatusMessage.value = "请先开启系统蓝牙"
                    onMessage("请先开启手机蓝牙")
                }
                BleScaleScanResult.Unavailable -> {
                    bleStatusMessage.value = "当前设备不支持低功耗蓝牙 (BLE)"
                    onMessage("当前设备不支持蓝牙体脂秤扫描")
                }
                BleScaleScanResult.TimedOut -> {
                    bleStatusMessage.value = "未发现稳定称重广播，可重新上秤再试"
                }
                is BleScaleScanResult.ScanFailed -> {
                    bleStatusMessage.value = "蓝牙扫描失败（错误码 ${result.errorCode}）"
                }
            }
            isBleScanning.value = false
        }
    }

    fun stopBleScan() {
        bleScanJob?.cancel()
        bleScanJob = null
        isBleScanning.value = false
        bleStatusMessage.value = "已停止扫描"
    }

    fun syncHealthConnect(onNeedPermissions: (Set<String>) -> Unit, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            if (healthConnectReader.getSdkStatus() != HealthConnectClient.SDK_AVAILABLE) {
                onMessage("当前系统未安装或未启用 Health Connect")
                return@launch
            }
            val granted = runCatching { healthConnectReader.getGrantedPermissions() }.getOrDefault(emptySet())
            val requested = healthConnectReader.permissionsToRequest()
            if (HealthConnectBodyReader.requiredPermissions.any { it !in granted }) {
                onNeedPermissions(requested)
                return@launch
            }
            runHealthConnectSync(onMessage)
        }
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            if (granted.isEmpty()) {
                onMessage("未获得 Health Connect 读取权限")
                return@launch
            }
            runHealthConnectSync(onMessage)
        }
    }

    private suspend fun runHealthConnectSync(onMessage: (String) -> Unit) {
        runCatching { healthConnectReader.syncLast90Days() }
            .onSuccess { res ->
                res.latestHeightCm?.let { h ->
                    if (h in 100.0..240.0) {
                        preferencesRepository.updateProfile(h.toFloat(), latestSettings.value.profileTargetWeightKg)
                    }
                }
                onMessage("Health Connect 同步完成：新增 ${res.importedCount} 条，跳过重复 ${res.skippedCount} 条")
            }
            .onFailure {
                onMessage("Health Connect 同步失败：${it.message}")
            }
    }

    fun importVendorExportFile(file: File, fileName: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { bodyRepository.importVendorExportFile(file, fileName) }
                .onSuccess { res ->
                    onMessage("导入完成：新增 ${res.importedCount} 条，自动去重 ${res.skippedCount} 条")
                }
                .onFailure {
                    onMessage("导出包解析失败：${it.message}")
                }
        }
    }

    private fun mapToUiState(
        snapshot: BodySnapshot,
        settings: AppUserSettings,
        scanning: Boolean,
        bleMsg: String?,
        healthConnectAvailable: Boolean,
    ): BodyScreenUiState {
        val zone = ZoneId.systemDefault()
        val descPoints = snapshot.records.map { record -> record.toPointUi(zone) }
        val chartPoints = descPoints.take(30).reversed()

        val latestWeight = snapshot.latestWeightKg
        val prevWeight = snapshot.records.getOrNull(1)?.weightKg
        val weightDelta = if (latestWeight != null && prevWeight != null) latestWeight - prevWeight else null

        val fatRecords = snapshot.records.mapNotNull { it.bodyFatPct }
        val bodyFatDelta = if (fatRecords.size >= 2) fatRecords[0] - fatRecords[1] else null

        val circumUi = snapshot.latestCircumference?.let { c ->
            BodyCircumferenceUi(
                waistCm = c.waistCm,
                chestCm = c.chestCm,
                armCm = c.armCm,
                thighCm = c.thighCm,
                updatedLabel = "${c.date.monthValue}/${c.date.dayOfMonth}",
            )
        }

        return BodyScreenUiState(
            latestWeightKg = latestWeight,
            weightDeltaKg = weightDelta,
            latestBmi = snapshot.latestBmi,
            latestBodyFatPct = snapshot.latestBodyFatPct,
            bodyFatDeltaPct = bodyFatDelta,
            latestSourceLabel = snapshot.records.firstOrNull()?.source?.toSourceLabel(),
            latestLeanMassKg = snapshot.latestLeanMassKg,
            targetWeightKg = settings.profileTargetWeightKg.toDouble(),
            chartPoints = chartPoints,
            historyRows = descPoints,
            circumference = circumUi,
            isBleScanning = scanning,
            bleStatusMessage = bleMsg,
            healthConnectAvailable = healthConnectAvailable,
        )
    }

    private fun BodyMetricRecord.toPointUi(zone: ZoneId): BodyMetricPointUi {
        val date = Instant.ofEpochMilli(recordedAtEpochMs).atZone(zone).toLocalDate()
        return BodyMetricPointUi(
            id = id,
            dateLabel = "${date.monthValue}/${date.dayOfMonth}",
            weightKg = weightKg,
            bodyFatPct = bodyFatPct,
            leanMassKg = leanMassKg,
            sourceLabel = source.toSourceLabel(),
        )
    }

    private fun BodyMetricSource.toSourceLabel(): String = when (this) {
        BodyMetricSource.MANUAL -> "手动"
        BodyMetricSource.BLE_SCALE -> "蓝牙秤"
        BodyMetricSource.HEALTH_CONNECT -> "Health Connect"
        BodyMetricSource.HUAWEI_EXPORT -> "华为导入"
        BodyMetricSource.XIAOMI_EXPORT -> "小米导入"
        BodyMetricSource.OPPO_EXPORT -> "OPPO导入"
    }

    class Factory(
        private val appContext: Context,
        private val bodyRepository: BodyRepository,
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BodyViewModel(appContext, bodyRepository, preferencesRepository) as T
    }
}
