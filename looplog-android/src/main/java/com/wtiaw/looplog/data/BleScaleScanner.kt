package com.wtiaw.looplog.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.wtiaw.looplog.workoutcore.body.BleScaleMeasurement
import com.wtiaw.looplog.workoutcore.body.BleScaleParser
import com.wtiaw.looplog.workoutcore.body.ScaleUserProfile
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

sealed interface BleScaleScanResult {
    data class Imported(val measurement: BleScaleMeasurement, val result: ImportBodyResult) : BleScaleScanResult
    data class ScanFailed(val errorCode: Int) : BleScaleScanResult
    data object Unavailable : BleScaleScanResult
    data object BluetoothDisabled : BleScaleScanResult
    data object MissingPermissions : BleScaleScanResult
    data object TimedOut : BleScaleScanResult
}

class BleScaleScanner(
    context: Context,
    private val bodyRepository: BodyRepository = BodyRepository.getInstance(context),
) {
    private val appContext = context.applicationContext

    fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Stops after the first stable measurement, timeout, or cancellation. */
    suspend fun scanAndImport(
        timeoutMs: Long = 15_000,
        profile: ScaleUserProfile? = null,
    ): BleScaleScanResult {
        require(timeoutMs > 0)
        if (!appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            return BleScaleScanResult.Unavailable
        }
        if (!hasPermissions()) return BleScaleScanResult.MissingPermissions

        val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return BleScaleScanResult.Unavailable
        val scan = try {
            withTimeoutOrNull(timeoutMs) { measurements(adapter, profile).first() }
                ?: return BleScaleScanResult.TimedOut
        } catch (error: CancellationException) {
            throw error
        } catch (_: SecurityException) {
            return BleScaleScanResult.MissingPermissions
        } catch (_: IllegalStateException) {
            return BleScaleScanResult.BluetoothDisabled
        }
        return when (scan) {
            is ScanEvent.Measurement -> {
                val record = scan.value.toBodyMetricRecord(UUID.randomUUID().toString())
                BleScaleScanResult.Imported(scan.value, bodyRepository.importRecords(listOf(record)))
            }
            is ScanEvent.Failure -> BleScaleScanResult.ScanFailed(scan.code)
            ScanEvent.Disabled -> BleScaleScanResult.BluetoothDisabled
        }
    }

    @SuppressLint("MissingPermission")
    private fun measurements(adapter: BluetoothAdapter, profile: ScaleUserProfile?) = callbackFlow {
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null || !adapter.isEnabled) {
            trySend(ScanEvent.Disabled)
            close()
            return@callbackFlow
        }
        val zone = ZoneId.systemDefault()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val advertisement = result.scanRecord ?: return
                val receivedAt = System.currentTimeMillis()
                val measurement = serviceIds.firstNotNullOfOrNull { (id, uuid) ->
                    advertisement.getServiceData(uuid)?.let { BleScaleParser.parse(id, it, receivedAt, zone, profile) }
                }
                if (measurement != null) trySend(ScanEvent.Measurement(measurement))
            }

            override fun onScanFailed(errorCode: Int) {
                trySend(ScanEvent.Failure(errorCode))
            }
        }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(null, settings, callback)
        awaitClose {
            try {
                scanner.stopScan(callback)
            } catch (_: SecurityException) {
                // The user can revoke Bluetooth access while the scan is running.
            } catch (_: IllegalStateException) {
                // Turning off Bluetooth already stops the scan.
            }
        }
    }

    private sealed interface ScanEvent {
        data class Measurement(val value: BleScaleMeasurement) : ScanEvent
        data class Failure(val code: Int) : ScanEvent
        data object Disabled : ScanEvent
    }

    companion object {
        private val serviceIds = listOf(
            BleScaleParser.MI_BODY_COMPOSITION_SERVICE_UUID,
            BleScaleParser.WEIGHT_SCALE_SERVICE_UUID,
        ).map { it to ParcelUuid.fromString("0000${it.toString(16)}-0000-1000-8000-00805f9b34fb") }

        fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
}
