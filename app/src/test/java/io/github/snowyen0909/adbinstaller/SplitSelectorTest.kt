package io.github.snowyen0909.adbinstaller

import org.junit.Assert.*
import org.junit.Test

class SplitSelectorTest {
    private val arm = listOf("arm64-v8a", "armeabi-v7a")

    @Test fun picksBestAbiAndDensity() = assertEquals(
        listOf("base.apk", "split_config.arm64_v8a.apk", "split_config.xxhdpi.apk", "split_config.zh.apk"),
        SplitSelector.select(listOf("icon.png", "base.apk", "split_config.arm64_v8a.apk",
            "split_config.armeabi_v7a.apk", "split_config.xhdpi.apk", "split_config.xxhdpi.apk",
            "split_config.zh.apk"), arm, 420))

    @Test fun xapkNamesWork() = assertEquals(
        listOf("com.example.apk", "config.armeabi_v7a.apk"),
        SplitSelector.select(listOf("manifest.json", "com.example.apk", "config.armeabi_v7a.apk", "config.x86.apk"), arm, 480))

    @Test fun featureModulesAreSelectedSeparately() = assertEquals(
        listOf("base.apk", "split_config.arm64_v8a.apk", "split_maps.apk", "split_maps.config.arm64_v8a.apk"),
        SplitSelector.select(listOf("base.apk", "split_config.arm64_v8a.apk", "split_maps.apk",
            "split_maps.config.arm64_v8a.apk", "split_maps.config.x86.apk"), arm, 480))

    @Test fun lowerDensityUsedWhenNothingHigher() = assertEquals(
        listOf("base.apk", "config.hdpi.apk"),
        SplitSelector.select(listOf("base.apk", "config.mdpi.apk", "config.hdpi.apk"), arm, 640))

    @Test fun rejectsWrongCpuAndBundletool() {
        assertThrows(SplitSelector.UnsupportedBundle::class.java) {
            SplitSelector.select(listOf("base.apk", "config.x86.apk"), arm, 480) }
        assertThrows(SplitSelector.UnsupportedBundle::class.java) {
            SplitSelector.select(listOf("toc.pb", "splits/base-master.apk"), arm, 480) }
        assertEquals(listOf("universal.apk"), SplitSelector.select(listOf("toc.pb", "universal.apk"), arm, 480))
    }

    @Test fun parsesPmOutput() {
        assertEquals(1234, Installer.parseSessionId("Success: created install session [1234]"))
        assertNull(Installer.parseSessionId("Failure [12]"))
        assertTrue(Installer.isSuccess("Success: streamed 100 bytes"))
        assertFalse(Installer.isSuccess("Failure [INSTALL_FAILED_VERSION_DOWNGRADE]"))
    }
}
