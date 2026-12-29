package com.promyth74.armax.core.data

import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.game.BlasterBuild

enum class HudPreset(val label: String) {
    TWO_FINGER("2-FINGER"),
    THREE_FINGER_CLAW("3-FINGER CLAW"),
    FOUR_FINGER_CLAW("4-FINGER CLAW"),
}

data class ArmaxSettings(
    val qualityProfile: QualityProfile = QualityProfile.BALANCED,
    val thermalGuardEnabled: Boolean = true,
    val reducedFlashEnabled: Boolean = false,
    val preferArCoreWhenAvailable: Boolean = true,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val musicVolume: Float = 0.45f,
    val hapticsEnabled: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val adsSensitivity: Float = 0.75f,
    val hudPreset: HudPreset = HudPreset.TWO_FINGER,
    val callsign: String = "MYTH_OP",
    val safetyAccepted: Boolean = false,
)

interface ArmaxSettingsStore {
    fun loadSettings(): ArmaxSettings
    fun saveSettings(settings: ArmaxSettings)
    fun loadActiveBuild(): BlasterBuild
    fun saveActiveBuild(build: BlasterBuild)
}
