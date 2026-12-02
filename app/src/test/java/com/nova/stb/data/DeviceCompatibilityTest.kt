package com.nova.stb.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCompatibilityTest {
    @Test
    fun identifiesJioModelFromDeviceProperties() {
        val info = DeviceInfo(
            manufacturer = "Unknown",
            model = "JMSB200A",
            androidRelease = "11",
            sdk = "30",
            brand = "Jio",
            features = listOf("android.software.leanback")
        )

        val report = DeviceCompatibility.evaluate(info)

        assertEquals("Jio match", report.vendorLabel)
        assertEquals("Android TV / TV-optimized Android", report.platformLabel)
        assertTrue(report.privateDns.contains("prerequisite met"))
    }

    @Test
    fun identifiesAirtelFromPackageHints() {
        val info = DeviceInfo(
            manufacturer = "Generic",
            model = "4K Box",
            androidRelease = "9",
            sdk = "28",
            vendorPackageHints = listOf("com.airtel.tv")
        )

        val report = DeviceCompatibility.evaluate(info)

        assertEquals("Airtel match", report.vendorLabel)
        assertTrue(report.wirelessDebugging.contains("legacy ADB TCP"))
    }

    @Test
    fun doesNotAssumeEveryAndroidDeviceIsATv() {
        val info = DeviceInfo(
            manufacturer = "Motorola",
            model = "Phone",
            androidRelease = "15",
            sdk = "35"
        )

        val report = DeviceCompatibility.evaluate(info)

        assertEquals("Other / not identified", report.vendorLabel)
        assertTrue(report.platformLabel.contains("not confirmed"))
    }

    @Test
    fun recognizesTvBuildCharacteristics() {
        val info = DeviceInfo(
            manufacturer = "Generic",
            model = "Streaming Box",
            androidRelease = "14",
            sdk = "34",
            buildCharacteristics = "tv"
        )

        val report = DeviceCompatibility.evaluate(info)

        assertTrue(report.platformLabel.contains("Android TV"))
        assertTrue(report.wirelessDebugging.contains("Android TV 13+"))
    }
}
