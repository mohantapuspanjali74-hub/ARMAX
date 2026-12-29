package com.promyth74.armax.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArBackendResolverTest {

    private fun sampleDevice(arCore: Boolean, hasRotVec: Boolean = true) = DeviceProfile(
        modelName = if (arCore) "iQOO Z10x" else "OPPO F11",
        sdkInt = if (arCore) 35 else 30,
        hasGyroscope = arCore,
        hasRotationVector = hasRotVec,
        hasAccelerometer = true,
        hasMagnetometer = true,
        arCoreAvailable = arCore,
        refreshRateHz = if (arCore) 120 else 60,
    )

    @Test
    fun `auto falls back to universal 3dof when arcore missing and never claims world space`() {
        val resolved = ArBackendResolver.resolve(
            requested = ArMode.AUTO,
            device = sampleDevice(arCore = false),
            arCoreRuntimeReady = false,
        )
        assertEquals(ArMode.UNIVERSAL_AR, resolved.activeMode)
        assertTrue(resolved.fellBackToUniversal)
        assertEquals(TrackingSpace.ANGULAR_3DOF, resolved.capabilities.trackingSpace)
        assertFalse(resolved.capabilities.trackingSpace.isMetricWorldSpace)
        assertFalse(resolved.capabilities.supportsPlaneDetection)
        assertFalse(resolved.capabilities.supportsDepthApi)
    }

    @Test
    fun `enhanced mode activates arcore only when available and healthy`() {
        val ok = ArBackendResolver.resolve(
            requested = ArMode.ENHANCED_ARCORE,
            device = sampleDevice(arCore = true),
            arCoreRuntimeReady = true,
            arCoreFailed = false,
            depthApiSupported = true,
        )
        assertEquals(ArMode.ENHANCED_ARCORE, ok.activeMode)
        assertFalse(ok.fellBackToUniversal)
        assertTrue(ok.capabilities.trackingSpace.isMetricWorldSpace)
        assertTrue(ok.capabilities.supportsDepthApi)

        val failed = ArBackendResolver.resolve(
            requested = ArMode.ENHANCED_ARCORE,
            device = sampleDevice(arCore = true),
            arCoreRuntimeReady = true,
            arCoreFailed = true,
        )
        assertEquals(ArMode.UNIVERSAL_AR, failed.activeMode)
        assertTrue(failed.fellBackToUniversal)
        assertFalse(failed.capabilities.supportsPlaneDetection)
    }
}
