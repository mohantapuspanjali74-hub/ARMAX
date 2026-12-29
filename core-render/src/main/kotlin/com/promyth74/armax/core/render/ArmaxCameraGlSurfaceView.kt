package com.promyth74.armax.core.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.promyth74.armax.core.common.ArmaxLogger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Direct OpenGL ES 3.0 zero-copy renderer for CameraX SurfaceTexture (GL_TEXTURE_EXTERNAL_OES).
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
    private var programId = 0
    private var textureId = 0
    private var uTexMatrixLoc = -1
    private var uDimFactorLoc = -1
    private var uZoomLoc = -1
    private var uCameraTexLoc = -1

    private var surfaceTexture: SurfaceTexture? = null
    @Volatile
    private var frameAvailable = false

    @Volatile
    var scopeZoom: Float = 1.0f

    @Volatile
    var dimFactor: Float = 1.0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.04f, 0.05f, 0.06f, 1.0f)

        val vertSrc = loadShader("shaders/camera/camera_oes.vert", FALLBACK_VERT)
        val fragSrc = loadShader("shaders/camera/camera_oes.frag", FALLBACK_FRAG)
        programId = linkProgram(vertSrc, fragSrc)
        if (programId == 0) {
            ArmaxLogger.e("GLES", "Failed to link camera OES shader program")
            return
        }

        uTexMatrixLoc = GLES30.glGetUniformLocation(programId, "uTexMatrix")
        uDimFactorLoc = GLES30.glGetUniformLocation(programId, "uDimFactor")
        uZoomLoc = GLES30.glGetUniformLocation(programId, "uZoom")
        uCameraTexLoc = GLES30.glGetUniformLocation(programId, "uCameraTex")

        val textures = IntArray(1)
        GLES30.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(textureId)
        st.setOnFrameAvailableListener { frameAvailable = true }
        surfaceTexture = st
        ArmaxLogger.i("GLES", "OpenGL ES 3.0 camera OES surface initialized (tex=$textureId)")
        onSurfaceTextureReady(st)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        val st = surfaceTexture ?: return
        if (frameAvailable) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
            }
            frameAvailable = false
        }
        if (programId == 0 || textureId == 0) return

        GLES30.glUseProgram(programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES30.glUniform1i(uCameraTexLoc, 0)
        GLES30.glUniformMatrix4fv(uTexMatrixLoc, 1, false, texMatrix, 0)
        GLES30.glUniform1f(uDimFactorLoc, dimFactor.coerceIn(0.15f, 1.0f))
        GLES30.glUniform1f(uZoomLoc, scopeZoom.coerceIn(1.0f, 8.0f))

        vertexBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, vertexBuffer)

        vertexBuffer.position(2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, vertexBuffer)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    fun release() {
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

    private fun loadShader(assetPath: String, fallback: String): String =
        runCatching { context.assets.open(assetPath).bufferedReader().use { it.readText() } }
            .getOrDefault(fallback)

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            ArmaxLogger.e("GLES", "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vert = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val frag = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        if (vert == 0 || frag == 0) return 0
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vert)
        GLES30.glAttachShader(prog, frag)
        GLES30.glLinkProgram(prog)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linked, 0)
        GLES30.glDeleteShader(vert)
        GLES30.glDeleteShader(frag)
        if (linked[0] == 0) {
            ArmaxLogger.e("GLES", "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
            GLES30.glDeleteProgram(prog)
            return 0
        }
        return prog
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
in vec2 vTexCoord;
out vec4 fragColor;
void main() {
    vec2 centered = (vTexCoord - 0.5) / max(uZoom, 1.0) + 0.5;
    vec3 color = texture(uCameraTex, clamp(centered, 0.0, 1.0)).rgb;
    fragColor = vec4(color * uDimFactor, 1.0);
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
