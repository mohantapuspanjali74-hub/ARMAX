package com.promyth74.armax.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveFoundationTest {

    @Test
    fun `oppo f11 floor profile defaults to balanced or low and falls back safely`() {
        val oppoF11 = DeviceProfile(
            modelName = "OPPO CPH1911",
            sdkInt = 30,
            hasGyroscope = false,
            hasRotationVector = false,
            hasAccelerometer = true,
            hasMagnetometer = true,
            arCoreAvailable = false,
            refreshRateHz = 60,
            memory = MemorySnapshot(totalRamMb = 4096, availableRamMb = 1800, isLowMemory = false),
            gpu = GpuSnapshot(3, 2, true),
            camera = CameraCapabilitySnapshot(hasRearCamera = true, hasFrontCamera = true, hardwareLevelLabel = "LIMITED"),
        )
        assertEquals(QualityProfile.LOW, AdaptiveQualityAdvisor.recommend(oppoF11).profile)
        assertEquals(TrackingSource.IMU_ACCEL_MAG_FALLBACK, oppoF11.preferredTrackingSource())
        assertTrue(oppoF11.capabilityWarnings().any { it.contains("gyroscope", ignoreCase = true) })
        assertTrue(oppoF11.capabilityWarnings().any { it.contains("ARCore", ignoreCase = true) })
    }

    @Test
    fun `iqoo z10x high profile steps down under thermal pressure or low memory`() {
        val iqoo = DeviceProfile(
            modelName = "iQOO Z10x",
            sdkInt = 35,
            hasGyroscope = true,
            hasRotationVector = true,
            arCoreAvailable = true,
            refreshRateHz = 120,
            memory = MemorySnapshot(totalRamMb = 8192, availableRamMb = 4200, isLowMemory = false),
            gpu = GpuSnapshot(3, 2, true),
            camera = CameraCapabilitySnapshot(hasRearCamera = true, hasFrontCamera = true, hardwareLevelLabel = "FULL"),
            thermalState = ThermalStateLevel.NONE,
        )
        val cool = AdaptiveQualityAdvisor.recommend(iqoo, thermalGuardEnabled = true)
        assertEquals(QualityProfile.HIGH, cool.profile)
        assertFalse(cool.throttledByGuard)

        val hot = AdaptiveQualityAdvisor.recommend(
            iqoo.copy(thermalState = ThermalStateLevel.SEVERE),
            requestedOverride = QualityProfile.HIGH,
            thermalGuardEnabled = true,
        )
        assertEquals(QualityProfile.BALANCED, hot.profile)
        assertTrue(hot.throttledByGuard)

        val critical = AdaptiveQualityAdvisor.recommend(
            iqoo.copy(thermalState = ThermalStateLevel.CRITICAL),
            requestedOverride = QualityProfile.HIGH,
            thermalGuardEnabled = true,
        )
        assertEquals(QualityProfile.LOW, critical.profile)
        assertTrue(critical.throttledByGuard)
    }

    @Test
    fun `logger records structured entries in bounded reverse order`() {
        ArmaxLogger.clear()
        ArmaxLogger.i("BOOT", "First")
        ArmaxLogger.w("THERMAL", "Warm")
        val entries = ArmaxLogger.recentEntries(5)
        assertEquals(2, entries.size)
        assertEquals("THERMAL", entries[0].category)
        assertEquals(LogLevel.WARN, entries[0].level)
        assertEquals("BOOT", entries[1].category)
    }
}
