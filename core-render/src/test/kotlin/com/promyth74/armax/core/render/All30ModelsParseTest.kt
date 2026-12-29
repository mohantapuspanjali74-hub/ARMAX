package com.promyth74.armax.core.render

import com.promyth74.armax.core.game.WeaponCatalog
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class All30ModelsParseTest {

    private fun assetFile(relPath: String): File =
        listOf(File("../app/src/main/assets/$relPath"), File("app/src/main/assets/$relPath"))
            .first { it.exists() }

    @Test
    fun `parses every single one of the 30 unique weapon 3D models cleanly`() {
        val weapons = WeaponCatalog.weapons
        assertTrue(weapons.size >= 30)
        for (w in weapons) {
            val file = assetFile(w.glbAssetPath)
            val parsed = when {
                w.glbAssetPath.endsWith(".glb") -> GlbParser.parse(w.id, file.readBytes())
                w.glbAssetPath.endsWith(".obj") -> {
                    val mtlFile = File(file.absolutePath.substringBeforeLast('.') + ".mtl")
                    val mtlText = if (mtlFile.exists()) mtlFile.readText() else null
                    ObjParser.parse(w.id, file.readText(), mtlText)
                }
                else -> error("Unexpected format for ${w.id}: ${w.glbAssetPath}")
            }
            assertTrue("Weapon ${w.id} (${w.glbAssetPath}) parsed zero triangles", parsed.triangleCount > 10)
            assertTrue("Weapon ${w.id} parsed zero vertices", parsed.vertexCount > 10)
            assertTrue("Weapon ${w.id} has empty bounds", parsed.maxExtent > 0f)
        }
    }

    @Test
    fun `parses all unique modular attachment body stock mag and decorative models`() {
        val uniquePaths = WeaponCatalog.attachments.mapNotNull { att ->
            val asset = att.modelAsset ?: return@mapNotNull null
            if (asset.startsWith("models/")) asset else "models/attachments/$asset"
        }.toSet()
        assertTrue(uniquePaths.size >= 15)
        for (rel in uniquePaths) {
            val file = assetFile(rel)
            val parsed = if (rel.endsWith(".glb")) {
                GlbParser.parse(rel, file.readBytes())
            } else {
                val mtl = File(file.absolutePath.substringBeforeLast('.') + ".mtl")
                ObjParser.parse(rel, file.readText(), if (mtl.exists()) mtl.readText() else null)
            }
            assertTrue("Attachment $rel parsed zero triangles", parsed.triangleCount > 4)
        }
    }
}
