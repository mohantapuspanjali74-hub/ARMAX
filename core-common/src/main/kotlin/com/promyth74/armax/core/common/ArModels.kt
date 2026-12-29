package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable

/**
 * User-selectable AR backend mode. ARCore is ALWAYS optional.
 */
@Serializable
enum class ArMode(val label: String, val description: String) {
    AUTO("AUTO", "Use ARCore if supported & healthy; otherwise Universal AR"),
    UNIVERSAL_AR("UNIVERSAL AR", "CameraX + 2D CV + 3DoF IMU (no ARCore needed)"),
    ENHANCED_ARCORE("ARCORE", "Optional 6DoF plane/anchor/depth tracking when supported"),
}

/**
 * Explicit separation between screen-space 2D, camera-relative 3DoF, and metric 6DoF world space.
 * Universal AR NEVER claims depth-accurate 3D world positioning.
 */
@Serializable
enum class TrackingSpace(val badge: String, val isMetricWorldSpace: Boolean) {
    SCREEN_SPACE_2D("2D SCREEN", false),
    ANGULAR_3DOF("3DoF CAM-REL", false),
    WORLD_SPACE_6DOF("6DoF WORLD", true),
}

@Serializable
data class ArBackendCapabilities(
    val backendName: String,
    val trackingSpace: TrackingSpace,
    val supportsPlaneDetection: Boolean,
    val supportsAnchors: Boolean,
    val supportsWorldPose: Boolean,
    val supportsDepthApi: Boolean,
    val note: String,
) {
    companion object {
        fun universalDefault(trackingSource: TrackingSource): ArBackendCapabilities =
            ArBackendCapabilities(
                backendName = "Universal AR",
                trackingSpace = if (trackingSource == TrackingSource.TOUCH_ONLY) {
                    TrackingSpace.SCREEN_SPACE_2D
                } else {
                    TrackingSpace.ANGULAR_3DOF
                },
                supportsPlaneDetection = false,
                supportsAnchors = false,
                supportsWorldPose = false,
                supportsDepthApi = false,
                note = "Camera-relative 2D/2.5D overlay (no metric depth claimed).",
            )

        fun enhancedArCore(depthSupported: Boolean): ArBackendCapabilities =
            ArBackendCapabilities(
                backendName = "Enhanced ARCore",
                trackingSpace = TrackingSpace.WORLD_SPACE_6DOF,
                supportsPlaneDetection = true,
                supportsAnchors = true,
                supportsWorldPose = true,
                supportsDepthApi = depthSupported,
                note = if (depthSupported) "6DoF world tracking + Depth API." else "6DoF world tracking (Depth API unavailable).",
            )
    }
}

data class ResolvedArBackend(
    val activeMode: ArMode,
    val fellBackToUniversal: Boolean,
    val reason: String,
    val capabilities: ArBackendCapabilities,
)

object ArBackendResolver {
    fun resolve(
        requested: ArMode,
        device: DeviceProfile,
        arCoreRuntimeReady: Boolean,
        arCoreFailed: Boolean = false,
        depthApiSupported: Boolean = false,
    ): ResolvedArBackend {
        val trackingSource = device.preferredTrackingSource()
        val universalFallback = ArBackendCapabilities.universalDefault(
            if (trackingSource == TrackingSource.ARCORE_6DOF) TrackingSource.IMU_ROTATION_VECTOR else trackingSource,
        )

        if (requested == ArMode.UNIVERSAL_AR) {
            return ResolvedArBackend(
                activeMode = ArMode.UNIVERSAL_AR,
                fellBackToUniversal = false,
                reason = "Universal AR selected by user.",
                capabilities = universalFallback,
            )
        }

        val canUseArCore = device.arCoreAvailable && arCoreRuntimeReady && !arCoreFailed
        if (canUseArCore) {
            return ResolvedArBackend(
                activeMode = ArMode.ENHANCED_ARCORE,
                fellBackToUniversal = false,
                reason = "Enhanced ARCore active.",
                capabilities = ArBackendCapabilities.enhancedArCore(depthApiSupported),
            )
        }

        val fallbackReason = when {
            arCoreFailed -> "ARCore initialization failed; switched immediately to Universal AR."
            !device.arCoreAvailable -> "ARCore not installed/supported; using Universal AR."
            else -> "ARCore runtime unavailable; using Universal AR."
        }
        return ResolvedArBackend(
            activeMode = ArMode.UNIVERSAL_AR,
            fellBackToUniversal = true,
            reason = fallbackReason,
            capabilities = universalFallback,
        )
    }
}
