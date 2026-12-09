package com.wtiaw.looplog.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

enum class DeviceOsFamily { HARMONY_OS, XIAOMI_HYPER_OS, STANDARD_ANDROID }

internal fun detectOsFamily(
    manufacturer: String? = null,
    brand: String? = null,
    osBrand: String? = null,
    harmonyVersion: String? = null,
    emuiVersion: String? = null,
    hyperOsVersion: String? = null,
    miuiVersion: String? = null,
): DeviceOsFamily {
    val hardwareNames = listOf(manufacturer?.lowercase(), brand?.lowercase())
    val hasHuaweiOrHonorBrand = hardwareNames.any { it == "huawei" || it == "honor" }
    val hasXiaomiBrand = hardwareNames.any { it == "xiaomi" || it == "redmi" || it == "poco" }

    return when {
        osBrand.equals("harmony", ignoreCase = true) || !harmonyVersion.isNullOrBlank() ||
            (hasHuaweiOrHonorBrand && !emuiVersion.isNullOrBlank()) -> DeviceOsFamily.HARMONY_OS
        !hyperOsVersion.isNullOrBlank() || !miuiVersion.isNullOrBlank() || hasXiaomiBrand ->
            DeviceOsFamily.XIAOMI_HYPER_OS
        else -> DeviceOsFamily.STANDARD_ANDROID
    }
}

object DevicePlatform {
    private val currentFamily: DeviceOsFamily by lazy {
        val osBrand = runCatching {
            Class.forName("com.huawei.system.BuildEx").getMethod("getOsBrand").invoke(null) as? String
        }.getOrNull()
        val systemPropertyGetter = runCatching {
            Class.forName("android.os.SystemProperties").getMethod("get", String::class.java)
        }.getOrNull()
        fun systemProperty(key: String): String? = runCatching {
            systemPropertyGetter?.invoke(null, key) as? String
        }.getOrNull()

        detectOsFamily(
            manufacturer = runCatching { Build.MANUFACTURER }.getOrNull(),
            brand = runCatching { Build.BRAND }.getOrNull(),
            osBrand = osBrand,
            harmonyVersion = systemProperty("hw_sc.build.platform.version"),
            emuiVersion = systemProperty("ro.build.version.emui"),
            hyperOsVersion = systemProperty("ro.mi.os.version.name"),
            miuiVersion = systemProperty("ro.miui.ui.version.name"),
        )
    }

    fun current(): DeviceOsFamily = currentFamily

    fun widgetSectionTitle(family: DeviceOsFamily): String = when (family) {
        DeviceOsFamily.HARMONY_OS -> "桌面小卡片（适配鸿蒙桌面）"
        DeviceOsFamily.XIAOMI_HYPER_OS -> "桌面小卡片（适配小米桌面）"
        DeviceOsFamily.STANDARD_ANDROID -> "桌面小卡片"
    }

    fun widgetPinFallbackHint(family: DeviceOsFamily): String = when (family) {
        DeviceOsFamily.HARMONY_OS -> "请在鸿蒙桌面双指捏合 → 服务卡片 / 窗口小工具 → 选择 LoopLog"
        DeviceOsFamily.XIAOMI_HYPER_OS -> "请在小米桌面双指捏合 → 添加小部件 → 安卓小部件 → 选择 LoopLog"
        DeviceOsFamily.STANDARD_ANDROID -> "请在桌面长按空白处 → 添加小部件 → 选择 LoopLog"
    }

    fun keepAliveButtonLabel(family: DeviceOsFamily): String = when (family) {
        DeviceOsFamily.HARMONY_OS -> "鸿蒙后台刷新保活设置"
        DeviceOsFamily.XIAOMI_HYPER_OS -> "小米后台刷新保活设置"
        DeviceOsFamily.STANDARD_ANDROID -> "后台刷新与电池设置"
    }

    fun openBackgroundKeepAliveSettings(context: Context): Boolean {
        val openedVendorSettings = when (current()) {
            DeviceOsFamily.HARMONY_OS -> context.tryOpenVendorSettings(
                "com.huawei.systemmanager",
                "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            ) || context.tryOpenVendorSettings(
                "com.huawei.systemmanager",
                "com.huawei.systemmanager.optimize.process.ProtectActivity",
            )
            DeviceOsFamily.XIAOMI_HYPER_OS -> context.tryOpenVendorSettings(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            )
            DeviceOsFamily.STANDARD_ANDROID -> false
        }

        return openedVendorSettings || context.tryOpenSettings {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        }
    }

    private fun Context.tryOpenVendorSettings(packageName: String, className: String): Boolean = tryOpenSettings {
        Intent().setClassName(packageName, className)
    }

    private inline fun Context.tryOpenSettings(intent: () -> Intent): Boolean = runCatching {
        startActivity(intent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
