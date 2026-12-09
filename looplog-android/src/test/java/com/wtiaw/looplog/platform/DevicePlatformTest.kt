package com.wtiaw.looplog.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class DevicePlatformTest {
    @Test fun detectsHarmonyFromBuildExBrandRegardlessOfCase() {
        assertEquals(DeviceOsFamily.HARMONY_OS, detectOsFamily(osBrand = "HaRmOnY"))
    }

    @Test fun detectsHarmonyFromPlatformVersionWithoutHuaweiBrand() {
        for (version in listOf("2.0.0", "3.0.0", "4.0.0")) {
            assertEquals(DeviceOsFamily.HARMONY_OS, detectOsFamily(harmonyVersion = version))
        }
    }

    @Test fun detectsEmuiFromHuaweiManufacturerOrHonorBrand() {
        assertEquals(
            DeviceOsFamily.HARMONY_OS,
            detectOsFamily(manufacturer = "HuAwEi", brand = "other", emuiVersion = "EmotionUI_12.0"),
        )
        assertEquals(
            DeviceOsFamily.HARMONY_OS,
            detectOsFamily(manufacturer = "other", brand = "HONOR", emuiVersion = "EmotionUI_11.0"),
        )
    }

    @Test fun huaweiAndHonorNeedHarmonyOrEmuiEvidence() {
        assertEquals(
            DeviceOsFamily.STANDARD_ANDROID,
            detectOsFamily(manufacturer = "Huawei", brand = "Honor", emuiVersion = " \t"),
        )
    }

    @Test fun emuiVersionAloneDoesNotClassifyAnotherManufacturerAsHuawei() {
        assertEquals(
            DeviceOsFamily.STANDARD_ANDROID,
            detectOsFamily(manufacturer = "Google", emuiVersion = "EmotionUI_11.0"),
        )
    }

    @Test fun harmonyTakesPriorityOverXiaomiSignals() {
        assertEquals(
            DeviceOsFamily.HARMONY_OS,
            detectOsFamily(brand = "Redmi", osBrand = "harmony", miuiVersion = "V14"),
        )
        assertEquals(
            DeviceOsFamily.HARMONY_OS,
            detectOsFamily(manufacturer = "Honor", emuiVersion = "EmotionUI_11.0", hyperOsVersion = "OS1"),
        )
    }

    @Test fun detectsHyperOsAndMiuiVersionPropertiesIndependently() {
        assertEquals(DeviceOsFamily.XIAOMI_HYPER_OS, detectOsFamily(hyperOsVersion = "OS2.0"))
        assertEquals(DeviceOsFamily.XIAOMI_HYPER_OS, detectOsFamily(miuiVersion = "V14"))
    }

    @Test fun detectsXiaomiRedmiAndPocoFromEitherHardwareField() {
        for (name in listOf("XiAoMi", "Redmi", "POCO")) {
            assertEquals(DeviceOsFamily.XIAOMI_HYPER_OS, detectOsFamily(manufacturer = name))
            assertEquals(DeviceOsFamily.XIAOMI_HYPER_OS, detectOsFamily(brand = name))
        }
    }

    @Test fun ignoresMissingAndBlankSignalsOnStandardAndroid() {
        assertEquals(DeviceOsFamily.STANDARD_ANDROID, detectOsFamily())
        assertEquals(
            DeviceOsFamily.STANDARD_ANDROID,
            detectOsFamily(
                manufacturer = "Google",
                brand = "Pixel",
                osBrand = "Android",
                harmonyVersion = "",
                emuiVersion = " ",
                hyperOsVersion = "\t",
                miuiVersion = "\n",
            ),
        )
    }

    @Test fun runtimeDetectionFallsBackSafelyOnJvm() {
        assertEquals(DeviceOsFamily.STANDARD_ANDROID, DevicePlatform.current())
    }

    @Test fun returnsChineseWidgetSectionTitlesForEachPlatform() {
        assertEquals("桌面小卡片（适配鸿蒙桌面）", DevicePlatform.widgetSectionTitle(DeviceOsFamily.HARMONY_OS))
        assertEquals("桌面小卡片（适配小米桌面）", DevicePlatform.widgetSectionTitle(DeviceOsFamily.XIAOMI_HYPER_OS))
        assertEquals("桌面小卡片", DevicePlatform.widgetSectionTitle(DeviceOsFamily.STANDARD_ANDROID))
    }

    @Test fun returnsChinesePinFallbackHintsForEachPlatform() {
        assertEquals(
            "请在鸿蒙桌面双指捏合 → 服务卡片 / 窗口小工具 → 选择 LoopLog",
            DevicePlatform.widgetPinFallbackHint(DeviceOsFamily.HARMONY_OS),
        )
        assertEquals(
            "请在小米桌面双指捏合 → 添加小部件 → 安卓小部件 → 选择 LoopLog",
            DevicePlatform.widgetPinFallbackHint(DeviceOsFamily.XIAOMI_HYPER_OS),
        )
        assertEquals(
            "请在桌面长按空白处 → 添加小部件 → 选择 LoopLog",
            DevicePlatform.widgetPinFallbackHint(DeviceOsFamily.STANDARD_ANDROID),
        )
    }

    @Test fun returnsChineseKeepAliveButtonLabelsForEachPlatform() {
        assertEquals("鸿蒙后台刷新保活设置", DevicePlatform.keepAliveButtonLabel(DeviceOsFamily.HARMONY_OS))
        assertEquals("小米后台刷新保活设置", DevicePlatform.keepAliveButtonLabel(DeviceOsFamily.XIAOMI_HYPER_OS))
        assertEquals("后台刷新与电池设置", DevicePlatform.keepAliveButtonLabel(DeviceOsFamily.STANDARD_ANDROID))
    }
}
