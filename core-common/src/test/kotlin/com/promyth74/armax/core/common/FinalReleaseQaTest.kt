package com.promyth74.armax.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prompt 15 Release Integration & QA sanity checks across ARMAX v1.0.0.
 */
class FinalReleaseQaTest {

    @Test
    fun `release identity matches v1_0_0 and PRO_MYTH_74 branding`() {
        assertEquals("ARMAX", ArmaxIdentity.APP_NAME)
        assertEquals("PRO.MYTH.74", ArmaxIdentity.DEVELOPER)
        assertEquals("com.promyth74.armax", ArmaxIdentity.APPLICATION_ID)
        assertEquals("1.0.0", ArmaxIdentity.VERSION_NAME)
        assertEquals(15, ArmaxIdentity.VERSION_CODE)
        assertEquals(50741, ArmaxIdentity.LAN_TCP_CONTROL_PORT)
        assertEquals(50742, ArmaxIdentity.LAN_UDP_STATE_PORT)
        assertEquals(50743, ArmaxIdentity.LAN_UDP_DISCOVERY_PORT)
    }

    @Test
    fun `all 7 game modes, 3 quality profiles, and AR modes remain intact`() {
        assertEquals(7, GameMode.entries.size)
        assertEquals(3, QualityProfile.entries.size)
        assertTrue(QualityProfile.LOW.targetFps <= QualityProfile.BALANCED.targetFps)
        assertTrue(QualityProfile.BALANCED.targetFps <= QualityProfile.HIGH.targetFps)
        assertEquals(3, ArMode.entries.size)
    }

    @Test
    fun `cross-module audio, haptics, economy, and customization catalogs are populated`() {
        assertEquals(5, MusicSlot.entries.size)
        assertEquals(18, AudioEventSlot.entries.size)
        assertEquals(10, HapticEvent.entries.size)
        assertEquals(3, CurrencyType.entries.size)
        assertEquals(20, EconomyCatalog.elitePassTiers.size)
        assertEquals(10, EconomyCatalog.armaxPassTiers.size)
        assertTrue(EconomyCatalog.storeItems.size >= 24)
        assertEquals(4, RewardCrateType.entries.size)
        assertEquals(18, HudControlId.entries.size)
        assertEquals(5, ArmaxMenuTheme.entries.size)
    }
}
