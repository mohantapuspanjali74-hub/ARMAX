package com.promyth74.armax.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyAndFontTest {

    @Test
    fun walletPreventsNegativeBalances() {
        val ok = EconomyValidator.applyDelta(1200, 250, -400, -50)
        assertNotNull(ok)
        assertEquals(800, ok!!.first)
        assertEquals(200, ok.second)

        assertNull("Overdraft credits must fail", EconomyValidator.applyDelta(100, 10, -150, 0))
        assertNull("Overdraft shards must fail", EconomyValidator.applyDelta(100, 10, 0, -25))
    }

    @Test
    fun customFontValidatorAllowsOnlyTtfAndOtf() {
        assertTrue(EconomyValidator.isSafeFontPath("/files/custom_assets/orbitron.ttf"))
        assertTrue(EconomyValidator.isSafeFontPath("/files/custom_assets/rajdhani.OTF"))
        assertFalse(EconomyValidator.isSafeFontPath("/files/custom_assets/evil.js"))
        assertFalse(EconomyValidator.isSafeFontPath("/files/custom_assets/script.sh"))
        assertFalse(EconomyValidator.isSafeFontPath("/files/custom_assets/icon.png"))
        assertFalse(EconomyValidator.isSafeFontPath(""))
    }
}
