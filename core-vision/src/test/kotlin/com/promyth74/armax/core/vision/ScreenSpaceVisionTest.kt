package com.promyth74.armax.core.vision

import com.promyth74.armax.core.common.TrackingSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class ScreenSpaceVisionTest {

    @Test
    fun `detects low light and motion saliency strictly in 2d screen space`() {
        val tracker = ScreenSpaceLuminanceTracker()
        val w = 32
        val h = 18

        // Frame 1: dark scene
        val dark = ByteBuffer.allocate(w * h)
        repeat(w * h) { dark.put(20.toByte()) }
        dark.flip()
        val f1 = tracker.analyzeYPlane(dark, w, h, w, 1)
        assertTrue(f1.isLowLight)
        assertEquals(TrackingSpace.SCREEN_SPACE_2D, f1.trackingSpace)
        assertFalse(f1.trackingSpace.isMetricWorldSpace)

        // Frame 2: bright quadrant flash in top-right area
        val bright = ByteBuffer.allocate(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                bright.put(if (x >= 24 && y < 6) 240.toByte() else 20.toByte())
            }
        }
        bright.flip()
        val f2 = tracker.analyzeYPlane(bright, w, h, w, 1)
        assertTrue(f2.peakSaliencyScore > 0.5f)
        assertTrue(f2.peakSaliencyNormX > 0.65f)
        assertTrue(f2.peakSaliencyNormY < 0.35f)
    }
}
