package com.promyth74.armax.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.common.AdaptiveQualityAdvisor
import com.promyth74.armax.core.common.ArmaxAccentColor
import com.promyth74.armax.core.common.ArmaxFontPreset
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.ArmaxMenuTheme
import com.promyth74.armax.core.common.AssetCategory
import com.promyth74.armax.core.common.AssetSecurityValidator
import com.promyth74.armax.core.common.AudioEventSlot
import com.promyth74.armax.core.common.AudioMixConfig
import com.promyth74.armax.core.common.CrosshairStyle
import com.promyth74.armax.core.common.DeviceProfile
import com.promyth74.armax.core.common.HapticEvent
import com.promyth74.armax.core.common.HapticPatternStyle
import com.promyth74.armax.core.common.HapticsConfig
import com.promyth74.armax.core.common.MusicSlot
import com.promyth74.armax.core.common.QualityProfile
import com.promyth74.armax.core.common.RadarRotationMode
import com.promyth74.armax.core.data.ArmaxSettings
import com.promyth74.armax.core.game.AdsControlMode
import com.promyth74.armax.core.game.ReticleColorPreset
import com.promyth74.armax.core.game.ReticleStyle
import com.promyth74.armax.core.game.ScopeCatalog
import com.promyth74.armax.core.game.ScopeSkinTheme
import com.promyth74.armax.core.game.ScopeTier
import com.promyth74.armax.core.theme.ArmaxColors
import com.promyth74.armax.core.theme.LocalArmaxUiTokens

enum class SettingsTab(val label: String) {
    APPEARANCE("THEME & FONTS"),
    GRAPHICS("GRAPHICS"),
    CONTROLS("CONTROLS"),
    GPS_RADAR("GPS & RADAR"),
    AR_TRACKING("AR & TRACKING"),
    AUDIO("AUDIO"),
    HAPTICS("HAPTICS"),
    STORAGE("STORAGE"),
    ABOUT("ABOUT"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: ArmaxSettings,
    deviceProfile: DeviceProfile,
    bundledAssetCount: Int,
    customAssetCount: Int,
    customAssetsKb: Long,
    onUpdateSettings: (ArmaxSettings) -> Unit,
    onResetDefaults: () -> Unit,
    onImportCustomAsset: () -> Unit,
    catalogueCounts: Map<String, Int> = emptyMap(),
    initialTabName: String? = null,
    onOpenHudEditor: () -> Unit = {},
    onOpenScopeCustom: () -> Unit = {},
    onImportCustomFont: () -> Unit = onImportCustomAsset,
    audioOutputRouteLabel: String = "SPEAKER",
    hasVibrator: Boolean = true,
    hasAmplitudeControl: Boolean = true,
    onImportMusicSlot: (MusicSlot) -> Unit = {},
    onPreviewMusic: (MusicSlot) -> Unit = {},
    onPauseMusic: () -> Unit = {},
    onImportSfxSlot: (AudioEventSlot) -> Unit = {},
    onPreviewSfx: (AudioEventSlot) -> Unit = {},
    onTestHaptic: (HapticEvent) -> Unit = {},
    backupStatus: String = "",
    onExportBackup: () -> Unit = {},
    onRestoreBackup: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeTab by remember(initialTabName) {
        mutableStateOf(
            SettingsTab.entries.firstOrNull { it.name.equals(initialTabName, ignoreCase = true) } ?: SettingsTab.APPEARANCE,
        )
    }
    val tokens = LocalArmaxUiTokens.current
    val recommendation = AdaptiveQualityAdvisor.recommend(
        device = deviceProfile,
        requestedOverride = if (settings.autoQualityEnabled) null else settings.qualityProfile,
        thermalGuardEnabled = settings.thermalGuardEnabled,
    )

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left category rail
        Column(
            modifier = Modifier
                .weight(0.24f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SETTINGS", color = ArmaxColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                SettingsTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Text(
                        text = tab.label,
                        color = if (selected) ArmaxColors.Amber else ArmaxColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) ArmaxColors.Carbon else ArmaxColors.Obsidian.copy(alpha = 0f))
                            .border(
                                width = 1.dp,
                                color = if (selected) ArmaxColors.Amber.copy(alpha = 0.6f) else ArmaxColors.SurfaceBorder.copy(alpha = 0f),
                                shape = RoundedCornerShape(4.dp),
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
            Text(
                text = "RESET DEFAULTS",
                color = ArmaxColors.Crimson,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, ArmaxColors.Crimson.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .clickable { onResetDefaults() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        // Right detail pane (scrollable for rich landscape scope & controls customization)
        Column(
            modifier = Modifier
                .weight(0.76f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(ArmaxColors.Carbon.copy(alpha = 0.92f))
                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                SettingsTab.APPEARANCE -> {
                    Text("THEME, COLOURS, FONTS & CROSSHAIR", color = tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text("MENU THEME", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArmaxMenuTheme.entries.forEach { t ->
                            val sel = settings.menuTheme == t
                            Text(
                                text = t.label,
                                color = if (sel) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (sel) ArmaxColors.Amber else Color(t.elevatedHex)).border(1.dp, if (sel) ArmaxColors.Amber else Color(t.borderHex), RoundedCornerShape(4.dp)).clickable { onUpdateSettings(settings.copy(menuTheme = t)) }.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Text("ACCENT COLOUR", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArmaxAccentColor.entries.forEach { ac ->
                            val sel = settings.accentColor == ac
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (sel) Color(ac.hex).copy(alpha = 0.25f) else tokens.elevated).border(1.dp, if (sel) Color(ac.hex) else tokens.border, RoundedCornerShape(16.dp)).clickable { onUpdateSettings(settings.copy(accentColor = ac)) }.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(ac.hex)))
                                Text(ac.label, color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("TYPOGRAPHY & CUSTOM SAF FONT", color = ArmaxColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArmaxFontPreset.entries.forEach { fp ->
                            val sel = settings.fontPreset == fp
                            Text(
                                text = fp.label,
                                color = if (sel) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (sel) tokens.secondaryAccent else tokens.elevated).clickable { onUpdateSettings(settings.copy(fontPreset = fp)) }.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                        Text(
                            text = "IMPORT .TTF/.OTF",
                            color = ArmaxColors.Obsidian,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(ArmaxColors.Amber).clickable { onImportCustomFont() }.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                    if (settings.customFontPath.isNotBlank()) {
                        Text("Imported font: ${settings.customFontPath.substringAfterLast('/')}", color = Color(0xFF3DDC84), fontSize = 8.sp)
                    }
                    SliderRow("FONT SIZE SCALE", settings.fontScale, 0.85f..1.25f) { onUpdateSettings(settings.copy(fontScale = it)) }
                    SliderRow("UI SCALE", settings.uiScale, 0.85f..1.15f) { onUpdateSettings(settings.copy(uiScale = it)) }

                    // Live Crosshair Customizer
                    Text("CROSSHAIR CUSTOMIZATION", color = tokens.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF0A1016)).border(1.dp, tokens.border, RoundedCornerShape(6.dp))) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val ch = settings.crosshairConfig
                                val c = center
                                val col = Color(ch.colorHex).copy(alpha = ch.opacity)
                                val gap = ch.gapPx
                                val len = 10f * ch.sizeScale
                                when (ch.style) {
                                    CrosshairStyle.TACTICAL_CROSS -> {
                                        drawLine(col, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), ch.thicknessPx)
                                        drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), ch.thicknessPx)
                                        drawLine(col, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), ch.thicknessPx)
                                        drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), ch.thicknessPx)
                                    }
                                    CrosshairStyle.PRECISION_DOT -> drawCircle(col, 4f * ch.sizeScale, c)
                                    CrosshairStyle.CIRCLE_DOT -> drawCircle(col, (10f + gap * 0.4f) * ch.sizeScale, c, style = Stroke(ch.thicknessPx))
                                    CrosshairStyle.CHEVRON -> {
                                        drawLine(col, Offset(c.x - len, c.y + len * 0.5f), c, ch.thicknessPx)
                                        drawLine(col, c, Offset(c.x + len, c.y + len * 0.5f), ch.thicknessPx)
                                    }
                                    CrosshairStyle.DYNAMIC_BRACKET -> {
                                        drawLine(col, Offset(c.x - gap - 6f, c.y - len), Offset(c.x - gap - 6f, c.y + len), ch.thicknessPx)
                                        drawLine(col, Offset(c.x + gap + 6f, c.y - len), Offset(c.x + gap + 6f, c.y + len), ch.thicknessPx)
                                    }
                                }
                                if (ch.showCenterDot) drawCircle(tokens.accent, 2.5f, c)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                            CrosshairStyle.entries.forEach { st ->
                                val sel = settings.crosshairConfig.style == st
                                Text(
                                    text = st.label,
                                    color = if (sel) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (sel) ArmaxColors.Amber else tokens.elevated).clickable { onUpdateSettings(settings.copy(crosshairConfig = settings.crosshairConfig.copy(style = st))) }.padding(horizontal = 7.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    SliderRow("CROSSHAIR SIZE", settings.crosshairConfig.sizeScale, 0.6f..1.8f) { onUpdateSettings(settings.copy(crosshairConfig = settings.crosshairConfig.copy(sizeScale = it))) }
                    SliderRow("CROSSHAIR OPACITY", settings.crosshairConfig.opacity, 0.25f..1.0f) { onUpdateSettings(settings.copy(crosshairConfig = settings.crosshairConfig.copy(opacity = it))) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenHudEditor, colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = Color.White), shape = RoundedCornerShape(4.dp)) {
                            Text("OPEN HUD EDITOR", fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        Button(onClick = onOpenScopeCustom, colors = ButtonDefaults.buttonColors(containerColor = tokens.elevated, contentColor = tokens.secondaryAccent), shape = RoundedCornerShape(4.dp)) {
                            Text("SCOPE CUSTOMIZER", fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                SettingsTab.GPS_RADAR -> {
                    val r = settings.radarSettings
                    Text("GPS, COMPASS & TACTICAL RADAR", color = tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    ToggleRow("ENABLE RADAR MINI-MAP", "Live circular radar inside combat HUD.", r.radarEnabled) { onUpdateSettings(settings.copy(radarSettings = r.copy(radarEnabled = it))) }
                    ToggleRow("ENABLE COMPASS STRIP", "Top-center bearing compass driven by device yaw.", r.compassEnabled) { onUpdateSettings(settings.copy(radarSettings = r.copy(compassEnabled = it))) }
                    ToggleRow("SHOW SAFE ZONE RING", "Displays Battle Royale shrinking danger ring.", r.showSafeZoneRing) { onUpdateSettings(settings.copy(radarSettings = r.copy(showSafeZoneRing = it))) }
                    ToggleRow("SHOW ENEMY BLIPS", "Displays hostile targets inside radar range.", r.showEnemyBlips) { onUpdateSettings(settings.copy(radarSettings = r.copy(showEnemyBlips = it))) }
                    ToggleRow("SHOW TEAMMATE PINGS", "Displays squad tactical pings on radar.", r.showTeammatePings) { onUpdateSettings(settings.copy(radarSettings = r.copy(showTeammatePings = it))) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RadarRotationMode.entries.forEach { mode ->
                            val sel = r.rotationMode == mode
                            Text(
                                text = mode.label.uppercase(),
                                color = if (sel) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (sel) ArmaxColors.Amber else tokens.elevated).clickable { onUpdateSettings(settings.copy(radarSettings = r.copy(rotationMode = mode))) }.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    SliderRow("RADAR RANGE (${r.rangeMeters}m)", r.rangeMeters.toFloat() / 160f, 0.16f..1.0f) { onUpdateSettings(settings.copy(radarSettings = r.copy(rangeMeters = (it * 160f).toInt().coerceIn(25, 160)))) }
                    SliderRow("RADAR OPACITY", r.opacity, 0.25f..1.0f) { onUpdateSettings(settings.copy(radarSettings = r.copy(opacity = it))) }
                }
                SettingsTab.GRAPHICS -> {
                    ToggleRow(
                        title = "AUTO ADAPTIVE PROFILE",
                        subtitle = "Automatically selects LOW, BALANCED, or HIGH based on RAM, GPU & display.",
                        checked = settings.autoQualityEnabled,
                    ) { onUpdateSettings(settings.copy(autoQualityEnabled = it)) }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QualityProfile.entries.forEach { qp ->
                            val isActive = recommendation.profile == qp
                            Text(
                                text = "${qp.label} (${qp.targetFps} FPS)",
                                color = if (isActive) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isActive) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable {
                                        onUpdateSettings(
                                            settings.copy(
                                                autoQualityEnabled = false,
                                                qualityProfile = qp,
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    Text(
                        text = recommendation.reason,
                        color = if (recommendation.throttledByGuard) ArmaxColors.Crimson else ArmaxColors.Cyan,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = "Active target: ${recommendation.profile.description}",
                        color = ArmaxColors.TextSecondary,
                        fontSize = 10.sp,
                    )
                    ToggleRow(
                        title = "THERMAL / ECO GUARD",
                        subtitle = "Steps profile down under severe heat or low RAM (OPPO F11 protection).",
                        checked = settings.thermalGuardEnabled,
                    ) { onUpdateSettings(settings.copy(thermalGuardEnabled = it)) }
                    ToggleRow(
                        title = "REDUCED FLASH",
                        subtitle = "Soften muzzle/damage strobe intensity for visual comfort.",
                        checked = settings.reducedFlashEnabled,
                    ) { onUpdateSettings(settings.copy(reducedFlashEnabled = it)) }
                    ToggleRow(
                        title = "POWER-SAVING MODE",
                        subtitle = "Caps target to LOW 30 FPS to extend battery on OPPO F11 & long LAN sessions.",
                        checked = settings.powerSavingMode,
                    ) { on ->
                        onUpdateSettings(
                            settings.copy(
                                powerSavingMode = on,
                                autoQualityEnabled = if (on) false else settings.autoQualityEnabled,
                                qualityProfile = if (on) QualityProfile.LOW else settings.qualityProfile,
                            ),
                        )
                    }
                    ToggleRow(
                        title = "HIGH-CONTRAST ACCESSIBILITY HUD",
                        subtitle = "Boosts UI contrast & readability in bright outdoor AR environments.",
                        checked = settings.highContrastHud,
                    ) { onUpdateSettings(settings.copy(highContrastHud = it)) }
                }
                SettingsTab.CONTROLS -> {
                    Text("ADS CONTROL MODE", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdsControlMode.entries.forEach { mode ->
                            val active = settings.adsControlMode == mode
                            Text(
                                text = mode.label,
                                color = if (active) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable { onUpdateSettings(settings.copy(adsControlMode = mode)) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Text(
                        text = when (settings.adsControlMode) {
                            AdsControlMode.TAP -> "Tap ADS once to scope in, tap again to exit."
                            AdsControlMode.HOLD -> "Hold ADS button to stay scoped; release to return to hip-fire."
                            AdsControlMode.HYBRID -> "Quick tap toggles ADS; press-and-hold exits on release."
                        },
                        color = ArmaxColors.TextSecondary,
                        fontSize = 9.sp,
                    )
                    ToggleRow(
                        title = "SCOPE PERIPHERAL BLUR",
                        subtitle = "4-tap on BALANCED, 8-tap on HIGH (iQOO Z10x); auto-disabled on LOW (OPPO F11).",
                        checked = settings.scopeBlurEnabled,
                    ) { onUpdateSettings(settings.copy(scopeBlurEnabled = it)) }

                    Text("SCOPE & RETICLE CUSTOMIZATION", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val isAuto = settings.reticleStyle == null
                        Text(
                            text = "AUTO",
                            color = if (isAuto) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isAuto) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                .clickable { onUpdateSettings(settings.copy(reticleStyle = null)) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                        ReticleStyle.entries.forEach { st ->
                            val on = settings.reticleStyle == st
                            Text(
                                text = st.label,
                                color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable { onUpdateSettings(settings.copy(reticleStyle = st)) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Text("RETICLE COLOUR", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ReticleColorPreset.entries.forEach { preset ->
                            val on = settings.reticleColor == preset
                            Box(
                                modifier = Modifier
                                    .size(if (on) 24.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.argb))
                                    .border(if (on) 2.dp else 1.dp, if (on) Color.White else ArmaxColors.SurfaceBorder, CircleShape)
                                    .clickable { onUpdateSettings(settings.copy(reticleColor = preset)) },
                            )
                        }
                        Text(settings.reticleColor.label, color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    SliderRow("RETICLE SIZE", settings.reticleSize, 0.6f..1.6f) {
                        onUpdateSettings(settings.copy(reticleSize = it))
                    }
                    SliderRow("SCOPE BRIGHTNESS", settings.scopeBrightness, 0.4f..1.4f) {
                        onUpdateSettings(settings.copy(scopeBrightness = it))
                    }

                    Text("SCOPE HOUSING SKIN", color = ArmaxColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScopeSkinTheme.entries.forEach { skin ->
                            val on = settings.scopeSkin == skin
                            Text(
                                text = skin.label,
                                color = if (on) ArmaxColors.Obsidian else Color(skin.accentArgb),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (on) Color(skin.accentArgb) else Color(skin.housingArgb))
                                    .border(1.dp, Color(skin.accentArgb).copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                    .clickable { onUpdateSettings(settings.copy(scopeSkin = skin)) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Text("BASE SENSITIVITY", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    SliderRow("GYROSCOPE / IMU SENSITIVITY", settings.gyroSensitivity) {
                        onUpdateSettings(settings.copy(gyroSensitivity = it))
                    }
                    SliderRow("ADS MASTER SENSITIVITY", settings.adsSensitivity) {
                        onUpdateSettings(settings.copy(adsSensitivity = it))
                    }

                    Text("PER-SCOPE SENSITIVITY (BGMI / FREE FIRE CURVES)", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    ScopeCatalog.definitions.filter { it.tier != ScopeTier.IRON }.forEach { def ->
                        val cur = settings.scopeSensitivities[def.tier.name] ?: def.defaultSensitivityScale
                        SliderRow("${def.displayName.uppercase()} (${def.maxZoom}x)", cur, 0.08f..1.5f) { newVal ->
                            val updated = settings.scopeSensitivities.toMutableMap().apply {
                                put(def.tier.name, newVal)
                            }
                            onUpdateSettings(settings.copy(scopeSensitivities = updated))
                        }
                    }
                    Text("HUD Preset: ${settings.hudPreset.label}", color = ArmaxColors.TextMuted, fontSize = 10.sp)
                }
                SettingsTab.AR_TRACKING -> {
                    Text("AR BACKEND MODE", color = ArmaxColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.promyth74.armax.core.common.ArMode.entries.forEach { mode ->
                            val active = settings.arMode == mode
                            Text(
                                text = mode.label,
                                color = if (active) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable {
                                        onUpdateSettings(
                                            settings.copy(
                                                arMode = mode,
                                                preferArCoreWhenAvailable = mode != com.promyth74.armax.core.common.ArMode.UNIVERSAL_AR,
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    val previewResolved = com.promyth74.armax.core.common.ArBackendResolver.resolve(
                        requested = settings.arMode,
                        device = deviceProfile,
                        arCoreRuntimeReady = false,
                    )
                    Text(
                        text = "Active: ${previewResolved.capabilities.backendName} • Space: ${previewResolved.capabilities.trackingSpace.badge}",
                        color = ArmaxColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${previewResolved.reason} Planes=${previewResolved.capabilities.supportsPlaneDetection}, Depth=${previewResolved.capabilities.supportsDepthApi}",
                        color = ArmaxColors.TextSecondary,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = "Sensors: Gyro=${deviceProfile.hasGyroscope}, RotVec=${deviceProfile.hasRotationVector}, Accel=${deviceProfile.hasAccelerometer}, Mag=${deviceProfile.hasMagnetometer}",
                        color = ArmaxColors.TextMuted,
                        fontSize = 10.sp,
                    )
                    Text("POSE DELEGATE & TEAM RULES", color = ArmaxColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("AUTO", "CPU", "GPU").forEach { d ->
                            val on = settings.poseDelegatePreference == d
                            Text(
                                text = d,
                                color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (on) ArmaxColors.Cyan else ArmaxColors.SurfaceElevated)
                                    .clickable { onUpdateSettings(settings.copy(poseDelegatePreference = d)) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        com.promyth74.armax.core.game.TeamSide.entries.forEach { t ->
                            val on = settings.playerTeam == t
                            Text(
                                text = "TEAM ${t.label}",
                                color = if (on) ArmaxColors.Obsidian else ArmaxColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (on) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                    .clickable { onUpdateSettings(settings.copy(playerTeam = t)) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    ToggleRow(
                        title = "FRIENDLY FIRE",
                        subtitle = "When OFF, hits on explicit or HSV-matched teammates are blocked.",
                        checked = settings.friendlyFireEnabled,
                    ) { onUpdateSettings(settings.copy(friendlyFireEnabled = it)) }
                    ToggleRow(
                        title = "HSV COLOR TEAM HEURISTIC (SECONDARY)",
                        subtitle = "Optional fallback when explicit team is unassigned (never raw RGB).",
                        checked = settings.useColorTeamHeuristic,
                    ) { onUpdateSettings(settings.copy(useColorTeamHeuristic = it)) }
                    ToggleRow(
                        title = "POSE SKELETON & HITBOX OVERLAY",
                        subtitle = "Shows 33 landmarks, head/torso/limb hitboxes (2D screen-space estimate).",
                        checked = settings.showPoseOverlay,
                    ) { onUpdateSettings(settings.copy(showPoseOverlay = it)) }
                    SliderRow("HITBOX SCALE", settings.hitboxScale) {
                        onUpdateSettings(settings.copy(hitboxScale = it.coerceIn(0.6f, 1.5f)))
                    }
                    SliderRow("POSE CONFIDENCE THRESHOLD", settings.poseMinConfidence) {
                        onUpdateSettings(settings.copy(poseMinConfidence = it.coerceIn(0.25f, 0.85f)))
                    }
                }
                SettingsTab.AUDIO -> {
                    val mix = settings.audioMixConfig
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("AUDIO MIXER, MUSIC & CUSTOM SFX", color = tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text("100% offline • SAF MP3/WAV/OGG/FLAC* • Max ${AudioMixConfig.MAX_CONCURRENT_SFX} concurrent SFX", color = ArmaxColors.TextMuted, fontSize = 9.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ROUTE: $audioOutputRouteLabel",
                                color = ArmaxColors.Obsidian,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ArmaxColors.Cyan)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            Text(
                                text = "RESET AUDIO",
                                color = ArmaxColors.Crimson,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .border(1.dp, ArmaxColors.Crimson.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                    .clickable {
                                        onPauseMusic()
                                        val fresh = AudioMixConfig()
                                        onUpdateSettings(
                                            settings.copy(
                                                masterVolume = fresh.masterVolume,
                                                musicVolume = fresh.musicVolume,
                                                sfxVolume = fresh.sfxVolume,
                                                audioMixConfig = fresh,
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    // 6 Bus Sliders
                    SliderRow("MASTER VOLUME", mix.masterVolume, 0f..1f) {
                        val next = mix.copy(masterVolume = it).clamped()
                        onUpdateSettings(settings.copy(masterVolume = next.masterVolume, audioMixConfig = next))
                    }
                    SliderRow("MUSIC VOLUME", mix.musicVolume, 0f..1f) {
                        val next = mix.copy(musicVolume = it).clamped()
                        onUpdateSettings(settings.copy(musicVolume = next.musicVolume, audioMixConfig = next))
                    }
                    SliderRow("COMBAT SFX VOLUME", mix.sfxVolume, 0f..1f) {
                        val next = mix.copy(sfxVolume = it).clamped()
                        onUpdateSettings(settings.copy(sfxVolume = next.sfxVolume, audioMixConfig = next))
                    }
                    SliderRow("UI VOLUME", mix.uiVolume, 0f..1f) {
                        onUpdateSettings(settings.copy(audioMixConfig = mix.copy(uiVolume = it).clamped()))
                    }
                    SliderRow("WEAPON VOLUME", mix.weaponVolume, 0f..1f) {
                        onUpdateSettings(settings.copy(audioMixConfig = mix.copy(weaponVolume = it).clamped()))
                    }
                    SliderRow("ENVIRONMENT VOLUME", mix.envVolume, 0f..1f) {
                        onUpdateSettings(settings.copy(audioMixConfig = mix.copy(envVolume = it).clamped()))
                    }

                    // 5 Custom Music Slots
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("CUSTOM MUSIC SLOTS (5)", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text(
                            text = "PAUSE MUSIC",
                            color = ArmaxColors.TextPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(ArmaxColors.SurfaceElevated)
                                .clickable { onPauseMusic() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    MusicSlot.entries.forEach { slot ->
                        val cfg = mix.musicConfig(slot)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(ArmaxColors.Obsidian.copy(alpha = 0.55f))
                                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(slot.label.uppercase(), color = ArmaxColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    Text(
                                        text = if (cfg.hasCustomFile) cfg.displayName.ifBlank { cfg.localPath.substringAfterLast('/') } else "Built-in silent standby (import MP3/WAV/OGG/FLAC)",
                                        color = if (cfg.hasCustomFile) Color(0xFF3DDC84) else ArmaxColors.TextMuted,
                                        fontSize = 8.sp,
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AudioMiniBtn(if (cfg.hasCustomFile) "REPLACE" else "IMPORT", ArmaxColors.Amber, ArmaxColors.Obsidian) {
                                        onImportMusicSlot(slot)
                                    }
                                    AudioMiniBtn("PLAY", ArmaxColors.Cyan, ArmaxColors.Obsidian) {
                                        onPreviewMusic(slot)
                                    }
                                    AudioMiniBtn("PAUSE", ArmaxColors.SurfaceElevated, ArmaxColors.TextPrimary) {
                                        onPauseMusic()
                                    }
                                    AudioMiniBtn(
                                        text = if (cfg.loop) "LOOP ON" else "LOOP OFF",
                                        bg = if (cfg.loop) Color(0xFF2E5C45) else ArmaxColors.SurfaceElevated,
                                        fg = ArmaxColors.TextPrimary,
                                    ) {
                                        val updatedMap = mix.customMusicSlots.toMutableMap().apply {
                                            put(slot.name, cfg.copy(loop = !cfg.loop))
                                        }
                                        onUpdateSettings(settings.copy(audioMixConfig = mix.copy(customMusicSlots = updatedMap)))
                                    }
                                    if (cfg.hasCustomFile) {
                                        AudioMiniBtn("RESET", ArmaxColors.Crimson.copy(alpha = 0.25f), ArmaxColors.Crimson) {
                                            val updatedMap = mix.customMusicSlots.toMutableMap().apply {
                                                put(slot.name, com.promyth74.armax.core.common.CustomMusicSlotConfig(loop = slot.defaultLoop))
                                            }
                                            onPauseMusic()
                                            onUpdateSettings(settings.copy(audioMixConfig = mix.copy(customMusicSlots = updatedMap)))
                                        }
                                    }
                                }
                            }
                            SliderRow("SLOT VOLUME", cfg.volume, 0f..1f) { newVol ->
                                val updatedMap = mix.customMusicSlots.toMutableMap().apply {
                                    put(slot.name, cfg.copy(volume = newVol).clamped())
                                }
                                onUpdateSettings(settings.copy(audioMixConfig = mix.copy(customMusicSlots = updatedMap)))
                            }
                        }
                    }

                    // 18 Custom SFX Slots
                    Text("CUSTOM SFX & PER-EVENT VOLUME (18 SLOTS)", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 6.dp))
                    AudioEventSlot.entries.forEach { slot ->
                        val sfxCfg = mix.sfxConfig(slot)
                        val evVol = mix.eventVolume(slot)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(ArmaxColors.Obsidian.copy(alpha = 0.45f))
                                .border(1.dp, ArmaxColors.SurfaceBorder.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${slot.label.uppercase()} • ${slot.bus.label}", color = ArmaxColors.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    Text(
                                        text = if (sfxCfg.hasCustomFile) "Custom: ${sfxCfg.displayName.ifBlank { sfxCfg.localPath.substringAfterLast('/') }}" else "Procedural PCM default",
                                        color = if (sfxCfg.hasCustomFile) Color(0xFF3DDC84) else ArmaxColors.TextMuted,
                                        fontSize = 8.sp,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AudioMiniBtn(if (sfxCfg.hasCustomFile) "REPLACE" else "IMPORT", ArmaxColors.Amber, ArmaxColors.Obsidian) {
                                        onImportSfxSlot(slot)
                                    }
                                    AudioMiniBtn("PREVIEW", ArmaxColors.Cyan, ArmaxColors.Obsidian) {
                                        onPreviewSfx(slot)
                                    }
                                    if (sfxCfg.hasCustomFile) {
                                        AudioMiniBtn("RESET", ArmaxColors.Crimson.copy(alpha = 0.25f), ArmaxColors.Crimson) {
                                            val updatedMap = mix.customSfxSlots.toMutableMap().apply { remove(slot.name) }
                                            onUpdateSettings(settings.copy(audioMixConfig = mix.copy(customSfxSlots = updatedMap)))
                                        }
                                    }
                                }
                            }
                            SliderRow("EVENT VOLUME", evVol, 0f..1f) { newVol ->
                                val updatedVols = mix.perEventVolumes.toMutableMap().apply { put(slot.name, newVol.coerceIn(0f, 1f)) }
                                onUpdateSettings(settings.copy(audioMixConfig = mix.copy(perEventVolumes = updatedVols)))
                            }
                        }
                    }
                    Text("*FLAC playback depends on device Android media codecs; unsupported files automatically fall back to built-in procedural audio.", color = ArmaxColors.TextMuted, fontSize = 8.sp)
                }
                SettingsTab.HAPTICS -> {
                    val hCfg = settings.hapticsConfig
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("TACTICAL HAPTICS & PATTERNS (10 EVENTS)", color = tokens.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text(
                                text = "Hardware: Vibrator=${if (hasVibrator) "YES" else "NONE"} • Amplitude Control=${if (hasAmplitudeControl) "YES" else "TIMING ONLY"}",
                                color = if (hasVibrator) ArmaxColors.Cyan else ArmaxColors.Amber,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        AudioMiniBtn("RESET HAPTICS", ArmaxColors.Crimson.copy(alpha = 0.2f), ArmaxColors.Crimson) {
                            val fresh = HapticsConfig()
                            onUpdateSettings(settings.copy(hapticsEnabled = fresh.masterEnabled, hapticsConfig = fresh))
                        }
                    }
                    ToggleRow(
                        title = "MASTER VIBRATION",
                        subtitle = "Enable or disable all ARMAX vibration feedback.",
                        checked = hCfg.masterEnabled,
                    ) { on ->
                        onUpdateSettings(settings.copy(hapticsEnabled = on, hapticsConfig = hCfg.copy(masterEnabled = on)))
                    }
                    SliderRow("GLOBAL INTENSITY", hCfg.intensity, 0.2f..1.0f) { v ->
                        onUpdateSettings(settings.copy(hapticsConfig = hCfg.copy(intensity = v).clamped()))
                    }
                    HapticEvent.entries.forEach { ev ->
                        val enabled = hCfg.eventEnabled[ev.name] ?: true
                        val activeStyle = hCfg.patternFor(ev)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(ArmaxColors.Obsidian.copy(alpha = 0.5f))
                                .border(1.dp, ArmaxColors.SurfaceBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(ev.label.uppercase(), color = if (enabled) ArmaxColors.TextPrimary else ArmaxColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AudioMiniBtn("TEST", ArmaxColors.Cyan, ArmaxColors.Obsidian) { onTestHaptic(ev) }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { on ->
                                            val updated = hCfg.eventEnabled.toMutableMap().apply { put(ev.name, on) }
                                            onUpdateSettings(settings.copy(hapticsConfig = hCfg.copy(eventEnabled = updated)))
                                        },
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                HapticPatternStyle.entries.forEach { style ->
                                    val sel = activeStyle == style
                                    Text(
                                        text = style.label,
                                        color = if (sel) ArmaxColors.Obsidian else ArmaxColors.TextSecondary,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (sel) ArmaxColors.Amber else ArmaxColors.SurfaceElevated)
                                            .clickable {
                                                val updated = hCfg.eventPatterns.toMutableMap().apply { put(ev.name, style) }
                                                onUpdateSettings(settings.copy(hapticsConfig = hCfg.copy(eventPatterns = updated)))
                                            }
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                SettingsTab.STORAGE -> {
                    Text("ASSET CATALOGUE & SAF IMPORT", color = ArmaxColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Bundled CC0 models, attachments, shaders & ML: $bundledAssetCount entries", color = ArmaxColors.TextPrimary, fontSize = 11.sp)
                    if (catalogueCounts.isNotEmpty()) {
                        Text(
                            text = catalogueCounts.entries.sortedBy { it.key }.joinToString("  •  ") { "${it.key}: ${it.value}" },
                            color = ArmaxColors.Amber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text("Custom SAF imports: $customAssetCount files ($customAssetsKb KB in app-private storage)", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                    Text(
                        text = "Supported formats: " + AssetCategory.entries.joinToString(" • ") { "${it.label} (${it.allowedExtensions.joinToString("/")})" },
                        color = ArmaxColors.TextSecondary,
                        fontSize = 9.sp,
                    )
                    Text(
                        text = "SECURITY: Executable/script files (.js, .py, .sh, .dex, .so, .apk, .lua, etc.) are blocked. Imported scripts are never executed.",
                        color = ArmaxColors.Crimson,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        onClick = onImportCustomAsset,
                        colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.Amber, contentColor = ArmaxColors.Obsidian),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text("IMPORT ASSET VIA SAF (.GLB / .OBJ / .PNG / .WAV / .TTF)", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Text("LOCAL SAVE BACKUP & RESTORE (SIGNED JSON)", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E5C45), contentColor = Color.White),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text("EXPORT SAVE BACKUP", fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                        Button(
                            onClick = onRestoreBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = ArmaxColors.SurfaceElevated, contentColor = ArmaxColors.Amber),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text("RESTORE BACKUP", fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    if (backupStatus.isNotBlank()) {
                        Text(backupStatus, color = Color(0xFF3DDC84), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("MESHY SOURCE-TO-PRODUCTION CHECKLIST (9 STEPS)", color = ArmaxColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = AssetSecurityValidator.meshyPostProcessSteps.joinToString("\n"),
                        color = ArmaxColors.TextMuted,
                        fontSize = 9.sp,
                    )
                }
                SettingsTab.ABOUT -> {
                    Text(ArmaxIdentity.APP_NAME, color = ArmaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("Developed by: ${ArmaxIdentity.DEVELOPER}", color = ArmaxColors.Amber, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text("Release: v${ArmaxIdentity.VERSION_NAME} (build ${ArmaxIdentity.VERSION_CODE})", color = ArmaxColors.TextSecondary, fontSize = 12.sp)
                    Text("Package: ${ArmaxIdentity.APPLICATION_ID}", color = ArmaxColors.TextSecondary, fontSize = 11.sp)
                    Text("Renderer: OpenGL ES 3.0 + CameraX OES + Jetpack Compose", color = ArmaxColors.Cyan, fontSize = 11.sp)
                    Text("Mode: 100% Offline-First • ARCore Optional • Landscape Only • Zero Ads / Zero Real Money", color = ArmaxColors.TextSecondary, fontSize = 10.sp)
                    Text("CREDITS & OPEN-SOURCE LICENSES", color = ArmaxColors.Amber, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 6.dp))
                    Text(
                        text = "• Game Design, Architecture & Integration: ${ArmaxIdentity.DEVELOPER}\n" +
                            "• 3D Assets: Kenney Blaster Kit (CC0 1.0), Quaternius Guns Pack (CC0 1.0)\n" +
                            "• Offline Pose Detection: Google MediaPipe Tasks Vision (Apache-2.0)\n" +
                            "• Camera & UI: AndroidX CameraX, Jetpack Compose, Material3, DataStore (Apache-2.0)\n" +
                            "• Offline QR Pairing & Profile Cards: ZXing Core (Apache-2.0)\n" +
                            "• Full attribution ledger: docs/ASSET_LICENSES.md",
                        color = ArmaxColors.TextMuted,
                        fontSize = 9.sp,
                    )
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
private fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1.5f,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${(value * 100).toInt()}%", color = ArmaxColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = ArmaxColors.Amber, activeTrackColor = ArmaxColors.Amber),
        )
    }
}

@Composable
private fun AudioMiniBtn(
    text: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        color = fg,
        fontSize = 8.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 4.dp),
    )
}

