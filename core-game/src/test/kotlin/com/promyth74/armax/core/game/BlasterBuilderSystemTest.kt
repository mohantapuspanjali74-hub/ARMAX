package com.promyth74.armax.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BlasterBuilderSystemTest {

    @Test
    fun `every modular attachment asset exists inside app assets`() {
        for (att in WeaponCatalog.attachments) {
            val asset = att.modelAsset ?: continue
            val rel = if (asset.startsWith("models/")) asset else "models/attachments/$asset"
            val f = listOf(File("../app/src/main/assets/$rel"), File("app/src/main/assets/$rel"))
                .firstOrNull { it.exists() }
            assertTrue("Missing 3D attachment asset for ${att.id}: $rel", f != null)
        }
    }

    @Test
    fun `compatibility rules filter invalid slots and compareBuilds reports signed deltas`() {
        val stockPistol = BlasterBuild("pis_tactical")
        val moddedPistol = BlasterBuild(
            frameId = "pis_tactical",
            attachments = mapOf(
                AttachmentSlot.OPTIC to "opt_red_dot",
                AttachmentSlot.STOCK to "stk_marksman", // incompatible with pistol!
                AttachmentSlot.CELL to "cell_ext",
            ),
        )
        val (stats, scope) = WeaponCatalog.computeEffectiveStats(moddedPistol)
        assertEquals(ScopeTier.RED_DOT, scope)
        // Extended mag (+12) applied, incompatible stock stability delta NOT applied
        assertEquals(stockPistol.let { WeaponCatalog.computeEffectiveStats(it).first.magCapacity } + 12, stats.magCapacity)
        assertEquals(WeaponCatalog.computeEffectiveStats(stockPistol).first.stabilityRating, stats.stabilityRating, 0.001f)

        val diff = WeaponCatalog.compareBuilds(moddedPistol, stockPistol)
        assertEquals(12, diff.magDelta)
        assertTrue("Extended mag should increase reload time", diff.reloadSecDelta > 0f)
    }

    @Test
    fun `share codec round-trips custom builds and rejects corrupt or incompatible entries`() {
        val custom = BlasterBuild(
            frameId = "ar_04",
            attachments = mapOf(
                AttachmentSlot.BODY to "body_heavy",
                AttachmentSlot.STOCK to "stk_tactical",
                AttachmentSlot.OPTIC to "opt_2x",
                AttachmentSlot.EMITTER to "em_fluted",
                AttachmentSlot.GRIP to "grp_stability",
                AttachmentSlot.LASER to "las_cyan",
                AttachmentSlot.CELL to "cell_drum",
                AttachmentSlot.DECORATIVE to "dec_bayonet",
            ),
            skinId = "ar_04_neon_cyber",
            materialId = WeaponMaterialPreset.CARBON_FIBER.id,
            colorHex = 0xFF2CE6D6L,
            customName = "MYTH SPEC",
        )
        val code = BuildShareCodec.encode(custom, "MYTH SPEC")
        assertTrue(code.startsWith("ARMAX-B1:"))

        val decoded = BuildShareCodec.decode(code).getOrThrow()
        assertEquals(custom.frameId, decoded.frameId)
        assertEquals(custom.attachments, decoded.attachments)
        assertEquals(custom.materialId, decoded.materialId)
        assertEquals(custom.colorHex, decoded.colorHex)
        assertEquals("MYTH SPEC", decoded.customName)

        assertEquals("models/blasterD.glb", WeaponCatalog.resolveBodyAssetPath(decoded))
        assertEquals(WeaponMaterialPreset.CARBON_FIBER, WeaponCatalog.resolveMaterial(decoded))

        val bad = BuildShareCodec.decode("INVALID:abc")
        assertFalse(bad.isSuccess)
    }
}
