package com.promyth74.armax.core.common

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiCustomizationAndHudTest {

    @Test
    fun hudLayoutCoversAll18ControlsAnd4Presets() {
        assertEquals(18, HudControlId.entries.size)
        assertTrue(HudLayoutPreset.entries.size >= 4)

        HudLayoutPreset.entries.forEach { preset ->
            val cfg = HudLayoutConfig.forPreset(preset)
            HudControlId.entries.forEach { id ->
                val pl = cfg.placementOf(id)
                assertTrue("${preset.name}/${id.name} x out of bounds", pl.xNorm in 0.05f..0.95f)
                assertTrue("${preset.name}/${id.name} y out of bounds", pl.yNorm in 0.05f..0.95f)
                assertTrue("${preset.name}/${id.name} scale out of bounds", pl.scale in 0.60f..1.60f)
                assertTrue("${preset.name}/${id.name} opacity out of bounds", pl.opacity in 0.20f..1.00f)
            }
        }
    }

    @Test
    fun hudEditorClampsDragResizeOpacityAndMirrorsLeftHanded() {
        val base = HudLayoutConfig.forPreset(HudLayoutPreset.TACTICAL_2_FINGER)
        val clamped = base.updatePlacement(
            HudControlId.FIRE,
            HudElementPlacement(xNorm = 2.0f, yNorm = -1.0f, scale = 9.0f, opacity = 0.01f),
        )
        val fire = clamped.placementOf(HudControlId.FIRE)
        assertEquals(0.95f, fire.xNorm, 0.001f)
        assertEquals(0.05f, fire.yNorm, 0.001f)
        assertEquals(1.60f, fire.scale, 0.001f)
        assertEquals(0.20f, fire.opacity, 0.001f)

        val lefty = base.withHandedness(HudHandedness.LEFT_HANDED)
        assertEquals(HudHandedness.LEFT_HANDED, lefty.handedness)
        val origFireX = base.placementOf(HudControlId.FIRE).xNorm
        val leftFireX = lefty.placementOf(HudControlId.FIRE).xNorm
        assertEquals(1.0f - origFireX, leftFireX, 0.001f)
        // Compass stays symmetric
        assertEquals(base.placementOf(HudControlId.COMPASS).xNorm, lefty.placementOf(HudControlId.COMPASS).xNorm, 0.001f)

        // JSON round-trip
        val json = Json.encodeToString(lefty)
        val decoded = Json.decodeFromString<HudLayoutConfig>(json)
        assertEquals(lefty.handedness, decoded.handedness)
        assertEquals(leftFireX, decoded.placementOf(HudControlId.FIRE).xNorm, 0.001f)
    }

    @Test
    fun themeAccentFontCrosshairRadarAndProgressionCatalogsAreValid() {
        assertTrue(ArmaxMenuTheme.entries.size >= 5)
        assertTrue(ArmaxAccentColor.entries.size >= 6)
        assertTrue(ArmaxFontPreset.entries.size >= 5)
        assertEquals(5, CrosshairStyle.entries.size)

        val ch = CrosshairConfig(sizeScale = 5f, gapPx = 1f, thicknessPx = 99f, opacity = 0f).clamped()
        assertEquals(1.8f, ch.sizeScale, 0.001f)
        assertEquals(2f, ch.gapPx, 0.001f)
        assertEquals(5.5f, ch.thicknessPx, 0.001f)
        assertEquals(0.25f, ch.opacity, 0.001f)

        val rd = RadarSettings(rangeMeters = 999, opacity = 0.05f).clamped()
        assertEquals(160, rd.rangeMeters)
        assertEquals(0.25f, rd.opacity, 0.001f)

        assertTrue(OperatorCatalog.suits.size >= 6)
        assertTrue(ProgressionCatalog.missions.size >= 7)
        assertEquals(20, ProgressionCatalog.battlePassTiers.size)
        assertFalse(ProgressionCatalog.missions.any { it.target <= 0 })
    }
}
