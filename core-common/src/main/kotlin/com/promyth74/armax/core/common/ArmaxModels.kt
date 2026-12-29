package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable

object ArmaxIdentity {
    const val APP_NAME = "ARMAX"
    const val DEVELOPER = "PRO.MYTH.74"
    const val APPLICATION_ID = "com.promyth74.armax"
    const val VERSION_NAME = "0.1.0-foundation"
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
    SOLO_OPS("01", "SOLO OPS", "Drone waves & bosses", 1, false, true),
    FREE_FOR_ALL("02", "FREE-FOR-ALL", "Tag everyone, top score wins", 8, false, false),
    TEAM_DEATHMATCH("03", "TEAM DEATHMATCH", "Alpha vs Bravo squad combat", 8, true, false),
    BATTLE_ROYALE("04", "BATTLE ROYALE", "Shrinking zone, loot, DBNO & recall", 8, true, true),
    CUSTOM_LAN("05", "CUSTOM LAN", "Beacon Carrier, Outbreak & rules", 8, true, false),
}

@Serializable
enum class QualityProfile(
    val label: String,
    val targetFps: Int,
    val cameraAnalysisWidth: Int,
    val cameraAnalysisHeight: Int,
    val poseInferenceHz: Int,
    val enableRimLight: Boolean,
    val maxParticles: Int,
) {
    ECO("ECO", 30, 480, 270, 12, false, 16),
    BALANCED("BALANCED", 45, 640, 360, 15, false, 32),
    HIGH("HIGH", 60, 640, 360, 24, true, 64),
    ULTRA("ULTRA", 60, 960, 540, 30, true, 96),
}

@Serializable
enum class TrackingSource(val label: String) {
    ARCORE_6DOF("ARCore 6DoF"),
    IMU_ROTATION_VECTOR("3DoF Rotation Vector"),
    IMU_ACCEL_MAG_FALLBACK("3DoF Accel+Mag Fallback"),
    TOUCH_ONLY("Touch Aim"),
}

@Serializable
data class DeviceProfile(
    val modelName: String,
    val sdkInt: Int,
    val hasGyroscope: Boolean,
    val hasRotationVector: Boolean,
    val arCoreAvailable: Boolean,
    val refreshRateHz: Int,
) {
    fun recommendedQuality(): QualityProfile = when {
        sdkInt >= 34 && refreshRateHz >= 90 -> QualityProfile.ULTRA
        sdkInt >= 32 -> QualityProfile.HIGH
        refreshRateHz <= 60 && !arCoreAvailable -> QualityProfile.BALANCED
        else -> QualityProfile.ECO
    }

    fun preferredTrackingSource(): TrackingSource = when {
        arCoreAvailable -> TrackingSource.ARCORE_6DOF
        hasRotationVector -> TrackingSource.IMU_ROTATION_VECTOR
        else -> TrackingSource.IMU_ACCEL_MAG_FALLBACK
    }
}
