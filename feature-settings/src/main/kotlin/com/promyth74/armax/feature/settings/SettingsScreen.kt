package com.promyth74.armax.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.data.ArmaxSettings
import com.promyth74.armax.core.theme.ArmaxColors

private enum class SettingsTab(val label: String) {
    GRAPHICS("GRAPHICS"),
    CONTROLS("CONTROLS"),
    AR_TRACKING("AR & TRACKING"),
    AUDIO("AUDIO"),
    HAPTICS("HAPTICS"),
    ABOUT("ABOUT"),
}

@Composable
fun SettingsScreen(
    settings: ArmaxSettings,
    onUpdateSettings: (ArmaxSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(SettingsTab.GRAPHICS) }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left category rail (inspired by dark settings reference layout)
        Column(
            modifier = Modifier
                .weight(0.24f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("SETTINGS", color = ArmaxColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            SettingsTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Text(
                    text = tab.label,
                    color = if (selected) ArmaxColors.Amber else ArmaxColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) ArmaxColors.Carbon else ArmaxColors.Obsidian.copy(alpha = 0f))
                        .border(1.dp, if (selected) ArmaxColors.Amber.copy(alpha = 0.6f) else ArmaxColors.SurfaceBorder.copy(alpha = 0f), RoundedCornerShape(4.dp))
                        .clickable { activeTab = tab }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }

        // Right detail pane
        Column(
            modifier = Modifier
                .weight(0.76f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                SettingsTab.GRAPHICS -> {
                    Text("QUALITY PROFILE", color = ArmaxColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QualityProfile.entries.forEach { qp ->
                            val on = qp == settings.qualityProfile
                            Text(
                                text = "${qp.label} (${qp.targetFps} FPS)",
                                color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable { onUpdateSettings(settings.copy(qualityProfile = qp)) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                    ToggleRow("THERMAL / ECO GUARD", "Auto-cap FPS on warm devices (OPPO F11 safe)", settings.thermalGuardEnabled) {
                        onUpdateSettings(settings.copy(thermalGuardEnabled = it))
                    }
                    ToggleRow("REDUCED FLASH", "Soften muzzle/damage strobe intensity", settings.reducedFlashEnabled) {
                        onUpdateSettings(settings.copy(reducedFlashEnabled = it))
                    }
                }
                SettingsTab.CONTROLS -> {
                    SliderRow("GYROSCOPE SENSITIVITY", settings.gyroSensitivity) {
                        onUpdateSettings(settings.copy(gyroSensitivity = it))
                    }
                    SliderRow("ADS / SCOPE SENSITIVITY", settings.adsSensitivity) {
                        onUpdateSettings(settings.copy(adsSensitivity = it))
                    }
                    Text("HUD Preset: ${settings.hudPreset.label} (Editor scheduled for Phase 3)", color = ArmaxColors.Cyan, fontSize = 11.sp)
                }
                SettingsTab.AR_TRACKING -> {
                    ToggleRow("USE ARCORE IF AVAILABLE", "Strictly optional. Falls back to 3DoF IMU / Accel+Mag.", settings.preferArCoreWhenAvailable) {
                        onUpdateSettings(settings.copy(preferArCoreWhenAvailable = it))
                    }
                    Text("MediaPipe Pose markerless hit detection wires in Phase 2.", color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                }
                SettingsTab.AUDIO -> {
                    SliderRow("MASTER VOLUME", settings.masterVolume) { onUpdateSettings(settings.copy(masterVolume = it)) }
                    SliderRow("SFX VOLUME", settings.sfxVolume) { onUpdateSettings(settings.copy(sfxVolume = it)) }
                    SliderRow("MUSIC VOLUME", settings.musicVolume) { onUpdateSettings(settings.copy(musicVolume = it)) }
                }
                SettingsTab.HAPTICS -> {
                    ToggleRow("TACTICAL HAPTICS", "Vibration feedback for fire, hit, headshot & tag", settings.hapticsEnabled) {
                        onUpdateSettings(settings.copy(hapticsEnabled = it))
                    }
                }
                SettingsTab.ABOUT -> {
                    Text(ArmaxIdentity.APP_NAME, color = ArmaxColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("Developer: ${ArmaxIdentity.DEVELOPER}", color = ArmaxColors.Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Version: ${ArmaxIdentity.VERSION_NAME}", color = ArmaxColors.TextSecondary, fontSize = 12.sp)
                    Text("Package: ${ArmaxIdentity.APPLICATION_ID}", color = ArmaxColors.TextSecondary, fontSize = 12.sp)
                    Text("Primary Renderer: OpenGL ES 3.0 + CameraX OES + Jetpack Compose", color = ArmaxColors.Cyan, fontSize = 12.sp)
                    Text("Offline-first • ARCore Optional • Landscape Only", color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = ArmaxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = ArmaxColors.TextSecondary, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${(value * 100).toInt()}%", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1.5f,
            colors = SliderDefaults.colors(thumbColor = ArmaxColors.Amber, activeTrackColor = ArmaxColors.Amber),
        )
    }
}
