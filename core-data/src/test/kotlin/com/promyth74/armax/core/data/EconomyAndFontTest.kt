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
    fun tripleCurrencyAndOverflowGuardsWork() {
        val next = EconomyValidator.applyDelta3(1200, 250, 45, -200, 15, -20)
        assertNotNull(next)
        assertEquals(1000, next!!.arCoins)
        assertEquals(265, next.diamonds)
        assertEquals(25, next.blasterTokens)

        assertNull(EconomyValidator.applyDelta3(100, 10, 5, 0, 0, -10))
        assertNull(EconomyValidator.applyDelta3(EconomyValidator.MAX_BALANCE, 0, 0, 1, 0, 0))
        assertFalse(EconomyValidator.areValidCosts(-10, 0, 0))
        assertFalse(EconomyValidator.areValidCosts(0, 0, 0))
        assertTrue(EconomyValidator.areValidCosts(0, 0, 20))
    }

    @Test
    fun walletChecksumDetectsTamperingOrCorruption() {
        val sum = EconomyValidator.computeWalletChecksum(1200, 250, 45)
        assertTrue(EconomyValidator.verifyWalletChecksum(1200, 250, 45, sum))
        assertFalse(EconomyValidator.verifyWalletChecksum(9999, 250, 45, sum))
        assertFalse(EconomyValidator.verifyWalletChecksum(1200, 999, 45, sum))
        assertTrue(EconomyValidator.verifyWalletChecksum(1200, 250, 45, "")) // legacy row migration grace
    }

    @Test
    fun dailyAndWeeklyBucketKeysAreStableAndFormatted() {
        val fixedMs = 1_767_052_800_000L // 2025-12-30 UTC
        val dayKey = EconomyValidator.dailyBucketKey(fixedMs)
        val weekKey = EconomyValidator.weeklyBucketKey(fixedMs)
        assertTrue(dayKey.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
        assertTrue(weekKey.matches(Regex("\\d{4}-W\\d{2}")))
        assertEquals(dayKey, EconomyValidator.dailyBucketKey(fixedMs))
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
