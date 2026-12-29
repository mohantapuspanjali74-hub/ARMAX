package com.promyth74.armax.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class XpProgressionTest {
    @Test
    fun `xp progression computes level and fraction cleanly`() {
        assertEquals(1, XpProgression.levelForXp(0))
        assertEquals(0f, XpProgression.progressInLevel(0), 0.001f)
        assertEquals(1, XpProgression.levelForXp(250))
        assertEquals(0.5f, XpProgression.progressInLevel(250), 0.001f)
        assertEquals(2, XpProgression.levelForXp(500))
        assertEquals(0f, XpProgression.progressInLevel(500), 0.001f)
        assertEquals(4, XpProgression.levelForXp(1750))
    }
}
