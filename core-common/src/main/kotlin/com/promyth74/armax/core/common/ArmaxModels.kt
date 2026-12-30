package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable

object ArmaxIdentity {
    const val APP_NAME = "ARMAX"
    const val DEVELOPER = "PRO.MYTH.74"
    const val APPLICATION_ID = "com.promyth74.armax"
    const val VERSION_NAME = "0.14.0-economy-progression"
    const val VERSION_CODE = 14
    const val PROTOCOL_VERSION = 1

    const val LAN_TCP_CONTROL_PORT = 50741
    const val LAN_UDP_STATE_PORT = 50742
    const val LAN_UDP_DISCOVERY_PORT = 50743
}

@Serializable
enum class GameMode(
    val code: String,
    val title: String,
    val subtitle: String,
    val maxPlayers: Int,
    val supportsTeams: Boolean,
    val offlineSoloAvailable: Boolean,
) {
    FREE_FOR_ALL("01", "FREE FOR ALL", "Every operator for themselves", 8, false, true),
    TEAM_DEATHMATCH("02", "TEAM DEATHMATCH", "Red vs Blue squad combat", 8, true, true),
    BATTLE_ROYALE("03", "BATTLE ROYALE", "Solo/Duo/Squad, loot & safe zone", 8, true, true),
    SOLO_OPS("04", "SOLO SURVIVAL", "Waves, drones, bots & bosses", 1, false, true),
    ZOMBIE_SURVIVAL("05", "ZOMBIE SURVIVAL", "Walkers, runners, brutes & boss", 4, true, true),
    DRONE_COMBAT("06", "DRONE COMBAT", "Flying swarms & Valkyrie boss", 4, true, true),
    CUSTOM_LAN("07", "CUSTOM MATCH", "Full rules, bots, maps & FX", 8, true, true),
}

/**
 * Three adaptive performance profiles for ARMAX target devices (OPPO F11 floor -> iQOO Z10x high).
 */
@Serializable
enum class QualityProfile(
    val label: String,
    val description: String,
    val targetFps: Int,
    val minExpectedFps: Int,
    val cameraPreviewWidth: Int,
    val cameraPreviewHeight: Int,
    val cameraAnalysisWidth: Int,
    val cameraAnalysisHeight: Int,
    val poseInferenceHz: Int,
    val textureScale: Float,
    val enableRimLight: Boolean,
    val enableAnimations: Boolean,
    val maxParticles: Int,
) {
    LOW(
        label = "LOW",
        description = "480p/540p processing • 30 FPS target • low-poly & light AI",
        targetFps = 30,
        minExpectedFps = 24,
        cameraPreviewWidth = 854,
        cameraPreviewHeight = 480,
        cameraAnalysisWidth = 480,
        cameraAnalysisHeight = 270,
        poseInferenceHz = 10,
        textureScale = 0.75f,
        enableRimLight = false,
        enableAnimations = false,
        maxParticles = 16,
    ),
    BALANCED(
        label = "BALANCED",
        description = "720p camera • 30–45 FPS target • medium textures & FX",
        targetFps = 45,
        minExpectedFps = 30,
        cameraPreviewWidth = 1280,
        cameraPreviewHeight = 720,
        cameraAnalysisWidth = 640,
        cameraAnalysisHeight = 360,
        poseInferenceHz = 16,
        textureScale = 1.0f,
        enableRimLight = false,
        enableAnimations = true,
        maxParticles = 36,
    ),
    HIGH(
        label = "HIGH",
        description = "Enhanced 720p/1080p • up to 60 FPS • rich FX & animations",
        targetFps = 60,
        minExpectedFps = 45,
        cameraPreviewWidth = 1280,
        cameraPreviewHeight = 720,
        cameraAnalysisWidth = 960,
        cameraAnalysisHeight = 540,
        poseInferenceHz = 28,
        textureScale = 1.0f,
        enableRimLight = true,
        enableAnimations = true,
        maxParticles = 72,
    ),
}

@Serializable
enum class TrackingSource(val label: String) {
    ARCORE_6DOF("ARCore 6DoF"),
    IMU_ROTATION_VECTOR("3DoF Rotation Vector"),
    IMU_ACCEL_MAG_FALLBACK("3DoF Accel+Mag Fallback"),
    TOUCH_ONLY("Touch Aim Fallback"),
}

@Serializable
enum class ThermalStateLevel(val label: String, val pressureRank: Int) {
    NONE("Cool", 0),
    LIGHT("Warm", 1),
    MODERATE("Moderate", 2),
    SEVERE("Hot (Throttling)", 3),
    CRITICAL("Critical", 4),
    UNKNOWN("Unknown", 0),
}

@Serializable
data class MemorySnapshot(
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val isLowMemory: Boolean = false,
)

@Serializable
data class GpuSnapshot(
    val glesMajorVersion: Int = 3,
    val glesMinorVersion: Int = 0,
    val supportsGles30: Boolean = true,
    val rendererHint: String = "OpenGL ES",
) {
    val glesLabel: String get() = "GLES $glesMajorVersion.$glesMinorVersion"
}

@Serializable
data class CameraCapabilitySnapshot(
    val hasRearCamera: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val hardwareLevelLabel: String = "Unknown",
    val maxSupportedWidth: Int = 0,
    val maxSupportedHeight: Int = 0,
)

@Serializable
data class DeviceProfile(
    val modelName: String,
    val sdkInt: Int,
    val hasGyroscope: Boolean,
    val hasRotationVector: Boolean,
    val hasAccelerometer: Boolean = true,
    val hasMagnetometer: Boolean = false,
    val arCoreAvailable: Boolean,
    val refreshRateHz: Int,
    val memory: MemorySnapshot = MemorySnapshot(),
    val gpu: GpuSnapshot = GpuSnapshot(),
    val camera: CameraCapabilitySnapshot = CameraCapabilitySnapshot(),
    val thermalState: ThermalStateLevel = ThermalStateLevel.NONE,
) {
    fun recommendedQuality(): QualityProfile =
        AdaptiveQualityAdvisor.recommend(this, thermalGuardEnabled = true).profile

    fun preferredTrackingSource(): TrackingSource = when {
        arCoreAvailable -> TrackingSource.ARCORE_6DOF
        hasRotationVector -> TrackingSource.IMU_ROTATION_VECTOR
        hasAccelerometer && hasMagnetometer -> TrackingSource.IMU_ACCEL_MAG_FALLBACK
        else -> TrackingSource.TOUCH_ONLY
    }

    fun capabilityWarnings(): List<String> = buildList {
        if (!gpu.supportsGles30) add("OpenGL ES 3.0 unavailable; falling back to reduced rendering path.")
        if (!camera.hasRearCamera) add("No rear camera detected; AR viewfinder unavailable.")
        if (!hasGyroscope && !hasRotationVector) add("Hardware gyroscope missing; using fallback aim tracking.")
        if (!arCoreAvailable) add("ARCore not available; running standard 3DoF markerless AR.")
        if (memory.isLowMemory || (memory.availableRamMb in 1..600)) add("Low available RAM (${memory.availableRamMb} MB); LOW profile recommended.")
        if (thermalState.pressureRank >= ThermalStateLevel.SEVERE.pressureRank) add("Device thermal state is ${thermalState.label}; Thermal Guard active.")
    }
}

data class QualityRecommendation(
    val profile: QualityProfile,
    val reason: String,
    val throttledByGuard: Boolean = false,
)

object AdaptiveQualityAdvisor {
    /**
     * Selects the safest adaptive profile (LOW / BALANCED / HIGH) from real hardware signals.
     */
    fun recommend(
        device: DeviceProfile,
        requestedOverride: QualityProfile? = null,
        thermalGuardEnabled: Boolean = true,
    ): QualityRecommendation {
        val base = when {
            !device.gpu.supportsGles30 -> QualityProfile.LOW
            device.memory.totalRamMb in 1..4200 && device.sdkInt <= 31 -> QualityProfile.LOW
            device.sdkInt >= 34 && device.refreshRateHz >= 90 && (device.memory.totalRamMb == 0L || device.memory.totalRamMb >= 5500) ->
                QualityProfile.HIGH
            device.sdkInt >= 33 && device.refreshRateHz >= 90 -> QualityProfile.HIGH
            device.sdkInt >= 30 && device.hasRotationVector -> QualityProfile.BALANCED
            else -> QualityProfile.LOW
        }

        var selected = requestedOverride ?: base
        var throttled = false
        var reason = if (requestedOverride != null) {
            "Manual profile selected (${selected.label})."
        } else {
            "Auto-selected ${selected.label} for ${device.modelName} (API ${device.sdkInt}, ${device.refreshRateHz} Hz, ${device.memory.totalRamMb} MB RAM)."
        }

        if (thermalGuardEnabled) {
            val lowRamPressure = device.memory.isLowMemory || (device.memory.availableRamMb in 1..550)
            if (device.thermalState == ThermalStateLevel.CRITICAL || (!device.gpu.supportsGles30)) {
                if (selected != QualityProfile.LOW) {
                    selected = QualityProfile.LOW
                    throttled = true
                    reason = "Forced LOW by Thermal/GPU Guard (${device.thermalState.label})."
                }
            } else if (device.thermalState == ThermalStateLevel.SEVERE || lowRamPressure) {
                val steppedDown = when (selected) {
                    QualityProfile.HIGH -> QualityProfile.BALANCED
                    QualityProfile.BALANCED -> QualityProfile.LOW
                    QualityProfile.LOW -> QualityProfile.LOW
                }
                if (steppedDown != selected) {
                    selected = steppedDown
                    throttled = true
                    reason = if (lowRamPressure) {
                        "Stepped down to ${selected.label} due to low available memory."
                    } else {
                        "Stepped down to ${selected.label} by Thermal Guard (${device.thermalState.label})."
                    }
                }
            }
        }

        return QualityRecommendation(
            profile = selected,
            reason = reason,
            throttledByGuard = throttled,
        )
    }
}
