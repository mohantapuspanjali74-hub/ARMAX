package com.promyth74.armax.core.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AngularTargetProjectorTest {

    @Test
    fun `projects front target to center and side target to edge arrow`() {
        val front = AngularTarget("t1", "DRONE-1", bearingDeg = 10f, elevationDeg = 0f)
        val pFront = AngularTargetProjector.project(front, cameraYawDeg = 10f, cameraPitchDeg = 0f)
        assertTrue(pFront.isVisible)
        assertEquals(0.5f, pFront.screenX, 0.01f)
        assertEquals(0.5f, pFront.screenY, 0.01f)
        assertTrue(AngularTargetProjector.isWithinHitReticle(pFront))

        val behind = AngularTarget("t2", "DRONE-2", bearingDeg = 190f, elevationDeg = 0f)
        val pBehind = AngularTargetProjector.project(behind, cameraYawDeg = 10f, cameraPitchDeg = 0f)
        assertFalse(pBehind.isVisible)
        assertFalse(AngularTargetProjector.isWithinHitReticle(pBehind))
        assertEquals(180f, pBehind.angularDistanceDeg, 0.5f)
    }

    @Test
    fun `shortest angle delta wraps correctly across 180 boundary`() {
        assertEquals(20f, AngularTargetProjector.shortestAngleDeltaDeg(-170f, 170f), 0.01f)
        assertEquals(-20f, AngularTargetProjector.shortestAngleDeltaDeg(170f, -170f), 0.01f)
    }
}
