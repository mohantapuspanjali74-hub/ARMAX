package com.promyth74.armax.core.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.AttachmentSlot
import com.promyth74.armax.core.game.BlasterBuild
import com.promyth74.armax.core.game.WeaponAnimPhase
import com.promyth74.armax.core.game.WeaponCatalog
import com.promyth74.armax.core.game.WeaponSkin
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.util.concurrent.ConcurrentHashMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ModelTelemetry(
    val weaponName: String,
    val format: String,
    val triangleCount: Int,
    val vertexCount: Int,
    val primitiveCount: Int,
    val lodLabel: String,
    val attachedCount: Int,
    val skinName: String = "",
    val warning: String? = null,
)

/**
 * Shared OpenGL ES 3.0 shader helper & asset-backed model parser cache.
 */
object ArmaxGlSupport {
    private val modelCache = ConcurrentHashMap<String, ParsedModel>()

    fun loadModel(context: Context, assetPath: String): Result<ParsedModel> {
        modelCache[assetPath]?.let { return Result.success(it) }
        return runCatching {
            val lower = assetPath.lowercase()
            val name = assetPath.substringAfterLast('/').substringBeforeLast('.')
            val parsed = when {
                lower.endsWith(".glb") -> {
                    val bytes = context.assets.open(assetPath).use { it.readBytes() }
                    GlbParser.parse(name, bytes)
                }
                lower.endsWith(".gltf") -> {
                    val text = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                    GlbParser.parseGltfJson(name, "GLTF", text, ByteArray(0))
                }
                lower.endsWith(".obj") -> {
                    val objText = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                    val mtlPath = assetPath.substringBeforeLast('.') + ".mtl"
                    val mtlText = runCatching {
                        context.assets.open(mtlPath).bufferedReader().use { it.readText() }
                    }.getOrNull()
                    ObjParser.parse(name, objText, mtlText)
                }
                else -> error("Unsupported runtime model format: $assetPath")
            }
            modelCache[assetPath] = parsed
            parsed
        }.onFailure { err ->
            ArmaxLogger.w("3D", "Failed loading model '$assetPath': ${err.message}")
        }
    }

    fun clearCache() {
        modelCache.clear()
    }

    fun loadShaderAsset(context: Context, assetPath: String, fallback: String): String =
        runCatching { context.assets.open(assetPath).bufferedReader().use { it.readText() } }
            .getOrDefault(fallback)

    fun linkProgram(vertSrc: String, fragSrc: String, tag: String = "GLES"): Int {
        val vert = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc, tag)
        val frag = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc, tag)
        if (vert == 0 || frag == 0) {
            if (vert != 0) GLES30.glDeleteShader(vert)
            if (frag != 0) GLES30.glDeleteShader(frag)
            return 0
        }
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vert)
        GLES30.glAttachShader(prog, frag)
        GLES30.glLinkProgram(prog)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linked, 0)
        GLES30.glDeleteShader(vert)
        GLES30.glDeleteShader(frag)
        if (linked[0] == 0) {
            ArmaxLogger.e(tag, "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
            GLES30.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, source: String, tag: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            ArmaxLogger.e(tag, "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    fun argbToRgb(argb: Long): FloatArray = floatArrayOf(
        ((argb shr 16) and 0xFFL) / 255f,
        ((argb shr 8) and 0xFFL) / 255f,
        (argb and 0xFFL) / 255f,
    )

    const val FALLBACK_LIT_VERT = """#version 300 es
precision mediump float;
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;
uniform mat4 uMvpMatrix;
uniform mat4 uModelMatrix;
out vec3 vWorldNormal;
out vec3 vLocalPos;
out vec2 vTexCoord;
void main() {
    vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
    vLocalPos = aPosition;
    vTexCoord = aTexCoord;
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}"""

    const val FALLBACK_LIT_FRAG = """#version 300 es
precision mediump float;
uniform vec4 uBaseColor;
uniform vec3 uLightDir;
uniform vec3 uRimColor;
uniform float uRimStrength;
uniform vec3 uSkinPrimary;
uniform vec3 uSkinSecondary;
uniform vec3 uSkinAccent;
uniform vec3 uSkinEmissive;
uniform float uSkinBlend;
uniform int uSkinPattern;
uniform float uTime;
in vec3 vWorldNormal;
in vec3 vLocalPos;
in vec2 vTexCoord;
out vec4 fragColor;
void main() {
    vec3 n = normalize(vWorldNormal);
    vec2 p = vLocalPos.xz * 7.5 + vLocalPos.yy * 4.0;
    vec3 skinColor = uSkinPrimary;
    float glow = 0.0;
    if (uSkinPattern == 1) {
        float wave = sin(p.x * 1.4 + sin(p.y * 1.9)) * cos(p.y * 1.2 - p.x * 0.7);
        skinColor = wave > 0.25 ? uSkinSecondary : (wave < -0.35 ? uSkinAccent : uSkinPrimary);
    } else if (uSkinPattern == 2) {
        vec2 g = abs(fract(p * 1.25) - 0.5);
        float edge = max(g.x, g.y);
        skinColor = edge > 0.42 ? uSkinAccent : mix(uSkinPrimary, uSkinSecondary, step(0.28, edge));
        glow = edge > 0.43 ? 0.35 : 0.0;
    } else if (uSkinPattern == 3) {
        float s = fract((p.x + p.y) * 0.55);
        skinColor = s < 0.22 ? uSkinAccent : (s < 0.52 ? uSkinSecondary : uSkinPrimary);
    } else if (uSkinPattern == 4) {
        vec2 c = abs(fract(p * 1.6) - 0.5);
        float line = step(0.44, max(c.x, c.y));
        float pulse = 0.65 + 0.35 * sin(uTime * 3.5 + p.x * 2.0);
        skinColor = mix(uSkinPrimary, uSkinSecondary, line * 0.85);
        glow = line * 0.55 * pulse;
    } else if (uSkinPattern == 5) {
        float vein = abs(sin(p.x * 1.8 + sin(p.y * 2.3 + uTime * 1.1)));
        float hot = smoothstep(0.18, 0.02, vein);
        skinColor = mix(uSkinPrimary, uSkinSecondary, hot);
        glow = hot * 0.75;
    } else if (uSkinPattern == 6) {
        float hueShift = 0.5 + 0.5 * sin(p.x * 1.5 + p.y * 1.2 + uTime * 2.2);
        skinColor = mix(uSkinPrimary, mix(uSkinSecondary, uSkinAccent, hueShift), 0.70);
        glow = 0.28 * hueShift;
    }
    vec3 albedo = mix(uBaseColor.rgb, skinColor, clamp(uSkinBlend, 0.0, 1.0));
    float diff = max(dot(n, normalize(uLightDir)), 0.0);
    vec3 lit = albedo * (0.36 + 0.64 * diff);
    float rim = pow(1.0 - max(n.z, 0.0), 3.0) * uRimStrength;
    fragColor = vec4(lit + uRimColor * rim + uSkinEmissive * glow, uBaseColor.a);
}"""

    const val FALLBACK_LASER_VERT = """#version 300 es
precision mediump float;
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec2 aUv;
uniform mat4 uMvpMatrix;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}"""

    const val FALLBACK_LASER_FRAG = """#version 300 es
precision mediump float;
uniform vec3 uBeamColor;
uniform float uAlpha;
in vec2 vUv;
out vec4 fragColor;
void main() {
    float core = 1.0 - abs(vUv.x * 2.0 - 1.0);
    float intensity = pow(clamp(core, 0.0, 1.0), 2.5);
    float fade = smoothstep(0.0, 0.08, vUv.y) * smoothstep(1.0, 0.72, vUv.y);
    fragColor = vec4(uBeamColor * (0.65 + 0.85 * intensity), intensity * fade * uAlpha);
}"""
}

private class GpuPrimitive(prim: MeshPrimitive) {
    val posVbo: Int
    val normVbo: Int
    val uvVbo: Int
    val ibo: Int
    val indexCount: Int = prim.indices.size
    val material: MeshMaterial = prim.material

    init {
        val bufs = IntArray(4)
        GLES30.glGenBuffers(4, bufs, 0)
        posVbo = bufs[0]
        normVbo = bufs[1]
        uvVbo = bufs[2]
        ibo = bufs[3]

        uploadFloatBuffer(posVbo, prim.positions)
        uploadFloatBuffer(normVbo, prim.normals)
        uploadFloatBuffer(uvVbo, prim.uvs)

        val intBuf: IntBuffer = ByteBuffer.allocateDirect(prim.indices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(prim.indices)
            .apply { position(0) }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, prim.indices.size * 4, intBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun uploadFloatBuffer(vbo: Int, data: FloatArray) {
        val safe = if (data.isEmpty()) floatArrayOf(0f, 0f, 0f) else data
        val fb: FloatBuffer = ByteBuffer.allocateDirect(safe.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(safe)
            .apply { position(0) }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, safe.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun draw() {
        if (indexCount <= 0) return
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, posVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, normVbo)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, uvVbo)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 0, 0)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun release() {
        GLES30.glDeleteBuffers(4, intArrayOf(posVbo, normVbo, uvVbo, ibo), 0)
    }
}

private class GpuModel(val parsed: ParsedModel) {
    val primitives: List<GpuPrimitive> = parsed.primitives.map { GpuPrimitive(it) }
    val center: Vec3 = parsed.center
    val maxExtent: Float = parsed.maxExtent

    fun release() {
        primitives.forEach { it.release() }
    }
}

/**
 * Reusable OpenGL ES 3.0 scene drawer for all 30 Kenney/Quaternius weapons, mounted attachments,
 * procedural weapon skin patterns (zero bitmap bloat), contact shadows, and laser emitter beams.
 */
class ArmaxBlasterScenePass(private val context: Context) {
    private var litProgram = 0
    private var uMvpLoc = -1
    private var uModelLoc = -1
    private var uBaseColorLoc = -1
    private var uLightDirLoc = -1
    private var uRimColorLoc = -1
    private var uRimStrengthLoc = -1
    private var uSkinPrimaryLoc = -1
    private var uSkinSecondaryLoc = -1
    private var uSkinAccentLoc = -1
    private var uSkinEmissiveLoc = -1
    private var uSkinBlendLoc = -1
    private var uSkinPatternLoc = -1
    private var uTimeLoc = -1

    private var laserProgram = 0
    private var uLaserMvpLoc = -1
    private var uLaserColorLoc = -1
    private var uLaserAlphaLoc = -1

    private var weaponGpu: GpuModel? = null
    private var activeSkin: WeaponSkin = WeaponCatalog.weapons.first().defaultSkin
    private var attachmentGpus: MutableList<Pair<AttachmentSlot, GpuModel>> = mutableListOf()
    private var laserColorRgb: FloatArray? = null
    private var loadedBuildKey: String? = null

    private var shadowVbo = 0
    private var shadowVertCount = 0
    private var laserPosVbo = 0
    private var laserUvVbo = 0

    private val modelMat = FloatArray(16)
    private val partMat = FloatArray(16)
    private val mvpMat = FloatArray(16)
    private val tmpMat = FloatArray(16)

    @Volatile
    private var pendingBuild: BlasterBuild? = null

    @Volatile
    var qualityProfile: QualityProfile = QualityProfile.BALANCED

    @Volatile
    var onTelemetry: ((ModelTelemetry) -> Unit)? = null

    fun initGl() {
        val litVert = ArmaxGlSupport.loadShaderAsset(context, "shaders/weapon/armax_lit.vert", ArmaxGlSupport.FALLBACK_LIT_VERT)
        val litFrag = ArmaxGlSupport.loadShaderAsset(context, "shaders/weapon/armax_lit.frag", ArmaxGlSupport.FALLBACK_LIT_FRAG)
        litProgram = ArmaxGlSupport.linkProgram(litVert, litFrag, "GLES3D")
        if (litProgram != 0) {
            uMvpLoc = GLES30.glGetUniformLocation(litProgram, "uMvpMatrix")
            uModelLoc = GLES30.glGetUniformLocation(litProgram, "uModelMatrix")
            uBaseColorLoc = GLES30.glGetUniformLocation(litProgram, "uBaseColor")
            uLightDirLoc = GLES30.glGetUniformLocation(litProgram, "uLightDir")
            uRimColorLoc = GLES30.glGetUniformLocation(litProgram, "uRimColor")
            uRimStrengthLoc = GLES30.glGetUniformLocation(litProgram, "uRimStrength")
            uSkinPrimaryLoc = GLES30.glGetUniformLocation(litProgram, "uSkinPrimary")
            uSkinSecondaryLoc = GLES30.glGetUniformLocation(litProgram, "uSkinSecondary")
            uSkinAccentLoc = GLES30.glGetUniformLocation(litProgram, "uSkinAccent")
            uSkinEmissiveLoc = GLES30.glGetUniformLocation(litProgram, "uSkinEmissive")
            uSkinBlendLoc = GLES30.glGetUniformLocation(litProgram, "uSkinBlend")
            uSkinPatternLoc = GLES30.glGetUniformLocation(litProgram, "uSkinPattern")
            uTimeLoc = GLES30.glGetUniformLocation(litProgram, "uTime")
        }

        val lVert = ArmaxGlSupport.loadShaderAsset(context, "shaders/fx/laser_beam.vert", ArmaxGlSupport.FALLBACK_LASER_VERT)
        val lFrag = ArmaxGlSupport.loadShaderAsset(context, "shaders/fx/laser_beam.frag", ArmaxGlSupport.FALLBACK_LASER_FRAG)
        laserProgram = ArmaxGlSupport.linkProgram(lVert, lFrag, "GLES3D")
        if (laserProgram != 0) {
            uLaserMvpLoc = GLES30.glGetUniformLocation(laserProgram, "uMvpMatrix")
            uLaserColorLoc = GLES30.glGetUniformLocation(laserProgram, "uBeamColor")
            uLaserAlphaLoc = GLES30.glGetUniformLocation(laserProgram, "uAlpha")
        }

        createContactShadowDisc()
        createLaserQuad()
    }

    fun requestBuild(build: BlasterBuild) {
        pendingBuild = build
    }

    private fun syncPendingBuild() {
        val build = pendingBuild ?: return
        val resolvedSkin = WeaponCatalog.resolveSkin(build)
        val key = "${build.frameId}|${resolvedSkin.id}|" + build.attachments.entries.sortedBy { it.key.name }.joinToString(",") { "${it.key}:${it.value}" }
        activeSkin = resolvedSkin
        if (key == loadedBuildKey) {
            pendingBuild = null
            return
        }
        pendingBuild = null
        loadedBuildKey = key

        weaponGpu?.release()
        weaponGpu = null
        attachmentGpus.forEach { it.second.release() }
        attachmentGpus.clear()
        laserColorRgb = null

        val weaponDef = WeaponCatalog.weaponById(build.frameId)
        val loadedFrame = ArmaxGlSupport.loadModel(context, weaponDef.glbAssetPath)
        val frameModel = loadedFrame.getOrNull()
        if (frameModel == null) {
            onTelemetry?.invoke(
                ModelTelemetry(
                    weaponName = weaponDef.name,
                    format = "MISSING",
                    triangleCount = 0,
                    vertexCount = 0,
                    primitiveCount = 0,
                    lodLabel = "FALLBACK",
                    attachedCount = 0,
                    skinName = resolvedSkin.displayName,
                    warning = loadedFrame.exceptionOrNull()?.message ?: "Asset load error",
                ),
            )
            return
        }
        weaponGpu = GpuModel(frameModel)

        var totalTris = frameModel.triangleCount
        var totalVerts = frameModel.vertexCount
        var totalPrims = frameModel.primitives.size
        var attached = 0

        for ((slot, attId) in build.attachments) {
            if (slot !in weaponDef.compatibleSlots) continue
            val att = WeaponCatalog.attachmentById(attId) ?: continue
            val objFile = att.modelAsset
            if (objFile != null) {
                val objPath = "models/attachments/$objFile"
                ArmaxGlSupport.loadModel(context, objPath).getOrNull()?.let { parsedAtt ->
                    attachmentGpus += slot to GpuModel(parsedAtt)
                    totalTris += parsedAtt.triangleCount
                    totalVerts += parsedAtt.vertexCount
                    totalPrims += parsedAtt.primitives.size
                    attached += 1
                }
            }
            if (slot == AttachmentSlot.LASER) {
                laserColorRgb = if (att.id.contains("crimson", ignoreCase = true)) {
                    floatArrayOf(1.0f, 0.23f, 0.28f)
                } else {
                    floatArrayOf(0.17f, 0.90f, 0.84f)
                }
            }
        }

        val warnings = ModelFormatValidator.inspectModelForProfile(frameModel, qualityProfile)
        val lod = when {
            totalTris <= LodTier.LOD2.maxTriangles -> LodTier.LOD2
            totalTris <= LodTier.LOD1.maxTriangles -> LodTier.LOD1
            else -> LodTier.LOD0
        }
        onTelemetry?.invoke(
            ModelTelemetry(
                weaponName = weaponDef.name,
                format = frameModel.format,
                triangleCount = totalTris,
                vertexCount = totalVerts,
                primitiveCount = totalPrims,
                lodLabel = lod.label,
                attachedCount = attached,
                skinName = resolvedSkin.displayName,
                warning = warnings.firstOrNull(),
            ),
        )
    }

    fun draw(
        viewProjMat: FloatArray,
        rootModelMat: FloatArray,
        drawShadow: Boolean = false,
        shadowYOffset: Float = -0.62f,
        timeSec: Float = 0f,
    ) {
        syncPendingBuild()
        val mainGpu = weaponGpu ?: return
        if (litProgram == 0) return

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        val normScale = 1.65f / mainGpu.maxExtent
        Matrix.setIdentityM(tmpMat, 0)
        Matrix.scaleM(tmpMat, 0, normScale, normScale, normScale)
        Matrix.translateM(tmpMat, 0, -mainGpu.center.x, -mainGpu.center.y, -mainGpu.center.z)
        Matrix.multiplyMM(modelMat, 0, rootModelMat, 0, tmpMat, 0)

        val skin = activeSkin
        val pRgb = ArmaxGlSupport.argbToRgb(skin.primaryArgb)
        val sRgb = ArmaxGlSupport.argbToRgb(skin.secondaryArgb)
        val aRgb = ArmaxGlSupport.argbToRgb(skin.accentArgb)
        val eRgb = ArmaxGlSupport.argbToRgb(skin.emissiveArgb)
        val rimScale = when (qualityProfile) {
            QualityProfile.LOW -> 0.0f
            QualityProfile.BALANCED -> 0.45f
            QualityProfile.HIGH -> 0.90f
        }
        val rimStrength = skin.rimStrength * rimScale
        val patternId = if (qualityProfile == QualityProfile.LOW) 0 else skin.pattern.shaderId

        // Soft contact shadow ellipse under turntable weapon
        if (drawShadow && laserProgram != 0 && shadowVbo != 0) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            Matrix.setIdentityM(partMat, 0)
            Matrix.translateM(partMat, 0, 0f, shadowYOffset, 0f)
            Matrix.scaleM(partMat, 0, 1.0f, 1.0f, 0.55f)
            Matrix.multiplyMM(mvpMat, 0, viewProjMat, 0, partMat, 0)
            GLES30.glUseProgram(laserProgram)
            GLES30.glUniformMatrix4fv(uLaserMvpLoc, 1, false, mvpMat, 0)
            GLES30.glUniform3f(uLaserColorLoc, 0.02f, 0.03f, 0.05f)
            GLES30.glUniform1f(uLaserAlphaLoc, 0.55f)
            drawShadowDisc()
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        GLES30.glUseProgram(litProgram)
        GLES30.glUniform3f(uLightDirLoc, 0.45f, 0.75f, 0.55f)
        GLES30.glUniform3f(uRimColorLoc, aRgb[0], aRgb[1], aRgb[2])
        GLES30.glUniform1f(uRimStrengthLoc, rimStrength)
        GLES30.glUniform3f(uSkinPrimaryLoc, pRgb[0], pRgb[1], pRgb[2])
        GLES30.glUniform3f(uSkinSecondaryLoc, sRgb[0], sRgb[1], sRgb[2])
        GLES30.glUniform3f(uSkinAccentLoc, aRgb[0], aRgb[1], aRgb[2])
        GLES30.glUniform3f(uSkinEmissiveLoc, eRgb[0], eRgb[1], eRgb[2])
        GLES30.glUniform1f(uSkinBlendLoc, 0.72f)
        GLES30.glUniform1i(uSkinPatternLoc, patternId)
        GLES30.glUniform1f(uTimeLoc, timeSec)

        renderGpuModel(mainGpu, viewProjMat, modelMat)

        // Mount Quaternius CC0 .obj attachments in normalized weapon space (subtle darker blend)
        GLES30.glUniform1f(uSkinBlendLoc, 0.35f)
        for ((slot, attGpu) in attachmentGpus) {
            val (ox, oy, oz, attScale) = when (slot) {
                AttachmentSlot.OPTIC -> floatArrayOf(0f, 0.28f, -0.05f, 0.32f)
                AttachmentSlot.EMITTER -> floatArrayOf(0f, 0.04f, -0.92f, 0.30f)
                AttachmentSlot.GRIP -> floatArrayOf(0f, -0.22f, -0.28f, 0.28f)
                AttachmentSlot.LASER -> floatArrayOf(0.16f, -0.04f, -0.52f, 0.22f)
                AttachmentSlot.CELL -> floatArrayOf(0f, -0.26f, 0.06f, 0.26f)
            }
            val s = attScale / attGpu.maxExtent
            Matrix.setIdentityM(tmpMat, 0)
            Matrix.translateM(tmpMat, 0, ox, oy, oz)
            Matrix.scaleM(tmpMat, 0, s, s, s)
            Matrix.translateM(tmpMat, 0, -attGpu.center.x, -attGpu.center.y, -attGpu.center.z)
            Matrix.multiplyMM(partMat, 0, rootModelMat, 0, tmpMat, 0)
            renderGpuModel(attGpu, viewProjMat, partMat)
        }

        // Additive laser beam ray when a laser module is mounted
        val laserRgb = laserColorRgb
        if (laserRgb != null && laserProgram != 0 && laserPosVbo != 0) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            Matrix.setIdentityM(tmpMat, 0)
            Matrix.translateM(tmpMat, 0, 0.16f, -0.04f, -0.56f)
            Matrix.multiplyMM(partMat, 0, rootModelMat, 0, tmpMat, 0)
            Matrix.multiplyMM(mvpMat, 0, viewProjMat, 0, partMat, 0)
            GLES30.glUseProgram(laserProgram)
            GLES30.glUniformMatrix4fv(uLaserMvpLoc, 1, false, mvpMat, 0)
            GLES30.glUniform3f(uLaserColorLoc, laserRgb[0], laserRgb[1], laserRgb[2])
            GLES30.glUniform1f(uLaserAlphaLoc, if (qualityProfile == QualityProfile.LOW) 0.45f else 0.85f)
            drawLaserQuad()
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
        }

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
    }

    private fun renderGpuModel(gpu: GpuModel, viewProj: FloatArray, worldMat: FloatArray) {
        Matrix.multiplyMM(mvpMat, 0, viewProj, 0, worldMat, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, worldMat, 0)
        for (prim in gpu.primitives) {
            val m = prim.material
            GLES30.glUniform4f(uBaseColorLoc, m.r, m.g, m.b, m.a)
            prim.draw()
        }
    }

    private fun createContactShadowDisc() {
        val segs = 20
        val verts = FloatArray((segs + 2) * 3)
        val uvs = FloatArray((segs + 2) * 2)
        verts[0] = 0f; verts[1] = 0f; verts[2] = 0f
        uvs[0] = 0.5f; uvs[1] = 0.5f
        for (i in 0..segs) {
            val ang = (i.toFloat() / segs) * (2f * PI.toFloat())
            val vi = (i + 1) * 3
            verts[vi] = cos(ang) * 0.95f
            verts[vi + 1] = 0f
            verts[vi + 2] = sin(ang) * 0.95f
            val ui = (i + 1) * 2
            uvs[ui] = 0.5f + cos(ang) * 0.5f
            uvs[ui + 1] = 0.5f + sin(ang) * 0.5f
        }
        shadowVertCount = segs + 2
        val bufs = IntArray(2)
        GLES30.glGenBuffers(2, bufs, 0)
        shadowVbo = bufs[0]
        val packed = FloatArray(verts.size + uvs.size)
        for (i in 0 until shadowVertCount) {
            packed[i * 5] = verts[i * 3]
            packed[i * 5 + 1] = verts[i * 3 + 1]
            packed[i * 5 + 2] = verts[i * 3 + 2]
            packed[i * 5 + 3] = uvs[i * 2]
            packed[i * 5 + 4] = uvs[i * 2 + 1]
        }
        val fb = ByteBuffer.allocateDirect(packed.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(packed).apply { position(0) }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, shadowVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, packed.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun drawShadowDisc() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, shadowVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 20, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 20, 12)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, shadowVertCount)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun createLaserQuad() {
        val pos = floatArrayOf(
            -0.025f, 0f, 0f,
             0.025f, 0f, 0f,
            -0.015f, 0f, -2.8f,
             0.015f, 0f, -2.8f,
        )
        val uvs = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
        val bufs = IntArray(2)
        GLES30.glGenBuffers(2, bufs, 0)
        laserPosVbo = bufs[0]
        laserUvVbo = bufs[1]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, laserPosVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, pos.size * 4, ByteBuffer.allocateDirect(pos.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(pos).apply { position(0) }, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, laserUvVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, uvs.size * 4, ByteBuffer.allocateDirect(uvs.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(uvs).apply { position(0) }, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun drawLaserQuad() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, laserPosVbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, laserUvVbo)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun release() {
        weaponGpu?.release()
        weaponGpu = null
        attachmentGpus.forEach { it.second.release() }
        attachmentGpus.clear()
        if (litProgram != 0) { GLES30.glDeleteProgram(litProgram); litProgram = 0 }
        if (laserProgram != 0) { GLES30.glDeleteProgram(laserProgram); laserProgram = 0 }
        if (shadowVbo != 0) { GLES30.glDeleteBuffers(1, intArrayOf(shadowVbo), 0); shadowVbo = 0 }
        if (laserPosVbo != 0) { GLES30.glDeleteBuffers(1, intArrayOf(laserPosVbo), 0); laserPosVbo = 0 }
        if (laserUvVbo != 0) { GLES30.glDeleteBuffers(1, intArrayOf(laserUvVbo), 0); laserUvVbo = 0 }
    }
}

/**
 * Interactive OpenGL ES 3.0 turntable preview renderer for Build Your Blaster.
 * Supports drag-to-orbit, live procedural skins, idle bob, test-fire kick, and test-reload roll.
 */
class ArmaxBlaster3dRenderer(
    context: Context,
    private val onTelemetry: (ModelTelemetry) -> Unit,
) : GLSurfaceView.Renderer {
    val scenePass = ArmaxBlasterScenePass(context).also { it.onTelemetry = onTelemetry }

    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val rootMat = FloatArray(16)

    @Volatile
    var orbitYawDeg: Float = 38f

    @Volatile
    var orbitPitchDeg: Float = 14f

    @Volatile
    var autoSpin: Boolean = true

    @Volatile
    private var fireImpulse: Float = 0f

    @Volatile
    private var reloadTimerSec: Float = 0f

    private var elapsedSec = 0f
    private var lastFrameMs = 0L

    fun triggerFireAnim() {
        fireImpulse = 1.0f
    }

    fun triggerReloadAnim() {
        reloadTimerSec = 0.85f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.06f, 0.07f, 0.09f, 1.0f)
        scenePass.initGl()
        lastFrameMs = System.currentTimeMillis()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMat, 0, 38f, aspect, 0.1f, 20f)
        Matrix.setLookAtM(viewMat, 0, 0f, 0.35f, 3.0f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs).coerceIn(0L, 64L)) / 1000f
        lastFrameMs = now
        elapsedSec += dt

        if (autoSpin && scenePass.qualityProfile.enableAnimations) {
            orbitYawDeg = (orbitYawDeg + dt * 24f) % 360f
        }
        if (fireImpulse > 0f) fireImpulse = (fireImpulse - dt * 6.0f).coerceAtLeast(0f)
        if (reloadTimerSec > 0f) reloadTimerSec = (reloadTimerSec - dt).coerceAtLeast(0f)

        val idleBob = if (scenePass.qualityProfile.enableAnimations) sin(elapsedSec * 2.1f) * 0.03f else 0f
        val reloadT = if (reloadTimerSec > 0f) sin((reloadTimerSec / 0.85f) * PI.toFloat()) else 0f

        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, 0f, idleBob - reloadT * 0.18f, fireImpulse * 0.20f)
        Matrix.rotateM(rootMat, 0, orbitPitchDeg.coerceIn(-45f, 55f) + fireImpulse * 12f, 1f, 0f, 0f)
        Matrix.rotateM(rootMat, 0, orbitYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, -reloadT * 28f, 0f, 0f, 1f)
        scenePass.draw(viewProjMat = vpMat, rootModelMat = rootMat, drawShadow = true, shadowYOffset = -0.62f, timeSec = elapsedSec)
    }

    fun release() {
        scenePass.release()
    }
}

/**
 * Compose-embeddable GLES 3.0 Blaster Preview View with drag-to-orbit, live skins & animation preview.
 */
class ArmaxBlaster3dSurfaceView(
    context: Context,
    onTelemetry: (ModelTelemetry) -> Unit,
) : GLSurfaceView(context) {
    val previewRenderer = ArmaxBlaster3dRenderer(context, onTelemetry)
    private var lastX = 0f
    private var lastY = 0f

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(previewRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setBuild(build: BlasterBuild) {
        previewRenderer.scenePass.requestBuild(build)
    }

    fun setQualityProfile(profile: QualityProfile) {
        previewRenderer.scenePass.qualityProfile = profile
        previewRenderer.autoSpin = profile.enableAnimations
    }

    fun triggerFireAnim() {
        previewRenderer.triggerFireAnim()
    }

    fun triggerReloadAnim() {
        previewRenderer.triggerReloadAnim()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                previewRenderer.autoSpin = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                lastX = event.x
                lastY = event.y
                previewRenderer.orbitYawDeg += dx * 0.45f
                previewRenderer.orbitPitchDeg = (previewRenderer.orbitPitchDeg + dy * 0.30f).coerceIn(-45f, 55f)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    fun releaseRenderer() {
        queueEvent { previewRenderer.release() }
    }
}
