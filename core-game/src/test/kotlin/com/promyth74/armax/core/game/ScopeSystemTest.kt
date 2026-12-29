package com.promyth74.armax.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ScopeSystemTest {

    @Test
    fun allElevenScopesDefinedWithValidZoomAndSteps() {
        assertEquals(11, ScopeCatalog.definitions.size)
        ScopeTier.entries.forEach { tier ->
            val def = ScopeCatalog.forTier(tier)
            assertEquals(tier, def.tier)
            assertTrue("Zoom must be >= 1x for $tier", def.minZoom >= 1.0f && def.maxZoom >= def.minZoom)
            assertTrue("zoomSteps must not be empty for $tier", def.zoomSteps.isNotEmpty())
            assertTrue("sensitivity scale must be positive for $tier", def.defaultSensitivityScale in 0.08f..1.2f)
        }
        assertTrue(ScopeCatalog.forTier(ScopeTier.SCOPE_6X).isVariableZoom)
        assertTrue(ScopeCatalog.forTier(ScopeTier.SCOPE_8X).isVariableZoom)
        assertTrue(ScopeCatalog.forTier(ScopeTier.SNIPER).isVariableZoom)
        assertTrue(ScopeCatalog.forTier(ScopeTier.CYBER_PULSE).isVariableZoom)
        assertTrue(ScopeCatalog.forTier(ScopeTier.THERMAL_MONO).isVariableZoom)
    }

    @Test
    fun weaponCategoryScopeCompatibilityIsEnforced() {
        // Pistols allow Red Dot / Holo / 2x, reject 4x / 8x / Sniper 10x
        assertTrue(ScopeCatalog.isCompatible(ScopeTier.RED_DOT, WeaponCategory.PISTOL))
        assertTrue(ScopeCatalog.isCompatible(ScopeTier.HOLO, WeaponCategory.PISTOL))
        assertFalse(ScopeCatalog.isCompatible(ScopeTier.SCOPE_4X, WeaponCategory.PISTOL))
        assertFalse(ScopeCatalog.isCompatible(ScopeTier.SCOPE_8X, WeaponCategory.PISTOL))
        assertFalse(ScopeCatalog.isCompatible(ScopeTier.SNIPER, WeaponCategory.PISTOL))

        // Snipers allow 8x and Apex 10x Sniper
        assertTrue(ScopeCatalog.isCompatible(ScopeTier.SCOPE_8X, WeaponCategory.SNIPER))
        assertTrue(ScopeCatalog.isCompatible(ScopeTier.SNIPER, WeaponCategory.SNIPER))

        // Effective stats computation must ignore incompatible optic mount (e.g. 10x on a pistol)
        val illegalBuild = BlasterBuild(
            frameId = "pis_deagle",
            attachments = mapOf(AttachmentSlot.OPTIC to "opt_sniper"),
        )
        val (_, resolvedScope) = WeaponCatalog.computeEffectiveStats(illegalBuild)
        assertEquals(ScopeTier.IRON, resolvedScope)

        val validSniperBuild = BlasterBuild(
            frameId = "sn_awm",
            attachments = mapOf(AttachmentSlot.OPTIC to "opt_sniper"),
        )
        val (_, sniperScope) = WeaponCatalog.computeEffectiveStats(validSniperBuild)
        assertEquals(ScopeTier.SNIPER, sniperScope)
    }

    @Test
    fun zoomFovAndSensitivityCurvesBehaveRealistically() {
        assertEquals(1.0f, ScopeMath.effectiveZoom(8.0f, 0.0f), 1e-4f)
        assertEquals(8.0f, ScopeMath.effectiveZoom(8.0f, 1.0f), 1e-4f)
        val midZoom = ScopeMath.effectiveZoom(5.0f, 0.5f)
        assertTrue("Mid ADS blend should be smoothly between 1x and 5x, got $midZoom", midZoom in 2.5f..3.5f)

        val fov1x = ScopeMath.effectiveFovDeg(66f, 1.0f)
        val fov4x = ScopeMath.effectiveFovDeg(66f, 4.0f)
        val fov10x = ScopeMath.effectiveFovDeg(66f, 10.0f)
        assertTrue(fov1x > fov4x && fov4x > fov10x)

        val sRed = ScopeMath.effectiveTouchSensitivity(1.0f, ScopeCatalog.forTier(ScopeTier.RED_DOT).defaultSensitivityScale, 1.25f, 1.0f)
        val s2x = ScopeMath.effectiveTouchSensitivity(1.0f, ScopeCatalog.forTier(ScopeTier.SCOPE_2X).defaultSensitivityScale, 2.0f, 1.0f)
        val s4x = ScopeMath.effectiveTouchSensitivity(1.0f, ScopeCatalog.forTier(ScopeTier.SCOPE_4X).defaultSensitivityScale, 4.0f, 1.0f)
        val s8x = ScopeMath.effectiveTouchSensitivity(1.0f, ScopeCatalog.forTier(ScopeTier.SCOPE_8X).defaultSensitivityScale, 8.0f, 1.0f)
        assertTrue("Sensitivity curve must strictly slow down at higher zoom: $sRed > $s2x > $s4x > $s8x", sRed > s2x && s2x > s4x && s4x > s8x)

        val gHip = ScopeMath.effectiveGyroSensitivity(1.0f, 0.2f, 8.0f, 0.0f)
        val g8x = ScopeMath.effectiveGyroSensitivity(1.0f, 0.2f, 8.0f, 1.0f)
        assertTrue("Gyro sensitivity should damp significantly at 8x ADS", g8x < gHip * 0.25f)
    }

    @Test
    fun forwardAndInverseCameraCoordinateMappingAreExactInverses() {
        val zooms = listOf(1.0f, 1.25f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f, 10.0f)
        val points = listOf(0.5f to 0.5f, 0.42f to 0.48f, 0.58f to 0.37f, 0.25f to 0.75f)
        for (z in zooms) {
            for ((rx, ry) in points) {
                val (sx, sy) = ScopeMath.rawCameraToScopedScreen(rx, ry, z)
                val (invX, invY) = ScopeMath.scopedScreenToRawCamera(sx, sy, z)
                assertTrue("X inverse mismatch at z=$z: $rx vs $invX", abs(rx - invX) < 1e-4f)
                assertTrue("Y inverse mismatch at z=$z: $ry vs $invY", abs(ry - invY) < 1e-4f)
            }
        }
        // Optical center stays invariant across all zoom levels
        val (cx, cy) = ScopeMath.rawCameraToScopedScreen(0.5f, 0.5f, 10.0f)
        assertEquals(0.5f, cx, 1e-5f)
        assertEquals(0.5f, cy, 1e-5f)
    }
}
