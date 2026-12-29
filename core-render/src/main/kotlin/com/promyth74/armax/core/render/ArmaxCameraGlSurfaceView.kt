package com.promyth74.armax.core.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.BlasterBuild
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Direct OpenGL ES 3.0 zero-copy renderer for CameraX SurfaceTexture (GL_TEXTURE_EXTERNAL_OES)
 * plus optional single-context first-person 3D Kenney/Quaternius blaster overlay.
 * Supports real-time digital scope zoom (uZoom) and dim factor (uDimFactor) with zero CPU frame copy.
 */
class ArmaxCameraGlRenderer(
    private val context: Context,
    private val onSurfaceTextureReady: (SurfaceTexture) -> Unit,
) : GLSurfaceView.Renderer {

    private val quadVertices = floatArrayOf(
        // x, y, u, v
        -1f, -1f, 0f, 0f,
         1f, -1f, 1f, 0f,
        -1f,  1f, 0f, 1f,
         1f,  1f, 1f, 1f,
    )
    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(quadVertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(quadVertices)
        .apply { position(0) }

    private val texMatrix = FloatArray(16)
    private val weaponProjMat = FloatArray(16)
    private val weaponViewMat = FloatArray(16)
    private val weaponVpMat = FloatArray(16)
    private val weaponRootMat = FloatArray(16)
    private val weaponScenePass = ArmaxBlasterScenePass(context)

    private var programId = 0
    private var textureId = 0
    private var uTexMatrixLoc = -1
    private var uDimFactorLoc = -1
    private var uZoomLoc = -1
    private var uScopeBlendLoc = -1
    private var uBlurQualityLoc = -1
    private var uScopeTintLoc = -1
    private var uVignetteStrengthLoc = -1
    private var uCameraTexLoc = -1

    private var surfaceTexture: SurfaceTexture? = null
    @Volatile
    private var frameAvailable = false

    @Volatile
    var scopeZoom: Float = 1.0f

    @Volatile
    var dimFactor: Float = 1.0f

    @Volatile
    var blurQuality: Int = 0 // 0=OFF (LOW/OPPO F11), 1=4-tap (BALANCED), 2=8-tap (HIGH/iQOO Z10x)

    @Volatile
    var vignetteStrength: Float = 0.0f

    @Volatile
    var scopeTintR: Float = 0.0f

    @Volatile
    var scopeTintG: Float = 0.0f

    @Volatile
    var scopeTintB: Float = 0.0f

    @Volatile
    var show3dWeapon: Boolean = true

    @Volatile
    var adsBlend: Float = 0f // 0 = hip, 1 = ADS

    @Volatile
    var recoilKick: Float = 0f

    @Volatile
    var swayRollDeg: Float = 0f

    @Volatile
    var swayPitchDeg: Float = 0f

    @Volatile
    var reloadProgress: Float = 0f // 0..1

    @Volatile
    var switchProgress: Float = 0f // 0..1 (1 = fully lowered)

    private var elapsedSec: Float = 0f
    private var lastFrameMs: Long = 0L

    fun setBlasterBuild(build: BlasterBuild) {
        weaponScenePass.requestBuild(build)
    }

    fun setQualityProfile(profile: QualityProfile) {
        weaponScenePass.qualityProfile = profile
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.04f, 0.05f, 0.06f, 1.0f)

        val vertSrc = ArmaxGlSupport.loadShaderAsset(context, "shaders/camera/camera_oes.vert", FALLBACK_VERT)
        val fragSrc = ArmaxGlSupport.loadShaderAsset(context, "shaders/camera/camera_oes.frag", FALLBACK_FRAG)
        programId = ArmaxGlSupport.linkProgram(vertSrc, fragSrc, "GLES")
        if (programId == 0) {
            ArmaxLogger.e("GLES", "Failed to link camera OES shader program")
            return
        }

        uTexMatrixLoc = GLES30.glGetUniformLocation(programId, "uTexMatrix")
        uDimFactorLoc = GLES30.glGetUniformLocation(programId, "uDimFactor")
        uZoomLoc = GLES30.glGetUniformLocation(programId, "uZoom")
        uScopeBlendLoc = GLES30.glGetUniformLocation(programId, "uScopeBlend")
        uBlurQualityLoc = GLES30.glGetUniformLocation(programId, "uBlurQuality")
        uScopeTintLoc = GLES30.glGetUniformLocation(programId, "uScopeTint")
        uVignetteStrengthLoc = GLES30.glGetUniformLocation(programId, "uVignetteStrength")
        uCameraTexLoc = GLES30.glGetUniformLocation(programId, "uCameraTex")

        val textures = IntArray(1)
        GLES30.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        weaponScenePass.initGl()
        lastFrameMs = System.currentTimeMillis()

        val st = SurfaceTexture(textureId)
        st.setOnFrameAvailableListener { frameAvailable = true }
        surfaceTexture = st
        ArmaxLogger.i("GLES", "OpenGL ES 3.0 camera OES + 3D weapon surface initialized (tex=$textureId)")
        onSurfaceTextureReady(st)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(weaponProjMat, 0, 52f, aspect, 0.05f, 12f)
        Matrix.setLookAtM(weaponViewMat, 0, 0f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        Matrix.multiplyMM(weaponVpMat, 0, weaponProjMat, 0, weaponViewMat, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs).coerceIn(0L, 64L)) / 1000f
        lastFrameMs = now
        elapsedSec += dt

        val st = surfaceTexture ?: return
        if (frameAvailable) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
            }
            frameAvailable = false
        }
        if (programId == 0 || textureId == 0) return

        // Pass 1: Zero-copy CameraX OES background with optical zoom, adaptive blur, tint & vignette
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES30.glUniform1i(uCameraTexLoc, 0)
        GLES30.glUniformMatrix4fv(uTexMatrixLoc, 1, false, texMatrix, 0)
        GLES30.glUniform1f(uDimFactorLoc, dimFactor.coerceIn(0.15f, 1.0f))
        GLES30.glUniform1f(uZoomLoc, scopeZoom.coerceIn(1.0f, 10.0f))
        if (uScopeBlendLoc >= 0) GLES30.glUniform1f(uScopeBlendLoc, adsBlend.coerceIn(0f, 1f))
        if (uBlurQualityLoc >= 0) GLES30.glUniform1i(uBlurQualityLoc, blurQuality.coerceIn(0, 2))
        if (uScopeTintLoc >= 0) GLES30.glUniform3f(uScopeTintLoc, scopeTintR, scopeTintG, scopeTintB)
        if (uVignetteStrengthLoc >= 0) GLES30.glUniform1f(uVignetteStrengthLoc, vignetteStrength.coerceIn(0f, 0.96f))

        vertexBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, vertexBuffer)

        vertexBuffer.position(2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, vertexBuffer)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)

        // Pass 2: First-person 3D weapon (fades out once optic glass fills viewport)
        if (show3dWeapon && adsBlend < 0.72f) {
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            val hipX = 0.62f
            val hipY = -0.46f
            val hipZ = -1.35f
            val t = adsBlend.coerceIn(0f, 1f)
            val swayX = (-swayRollDeg * 0.003f).coerceIn(-0.08f, 0.08f)
            val swayY = (swayPitchDeg * 0.002f).coerceIn(-0.05f, 0.05f)
            val idleBobY = if (weaponScenePass.qualityProfile.enableAnimations) kotlin.math.sin(elapsedSec * 2.2f) * 0.012f else 0f
            val reloadArc = if (reloadProgress > 0f) kotlin.math.sin(reloadProgress * kotlin.math.PI.toFloat()) else 0f
            val switchDrop = switchProgress.coerceIn(0f, 1f) * 0.55f

            val posX = hipX * (1f - t) + swayX
            val posY = hipY * (1f - t) + (-0.28f) * t + swayY + idleBobY - recoilKick * 0.03f - reloadArc * 0.24f - switchDrop
            val posZ = hipZ + recoilKick * 0.14f

            Matrix.setIdentityM(weaponRootMat, 0)
            Matrix.translateM(weaponRootMat, 0, posX, posY, posZ)
            Matrix.rotateM(weaponRootMat, 0, 6f + recoilKick * 12f - switchProgress * 22f, 1f, 0f, 0f)
            Matrix.rotateM(weaponRootMat, 0, -14f * (1f - t), 0f, 1f, 0f)
            Matrix.rotateM(weaponRootMat, 0, (-swayRollDeg * 0.25f).coerceIn(-8f, 8f) - reloadArc * 28f, 0f, 0f, 1f)
            Matrix.scaleM(weaponRootMat, 0, 0.62f, 0.62f, 0.62f)
            weaponScenePass.draw(viewProjMat = weaponVpMat, rootModelMat = weaponRootMat, drawShadow = false, timeSec = elapsedSec)
        }
    }

    fun release() {
        weaponScenePass.release()
        runCatching { surfaceTexture?.release() }
        surfaceTexture = null
        if (textureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
    }

    companion object {
        private const val FALLBACK_VERT = """#version 300 es
precision mediump float;
layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec2 aTexCoord;
uniform mat4 uTexMatrix;
out vec2 vTexCoord;
void main() {
    gl_Position = vec4(aPosition, 0.0, 1.0);
    vTexCoord = (uTexMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
}"""

        private const val FALLBACK_FRAG = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
uniform samplerExternalOES uCameraTex;
uniform float uDimFactor;
uniform float uZoom;
uniform float uScopeBlend;
uniform int uBlurQuality;
uniform vec3 uScopeTint;
uniform float uVignetteStrength;
in vec2 vTexCoord;
out vec4 fragColor;
void main() {
    vec2 centered = clamp((vTexCoord - 0.5) / max(uZoom, 1.0) + 0.5, 0.0, 1.0);
    vec3 color = texture(uCameraTex, centered).rgb;
    float dist = length((vTexCoord - 0.5) * vec2(1.45, 1.0));
    float blend = clamp(uScopeBlend, 0.0, 1.0);
    if (blend > 0.02 && uBlurQuality > 0) {
        float edgeMask = smoothstep(0.32, 0.68, dist) * blend;
        if (edgeMask > 0.01) {
            float r = (0.008 / max(uZoom * 0.45, 1.0)) * edgeMask;
            vec3 b = (
                texture(uCameraTex, clamp(centered + vec2(r, 0.0), 0.0, 1.0)).rgb +
                texture(uCameraTex, clamp(centered - vec2(r, 0.0), 0.0, 1.0)).rgb +
                texture(uCameraTex, clamp(centered + vec2(0.0, r), 0.0, 1.0)).rgb +
                texture(uCameraTex, clamp(centered - vec2(0.0, r), 0.0, 1.0)).rgb
            ) * 0.25;
            color = mix(color, b, edgeMask * 0.72);
        }
    }
    if (blend > 0.02) {
        float innerGlass = (1.0 - smoothstep(0.30, 0.62, dist)) * blend;
        color = color + uScopeTint * innerGlass * 0.55;
    }
    float vig = 1.0 - smoothstep(0.30, 0.78, dist) * clamp(uVignetteStrength, 0.0, 0.96) * blend;
    fragColor = vec4(color * uDimFactor * vig, 1.0);
}"""
    }
}

class ArmaxCameraGlSurfaceView(
    context: Context,
    onSurfaceTextureReady: (SurfaceTexture) -> Unit,
) : GLSurfaceView(context) {
    val arRenderer = ArmaxCameraGlRenderer(context, onSurfaceTextureReady)

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(arRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun releaseRenderer() {
        queueEvent { arRenderer.release() }
    }
}
