package com.promyth74.armax.core.vision

enum class HitZone(val multiplier: Float) {
    HEAD(2.0f),
    TORSO(1.0f),
    LIMB(0.75f),
    MISS(0.0f),
}

data class PoseTargetResult(
    val detected: Boolean,
    val hitZone: HitZone,
    val confidence: Float,
    val torsoMedianHue: Float? = null,
    val inferenceTimeMs: Long = 0L,
)

/**
 * Markerless pose detection contract.
 * Phase 2 wires offline MediaPipe PoseLandmarker (pose_landmarker_lite.task) with GPU -> CPU fallback.
 */
interface PoseHitDetector {
    fun isModelBundled(): Boolean
    fun evaluateCenterReticle(normX: Float, normY: Float): PoseTargetResult
    fun close()
}
