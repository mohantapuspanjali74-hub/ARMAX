package com.promyth74.armax.core.render

import com.promyth74.armax.core.common.AssetCategory
import com.promyth74.armax.core.common.QualityProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MeshPipelineTest {

    private fun repoFile(relPath: String): File {
        val candidates = listOf(File("../$relPath"), File(relPath))
        return candidates.first { it.exists() }
    }

    @Test
    fun `parses real cc0 kenney blasterA and targetA glb binaries`() {
        val blasterBytes = repoFile("assets/models/kenney_blaster_kit/blasterA.glb").readBytes()
        val blaster = GlbParser.parse("blasterA", blasterBytes)
        assertEquals("GLB", blaster.format)
        assertEquals(4, blaster.primitives.size)
        assertTrue(blaster.triangleCount > 50)
        assertTrue(blaster.vertexCount > 50)
        assertTrue(blaster.maxExtent > 0f)
        assertEquals(LodTier.LOD2, blaster.recommendedLod())
        assertTrue(ModelFormatValidator.inspectModelForProfile(blaster, QualityProfile.LOW).isEmpty())

        val targetBytes = repoFile("assets/models/kenney_blaster_kit/targetA.glb").readBytes()
        val target = GlbParser.parse("targetA", targetBytes)
        assertTrue(target.triangleCount > 10)
    }

    @Test
    fun `parses real cc0 quaternius Scope_1 obj and mtl`() {
        val objText = repoFile("assets/models/quaternius_accessories/Scope_1.obj").readText()
        val mtlText = repoFile("assets/models/quaternius_accessories/Scope_1.mtl").readText()
        val scope = ObjParser.parse("Scope_1", objText, mtlText)
        assertEquals("OBJ", scope.format)
        assertTrue(scope.primitives.isNotEmpty())
        assertTrue(scope.triangleCount > 20)
        assertTrue(scope.maxExtent > 0f)
    }

    @Test
    fun `validator blocks executable scripts and accepts supported formats`() {
        val blockedJs = ModelFormatValidator.validateFileName("hack.js", 120)
        assertFalse(blockedJs.accepted)
        assertTrue(blockedJs.errors.any { it.contains("script", ignoreCase = true) })

        val blockedDex = ModelFormatValidator.validateFileName("payload.dex", 120)
        assertFalse(blockedDex.accepted)

        val okGlb = ModelFormatValidator.validateFileName("blaster_custom.glb", 1024)
        assertTrue(okGlb.accepted)
        assertEquals(AssetCategory.MODEL, okGlb.category)

        val okKtx2 = ModelFormatValidator.validateFileName("albedo.ktx2", 4096)
        assertTrue(okKtx2.accepted)
        assertTrue(okKtx2.warnings.isNotEmpty())
    }
}
