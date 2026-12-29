package com.promyth74.armax.core.render

import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.BlasterBuild

/**
 * Primary rendering architecture contract for ARMAX:
 * Direct OpenGL ES 3.0 + zero-copy CameraX GL_TEXTURE_EXTERNAL_OES background pass.
 * Keeps a clean backend seam so Filament/gltfio can be evaluated later without coupling gameplay.
 */
interface RenderEngine {
    val backendName: String
    fun setQualityProfile(profile: QualityProfile)
    fun setActiveBlaster(build: BlasterBuild)
    fun setScopeZoom(zoomFactor: Float)
    fun release()
}

data class RenderBackendSpec(
    val primaryApi: String = "OpenGL ES 3.0",
    val cameraPass: String = "GL_TEXTURE_EXTERNAL_OES (zero-copy SurfaceTexture)",
    val supportedFormats: List<String> = listOf(".glb (glTF 2.0)", ".obj/.mtl (CC0 accessories)"),
)
