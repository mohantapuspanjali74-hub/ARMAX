package com.promyth74.armax.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraMathTest {

    @Test
    fun `frame throttle gate enforces max Hz and counts drops`() {
        val gate = FrameThrottleGate(maxHz = 10) // 100 ms interval
        assertTrue(gate.shouldProcess(0L))
        assertFalse(gate.shouldProcess(30_000_000L))
        assertFalse(gate.shouldProcess(90_000_000L))
        assertTrue(gate.shouldProcess(100_000_000L))
        assertEquals(2L, gate.acceptedCount)
        assertEquals(2L, gate.droppedCount)
    }

    @Test
    fun `coordinate transform rotates sensor points cleanly`() {
        val (x0, y0) = CoordinateTransform.sensorToDisplay(0.2f, 0.3f, 0)
        assertEquals(0.2f, x0, 0.001f)
        assertEquals(0.3f, y0, 0.001f)

        val (x90, y90) = CoordinateTransform.sensorToDisplay(0.2f, 0.3f, 90)
        assertEquals(0.7f, x90, 0.001f)
        assertEquals(0.2f, y90, 0.001f)

        val (xm, ym) = CoordinateTransform.sensorToDisplay(0.2f, 0.3f, 0, mirrorHorizontal = true)
        assertEquals(0.8f, xm, 0.001f)
        assertEquals(0.3f, ym, 0.001f)
    }
}
