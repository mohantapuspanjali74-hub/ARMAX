package com.promyth74.armax.core.render

import com.promyth74.armax.core.common.AssetCategory
import com.promyth74.armax.core.common.AssetSecurityValidator
import com.promyth74.armax.core.common.AssetValidationReport
import com.promyth74.armax.core.common.QualityProfile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class LodTier(val label: String, val maxTriangles: Int) {
    LOD0("LOD0 (HIGH)", 30_000),
    LOD1("LOD1 (BALANCED)", 15_000),
    LOD2("LOD2 (LOW)", 6_000),
}

data class MeshMaterial(
    val name: String = "default",
    val r: Float = 0.85f,
    val g: Float = 0.87f,
    val b: Float = 0.92f,
    val a: Float = 1.0f,
    val metallic: Float = 0.1f,
    val roughness: Float = 0.65f,
)

data class MeshPrimitive(
    val name: String,
    val positions: FloatArray, // x, y, z
    val normals: FloatArray,   // nx, ny, nz
    val uvs: FloatArray,       // u, v
    val indices: IntArray,     // triangle indices
    val material: MeshMaterial,
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = indices.size / 3
}

data class Vec3(val x: Float, val y: Float, val z: Float)

data class ParsedModel(
    val name: String,
    val format: String,
    val primitives: List<MeshPrimitive>,
    val boundsMin: Vec3,
    val boundsMax: Vec3,
    val warnings: List<String> = emptyList(),
) {
    val vertexCount: Int get() = primitives.sumOf { it.vertexCount }
    val triangleCount: Int get() = primitives.sumOf { it.triangleCount }
    val center: Vec3
        get() = Vec3(
            (boundsMin.x + boundsMax.x) * 0.5f,
            (boundsMin.y + boundsMax.y) * 0.5f,
            (boundsMin.z + boundsMax.z) * 0.5f,
        )
    val maxExtent: Float
        get() = max(boundsMax.x - boundsMin.x, max(boundsMax.y - boundsMin.y, boundsMax.z - boundsMin.z))
            .coerceAtLeast(0.001f)

    fun recommendedLod(): LodTier = when {
        triangleCount <= LodTier.LOD2.maxTriangles -> LodTier.LOD2
        triangleCount <= LodTier.LOD1.maxTriangles -> LodTier.LOD1
        else -> LodTier.LOD0
    }
}

/**
 * Security & quality gate for bundled and SAF-imported assets.
 * Delegates extension/script blocking to [AssetSecurityValidator] in :core-common.
 */
object ModelFormatValidator {
    val blockedExecutableExtensions: Set<String> get() = AssetSecurityValidator.blockedExecutableExtensions

    fun validateFileName(fileName: String, sizeBytes: Long, maxBytes: Long = 25L * 1024L * 1024L): AssetValidationReport =
        AssetSecurityValidator.validateFileName(fileName, sizeBytes, maxBytes)

    fun inspectModelForProfile(model: ParsedModel, profile: QualityProfile): List<String> = buildList {
        val budget = when (profile) {
            QualityProfile.LOW -> LodTier.LOD2.maxTriangles
            QualityProfile.BALANCED -> LodTier.LOD1.maxTriangles
            QualityProfile.HIGH -> LodTier.LOD0.maxTriangles
        }
        if (model.triangleCount > budget) {
            add("Model '${model.name}' has ${model.triangleCount} tris (exceeds ${profile.label} budget of $budget; decimate/retopo in Blender/Meshy).")
        }
        if (model.vertexCount == 0) add("Model contains zero vertices.")
        if (model.primitives.any { it.normals.isEmpty() }) add("Missing normals detected; flat normals synthesized.")
        addAll(model.warnings)
    }
}

/**
 * Real glTF 2.0 binary (.glb) parser optimized for Kenney Blaster Kit, Quaternius, and processed Meshy exports.
 */
object GlbParser {
    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"
    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun parse(name: String, bytes: ByteArray): ParsedModel {
        require(bytes.size >= 20) { "GLB file too small ($name)" }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        require(magic == GLB_MAGIC) { "Invalid GLB magic header in $name" }
        val version = buf.int
        require(version == 2) { "Unsupported glTF version $version (expected 2)" }
        buf.int // total length

        var jsonText: String? = null
        var binBytes: ByteArray? = null
        while (buf.remaining() >= 8) {
            val chunkLen = buf.int
            val chunkType = buf.int
            if (chunkLen < 0 || chunkLen > buf.remaining()) break
            val chunkData = ByteArray(chunkLen)
            buf.get(chunkData)
            when (chunkType) {
                CHUNK_JSON -> jsonText = String(chunkData, Charsets.UTF_8)
                CHUNK_BIN -> binBytes = chunkData
            }
        }
        requireNotNull(jsonText) { "GLB missing JSON chunk ($name)" }
        val bin = binBytes ?: ByteArray(0)
        return parseGltfJson(name, "GLB", jsonText, bin)
    }

    fun parseGltfJson(name: String, formatLabel: String, jsonText: String, binBytes: ByteArray): ParsedModel {
        val root = jsonParser.parseToJsonElement(jsonText).jsonObject
        val bufferViews = root["bufferViews"]?.jsonArray ?: JsonArray(emptyList())
        val accessors = root["accessors"]?.jsonArray ?: JsonArray(emptyList())
        val materialsJson = root["materials"]?.jsonArray ?: JsonArray(emptyList())
        val meshesJson = root["meshes"]?.jsonArray ?: JsonArray(emptyList())
        val warnings = mutableListOf<String>()

        val binBuf = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN)
        val parsedMaterials = materialsJson.map { elem ->
            val obj = elem.jsonObject
            val matName = obj["name"]?.jsonPrimitive?.content ?: "mat"
            val pbr = obj["pbrMetallicRoughness"]?.jsonObject
            val baseColor = pbr?.get("baseColorFactor")?.jsonArray
            val r = baseColor?.getOrNull(0)?.jsonPrimitive?.floatOrNull ?: 0.85f
            val g = baseColor?.getOrNull(1)?.jsonPrimitive?.floatOrNull ?: 0.87f
            val b = baseColor?.getOrNull(2)?.jsonPrimitive?.floatOrNull ?: 0.92f
            val a = baseColor?.getOrNull(3)?.jsonPrimitive?.floatOrNull ?: 1.0f
            val metallic = pbr?.get("metallicFactor")?.jsonPrimitive?.floatOrNull ?: 0.1f
            val roughness = pbr?.get("roughnessFactor")?.jsonPrimitive?.floatOrNull ?: 0.65f
            MeshMaterial(matName, r, g, b, a, metallic, roughness)
        }

        val primitives = mutableListOf<MeshPrimitive>()
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (meshElem in meshesJson) {
            val meshObj = meshElem.jsonObject
            val meshName = meshObj["name"]?.jsonPrimitive?.content ?: name
            val prims = meshObj["primitives"]?.jsonArray ?: continue
            for ((pIdx, primElem) in prims.withIndex()) {
                val primObj = primElem.jsonObject
                val attrs = primObj["attributes"]?.jsonObject ?: continue
                val posIdx = attrs["POSITION"]?.jsonPrimitive?.intOrNull ?: continue
                val positions = readFloatAccessor(accessors, bufferViews, binBuf, posIdx, 3)
                if (positions.isEmpty()) continue

                var i = 0
                while (i + 2 < positions.size) {
                    minX = min(minX, positions[i]); maxX = max(maxX, positions[i])
                    minY = min(minY, positions[i + 1]); maxY = max(maxY, positions[i + 1])
                    minZ = min(minZ, positions[i + 2]); maxZ = max(maxZ, positions[i + 2])
                    i += 3
                }

                val indicesIdx = primObj["indices"]?.jsonPrimitive?.intOrNull
                val indices = if (indicesIdx != null) {
                    readIndexAccessor(accessors, bufferViews, binBuf, indicesIdx)
                } else {
                    IntArray(positions.size / 3) { it }
                }

                val normIdx = attrs["NORMAL"]?.jsonPrimitive?.intOrNull
                val normals = if (normIdx != null) {
                    readFloatAccessor(accessors, bufferViews, binBuf, normIdx, 3)
                } else {
                    warnings += "Mesh '$meshName[$pIdx]' missing NORMAL; synthesized flat normals."
                    synthesizeFlatNormals(positions, indices)
                }

                val uvIdx = attrs["TEXCOORD_0"]?.jsonPrimitive?.intOrNull
                val uvs = if (uvIdx != null) {
                    readFloatAccessor(accessors, bufferViews, binBuf, uvIdx, 2)
                } else {
                    FloatArray((positions.size / 3) * 2)
                }

                val matIndex = primObj["material"]?.jsonPrimitive?.intOrNull
                val mat = if (matIndex != null && matIndex in parsedMaterials.indices) {
                    parsedMaterials[matIndex]
                } else {
                    MeshMaterial()
                }

                primitives += MeshPrimitive(
                    name = "$meshName#$pIdx",
                    positions = positions,
                    normals = normals,
                    uvs = uvs,
                    indices = indices,
                    material = mat,
                )
            }
        }

        if (minX.isInfinite()) {
            minX = 0f; minY = 0f; minZ = 0f; maxX = 0f; maxY = 0f; maxZ = 0f
        }
        return ParsedModel(
            name = name,
            format = formatLabel,
            primitives = primitives,
            boundsMin = Vec3(minX, minY, minZ),
            boundsMax = Vec3(maxX, maxY, maxZ),
            warnings = warnings,
        )
    }

    private fun readFloatAccessor(
        accessors: JsonArray,
        bufferViews: JsonArray,
        bin: ByteBuffer,
        accessorIndex: Int,
        components: Int,
    ): FloatArray {
        val acc = accessors.getOrNull(accessorIndex)?.jsonObject ?: return FloatArray(0)
        val bvIndex = acc["bufferView"]?.jsonPrimitive?.intOrNull ?: return FloatArray(0)
        val bv = bufferViews.getOrNull(bvIndex)?.jsonObject ?: return FloatArray(0)
        val count = acc["count"]?.jsonPrimitive?.intOrNull ?: return FloatArray(0)
        val componentType = acc["componentType"]?.jsonPrimitive?.intOrNull ?: 5126
        if (componentType != 5126) return FloatArray(0) // FLOAT

        val bvOffset = bv["byteOffset"]?.jsonPrimitive?.intOrNull ?: 0
        val accOffset = acc["byteOffset"]?.jsonPrimitive?.intOrNull ?: 0
        val stride = bv["byteStride"]?.jsonPrimitive?.intOrNull ?: (components * 4)
        val out = FloatArray(count * components)
        val start = bvOffset + accOffset
        for (i in 0 until count) {
            val base = start + i * stride
            if (base + components * 4 > bin.limit()) break
            for (c in 0 until components) {
                out[i * components + c] = bin.getFloat(base + c * 4)
            }
        }
        return out
    }

    private fun readIndexAccessor(
        accessors: JsonArray,
        bufferViews: JsonArray,
        bin: ByteBuffer,
        accessorIndex: Int,
    ): IntArray {
        val acc = accessors.getOrNull(accessorIndex)?.jsonObject ?: return IntArray(0)
        val bvIndex = acc["bufferView"]?.jsonPrimitive?.intOrNull ?: return IntArray(0)
        val bv = bufferViews.getOrNull(bvIndex)?.jsonObject ?: return IntArray(0)
        val count = acc["count"]?.jsonPrimitive?.intOrNull ?: return IntArray(0)
        val componentType = acc["componentType"]?.jsonPrimitive?.intOrNull ?: 5123

        val bvOffset = bv["byteOffset"]?.jsonPrimitive?.intOrNull ?: 0
        val accOffset = acc["byteOffset"]?.jsonPrimitive?.intOrNull ?: 0
        val start = bvOffset + accOffset
        val out = IntArray(count)
        for (i in 0 until count) {
            out[i] = when (componentType) {
                5121 -> { // UNSIGNED_BYTE
                    val pos = start + i
                    if (pos < bin.limit()) bin.get(pos).toInt() and 0xFF else 0
                }
                5123 -> { // UNSIGNED_SHORT
                    val pos = start + i * 2
                    if (pos + 2 <= bin.limit()) bin.getShort(pos).toInt() and 0xFFFF else 0
                }
                5125 -> { // UNSIGNED_INT
                    val pos = start + i * 4
                    if (pos + 4 <= bin.limit()) bin.getInt(pos) else 0
                }
                else -> 0
            }
        }
        return out
    }
}

/**
 * Real Wavefront .obj + .mtl parser for CC0 Quaternius weapon accessories.
 */
object ObjParser {
    fun parseMtl(mtlText: String): Map<String, MeshMaterial> {
        val result = mutableMapOf<String, MeshMaterial>()
        var currentName: String? = null
        var r = 0.8f; var g = 0.82f; var b = 0.86f; var a = 1.0f

        fun flush() {
            val n = currentName ?: return
            result[n] = MeshMaterial(n, r, g, b, a)
        }

        for (rawLine in mtlText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"))
            when (parts[0]) {
                "newmtl" -> {
                    flush()
                    currentName = parts.getOrNull(1) ?: "mat"
                    r = 0.8f; g = 0.82f; b = 0.86f; a = 1.0f
                }
                "Kd" -> if (parts.size >= 4) {
                    r = parts[1].toFloatOrNull() ?: r
                    g = parts[2].toFloatOrNull() ?: g
                    b = parts[3].toFloatOrNull() ?: b
                }
                "d" -> parts.getOrNull(1)?.toFloatOrNull()?.let { a = it }
            }
        }
        flush()
        return result
    }

    fun parse(name: String, objText: String, mtlText: String? = null): ParsedModel {
        val materials = if (!mtlText.isNullOrBlank()) parseMtl(mtlText) else emptyMap()
        val rawVerts = mutableListOf<Float>()
        val rawNorms = mutableListOf<Float>()
        val rawUvs = mutableListOf<Float>()

        class Bucket(val materialName: String) {
            val pos = mutableListOf<Float>()
            val norm = mutableListOf<Float>()
            val uv = mutableListOf<Float>()
            val idx = mutableListOf<Int>()
        }

        val buckets = linkedMapOf<String, Bucket>()
        var activeMat = "default"

        fun bucket(): Bucket = buckets.getOrPut(activeMat) { Bucket(activeMat) }

        fun parseObjIdx(token: String, size: Int): Int {
            val raw = token.toIntOrNull() ?: return -1
            return if (raw > 0) raw - 1 else size + raw
        }

        for (rawLine in objText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"))
            when (parts[0]) {
                "v" -> if (parts.size >= 4) {
                    rawVerts += parts[1].toFloatOrNull() ?: 0f
                    rawVerts += parts[2].toFloatOrNull() ?: 0f
                    rawVerts += parts[3].toFloatOrNull() ?: 0f
                }
                "vn" -> if (parts.size >= 4) {
                    rawNorms += parts[1].toFloatOrNull() ?: 0f
                    rawNorms += parts[2].toFloatOrNull() ?: 0f
                    rawNorms += parts[3].toFloatOrNull() ?: 0f
                }
                "vt" -> if (parts.size >= 3) {
                    rawUvs += parts[1].toFloatOrNull() ?: 0f
                    rawUvs += parts[2].toFloatOrNull() ?: 0f
                }
                "usemtl" -> activeMat = parts.getOrNull(1) ?: "default"
                "f" -> if (parts.size >= 4) {
                    val b = bucket()
                    val vCount = rawVerts.size / 3
                    val vnCount = rawNorms.size / 3
                    val vtCount = rawUvs.size / 2
                    val startVert = b.pos.size / 3
                    for (fi in 1 until parts.size) {
                        val segs = parts[fi].split("/")
                        val vi = parseObjIdx(segs[0], vCount)
                        if (vi in 0 until vCount) {
                            b.pos += rawVerts[vi * 3]
                            b.pos += rawVerts[vi * 3 + 1]
                            b.pos += rawVerts[vi * 3 + 2]
                        } else {
                            b.pos += 0f; b.pos += 0f; b.pos += 0f
                        }
                        val vti = if (segs.size > 1 && segs[1].isNotEmpty()) parseObjIdx(segs[1], vtCount) else -1
                        if (vti in 0 until vtCount) {
                            b.uv += rawUvs[vti * 2]
                            b.uv += rawUvs[vti * 2 + 1]
                        } else {
                            b.uv += 0f; b.uv += 0f
                        }
                        val vni = if (segs.size > 2 && segs[2].isNotEmpty()) parseObjIdx(segs[2], vnCount) else -1
                        if (vni in 0 until vnCount) {
                            b.norm += rawNorms[vni * 3]
                            b.norm += rawNorms[vni * 3 + 1]
                            b.norm += rawNorms[vni * 3 + 2]
                        } else {
                            b.norm += 0f; b.norm += 0f; b.norm += 1f
                        }
                    }
                    // Fan triangulate polygon faces
                    val faceVerts = parts.size - 1
                    for (k in 1 until faceVerts - 1) {
                        b.idx += startVert
                        b.idx += startVert + k
                        b.idx += startVert + k + 1
                    }
                }
            }
        }

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        val primitives = buckets.values.filter { it.idx.isNotEmpty() }.map { b ->
            val posArr = b.pos.toFloatArray()
            var i = 0
            while (i + 2 < posArr.size) {
                minX = min(minX, posArr[i]); maxX = max(maxX, posArr[i])
                minY = min(minY, posArr[i + 1]); maxY = max(maxY, posArr[i + 1])
                minZ = min(minZ, posArr[i + 2]); maxZ = max(maxZ, posArr[i + 2])
                i += 3
            }
            val mat = materials[b.materialName] ?: MeshMaterial(b.materialName)
            val idxArr = b.idx.toIntArray()
            val normArr = if (rawNorms.isEmpty()) synthesizeFlatNormals(posArr, idxArr) else b.norm.toFloatArray()
            MeshPrimitive("$name:${b.materialName}", posArr, normArr, b.uv.toFloatArray(), idxArr, mat)
        }

        if (minX.isInfinite()) {
            minX = 0f; minY = 0f; minZ = 0f; maxX = 0f; maxY = 0f; maxZ = 0f
        }
        return ParsedModel(name, "OBJ", primitives, Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ))
    }
}

private fun synthesizeFlatNormals(positions: FloatArray, indices: IntArray): FloatArray {
    val normals = FloatArray(positions.size)
    var i = 0
    while (i + 2 < indices.size) {
        val ia = indices[i] * 3
        val ib = indices[i + 1] * 3
        val ic = indices[i + 2] * 3
        if (ia + 2 >= positions.size || ib + 2 >= positions.size || ic + 2 >= positions.size) {
            i += 3
            continue
        }
        val ux = positions[ib] - positions[ia]
        val uy = positions[ib + 1] - positions[ia + 1]
        val uz = positions[ib + 2] - positions[ia + 2]
        val vx = positions[ic] - positions[ia]
        val vy = positions[ic + 1] - positions[ia + 1]
        val vz = positions[ic + 2] - positions[ia + 2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        for (idx in listOf(ia, ib, ic)) {
            normals[idx] = nx; normals[idx + 1] = ny; normals[idx + 2] = nz
        }
        i += 3
    }
    return normals
}
