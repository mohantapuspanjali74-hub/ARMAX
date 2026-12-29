package com.promyth74.armax.core.camera

import com.promyth74.armax.core.common.QualityProfile

data class CameraStreamConfig(
    val analysisWidth: Int,
    val analysisHeight: Int,
    val targetFps: Int,
    val keepOnlyLatestFrame: Boolean = true,
) {
    companion object {
        fun fromQuality(profile: QualityProfile): CameraStreamConfig = CameraStreamConfig(
            analysisWidth = profile.cameraAnalysisWidth,
            analysisHeight = profile.cameraAnalysisHeight,
            targetFps = profile.targetFps,
        )
    }
}

/**
 * Contract for CameraX zero-copy SurfaceTexture output + downscaled YUV frame analysis.
 * Live CameraX bind is scheduled for Phase 1.
 */
interface ArmaxCameraController {
    fun configure(config: CameraStreamConfig)
    fun release()
}
